package id.hananote.data

import id.goresan.engine.Storage as ArtStorage
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import id.hananote.sheet.SheetException
import id.hananote.sheet.SheetFiles
import id.hananote.sheet.SheetLayout
import id.hananote.slide.PptxLayout
import id.hananote.slide.PptxReader
import id.hananote.slide.SlideException
import id.hananote.word.WImage
import id.hananote.word.WordException
import id.hananote.word.WordFiles
import id.hananote.word.WordLayout
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import id.hananote.ink.SoftMasks
import java.util.concurrent.Executors

/**
 * Semua data tersimpan di memori internal perangkat, jadi aplikasi berjalan penuh tanpa internet.
 *
 * hana/books.json            daftar buku (folder berbentuk buku)
 * hana/notes.json            daftar catatan
 * hana/notes/<id>/pages.json daftar lembar dalam satu catatan
 * hana/notes/<id>/<page>.bin goresan per lembar (biner, cepat dibaca)
 * hana/notes/<id>/thumb.png  sampul kecil catatan
 */
class Repository private constructor(context: Context) {

    private val appContext: Context = context.applicationContext

    /** Widget layar utama ikut diperbarui saat daftar catatan atau gambar kecilnya berubah. */
    private fun widgetsChanged() {
        runCatching { id.hananote.widget.HanaWidgets.refreshSoon(appContext) }
    }

    /**
     * Folder data. Uji (hanya APK debug): berkas files/uji.json {"root":"hana-B"} memakai folder lain, supaya satu
     * emulator bisa berpura-pura menjadi dua perangkat saat menguji sinkronisasi.
     */
    private val root = File(context.filesDir, testRootName(context)).apply { mkdirs() }

    init {
        applyTestRoots(context)
        id.hananote.ui.theme.LiquidScene.load(context.applicationContext)
    }
    private val notesRoot = File(root, "notes").apply { mkdirs() }
    private val booksFile = File(root, "books.json")
    private val notesFile = File(root, "notes.json")
    private val lock = Any()

    /** Lingkup kerja latar yang tetap hidup walau layar ditutup. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Semua penulisan berkas lewat satu jalur berurutan, supaya urutan simpan tidak tertukar. */
    val writeDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    val writeScope = CoroutineScope(SupervisorJob() + writeDispatcher)
    val prefs: SharedPreferences = context.getSharedPreferences("hana_prefs", Context.MODE_PRIVATE)

    private val _books = MutableStateFlow<List<Book>>(emptyList())
    val books: StateFlow<List<Book>> = _books.asStateFlow()

    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    private val _thumbsVersion = MutableStateFlow(0L)
    val thumbsVersion: StateFlow<Long> = _thumbsVersion.asStateFlow()

    // Isi Sampah (dideklarasikan sebelum init, karena init langsung memuatnya).
    private val trashFile = File(root, "trash.json")
    private val _trashNotes = MutableStateFlow<List<TrashedNote>>(emptyList())
    private val _trashBooks = MutableStateFlow<List<TrashedBook>>(emptyList())
    val trashNotes: StateFlow<List<TrashedNote>> = _trashNotes.asStateFlow()
    val trashBooks: StateFlow<List<TrashedBook>> = _trashBooks.asStateFlow()

    private fun loadTheme() = ThemeSettings(
        accent = runCatching { Accent.valueOf(prefs.getString("theme_accent", "HANA") ?: "HANA") }.getOrDefault(Accent.HANA),
        mode = runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", "SYSTEM") ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
        serifTitles = prefs.getBoolean("theme_serif", true),
        glass = prefs.getBoolean("theme_glass", true),
        glassClear = prefs.getInt("theme_glass_clear", 30),
        customAccent = prefs.getInt("theme_custom_accent", 0),
        textScale = prefs.getInt("theme_text_scale", 100).coerceIn(80, 140),
        // Gaya "Kaca" (kaca tanpa Liquid) sudah dihapus: yang dulu memakainya pindah ke Liquid Glass.
        liquid = prefs.getBoolean("theme_liquid", false) || prefs.getBoolean("theme_glass", true),
        liquidBlur = prefs.getInt("theme_liquid_blur", 24).coerceIn(0, 40),
        liquidShine = prefs.getInt("theme_liquid_shine", 80).coerceIn(0, 100),
        reduceClear = prefs.getBoolean("theme_reduce_clear", false),
        // Pindahan dari "Kaca": kaca bening, supaya warna templat tidak tiba-tiba muncul.
        liquidTint = prefs.getString("theme_liquid_tint", null) ?: if (prefs.getBoolean("theme_liquid", false)) "DAUN" else "BENING",
        liquidRefract = prefs.getInt("theme_liquid_refract", 2).coerceIn(0, 5),
        liquidSaver = prefs.getBoolean("theme_liquid_saver", true),
        liquidSee = prefs.getInt("theme_liquid_see", 70).coerceIn(0, 100),
        // Sebelum 0.1.234 satu slider mengatur tombol dan bilah sekaligus: bilah mulai dari nilai itu.
        liquidSeeBar = prefs.getInt("theme_liquid_see_bar", prefs.getInt("theme_liquid_see", 70)).coerceIn(0, 100),
        paperCorner = prefs.getInt("kertas_sudut", -1).coerceIn(-1, 100),
        paperRings = prefs.getInt("kertas_ring", -1).coerceIn(-1, 1),
        paperRibbon = prefs.getInt("kertas_pita", -1).coerceIn(-1, 1),
        paperClear = prefs.getInt("kertas_bening", 0).coerceIn(0, 30),
    )

    private val _theme = MutableStateFlow(loadTheme())
    val theme: StateFlow<ThemeSettings> = _theme.asStateFlow()

    // ---------- font ----------

    private val fontsDir = File(root, "fonts").apply { mkdirs() }

    private val _fonts = MutableStateFlow(scanFonts())
    /** Font bawaan ditambah font yang ditambahkan pengguna. */
    val fonts: StateFlow<List<FontEntry>> = _fonts.asStateFlow()

    private fun scanFonts(): List<FontEntry> {
        FontRegistry.dir = fontsDir
        val imported = (fontsDir.listFiles() ?: emptyArray())
            .filter { it.isFile && it.extension.lowercase() in setOf("ttf", "otf", "ttc") }
            .sortedBy { it.name.lowercase() }
            .map { FontEntry("file:" + it.name, it.nameWithoutExtension.replace('_', ' '), imported = true) }
        return FontRegistry.builtIn + imported
    }

    /** Hasil menambah font: font yang berhasil ditambahkan, atau [error] (siap ditampilkan) bila tidak ada. */
    class FontImport(val added: List<FontEntry>, val error: String?)

    /**
     * Tambahkan font dari berkas pilihan pengguna. Isinya dikenali dari bait awalnya, bukan dari nama berkas:
     * TTF/OTF/TTC, font web WOFF (diubah ke TTF/OTF), atau ZIP berisi font (lihat [id.goresan.engine.FontFiles]).
     * Tiap font diperiksa dulu bisa dibaca Android sebelum disimpan.
     */
    fun importFont(context: Context, uri: Uri): FontImport {
        val cr = context.contentResolver
        val display = runCatching {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: "Font"
        val input = runCatching { cr.openInputStream(uri) }.getOrNull()
            ?: return FontImport(emptyList(), "Berkas itu tidak bisa dibuka.")
        val bytes = input.use { id.goresan.engine.FontFiles.readLimited(it) }
            ?: return FontImport(emptyList(), "Berkas font terlalu besar (lebih dari 40 MB).")
        val fonts = try {
            id.goresan.engine.FontFiles.extract(display, bytes)
        } catch (e: id.goresan.engine.FontFiles.NotFont) {
            CrashLog.note("impor font gagal: $display, ${bytes.size} bait, awal ${id.goresan.engine.FontFiles.head(bytes)}: ${e.message}")
            return FontImport(emptyList(), e.message)
        }
        val saved = ArrayList<String>()
        for (f in fonts) {
            val safe = f.name.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifEmpty { "Font" }.replace(' ', '_')
            val ext = "." + f.ext
            var target = File(fontsDir, safe + ext)
            var k = 2
            while (target.exists()) target = File(fontsDir, "${safe}_$k$ext").also { k++ }
            runCatching { target.writeBytes(f.bytes) }.onFailure { target.delete(); return@onFailure }
            val ok = target.exists() && runCatching { android.graphics.Typeface.Builder(target).build() }.getOrNull() != null
            if (ok) saved.add(target.name) else target.delete()
        }
        _fonts.value = scanFonts()
        if (saved.isEmpty()) {
            CrashLog.note("impor font ditolak Android: $display, ${bytes.size} bait, awal ${id.goresan.engine.FontFiles.head(bytes)}")
            return FontImport(emptyList(), "Font ini tidak bisa dibaca Android. Berkasnya mungkin rusak atau tidak lengkap.")
        }
        val names = saved.map { "file:$it" }.toSet()
        return FontImport(_fonts.value.filter { it.id in names }, null)
    }

    fun deleteFont(entry: FontEntry) {
        if (!entry.imported) return
        File(fontsDir, entry.id.removePrefix("file:")).delete()
        FontRegistry.forget(entry.id)
        _fonts.value = scanFonts()
        // Hapus juga di Google Drive (dan perangkat lain), supaya tidak terunduh kembali.
        Sync.request(2_000)
    }

    fun setTheme(t: ThemeSettings) {
        _theme.value = t
        prefs.edit()
            .putString("theme_accent", t.accent.name)
            .putString("theme_mode", t.mode.name)
            .putBoolean("theme_serif", t.serifTitles)
            .putBoolean("theme_glass", t.glass)
            .putInt("theme_glass_clear", t.glassClear)
            .putInt("theme_custom_accent", t.customAccent)
            .putInt("theme_text_scale", t.textScale)
            .putBoolean("theme_liquid", t.liquid)
            .putInt("theme_liquid_blur", t.liquidBlur)
            .putInt("theme_liquid_shine", t.liquidShine)
            .putBoolean("theme_reduce_clear", t.reduceClear)
            .putString("theme_liquid_tint", t.liquidTint)
            .putInt("theme_liquid_refract", t.liquidRefract)
            .putBoolean("theme_liquid_saver", t.liquidSaver)
            .putInt("theme_liquid_see", t.liquidSee)
            .putInt("theme_liquid_see_bar", t.liquidSeeBar)
            .putInt("kertas_sudut", t.paperCorner)
            .putInt("kertas_ring", t.paperRings)
            .putInt("kertas_pita", t.paperRibbon)
            .putInt("kertas_bening", t.paperClear)
            .apply()
    }

    init {
        // Pemasangan baru (belum ada data apa pun): rak diisi buku contoh dan tampilan bawaannya.
        val fresh = !booksFile.exists() && !notesFile.exists() && !prefs.contains(DESIGN_STAMP)
        load()
        if (fresh && _books.value.isEmpty()) runCatching { seedSamples() }
        if (_books.value.isEmpty()) createBook("Buku Pertama", BookColors[0])
        purgeOldTrash()
    }

    // ---------- isi contoh untuk pemasangan baru ----------

    private fun seedSamples() {
        fun copy(path: String, out: File) = appContext.assets.open(path).use { i -> out.outputStream().use { i.copyTo(it) } }
        copy("contoh/latar.jpg", File(coversDir, "cov_contoh_latar.jpg"))
        // Foto kepala beranda bawaan; foto aslinya ikut disimpan supaya posisinya bisa diatur ulang.
        copy("contoh/kepala.jpg", headerFile(SAMPLE_HEADER))
        copy("contoh/kepala.jpg", headerOriginal)
        copy("fonts/caveat.ttf", File(fontsDir, "Caveat.ttf"))
        copy("fonts/patrickhand.ttf", File(fontsDir, "Patrick_Hand.ttf"))
        _fonts.value = scanFonts()
        SAMPLE_BOOKS.forEachIndexed { i, (file, title) ->
            copy("contoh/$file.jpg", File(coversDir, "cov_contoh_$file.jpg"))
            createBook(title, BookColors[i % BookColors.size], "cov_contoh_$file.jpg")
        }
        val look = mapOf(
            "kepala_beranda" to SAMPLE_HEADER,
            "latar_rak" to Backdrop(Backdrop.Kind.IMAGE, image = "cov_contoh_latar.jpg", dim = 10).encode(),
            "sapaan" to "Manfaatkanlah Waktu Mu",
            "sapaan_bawah" to "\"Ide tanpa eksekusi bagai gelembung busa yang mudah hilang\"",
            "huruf_sapaan" to "file:Caveat.ttf",
            "huruf_sapaan_bawah" to "file:Patrick_Hand.ttf",
            "huruf_judul_bagian" to "file:Caveat.ttf",
            "huruf_nama_buku" to "file:Patrick_Hand.ttf",
        )
        val white = listOf("warna_judul_bagian", "warna_nama_buku", "warna_info_buku")
        val e = prefs.edit()
        look.forEach { (k, v) -> e.putString(k, v) }
        white.forEach { e.putInt(it, -1) }
        e.putInt("ukuran_sapaan", 120)
        e.putInt("kepala_panjang", SAMPLE_HEAD_LENGTH)
        e.putBoolean("label_kaca", false)
        e.putBoolean("label_kaca_buku", true)
        // Seperti tampilan acuan: menu samping tablet tertutup dulu.
        e.putBoolean("rak_samping", false)
        e.putStringSet(SAMPLE_BOOK_IDS, _books.value.mapTo(HashSet()) { it.id })
        e.putStringSet(SAMPLE_KEYS, (look.keys + white + "ukuran_sapaan" + "kepala_panjang" + "label_kaca" + "label_kaca_buku").toHashSet())
        e.apply()
    }

    /** Perangkat baru yang masuk ke akun lama: tampilan contoh yang belum diubah dibuang, ikut tampilan di akun. */
    private fun forgetSampleLook() {
        val stamps = keyStamps()
        val keys = prefs.getStringSet(SAMPLE_KEYS, emptySet()).orEmpty().filter { stamps.optLong(it, 0L) == 0L }
        if (keys.isEmpty()) return
        val after = designValues()
        val e = prefs.edit()
        keys.forEach { after.remove(it); e.remove(it) }
        appliedDesign = after.toString()
        e.remove(SAMPLE_KEYS).commit()
        if ("kepala_beranda" in keys) {
            runCatching { headerFile(SAMPLE_HEADER).delete() }
            runCatching { headerOriginal.delete() }
        }
        headLength.value = prefs.getInt("kepala_panjang", 0).coerceIn(HEAD_LENGTH_MIN, HEAD_LENGTH_MAX)
        textColors.value = loadTextColors()
        textFonts.value = loadTextFonts()
        textSizes.value = loadTextSizes()
        shelfBackdrop.value = ""
        tileLabels.value = prefs.getBoolean("label_kaca", true)
        bookLabels.value = prefs.getBoolean("label_kaca_buku", prefs.getBoolean("label_kaca", true))
        designVersion.value = designVersion.value + 1
    }

    // ---------- sampah ----------

    /** Catatan di Sampah; [withBook] berisi id bukunya bila ikut terhapus bersama bukunya. */
    data class TrashedNote(val note: Note, val at: Long, val withBook: String? = null)
    /** [withBook]: ikut terhapus bersama buku induknya ini (dipulihkan/dihapus bersamanya). */
    data class TrashedBook(val book: Book, val at: Long, val withBook: String? = null)


    /** Pindahkan catatan ke Sampah (berkasnya tetap ada sampai Sampah dikosongkan). */
    fun deleteNote(id: String) = synchronized(lock) {
        val n = _notes.value.firstOrNull { it.id == id } ?: return@synchronized
        _notes.value = _notes.value.filter { it.id != id }
        _trashNotes.value = _trashNotes.value.filter { it.note.id != id } + TrashedNote(n, System.currentTimeMillis())
        saveNotes()
        saveTrash()
        widgetsChanged()
    }

    /** Pindahkan buku beserta semua catatannya (dan sub-bukunya) ke Sampah. */
    fun deleteBook(id: String) = synchronized(lock) {
        val b = _books.value.firstOrNull { it.id == id } ?: return@synchronized
        val now = System.currentTimeMillis()
        val subs = descendantBooks(_books.value, id)
        val gone = subs + id
        val inBook = _notes.value.filter { it.bookId in gone }
        val subBooks = _books.value.filter { it.id in subs }
        _notes.value = _notes.value.filter { it.bookId !in gone }
        _books.value = _books.value.filter { it.id !in gone }
        _trashNotes.value = _trashNotes.value + inBook.map { TrashedNote(it, now, withBook = it.bookId) }
        _trashBooks.value = _trashBooks.value.filter { it.book.id !in gone } + TrashedBook(b, now) +
            subBooks.map { TrashedBook(it, now, withBook = id) }
        saveNotes()
        saveBooks()
        saveTrash()
        if (_books.value.isEmpty()) createBook("Buku Pertama", BookColors[0])
        widgetsChanged()
    }

    /**
     * Kembalikan catatan dari Sampah ke bukunya; bila bukunya sudah tidak ada, ke buku pertama di rak.
     * Hasil: buku tempat catatan itu kembali.
     */
    fun restoreNote(id: String): String? = synchronized(lock) {
        val t = _trashNotes.value.firstOrNull { it.note.id == id } ?: return@synchronized null
        if (t.note.bookId.isEmpty()) {
            _trashNotes.value = _trashNotes.value.filter { it.note.id != id }
            _notes.value = _notes.value + t.note.copy(order = topNoteOrder(""), pinned = false)
            saveNotes()
            saveTrash()
            widgetsChanged()
            return@synchronized ""
        }
        val target = _books.value.firstOrNull { it.id == t.note.bookId }
            ?: shelfOrder(_books.value).firstOrNull()
            ?: createBook("Catatan", BookColors[0])
        val n = t.note.copy(bookId = target.id, order = topNoteOrder(target.id), pinned = false)
        _trashNotes.value = _trashNotes.value.filter { it.note.id != id }
        _notes.value = _notes.value + n
        saveNotes()
        saveTrash()
        _thumbsVersion.value = _thumbsVersion.value + 1
        widgetsChanged()
        target.id
    }

    /** Kembalikan buku beserta catatan dan sub-buku yang ikut terhapus bersamanya. */
    fun restoreBook(id: String) = synchronized(lock) {
        val t = _trashBooks.value.firstOrNull { it.book.id == id } ?: return@synchronized
        val subs = _trashBooks.value.filter { it.withBook == id }
        val ids = subs.mapTo(HashSet()) { it.book.id } + id
        val back = _trashNotes.value.filter { it.withBook in ids }.map { it.note }
        _trashBooks.value = _trashBooks.value.filter { it.book.id !in ids }
        _trashNotes.value = _trashNotes.value.filter { it.withBook !in ids }
        // Induknya sudah tidak ada: kembali langsung ke rak.
        val root = if (t.book.parent.isNotEmpty() && _books.value.none { it.id == t.book.parent }) t.book.copy(parent = "") else t.book
        _books.value = _books.value.filter { it.id !in ids } + root + subs.map { it.book }
        _notes.value = _notes.value.filter { n -> back.none { it.id == n.id } } + back
        saveBooks()
        saveNotes()
        saveTrash()
        _thumbsVersion.value = _thumbsVersion.value + 1
        widgetsChanged()
    }

    /** Hapus permanen satu catatan dari Sampah. */
    fun deleteNoteForever(id: String) = synchronized(lock) {
        val t = _trashNotes.value.firstOrNull { it.note.id == id } ?: return@synchronized
        purge(t.note)
        _trashNotes.value = _trashNotes.value.filter { it.note.id != id }
        saveTrash()
    }

    /** Hapus permanen buku dari Sampah, beserta catatan yang ikut terhapus bersamanya. */
    fun deleteBookForever(id: String) = synchronized(lock) {
        val t = _trashBooks.value.firstOrNull { it.book.id == id } ?: return@synchronized
        val subs = _trashBooks.value.filter { it.withBook == id }
        val ids = subs.mapTo(HashSet()) { it.book.id } + id
        _trashNotes.value.filter { it.withBook in ids }.forEach { purge(it.note) }
        _trashNotes.value = _trashNotes.value.filter { it.withBook !in ids }
        _trashBooks.value = _trashBooks.value.filter { it.book.id !in ids }
        saveTrash()
        dropCoverIfUnused(t.book.cover)
        subs.forEach { dropCoverIfUnused(it.book.cover) }
    }

    /** Kosongkan Sampah: semua isinya dihapus permanen. */
    fun emptyTrash() = synchronized(lock) {
        _trashNotes.value.forEach { purge(it.note) }
        val covers = _trashBooks.value.map { it.book.cover }
        _trashNotes.value = emptyList()
        _trashBooks.value = emptyList()
        saveTrash()
        covers.forEach { dropCoverIfUnused(it) }
    }

    /** Isi Sampah yang sudah lebih dari [TRASH_DAYS] hari dihapus permanen. */
    private fun purgeOldTrash() = synchronized(lock) {
        val limit = System.currentTimeMillis() - TRASH_DAYS * 24L * 3600_000L
        _trashBooks.value.filter { it.at < limit && it.withBook == null }.forEach { deleteBookForever(it.book.id) }
        _trashNotes.value.filter { it.at < limit && it.withBook == null }.forEach { deleteNoteForever(it.note.id) }
    }

    private fun dropCoverIfUnused(cover: String) {
        if (cover.isBlank()) return
        if (_books.value.any { it.cover == cover } || _trashBooks.value.any { it.book.cover == cover }) return
        coverFile(cover)?.delete()
    }

    private fun saveTrash() {
        val books = JSONArray()
        _trashBooks.value.forEach { t -> books.put(bookJson(t.book).put("at", t.at).apply { t.withBook?.let { put("withBook", it) } }) }
        val notes = JSONArray()
        _trashNotes.value.forEach { t ->
            notes.put(noteJson(t.note).put("at", t.at).apply { t.withBook?.let { put("withBook", it) } })
        }
        writeAtomic(trashFile, JSONObject().put("books", books).put("notes", notes).toString())
    }

    private fun loadTrash() {
        if (!trashFile.exists()) return
        runCatching {
            val o = JSONObject(trashFile.readText())
            val books = o.optJSONArray("books") ?: JSONArray()
            val notes = o.optJSONArray("notes") ?: JSONArray()
            _trashBooks.value = (0 until books.length()).mapNotNull { i ->
                books.optJSONObject(i)?.let { j -> bookFrom(j)?.let { TrashedBook(it, j.optLong("at"), j.optString("withBook", "").ifBlank { null }) } }
            }
            _trashNotes.value = (0 until notes.length()).mapNotNull { i ->
                notes.optJSONObject(i)?.let { j ->
                    noteFrom(j)?.let { TrashedNote(it, j.optLong("at"), j.optString("withBook", "").ifBlank { null }) }
                }
            }
        }
    }

    // ---------- buku ----------

    fun createBook(title: String, color: Int, cover: String = "", parent: String = ""): Book = synchronized(lock) {
        val now = System.currentTimeMillis()
        // Buku baru di ujung rak (atau di ujung sub-buku induknya).
        val order = (_books.value.maxOfOrNull { it.order } ?: 0L) + 1
        val p = parent.takeIf { id -> _books.value.any { it.id == id } }.orEmpty()
        val b = Book(UUID.randomUUID().toString(), title.ifBlank { "Buku baru" }, color, now, now, order = order, cover = cover, parent = p)
        _books.value = _books.value + b
        saveBooks()
        pruneCovers()
        b
    }

    /**
     * Pindahkan buku (beserta isinya) ke dalam buku [parent], atau ke rak bila [parent] kosong. Tidak bisa
     * dipindah ke dalam dirinya sendiri atau sub-bukunya. Hasil: berhasil dipindah.
     */
    fun moveBook(id: String, parent: String): Boolean = synchronized(lock) {
        val all = _books.value
        if (all.none { it.id == id }) return@synchronized false
        if (parent.isNotEmpty() && (parent == id || parent in descendantBooks(all, id) || all.none { it.id == parent })) return@synchronized false
        val order = (all.maxOfOrNull { it.order } ?: 0L) + 1
        _books.value = all.map { if (it.id == id) it.copy(parent = parent, order = order, updated = System.currentTimeMillis()) else it }
        saveBooks()
        true
    }

    fun updateBook(id: String, title: String, color: Int, cover: String? = null) = synchronized(lock) {
        _books.value = _books.value.map {
            if (it.id == id) it.copy(
                title = title.ifBlank { it.title }, color = color, updated = System.currentTimeMillis(),
                cover = cover ?: it.cover,
            ) else it
        }
        saveBooks()
        pruneCovers()
    }

    // ---------- gambar sampul buku ----------

    /** Getter (bukan nilai tetap) karena dipakai saat buku pertama dibuat di init, sebelum baris ini. */
    private val coversDir: File get() = File(root, "covers").apply { mkdirs() }

    fun coverFile(name: String): File? = name.takeIf { it.isNotBlank() && SAFE_NAME.matches(it) }?.let { File(coversDir, it) }

    /** Simpan gambar pilihan pengguna sebagai sampul (diperkecil). Hasil: nama berkas, atau null bila gagal. */
    fun importCover(context: Context, uri: Uri): String? {
        // Cukup besar untuk diperbesar saat diatur posisinya; hasil akhirnya diperkecil lagi.
        val bmp = decodeOriented(context, uri, 2000) ?: return null
        val name = saveBitmap(bmp, coversDir, "cov_")
        bmp.recycle()
        return name
    }

    /** Hapus gambar sampul yang tidak dipakai buku mana pun (misalnya dipilih lalu dibatalkan). */
    private fun pruneCovers() {
        val used = _books.value.mapTo(HashSet()) { it.cover }
        _trashBooks.value.forEach { used.add(it.book.cover) }
        _books.value.forEach { used.add(Backdrop.imageOf(it.backdrop)) }
        _trashBooks.value.forEach { used.add(Backdrop.imageOf(it.book.backdrop)) }
        _books.value.forEach { used.add(it.head); used.add(it.headOrig) }
        _trashBooks.value.forEach { used.add(it.book.head); used.add(it.book.headOrig) }
        used.add(Backdrop.imageOf(prefs.getString("latar_rak", "")))
        used.add(Backdrop.imageOf(prefs.getString("latar_tulis", "")))
        val old = System.currentTimeMillis() - 60 * 60 * 1000L
        coversDir.listFiles()?.forEach { f ->
            // Yang baru dipilih (dialog masih terbuka) dibiarkan dulu.
            if (f.isFile && f.name !in used && f.lastModified() < old) f.delete()
        }
    }

    /** Buang sampul yang tidak dipakai lagi sekarang juga (dipanggil saat dialog buku ditutup). */
    fun dropUnusedCover(name: String) = synchronized(lock) {
        if (name.isBlank() || _books.value.any { it.cover == name || Backdrop.imageOf(it.backdrop) == name } ||
            _trashBooks.value.any { it.book.cover == name || Backdrop.imageOf(it.book.backdrop) == name } ||
            Backdrop.imageOf(prefs.getString("latar_rak", "")) == name ||
            Backdrop.imageOf(prefs.getString("latar_tulis", "")) == name
        ) return@synchronized
        coverFile(name)?.delete()
    }

    /** Simpan urutan rak baru: [ids] berisi semua buku sesuai urutan yang tampil. */
    fun reorderBooks(ids: List<String>) = synchronized(lock) {
        val pos = ids.withIndex().associate { (i, id) -> id to i.toLong() }
        val extra = ids.size.toLong()
        _books.value = _books.value.map { b -> b.copy(order = pos[b.id] ?: (extra + b.order)) }
        saveBooks()
    }

    /** Sematkan buku di depan rak, atau lepaskan. Yang baru disematkan/dilepas ditaruh paling depan kelompoknya. */
    fun setBookPinned(id: String, pinned: Boolean) = synchronized(lock) {
        val first = (_books.value.filter { it.pinned == pinned && it.id != id }.minOfOrNull { it.order } ?: 0L) - 1
        _books.value = _books.value.map { if (it.id == id) it.copy(pinned = pinned, order = first) else it }
        saveBooks()
    }


    /** Kunci atau buka kunci buku (berlaku juga untuk isi dan sub-bukunya; ikut tersinkron). */
    fun setBookLocked(bookId: String, locked: Boolean) {
        synchronized(lock) {
            if (_books.value.none { it.id == bookId && it.locked != locked }) return
            _books.value = _books.value.map { if (it.id == bookId) it.copy(locked = locked) else it }
            saveBooks()
        }
        runCatching { id.hananote.widget.HanaWidgets.refreshAll(appContext) }
        Sync.request(2_000)
    }

    /** Buku yang dikunci di jalur [bookId] (buku itu sendiri dan buku-buku induknya). */
    fun lockedBooksFor(bookId: String, books: List<Book> = _books.value): List<String> {
        val all = books.associateBy { it.id }
        val out = ArrayList<String>()
        var cur = all[bookId]
        var guard = 0
        while (cur != null && guard++ < 32) {
            if (cur.locked) out.add(cur.id)
            cur = cur.parent.takeIf { it.isNotEmpty() }?.let { all[it] }
        }
        return out
    }

    /** Catatan ini terkunci, sendiri atau karena bukunya dikunci. */
    fun lockedNote(n: Note): Boolean = n.locked || lockedBooksFor(n.bookId).isNotEmpty()

    /** Latar di dalam buku ([Backdrop]); kosong = sama dengan latar rak. */
    fun setBookBackdrop(bookId: String, spec: String) {
        synchronized(lock) {
            val old = _books.value.firstOrNull { it.id == bookId } ?: return
            if (old.backdrop == spec) return
            _books.value = _books.value.map { if (it.id == bookId) it.copy(backdrop = spec) else it }
            saveBooks()
        }
        Sync.request(2_000)
    }

    /** Latar rak (layar utama) di perangkat ini. */
    val shelfBackdrop = MutableStateFlow(prefs.getString("latar_rak", "").orEmpty())

    /** Latar layar menulis (di sekitar kertas), satu untuk semua catatan; "" = meja abu-abu bawaan. */
    val writeBackdrop = MutableStateFlow(prefs.getString("latar_tulis", "").orEmpty())

    fun setWriteBackdrop(spec: String) {
        prefs.edit().putString("latar_tulis", spec).apply()
        writeBackdrop.value = spec
    }

    fun setShelfBackdrop(spec: String) {
        prefs.edit().putString("latar_rak", spec).apply()
        shelfBackdrop.value = spec
    }

    // ---------- pengaturan tampilan (ikut sinkron antarperangkat) ----------

    /** Pengaturan tampilan yang ikut Google Drive: tema, latar rak, kepala beranda, sapaan, kisi/daftar. */
    private val designKeys = listOf(
        "theme_accent", "theme_mode", "theme_serif", "theme_glass", "theme_glass_clear", "theme_custom_accent",
        "theme_liquid", "theme_liquid_blur", "theme_liquid_shine", "theme_liquid_tint", "theme_liquid_refract", "theme_liquid_see", "theme_liquid_see_bar",
        "theme_text_scale", "theme_reduce_clear", "tray_compact", "label_kaca",
        "editor_kaca_warna", "editor_kaca_see", "editor_kaca_blur", "editor_kaca_kilau", "editor_kaca_bias",
        "buku_kaca_warna", "buku_kaca_see", "buku_kaca_blur", "buku_kaca_kilau", "buku_kaca_bias", "label_kaca_buku",
        "kertas_sudut", "kertas_ring", "kertas_pita", "kertas_bening",
        "paper_tpl", "paper_size", "paper_land", "paper_color", "paper_custom_w", "paper_custom_h",
        "latar_rak", "latar_tulis", "kepala_beranda", "kepala_potong", "sapaan", "sapaan_bawah", "rak_daftar", STICKER_THEMES,
        "kepala_panjang", "kepala_panjang_buku", "bar_baca_bening", "bar_baca_kilau",
    ) + TEXT_COLOR_KEYS + TEXT_FONT_KEYS + TEXT_SIZE_KEYS

    /** Warna tulisan di beranda dan daftar catatan (kunci → ARGB; tidak ada atau 0 = bawaan tema). */
    val textColors = MutableStateFlow(loadTextColors())

    private fun loadTextColors(): Map<String, Int> =
        TEXT_COLOR_KEYS.associateWith { prefs.getInt(it, 0) }.filterValues { it != 0 }

    fun setTextColor(key: String, argb: Int) {
        if (key !in TEXT_COLOR_KEYS) return
        if (argb == 0) prefs.edit().remove(key).apply() else prefs.edit().putInt(key, argb).apply()
        textColors.value = loadTextColors()
    }

    /** Kembalikan gaya tulisan [keys] (kunci warna; huruf dan ukurannya ikut), atau semuanya bila null. */
    fun resetTextColors(keys: Collection<String>? = null) {
        val e = prefs.edit()
        val all = if (keys == null) TEXT_COLOR_KEYS + TEXT_FONT_KEYS + TEXT_SIZE_KEYS
            else keys.flatMap { listOf(it, fontKeyFor(it), sizeKeyFor(it)) }.filter { it.isNotEmpty() }
        for (k in all) e.remove(k)
        e.apply()
        textColors.value = loadTextColors()
        textFonts.value = loadTextFonts()
        textSizes.value = loadTextSizes()
    }

    /** Ukuran tulisan di beranda, daftar catatan, dan menu samping (kunci → persen; tidak ada = 100). */
    val textSizes = MutableStateFlow(loadTextSizes())

    private fun loadTextSizes(): Map<String, Int> =
        TEXT_SIZE_KEYS.associateWith { prefs.getInt(it, 100) }.filterValues { it != 100 }

    fun setTextSize(key: String, percent: Int) {
        if (key !in TEXT_SIZE_KEYS) return
        val v = percent.coerceIn(60, 200)
        if (v == 100) prefs.edit().remove(key).apply() else prefs.edit().putInt(key, v).apply()
        textSizes.value = loadTextSizes()
    }

    /** Huruf (font) tulisan di beranda dan daftar catatan (kunci → id font; tidak ada = bawaan tema). */
    val textFonts = MutableStateFlow(loadTextFonts())

    private fun loadTextFonts(): Map<String, String> =
        TEXT_FONT_KEYS.associateWith { prefs.getString(it, "").orEmpty() }.filterValues { it.isNotEmpty() }

    fun setTextFont(key: String, id: String) {
        if (key !in TEXT_FONT_KEYS) return
        if (id.isEmpty()) prefs.edit().remove(key).apply() else prefs.edit().putString(key, id).apply()
        textFonts.value = loadTextFonts()
    }

    /** Naik setiap kali pengaturan tampilan diganti dari perangkat lain (layar membaca ulang pengaturannya). */
    val designVersion = MutableStateFlow(0)

    /** Gaya kaca khusus layar menulis dan Mode baca (titik tiga di layar menulis). */
    val editorGlass = MutableStateFlow(loadEditorGlass())

    private fun loadEditorGlass(): EditorGlass = loadLevelGlass("editor_kaca")

    /**
     * Gaya kaca satu tingkat (layar menulis "editor_kaca", daftar catatan "buku_kaca"). Nilai yang belum pernah diatur
     * diambil sekali dari Tampilan aplikasi (warna: Bening, seperti sebelumnya).
     */
    private fun loadLevelGlass(p: String): EditorGlass {
        val t = _theme.value
        fun int(k: String, dflt: Int, range: IntRange) = prefs.getInt(k, -1).let { if (it < 0) dflt else it }.coerceIn(range)
        return EditorGlass(
            tint = prefs.getString("${p}_warna", "").orEmpty().ifEmpty { "BENING" },
            see = int("${p}_see", t.liquidSee, 0..100),
            blur = int("${p}_blur", t.liquidBlur, 0..40),
            shine = int("${p}_kilau", t.liquidShine, 0..100),
            refract = int("${p}_bias", t.liquidRefract, 0..5),
        )
    }

    private fun saveLevelGlass(p: String, g: EditorGlass) {
        prefs.edit()
            .putString("${p}_warna", g.tint).putInt("${p}_see", g.see).putInt("${p}_blur", g.blur)
            .putInt("${p}_kilau", g.shine).putInt("${p}_bias", g.refract)
            .apply()
    }

    fun setEditorGlass(g: EditorGlass) {
        saveLevelGlass("editor_kaca", g)
        editorGlass.value = g
    }

    /** Gaya kaca daftar catatan (titik tiga di dalam buku), untuk semua buku. */
    val bookGlass = MutableStateFlow(loadLevelGlass("buku_kaca"))

    fun setBookGlass(g: EditorGlass) {
        saveLevelGlass("buku_kaca", g)
        bookGlass.value = g
    }

    /**
     * Panjang foto kepala, dalam persen dari ukuran biasanya: plus = foto memanjang ke bawah di belakang isi (isi tidak bergeser),
     * minus = lebih pendek (memudar lebih cepat). Beranda dan daftar catatan masing-masing sendiri.
     */
    val headLength = MutableStateFlow(prefs.getInt("kepala_panjang", 0).coerceIn(HEAD_LENGTH_MIN, HEAD_LENGTH_MAX))
    /** Bar kemajuan membaca: beningnya tabung kaca dan kuatnya kilap (0..100). */
    val readBarClear = MutableStateFlow(prefs.getInt("bar_baca_bening", 70).coerceIn(0, 100))
    val readBarShine = MutableStateFlow(prefs.getInt("bar_baca_kilau", 80).coerceIn(0, 100))

    fun setReadBarGlass(clear: Int, shine: Int) {
        val c = clear.coerceIn(0, 100)
        val k = shine.coerceIn(0, 100)
        prefs.edit().putInt("bar_baca_bening", c).putInt("bar_baca_kilau", k).apply()
        readBarClear.value = c
        readBarShine.value = k
    }

    val bookHeadLength = MutableStateFlow(prefs.getInt("kepala_panjang_buku", 0).coerceIn(HEAD_LENGTH_MIN, HEAD_LENGTH_MAX))

    fun setHeadLength(v: Int) {
        val x = v.coerceIn(HEAD_LENGTH_MIN, HEAD_LENGTH_MAX)
        if (x == 0) prefs.edit().remove("kepala_panjang").apply() else prefs.edit().putInt("kepala_panjang", x).apply()
        headLength.value = x
    }

    fun setBookHeadLength(v: Int) {
        val x = v.coerceIn(HEAD_LENGTH_MIN, HEAD_LENGTH_MAX)
        if (x == 0) prefs.edit().remove("kepala_panjang_buku").apply() else prefs.edit().putInt("kepala_panjang_buku", x).apply()
        bookHeadLength.value = x
    }

    /** Label kaca di bawah sampul catatan di dalam buku (terpisah dari label buku di beranda). */
    val bookLabels = MutableStateFlow(prefs.getBoolean("label_kaca_buku", prefs.getBoolean("label_kaca", true)))

    fun setBookLabels(on: Boolean) {
        prefs.edit().putBoolean("label_kaca_buku", on).apply()
        bookLabels.value = on
    }

    init {
        // Sekali saja: layar menulis dan daftar catatan mendapat salinan gaya kaca sendiri, lalu terpisah dari beranda.
        if (!prefs.contains("editor_kaca_blur")) runCatching { setEditorGlass(editorGlass.value) }
        if (!prefs.contains("buku_kaca_blur")) runCatching { setBookGlass(bookGlass.value) }
        if (!prefs.contains("label_kaca_buku")) runCatching { setBookLabels(bookLabels.value) }
    }

    /** Liquid Glass: judul dan keterangan di bawah sampul buku dan catatan diberi label kaca (terbaca di atas foto latar). */
    val tileLabels = MutableStateFlow(prefs.getBoolean("label_kaca", true))

    fun setTileLabels(on: Boolean) {
        prefs.edit().putBoolean("label_kaca", on).apply()
        tileLabels.value = on
    }

    /** Foto latar (beranda atau layar menulis) baru selesai diunduh: layar yang memakainya memuat ulang gambarnya. */
    fun backdropFilesArrived() {
        designVersion.value = designVersion.value + 1
    }

    /** Isi pengaturan tampilan yang terakhir diterima dari awan; perubahan sama tidak dihitung perubahan baru. */
    @Volatile private var appliedDesign = ""

    private fun designValues(): JSONObject {
        val all = prefs.all
        val v = JSONObject()
        for (k in designKeys) all[k]?.let { v.put(k, it) }
        return v
    }

    /** Waktu ubah tiap pengaturan tampilan di perangkat ini (kunci → ms); 0/tidak ada = belum pernah diubah. */
    private fun keyStamps(): JSONObject =
        runCatching { JSONObject(prefs.getString(DESIGN_KEY_STAMPS, null) ?: "{}") }.getOrElse { JSONObject() }

    private val designListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key !in designKeys) return@OnSharedPreferenceChangeListener
        if (designValues().toString() == appliedDesign) return@OnSharedPreferenceChangeListener
        val now = System.currentTimeMillis()
        val ks = keyStamps().put(key, now)
        prefs.edit().putString(DESIGN_KEY_STAMPS, ks.toString()).putLong(DESIGN_STAMP, now).apply()
        Sync.request(4_000)
    }

    init {
        if (!prefs.contains(DESIGN_STAMP)) {
            // Pertama kali: perangkat yang sudah memasang foto latar beranda dianggap paling baru.
            val head = prefs.getString("kepala_beranda", "").orEmpty()
            val f = if (head.isNotEmpty()) File(appContext.filesDir, head) else null
            prefs.edit().putLong(DESIGN_STAMP, if (f != null && f.exists()) f.lastModified() else 1L).apply()
        }
        if (!prefs.contains(DESIGN_KEY_STAMPS)) {
            // Versi sebelumnya hanya punya satu waktu untuk semua: pakai untuk setiap pengaturan yang sudah diisi.
            val base = prefs.getLong(DESIGN_STAMP, 1L)
            val ks = JSONObject()
            val samples = prefs.getStringSet(SAMPLE_KEYS, emptySet()).orEmpty()
            for (k in designKeys) if (prefs.contains(k) && k !in samples) ks.put(k, base)
            prefs.edit().putString(DESIGN_KEY_STAMPS, ks.toString()).apply()
        }
        prefs.registerOnSharedPreferenceChangeListener(designListener)
    }

    /** Waktu pengaturan tampilan di perangkat ini terakhir diubah. */
    fun designStamp(): Long = prefs.getLong(DESIGN_STAMP, 0L)

    fun designJson(): JSONObject {
        val ks = keyStamps()
        val t = JSONObject()
        for (k in designKeys) ks.optLong(k, 0L).takeIf { it > 0 }?.let { t.put(k, it) }
        return JSONObject().put("stamp", designStamp()).put("v", designValues()).put("t", t)
    }

    /** Ringkasan isi pengaturan tampilan (nilai dan waktu tiap kunci) untuk membandingkan dua versi. */
    fun designSignature(o: JSONObject?): String {
        if (o == null) return ""
        val v = o.optJSONObject("v") ?: JSONObject()
        val t = o.optJSONObject("t")
        val sb = StringBuilder()
        for (k in designKeys) sb.append(k).append('=').append(v.opt(k)?.toString() ?: "").append('@').append(t?.optLong(k, 0L) ?: -1L).append(';')
        return sb.toString()
    }

    /**
     * Gabungkan pengaturan tampilan dari awan dengan milik perangkat ini, per pengaturan: yang terakhir diubah menang.
     * Hasil: tampilan gabungan, dan apakah perangkat ini perlu memakainya (ada yang berubah di sini).
     */
    fun mergeDesign(remote: JSONObject?): Pair<JSONObject, Boolean> {
        val lv = designValues()
        val lt = keyStamps()
        val rv = remote?.optJSONObject("v") ?: JSONObject()
        val rt = remote?.optJSONObject("t")
        val rBase = remote?.optLong("stamp", 0L) ?: 0L
        val mv = JSONObject()
        val mt = JSONObject()
        var changed = false
        var top = designStamp()
        for (k in designKeys) {
            val ls = lt.optLong(k, 0L)
            // Versi lama di awan tidak punya waktu per pengaturan: pakai waktu keseluruhannya untuk yang ada isinya.
            val rs = if (remote == null) 0L else if (rt != null) rt.optLong(k, 0L) else if (rv.has(k)) rBase else 0L
            if (rs > ls) {
                if (rv.has(k)) mv.put(k, rv.get(k))
                mt.put(k, rs)
                if ((lv.opt(k)?.toString() ?: "") != (rv.opt(k)?.toString() ?: "")) changed = true
                if (rs > top) top = rs
            } else {
                if (lv.has(k)) mv.put(k, lv.get(k))
                if (ls > 0) mt.put(k, ls)
            }
        }
        return JSONObject().put("stamp", top).put("v", mv).put("t", mt) to changed
    }

    /** Berkas foto kepala beranda di perangkat ini (potongan yang tampil, dan foto aslinya). */
    fun headerFile(name: String): File = File(appContext.filesDir, name)
    val headerOriginal: File get() = File(appContext.filesDir, "kepala_asli.jpg")

    /** Pakai pengaturan tampilan dari perangkat lain (berkas fotonya sudah diunduh lebih dulu). */
    fun applyDesign(o: JSONObject) {
        val v = o.optJSONObject("v") ?: return
        val oldHead = prefs.getString("kepala_beranda", "").orEmpty()
        val e = prefs.edit()
        for (k in designKeys) {
            if (!v.has(k)) { e.remove(k); continue }
            when (val x = v.get(k)) {
                is Boolean -> e.putBoolean(k, x)
                is Number -> e.putInt(k, x.toInt())
                else -> e.putString(k, x.toString())
            }
        }
        e.putLong(DESIGN_STAMP, o.optLong("stamp", System.currentTimeMillis()))
        o.optJSONObject("t")?.let { t ->
            // Waktu per pengaturan ikut yang dipakai (yang tidak ada di sini tetap dari perangkat ini).
            val ks = keyStamps()
            for (k in designKeys) if (t.has(k)) ks.put(k, t.optLong(k, 0L))
            e.putString(DESIGN_KEY_STAMPS, ks.toString())
        }
        appliedDesign = JSONObject(v.toString()).let { applied ->
            // Bentuk yang sama dengan designValues() setelah ditulis (urutan kunci mengikuti daftar).
            val out = JSONObject()
            for (k in designKeys) if (applied.has(k)) out.put(k, applied.get(k))
            out.toString()
        }
        e.commit()
        appliedDesign = designValues().toString()
        val newHead = prefs.getString("kepala_beranda", "").orEmpty()
        if (oldHead.isNotEmpty() && oldHead != newHead) runCatching { headerFile(oldHead).delete() }
        if (newHead.isEmpty()) runCatching { headerOriginal.delete() }
        _theme.value = loadTheme()
        textColors.value = loadTextColors()
        textFonts.value = loadTextFonts()
        textSizes.value = loadTextSizes()
        shelfBackdrop.value = prefs.getString("latar_rak", "").orEmpty()
        writeBackdrop.value = prefs.getString("latar_tulis", "").orEmpty()
        tileLabels.value = prefs.getBoolean("label_kaca", true)
        editorGlass.value = loadEditorGlass()
        bookGlass.value = loadLevelGlass("buku_kaca")
        bookLabels.value = prefs.getBoolean("label_kaca_buku", prefs.getBoolean("label_kaca", true))
        headLength.value = prefs.getInt("kepala_panjang", 0).coerceIn(HEAD_LENGTH_MIN, HEAD_LENGTH_MAX)
        bookHeadLength.value = prefs.getInt("kepala_panjang_buku", 0).coerceIn(HEAD_LENGTH_MIN, HEAD_LENGTH_MAX)
        readBarClear.value = prefs.getInt("bar_baca_bening", 70).coerceIn(0, 100)
        readBarShine.value = prefs.getInt("bar_baca_kilau", 80).coerceIn(0, 100)
        _stickerThemes.value = loadStickerThemes()
        designVersion.value = designVersion.value + 1
    }

    /** Simpan gambar yang sudah dipotong (sampul atau latar). Hasil: nama berkas. */
    fun saveCoverBitmap(bmp: Bitmap, prefix: String = "cov_"): String = saveBitmap(bmp, coversDir, prefix)

    // ---------- latar tersimpan (foto latar dan foto kepala yang pernah dipakai, untuk dipakai ulang) ----------

    /** Foto asli (diperkecil) yang pernah dipilih untuk latar atau foto kepala; ikut sinkron dan cadangan. */
    private val savedBackdropDir: File get() = File(root, "galeri_latar").apply { mkdirs() }
    val savedBackdropFolder: File get() = savedBackdropDir

    private val _savedBackdrops = MutableStateFlow<List<String>>(emptyList())
    /** Nama berkas latar tersimpan, yang terakhir dipakai atau ditambahkan di depan. */
    val savedBackdrops: StateFlow<List<String>> = _savedBackdrops.asStateFlow()

    private fun scanSavedBackdrops(): List<String> =
        (savedBackdropDir.listFiles() ?: emptyArray())
            .filter { it.isFile && SAFE_NAME.matches(it.name) && (it.name.endsWith(".jpg") || it.name.endsWith(".png")) }
            .sortedByDescending { it.lastModified() }
            .map { it.name }

    fun refreshSavedBackdrops() { _savedBackdrops.value = scanSavedBackdrops() }

    fun savedBackdropFile(name: String): File? =
        name.takeIf { SAFE_NAME.matches(it) }?.let { File(savedBackdropDir, it) }?.takeIf { it.isFile }

    private fun contentHash(input: java.io.InputStream): String {
        val md = java.security.MessageDigest.getInstance("SHA-1")
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
        return md.digest().take(10).joinToString("") { "%02x".format(it) }
    }

    /**
     * Tambah foto dari galeri HP ke latar tersimpan (diperkecil, diputar sesuai arah foto). Foto yang sama tidak
     * disimpan dua kali: namanya dari isi berkasnya, jadi hanya dipindah ke depan. Hasil: nama berkas, atau null.
     */
    fun addSavedBackdrop(context: Context, uri: Uri): String? {
        val hash = runCatching { context.contentResolver.openInputStream(uri)?.use { contentHash(it) } }.getOrNull() ?: return null
        val name = "gl_$hash.jpg"
        val f = File(savedBackdropDir, name)
        if (f.isFile) {
            f.setLastModified(System.currentTimeMillis())
        } else {
            var bmp = decodeOriented(context, uri, 2400) ?: return null
            if (bmp.hasAlpha()) {
                // Latar selalu foto tanpa tembus pandang: bagian bening diberi alas putih.
                val flat = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
                android.graphics.Canvas(flat).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(bmp, 0f, 0f, null) }
                bmp.recycle()
                bmp = flat
            }
            val tmp = File(savedBackdropDir, "$name.tmp")
            FileOutputStream(tmp).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            bmp.recycle()
            if (!tmp.renameTo(f)) { tmp.delete(); return null }
        }
        refreshSavedBackdrops()
        Sync.request(3_000)
        return name
    }

    /** Salin berkas latar yang sudah ada di aplikasi ke latar tersimpan (apa adanya). */
    private fun addSavedBackdropFile(src: File) {
        if (!src.isFile || src.length() > 25L * 1024 * 1024) return
        val hash = src.inputStream().use { contentHash(it) }
        val ext = if (src.name.endsWith(".png")) ".png" else ".jpg"
        val f = File(savedBackdropDir, "gl_$hash$ext")
        if (!f.exists()) src.copyTo(f)
    }

    /** Pakai ulang foto tersimpan: dipindah ke depan daftar. */
    fun touchSavedBackdrop(name: String) {
        savedBackdropFile(name)?.setLastModified(System.currentTimeMillis())
        refreshSavedBackdrops()
    }

    /** Salinan sementara foto tersimpan (untuk diatur posisinya; salinannya boleh dihapus setelah dipakai). */
    fun savedBackdropCopy(name: String): File? {
        val src = savedBackdropFile(name) ?: return null
        val out = File(appContext.cacheDir, "latar_pilih_${System.currentTimeMillis()}.jpg")
        return runCatching { src.copyTo(out, overwrite = true) }.getOrNull()
    }

    /** Hapus dari latar tersimpan. Latar dan foto kepala yang sedang dipakai tidak berubah (berkasnya sendiri-sendiri). */
    fun deleteSavedBackdrop(name: String) {
        savedBackdropFile(name)?.delete()
        refreshSavedBackdrops()
        Sync.request(3_000)
    }

    /**
     * Baca daftar latar tersimpan (di utas latar). Sekali saja: latar dan foto kepala yang sedang dipakai di beranda,
     * di dalam buku, dan di layar menulis ikut dimasukkan, supaya bisa dipakai ulang.
     */
    fun prepareSavedBackdrops() {
        if (!prefs.getBoolean(SAVED_BACKDROPS_SEEDED, false)) {
            val srcs = LinkedHashSet<File>()
            fun cover(n: String) { coverFile(n)?.takeIf { it.isFile }?.let { srcs.add(it) } }
            cover(Backdrop.imageOf(prefs.getString("latar_rak", "")))
            cover(Backdrop.imageOf(prefs.getString("latar_tulis", "")))
            _books.value.forEach { b ->
                cover(Backdrop.imageOf(b.backdrop))
                cover(b.headOrig.ifBlank { b.head })
            }
            val head = prefs.getString("kepala_beranda", "").orEmpty()
            when {
                headerOriginal.isFile -> srcs.add(headerOriginal)
                head.isNotEmpty() && SAFE_NAME.matches(head) && headerFile(head).isFile -> srcs.add(headerFile(head))
            }
            srcs.forEach { runCatching { addSavedBackdropFile(it) } }
            prefs.edit().putBoolean(SAVED_BACKDROPS_SEEDED, true).apply()
            if (srcs.isNotEmpty()) Sync.request(3_000)
        }
        refreshSavedBackdrops()
    }

    // ---------- catatan ----------

    fun note(id: String): Note? = _notes.value.firstOrNull { it.id == id }

    fun createNote(
        bookId: String,
        title: String,
        widthPt: Float,
        heightPt: Float,
        template: PaperTemplate,
        paperColor: Int,
    ): Note = synchronized(lock) {
        val now = System.currentTimeMillis()
        val note = Note(UUID.randomUUID().toString(), bookId, title.ifBlank { "Catatan" }, now, now, 1, order = topNoteOrder(bookId))
        val page = PageMeta(UUID.randomUUID().toString(), widthPt, heightPt, template, paperColor)
        File(notesRoot, note.id).mkdirs()
        writePages(note.id, listOf(page))
        _notes.value = _notes.value + note
        saveNotes()
        touchBook(bookId, now)
        widgetsChanged()
        note
    }

    /**
     * Catatan baru dari widget: kertas seperti pilihan terakhir saat membuat catatan, di buku yang terakhir
     * dipakai (atau buku pertama di rak; bila belum ada buku, dibuatkan).
     */
    fun createQuickNote(bookId: String? = null, titlePrefix: String = "Catatan "): Note {
        // [bookId] kosong = catatan cepat yang belum dimasukkan ke buku.
        val book = if (bookId == "") null else (_books.value.firstOrNull { it.id == bookId } ?: _notes.value.maxByOrNull { it.updated }?.bookId?.let { id -> _books.value.firstOrNull { it.id == id } }
            ?: shelfOrder(_books.value).firstOrNull()
            ?: createBook("Catatan", BookColors[0]))
        val target = if (bookId == "") "" else book!!.id
        val size = runCatching { PaperSize.valueOf(prefs.getString("paper_size", "A4") ?: "A4") }.getOrNull()
        val land = prefs.getBoolean("paper_land", false)
        fun mm(key: String) = (prefs.getString(key, "200") ?: "200").trim().replace(',', '.').toFloatOrNull()
            ?.takeIf { it >= PaperSize.CUSTOM_MIN_MM && it <= PaperSize.CUSTOM_MAX_MM }
        val w = size?.widthPt(land) ?: mm("paper_custom_w")?.let { PaperSize.mmToPt(it) } ?: PaperSize.A4.widthPt(false)
        val h = size?.heightPt(land) ?: mm("paper_custom_h")?.let { PaperSize.mmToPt(it) } ?: PaperSize.A4.heightPt(false)
        val tpl = runCatching { PaperTemplate.valueOf(prefs.getString("paper_tpl", "LINED") ?: "LINED") }.getOrDefault(PaperTemplate.LINED)
        val color = prefs.getInt("paper_color", PaperColors[0].second)
        val title = titlePrefix + java.text.SimpleDateFormat("d MMM", java.util.Locale.forLanguageTag("id-ID")).format(System.currentTimeMillis())
        return createNote(target, title, w, h, tpl, color)
    }

    /**
     * Salin PDF ke folder catatan dan baca ukuran halamannya. Hasil: nama berkas dan ukuran tiap
     * halaman (poin), atau null bila PDF tidak bisa dibuka (misalnya rusak atau berkata sandi).
     */
    fun importPdf(context: Context, noteId: String, uri: Uri): Pair<String, List<Pair<Float, Float>>>? {
        val dir = noteDir(noteId).apply { mkdirs() }
        val name = "doc_" + UUID.randomUUID().toString() + ".pdf"
        val f = File(dir, name)
        val ok = context.contentResolver.openInputStream(uri)?.use { inp -> FileOutputStream(f).use { inp.copyTo(it, 64 * 1024) }; true } ?: false
        if (!ok) return null
        val sizes = runCatching { id.hananote.ink.PdfPages.pageSizes(f) }.getOrNull()
        if (sizes.isNullOrEmpty()) {
            f.delete()
            return null
        }
        return name to sizes
    }

    /** Nama berkas yang dipilih pengguna (tanpa akhiran), untuk judul catatan. */
    fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.substringBeforeLast('.')?.trim()?.takeIf { it.isNotEmpty() }

    /** Catatan baru dari PDF: tiap halaman PDF menjadi satu halaman yang bisa ditulisi. */
    /** Catatan baru dari PDF [uri]; [title] kosong = nama berkasnya (untuk hasil pindaian: judul bertanggal). */
    fun createNoteFromPdf(context: Context, bookId: String, uri: Uri, title: String = ""): Note? {
        val id = UUID.randomUUID().toString()
        val imported = importPdf(context, id, uri)
        if (imported == null) {
            File(notesRoot, id).deleteRecursively()
            return null
        }
        val (file, sizes) = imported
        val pages = sizes.mapIndexed { i, (w, h) ->
            PageMeta(UUID.randomUUID().toString(), w, h, PaperTemplate.BLANK, 0xFFFFFFFF.toInt(), PageBackground.pdf(file, i))
        }
        return synchronized(lock) {
            val now = System.currentTimeMillis()
            val name = if (title.isNotEmpty()) {
                title + " " + java.text.SimpleDateFormat("d MMM HH.mm", java.util.Locale.forLanguageTag("id-ID")).format(now)
            } else {
                displayName(context, uri) ?: "Dokumen PDF"
            }
            val note = Note(id, bookId, name, now, now, pages.size, order = topNoteOrder(bookId))
            writePages(id, pages)
            _notes.value = _notes.value + note
            saveNotes()
            touchBook(bookId, now)
            note
        }
    }

    /** Buku untuk catatan yang dibuka dari aplikasi lain: buku yang terakhir dipakai, atau buku pertama di rak. */
    fun importBook(): String = synchronized(lock) {
        _notes.value.maxByOrNull { it.updated }?.bookId?.takeIf { id -> _books.value.any { it.id == id } }
            ?: shelfOrder(_books.value).firstOrNull()?.id
            ?: createBook("Catatan", BookColors[0]).id
    }

    /**
     * Catatan baru dari dokumen Word (.docx atau .doc): tiap halaman seukuran kertas Word, teksnya teks ketik yang
     * bisa diedit, tabelnya tabel WInote, gambarnya ikut. Gagal: [WordException] berisi alasannya.
     */
    fun createNoteFromWord(context: Context, bookId: String, uri: Uri, title: String = ""): Note {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val bos = java.io.ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > 150L * 1024 * 1024) throw WordException("Dokumen Word terlalu besar (lebih dari 150 MB).")
                bos.write(buf, 0, n)
            }
            bos.toByteArray()
        } ?: throw WordException("Berkas tidak bisa dibuka.")
        val doc = WordFiles.read(bytes)
        val id = UUID.randomUUID().toString()
        val dir = File(notesRoot, id).apply { mkdirs() }
        try {
            val pages = WordLayout.layout(doc) { im -> saveWordImage(dir, im) }
            for (p in pages) PageIO.write(File(dir, "${p.meta.id}.bin"), p.content)
            synchronized(lock) { writePages(id, pages.map { it.meta }) }
            val src = displayName(context, uri)
                ?: uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
            // Batas kertas dan font asli, dipakai lagi saat disimpan kembali ke Word.
            writeAtomic(
                File(dir, WORD_INFO),
                JSONObject().put("source", src.orEmpty()).put("ml", doc.marginL.toDouble()).put("mt", doc.marginT.toDouble())
                    .put("mr", doc.marginR.toDouble()).put("mb", doc.marginB.toDouble()).put("font", doc.font)
                    .put("size", doc.size.toDouble()).toString(),
            )
            return synchronized(lock) {
                val now = System.currentTimeMillis()
                val note = Note(id, bookId, title.ifBlank { src ?: "Dokumen Word" }, now, now, pages.size, order = topNoteOrder(bookId))
                _notes.value = _notes.value + note
                saveNotes()
                touchBook(bookId, now)
                widgetsChanged()
                note
            }
        } catch (e: Throwable) {
            dir.deleteRecursively()
            throw e
        }
    }

    /**
     * Lembar kerja Excel (.xlsx, juga salinan dari Google Sheets) atau CSV → catatan baru: satu halaman per sheet
     * dengan tabel yang bisa diedit dan rumusnya tetap dihitung. Nama sheet disimpan untuk disimpan kembali ke Excel.
     */
    fun createNoteFromSheet(context: Context, bookId: String, uri: Uri, title: String = ""): Note {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val bos = java.io.ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > 60L * 1024 * 1024) throw SheetException("Lembar kerja terlalu besar (lebih dari 60 MB).")
                bos.write(buf, 0, n)
            }
            bos.toByteArray()
        } ?: throw SheetException("Berkas tidak bisa dibuka.")
        val src = displayName(context, uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
        val book = SheetFiles.read(bytes, src ?: "Lembar kerja")
        val id = UUID.randomUUID().toString()
        val dir = File(notesRoot, id).apply { mkdirs() }
        try {
            val pages = SheetLayout.layout(book)
            for (p in pages) PageIO.write(File(dir, "${p.meta.id}.bin"), p.content)
            synchronized(lock) { writePages(id, pages.map { it.meta }) }
            val sheets = org.json.JSONArray()
            for ((i, p) in pages.withIndex()) sheets.put(JSONObject().put("page", p.meta.id).put("name", book.sheets[i].name))
            writeAtomic(
                File(dir, SHEET_INFO),
                JSONObject().put("source", src.orEmpty()).put("sheets", sheets)
                    .put("clipped", book.sheets.any { it.clipped }).put("frozen", book.sheets.sumOf { it.frozen }).toString(),
            )
            return synchronized(lock) {
                val now = System.currentTimeMillis()
                val note = Note(id, bookId, title.ifBlank { src ?: "Lembar kerja" }, now, now, pages.size, order = topNoteOrder(bookId))
                _notes.value = _notes.value + note
                saveNotes()
                touchBook(bookId, now)
                widgetsChanged()
                note
            }
        } catch (e: Throwable) {
            dir.deleteRecursively()
            throw e
        }
    }

    /** Catatan ini dibuka dari lembar kerja: nama berkas dan nama sheet tiap halaman (null bila bukan). */
    fun sheetInfo(noteId: String): JSONObject? =
        File(File(notesRoot, noteId), SHEET_INFO).takeIf { it.exists() }?.let { runCatching { JSONObject(it.readText()) }.getOrNull() }

    /**
     * Catatan baru dari presentasi PowerPoint (.pptx): satu halaman per slide, seukuran slide. Catatan pembicara dan
     * nama berkas disimpan di pptx.json untuk disimpan kembali ke PowerPoint.
     */
    fun createNoteFromPptx(context: Context, bookId: String, uri: Uri, title: String = ""): Note {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val bos = java.io.ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > 200L * 1024 * 1024) throw SlideException("Presentasi terlalu besar (lebih dari 200 MB).")
                bos.write(buf, 0, n)
            }
            bos.toByteArray()
        } ?: throw SlideException("Berkas tidak bisa dibuka.")
        if (bytes.size >= 8 && bytes[0] == 0xD0.toByte() && bytes[1] == 0xCF.toByte()) {
            throw SlideException("Ini presentasi PowerPoint lama (.ppt). Simpan dulu sebagai .pptx di PowerPoint/WPS, lalu buka lagi.")
        }
        val deck = PptxReader.read(bytes)
        val id = UUID.randomUUID().toString()
        val dir = File(notesRoot, id).apply { mkdirs() }
        try {
            val res = PptxLayout.layout(deck) { b, ext -> saveWordImage(dir, WImage(b, ext, 0f, 0f)) }
            val pages = res.pages
            for (p in pages) PageIO.write(File(dir, "${p.meta.id}.bin"), p.content)
            synchronized(lock) { writePages(id, pages.map { it.meta }) }
            val src = displayName(context, uri)
                ?: uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
            val notes = JSONObject()
            for ((i, p) in pages.withIndex()) res.notes.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { notes.put(p.meta.id, it) }
            val skipped = JSONObject()
            for ((k, v) in deck.skipped) skipped.put(k, v)
            writeAtomic(
                File(dir, PPTX_INFO),
                JSONObject().put("source", src.orEmpty()).put("w", deck.width.toDouble()).put("h", deck.height.toDouble())
                    .put("notes", notes).put("skipped", skipped).toString(),
            )
            return synchronized(lock) {
                val now = System.currentTimeMillis()
                val note = Note(id, bookId, title.ifBlank { src ?: "Presentasi" }, now, now, pages.size, order = topNoteOrder(bookId))
                _notes.value = _notes.value + note
                saveNotes()
                touchBook(bookId, now)
                widgetsChanged()
                note
            }
        } catch (e: Throwable) {
            dir.deleteRecursively()
            throw e
        }
    }

    /** Catatan ini dibuka dari presentasi PowerPoint: nama berkas, catatan pembicara, isi yang dilewati (null bila bukan). */
    fun pptxInfo(noteId: String): JSONObject? =
        File(File(notesRoot, noteId), PPTX_INFO).takeIf { it.exists() }?.let { runCatching { JSONObject(it.readText()) }.getOrNull() }

    /** Gambar dari dokumen Word disimpan di folder catatan; null bila bukan gambar yang bisa ditampilkan. */
    private fun saveWordImage(dir: File, im: WImage): WordLayout.Saved? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(im.bytes, 0, im.bytes.size, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        val ext = if (im.ext == "jpeg") "jpg" else im.ext
        val name = "img_" + UUID.randomUUID().toString() + "." + ext
        File(dir, name).writeBytes(im.bytes)
        return WordLayout.Saved(name, o.outWidth, o.outHeight)
    }

    /** Catatan ini dibuka dari dokumen Word: batas kertas dan font aslinya (null bila bukan). */
    fun wordInfo(noteId: String): JSONObject? =
        File(File(notesRoot, noteId), WORD_INFO).takeIf { it.exists() }?.let { runCatching { JSONObject(it.readText()) }.getOrNull() }

    /** Tandai catatan [id] sebagai buku bacaan (atau lepas tandanya). */
    fun setNoteReading(id: String, on: Boolean) = synchronized(lock) {
        _notes.value = _notes.value.map { if (it.id == id) it.copy(reading = on, updated = System.currentTimeMillis()) else it }
        saveNotes()
    }

    private val _readTick = MutableStateFlow(0)
    /** Naik tiap halaman terakhir dibaca berubah, supaya bar kemajuan di kartu ikut diperbarui. */
    val readTick: StateFlow<Int> = _readTick.asStateFlow()

    /** Catat halaman terakhir dibaca (indeks, mulai 0) untuk bar kemajuan baca. */
    fun recordReadPos(noteId: String, index: Int, pageId: String? = null) {
        val same = prefs.getInt("lastreadn_$noteId", -1) == index
        if (same && (pageId == null || prefs.getString("lastread_$noteId", null) == pageId)) return
        val now = System.currentTimeMillis()
        prefs.edit().apply {
            putInt("lastreadn_$noteId", index)
            if (pageId != null) putString("lastread_$noteId", pageId)
            putLong("lastreadt_$noteId", now)
        }.apply()
        if (!same) _readTick.value = _readTick.value + 1
        Sync.request(8_000)
    }

    /** Waktu catatan terakhir tercatat dibaca di perangkat ini (0 = belum pernah). */
    fun readStampMax(): Long = _notes.value.maxOfOrNull { prefs.getLong("lastreadt_${it.id}", 0L) } ?: 0L

    /** Posisi baca semua catatan dalam bentuk {idCatatan: [indeks, idHalaman, waktu]}. */
    private fun readPosJson(): JSONObject {
        val o = JSONObject()
        for (n in _notes.value) {
            val t = prefs.getLong("lastreadt_${n.id}", 0L)
            if (t <= 0L) continue
            o.put(n.id, JSONArray().put(prefs.getInt("lastreadn_${n.id}", -1)).put(prefs.getString("lastread_${n.id}", "") ?: "").put(t))
        }
        return o
    }

    /**
     * Gabungkan posisi baca dari awan: untuk tiap catatan, yang paling baru dibaca menang. Hasil: (gabungan,
     * apakah perangkat ini berubah).
     */
    fun mergeReadPos(remote: JSONObject?): Pair<JSONObject, Boolean> {
        val mine = readPosJson()
        val merged = JSONObject()
        var changed = false
        val ids = HashSet<String>().apply { mine.keys().forEach { add(it) }; remote?.keys()?.forEach { add(it) } }
        val ed = prefs.edit()
        for (id in ids) {
            val m = mine.optJSONArray(id); val r = remote?.optJSONArray(id)
            val mt = m?.optLong(2) ?: 0L; val rt = r?.optLong(2) ?: 0L
            if (r != null && rt > mt) {
                merged.put(id, r)
                if (_notes.value.any { it.id == id }) {
                    ed.putInt("lastreadn_$id", r.optInt(0, -1)).putLong("lastreadt_$id", rt)
                    r.optString(1).takeIf { it.isNotEmpty() }?.let { ed.putString("lastread_$id", it) }
                    changed = true
                }
            } else if (m != null) merged.put(id, m)
            else if (r != null) merged.put(id, r)
        }
        if (changed) { ed.apply(); _readTick.value = _readTick.value + 1 }
        return merged to changed
    }

    /** Sidik yang tidak bergantung pada urutan kunci, supaya dua perangkat tidak saling menimpa tanpa henti. */
    fun readPosSignature(o: JSONObject?): String {
        if (o == null) return ""
        return o.keys().asSequence().sorted().joinToString("|") { k -> k + "=" + o.optJSONArray(k)?.toString() }
    }

    /** Indeks halaman terakhir dibaca (mulai 0), atau -1 bila belum pernah. */
    fun readPos(noteId: String): Int = prefs.getInt("lastreadn_$noteId", -1)

    /** Simpan header/footer catatan [id] (kosong = tanpa). */
    fun setHeadFoot(id: String, spec: String) = synchronized(lock) {
        _notes.value = _notes.value.map { if (it.id == id) it.copy(headFoot = spec, updated = System.currentTimeMillis()) else it }
        saveNotes()
    }

    /** Simpan keterangan buku [id]. */
    fun setBookDesc(id: String, desc: String) {
        synchronized(lock) {
            _books.value = _books.value.map { if (it.id == id) it.copy(desc = desc.trim(), updated = System.currentTimeMillis()) else it }
            saveBooks()
        }
        Sync.request(2_000)
    }

    /** Foto kepala layar isi buku [id] ([head] kosong = kembali ke bawaan: sampul foto atau foto beranda). */
    fun setBookHead(id: String, head: String, orig: String, crop: String) {
        synchronized(lock) {
            _books.value = _books.value.map {
                if (it.id == id) it.copy(head = head, headOrig = if (head.isEmpty()) "" else orig, headCrop = if (head.isEmpty()) "" else crop, updated = System.currentTimeMillis())
                else it
            }
            saveBooks()
        }
        Sync.request(2_000)
    }

    /** Salin berkas foto apa adanya ke folder sampul (ikut sinkron). Hasil: nama berkas, atau null. */
    fun importRawCover(src: File, prefix: String): String? = runCatching {
        val name = prefix + UUID.randomUUID().toString() + ".jpg"
        coversDir.mkdirs()
        src.copyTo(File(coversDir, name), overwrite = true)
        name
    }.getOrNull()

    /** Simpan pengaturan nomor halaman catatan [id] (kosong = tanpa nomor). */
    fun setPageNumbers(id: String, spec: String) = synchronized(lock) {
        _notes.value = _notes.value.map { if (it.id == id) it.copy(pageNumbers = spec) else it }
        saveNotes()
    }

    fun renameNote(id: String, title: String) = synchronized(lock) {
        _notes.value = _notes.value.map { if (it.id == id) it.copy(title = title.ifBlank { it.title }) else it }
        saveNotes()
        // Gambar: nama karyanya ikut diganti supaya sama dengan di ruang gambar.
        _notes.value.firstOrNull { it.id == id }?.takeIf { it.art.isNotEmpty() }?.let { n ->
            runCatching { ArtStorage.rename(appContext, n.art, n.title) }
        }
        widgetsChanged()
    }

    // ---------- gambar di dalam buku ----------

    /** Berkas catatan (dan karya gambarnya) dihapus dari penyimpanan. */
    private fun purge(n: Note) {
        File(notesRoot, n.id).deleteRecursively()
        if (n.art.isNotEmpty()) runCatching { ArtStorage.delete(appContext, n.art) }
    }

    /** "Gambar baru" diketuk di buku [bookId]: gambar yang dibuat setelah ini masuk ke buku itu. */
    fun markDrawingBook(bookId: String) {
        prefs.edit().putString("art_book", bookId).putLong("art_since", System.currentTimeMillis()).apply()
    }

    /**
     * Cocokkan daftar gambar di ruang gambar dengan entri di buku: gambar baru dimasukkan ke buku tempat
     * "Gambar baru" diketuk (gambar lama yang belum punya buku masuk ke buku "Gambar"), lalu judul dan waktu
     * ubahnya disamakan dengan karyanya.
     */
    fun syncArtNotes() = synchronized(lock) {
        val arts = runCatching { ArtStorage.list(appContext) }.getOrNull() ?: return@synchronized
        val byId = arts.associateBy { it.id }
        val linked = HashSet<String>()
        _notes.value.forEach { if (it.art.isNotEmpty()) linked.add(it.art) }
        _trashNotes.value.forEach { if (it.note.art.isNotEmpty()) linked.add(it.note.art) }
        var changed = false
        var notes = _notes.value.map { n ->
            val a = if (n.art.isEmpty()) null else byId[n.art]
            if (a == null) n else {
                val title = a.name.ifBlank { n.title }
                val upd = maxOf(n.updated, a.modified)
                if (title != n.title || upd != n.updated) { changed = true; n.copy(title = title, updated = upd) } else n
            }
        }
        val pendingBook = prefs.getString("art_book", null)?.takeIf { id -> _books.value.any { it.id == id } }
        val since = prefs.getLong("art_since", 0L)
        var fallback: String? = null
        for (a in arts.filter { it.id !in linked }.sortedBy { it.modified }) {
            val bookId = if (pendingBook != null && a.modified >= since - 5_000) pendingBook else {
                fallback ?: (_books.value.firstOrNull { it.title == "Gambar" } ?: createBook("Gambar", BookColors[4 % BookColors.size])).id.also { fallback = it }
            }
            val order = (notes.filter { it.bookId == bookId && !it.pinned }.minOfOrNull { it.order } ?: 0L) - 1
            notes = notes + Note(
                UUID.randomUUID().toString(), bookId, a.name.ifBlank { "Gambar" }, a.modified, a.modified, 0,
                order = order, art = a.id,
            )
            changed = true
        }
        if (pendingBook != null || prefs.contains("art_book")) prefs.edit().remove("art_book").remove("art_since").apply()
        if (changed) {
            _notes.value = notes
            saveNotes()
            _thumbsVersion.value = _thumbsVersion.value + 1
            widgetsChanged()
        }
    }

    fun moveNote(id: String, bookId: String) = synchronized(lock) {
        val order = topNoteOrder(bookId)
        _notes.value = _notes.value.map { if (it.id == id) it.copy(bookId = bookId, order = order) else it }
        saveNotes()
    }

    /** Urutan untuk catatan yang baru masuk buku: paling atas (di bawah yang disematkan). */
    private fun topNoteOrder(bookId: String): Long =
        (_notes.value.filter { it.bookId == bookId && !it.pinned }.minOfOrNull { it.order } ?: 0L) - 1

    /** Simpan urutan catatan di buku [bookId] sesuai [ids]; bukunya lalu diurutkan sendiri. */
    fun reorderNotes(bookId: String, ids: List<String>) = synchronized(lock) {
        val pos = ids.withIndex().associate { (i, id) -> id to i.toLong() }
        _notes.value = _notes.value.map { n -> pos[n.id]?.let { n.copy(order = it) } ?: n }
        _books.value = _books.value.map { if (it.id == bookId) it.copy(manualNotes = true) else it }
        saveNotes()
        saveBooks()
    }

    /** Kembali mengurutkan catatan di buku ini menurut terakhir diubah. */
    fun autoNoteOrder(bookId: String) = synchronized(lock) {
        _books.value = _books.value.map { if (it.id == bookId) it.copy(manualNotes = false) else it }
        saveBooks()
    }

    /** Sematkan catatan di atas bukunya, atau lepaskan. */
    /** Kunci atau buka kunci catatan (ikut tersinkron ke perangkat lain). */
    fun setNoteLocked(noteId: String, locked: Boolean) {
        synchronized(lock) {
            if (_notes.value.none { it.id == noteId && it.locked != locked }) return
            _notes.value = _notes.value.map { if (it.id == noteId) it.copy(locked = locked) else it }
            saveNotes()
        }
        runCatching { id.hananote.widget.HanaWidgets.refreshAll(appContext) }
        Sync.request(2_000)
    }

    /** Catatan ini dikunci (juga yang sudah di Sampah). */
    fun isLocked(noteId: String): Boolean {
        val n = synchronized(lock) { _notes.value.firstOrNull { it.id == noteId } ?: _trashNotes.value.firstOrNull { it.note.id == noteId }?.note }
        return n != null && lockedNote(n)
    }

    fun setNotePinned(id: String, pinned: Boolean) = synchronized(lock) {
        val n = _notes.value.firstOrNull { it.id == id } ?: return@synchronized
        val first = (_notes.value.filter { it.bookId == n.bookId && it.pinned == pinned && it.id != id }.minOfOrNull { it.order } ?: 0L) - 1
        _notes.value = _notes.value.map { if (it.id == id) it.copy(pinned = pinned, order = first) else it }
        saveNotes()
    }


    fun touchNote(id: String, pageCount: Int? = null) = synchronized(lock) {
        val now = System.currentTimeMillis()
        var bookId: String? = null
        _notes.value = _notes.value.map {
            if (it.id == id) {
                bookId = it.bookId
                it.copy(updated = now, pageCount = pageCount ?: it.pageCount)
            } else it
        }
        saveNotes()
        bookId?.let { touchBook(it, now) }
    }

    private fun touchBook(bookId: String, now: Long) {
        _books.value = _books.value.map { if (it.id == bookId) it.copy(updated = now) else it }
        saveBooks()
    }

    // ---------- lembar ----------

    fun loadPages(noteId: String): List<PageMeta> {
        val f = File(File(notesRoot, noteId), "pages.json")
        return readArray(f).mapNotNull { o ->
            runCatching {
                PageMeta(
                    id = o.getString("id"),
                    width = o.getDouble("w").toFloat(),
                    height = o.getDouble("h").toFloat(),
                    template = runCatching { PaperTemplate.valueOf(o.optString("t", "BLANK")) }.getOrDefault(PaperTemplate.BLANK),
                    paperColor = o.optInt("c", PaperColors[0].second),
                    background = o.optString("bg", PageBackground.PLAIN),
                    transition = o.optString("tr", ""),
                    scenes = o.optJSONArray("sc")?.let { a ->
                        (0 until a.length()).mapNotNull { i ->
                            a.optJSONArray(i)?.let { r -> Scene(r.optDouble(0).toFloat(), r.optDouble(1).toFloat(), r.optDouble(2).toFloat(), r.optDouble(3).toFloat()) }
                        }.filter { it.r > it.l && it.b > it.t }
                    }.orEmpty(),
                    skip = o.optBoolean("sk", false),
                    cut = o.optBoolean("cut", false),
                )
            }.getOrNull()
        }
    }

    fun savePages(noteId: String, pages: List<PageMeta>) {
        synchronized(lock) { writePages(noteId, pages) }
        touchNote(noteId, pages.size)
    }

    private fun writePages(noteId: String, pages: List<PageMeta>) {
        val a = JSONArray()
        pages.forEach { p ->
            a.put(
                JSONObject()
                    .put("id", p.id)
                    .put("w", p.width.toDouble())
                    .put("h", p.height.toDouble())
                    .put("t", p.template.name)
                    .put("c", p.paperColor)
                    .apply { if (p.background.isNotEmpty()) put("bg", p.background) }
                    .apply { if (p.transition.isNotEmpty()) put("tr", p.transition) }
                    .apply {
                        if (p.scenes.isNotEmpty()) put("sc", JSONArray().also { a ->
                            p.scenes.forEach { s -> a.put(JSONArray().put(s.l.toDouble()).put(s.t.toDouble()).put(s.r.toDouble()).put(s.b.toDouble())) }
                        })
                        if (p.skip) put("sk", true)
                        if (p.cut) put("cut", true)
                    }
            )
        }
        val dir = File(notesRoot, noteId).apply { mkdirs() }
        writeAtomic(File(dir, "pages.json"), a.toString())
    }

    fun loadContent(noteId: String, pageId: String): PageContent =
        PageIO.read(File(File(notesRoot, noteId), "$pageId.bin"))

    /** Catatan baru di buku [bookId] berisi satu rekaman suara [audio] (berkasnya dipindah ke folder catatan). */
    fun createAudioNote(bookId: String, audio: File, durationMs: Long): Note? {
        val note = createQuickNote(bookId, "Rekaman ")
        val page = loadPages(note.id).firstOrNull() ?: return null
        val dest = File(noteDir(note.id), "aud_" + UUID.randomUUID().toString() + ".m4a")
        if (!audio.renameTo(dest)) audio.copyTo(dest, overwrite = true).also { audio.delete() }
        val item = AudioItem((page.width - 210f) / 2f, 72f, 210f, 40f, dest.name, durationMs)
        saveContent(note.id, page.id, PageContent(items = mutableListOf(item)))
        return note
    }

    /** Foto dari kamera beranda menjadi catatan cepat (belum masuk buku) berisi gambar itu. */
    fun createPhotoNote(context: Context, photo: File): Note? {
        val note = createQuickNote("", "Foto ")
        val page = loadPages(note.id).firstOrNull() ?: return null
        val res = runCatching { importImage(context, note.id, Uri.fromFile(photo)) }.getOrNull()
        if (res == null) {
            deleteNote(note.id)
            deleteNoteForever(note.id)
            return null
        }
        val (name, iw, ih) = res
        var w = page.width * 0.8f
        var h = w * ih / iw.coerceAtLeast(1)
        if (h > page.height * 0.7f) { w *= page.height * 0.7f / h; h = page.height * 0.7f }
        val item = ImageItem((page.width - w) / 2f, 56f, w, h, name).also { it.wrap = true }
        saveContent(note.id, page.id, PageContent(items = mutableListOf(item)))
        photo.delete()
        return note
    }

    fun saveContent(noteId: String, pageId: String, content: PageContent) {
        val dir = File(notesRoot, noteId).apply { mkdirs() }
        PageIO.write(File(dir, "$pageId.bin"), content)
        // Tenggat daftar centang mungkin berubah: periksa ulang pengingat dan kalender sebentar lagi.
        Reminders.pageSaved(appContext, noteId, pageId, content)
    }

    fun copyPageStrokes(noteId: String, fromPageId: String, toPageId: String) {
        val dir = File(notesRoot, noteId)
        val src = File(dir, "$fromPageId.bin")
        if (src.exists()) src.copyTo(File(dir, "$toPageId.bin"), overwrite = true)
        val idx = File(dir, "$fromPageId.idx")
        if (idx.exists()) idx.copyTo(File(dir, "$toPageId.idx"), overwrite = true)
        val lin = File(dir, "$fromPageId.lin")
        if (lin.exists()) lin.copyTo(File(dir, "$toPageId.lin"), overwrite = true)
    }

    fun deletePageFile(noteId: String, pageId: String) {
        File(File(notesRoot, noteId), "$pageId.bin").delete()
        File(File(notesRoot, noteId), "$pageId.idx").delete()
        File(File(notesRoot, noteId), "$pageId.lin").delete()
    }

    // ---------- gambar ----------

    fun noteDir(noteId: String) = File(notesRoot, noteId)

    /** Buka gambar dari galeri, diperkecil sampai sisi terpanjang sekitar [maxSide], dan diputar sesuai arah foto. */
    private fun decodeOriented(context: Context, uri: Uri, maxSide: Int): Bitmap? {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val probe = cr.openInputStream(uri) ?: return null
        probe.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null

        val orientation = runCatching {
            cr.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val longest = maxOf(bmp.width, bmp.height)
        val shrink = if (longest > maxSide) maxSide.toFloat() / longest else 1f
        if (degrees != 0f || shrink < 1f) {
            val m = Matrix().apply {
                if (shrink < 1f) postScale(shrink, shrink)
                if (degrees != 0f) postRotate(degrees)
            }
            val out = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (out !== bmp) bmp.recycle()
            bmp = out
        }
        return bmp
    }

    /** Simpan gambar: PNG bila tembus pandang (stiker), JPEG bila foto. Hasil: nama berkas. */
    private fun saveBitmap(bmp: Bitmap, dir: File, prefix: String): String {
        val png = bmp.hasAlpha()
        val name = prefix + UUID.randomUUID().toString() + if (png) ".png" else ".jpg"
        dir.mkdirs()
        FileOutputStream(File(dir, name)).use {
            bmp.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, if (png) 100 else 88, it)
        }
        return name
    }

    /**
     * Salin gambar dari galeri ke folder catatan, diperkecil sampai sisi terpanjang sekitar 2048 piksel
     * dan diputar sesuai arah foto. Hasil: nama berkas beserta lebar dan tinggi gambar.
     */
    fun importImage(context: Context, noteId: String, uri: Uri): Triple<String, Int, Int>? {
        val bmp = decodeOriented(context, uri, 2048) ?: return null
        val name = saveBitmap(bmp, noteDir(noteId), "img_")
        val result = Triple(name, bmp.width, bmp.height)
        bmp.recycle()
        return result
    }

    /** Buka gambar catatan dalam ukuran aslinya (untuk diolah, misalnya dihapus latarnya). */
    fun loadNoteImage(noteId: String, file: String): Bitmap? {
        val f = File(noteDir(noteId), file)
        if (!f.exists()) return null
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888; inMutable = false }
        return BitmapFactory.decodeFile(f.path, opts)
    }

    /** Simpan gambar hasil olahan ke folder catatan (PNG bila tembus pandang). Hasil: nama berkas. */
    fun saveNoteImage(noteId: String, bmp: Bitmap): String = saveBitmap(bmp, noteDir(noteId), "img_")

    // ---------- stiker gambar ----------

    private val stickersDir = File(root, "stickers").apply { mkdirs() }

    private val _stickers = MutableStateFlow(scanStickers())
    /** Gambar yang ditambahkan ke menu stiker, terbaru di depan. */
    val stickers: StateFlow<List<File>> = _stickers.asStateFlow()

    private fun scanStickers(): List<File> =
        (stickersDir.listFiles() ?: emptyArray())
            .filter { it.isFile && (it.name.endsWith(".png") || it.name.endsWith(".jpg")) }
            .sortedByDescending { it.lastModified() }

    /** Tambahkan gambar ke menu stiker (diperkecil, tembus pandangnya tetap). */
    fun addSticker(context: Context, uri: Uri, themeId: String? = null): Boolean {
        val bmp = decodeOriented(context, uri, 768) ?: return false
        val name = saveBitmap(bmp, stickersDir, "stk_")
        bmp.recycle()
        if (themeId != null) moveSticker(name, themeId)
        _stickers.value = scanStickers()
        Sync.request(2_000)
        return true
    }

    /** Jadikan gambar yang sudah ada di catatan sebagai stiker di menu. */
    fun addStickerFromFile(src: File): Boolean {
        if (!src.exists()) return false
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(src.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 768) sample *= 2
        val bmp = BitmapFactory.decodeFile(src.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return false
        saveBitmap(bmp, stickersDir, "stk_")
        bmp.recycle()
        _stickers.value = scanStickers()
        Sync.request(2_000)
        return true
    }

    fun deleteSticker(f: File) {
        if (f.parentFile == stickersDir) f.delete()
        if (_stickerThemes.value.any { f.name in it.files }) moveSticker(f.name, null)
        _stickers.value = scanStickers()
        Sync.request(2_000)
    }

    // ---------- tema stiker buatan sendiri (ikut sinkron bersama pengaturan tampilan) ----------

    private val _stickerThemes = MutableStateFlow(loadStickerThemes())
    /** Tema stiker buatan sendiri; stiker yang tidak masuk tema mana pun ada di "Stiker saya". */
    val stickerThemes: StateFlow<List<StickerTheme>> = _stickerThemes.asStateFlow()

    private fun loadStickerThemes(): List<StickerTheme> = runCatching {
        val a = JSONArray(prefs.getString(STICKER_THEMES, null) ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val f = o.optJSONArray("f")
            StickerTheme(o.optString("id"), o.optString("n"), (0 until (f?.length() ?: 0)).map { f!!.optString(it) })
        }.filter { it.id.isNotEmpty() }
    }.getOrDefault(emptyList())

    private fun saveStickerThemes(list: List<StickerTheme>) {
        val a = JSONArray()
        list.forEach { t -> a.put(JSONObject().put("id", t.id).put("n", t.name).put("f", JSONArray(t.files))) }
        prefs.edit().putString(STICKER_THEMES, a.toString()).apply()
        _stickerThemes.value = list
        Sync.request(2_000)
    }

    /** Buat tema stiker baru. Hasil: id temanya. */
    fun createStickerTheme(name: String): String {
        val id = "t" + System.currentTimeMillis().toString(36)
        saveStickerThemes(_stickerThemes.value + StickerTheme(id, name.trim().ifEmpty { "Tema baru" }, emptyList()))
        return id
    }

    fun renameStickerTheme(id: String, name: String) {
        if (name.isBlank()) return
        saveStickerThemes(_stickerThemes.value.map { if (it.id == id) it.copy(name = name.trim()) else it })
    }

    /** Hapus tema beserta stiker di dalamnya dari menu (stiker yang sudah ditempel di catatan tetap ada). */
    fun deleteStickerTheme(id: String) {
        val t = _stickerThemes.value.firstOrNull { it.id == id } ?: return
        t.files.forEach { n -> File(stickersDir, n).takeIf { it.parentFile == stickersDir }?.delete() }
        saveStickerThemes(_stickerThemes.value.filter { it.id != id })
        _stickers.value = scanStickers()
    }

    /** Pindahkan stiker [name] (di folder stiker) ke tema [themeId]; null = "Stiker saya" (tanpa tema). */
    fun moveSticker(name: String, themeId: String?) {
        saveStickerThemes(_stickerThemes.value.map { t ->
            val rest = t.files - name
            if (t.id == themeId) t.copy(files = listOf(name) + rest) else t.copy(files = rest)
        })
    }

    /**
     * Masukkan stiker ke tema: stiker bawaan ([key] "b:paket/berkas") disalin dulu ke folder stiker supaya ikut
     * sinkron; stiker sendiri ("u:berkas") cukup dipindah. [themeId] null = "Stiker saya".
     */
    fun putStickerInTheme(src: File, key: String, themeId: String?): Boolean {
        val name = when {
            key.startsWith("b:") -> "stk_b_" + key.removePrefix("b:").replace('/', '_')
            key.startsWith("u:") -> key.removePrefix("u:")
            else -> return false
        }
        val dst = File(stickersDir, name)
        if (!dst.exists()) {
            if (!src.isFile) return false
            src.copyTo(dst)
            _stickers.value = scanStickers()
            Sync.request(2_000)
        }
        moveSticker(name, themeId)
        return true
    }

    // ---------- stiker yang terakhir / sering dipakai (khusus perangkat ini) ----------

    private val _stickerUse = MutableStateFlow(loadStickerUse())
    /** Kunci stiker ("b:paket/berkas" atau "u:berkas") → (berapa kali dipakai, terakhir dipakai). */
    val stickerUse: StateFlow<Map<String, Pair<Int, Long>>> = _stickerUse.asStateFlow()

    private fun loadStickerUse(): Map<String, Pair<Int, Long>> = runCatching {
        val o = JSONObject(prefs.getString(STICKER_USE, null) ?: "{}")
        o.keys().asSequence().associateWith { k -> o.getJSONArray(k).let { it.optInt(0) to it.optLong(1) } }
    }.getOrDefault(emptyMap())

    /** Kunci riwayat untuk berkas stiker: dari koleksi bawaan atau dari folder stiker sendiri. */
    fun stickerKey(f: File): String? = when {
        f.parentFile == stickersDir -> "u:" + f.name
        f.parentFile?.parentFile?.name == "stiker_bawaan" -> "b:" + f.parentFile!!.name + "/" + f.name
        else -> null
    }

    fun recordStickerUse(f: File) {
        val key = stickerKey(f) ?: return
        val m = _stickerUse.value.toMutableMap()
        val (n, _) = m[key] ?: (0 to 0L)
        m[key] = (n + 1) to System.currentTimeMillis()
        val kept = m.entries.sortedByDescending { it.value.second }.take(120).associate { it.key to it.value }
        val o = JSONObject()
        kept.forEach { (k, v) -> o.put(k, JSONArray().put(v.first).put(v.second)) }
        prefs.edit().putString(STICKER_USE, o.toString()).apply()
        _stickerUse.value = kept
    }

    // ---------- pustaka latar kertas ----------

    private val backgroundsDir = File(root, "latar").apply { mkdirs() }

    private val _backgrounds = MutableStateFlow(scanBackgrounds())
    /** Gambar latar kertas yang pernah ditambahkan dari galeri, terbaru di depan. */
    val backgrounds: StateFlow<List<File>> = _backgrounds.asStateFlow()

    private fun scanBackgrounds(): List<File> =
        (backgroundsDir.listFiles() ?: emptyArray())
            .filter { it.isFile && (it.name.endsWith(".png") || it.name.endsWith(".jpg")) }
            .sortedByDescending { it.lastModified() }

    /** Simpan gambar dari galeri ke pustaka latar (diperkecil sampai sekitar 2048 piksel). Hasil: nama berkas. */
    fun addBackground(context: Context, uri: Uri): String? {
        val bmp = decodeOriented(context, uri, 2048) ?: return null
        val name = saveBitmap(bmp, backgroundsDir, "ltr_")
        bmp.recycle()
        _backgrounds.value = scanBackgrounds()
        return name
    }

    /** Simpan gambar yang sudah ada di folder catatan ke pustaka latar. Hasil: nama berkas di pustaka. */
    fun addBackgroundFromFile(src: File): String? {
        if (!src.exists()) return null
        val name = "ltr_" + UUID.randomUUID().toString() + if (src.name.endsWith(".png")) ".png" else ".jpg"
        src.copyTo(File(backgroundsDir, name))
        _backgrounds.value = scanBackgrounds()
        return name
    }

    /** Salin latar dari pustaka ke folder catatan supaya halaman bisa memakainya. Hasil: nama berkas di catatan. */
    fun useBackground(noteId: String, name: String): String? {
        val src = File(backgroundsDir, name)
        if (!src.isFile || src.parentFile != backgroundsDir) return null
        val dir = noteDir(noteId).apply { mkdirs() }
        val dst = File(dir, name)
        if (!dst.exists()) src.copyTo(dst)
        return name
    }

    /** Hapus gambar dari pustaka (halaman yang sudah memakainya tidak terpengaruh). */
    fun deleteBackground(f: File) {
        if (f.parentFile == backgroundsDir) f.delete()
        _backgrounds.value = scanBackgrounds()
    }

    /** Folder stiker gambar (untuk sinkron Google Drive). */
    val stickersFolder: File get() = stickersDir

    /** Daftar stiker dibaca ulang (mis. sesudah stiker dari perangkat lain diterima). */
    fun refreshStickers() { _stickers.value = scanStickers() }

    /** Salin stiker ke folder catatan supaya catatan tetap utuh walau stikernya dihapus dari menu. */
    fun placeSticker(noteId: String, sticker: File): Triple<String, Int, Int>? {
        if (!sticker.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sticker.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val ext = sticker.name.substringAfterLast('.', "png")
        val name = "img_" + UUID.randomUUID().toString() + "." + ext
        val dir = noteDir(noteId).apply { mkdirs() }
        sticker.copyTo(File(dir, name), overwrite = true)
        return Triple(name, bounds.outWidth, bounds.outHeight)
    }

    // ---------- indeks dan pencarian ----------

    fun pageFile(noteId: String, pageId: String) = File(noteDir(noteId), "$pageId.bin")
    fun indexFile(noteId: String, pageId: String) = File(noteDir(noteId), "$pageId.idx")

    fun writeIndex(noteId: String, pageId: String, text: String) {
        val dir = noteDir(noteId)
        if (!dir.exists()) return
        writeAtomic(indexFile(noteId, pageId), text)
    }

    // ---------- kartu hafalan ----------

    private fun cardsFile(noteId: String) = File(noteDir(noteId), "cards.json")

    fun loadCards(noteId: String): List<StudyCard> {
        val f = cardsFile(noteId)
        if (!f.exists()) return emptyList()
        return runCatching {
            val a = JSONArray(f.readText())
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                StudyCard(
                    o.optString("id"), o.optString("f"), o.optString("b"), o.optString("p"), o.optString("k"),
                    o.optInt("x", 0), o.optLong("d", 0L),
                )
            }.filter { it.id.isNotEmpty() }
        }.getOrDefault(emptyList())
    }

    fun saveCards(noteId: String, cards: List<StudyCard>) {
        if (!noteDir(noteId).exists()) return
        val a = JSONArray()
        for (c in cards) {
            a.put(
                JSONObject().put("id", c.id).put("f", c.front).put("b", c.back).put("p", c.pageId).put("k", c.tapeKey)
                    .put("x", c.box).put("d", c.due)
            )
        }
        writeAtomic(cardsFile(noteId), a.toString())
    }

    // ---------- daftar isi ----------

    private fun outlineFile(noteId: String) = File(noteDir(noteId), "outline.json")

    /** Daftar isi buatan sendiri catatan ini (urut seperti disusun). */
    fun loadOutline(noteId: String): List<OutlineEntry> {
        val f = outlineFile(noteId)
        if (!f.exists()) return emptyList()
        return runCatching {
            val a = JSONArray(f.readText())
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                OutlineEntry(o.optString("t"), o.optString("p"), o.optInt("l", 0))
            }.filter { it.pageId.isNotEmpty() }
        }.getOrDefault(emptyList())
    }

    fun saveOutline(noteId: String, entries: List<OutlineEntry>) {
        if (!noteDir(noteId).exists()) return
        val a = JSONArray()
        for (e in entries) a.put(JSONObject().put("t", e.title).put("p", e.pageId).put("l", e.level))
        writeAtomic(outlineFile(noteId), a.toString())
        touchNote(noteId)
    }

    // ---------- penanda bacaan ----------

    /** Penanda bacaan catatan ini (Mode baca). Disimpan di folder catatan, jadi ikut sinkron dan cadangan. */
    private fun marksFile(noteId: String) = File(noteDir(noteId), "marks.json")

    fun loadMarks(noteId: String): List<ReadMark> {
        val f = marksFile(noteId)
        if (!f.exists()) return emptyList()
        return runCatching {
            val a = JSONArray(f.readText())
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                ReadMark(
                    id = o.optString("id").ifEmpty { ReadMark.newId() },
                    pageId = o.optString("p"),
                    x = o.optDouble("x", 0.0).toFloat(),
                    y = o.optDouble("y", 0.0).toFloat(),
                    text = o.optString("t"),
                    color = o.optInt("c", ReadMark.COLORS[0]),
                    created = o.optLong("d", 0L),
                    edge = o.optBoolean("e", true),
                )
            }.filter { it.pageId.isNotEmpty() }
        }.getOrDefault(emptyList())
    }

    fun saveMarks(noteId: String, marks: List<ReadMark>) {
        if (!noteDir(noteId).exists()) return
        val f = marksFile(noteId)
        if (marks.isEmpty()) { f.delete(); return }
        val a = JSONArray()
        for (m in marks) {
            a.put(
                JSONObject().put("id", m.id).put("p", m.pageId).put("x", m.x.toDouble()).put("y", m.y.toDouble())
                    .put("t", m.text).put("c", m.color).put("d", m.created).put("e", m.edge)
            )
        }
        writeAtomic(f, a.toString())
    }

    /** Letak tiap baris tulisan tangan yang sudah terbaca: "l t r b<TAB>teks" per baris (untuk cari di catatan). */
    fun linesFile(noteId: String, pageId: String) = File(noteDir(noteId), "$pageId.lin")

    fun writeLines(noteId: String, pageId: String, text: String) {
        if (!noteDir(noteId).exists()) return
        writeAtomic(linesFile(noteId, pageId), text)
    }

    /** Baris tulisan tangan terbaca beserta kotaknya (satuan halaman). */
    fun readLines(noteId: String, pageId: String): List<Pair<RectF, String>> {
        val f = linesFile(noteId, pageId)
        if (!f.exists()) return emptyList()
        val out = ArrayList<Pair<RectF, String>>()
        runCatching {
            for (line in f.readLines()) {
                val tab = line.indexOf('\t')
                if (tab <= 0) continue
                val n = line.substring(0, tab).split(' ').mapNotNull { it.toFloatOrNull() }
                if (n.size != 4) continue
                out.add(RectF(n[0], n[1], n[2], n[3]) to line.substring(tab + 1))
            }
        }
        return out
    }

    /** Teks halaman yang bisa dicari: dari indeks, dengan teks ketik terbaru bila indeksnya tertinggal. */
    private fun searchableText(noteId: String, pageId: String): String {
        val idx = indexFile(noteId, pageId)
        val bin = pageFile(noteId, pageId)
        val index = if (idx.exists()) runCatching { idx.readText() }.getOrNull() else null
        val stale = index == null || (bin.exists() && idx.lastModified() + 1500 < bin.lastModified())
        if (!stale) return PageText.searchable(index!!)
        val typed = if (bin.exists()) PageText.typed(PageIO.read(bin)) else ""
        val hand = index?.let { PageText.handwritingPart(it) }.orEmpty()
        return typed + "\n" + hand
    }

    /** Baris pertama isi halaman (teks ketik atau tulisan tangan terbaca), untuk usulan judul bab. */
    fun firstLine(noteId: String, pageId: String): String =
        runCatching { searchableText(noteId, pageId) }.getOrDefault("")
            // Baris yang terlalu pendek (misalnya lingkaran yang terbaca sebagai huruf "o") dilewati.
            .lineSequence().map { it.trim() }.firstOrNull { l -> l.count { it.isLetterOrDigit() } >= 3 }?.take(60).orEmpty()

    /** Cuplikan isi halaman pertama (teks ketik dan tulisan tangan yang sudah terbaca), untuk widget. */
    fun snippet(noteId: String, maxChars: Int = 180): String {
        val first = loadPages(noteId).firstOrNull() ?: return ""
        val text = runCatching { searchableText(noteId, first.id) }.getOrDefault("")
        val out = StringBuilder()
        for (line in text.lineSequence()) {
            val t = line.trim()
            if (t.isEmpty()) continue
            if (out.isNotEmpty()) out.append('\n')
            out.append(t)
            if (out.length >= maxChars) break
        }
        return if (out.length > maxChars) out.substring(0, maxChars).trimEnd() + "…" else out.toString()
    }

    /** Kotak centang yang diubah dari luar penyunting (misalnya dari widget). */
    class CheckEdit(val noteId: String, val pageId: String, val sticky: Boolean, val index: Int, val itemId: Long, val at: Int, val text: String)

    /** Perubahan dari widget, supaya penyunting yang sedang terbuka ikut memperbarui isinya. */
    val externalEdits = MutableSharedFlow<CheckEdit>(extraBufferCapacity = 16)

    /** Permintaan membuka halaman tertentu dari catatan yang (mungkin) sedang terbuka. */
    val pageJump = MutableStateFlow<Pair<String, Int>?>(null)
    /** Uji (APK debug): gambar yang disisipkan ke catatan yang sedang terbuka. */
    val testImages = MutableStateFlow<List<File>?>(null)
    /** Uji (APK debug): perintah untuk catatan yang sedang terbuka ("mindmap", "penjelasan:<nomor ide>"). */
    val testCommand = MutableStateFlow<String?>(null)

    /**
     * Centang atau batalkan kotak centang langsung di berkas halaman (dari widget). Teks atau stikernya dicari
     * lewat isinya, jadi aman walau urutannya berubah. Hasil: berhasil diubah.
     */
    fun toggleCheckInFile(e: CheckEdit): Boolean {
        val content = loadContent(e.noteId, e.pageId)
        if (!applyCheck(content, e)) return false
        saveContent(e.noteId, e.pageId, content)
        touchNote(e.noteId)
        externalEdits.tryEmit(e)
        return true
    }

    /** Terapkan perubahan centang pada isi halaman (yang sudah dimuat). Hasil: ada yang diubah. */
    fun applyCheck(content: PageContent, e: CheckEdit): Boolean {
        if (e.sticky) {
            val idx = content.items.indexOfFirst { it is StickyItem && it.id == e.itemId && it.text == e.text }
                .takeIf { it >= 0 } ?: content.items.indexOfFirst { it is StickyItem && it.text == e.text }
            if (idx < 0) return false
            val st = content.items[idx] as StickyItem
            val next = TextLists.toggleCheck(st.text, e.at) ?: return false
            content.items[idx] = st.withText(next, st.font, st.textSize, st.align)
            return true
        }
        val idx = if (content.texts.getOrNull(e.index)?.text == e.text) e.index else content.texts.indexOfFirst { it.text == e.text }
        if (idx < 0) return false
        val t = content.texts[idx]
        val next = TextLists.toggleCheck(t.text, e.at) ?: return false
        content.texts[idx] = t.withText(next)
        return true
    }

    /** Cari di judul catatan, teks ketik, isi stiker, dan tulisan tangan yang sudah terbaca. */
    fun search(query: String, limit: Int = 120): List<SearchHit> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val books = _books.value.associateBy { it.id }
        val out = ArrayList<SearchHit>()
        for (note in _notes.value.sortedByDescending { it.updated }) {
            val bookTitle = books[note.bookId]?.title.orEmpty()
            TextFold.first(note.title, q)?.let { out.add(SearchHit(note, bookTitle, -1, note.title, it.start, it.length)) }
            // Isi catatan terkunci (atau di buku terkunci) tidak ikut dicari; judulnya saja.
            if (lockedNote(note)) continue
            for ((i, p) in loadPages(note.id).withIndex()) {
                val text = searchableText(note.id, p.id)
                val m = TextFold.first(text, q) ?: continue
                val at = m.start
                val from = (at - 48).coerceAtLeast(0)
                val to = (m.end + 72).coerceAtMost(text.length)
                var snippet = text.substring(from, to).replace('\n', ' ')
                var start = at - from
                if (from > 0) { snippet = "…$snippet"; start += 1 }
                if (to < text.length) snippet = "$snippet…"
                out.add(SearchHit(note, bookTitle, i, snippet, start, m.length))
                if (out.size >= limit) return out
            }
            if (out.size >= limit) break
        }
        return out
    }

    /** Halaman yang indeksnya belum ada, tertinggal, atau tulisan tangannya belum terbaca. */
    fun pagesNeedingIndex(handwritingReady: Boolean, redoHandwriting: Boolean = false): List<Pair<String, PageMeta>> {
        val out = ArrayList<Pair<String, PageMeta>>()
        for (note in _notes.value) {
            for (p in loadPages(note.id)) {
                val idx = indexFile(note.id, p.id)
                val bin = pageFile(note.id, p.id)
                if (!bin.exists()) continue
                val needs = !idx.exists() ||
                    idx.lastModified() + 1500 < bin.lastModified() ||
                    (handwritingReady && runCatching { idx.bufferedReader().use { it.readLine() } }.getOrNull() == PageText.PARTIAL) ||
                    // Indeks lama tanpa letak baris tulisan tangan (dibutuhkan cari di dalam catatan).
                    (handwritingReady && !linesFile(note.id, p.id).exists()) ||
                    // Bahasa tulisan berganti: halaman yang punya tulisan tangan terbaca dibaca ulang.
                    (redoHandwriting && linesFile(note.id, p.id).length() > 0)
                if (needs) out.add(note.id to p)
            }
        }
        return out
    }

    // ---------- sampul kecil ----------

    fun thumbFile(noteId: String): File {
        val n = _notes.value.firstOrNull { it.id == noteId } ?: _trashNotes.value.firstOrNull { it.note.id == noteId }?.note
        if (n != null && n.art.isNotEmpty()) return File(ArtStorage.dir(appContext, n.art), "thumb.png")
        return File(File(notesRoot, noteId), "thumb.png")
    }

    fun saveThumb(noteId: String, bmp: Bitmap) {
        val dir = File(notesRoot, noteId)
        if (!dir.exists()) return
        val tmp = File(dir, "thumb.png.tmp")
        FileOutputStream(tmp).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val f = thumbFile(noteId)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        _thumbsVersion.value = _thumbsVersion.value + 1
        widgetsChanged()
    }

    // ---------- cadangan ----------

    /** Waktu ubah terbaru dari semua catatan (0 bila belum ada catatan). */
    fun lastChange(): Long = maxOf(_notes.value.maxOfOrNull { it.updated } ?: 0L, _books.value.maxOfOrNull { it.updated } ?: 0L)

    /**
     * Tulis cadangan lengkap (semua buku, catatan, gambar, rekaman, font, dan stiker) sebagai zip ke [out].
     * Panggil lewat [writeDispatcher] supaya tidak bertabrakan dengan penyimpanan halaman.
     * Hasil: jumlah catatan yang dicadangkan.
     */
    fun writeBackup(out: java.io.OutputStream): Int {
        val notesNow: List<Note>
        synchronized(lock) {
            saveBooks()
            saveNotes()
            notesNow = _notes.value
        }
        val zip = java.util.zip.ZipOutputStream(BufferedOutputStream(out, 64 * 1024))
        zip.setLevel(java.util.zip.Deflater.BEST_SPEED)
        fun put(name: String, f: File) {
            zip.putNextEntry(java.util.zip.ZipEntry(name))
            f.inputStream().use { it.copyTo(zip, 64 * 1024) }
            zip.closeEntry()
        }
        val meta = JSONObject().put("app", "WInote").put("v", 1)
            .put("created", System.currentTimeMillis()).put("notes", notesNow.size).put("books", _books.value.size)
        zip.putNextEntry(java.util.zip.ZipEntry(BACKUP_MARK))
        zip.write(meta.toString().toByteArray(Charsets.UTF_8))
        zip.closeEntry()
        if (booksFile.exists()) put("books.json", booksFile)
        if (notesFile.exists()) put("notes.json", notesFile)
        for (n in notesNow) {
            val dir = File(notesRoot, n.id)
            dir.listFiles { f -> f.isFile && SAFE_NAME.matches(f.name) && !f.name.endsWith(".tmp") && !f.name.endsWith(".idx") && !f.name.endsWith(".lin") }
                ?.forEach { put("notes/${n.id}/${it.name}", it) }
            if (n.art.isNotEmpty() && SAFE_NAME.matches(n.art)) {
                ArtStorage.dir(appContext, n.art).listFiles { f -> f.isFile && SAFE_NAME.matches(f.name) && !f.name.endsWith(".tmp") }
                    ?.forEach { put("karya/${n.art}/${it.name}", it) }
            }
        }
        fontsDir.listFiles { f -> f.isFile }?.forEach { put("fonts/${it.name}", it) }
        stickersDir.listFiles { f -> f.isFile }?.forEach { put("stickers/${it.name}", it) }
        backgroundsDir.listFiles { f -> f.isFile }?.forEach { put("latar/${it.name}", it) }
        coversDir.listFiles { f -> f.isFile && SAFE_NAME.matches(f.name) }?.forEach { put("covers/${it.name}", it) }
        savedBackdropDir.listFiles { f -> f.isFile && SAFE_NAME.matches(f.name) && !f.name.endsWith(".tmp") }?.forEach { put("galeri_latar/${it.name}", it) }
        // Kuas ruang gambar (pengaturan, daftar, gambar ujung/tekstur impor) ikut dicadangkan.
        runCatching { id.goresan.engine.BrushSync.backupFiles(appContext).forEach { (name, f) -> put(name, f) } }
        zip.finish()
        zip.flush()
        return notesNow.size
    }

    class RestoreResult(val added: Int, val updated: Int, val kept: Int)

    /**
     * Pulihkan dari zip hasil [writeBackup]. Tidak ada yang dihapus: catatan yang belum ada ditambahkan,
     * catatan yang versi cadangannya lebih baru diperbarui, sisanya dibiarkan. Hasil: null bila berkas
     * bukan cadangan WInote (atau Hana Note).
     */
    fun restoreBackup(input: java.io.InputStream): RestoreResult? {
        val tmp = File(root, ".restore-" + UUID.randomUUID())
        try {
            tmp.mkdirs()
            var marked = false
            java.util.zip.ZipInputStream(BufferedInputStream(input, 64 * 1024)).use { zin ->
                while (true) {
                    val e = zin.nextEntry ?: break
                    if (e.isDirectory) continue
                    val name = e.name
                    if (name == BACKUP_MARK) { marked = true; continue }
                    if (!BACKUP_PATH.matches(name)) continue
                    val target = File(tmp, name)
                    target.parentFile?.mkdirs()
                    FileOutputStream(target).use { zin.copyTo(it, 64 * 1024) }
                }
            }
            if (!marked) return null
            val backupBooks = parseBooks(File(tmp, "books.json"))
            val backupNotes = parseNotes(File(tmp, "notes.json"))
            var added = 0
            var updated = 0
            var kept = 0
            synchronized(lock) {
                val notes = _notes.value.toMutableList()
                val books = _books.value.toMutableList()
                for (bn in backupNotes) {
                    val src = File(tmp, "notes/${bn.id}")
                    val artSrc = File(tmp, "karya/${bn.art}")
                    if (!SAFE_NAME.matches(bn.id)) continue
                    if (bn.art.isEmpty() && !File(src, "pages.json").exists()) continue
                    if (bn.art.isNotEmpty() && (!SAFE_NAME.matches(bn.art) || !File(artSrc, "doc.json").exists())) continue
                    val i = notes.indexOfFirst { it.id == bn.id }
                    val local = notes.getOrNull(i)
                    if (local != null && local.updated >= bn.updated) { kept++; continue }
                    if (bn.art.isNotEmpty()) {
                        val artTarget = ArtStorage.dir(appContext, bn.art)
                        artTarget.deleteRecursively()
                        if (!artSrc.renameTo(artTarget)) { artSrc.copyRecursively(artTarget, overwrite = true) }
                    } else {
                        val target = File(notesRoot, bn.id)
                        target.deleteRecursively()
                        if (!src.renameTo(target)) { src.copyRecursively(target, overwrite = true) }
                    }
                    if (local == null) { notes.add(bn); added++ } else { notes[i] = bn; updated++ }
                    if (bn.bookId.isNotEmpty() && books.none { it.id == bn.bookId }) {
                        val b = backupBooks.firstOrNull { it.id == bn.bookId }
                            ?: Book(bn.bookId, "Buku pulihan", BookColors[books.size % BookColors.size], bn.created, bn.updated)
                        books.add(b)
                    }
                }
                // Buku kosong dari cadangan juga dikembalikan.
                for (b in backupBooks) if (books.none { it.id == b.id }) books.add(b)
                _books.value = books
                _notes.value = notes
                // Yang kembali dari cadangan tidak lagi di Sampah.
                val activeNotes = notes.mapTo(HashSet()) { it.id }
                val activeBooks = books.mapTo(HashSet()) { it.id }
                _trashNotes.value = _trashNotes.value.filter { it.note.id !in activeNotes }
                    .map { if (it.withBook != null && it.withBook in activeBooks) it.copy(withBook = null) else it }
                _trashBooks.value = _trashBooks.value.filter { it.book.id !in activeBooks }
                saveBooks()
                saveNotes()
                saveTrash()
            }
            // Font dan stiker yang belum ada.
            File(tmp, "fonts").listFiles()?.forEach { f -> val t = File(fontsDir, f.name); if (!t.exists()) f.copyTo(t) }
            File(tmp, "stickers").listFiles()?.forEach { f -> val t = File(stickersDir, f.name); if (!t.exists()) f.copyTo(t) }
            File(tmp, "latar").listFiles()?.forEach { f -> val t = File(backgroundsDir, f.name); if (!t.exists()) f.copyTo(t) }
            File(tmp, "covers").listFiles()?.forEach { f -> val t = File(coversDir, f.name); if (!t.exists()) f.copyTo(t) }
            File(tmp, "galeri_latar").listFiles()?.forEach { f -> val t = File(savedBackdropDir, f.name); if (!t.exists()) f.copyTo(t) }
            runCatching { id.goresan.engine.BrushSync.restore(appContext, File(tmp, "kuas")) }
            _fonts.value = scanFonts()
            _stickers.value = scanStickers()
            _backgrounds.value = scanBackgrounds()
            refreshSavedBackdrops()
            _thumbsVersion.value = _thumbsVersion.value + 1
            widgetsChanged()
            return RestoreResult(added, updated, kept)
        } catch (e: Exception) {
            return null
        } finally {
            tmp.deleteRecursively()
        }
    }

    // ---------- sinkronisasi ----------

    /** Isi pustaka saat ini (buku, catatan, dan isi Sampah) untuk sinkronisasi. */
    class SyncLocal(
        val books: List<Book>,
        val notes: List<Note>,
        val trashBooks: List<TrashedBook>,
        val trashNotes: List<TrashedNote>,
    )

    fun syncLocal(): SyncLocal = synchronized(lock) { SyncLocal(_books.value, _notes.value, _trashBooks.value, _trashNotes.value) }

    /** Folder data (tempat berkas keadaan sinkron). */
    val dataRoot: File get() = root
    val coversFolder: File get() = coversDir
    val fontsFolder: File get() = fontsDir

    fun noteToJson(n: Note): JSONObject = noteJson(n)
    fun noteFromJson(o: JSONObject): Note? = noteFrom(o)
    fun bookToJson(b: Book): JSONObject = bookJson(b)
    fun bookFromJson(o: JSONObject): Book? = bookFrom(o)

    /** Entri gambar: id karyanya di ruang gambar (kosong untuk catatan berhalaman). */
    private fun artOf(noteId: String): String = synchronized(lock) {
        (_notes.value.firstOrNull { it.id == noteId } ?: _trashNotes.value.firstOrNull { it.note.id == noteId }?.note)?.art.orEmpty()
    }

    /** Folder isi yang ikut sinkron: folder catatan, atau folder karya untuk entri gambar. */
    private fun contentDir(noteId: String, art: String = artOf(noteId)): File? = when {
        art.isEmpty() -> File(notesRoot, noteId)
        SAFE_NAME.matches(art) -> ArtStorage.dir(appContext, art)
        else -> null
    }

    /**
     * Berkas isi catatan yang ikut sinkron. Untuk sidik ([forPrint]), gambar kecil dan indeks cari tidak dihitung:
     * keduanya bisa dibuat ulang tanpa catatannya berubah.
     */
    private fun syncFiles(noteId: String, forPrint: Boolean): List<File> =
        contentDir(noteId)?.listFiles { f ->
            f.isFile && SAFE_NAME.matches(f.name) && !f.name.endsWith(".tmp") &&
                (!forPrint || (f.name != "thumb.png" && !f.name.endsWith(".idx") && !f.name.endsWith(".lin")))
        }?.sortedBy { it.name } ?: emptyList()

    /** Penanda isi yang utuh: daftar halaman untuk catatan, data karya untuk gambar. */
    private fun markerOf(art: String) = if (art.isEmpty()) "pages.json" else "doc.json"

    /** Isi catatan (atau karya gambarnya) ada di perangkat ini, jadi bisa dikirim. */
    fun hasSyncContent(n: Note): Boolean = contentDir(n.id, n.art)?.let { File(it, markerOf(n.art)).exists() } == true

    /** Sidik isi catatan: berubah bila ada berkas isi yang ditambah, dihapus, atau ditulis ulang. */
    fun noteContentPrint(noteId: String): String {
        val md = java.security.MessageDigest.getInstance("SHA-1")
        for (f in syncFiles(noteId, true)) md.update("${f.name}|${f.length()}|${f.lastModified()}\n".toByteArray())
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Tulis isi catatan sebagai zip ke [out]. Panggil lewat [writeDispatcher]. Hasil false bila catatan tidak punya isi.
     * Karya gambar dizip di antrean tulis ruang gambar, supaya tidak terbaca setengah tersimpan.
     */
    fun writeNoteZip(noteId: String, out: File): Boolean {
        val art = artOf(noteId)
        if (art.isNotEmpty()) return ArtStorage.io.submit(java.util.concurrent.Callable { zipContent(noteId, art, out) }).get()
        return zipContent(noteId, art, out)
    }

    private fun zipContent(noteId: String, art: String, out: File): Boolean {
        val files = syncFiles(noteId, false)
        if (files.none { it.name == markerOf(art) }) return false
        java.util.zip.ZipOutputStream(BufferedOutputStream(FileOutputStream(out), 64 * 1024)).use { zip ->
            zip.setLevel(java.util.zip.Deflater.BEST_SPEED)
            for (f in files) {
                zip.putNextEntry(java.util.zip.ZipEntry(f.name))
                f.inputStream().use { it.copyTo(zip, 64 * 1024) }
                zip.closeEntry()
            }
        }
        return true
    }

    /** Bongkar zip isi catatan ke folder [dir] (hanya nama berkas yang aman). Hasil false bila zipnya rusak. */
    fun unpackNoteZip(zipFile: File, dir: File, art: Boolean = false): Boolean = runCatching {
        dir.deleteRecursively()
        dir.mkdirs()
        java.util.zip.ZipInputStream(BufferedInputStream(FileInputStream(zipFile), 64 * 1024)).use { zin ->
            while (true) {
                val e = zin.nextEntry ?: break
                if (e.isDirectory || !SAFE_NAME.matches(e.name)) continue
                FileOutputStream(File(dir, e.name)).use { zin.copyTo(it, 64 * 1024) }
            }
        }
        File(dir, if (art) "doc.json" else "pages.json").exists()
    }.getOrDefault(false)

    /**
     * Pasang catatan dari perangkat lain: isi lama diganti folder [content] (bila tidak null), datanya diganti
     * [note], dan catatan keluar dari Sampah bila tadinya di sana. Bila bukunya tidak ada di sini, catatan masuk
     * ke buku pertama di rak. Hasil: catatan seperti yang terpasang.
     */
    fun installSyncedNote(note: Note, content: File?): Note? = synchronized(lock) {
        if (!SAFE_NAME.matches(note.id)) return@synchronized null
        val target = contentDir(note.id, note.art) ?: return@synchronized null
        if (content != null) {
            // Isi lama disingkirkan dulu ke luar folder karya/catatan, supaya tidak pernah terbaca sebagai entri.
            val old = File(root, ".sinkron-lama-" + target.name)
            old.deleteRecursively()
            if (target.exists() && !target.renameTo(old)) target.deleteRecursively()
            if (!content.renameTo(target)) {
                content.copyRecursively(target, overwrite = true)
                content.deleteRecursively()
            }
            old.deleteRecursively()
        }
        val book = _books.value.firstOrNull { it.id == note.bookId }?.id
            ?: shelfOrder(_books.value).firstOrNull()?.id
            ?: createBook("Catatan", BookColors[0]).id
        val n = note.copy(bookId = book)
        // Gambar: nama karya disamakan dengan judulnya (misalnya salinan bentrok "… (dari …)").
        if (n.art.isNotEmpty()) runCatching {
            if (ArtStorage.readMeta(target)?.optString("name") != n.title) ArtStorage.rename(appContext, n.art, n.title)
        }
        _trashNotes.value = _trashNotes.value.filter { it.note.id != n.id }
        _notes.value = _notes.value.filter { it.id != n.id } + n
        saveNotes()
        saveTrash()
        _thumbsVersion.value = _thumbsVersion.value + 1
        widgetsChanged()
        n
    }

    /** Buku dari perangkat lain: ditambah atau diganti, dan keluar dari Sampah bila tadinya di sana. */
    fun installSyncedBook(b: Book) = synchronized(lock) {
        if (!SAFE_NAME.matches(b.id)) return@synchronized
        _trashBooks.value = _trashBooks.value.filter { it.book.id != b.id }
        _books.value = _books.value.filter { it.id != b.id } + b
        saveBooks()
        saveTrash()
        widgetsChanged()
    }

    /**
     * Pertama kali sinkron di perangkat yang baru dipasang: buku kosong bawaan ("Buku Pertama" tanpa catatan dan
     * sub-buku) dibuang bila tidak ada di awan, supaya rak tidak berisi dua "Buku Pertama". Hasil: id yang dibuang.
     */
    fun dropPristineBooks(keep: Set<String>): List<String> = synchronized(lock) {
        val used = (_notes.value.map { it.bookId } + _trashNotes.value.map { it.note.bookId }).toSet()
        val samples = prefs.getStringSet(SAMPLE_BOOK_IDS, emptySet()).orEmpty()
        forgetSampleLook()
        val gone = _books.value.filter { b ->
            (b.title == "Buku Pertama" && b.cover.isBlank() || b.id in samples && b.updated == b.created) &&
                b.id !in keep && b.id !in used &&
                _books.value.none { it.parent == b.id }
        }.map { it.id }.toSet()
        if (gone.isEmpty()) return@synchronized emptyList()
        _books.value = _books.value.filter { it.id !in gone }
        saveBooks()
        widgetsChanged()
        gone.toList()
    }

    /** Buku yang induknya tidak ada lagi dipindah langsung ke rak; bila rak kosong, dibuatkan buku pertama. */
    fun fixSyncedShelf() = synchronized(lock) {
        val ids = _books.value.mapTo(HashSet()) { it.id }
        if (_books.value.any { it.parent.isNotEmpty() && it.parent !in ids }) {
            _books.value = _books.value.map { if (it.parent.isNotEmpty() && it.parent !in ids) it.copy(parent = "") else it }
            saveBooks()
        }
        if (_books.value.isEmpty()) createBook("Buku Pertama", BookColors[0])
    }

    /** Font yang baru masuk dari perangkat lain ikut terdaftar. */
    fun refreshFonts() {
        _fonts.value = scanFonts()
    }

    // ---------- berkas ----------

    private fun bookFrom(o: JSONObject): Book? = runCatching {
        val created = o.optLong("created")
        Book(
            o.getString("id"), o.optString("title", "Buku"), o.optInt("color", BookColors[0]), created, o.optLong("updated"),
            order = if (o.has("order")) o.optLong("order") else created,
            pinned = o.optBoolean("pinned", false),
            manualNotes = o.optBoolean("manualNotes", false),
            cover = o.optString("cover", ""),
            parent = o.optString("parent", ""),
            locked = o.optBoolean("locked", false),
            backdrop = o.optString("backdrop", ""),
            desc = o.optString("desc", ""),
            head = o.optString("head", ""),
            headOrig = o.optString("headOrig", ""),
            headCrop = o.optString("headCrop", ""),
        )
    }.getOrNull()

    private fun noteFrom(o: JSONObject): Note? = runCatching {
        Note(
            o.getString("id"), o.getString("bookId"), o.optString("title", "Catatan"), o.optLong("created"), o.optLong("updated"), o.optInt("pages", 1),
            order = o.optLong("order", 0L),
            pinned = o.optBoolean("pinned", false),
            art = o.optString("art", ""),
            pageNumbers = o.optString("pageNumbers", ""),
            locked = o.optBoolean("locked", false),
            headFoot = o.optString("headFoot", ""),
            reading = o.optBoolean("reading", false),
        )
    }.getOrNull()

    private fun bookJson(b: Book): JSONObject =
        JSONObject().put("id", b.id).put("title", b.title).put("color", b.color).put("created", b.created).put("updated", b.updated)
            .put("order", b.order).put("pinned", b.pinned).put("manualNotes", b.manualNotes)
            .apply { if (b.cover.isNotBlank()) put("cover", b.cover) }
            .apply { if (b.parent.isNotBlank()) put("parent", b.parent) }
            .apply { if (b.locked) put("locked", true) }
            .apply { if (b.backdrop.isNotBlank()) put("backdrop", b.backdrop) }
            .apply { if (b.desc.isNotBlank()) put("desc", b.desc) }
            .apply { if (b.head.isNotBlank()) put("head", b.head).put("headOrig", b.headOrig).put("headCrop", b.headCrop) }

    private fun noteJson(n: Note): JSONObject =
        JSONObject().put("id", n.id).put("bookId", n.bookId).put("title", n.title)
            .put("created", n.created).put("updated", n.updated).put("pages", n.pageCount)
            .put("order", n.order).put("pinned", n.pinned)
            .apply { if (n.art.isNotEmpty()) put("art", n.art) }
            .apply { if (n.pageNumbers.isNotEmpty()) put("pageNumbers", n.pageNumbers) }
            .apply { if (n.locked) put("locked", true) }
            .apply { if (n.headFoot.isNotEmpty()) put("headFoot", n.headFoot) }
            .apply { if (n.reading) put("reading", true) }

    private fun parseBooks(f: File): List<Book> = readArray(f).mapNotNull { bookFrom(it) }

    private fun parseNotes(f: File): List<Note> = readArray(f).mapNotNull { noteFrom(it) }

    private fun load() {
        _books.value = parseBooks(booksFile)
        _notes.value = parseNotes(notesFile)
        loadTrash()
    }

    private fun saveBooks() {
        val a = JSONArray()
        _books.value.forEach { a.put(bookJson(it)) }
        writeAtomic(booksFile, a.toString())
    }

    private fun saveNotes() {
        val a = JSONArray()
        _notes.value.forEach { a.put(noteJson(it)) }
        writeAtomic(notesFile, a.toString())
    }

    private fun readArray(f: File): List<JSONObject> {
        if (!f.exists()) return emptyList()
        return try {
            val a = JSONArray(f.readText())
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeAtomic(f: File, text: String) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    companion object {
        /** Waktu pengaturan tampilan terakhir diubah (untuk sinkron: yang terbaru menang). */
        const val DESIGN_STAMP = "tampilan_diubah"
        private const val SAMPLE_BOOK_IDS = "contoh_buku"
        private const val SAMPLE_KEYS = "contoh_kunci"
        private const val SAMPLE_HEADER = "kepala_contoh.jpg"
        private const val SAMPLE_HEAD_LENGTH = 60
        /** Buku contoh di pemasangan baru: berkas sampul di assets/contoh dan judulnya. */
        private val SAMPLE_BOOKS = listOf(
            "harian" to "Catatan Harian", "belajar" to "Belajar", "seminar" to "Acara Seminar",
            "ide" to "Kumpulan Ide", "rencana" to "Rencana Masa Depan", "bisnis" to "Bisnis",
            "bacaan" to "Kumpulan Buku Bacaan", "pelajaran" to "Pelajaran Sekolah", "seni" to "Ruang Seni",
        )
        /** Waktu ubah tiap pengaturan tampilan (JSON kunci → ms): sinkron digabung per pengaturan. */
        const val DESIGN_KEY_STAMPS = "tampilan_waktu"
        /** Batas panjang foto kepala (persen dari ukuran biasanya). */
        const val HEAD_LENGTH_MIN = -40
        const val HEAD_LENGTH_MAX = 150
        /** Latar yang sedang dipakai sudah dimasukkan ke latar tersimpan (sekali per perangkat). */
        private const val SAVED_BACKDROPS_SEEDED = "galeri_latar_awal"

        /** Kunci warna tulisan yang bisa diubah (urutan = urutan di dialog Warna tulisan). */
        val TEXT_COLOR_KEYS = listOf(
            "sapaan_warna", "warna_sapaan_bawah", "warna_judul_bagian", "warna_nama_buku", "warna_info_buku",
            "warna_judul_isi", "warna_ket_isi", "warna_judul_catatan", "warna_info_catatan", "warna_menu_samping",
            "warna_judul_cepat", "warna_ket_cepat", "warna_nama_cepat",
            // Layar menulis dan Mode baca (hanya warna; tanpa huruf dan ukuran).
            "warna_bilah_editor", "warna_aktif_editor",
            // Bar kemajuan membaca: gradasi dan tulisan halaman.
            "warna_bar_awal", "warna_bar_akhir", "warna_ket_baca",
        )

        /** Kunci huruf tulisan, sejajar dengan [TEXT_COLOR_KEYS]. */
        val TEXT_FONT_KEYS = listOf(
            "huruf_sapaan", "huruf_sapaan_bawah", "huruf_judul_bagian", "huruf_nama_buku", "huruf_info_buku",
            "huruf_judul_isi", "huruf_ket_isi", "huruf_judul_catatan", "huruf_info_catatan", "huruf_menu_samping",
            "huruf_judul_cepat", "huruf_ket_cepat", "huruf_nama_cepat",
        )

        /** Kunci ukuran tulisan (persen), sejajar dengan [TEXT_COLOR_KEYS]. */
        /** Tema stiker buatan sendiri (JSON), ikut sinkron bersama pengaturan tampilan. */
        const val STICKER_THEMES = "tema_stiker"
        /** Riwayat pakai stiker (JSON), khusus perangkat ini. */
        const val STICKER_USE = "stiker_pakai"
        val TEXT_SIZE_KEYS = listOf(
            "ukuran_sapaan", "ukuran_sapaan_bawah", "ukuran_judul_bagian", "ukuran_nama_buku", "ukuran_info_buku",
            "ukuran_judul_isi", "ukuran_ket_isi", "ukuran_judul_catatan", "ukuran_info_catatan", "ukuran_menu_samping",
            "ukuran_judul_cepat", "ukuran_ket_cepat", "ukuran_nama_cepat",
        )

        fun sizeKeyFor(colorKey: String): String = TEXT_SIZE_KEYS.getOrElse(TEXT_COLOR_KEYS.indexOf(colorKey)) { "" }

        fun fontKeyFor(colorKey: String): String = TEXT_FONT_KEYS.getOrElse(TEXT_COLOR_KEYS.indexOf(colorKey)) { "" }
        /** Pengaturan uji (hanya APK debug): isi files/uji.json, atau null. */
        fun testConfig(context: Context): JSONObject? {
            val debug = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
            if (!debug) return null
            val f = File(context.filesDir, "uji.json")
            return if (f.exists()) runCatching { JSONObject(f.readText()) }.getOrNull() else null
        }

        /** Uji: tiap "perangkat" tiruan (hana-B, …) punya folder karya gambarnya sendiri (karya-B, …). */
        fun applyTestRoots(context: Context) {
            val r = testRootName(context)
            if (r != "hana") ArtStorage.rootName = "karya" + r.removePrefix("hana")
        }

        private fun testRootName(context: Context): String =
            testConfig(context)?.optString("root", "")?.takeIf { it.matches(Regex("hana(-[A-Za-z0-9]{1,16})?")) } ?: "hana"

        /** Keterangan dokumen Word asal (batas kertas, font) di folder catatan yang dibuka dari Word. */
        const val WORD_INFO = "word.json"
        const val SHEET_INFO = "sheet.json"
        const val PPTX_INFO = "pptx.json"

        /** Nama berkas yang boleh ada di dalam folder catatan. */
        private val SAFE_NAME = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,120}")
        /** Jalur yang boleh ada di dalam zip cadangan (mencegah berkas tertulis di luar folder pulihan). */
        private val BACKUP_PATH = Regex("(books\\.json|notes\\.json|notes/[A-Za-z0-9-]{1,64}/[A-Za-z0-9][A-Za-z0-9._-]{0,120}|karya/[A-Za-z0-9-]{1,64}/[A-Za-z0-9][A-Za-z0-9._-]{0,120}|fonts/[A-Za-z0-9][A-Za-z0-9 _.-]{0,120}|stickers/[A-Za-z0-9][A-Za-z0-9._-]{0,120}|latar/[A-Za-z0-9][A-Za-z0-9._-]{0,120}|covers/[A-Za-z0-9][A-Za-z0-9._-]{0,120}|galeri_latar/[A-Za-z0-9][A-Za-z0-9._-]{0,120}|kuas/kuas\\.json|kuas/kuas-daftar\\.json|kuas/files/[A-Za-z0-9][A-Za-z0-9._-]{0,120})")
        private const val BACKUP_MARK = "hananote-backup.json"
        /** Lama isi Sampah disimpan sebelum dihapus permanen. */
        const val TRASH_DAYS = 30

        @Volatile private var instance: Repository? = null
        fun get(context: Context): Repository =
            instance ?: synchronized(this) {
                instance ?: Repository(context.applicationContext).also { instance = it }
            }
    }
}

/**
 * Format biner isi halaman: cepat ditulis dan dibaca, ukurannya kecil.
 * HNS1 hanya goresan (0.1.1), HNS2 menambahkan teks (0.1.3), HNS3 menambahkan benda tempelan.
 * Semua versi lama tetap bisa dibaca.
 */
object PageIO {
    /**
     * "HNS1".."HNS9". Versi 6: perataan teks, mind map, dan tiap benda diberi panjang datanya.
     * Versi 8: nomor dan kelompok. Versi 9: urutan lapisan (z) untuk benda, teks, dan coretan.
     * Versi 10: ukuran tiap kolom dan baris tabel.
     * Versi 11: bekas kuas penghapus lembut menempel pada goresan, teks, dan benda yang dihapusnya.
     */
    private const val MAGIC_BASE = 0x484E5330
    private const val VERSION = 15

    private fun writeMasks(out: DataOutputStream, masks: List<Stroke>?) {
        val ms = masks.orEmpty()
        out.writeInt(ms.size)
        for (m in ms) {
            out.writeInt(m.color)
            out.writeFloat(m.width)
            out.writeInt(m.size)
            for (i in 0 until m.size) { out.writeFloat(m.xs[i]); out.writeFloat(m.ys[i]); out.writeFloat(m.ps[i]) }
        }
    }

    private fun readMasks(inp: DataInputStream): List<Stroke>? {
        val n = inp.readInt()
        if (n < 0 || n > 100_000) throw java.io.IOException("bekas penghapus rusak")
        if (n == 0) return null
        return List(n) {
            val color = inp.readInt()
            val w = inp.readFloat()
            val m = inp.readInt()
            if (m < 0 || m > 10_000_000) throw java.io.IOException("bekas penghapus rusak")
            val xs = FloatArray(m); val ys = FloatArray(m); val ps = FloatArray(m)
            for (i in 0 until m) { xs[i] = inp.readFloat(); ys[i] = inp.readFloat(); ps[i] = inp.readFloat() }
            Stroke(Tool.ERASER, color, w, xs, ys, ps)
        }
    }

    private const val ITEM_IMAGE = 1
    private const val ITEM_STICKY = 2
    private const val ITEM_LINK = 3
    private const val ITEM_TABLE = 4
    private const val ITEM_CALENDAR = 5
    private const val ITEM_MINDMAP = 6
    private const val ITEM_AUDIO = 7
    private const val ITEM_TAPE = 8
    private const val ITEM_COVER = 9
    private const val ITEM_FRAME = 10
    private const val ITEM_SHAPE = 11

    private fun DataOutputStream.writeStr(s: String) {
        val b = s.toByteArray(Charsets.UTF_8)
        writeInt(b.size)
        write(b)
    }

    private fun DataInputStream.readStr(): String {
        val n = readInt()
        if (n < 0 || n > 8_000_000) throw java.io.IOException("teks rusak")
        val b = ByteArray(n)
        readFully(b)
        return String(b, Charsets.UTF_8)
    }

    fun write(file: File, content: PageContent) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        DataOutputStream(BufferedOutputStream(FileOutputStream(tmp), 64 * 1024)).use { out ->
            out.writeInt(MAGIC_BASE + VERSION)
            out.writeInt(content.strokes.size)
            for (s in content.strokes) {
                out.writeByte(s.tool.ordinal)
                out.writeInt(s.color)
                out.writeFloat(s.width)
                out.writeInt(s.size)
                for (i in 0 until s.size) {
                    out.writeFloat(s.xs[i]); out.writeFloat(s.ys[i]); out.writeFloat(s.ps[i])
                }
                out.writeLong(s.group)
                out.writeLong(s.z)
                writeMasks(out, s.masks)
            }
            out.writeInt(content.texts.size)
            for (t in content.texts) {
                out.writeFloat(t.x); out.writeFloat(t.y); out.writeFloat(t.width); out.writeFloat(t.size)
                out.writeInt(t.color)
                out.writeStr(t.text)
                out.writeStr(t.font)
                out.writeByte(t.align.ordinal)
                out.writeLong(t.group)
                out.writeLong(t.z)
                writeMasks(out, t.masks)
                val runs = t.runs.toIntArray()
                out.writeInt(runs.size)
                for (v in runs) out.writeInt(v)
                out.writeFloat(t.linePitch)
            }
            out.writeInt(content.items.size)
            val buf = java.io.ByteArrayOutputStream()
            for (it in content.items) {
                val type = when (it) {
                    is ImageItem -> ITEM_IMAGE
                    is StickyItem -> ITEM_STICKY
                    is LinkItem -> ITEM_LINK
                    is TableItem -> ITEM_TABLE
                    is CalendarItem -> ITEM_CALENDAR
                    is MindMapItem -> ITEM_MINDMAP
                    is AudioItem -> ITEM_AUDIO
                    is TapeItem -> ITEM_TAPE
                    is CoverItem -> ITEM_COVER
                    is FrameItem -> ITEM_FRAME
                    is ShapeItem -> ITEM_SHAPE
                }
                // Isi tiap benda diawali panjangnya, jadi versi lama bisa melewati jenis benda yang belum dikenalnya.
                buf.reset()
                DataOutputStream(buf).use { d -> writeItem(d, it) }
                out.writeByte(type)
                out.writeInt(buf.size())
                buf.writeTo(out)
            }
            writeAnims(out, content)
            writeLocks(out, content)
            writeAudioMarks(out, content)
            writeWraps(out, content)
            writeBubbles(out, content)
            writeDashes(out, content)
            writeWrapGaps(out, content)
            writeClips(out, content)
            writeAreas(out, content)
        }
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    /** Penanda bagian animasi slide ("ANI1") di ujung berkas; versi lama berhenti membaca sebelum bagian ini. */
    private const val ANIMS = 0x414E4931

    /**
     * Animasi slide: coretan dan teks ditunjuk lewat urutannya di berkas, benda lewat nomornya (benda yang jenisnya
     * tidak dikenal bisa terlewat saat dibaca, jadi urutannya tidak bisa dipakai).
     */
    private fun writeAnims(out: DataOutputStream, content: PageContent) {
        val n = content.strokes.count { it.anim != null } + content.texts.count { it.anim != null } + content.items.count { it.anim != null }
        if (n == 0) return
        out.writeInt(ANIMS)
        out.writeInt(n)
        content.strokes.forEachIndexed { i, s -> s.anim?.let { a -> out.writeByte(0); out.writeLong(i.toLong()); out.writeInt(a.order); out.writeByte(a.effect.ordinal) } }
        content.texts.forEachIndexed { i, t -> t.anim?.let { a -> out.writeByte(1); out.writeLong(i.toLong()); out.writeInt(a.order); out.writeByte(a.effect.ordinal) } }
        content.items.forEach { it.anim?.let { a -> out.writeByte(2); out.writeLong(it.id); out.writeInt(a.order); out.writeByte(a.effect.ordinal) } }
    }

    /**
     * Penanda bagian benda terkunci ("LCK1", sejak 0.1.159), sesudah bagian animasi (bila ada). Versi lama berhenti
     * membaca sebelum bagian ini, jadi kuncinya hilang di sana tetapi berkasnya tetap terbaca.
     */
    private const val LOCKS = 0x4C434B31

    /** Coretan dan teks ditunjuk lewat urutannya di berkas, benda lewat nomornya (seperti animasi). */
    private fun writeLocks(out: DataOutputStream, content: PageContent) {
        val n = content.strokes.count { it.locked } + content.texts.count { it.locked } + content.items.count { it.locked }
        if (n == 0) return
        out.writeInt(LOCKS)
        out.writeInt(n)
        content.strokes.forEachIndexed { i, s -> if (s.locked) { out.writeByte(0); out.writeLong(i.toLong()) } }
        content.texts.forEachIndexed { i, t -> if (t.locked) { out.writeByte(1); out.writeLong(i.toLong()) } }
        content.items.forEach { if (it.locked) { out.writeByte(2); out.writeLong(it.id) } }
    }

    /** Penanda bagian benda yang dihindari teks ("WRP1"), paling akhir; versi lama mengabaikannya. */
    private const val WRAPS = 0x57525031

    /** Warna isi dan tebal garis luar goresan gelembung ("BUB1"). */
    private const val BUBBLES = 0x42554231

    private fun writeBubbles(out: DataOutputStream, content: PageContent) {
        val n = content.strokes.count { it.tool == Tool.BUBBLE }
        if (n == 0) return
        out.writeInt(BUBBLES)
        out.writeInt(n)
        content.strokes.forEachIndexed { i, s -> if (s.tool == Tool.BUBBLE) { out.writeInt(i); out.writeInt(s.fill); out.writeFloat(s.edge) } }
    }

    private fun readBubblesBody(inp: DataInputStream, strokes: List<Stroke>) {
        val n = inp.readInt()
        if (n < 0 || n > 10_000_000) return
        repeat(n) {
            val i = inp.readInt(); val f = inp.readInt(); val e = inp.readFloat()
            strokes.getOrNull(i)?.let { it.fill = f; it.edge = if (e.isFinite()) e.coerceIn(0f, 40f) else 3f }
        }
    }

    /** Goresan putus-putus ("DSH1"): panjang potongan dan jarak; paling akhir, versi lama berhenti sebelum bagian ini. */
    private const val DASHES = 0x44534831

    private fun writeDashes(out: DataOutputStream, content: PageContent) {
        val n = content.strokes.count { it.dash > 0f && it.gap > 0f }
        if (n == 0) return
        out.writeInt(DASHES)
        out.writeInt(n)
        content.strokes.forEachIndexed { i, s -> if (s.dash > 0f && s.gap > 0f) { out.writeInt(i); out.writeFloat(s.dash); out.writeFloat(s.gap) } }
    }

    private fun readDashesBody(inp: DataInputStream, strokes: List<Stroke>) {
        val n = inp.readInt()
        if (n < 0 || n > 10_000_000) return
        repeat(n) {
            val i = inp.readInt(); val d = inp.readFloat(); val g = inp.readFloat()
            if (d.isFinite() && g.isFinite()) strokes.getOrNull(i)?.let { it.dash = d.coerceIn(0f, 20f); it.gap = g.coerceIn(0f, 20f) }
        }
    }

    /** Jarak teks minggir per benda ("WRG1"): nomor benda dan jaraknya (poin). Paling akhir. */
    private const val WRAP_GAPS = 0x57524731

    private fun writeWrapGaps(out: DataOutputStream, content: PageContent) {
        val n = content.items.count { it.wrapGap >= 0f }
        if (n == 0) return
        out.writeInt(WRAP_GAPS)
        out.writeInt(n)
        content.items.forEach { if (it.wrapGap >= 0f) { out.writeLong(it.id); out.writeFloat(it.wrapGap) } }
    }

    private fun readWrapGapsBody(inp: DataInputStream, items: List<PageItem>) {
        val n = inp.readInt()
        if (n < 0 || n > 10_000_000) return
        val byId = HashMap<Long, PageItem>()
        for (it in items) byId[it.id] = it
        repeat(n) {
            val id = inp.readLong(); val g = inp.readFloat()
            if (g.isFinite()) byId[id]?.wrapGap = g.coerceIn(0f, 200f)
        }
    }

    /** Goresan Alpha Lock ("CLP1"): nomor goresan. Paling akhir; versi lama mengabaikannya. */
    private const val CLIPS = 0x434C5031

    private fun writeClips(out: DataOutputStream, content: PageContent) {
        val n = content.strokes.count { it.clip }
        if (n == 0) return
        out.writeInt(CLIPS)
        out.writeInt(n)
        content.strokes.forEachIndexed { i, s -> if (s.clip) out.writeInt(i) }
    }

    private fun readClipsBody(inp: DataInputStream, strokes: List<Stroke>) {
        val n = inp.readInt()
        if (n < 0 || n > 10_000_000) return
        repeat(n) { strokes.getOrNull(inp.readInt())?.clip = true }
    }

    /** Isi warna seret-warna ("FIL1"): nomor goresan. Versi lama hanya menampilkan garis tepinya. */
    private const val AREAS = 0x46494C31

    private fun writeAreas(out: DataOutputStream, content: PageContent) {
        val n = content.strokes.count { it.area }
        if (n == 0) return
        out.writeInt(AREAS)
        out.writeInt(n)
        content.strokes.forEachIndexed { i, s -> if (s.area) out.writeInt(i) }
    }

    private fun readAreasBody(inp: DataInputStream, strokes: List<Stroke>) {
        val n = inp.readInt()
        if (n < 0 || n > 10_000_000) return
        repeat(n) { strokes.getOrNull(inp.readInt())?.area = true }
    }

    private fun writeWraps(out: DataOutputStream, content: PageContent) {
        val n = content.items.count { it.wrap }
        if (n == 0) return
        out.writeInt(WRAPS)
        out.writeInt(n)
        content.items.forEach { if (it.wrap) out.writeLong(it.id) }
    }

    private fun readWrapsBody(inp: DataInputStream, items: List<PageItem>) {
        val n = inp.readInt()
        if (n < 0 || n > 10_000_000) return
        val byId = HashMap<Long, PageItem>()
        for (it in items) byId[it.id] = it
        repeat(n) { byId[inp.readLong()]?.wrap = true }
    }

    /** Penanda bagian rekaman rapat ("AUD1"): goresan yang ditulis sambil merekam beserta detik rekamannya. */
    private const val AUDS = 0x41554431

    private fun writeAudioMarks(out: DataOutputStream, content: PageContent) {
        val n = content.strokes.count { it.audio != null }
        if (n == 0) return
        // Tanpa bagian kunci, penanda kunci kosong ditulis dulu supaya urutan bagian tetap.
        if (content.strokes.none { it.locked } && content.texts.none { it.locked } && content.items.none { it.locked }) {
            out.writeInt(LOCKS)
            out.writeInt(0)
        }
        out.writeInt(AUDS)
        out.writeInt(n)
        content.strokes.forEachIndexed { i, s ->
            val m = s.audio ?: return@forEachIndexed
            out.writeInt(i)
            out.writeStr(m.file)
            out.writeLong(m.at)
        }
    }

    private fun readAudioBody(inp: DataInputStream, strokes: List<Stroke>) {
        val n = inp.readInt()
        if (n < 0 || n > 10_000_000) return
        val names = HashMap<String, String>()
        repeat(n) {
            val i = inp.readInt()
            val f = inp.readStr()
            val at = inp.readLong()
            strokes.getOrNull(i)?.audio = AudioMark(names.getOrPut(f) { f }, at)
        }
    }

    private fun readLocksBody(inp: DataInputStream, strokes: List<Stroke>, texts: List<TextItem>, items: List<PageItem>) {
        val n = inp.readInt()
        if (n < 0 || n > 10_000_000) return
        val byId = HashMap<Long, PageItem>()
        for (it in items) byId[it.id] = it
        repeat(n) {
            val kind = inp.readByte().toInt()
            val key = inp.readLong()
            when (kind) {
                0 -> strokes.getOrNull(key.toInt())?.locked = true
                1 -> texts.getOrNull(key.toInt())?.locked = true
                2 -> byId[key]?.locked = true
            }
        }
    }

    /** Bagian-bagian tambahan di ujung berkas (animasi, kunci, rekaman, benda dihindari teks); masing-masing boleh tidak ada. */
    private fun readTail(inp: DataInputStream, strokes: List<Stroke>, texts: List<TextItem>, items: List<PageItem>) {
        var marker = try { inp.readInt() } catch (_: java.io.EOFException) { return }
        while (true) {
            when (marker) {
                ANIMS -> readAnimsBody(inp, strokes, texts, items)
                LOCKS -> readLocksBody(inp, strokes, texts, items)
                AUDS -> if (runCatching { readAudioBody(inp, strokes) }.isFailure) return
                WRAPS -> if (runCatching { readWrapsBody(inp, items) }.isFailure) return
                BUBBLES -> if (runCatching { readBubblesBody(inp, strokes) }.isFailure) return
                DASHES -> if (runCatching { readDashesBody(inp, strokes) }.isFailure) return
                WRAP_GAPS -> if (runCatching { readWrapGapsBody(inp, items) }.isFailure) return
                CLIPS -> if (runCatching { readClipsBody(inp, strokes) }.isFailure) return
                AREAS -> if (runCatching { readAreasBody(inp, strokes) }.isFailure) return
                else -> return
            }
            marker = try { inp.readInt() } catch (_: java.io.EOFException) { return }
        }
    }

    private fun readAnimsBody(inp: DataInputStream, strokes: List<Stroke>, texts: List<TextItem>, items: List<PageItem>) {
        val n = inp.readInt()
        if (n < 0 || n > 10_000_000) return
        val byId = HashMap<Long, PageItem>()
        for (it in items) byId[it.id] = it
        repeat(n) {
            val kind = inp.readByte().toInt()
            val key = inp.readLong()
            val order = inp.readInt()
            val effect = AnimEffect.entries.getOrElse(inp.readByte().toInt()) { AnimEffect.FADE }
            if (order < 1) return@repeat
            val a = SlideAnim(order, effect)
            when (kind) {
                0 -> strokes.getOrNull(key.toInt())?.anim = a
                1 -> texts.getOrNull(key.toInt())?.anim = a
                2 -> byId[key]?.anim = a
            }
        }
    }

    private fun writeItem(out: DataOutputStream, it: PageItem) {
        writeItemBody(out, it)
        out.writeLong(it.id)
        out.writeLong(it.group)
        out.writeLong(it.z)
        writeMasks(out, it.masks)
        // Tambahan di ujung data benda: versi lama yang tidak mengenalnya cukup melewatinya.
        if (it is TableItem) writeTableLook(out, it)
        if (it is MindMapItem) {
            writeMindNotes(out, it)
            writeMindOrder(out, it)
            writeMindFonts(out, it)
        }
    }

    /** Penanda kartu penjelasan ide mind map ("MMN1"). */
    private const val MIND_NOTES = 0x4D4D4E31

    /** Penanda tampilan dan media kartu penjelasan ("MMC1", sejak 0.1.156), sesudah "MMN1". */
    private const val MIND_LOOKS = 0x4D4D4331

    /** Penanda model kartu foto ("MMF1", sejak 0.1.263), sesudah "MMC1". */
    private const val MIND_LAYOUTS = 0x4D4D4631
    /** Warna dan perataan tulisan kartu ("MMT1"). */
    private const val MIND_TEXTS = 0x4D4D5431

    /** Nomor urut presentasi ("MMO1"), sesudah bagian kartu; versi lama melewatinya. */
    private const val MIND_ORDER = 0x4D4D4F31

    private fun writeMindOrder(out: DataOutputStream, m: MindMapItem) {
        val ns = m.nodes.filter { it.order > 0 }
        if (ns.isEmpty()) return
        out.writeInt(MIND_ORDER)
        out.writeInt(ns.size)
        for (n in ns) {
            out.writeInt(n.id)
            out.writeInt(n.order)
        }
    }

    /** Warna dan font tulisan ide serta font kartu ("MMA1"), bagian paling akhir; versi lama melewatinya. */
    private const val MIND_FONTS = 0x4D4D4131

    private fun writeMindFonts(out: DataOutputStream, m: MindMapItem) {
        val ns = m.nodes.filter { it.ink != 0 || it.font.isNotEmpty() || it.look.titleFont.isNotEmpty() || it.look.bodyFont.isNotEmpty() }
        if (ns.isEmpty()) return
        out.writeInt(MIND_FONTS)
        out.writeInt(ns.size)
        for (n in ns) {
            out.writeInt(n.id)
            out.writeInt(n.ink)
            out.writeStr(n.font)
            out.writeStr(n.look.titleFont)
            out.writeStr(n.look.bodyFont)
        }
    }

    private fun writeMindNotes(out: DataOutputStream, m: MindMapItem) {
        val ns = m.nodes.filter { it.hasNote }
        if (ns.isEmpty()) return
        out.writeInt(MIND_NOTES)
        out.writeInt(ns.size)
        for (n in ns) {
            out.writeInt(n.id)
            out.writeStr(n.note)
            out.writeStr(n.image)
        }
        // Versi sebelum 0.1.156 berhenti membaca di atas dan melewati bagian ini.
        val looks = ns.filter { it.look != CardLook.NONE }
        if (looks.isEmpty()) return
        out.writeInt(MIND_LOOKS)
        out.writeInt(looks.size)
        for (n in looks) {
            val l = n.look
            out.writeInt(n.id)
            out.writeStr(l.video)
            out.writeStr(l.audio)
            out.writeStr(l.frame)
            out.writeFloat(l.feather)
            out.writeStr(l.shape)
            out.writeInt(l.color)
            out.writeStr(l.bg)
            out.writeFloat(l.bgFade)
        }
        // Versi lama berhenti di atas dan melewati bagian ini.
        val photo = looks.filter { it.look.layout.isNotEmpty() || it.look.wide != 0f }
        if (photo.isNotEmpty()) {
            out.writeInt(MIND_LAYOUTS)
            out.writeInt(photo.size)
            for (n in photo) {
                out.writeInt(n.id)
                out.writeStr(n.look.layout)
                out.writeFloat(n.look.focusX)
                out.writeFloat(n.look.focusY)
                out.writeFloat(n.look.wide)
            }
        }
        val words = looks.filter { it.look.textColor != 0 || it.look.align.isNotEmpty() }
        if (words.isEmpty()) return
        out.writeInt(MIND_TEXTS)
        out.writeInt(words.size)
        for (n in words) {
            out.writeInt(n.id)
            out.writeInt(n.look.textColor)
            out.writeStr(n.look.align)
        }
    }

    private fun readMindNotes(d: DataInputStream, m: MindMapItem): MindMapItem {
        fun marker(): Int = try { d.readInt() } catch (_: java.io.EOFException) { 0 }
        var next = marker()
        val notes = HashMap<Int, Pair<String, String>>()
        if (next == MIND_NOTES) {
            val n = d.readInt()
            if (n < 0 || n > 10_000) return m
            repeat(n) {
                val id = d.readInt()
                val note = d.readStr()
                notes[id] = note to d.readStr()
            }
            next = marker()
        }
        val order = HashMap<Int, Int>()
        val looks = HashMap<Int, CardLook>()
        val inks = HashMap<Int, Pair<Int, String>>()
        val cardFonts = HashMap<Int, Pair<String, String>>()
        runCatching {
            if (next == MIND_LOOKS) {
                val k = d.readInt()
                if (k in 0..10_000) repeat(k) {
                    val id = d.readInt()
                    looks[id] = CardLook(
                        video = d.readStr(),
                        audio = d.readStr(),
                        frame = d.readStr(),
                        feather = d.readFloat(),
                        shape = d.readStr(),
                        color = d.readInt(),
                        bg = d.readStr(),
                        bgFade = d.readFloat(),
                    )
                }
                next = marker()
                if (next == MIND_LAYOUTS) {
                    val p = d.readInt()
                    if (p in 0..10_000) repeat(p) {
                        val id = d.readInt()
                        val layout = d.readStr()
                        val fx = d.readFloat()
                        val fy = d.readFloat()
                        val wide = d.readFloat()
                        looks[id]?.let { looks[id] = it.copy(layout = layout, focusX = fx, focusY = fy, wide = wide) }
                    }
                    next = marker()
                }
                if (next == MIND_TEXTS) {
                    val w = d.readInt()
                    if (w in 0..10_000) repeat(w) {
                        val id = d.readInt()
                        val color = d.readInt()
                        val align = d.readStr()
                        looks[id]?.let { looks[id] = it.copy(textColor = color, align = align) }
                    }
                    next = marker()
                }
            }
            if (next == MIND_ORDER) {
                val k = d.readInt()
                if (k in 0..10_000) repeat(k) {
                    val id = d.readInt()
                    order[id] = d.readInt()
                }
                next = marker()
            }
            if (next == MIND_FONTS) {
                val k = d.readInt()
                if (k in 0..10_000) repeat(k) {
                    val id = d.readInt()
                    val ink = d.readInt()
                    inks[id] = ink to d.readStr()
                    val title = d.readStr()
                    cardFonts[id] = title to d.readStr()
                }
            }
        }
        return m.withNodes(
            m.nodes.map { node ->
                val note = notes[node.id]
                var full = if (note == null) node else node.withNote(note.first, note.second, looks[node.id] ?: CardLook.NONE)
                order[node.id]?.let { full = full.withOrder(it) }
                inks[node.id]?.let { full = full.withTextLook(it.first, it.second) }
                cardFonts[node.id]?.let { (t, b) ->
                    if (t.isNotEmpty() || b.isNotEmpty()) full = full.withNote(full.note, full.image, full.look.copy(titleFont = t, bodyFont = b))
                }
                full
            },
        )
    }

    /** Penanda tambahan garis dan warna tabel ("TBL1"). */
    private const val TABLE_LOOK = 0x54424C31

    private fun writeTableLook(out: DataOutputStream, t: TableItem) {
        val st = t.style
        if (st == TableStyle() && !t.hasCellFills && !t.hasMerges && !t.hasCellLines) return
        out.writeInt(TABLE_LOOK)
        out.writeInt(st.borders)
        out.writeFloat(st.lineWidth)
        out.writeInt(st.fill)
        out.writeInt(st.headerFill)
        out.writeBoolean(st.banded)
        val fills = if (t.hasCellFills) t.cellFills else emptyList()
        out.writeInt(fills.size)
        for (f in fills) out.writeInt(f)
        // Sel gabungan (sejak 0.1.141): versi sebelumnya berhenti membaca di atas dan melewatinya.
        out.writeInt(t.merges.size)
        for (m in t.merges) {
            out.writeInt(m.r)
            out.writeInt(m.c)
            out.writeInt(m.rs)
            out.writeInt(m.cs)
        }
        // Garis sel yang diatur sendiri (sejak 0.1.172): versi sebelumnya berhenti membaca di atas.
        val lines = if (t.hasCellLines) t.cellLines else emptyList()
        out.writeInt(lines.size)
        for (l in lines) {
            val sides = listOf(l?.top, l?.bottom, l?.left, l?.right)
            var mask = 0
            sides.forEachIndexed { i, e -> if (e != null) mask = mask or (1 shl i) }
            out.writeByte(mask)
            for (e in sides) if (e != null) { out.writeInt(e.color); out.writeFloat(e.width) }
        }
    }

    /** Garis dan warna tabel yang tersimpan setelah data bendanya; bila tidak ada, tabelnya tetap seperti semula. */
    private fun readTableLook(d: DataInputStream, t: TableItem): TableItem {
        if (d.available() < 4 || d.readInt() != TABLE_LOOK) return t
        val borders = d.readInt() and TableBorders.ALL
        val lw = d.readFloat().takeIf { it.isFinite() && it in 0f..24f } ?: 0f
        val fill = d.readInt()
        val headerFill = d.readInt()
        val banded = d.readBoolean()
        val n = d.readInt()
        if (n < 0 || n > 20_000) return t
        val fills = List(n) { d.readInt() }
        var styled = t.withStyle(TableStyle(borders, lw, fill, headerFill, banded))
        if (fills.size == t.rows * t.cols) styled = styled.withCellFills(fills)
        if (d.available() >= 4) {
            val m = d.readInt()
            if (m in 1..10_000 && d.available() >= m * 16) {
                styled = styled.withMerges(List(m) { CellSpan(d.readInt(), d.readInt(), d.readInt(), d.readInt()) })
            }
            if (m in 0..10_000 && d.available() >= 4) {
                val n2 = d.readInt()
                if (n2 == t.rows * t.cols) {
                    val lines = ArrayList<CellLines?>(n2)
                    for (k in 0 until n2) {
                        val mask = d.readByte().toInt()
                        fun side(i: Int): CellEdge? = if (mask and (1 shl i) != 0) {
                            CellEdge(d.readInt(), d.readFloat().takeIf { it.isFinite() }?.coerceIn(0f, 24f) ?: 0f)
                        } else null
                        val top = side(0)
                        val bottom = side(1)
                        val left = side(2)
                        val right = side(3)
                        lines.add(CellLines(top, bottom, left, right).takeIf { !it.isEmpty })
                    }
                    styled = styled.withCellLinesAll(lines)
                }
            }
        }
        return styled
    }

    private fun writeItemBody(out: DataOutputStream, it: PageItem) {
        out.writeFloat(it.x); out.writeFloat(it.y); out.writeFloat(it.w); out.writeFloat(it.h)
        out.writeFloat(it.rotation)
        when (it) {
            is ImageItem -> {
                out.writeStr(it.file)
                out.writeByte((if (it.flipH) 1 else 0) or (if (it.flipV) 2 else 0))
                out.writeFloat(it.crop.l); out.writeFloat(it.crop.t); out.writeFloat(it.crop.r); out.writeFloat(it.crop.b)
                val sh = it.shadow
                out.writeBoolean(sh != null)
                if (sh != null) { out.writeFloat(sh.distance); out.writeFloat(sh.blur); out.writeFloat(sh.opacity); out.writeFloat(sh.angle) }
            }
            is AudioItem -> { out.writeStr(it.file); out.writeLong(it.durationMs) }
            is CoverItem -> out.writeInt(it.color)
            is ShapeItem -> {
                val g = it.geom
                out.writeStr(g.preset); out.writeStr(g.adj)
                for (v in g.textRect) out.writeFloat(v)
                out.writeInt(g.paths.size)
                for (p in g.paths) {
                    out.writeByte((if (p.fill) 1 else 0) or (if (p.stroke) 2 else 0))
                    out.writeByte(p.shade)
                    out.writeInt(p.ops.size); out.write(p.ops)
                    out.writeInt(p.pts.size); for (v in p.pts) out.writeFloat(v)
                }
                val f = it.fill
                out.writeByte(f.kind)
                out.writeInt(f.colors.size)
                for (k in f.colors.indices) { out.writeInt(f.colors[k]); out.writeFloat(f.stops.getOrElse(k) { 0f }) }
                out.writeFloat(f.angle)
                out.writeInt(it.line); out.writeFloat(it.lineWidth)
                out.writeByte(it.dash); out.writeByte(it.head); out.writeByte(it.tail)
                out.writeByte((if (it.flipH) 1 else 0) or (if (it.flipV) 2 else 0) or (if (it.shadow) 4 else 0))
            }
            is FrameItem -> {
                out.writeByte(it.shape.ordinal)
                out.writeStr(it.file)
                out.writeFloat(it.zoom); out.writeFloat(it.panX); out.writeFloat(it.panY)
                out.writeFloat(it.feather)
                if (it.shape == FrameShape.CUSTOM) {
                    val c = it.custom ?: FloatArray(0)
                    out.writeInt(c.size)
                    for (v in c) out.writeFloat(v)
                }
            }
            is TapeItem -> {
                out.writeByte(it.shape.ordinal)
                out.writeInt(it.color)
                out.writeFloat(it.thick)
                out.writeBoolean(it.covered)
                val pts = it.path
                out.writeInt(pts?.size ?: 0)
                if (pts != null) for (v in pts) out.writeFloat(v)
            }
            is StickyItem -> {
                out.writeInt(it.color); out.writeStr(it.text); out.writeStr(it.font); out.writeFloat(it.textSize)
                out.writeByte(it.align.ordinal)
            }
            is LinkItem -> { out.writeStr(it.url); out.writeStr(it.label) }
            is TableItem -> {
                out.writeInt(it.rows); out.writeInt(it.cols); out.writeInt(it.color)
                out.writeBoolean(it.header)
                for (f in it.colFrac) out.writeFloat(f)
                for (f in it.rowFrac) out.writeFloat(f)
                // Versi 14: teks di dalam sel.
                out.writeFloat(it.textSize)
                out.writeStr(it.font)
                out.writeByte(it.align.ordinal)
                out.writeInt(it.cells.size)
                for (s in it.cells) out.writeStr(s)
            }
            is CalendarItem -> { out.writeInt(it.year); out.writeInt(it.month); out.writeInt(it.color); out.writeInt(it.mark) }
            is MindMapItem -> {
                out.writeFloat(it.mapL); out.writeFloat(it.mapT); out.writeFloat(it.mapW); out.writeFloat(it.mapH)
                out.writeBoolean(it.tidy)
                out.writeInt(it.nodes.size)
                for (n in it.nodes) {
                    out.writeInt(n.id); out.writeInt(n.parent)
                    out.writeFloat(n.x); out.writeFloat(n.y)
                    out.writeStr(n.text)
                    out.writeInt(n.color)
                }
            }
        }
    }

    private fun align(i: Int) = Align.entries.getOrElse(i) { Align.LEFT }

    /**
     * Catatan sebelum versi 9 belum menyimpan urutan lapisan. Urutannya dibuat sama persis dengan
     * tampilan lamanya: benda tempelan (versi 8: tiap benda diikuti tulisan yang dulu menempel padanya),
     * lalu stabilo dan cat air, teks ketik, dan tulisan tangan paling atas.
     */
    private fun legacyLayers(strokes: List<Stroke>, texts: List<TextItem>, items: List<PageItem>, owners: LongArray?) {
        var z = 0L
        val placed = BooleanArray(strokes.size)
        for (it in items) {
            it.z = ++z
            if (owners != null && it.carriesInk) {
                for (under in listOf(true, false)) {
                    for (i in strokes.indices) {
                        if (!placed[i] && owners[i] == it.id && strokes[i].tool.underlay == under) { strokes[i].z = ++z; placed[i] = true }
                    }
                }
            }
        }
        // Tulisan milik benda yang sudah tidak ada dianggap bebas.
        for (i in strokes.indices) if (!placed[i] && strokes[i].tool.underlay) { strokes[i].z = ++z; placed[i] = true }
        for (t in texts) t.z = ++z
        for (i in strokes.indices) if (!placed[i]) { strokes[i].z = ++z; placed[i] = true }
    }

    private fun finish(strokes: ArrayList<Stroke>, texts: ArrayList<TextItem>, items: ArrayList<PageItem>, version: Int, owners: LongArray?): PageContent {
        if (version < 9) legacyLayers(strokes, texts, items, owners)
        strokes.sortBy { it.z }
        texts.sortBy { it.z }
        items.sortBy { it.z }
        // Bekas kuas penghapus lepas dari versi lama: tempelkan ke objek yang dihapusnya.
        if (strokes.any { it.tool == Tool.ERASER }) runCatching { SoftMasks.migrate(strokes, texts, items) }
        return PageContent(strokes, texts, items)
    }

    fun read(file: File): PageContent {
        if (!file.exists()) return PageContent()
        return try {
            DataInputStream(BufferedInputStream(FileInputStream(file), 64 * 1024)).use { inp ->
                val version = inp.readInt() - MAGIC_BASE
                if (version < 1 || version > VERSION) return PageContent()
                val n = inp.readInt()
                val strokes = ArrayList<Stroke>(n.coerceAtLeast(0))
                // Versi 8 mencatat benda tempat tulisan menempel; hanya dipakai untuk menyusun lapisan lama.
                val owners = if (version == 8) LongArray(n.coerceAtLeast(0)) else null
                repeat(n) { k ->
                    val tool = Tool.entries.getOrElse(inp.readByte().toInt()) { Tool.PEN }
                    val color = inp.readInt()
                    val w = inp.readFloat()
                    val m = inp.readInt()
                    val xs = FloatArray(m); val ys = FloatArray(m); val ps = FloatArray(m)
                    for (i in 0 until m) { xs[i] = inp.readFloat(); ys[i] = inp.readFloat(); ps[i] = inp.readFloat() }
                    val st = Stroke(tool, color, w, xs, ys, ps)
                    if (version >= 9) {
                        st.group = inp.readLong()
                        st.z = inp.readLong()
                        if (version >= 11) st.masks = readMasks(inp)
                    } else if (version == 8) {
                        owners!![k] = inp.readLong()
                        st.group = inp.readLong()
                    }
                    strokes.add(st)
                }
                val texts = ArrayList<TextItem>()
                if (version >= 2) {
                    val tn = inp.readInt()
                    repeat(tn) {
                        val x = inp.readFloat(); val y = inp.readFloat(); val w = inp.readFloat(); val size = inp.readFloat()
                        val color = inp.readInt()
                        val text = inp.readStr()
                        val font = if (version >= 4) inp.readStr() else FontRegistry.DEFAULT
                        val al = if (version >= 6) align(inp.readByte().toInt()) else Align.LEFT
                        val group = if (version >= 8) inp.readLong() else 0L
                        val z = if (version >= 9) inp.readLong() else 0L
                        val masks = if (version >= 11) readMasks(inp) else null
                        // Versi 12: gaya per huruf (tebal, miring, garis bawah, coret).
                        val runs = if (version >= 12) {
                            val rn = inp.readInt()
                            if (rn < 0 || rn > 3_000_000) throw java.io.IOException("gaya teks rusak")
                            TextRuns.of(IntArray(rn) { inp.readInt() }).clamp(text.length)
                        } else TextRuns.EMPTY
                        // Versi 13: jarak baris tetap (garis kertas).
                        val pitch = if (version >= 13) inp.readFloat().takeIf { it.isFinite() && it in 0f..2000f } ?: 0f else 0f
                        val t = TextItem(x, y, w, text, size, color, font, al, runs, pitch)
                        t.group = group
                        t.z = z
                        t.masks = masks
                        texts.add(t)
                    }
                }
                val items = ArrayList<PageItem>()
                if (version >= 3) {
                    val count = inp.readInt()
                    repeat(count) {
                        val type = inp.readByte().toInt()
                        if (version >= 6) {
                            val len = inp.readInt()
                            if (len < 0 || len > 64_000_000) throw java.io.IOException("benda rusak")
                            val bytes = ByteArray(len)
                            inp.readFully(bytes)
                            val item = runCatching {
                                DataInputStream(java.io.ByteArrayInputStream(bytes)).use { d ->
                                    readItem(d, type, version)?.let { item ->
                                        if (version >= 8) {
                                            item.id = d.readLong()
                                            item.group = d.readLong()
                                        }
                                        if (version >= 9) item.z = d.readLong()
                                        if (version >= 11) item.masks = readMasks(d)
                                        when {
                                            item is TableItem && version >= 11 -> runCatching { readTableLook(d, item) }.getOrDefault(item)
                                            item is MindMapItem && version >= 11 -> runCatching { readMindNotes(d, item) }.getOrDefault(item)
                                            else -> item
                                        }
                                    }
                                }
                            }.getOrNull()
                            if (item != null) items.add(item)
                        } else {
                            // Versi lama tanpa panjang: jenis yang tidak dikenal tidak bisa dilewati.
                            val item = readItem(inp, type, version) ?: return@use finish(strokes, texts, items, version, owners)
                            items.add(item)
                        }
                    }
                }
                if (version >= 14) runCatching { readTail(inp, strokes, texts, items) }
                finish(strokes, texts, items, version, owners)
            }
        } catch (e: Exception) {
            PageContent()
        }
    }

    private fun readItem(inp: DataInputStream, type: Int, version: Int): PageItem? {
        val x = inp.readFloat(); val y = inp.readFloat(); val w = inp.readFloat(); val h = inp.readFloat()
        val rot = if (version >= 5) inp.readFloat() else 0f
        return when (type) {
            ITEM_IMAGE -> {
                val file = inp.readStr()
                if (version >= 5) {
                    val flags = inp.readByte().toInt()
                    val crop = Crop(inp.readFloat(), inp.readFloat(), inp.readFloat(), inp.readFloat())
                    val shadow = if (version >= 7 && inp.readBoolean()) Shadow(inp.readFloat(), inp.readFloat(), inp.readFloat(), if (version >= 15) inp.readFloat().takeIf { it.isFinite() } ?: Shadow.DEFAULT_ANGLE else Shadow.DEFAULT_ANGLE) else null
                    ImageItem(x, y, w, h, file, rot, flags and 1 != 0, flags and 2 != 0, crop, shadow)
                } else {
                    ImageItem(x, y, w, h, file)
                }
            }
            ITEM_STICKY -> {
                val color = inp.readInt()
                if (version >= 4) {
                    val text = inp.readStr()
                    val font = inp.readStr()
                    val size = inp.readFloat()
                    val al = if (version >= 6) align(inp.readByte().toInt()) else Align.LEFT
                    StickyItem(x, y, w, h, color, text, font, size, rot, al)
                } else {
                    StickyItem(x, y, w, h, color)
                }
            }
            ITEM_LINK -> { val url = inp.readStr(); LinkItem(x, y, w, h, url, inp.readStr()) }
            ITEM_TABLE -> {
                val r = inp.readInt(); val c = inp.readInt(); val color = inp.readInt()
                if (version >= 10 && r in 1..200 && c in 1..50) {
                    val header = inp.readBoolean()
                    val cf = FloatArray(c) { inp.readFloat() }
                    val rf = FloatArray(r) { inp.readFloat() }
                    if (version >= 14) {
                        val size = inp.readFloat().takeIf { it.isFinite() && it in 1f..400f } ?: TableItem.CELL_TEXT_SIZE
                        val font = inp.readStr()
                        val al = align(inp.readByte().toInt())
                        val n = inp.readInt()
                        if (n < 0 || n > 20_000) throw java.io.IOException("isi tabel rusak")
                        val cells = List(n) { inp.readStr() }
                        TableItem(x, y, w, h, r, c, color, cf, rf, header, cells, size, font, al)
                    } else {
                        TableItem(x, y, w, h, r, c, color, cf, rf, header)
                    }
                } else {
                    TableItem(x, y, w, h, r, c, color)
                }
            }
            ITEM_CALENDAR -> {
                val yr = inp.readInt(); val mo = inp.readInt(); val col = inp.readInt()
                CalendarItem(x, y, w, h, yr, mo, col, inp.readInt())
            }
            ITEM_AUDIO -> { val f = inp.readStr(); AudioItem(x, y, w, h, f, inp.readLong()) }
            ITEM_COVER -> CoverItem(x, y, w, h, inp.readInt())
            ITEM_SHAPE -> {
                val preset = inp.readStr()
                val adj = inp.readStr()
                val tr = FloatArray(4) { inp.readFloat() }
                val np = inp.readInt()
                if (np < 0 || np > 200) throw java.io.IOException("bentuk rusak")
                val paths = List(np) {
                    val flags = inp.readByte().toInt()
                    val shade = inp.readByte().toInt()
                    val no = inp.readInt()
                    if (no < 0 || no > 100_000) throw java.io.IOException("bentuk rusak")
                    val ops = ByteArray(no).also { b -> inp.readFully(b) }
                    val nf = inp.readInt()
                    if (nf < 0 || nf > 600_000) throw java.io.IOException("bentuk rusak")
                    ShapePath(ops, FloatArray(nf) { inp.readFloat() }, flags and 1 != 0, flags and 2 != 0, shade)
                }
                val kind = inp.readByte().toInt()
                val nc = inp.readInt()
                if (nc < 0 || nc > 64) throw java.io.IOException("bentuk rusak")
                val cols = IntArray(nc)
                val stops = FloatArray(nc)
                for (k in 0 until nc) { cols[k] = inp.readInt(); stops[k] = inp.readFloat() }
                val ang = inp.readFloat()
                val line = inp.readInt()
                val lw = inp.readFloat().takeIf { it.isFinite() }?.coerceIn(0f, 200f) ?: 0f
                val dash = inp.readByte().toInt()
                val head = inp.readByte().toInt()
                val tail = inp.readByte().toInt()
                val fl = inp.readByte().toInt()
                ShapeItem(
                    x, y, w, h, rot, ShapeGeom(preset, adj, paths, tr), ShapeFill(kind, cols, stops, ang), line, lw, dash, head, tail,
                    fl and 1 != 0, fl and 2 != 0, fl and 4 != 0,
                )
            }
            ITEM_FRAME -> {
                val shape = FrameShape.entries.getOrElse(inp.readByte().toInt()) { FrameShape.RECT }
                val file = inp.readStr()
                fun f(lo: Float, hi: Float, d: Float) = inp.readFloat().takeIf { it.isFinite() }?.coerceIn(lo, hi) ?: d
                val zoom = f(1f, FrameItem.MAX_ZOOM, 1f)
                val px = f(-1f, 1f, 0f)
                val py = f(-1f, 1f, 0f)
                val feather = f(0f, 0.5f, 0f)
                var custom: FloatArray? = null
                if (shape == FrameShape.CUSTOM) {
                    val n = inp.readInt()
                    if (n < 0 || n > 20_000) throw java.io.IOException("bingkai rusak")
                    custom = FloatArray(n) { inp.readFloat() }
                }
                FrameItem(x, y, w, h, shape, file, rot, zoom, px, py, feather, custom)
            }
            ITEM_TAPE -> {
                val shape = TapeShape.entries.getOrElse(inp.readByte().toInt()) { TapeShape.RECT }
                val color = inp.readInt()
                val thick = inp.readFloat().takeIf { it.isFinite() && it in 0f..2000f } ?: 0f
                val covered = inp.readBoolean()
                val n = inp.readInt()
                if (n < 0 || n > 400_000) throw java.io.IOException("selotip rusak")
                val pts = if (n > 0) FloatArray(n) { inp.readFloat() } else null
                TapeItem(x, y, w, h, shape, color, thick, pts, rot, covered)
            }
            ITEM_MINDMAP -> {
                val ml = inp.readFloat(); val mt = inp.readFloat(); val mw = inp.readFloat(); val mh = inp.readFloat()
                val tidy = inp.readBoolean()
                val count = inp.readInt()
                val nodes = ArrayList<MindNode>(count.coerceIn(0, 10_000))
                repeat(count) {
                    val id = inp.readInt(); val parent = inp.readInt()
                    val nx = inp.readFloat(); val ny = inp.readFloat()
                    val text = inp.readStr()
                    nodes.add(MindNode(id, parent, nx, ny, text, inp.readInt()))
                }
                MindMapItem(x, y, w, h, nodes, ml, mt, mw, mh, tidy)
            }
            else -> null
        }
    }
}
