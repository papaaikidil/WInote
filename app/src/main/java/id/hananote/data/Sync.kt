package id.hananote.data

import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Collections
import java.util.UUID

/**
 * Sinkronisasi catatan lewat Google Drive: setiap perubahan diunggah beberapa detik setelah berhenti menulis
 * (dan saat catatan ditutup atau aplikasi ditinggalkan); saat aplikasi dibuka, perubahan dari perangkat lain
 * diunduh. Buku, sampul, font, dan gambar dari ruang gambar ikut. Selama sinkron berjalan, [SyncService] menjaga
 * aplikasi tetap hidup walau ditinggalkan, dengan notifikasi kemajuannya.
 */
object Sync {
    data class State(
        val on: Boolean = false,
        val account: String = "",
        val busy: Boolean = false,
        val last: Long = 0L,
        val summary: String = "",
        val error: String? = null,
        val needsSignIn: Boolean = false,
        /** Yang sedang dikerjakan, misalnya "Mengirim: Fisika". */
        val step: String = "",
        val done: Int = 0,
        val total: Int = 0,
        /** Setelah sinkron terakhir: catatan dan gambar di perangkat ini, di Google Drive, dan yang belum sama (-1 = belum tahu). */
        val local: Int = -1,
        val remote: Int = -1,
        val pending: Int = 0,
        /** Nomor proyek Google Cloud (folder Drive WInote terpisah per proyek). */
        val project: String = "",
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val mutex = Mutex()
    private var waitJob: Job? = null
    private var tickJob: Job? = null
    private var retryJob: Job? = null
    @Volatile private var again = false
    @Volatile private var started = false
    @Volatile private var visible = false
    @Volatile private var projectChecked = false
    private lateinit var app: Context
    private val openNotes: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private val openArts: MutableSet<String> = Collections.synchronizedSet(HashSet())

    private fun repo() = Repository.get(app)

    /** Uji (APK debug): awan tiruan di folder lokal dan, bila "manual", sinkron hanya saat diminta. */
    private fun testDir(): File? =
        Repository.testConfig(app)?.takeIf { it.optBoolean("awan", false) }?.let { File(app.filesDir, "uji-awan") }

    private fun manualOnly() = Repository.testConfig(app)?.optBoolean("manual", false) == true

    fun init(context: Context) {
        if (started) return
        started = true
        app = context.applicationContext
        val p = repo().prefs
        val test = testDir() != null
        _state.value = State(
            on = test || p.getBoolean("sync_on", false),
            account = if (test) "awan uji" else p.getString("sync_account", "").orEmpty(),
            last = p.getLong("sync_last", 0L),
            summary = p.getString("sync_summary", "").orEmpty(),
            local = p.getInt("sync_local", -1),
            remote = p.getInt("sync_remote", -1),
            pending = p.getInt("sync_pending", 0),
            project = p.getString("sync_project", "").orEmpty(),
        )
        // Ada perubahan di pustaka: sinkron sebentar lagi (perubahan dari sinkron sendiri tidak dihitung).
        repo().appScope.launch {
            combine(repo().notes, repo().books) { n, b -> n to b }.drop(1).collect {
                if (!_state.value.busy) request(15_000)
            }
        }
    }

    /** Catatan sedang dibuka di layar: perubahan dari perangkat lain menunggu sampai catatan ditutup. */
    /** Berapa kali tiap catatan sedang dibuka (catatan bisa terbuka di penyunting dan di samping sekaligus). */
    private val openCounts = HashMap<String, Int>()

    fun noteOpened(id: String) {
        synchronized(openCounts) {
            openCounts[id] = (openCounts[id] ?: 0) + 1
            openNotes.add(id)
        }
    }

    fun noteClosed(id: String) {
        synchronized(openCounts) {
            val left = (openCounts[id] ?: 1) - 1
            if (left > 0) {
                openCounts[id] = left
                return
            }
            openCounts.remove(id)
            openNotes.remove(id)
        }
        request(3_000)
    }

    /** Karya sedang dibuka di ruang gambar: tidak dikirim atau ditimpa sampai ditutup (setengah tersimpan). */
    fun artOpened(artId: String) {
        openArts.add(artId)
    }

    fun artClosed(artId: String? = null) {
        if (artId == null) openArts.clear() else openArts.remove(artId)
        request(3_000)
    }

    /** Aplikasi tampil (ambil perubahan sekarang lalu tiap beberapa menit) atau ditinggalkan (kirim perubahan). */
    fun foreground(on: Boolean) {
        if (!started) return
        visible = on
        tickJob?.cancel()
        request(0)
        if (on) tickJob = repo().appScope.launch {
            while (true) {
                delay(4 * 60_000L)
                request(0)
            }
        }
    }

    /** Minta sinkron setelah [delayMs]; permintaan berturut-turut digabung. */
    fun request(delayMs: Long = 0, force: Boolean = false) {
        if (!started || !_state.value.on) return
        if (!force && manualOnly()) return
        if (mutex.isLocked) {
            again = true
            return
        }
        waitJob?.cancel()
        waitJob = repo().appScope.launch {
            delay(delayMs)
            do {
                again = false
                runOnce()
            } while (again && !manualOnly())
        }
    }

    /** Uji: sinkron sekarang juga (menunggu sampai selesai). */
    fun runNowBlocking(): String {
        runBlocking { runOnce() }
        return _state.value.let { listOfNotNull(it.error, it.summary).joinToString(" | ") + " | ada ${it.local}, awan ${it.remote}, belum ${it.pending}" }
    }

    private suspend fun runOnce() = mutex.withLock {
        _state.update { it.copy(busy = true, error = null, step = "Memeriksa Google Drive…", done = 0, total = 0) }
        SyncService.start(app)
        var retry = false
        try {
            val store = store()
            if (store == null) {
                _state.update { it.copy(needsSignIn = true, error = "Perlu masuk lagi ke akun Google.") }
                return@withLock
            }
            if (store is DriveStore && !projectChecked) {
                store.projectNumber()?.let { p ->
                    projectChecked = true
                    repo().prefs.edit().putString("sync_project", p).apply()
                    _state.update { it.copy(project = p) }
                }
            }
            val s = SyncEngine(app, repo(), store, openNotes.toSet(), openArts.toSet()) { step, done, total ->
                _state.update { it.copy(step = step, done = done, total = total) }
            }.run()
            val now = System.currentTimeMillis()
            val text = s.text()
            val err = if (s.failed > 0) "${s.failed} belum berhasil (${s.firstError}). Dicoba lagi otomatis." else null
            repo().prefs.edit().putLong("sync_last", now).putString("sync_summary", text)
                .putInt("sync_local", s.local).putInt("sync_remote", s.remote).putInt("sync_pending", s.pending).apply()
            _state.update {
                it.copy(last = now, summary = text, needsSignIn = false, error = err, local = s.local, remote = s.remote, pending = s.pending)
            }
            retry = s.failed > 0
            Log.i("WInoteSync", "selesai: $text, ada ${s.local}, awan ${s.remote}, belum ${s.pending}")
            // Catatan dari perangkat lain bisa membawa tenggat baru.
            Reminders.poke(app, 1_000L)
        } catch (e: SyncAuthException) {
            _state.update { it.copy(needsSignIn = true, error = e.message) }
            Log.w("WInoteSync", "izin: ${e.message}")
        } catch (e: IOException) {
            val msg = if (e is SyncRemoteException) e.message else "Tidak bisa terhubung ke Google Drive. Periksa internet."
            _state.update { it.copy(error = msg) }
            retry = true
            Log.w("WInoteSync", "gagal: ${e.message}")
        } catch (e: Exception) {
            _state.update { it.copy(error = "Sinkron gagal: ${e.message ?: e.javaClass.simpleName}") }
            Log.e("WInoteSync", "galat", e)
            CrashLog.note("sinkron gagal: ${e.javaClass.simpleName}: ${e.message}")
        } finally {
            _state.update { it.copy(busy = false, step = "") }
        }
        // Ada yang gagal: coba lagi sebentar lagi selama aplikasi masih dipakai.
        retryJob?.cancel()
        if (retry && visible && !manualOnly()) retryJob = repo().appScope.launch {
            delay(60_000L)
            request(0)
        }
    }

    private fun store(): RemoteStore? {
        testDir()?.let { dir ->
            val cfg = Repository.testConfig(app)
            return FolderStore(dir, cfg?.optString("gagal").orEmpty(), cfg?.optLong("lambat", 0L) ?: 0L)
        }
        val token = GoogleAuth.silentToken(app) ?: return null
        return DriveStore(token, refresh = { old -> GoogleAuth.refresh(app, old) })
    }

    /** Selesai masuk lewat layar Google: nyalakan sinkron dan langsung sinkron. */
    fun signedIn(token: String) {
        repo().appScope.launch {
            val drive = DriveStore(token, refresh = { old -> GoogleAuth.refresh(app, old) })
            val email = drive.accountEmail().orEmpty()
            val project = drive.projectNumber().orEmpty()
            projectChecked = project.isNotEmpty()
            repo().prefs.edit().putBoolean("sync_on", true).putString("sync_account", email).putString("sync_project", project).apply()
            _state.update { it.copy(on = true, account = email, project = project, needsSignIn = false, error = null) }
            request(0, force = true)
        }
    }

    fun signInFailed(message: String) {
        _state.update { it.copy(error = message) }
    }

    /**
     * Matikan sinkron di perangkat ini. Catatan di perangkat dan di Drive tetap ada; catatan keadaan sinkron
     * dibuang, jadi bila dinyalakan lagi semuanya dicocokkan ulang dari awal (tanpa membuat salinan ganda).
     */
    fun turnOff() {
        repo().prefs.edit().putBoolean("sync_on", false).remove("sync_local").remove("sync_remote").remove("sync_pending")
            .remove("sync_project").apply()
        retryJob?.cancel()
        _state.update { it.copy(on = false, error = null, needsSignIn = false, local = -1, remote = -1, pending = 0, project = "") }
        repo().appScope.launch { mutex.withLock { File(repo().dataRoot, SyncEngine.STATE_FILE).delete() } }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}

/** Ringkasan satu kali sinkron, dan hitungan sesudahnya. */
class SyncSummary(
    val up: Int,
    val down: Int,
    val conflicts: Int,
    val failed: Int,
    val firstError: String?,
    val local: Int,
    val remote: Int,
    val pending: Int,
) {
    fun text(): String {
        val parts = listOfNotNull(
            if (up > 0) "$up terkirim" else null,
            if (down > 0) "$down diterima" else null,
            if (conflicts > 0) "$conflicts salinan bentrok" else null,
            if (failed > 0) "$failed gagal" else null,
        )
        return when {
            parts.isNotEmpty() -> parts.joinToString(", ")
            pending > 0 -> "$pending menunggu"
            else -> "Semua sudah sama"
        }
    }
}

/**
 * Satu kali sinkron. Di awan, tiap buku = "b-<id>.json", tiap catatan = data "n-<id>.json" (judul, buku, urutan,
 * dihapus atau tidak, versi isinya) + isi "c-<id>.zip" (halaman, gambar, PDF, rekaman; untuk entri gambar: isi
 * karyanya). Sampul "s-<nama>", font "f-<nama>", stiker gambar "k-<nama>". Untuk tiap buku/catatan dibandingkan keadaannya saat sinkron terakhir:
 * - hanya berubah di sini: dikirim; hanya berubah di awan: diterima;
 * - dihapus di satu sisi, diubah di sisi lain: yang diubah menang (tidak ada tulisan yang hilang);
 * - isi diubah di dua perangkat: versi perangkat lain disimpan sebagai catatan terpisah "(dari …)".
 * Catatan yang paling baru diubah dikerjakan lebih dulu, dan satu catatan yang gagal tidak menghentikan yang lain.
 */
private class SyncEngine(
    private val app: Context,
    private val repo: Repository,
    private val store: RemoteStore,
    private val openNotes: Set<String>,
    private val openArts: Set<String>,
    private val report: (String, Int, Int) -> Unit,
) {
    /** Keadaan satu buku/catatan saat terakhir sama dengan awan. */
    class Rec(
        var m: String = "",
        var c: String = "",
        var rm: String = "",
        var lf: String = "",
        var cf: String = "",
        var rc: String = "",
        var d: Boolean = false,
    )

    private val stateFile = File(repo.dataRoot, STATE_FILE)
    private val notes = HashMap<String, Rec>()
    private val books = HashMap<String, Rec>()
    /** Stiker gambar yang ada di sini dan di awan saat sinkron terakhir (untuk mengenali stiker yang dihapus). */
    private val stickers = HashSet<String>()
    /** Latar tersimpan yang terakhir diketahui ada di awan (untuk mengenali yang dihapus di salah satu perangkat). */
    private val gallery = HashSet<String>()
    /** Font impor yang ada di sini dan di awan saat sinkron terakhir (untuk mengenali font yang dihapus). */
    private val fonts = HashSet<String>()
    /** Pengaturan tampilan di awan saat sinkron terakhir: md5 berkasnya dan waktu ubahnya. */
    private var designMd5 = ""
    private var designSeen = 0L
    private var device = ""
    /** Nama perangkat seperti di Pengaturan (misalnya "Xiaomi Pad 7"), untuk judul salinan bentrok. */
    private val deviceName = runCatching {
        android.provider.Settings.Global.getString(app.contentResolver, android.provider.Settings.Global.DEVICE_NAME)
    }.getOrNull()?.ifBlank { null } ?: Build.MODEL.orEmpty().ifBlank { "perangkat lain" }
    private val tmp = File(repo.dataRoot, ".sinkron")
    private var up = 0
    private var down = 0
    private var conflicts = 0
    private var failed = 0
    private var streak = 0
    private var firstError: String? = null
    private lateinit var byName: MutableMap<String, RemoteFile>

    private fun load() {
        if (!stateFile.exists()) return
        runCatching {
            val o = JSONObject(stateFile.readText())
            device = o.optString("device")
            fun read(src: JSONObject?, into: HashMap<String, Rec>) {
                src ?: return
                for (k in src.keys()) {
                    val r = src.getJSONObject(k)
                    into[k] = Rec(
                        r.optString("m"), r.optString("c"), r.optString("rm"), r.optString("lf"),
                        r.optString("cf"), r.optString("rc"), r.optBoolean("d"),
                    )
                }
            }
            read(o.optJSONObject("notes"), notes)
            read(o.optJSONObject("books"), books)
            o.optJSONArray("stickers")?.let { a -> for (i in 0 until a.length()) stickers.add(a.optString(i)) }
            o.optJSONArray("galeri")?.let { a -> for (i in 0 until a.length()) gallery.add(a.optString(i)) }
            o.optJSONArray("fonts")?.let { a -> for (i in 0 until a.length()) fonts.add(a.optString(i)) }
            designMd5 = o.optString("designMd5")
            designSeen = o.optLong("designSeen", 0L)
        }
    }

    private fun save() {
        fun write(src: Map<String, Rec>) = JSONObject().apply {
            for ((k, r) in src) put(
                k, JSONObject().put("m", r.m).put("c", r.c).put("rm", r.rm).put("lf", r.lf)
                    .put("cf", r.cf).put("rc", r.rc).put("d", r.d),
            )
        }
        val o = JSONObject().put("device", device).put("notes", write(notes)).put("books", write(books))
            .put("stickers", org.json.JSONArray(stickers.sorted()))
            .put("galeri", org.json.JSONArray(gallery.sorted()))
            .put("fonts", org.json.JSONArray(fonts.sorted()))
            .put("designMd5", designMd5).put("designSeen", designSeen)
        val t = File(stateFile.parentFile, stateFile.name + ".tmp")
        t.writeText(o.toString())
        if (!t.renameTo(stateFile)) {
            stateFile.delete()
            t.renameTo(stateFile)
        }
    }

    fun run(): SyncSummary {
        load()
        if (device.isEmpty()) device = UUID.randomUUID().toString().take(8)
        val firstSync = notes.isEmpty() && books.isEmpty()
        tmp.deleteRecursively()
        tmp.mkdirs()
        try {
            report("Memeriksa Google Drive…", 0, 0)
            // Nama kembar (dua perangkat membuat berkas yang sama bersamaan): yang terbaru dipakai, sisanya dibuang.
            byName = HashMap()
            for (f in store.list().sortedByDescending { it.modified }) {
                if (byName.containsKey(f.name)) store.delete(f.id) else byName[f.name] = f
            }
            syncBooks(firstSync)
            save()
            syncCovers()
            syncNotes()
            save()
            syncFonts()
            syncStickers()
            syncGallery()
            guard("tampilan") { syncDesign() }
            guard("posisi baca") { syncReadPos() }
        } finally {
            save()
            tmp.deleteRecursively()
        }
        val local = repo.syncLocal().notes.count { repo.hasSyncContent(it) }
        val remote = idsWith("n-", ".json").count { notes[it]?.d != true }
        return SyncSummary(up, down, conflicts, failed, firstError, local, remote, plan(false).size)
    }

    /**
     * Kerjakan satu bagian; bila gagal, catat lalu lanjut ke bagian berikutnya. Tanpa internet, izin bermasalah,
     * atau tiga kegagalan berturut-turut: berhenti (dicoba lagi nanti).
     */
    private fun guard(what: String, block: () -> Unit) {
        try {
            block()
            streak = 0
        } catch (e: SyncAuthException) {
            throw e
        } catch (e: IOException) {
            if (DriveStore.offline(e)) throw e
            fail(what, e)
            if (++streak >= 3) throw e
        } catch (e: InterruptedException) {
            throw e
        } catch (e: Exception) {
            fail(what, e)
        }
    }

    private fun fail(what: String, e: Exception) {
        failed++
        if (firstError == null) firstError = "$what: ${e.message ?: e.javaClass.simpleName}"
        Log.w("WInoteSync", "gagal $what", e)
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun noteFp(n: Note, deleted: Boolean) =
        sha1(repo.noteToJson(n).apply { remove("updated"); remove("pages") }.toString() + "|" + deleted)

    private fun bookFp(b: Book, deleted: Boolean) =
        sha1(repo.bookToJson(b).apply { remove("updated") }.toString() + "|" + deleted)

    private fun safe(id: String) = id.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,120}"))

    private fun idsWith(prefix: String, suffix: String) =
        byName.keys.filter { it.startsWith(prefix) && it.endsWith(suffix) }.map { it.removePrefix(prefix).removeSuffix(suffix) }

    private fun <T> onWriter(block: () -> T): T = runBlocking(repo.writeDispatcher) { block() }

    /** Catatan sedang dibuka di layar, atau karyanya sedang dibuka di ruang gambar. */
    private fun isOpen(id: String, n: Note?) = id in openNotes || (n != null && n.art.isNotEmpty() && n.art in openArts)

    // ---------------- buku ----------------

    private class RemoteBook(val book: Book?, val deleted: Boolean)

    private fun readBook(f: RemoteFile): RemoteBook = runCatching {
        val o = JSONObject(store.getText(f.id))
        RemoteBook(o.optJSONObject("book")?.let { repo.bookFromJson(it) }, o.optBoolean("deleted"))
    }.getOrDefault(RemoteBook(null, false))

    private fun pushBook(id: String, b: Book, deleted: Boolean) {
        val json = JSONObject().put("book", repo.bookToJson(b)).put("deleted", deleted)
            .put("device", deviceName).put("at", System.currentTimeMillis())
        val res = store.putText("b-$id.json", byName["b-$id.json"]?.id, json.toString())
        byName[res.name.ifEmpty { "b-$id.json" }] = res
        books[id] = Rec(m = res.id, rm = res.md5, lf = bookFp(b, deleted), d = deleted)
        up++
    }

    private fun recordBook(id: String, f: RemoteFile) {
        val l = repo.syncLocal()
        val active = l.books.firstOrNull { it.id == id }
        val loc = active ?: l.trashBooks.firstOrNull { it.book.id == id }?.book
        val del = active == null
        books[id] = Rec(m = f.id, rm = f.md5, lf = loc?.let { bookFp(it, del) } ?: "", d = del)
    }

    private fun syncBooks(firstSync: Boolean) {
        val remoteIds = idsWith("b-", ".json")
        if (firstSync && remoteIds.isNotEmpty()) repo.dropPristineBooks(remoteIds.toSet())
        val local = repo.syncLocal()
        val active = local.books.associateBy { it.id }
        val trashed = local.trashBooks.associate { it.book.id to it.book }
        val ids = LinkedHashSet<String>().apply { addAll(remoteIds); addAll(active.keys); addAll(trashed.keys); addAll(books.keys) }
        for (id in ids) {
            if (!safe(id)) continue
            val loc = active[id] ?: trashed[id]
            guard("buku ${loc?.title.orEmpty()}".trim()) { syncBook(id, loc, id !in active) }
        }
        repo.fixSyncedShelf()
    }

    private fun syncBook(id: String, loc: Book?, locDel: Boolean) {
        val st = books[id]
        val rf = byName["b-$id.json"]
        val lf = loc?.let { bookFp(it, locDel) }
        val localChanged = st == null || (loc != null && lf != st.lf) || (loc == null && !st.d)
        val remoteChanged = rf != null && (st == null || rf.md5 != st.rm)
        when {
            rf == null -> if (loc != null && !locDel) pushBook(id, loc, false) else books.remove(id)
            !localChanged && !remoteChanged -> Unit
            !remoteChanged -> {
                if (loc != null) pushBook(id, loc, locDel)
                else readBook(rf).book?.let { pushBook(id, it, true) }
            }
            else -> {
                val r = readBook(rf)
                val rb = r.book ?: return
                when {
                    r.deleted && (loc == null || locDel) -> recordBook(id, rf)
                    // Dihapus di sana tapi diubah di sini: tetap ada.
                    r.deleted && localChanged && st != null -> pushBook(id, loc!!, false)
                    r.deleted -> {
                        repo.deleteBook(id)
                        recordBook(id, rf)
                        down++
                    }
                    // Diubah di dua perangkat: versi sini yang dipakai.
                    localChanged && st != null && loc != null && !locDel -> pushBook(id, loc, false)
                    else -> {
                        repo.installSyncedBook(rb)
                        recordBook(id, rf)
                        down++
                    }
                }
            }
        }
    }

    private fun syncCovers() {
        for (b in repo.syncLocal().books) {
            // Gambar sampul dan gambar latar di dalam buku.
            for (cover in listOf(b.cover, Backdrop.imageOf(b.backdrop), b.head, b.headOrig)) {
                if (cover.isBlank() || !safe(cover)) continue
                val f = File(repo.coversFolder, cover)
                val name = "s-$cover"
                val rf = byName[name]
                guard("sampul ${b.title}") {
                    if (rf == null && f.exists()) {
                        byName[name] = store.putFile(name, null, "application/octet-stream", f)
                    } else if (rf != null && !f.exists()) {
                        store.getFile(rf.id, f)
                    }
                }
            }
        }
    }

    /**
     * Font impor: yang baru di satu perangkat dikirim/diterima; yang dihapus di satu perangkat (sudah pernah sama di
     * kedua sisi) ikut dihapus di sisi lain, supaya font yang dihapus tidak muncul lagi dari Google Drive.
     */
    private fun syncFonts() {
        val pattern = Regex("[A-Za-z0-9][A-Za-z0-9 _.-]{0,120}")
        var changed = false
        val local = repo.fontsFolder.listFiles { f -> f.isFile && !f.name.endsWith(".tmp") }?.associateBy { it.name } ?: emptyMap()
        val remote = idsWith("f-", "").filter { pattern.matches(it) }.toHashSet()
        for ((n, f) in local) {
            if (!pattern.matches(n) || n in remote || f.length() > 30L * 1024 * 1024) continue
            if (n in fonts) {
                // Pernah ada di awan, sekarang tidak: dihapus di perangkat lain.
                f.delete()
                fonts.remove(n)
                changed = true
            } else {
                guard("font $n") {
                    byName["f-$n"] = store.putFile("f-$n", null, "application/octet-stream", f)
                    fonts.add(n)
                }
            }
        }
        for (n in remote) {
            if (local.containsKey(n)) { fonts.add(n); continue }
            if (n in fonts) {
                // Dihapus di sini sejak sinkron terakhir: hapus juga di awan.
                guard("font $n") {
                    byName.remove("f-$n")?.let { store.delete(it.id) }
                    fonts.remove(n)
                }
            } else {
                guard("font $n") {
                    store.getFile(byName.getValue("f-$n").id, File(repo.fontsFolder, n))
                    fonts.add(n)
                    changed = true
                }
            }
        }
        if (changed) repo.refreshFonts()
    }

    /**
     * Stiker gambar di menu Stiker: yang baru di satu perangkat dikirim/diterima; yang dihapus di satu perangkat
     * (sudah pernah sama di kedua sisi) ikut dihapus di sisi lain.
     */
    private fun syncStickers() {
        val pattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,120}")
        val dir = repo.stickersFolder
        val local = dir.listFiles { f -> f.isFile && (f.name.endsWith(".png") || f.name.endsWith(".jpg")) }?.associateBy { it.name } ?: emptyMap()
        val remote = idsWith("k-", "").filter { pattern.matches(it) }.toHashSet()
        var changed = false
        for ((n, f) in local) {
            if (!pattern.matches(n) || n in remote || f.length() > 20L * 1024 * 1024) continue
            if (n in stickers) {
                // Pernah ada di awan, sekarang tidak: dihapus di perangkat lain.
                f.delete()
                stickers.remove(n)
                changed = true
            } else {
                guard("stiker $n") {
                    byName["k-$n"] = store.putFile("k-$n", null, if (n.endsWith(".jpg")) "image/jpeg" else "image/png", f)
                    stickers.add(n)
                }
            }
        }
        for (n in remote) {
            if (local.containsKey(n)) { stickers.add(n); continue }
            if (n in stickers) {
                // Dihapus di sini sejak sinkron terakhir: hapus juga di awan.
                guard("stiker $n") {
                    byName.remove("k-$n")?.let { store.delete(it.id) }
                    stickers.remove(n)
                }
            } else {
                guard("stiker $n") {
                    store.getFile(byName.getValue("k-$n").id, File(dir, n))
                    stickers.add(n)
                    changed = true
                }
            }
        }
        if (changed) repo.refreshStickers()
    }

    /** Latar tersimpan (foto latar dan foto kepala yang bisa dipakai ulang): ditambah dan dihapus di semua perangkat. */
    private fun syncGallery() {
        val pattern = Regex("gl_[A-Za-z0-9._-]{1,117}")
        val dir = repo.savedBackdropFolder
        val local = dir.listFiles { f -> f.isFile && (f.name.endsWith(".jpg") || f.name.endsWith(".png")) }?.associateBy { it.name } ?: emptyMap()
        val remote = idsWith("g-", "").filter { pattern.matches(it) }.toHashSet()
        var changed = false
        for ((n, f) in local) {
            if (!pattern.matches(n) || n in remote || f.length() > 25L * 1024 * 1024) continue
            if (n in gallery) {
                // Pernah ada di awan, sekarang tidak: dihapus di perangkat lain.
                f.delete()
                gallery.remove(n)
                changed = true
            } else {
                guard("latar tersimpan $n") {
                    byName["g-$n"] = store.putFile("g-$n", null, if (n.endsWith(".png")) "image/png" else "image/jpeg", f)
                    gallery.add(n)
                }
            }
        }
        for (n in remote) {
            if (local.containsKey(n)) { gallery.add(n); continue }
            if (n in gallery) {
                // Dihapus di sini sejak sinkron terakhir: hapus juga di awan.
                guard("latar tersimpan $n") {
                    byName.remove("g-$n")?.let { store.delete(it.id) }
                    gallery.remove(n)
                }
            } else {
                guard("latar tersimpan $n") {
                    val t = File(dir, "$n.tmp")
                    store.getFile(byName.getValue("g-$n").id, t)
                    // Hanya dicatat bila berkasnya benar-benar ada (kalau tidak, sinkron berikutnya mengira dihapus di sini).
                    if (t.renameTo(File(dir, n))) {
                        gallery.add(n)
                        changed = true
                    } else t.delete()
                }
            }
        }
        if (changed) repo.refreshSavedBackdrops()
    }

    /**
     * Pengaturan tampilan (tema, latar rak, foto kepala beranda beserta foto aslinya, sapaan, warna dan huruf tulisan,
     * kisi/daftar): satu berkas "tampilan.json". Digabung per pengaturan: yang terakhir diubah di perangkat mana pun
     * dipakai di semua perangkat, tanpa menimpa pengaturan lain yang diubah di perangkat lain.
     */
    private var readMd5 = ""
    private var readSeen = 0L

    /** Posisi terakhir dibaca tiap catatan: satu berkas kecil, yang paling baru dibaca di perangkat mana pun menang. */
    private fun syncReadPos() {
        val name = "bacaan.json"
        val rf = byName[name]
        val localStamp = repo.readStampMax()
        val remoteChanged = rf != null && rf.md5 != readMd5
        if (!remoteChanged && localStamp <= readSeen && rf != null) return
        val remote = if (rf != null) runCatching { JSONObject(store.getText(rf.id)) }.getOrNull() else null
        val (merged, localChanged) = repo.mergeReadPos(remote)
        if (localChanged) down++
        if (merged.length() > 0 && repo.readPosSignature(remote) != repo.readPosSignature(merged)) {
            val res = store.putText(name, rf?.id, merged.toString())
            byName[name] = res
            readMd5 = res.md5
            up++
        } else if (rf != null) readMd5 = rf.md5
        readSeen = repo.readStampMax()
    }

    /** Nama berkas foto dari spesifikasi latar (beranda, layar menulis) yang aman dipakai sebagai nama berkas. */
    private fun designImages(vararg specs: String?): List<String> =
        specs.map { Backdrop.imageOf(it) }.filter { it.isNotBlank() && safe(it) }.distinct()

    /** Ada foto latar yang dipakai tetapi belum ada di perangkat ini atau belum ada di awan. */
    private fun designImagesPending(): Boolean =
        designImages(repo.prefs.getString("latar_rak", ""), repo.prefs.getString("latar_tulis", "")).any { n ->
            File(repo.coversFolder, n).exists() != (byName["s-$n"] != null)
        }

    private fun syncDesign() {
        val name = "tampilan.json"
        val rf = byName[name]
        val localStamp = repo.designStamp()
        val remoteChanged = rf != null && rf.md5 != designMd5
        if (!remoteChanged && localStamp <= designSeen && rf != null && !designImagesPending()) return
        val remote = if (rf != null) JSONObject(store.getText(rf.id)) else null
        val (merged, localChanged) = repo.mergeDesign(remote)
        val v = merged.optJSONObject("v")
        val head = v?.optString("kepala_beranda").orEmpty()
        val images = designImages(v?.optString("latar_rak"), v?.optString("latar_tulis"))
        if (localChanged) {
            // Berkas foto lebih dulu, baru pengaturannya dipakai.
            if (head.isNotEmpty() && safe(head)) {
                val f = repo.headerFile(head)
                if (!f.exists()) byName["t-$head"]?.let { store.getFile(it.id, f) }
                if (!repo.headerOriginal.exists() || head != repo.prefs.getString("kepala_beranda", "")) {
                    byName["t-asli-$head"]?.let { store.getFile(it.id, repo.headerOriginal) }
                }
            }
            for (bg in images) {
                val f = File(repo.coversFolder, bg)
                if (!f.exists()) byName["s-$bg"]?.let { store.getFile(it.id, f) }
            }
            repo.applyDesign(merged)
            down++
        }
        // Foto latar beranda dan latar layar menulis: yang belum ada di awan dikirim, yang belum ada di sini diambil
        // (juga bila pengaturannya sendiri tidak berubah, mis. foto latar menulis dari versi yang belum menyinkronkannya).
        var arrived = false
        for (bg in images) {
            val f = File(repo.coversFolder, bg)
            val r = byName["s-$bg"]
            guard("latar $bg") {
                if (f.exists() && r == null) byName["s-$bg"] = store.putFile("s-$bg", null, "application/octet-stream", f)
                else if (!f.exists() && r != null) { store.getFile(r.id, f); arrived = true }
            }
        }
        if (arrived && !localChanged) repo.backdropFilesArrived()
        if (repo.designSignature(remote) != repo.designSignature(merged)) {
            if (head.isNotEmpty() && safe(head)) {
                val f = repo.headerFile(head)
                if (f.exists() && byName["t-$head"] == null) byName["t-$head"] = store.putFile("t-$head", null, "image/jpeg", f)
                val asli = repo.headerOriginal
                if (asli.exists() && asli.length() < 25L * 1024 * 1024 && byName["t-asli-$head"] == null) {
                    byName["t-asli-$head"] = store.putFile("t-asli-$head", null, "image/jpeg", asli)
                }
            }
            val res = store.putText(name, rf?.id, merged.toString())
            byName[name] = res
            designMd5 = res.md5
            // Foto kepala lama di awan tidak dipakai lagi.
            for ((n, f) in byName.toList()) {
                if (n.startsWith("t-") && n != "t-$head" && n != "t-asli-$head") {
                    runCatching { store.delete(f.id) }
                    byName.remove(n)
                }
            }
            up++
        } else if (rf != null) {
            designMd5 = rf.md5
        }
        designSeen = repo.designStamp()
    }

    // ---------------- catatan ----------------

    private class RemoteNote(val note: Note?, val deleted: Boolean, val content: String, val device: String)

    /** Perbandingan satu catatan dengan keadaannya saat sinkron terakhir. */
    private class Status(
        val rf: RemoteFile?,
        val lf: String?,
        val cf: String,
        val contentChanged: Boolean,
        val localChanged: Boolean,
        val remoteChanged: Boolean,
    )

    private fun status(id: String, loc: Note?, locDel: Boolean): Status {
        val st = notes[id]
        val rf = byName["n-$id.json"]
        val lf = loc?.let { noteFp(it, locDel) }
        val cf = if (loc != null && !locDel) repo.noteContentPrint(id) else st?.cf.orEmpty()
        val contentChanged = loc != null && !locDel && (st == null || cf != st.cf)
        val localChanged = st == null || (loc != null && (lf != st.lf || contentChanged)) || (loc == null && !st.d)
        val remoteChanged = rf != null && (st == null || rf.md5 != st.rm)
        return Status(rf, lf, cf, contentChanged, localChanged, remoteChanged)
    }

    private class Work(val id: String, val loc: Note?, val locDel: Boolean, val key: Long, val pull: Boolean)

    /**
     * Catatan yang belum sama dengan awan, yang paling baru diubah lebih dulu. [tidy]: catatan yang sudah tidak ada
     * di mana pun dibuang dari catatan keadaan.
     */
    private fun plan(tidy: Boolean): List<Work> {
        val local = repo.syncLocal()
        val active = local.notes.associateBy { it.id }
        val trashed = local.trashNotes.associate { it.note.id to it.note }
        val ids = LinkedHashSet<String>().apply {
            addAll(active.keys); addAll(trashed.keys); addAll(idsWith("n-", ".json")); addAll(notes.keys)
        }
        val out = ArrayList<Work>()
        for (id in ids) {
            if (!safe(id)) continue
            val loc = active[id] ?: trashed[id]
            val locDel = id !in active
            val rf = byName["n-$id.json"]
            // Tanpa isi di sini (misalnya karya gambarnya hilang) dan tidak ada di awan: tidak ada yang bisa dikirim.
            if (loc != null && !locDel && rf == null && !repo.hasSyncContent(loc)) continue
            val s = status(id, loc, locDel)
            if (rf == null && (loc == null || locDel)) {
                if (tidy) notes.remove(id)
                continue
            }
            if (rf != null && !s.localChanged && !s.remoteChanged) continue
            val pull = rf != null && (loc == null || (s.remoteChanged && !s.localChanged))
            out.add(Work(id, loc, locDel, loc?.updated ?: rf?.modified ?: 0L, pull))
        }
        out.sortByDescending { it.key }
        return out
    }

    private fun syncNotes() {
        val work = plan(true)
        work.forEachIndexed { i, w ->
            val name = w.loc?.title?.ifBlank { null }
            report(
                when {
                    w.pull && name != null -> "Menerima: $name"
                    w.pull -> "Menerima catatan baru"
                    else -> "Mengirim: ${name ?: "catatan"}"
                },
                i, work.size,
            )
            guard(name ?: "catatan") { syncNote(w.id, w.loc, w.locDel) }
            save()
        }
        report("Menyelesaikan…", work.size, work.size)
    }

    private fun readNote(f: RemoteFile): RemoteNote = runCatching {
        val o = JSONObject(store.getText(f.id))
        RemoteNote(
            o.optJSONObject("note")?.let { repo.noteFromJson(it) },
            o.optBoolean("deleted"),
            o.optString("content"),
            o.optString("device").ifBlank { "perangkat lain" },
        )
    }.getOrDefault(RemoteNote(null, false, "", ""))

    /** Kirim catatan: isinya bila berubah (atau belum pernah dikirim), lalu datanya. */
    private fun pushNote(id: String, n: Note, deleted: Boolean, cf: String, sendContent: Boolean, prevContent: String) {
        // Karya yang sedang dibuka di ruang gambar dikirim setelah ditutup (bisa sedang setengah tersimpan).
        if (!deleted && isOpen(id, n) && n.art.isNotEmpty()) return
        var contentHash = prevContent
        var cid = byName["c-$id.zip"]?.id
        if (!deleted && (sendContent || cid == null || contentHash.isEmpty())) {
            val z = File(tmp, "$id-kirim.zip")
            if (!onWriter { repo.writeNoteZip(id, z) }) return
            val res = store.putFile("c-$id.zip", cid, "application/zip", z)
            byName["c-$id.zip"] = res
            cid = res.id
            contentHash = "$device:$cf"
            z.delete()
        }
        val json = JSONObject().put("note", repo.noteToJson(n)).put("deleted", deleted).put("content", contentHash)
            .put("device", deviceName).put("at", System.currentTimeMillis())
        val res = store.putText("n-$id.json", byName["n-$id.json"]?.id, json.toString())
        byName["n-$id.json"] = res
        notes[id] = Rec(m = res.id, c = cid.orEmpty(), rm = res.md5, lf = noteFp(n, deleted), cf = cf, rc = contentHash, d = deleted)
        up++
    }

    /** Unduh dan bongkar isi catatan [id] dari awan ke folder sementara. Null bila tidak ada atau rusak. */
    private fun fetchContent(id: String, art: Boolean, into: String = id): File? {
        val cf = byName["c-$id.zip"] ?: return null
        val z = File(tmp, "$into.zip")
        store.getFile(cf.id, z)
        val dir = File(tmp, into)
        val ok = repo.unpackNoteZip(z, dir, art)
        z.delete()
        return if (ok) dir else null
    }

    /** Terima catatan dari awan (isi diunduh hanya bila versinya berbeda). [meta] = data yang dipakai (bawaan: dari awan). */
    private fun applyNote(id: String, rf: RemoteFile, r: RemoteNote, st: Rec?, meta: Note = r.note!!): Boolean {
        if (isOpen(id, meta)) return false
        // Bukunya belum sampai di sini (gagal diterima tadi): tunggu, supaya catatan tidak pindah buku.
        if (books[meta.bookId] == null && byName["b-${meta.bookId}.json"] != null &&
            repo.syncLocal().books.none { it.id == meta.bookId }
        ) return false
        val hasDir = repo.hasSyncContent(meta)
        val needContent = st == null || r.content != st.rc || !hasDir
        val dir = if (needContent) fetchContent(id, meta.art.isNotEmpty()) ?: (if (hasDir) null else return false) else null
        val n = onWriter { repo.installSyncedNote(meta, dir) } ?: return false
        notes[id] = Rec(
            m = rf.id, c = byName["c-$id.zip"]?.id.orEmpty(), rm = rf.md5, lf = noteFp(n, false),
            cf = repo.noteContentPrint(id), rc = r.content, d = false,
        )
        down++
        return true
    }

    private fun recordNote(id: String, rf: RemoteFile, r: RemoteNote) {
        val l = repo.syncLocal()
        val active = l.notes.firstOrNull { it.id == id }
        val loc = active ?: l.trashNotes.firstOrNull { it.note.id == id }?.note
        val del = active == null
        notes[id] = Rec(
            m = rf.id, c = byName["c-$id.zip"]?.id.orEmpty(), rm = rf.md5, lf = loc?.let { noteFp(it, del) } ?: "",
            cf = if (!del) repo.noteContentPrint(id) else notes[id]?.cf.orEmpty(), rc = r.content, d = del,
        )
    }

    private fun syncNote(id: String, loc: Note?, locDel: Boolean) {
        val st = notes[id]
        val s = status(id, loc, locDel)
        val rf = s.rf
        val cf = s.cf
        when {
            rf == null -> {
                if (loc != null && !locDel) pushNote(id, loc, false, cf, true, "") else notes.remove(id)
            }
            !s.localChanged && !s.remoteChanged -> Unit
            !s.remoteChanged -> {
                if (loc != null) pushNote(id, loc, locDel, cf, s.contentChanged, st?.rc.orEmpty())
                else readNote(rf).note?.let { pushNote(id, it, true, cf, false, st?.rc.orEmpty()) }
            }
            else -> {
                val r = readNote(rf)
                val rn = r.note ?: throw IOException("data catatan di Drive tidak terbaca")
                when {
                    r.deleted && (loc == null || locDel) -> recordNote(id, rf, r)
                    // Dihapus di sana tapi diubah di sini: tetap ada (dikirim lagi).
                    r.deleted && s.localChanged && st != null -> pushNote(id, loc!!, false, cf, true, st.rc)
                    r.deleted -> {
                        if (isOpen(id, loc)) return
                        repo.deleteNote(id)
                        recordNote(id, rf, r)
                        down++
                    }
                    // Belum pernah dicocokkan (misalnya kedua perangkat dipulihkan dari cadangan yang sama).
                    st == null && loc != null && !locDel -> when {
                        rn.updated == loc.updated -> recordNote(id, rf, r)
                        rn.updated > loc.updated -> applyNote(id, rf, r, null)
                        else -> pushNote(id, loc, false, cf, true, "")
                    }
                    !s.localChanged || loc == null || locDel -> applyNote(id, rf, r, st)
                    else -> conflict(id, loc, rf, r, st!!, cf, s.contentChanged)
                }
            }
        }
    }

    /** Catatan berubah di sini dan di perangkat lain sejak sinkron terakhir. */
    private fun conflict(id: String, loc: Note, rf: RemoteFile, r: RemoteNote, st: Rec, cf: String, contentChanged: Boolean) {
        val remote = r.note!!
        val remoteContentChanged = r.content != st.rc
        if (!contentChanged || !remoteContentChanged) {
            // Isinya hanya berubah di satu sisi: isi dari sisi itu, data (judul, buku, urutan) versi sini.
            if (remoteContentChanged) {
                if (isOpen(id, loc)) return
                val merged = loc.copy(updated = maxOf(loc.updated, remote.updated), pageCount = remote.pageCount)
                if (!applyNote(id, rf, r, st, merged)) return
                down--
                val n = repo.syncLocal().notes.firstOrNull { it.id == id } ?: return
                pushNote(id, n, false, repo.noteContentPrint(id), false, r.content)
            } else {
                pushNote(id, loc, false, cf, contentChanged, st.rc)
            }
            return
        }
        if (isOpen(id, loc) && loc.art.isNotEmpty()) return
        // Isinya diubah di dua perangkat: versi perangkat lain disimpan sebagai catatan terpisah, versi sini tetap.
        // Untuk gambar, salinannya juga karya terpisah di ruang gambar.
        val art = remote.art.isNotEmpty()
        val copyId = UUID.randomUUID().toString()
        val dir = fetchContent(id, art, copyId)
        if (dir != null) {
            val copy = remote.copy(
                id = copyId,
                bookId = loc.bookId,
                title = "${remote.title} (dari ${r.device})",
                pinned = false,
                art = if (art) "k" + System.currentTimeMillis().toString(36) + UUID.randomUUID().toString().take(4) else "",
            )
            onWriter { repo.installSyncedNote(copy, dir) }?.let { c ->
                conflicts++
                pushNote(copyId, c, false, repo.noteContentPrint(copyId), true, "")
            }
        }
        pushNote(id, loc, false, cf, true, st.rc)
    }

    companion object {
        const val STATE_FILE = "sinkron.json"
    }
}
