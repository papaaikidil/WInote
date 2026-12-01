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
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Collections
import java.util.UUID

/**
 * Sinkronisasi catatan lewat Google Drive: setiap perubahan diunggah beberapa detik setelah berhenti menulis
 * (dan saat catatan ditutup atau aplikasi ditinggalkan); saat aplikasi dibuka, perubahan dari perangkat lain
 * diunduh. Buku, sampul, dan font ikut; gambar dari ruang gambar belum.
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
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val mutex = Mutex()
    private var waitJob: Job? = null
    private var tickJob: Job? = null
    @Volatile private var again = false
    @Volatile private var started = false
    private lateinit var app: Context
    private val openNotes: MutableSet<String> = Collections.synchronizedSet(HashSet())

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
        )
        // Ada perubahan di pustaka: sinkron sebentar lagi (perubahan dari sinkron sendiri tidak dihitung).
        repo().appScope.launch {
            combine(repo().notes, repo().books) { n, b -> n to b }.drop(1).collect {
                if (!_state.value.busy) request(15_000)
            }
        }
    }

    /** Catatan sedang dibuka di layar: perubahan dari perangkat lain menunggu sampai catatan ditutup. */
    fun noteOpened(id: String) {
        openNotes.add(id)
    }

    fun noteClosed(id: String) {
        openNotes.remove(id)
        request(3_000)
    }

    /** Aplikasi tampil (ambil perubahan sekarang lalu tiap beberapa menit) atau ditinggalkan (kirim perubahan). */
    fun foreground(on: Boolean) {
        if (!started) return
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
        return _state.value.let { it.error ?: it.summary }
    }

    private suspend fun runOnce() = mutex.withLock {
        _state.update { it.copy(busy = true, error = null) }
        try {
            val store = store()
            if (store == null) {
                _state.update { it.copy(needsSignIn = true, error = "Perlu masuk lagi ke akun Google.") }
                return@withLock
            }
            val s = SyncEngine(app, repo(), store, openNotes.toSet()).run()
            val now = System.currentTimeMillis()
            val text = s.text()
            repo().prefs.edit().putLong("sync_last", now).putString("sync_summary", text).apply()
            _state.update { it.copy(last = now, summary = text, needsSignIn = false, error = null) }
            Log.i("WInoteSync", "selesai: $text")
        } catch (e: SyncAuthException) {
            _state.update { it.copy(needsSignIn = true, error = e.message) }
            Log.w("WInoteSync", "izin: ${e.message}")
        } catch (e: IOException) {
            val msg = if (e is SyncRemoteException) e.message else "Tidak bisa terhubung ke Google Drive. Periksa internet."
            _state.update { it.copy(error = msg) }
            Log.w("WInoteSync", "gagal: ${e.message}")
        } catch (e: Exception) {
            _state.update { it.copy(error = "Sinkron gagal: ${e.message ?: e.javaClass.simpleName}") }
            Log.e("WInoteSync", "galat", e)
            CrashLog.note("sinkron gagal: ${e.javaClass.simpleName}: ${e.message}")
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    private fun store(): RemoteStore? {
        testDir()?.let { return FolderStore(it) }
        val token = GoogleAuth.silentToken(app) ?: return null
        return DriveStore(token) { old -> GoogleAuth.refresh(app, old) }
    }

    /** Selesai masuk lewat layar Google: nyalakan sinkron dan langsung sinkron. */
    fun signedIn(token: String) {
        repo().appScope.launch {
            val email = DriveStore(token) { old -> GoogleAuth.refresh(app, old) }.accountEmail().orEmpty()
            repo().prefs.edit().putBoolean("sync_on", true).putString("sync_account", email).apply()
            _state.update { it.copy(on = true, account = email, needsSignIn = false, error = null) }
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
        repo().prefs.edit().putBoolean("sync_on", false).apply()
        _state.update { it.copy(on = false, error = null, needsSignIn = false) }
        repo().appScope.launch { mutex.withLock { File(repo().dataRoot, SyncEngine.STATE_FILE).delete() } }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}

/** Ringkasan satu kali sinkron. */
class SyncSummary(val up: Int, val down: Int, val conflicts: Int) {
    fun text(): String = when {
        up == 0 && down == 0 -> "Semua sudah sama"
        else -> listOfNotNull(
            if (up > 0) "$up terkirim" else null,
            if (down > 0) "$down diterima" else null,
            if (conflicts > 0) "$conflicts salinan bentrok" else null,
        ).joinToString(", ")
    }
}

/**
 * Satu kali sinkron. Di awan, tiap buku = "b-<id>.json", tiap catatan = data "n-<id>.json" (judul, buku, urutan,
 * dihapus atau tidak, versi isinya) + isi "c-<id>.zip" (halaman, gambar, PDF, rekaman). Sampul "s-<nama>", font
 * "f-<nama>". Untuk tiap buku/catatan dibandingkan keadaannya saat sinkron terakhir:
 * - hanya berubah di sini: dikirim; hanya berubah di awan: diterima;
 * - dihapus di satu sisi, diubah di sisi lain: yang diubah menang (tidak ada tulisan yang hilang);
 * - isi diubah di dua perangkat: versi perangkat lain disimpan sebagai catatan terpisah "(dari …)".
 */
private class SyncEngine(
    private val app: Context,
    private val repo: Repository,
    private val store: RemoteStore,
    private val open: Set<String>,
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
    private var device = ""
    /** Nama perangkat seperti di Pengaturan (misalnya "Xiaomi Pad 7"), untuk judul salinan bentrok. */
    private val deviceName = runCatching {
        android.provider.Settings.Global.getString(app.contentResolver, android.provider.Settings.Global.DEVICE_NAME)
    }.getOrNull()?.ifBlank { null } ?: Build.MODEL.orEmpty().ifBlank { "perangkat lain" }
    private val tmp = File(repo.dataRoot, ".sinkron")
    private var up = 0
    private var down = 0
    private var conflicts = 0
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
        } finally {
            save()
            tmp.deleteRecursively()
        }
        return SyncSummary(up, down, conflicts)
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
            val st = books[id]
            val rf = byName["b-$id.json"]
            val loc = active[id] ?: trashed[id]
            val locDel = id !in active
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
                    val rb = r.book ?: continue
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
        repo.fixSyncedShelf()
    }

    private fun syncCovers() {
        for (b in repo.syncLocal().books) {
            val cover = b.cover
            if (cover.isBlank() || !safe(cover)) continue
            val f = File(repo.coversFolder, cover)
            val name = "s-$cover"
            val rf = byName[name]
            if (rf == null && f.exists()) {
                byName[name] = store.putFile(name, null, "application/octet-stream", f)
            } else if (rf != null && !f.exists()) {
                store.getFile(rf.id, f)
            }
        }
    }

    private fun syncFonts() {
        val pattern = Regex("[A-Za-z0-9][A-Za-z0-9 _.-]{0,120}")
        var got = false
        val local = repo.fontsFolder.listFiles { f -> f.isFile && !f.name.endsWith(".tmp") }?.associateBy { it.name } ?: emptyMap()
        for ((n, f) in local) {
            if (!pattern.matches(n) || f.length() > 30L * 1024 * 1024) continue
            if (byName["f-$n"] == null) byName["f-$n"] = store.putFile("f-$n", null, "application/octet-stream", f)
        }
        for (n in idsWith("f-", "")) {
            if (!pattern.matches(n) || local.containsKey(n)) continue
            store.getFile(byName.getValue("f-$n").id, File(repo.fontsFolder, n))
            got = true
        }
        if (got) repo.refreshFonts()
    }

    // ---------------- catatan ----------------

    private class RemoteNote(val note: Note?, val deleted: Boolean, val content: String, val device: String)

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
    private fun fetchContent(id: String, into: String = id): File? {
        val cf = byName["c-$id.zip"] ?: return null
        val z = File(tmp, "$into.zip")
        store.getFile(cf.id, z)
        val dir = File(tmp, into)
        val ok = repo.unpackNoteZip(z, dir)
        z.delete()
        return if (ok) dir else null
    }

    /** Terima catatan dari awan (isi diunduh hanya bila versinya berbeda). [meta] = data yang dipakai (bawaan: dari awan). */
    private fun applyNote(id: String, rf: RemoteFile, r: RemoteNote, st: Rec?, meta: Note = r.note!!): Boolean {
        val hasDir = File(repo.noteDir(id), "pages.json").exists()
        val needContent = st == null || r.content != st.rc || !hasDir
        val dir = if (needContent) fetchContent(id) ?: (if (hasDir) null else return false) else null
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

    private fun syncNotes() {
        val local = repo.syncLocal()
        val active = local.notes.associateBy { it.id }
        val trashed = local.trashNotes.associate { it.note.id to it.note }
        val ids = LinkedHashSet<String>().apply {
            addAll(active.keys); addAll(trashed.keys); addAll(idsWith("n-", ".json")); addAll(notes.keys)
        }
        for (id in ids) {
            if (!safe(id)) continue
            val loc = active[id] ?: trashed[id]
            // Gambar dari ruang gambar belum ikut sinkron.
            if (loc != null && loc.art.isNotEmpty()) continue
            try {
                syncNote(id, loc, id !in active)
            } catch (e: IOException) {
                throw e
            } catch (e: Exception) {
                Log.e("WInoteSync", "catatan $id", e)
            }
            save()
        }
    }

    private fun syncNote(id: String, loc: Note?, locDel: Boolean) {
        val st = notes[id]
        val rf = byName["n-$id.json"]
        val lf = loc?.let { noteFp(it, locDel) }
        val cf = if (loc != null && !locDel) repo.noteContentPrint(id) else st?.cf.orEmpty()
        val contentChanged = loc != null && !locDel && (st == null || cf != st.cf)
        val localChanged = st == null || (loc != null && (lf != st.lf || contentChanged)) || (loc == null && !st.d)
        val remoteChanged = rf != null && (st == null || rf.md5 != st.rm)
        when {
            rf == null -> {
                if (loc != null && !locDel) pushNote(id, loc, false, cf, true, "") else notes.remove(id)
            }
            !localChanged && !remoteChanged -> Unit
            !remoteChanged -> {
                if (loc != null) pushNote(id, loc, locDel, cf, contentChanged, st?.rc.orEmpty())
                else readNote(rf).note?.let { pushNote(id, it, true, cf, false, st?.rc.orEmpty()) }
            }
            else -> {
                val r = readNote(rf)
                val rn = r.note ?: return
                if (rn.art.isNotEmpty()) return
                when {
                    r.deleted && (loc == null || locDel) -> recordNote(id, rf, r)
                    // Dihapus di sana tapi diubah di sini: tetap ada (dikirim lagi).
                    r.deleted && localChanged && st != null -> pushNote(id, loc!!, false, cf, true, st.rc)
                    r.deleted -> {
                        if (id in open) return
                        repo.deleteNote(id)
                        recordNote(id, rf, r)
                        down++
                    }
                    // Belum pernah dicocokkan (misalnya kedua perangkat dipulihkan dari cadangan yang sama).
                    st == null && loc != null && !locDel -> when {
                        rn.updated == loc.updated -> recordNote(id, rf, r)
                        rn.updated > loc.updated -> if (id !in open) applyNote(id, rf, r, null)
                        else -> pushNote(id, loc, false, cf, true, "")
                    }
                    !localChanged || loc == null || locDel -> if (id !in open) applyNote(id, rf, r, st)
                    else -> conflict(id, loc, rf, r, st!!, cf, contentChanged)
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
                if (id in open) return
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
        // Isinya diubah di dua perangkat: versi perangkat lain disimpan sebagai catatan terpisah, versi sini tetap.
        val copyId = UUID.randomUUID().toString()
        val dir = fetchContent(id, copyId)
        if (dir != null) {
            val copy = remote.copy(
                id = copyId,
                bookId = loc.bookId,
                title = "${remote.title} (dari ${r.device})",
                pinned = false,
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
