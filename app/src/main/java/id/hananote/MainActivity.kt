package id.hananote

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import id.hananote.data.CrashLog
import id.hananote.word.WordException
import id.hananote.ink.WordExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.setValue
import id.hananote.data.Backups
import id.hananote.data.Repository
import id.hananote.data.Sync
import kotlinx.coroutines.launch
import id.hananote.ink.Handwriting
import id.hananote.ink.InkLanguage
import id.hananote.ui.HanaApp
import id.hananote.ui.NoteLock
import id.hananote.ui.theme.HanaTheme
import id.hananote.ui.theme.isDarkTheme
import id.hananote.widget.HanaWidgets
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    /** Catatan yang diminta dibuka dari widget (diambil oleh layar utama lalu dikosongkan). */
    private val openRequest = MutableStateFlow<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleTestIntent(intent)
        if (!handleFileIntent(intent)) handleWidgetIntent(intent)
    }

    /**
     * Dokumen dari aplikasi lain ("Buka dengan WInote" atau "Bagikan" dari WhatsApp, pengelola berkas, …): dokumen
     * Word atau PDF menjadi catatan baru di buku yang terakhir dipakai, lalu langsung dibuka.
     */
    private fun handleFileIntent(intent: Intent?): Boolean {
        if (intent == null) return false
        val uri: Uri = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> androidx.core.content.IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        } ?: return false
        val app = applicationContext
        val repo = Repository.get(app)
        val type = intent.type ?: runCatching { contentResolver.getType(uri) }.getOrNull().orEmpty()
        val name = repo.displayName(app, uri).orEmpty()
        val pdf = type == "application/pdf" || uri.toString().endsWith(".pdf", ignoreCase = true)
        val lower = (name + " " + uri.toString()).lowercase()
        val sheet = !pdf && (type.contains("spreadsheet") || type.contains("excel") || type.contains("csv") ||
            type == "text/tab-separated-values" || Regex("""\.(xlsx|xlsm|xls|csv|tsv)\b""").containsMatchIn(lower))
        val slides = !pdf && !sheet && (type.contains("presentation") || type.contains("powerpoint") ||
            Regex("""\.(pptx|ppsx|ppt|pps)\b""").containsMatchIn(lower))
        Toast.makeText(
            this,
            if (pdf) "Membuka PDF…" else if (sheet) "Membuka lembar kerja…" else if (slides) "Membuka presentasi…" else "Membuka dokumen Word…",
            Toast.LENGTH_SHORT,
        ).show()
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val book = repo.importBook()
                    if (pdf) repo.createNoteFromPdf(app, book, uri) ?: throw WordException("PDF ini tidak bisa dibuka (rusak atau berkata sandi).")
                    else if (sheet) repo.createNoteFromSheet(app, book, uri)
                    else if (slides) repo.createNoteFromPptx(app, book, uri)
                    else repo.createNoteFromWord(app, book, uri)
                }
            }
            res.onSuccess { openRequest.value = it.id }
                .onFailure { e ->
                    CrashLog.note("buka berkas gagal: ${e.javaClass.simpleName}: ${e.message}")
                    val msg = (e as? WordException)?.message ?: (e as? id.hananote.sheet.SheetException)?.message
                        ?: (e as? id.hananote.slide.SlideException)?.message
                        ?: "Dokumen ${name.ifEmpty { "ini" }} tidak bisa dibuka."
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                }
        }
        // Sudah ditangani: jangan diulang bila layar dibuat ulang.
        setIntent(Intent(this, MainActivity::class.java))
        return true
    }

    /** Dari widget: buka catatan tertentu, atau buat catatan baru lalu buka. */
    private fun handleWidgetIntent(intent: Intent?) {
        when (intent?.action) {
            HanaWidgets.ACTION_OPEN -> intent.getStringExtra(HanaWidgets.EXTRA_NOTE)?.let { id ->
                // Dari widget satu catatan: langsung ke halaman yang diketuk.
                val page = intent.getIntExtra(HanaWidgets.EXTRA_PAGE, -1)
                if (page >= 0) {
                    val repo = Repository.get(applicationContext)
                    repo.prefs.edit().putInt("page_$id", page).apply()
                    repo.pageJump.value = id to page
                }
                openRequest.value = id
            }
            // Pintasan tekan lama ikon aplikasi.
            HanaWidgets.ACTION_RECORD -> id.hananote.ui.QuickNote.record.value = true
            HanaWidgets.ACTION_CAMERA -> id.hananote.ui.QuickNote.camera.value = true
            HanaWidgets.ACTION_NEW -> {
                val repo = Repository.get(applicationContext)
                // Uji: catatan baru dari berkas PDF di folder data aplikasi (seperti "Buka PDF untuk ditulisi…").
                val pdf = intent.getStringExtra("uji_pdf")
                // Uji: catatan baru dari dokumen Word di folder data aplikasi (seperti "Buka dokumen Word…").
                val word = intent.getStringExtra("uji_word")
                // Uji: catatan baru dari lembar kerja di folder data aplikasi (seperti "Buka Excel…").
                val sheetFile = intent.getStringExtra("uji_sheet")
                // Uji: catatan baru dari presentasi di folder data aplikasi (seperti "Buka PowerPoint…").
                val pptFile = intent.getStringExtra("uji_pptx")
                val n = if (pptFile != null) {
                    runCatching {
                        repo.createNoteFromPptx(applicationContext, repo.importBook(), android.net.Uri.fromFile(java.io.File(filesDir, pptFile)))
                    }.onFailure { CrashLog.note("uji pptx: ${it.javaClass.simpleName}: ${it.message}") }.getOrNull()
                } else if (sheetFile != null) {
                    runCatching {
                        repo.createNoteFromSheet(applicationContext, repo.importBook(), android.net.Uri.fromFile(java.io.File(filesDir, sheetFile)))
                    }.onFailure { CrashLog.note("uji sheet: ${it.javaClass.simpleName}: ${it.message}") }.getOrNull()
                } else if (word != null) {
                    runCatching {
                        repo.createNoteFromWord(applicationContext, repo.importBook(), android.net.Uri.fromFile(java.io.File(filesDir, word)))
                    }.onFailure { CrashLog.note("uji word: ${it.javaClass.simpleName}: ${it.message}") }.getOrNull()
                } else if (pdf != null) {
                    runCatching {
                        val quick = repo.createQuickNote()
                        repo.deleteNote(quick.id)
                        repo.deleteNoteForever(quick.id)
                        repo.createNoteFromPdf(applicationContext, quick.bookId, android.net.Uri.fromFile(java.io.File(filesDir, pdf)))
                    }.getOrNull()
                } else {
                    // Catatan cepat: buka dulu jendela "Catatan baru"; belum masuk buku mana pun.
                    id.hananote.ui.QuickNote.ask.value = true
                    null
                }
                // Uji (APK debug): beri nama catatan barunya.
                val name = intent.getStringExtra("uji_nama")
                if (n != null && name != null && (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                    repo.renameNote(n.id, name)
                }
                if (n != null) openRequest.value = n.id
            }
            else -> return
        }
        // Sudah ditangani: jangan diulang bila layar dibuat ulang.
        setIntent(Intent(this, MainActivity::class.java))
    }

    override fun onStart() {
        super.onStart()
        // Aplikasi tampil: ambil perubahan dari perangkat lain sekarang, lalu tiap beberapa menit.
        Sync.foreground(true)
        id.hananote.data.License.recheck()
        // Ditinggal lebih dari satu menit: catatan terkunci yang tadi dibuka terkunci lagi.
        NoteLock.back()
    }

    override fun onStop() {
        super.onStop()
        runCatching { android.webkit.CookieManager.getInstance().flush() }
        // Aplikasi ditinggalkan: kirim perubahan, dan buat cadangan otomatis bila sudah waktunya.
        Sync.foreground(false)
        NoteLock.away()
        val app = applicationContext
        Repository.get(app).appScope.launch { Backups.maybeAuto(app) }
    }

    /**
     * Uji (APK debug): "uji_gambar" = berkas gambar di folder data (dipisah koma) disisipkan ke catatan yang sedang
     * terbuka, sama seperti memilih dari galeri. "uji_ekspor_pdf" = catatan itu diekspor ke files/ekspor.pdf.
     */
    private fun handleImageTest(intent: Intent?) {
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) return
        intent?.getStringExtra("uji_perintah")?.let { cmd ->
            intent.removeExtra("uji_perintah")
            Repository.get(applicationContext).testCommand.value = cmd
        }
        intent?.getStringExtra("uji_gambar")?.let { names ->
            intent.removeExtra("uji_gambar")
            Repository.get(applicationContext).testImages.value = names.split(',').map { java.io.File(filesDir, it.trim()) }
        }
        val noteId = intent?.getStringExtra("uji_ekspor_pdf") ?: return
        intent.removeExtra("uji_ekspor_pdf")
        val repo = Repository.get(applicationContext)
        Thread {
            val out = java.io.File(filesDir, "ekspor.pdf")
            val done = java.io.File(filesDir, "ekspor-selesai.txt")
            out.delete()
            done.delete()
            val r = runCatching {
                val parts = repo.loadPages(noteId).map { it to repo.loadContent(noteId, it.id) }
                kotlinx.coroutines.runBlocking { id.hananote.ink.Exporter.writePdf(parts, repo.noteDir(noteId), out) {} }
            }
            done.writeText(r.exceptionOrNull()?.let { "GAGAL ${it.javaClass.simpleName}: ${it.message}" } ?: "OK")
        }.start()
    }

    /** Uji (APK debug): "uji_ekspor_word" = catatan itu diekspor ke Word "seperti halaman" (files/ekspor.docx). */
    private fun handleExportTest(intent: Intent?) {
        handleImageTest(intent)
        handleSheetExportTest(intent)
        handlePptxExportTest(intent)
        val noteId = intent?.getStringExtra("uji_ekspor_word") ?: return
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) return
        intent.removeExtra("uji_ekspor_word")
        val repo = Repository.get(applicationContext)
        Thread {
            val out = java.io.File(filesDir, "ekspor.docx")
            val done = java.io.File(filesDir, "ekspor-selesai.txt")
            out.delete()
            done.delete()
            val r = runCatching {
                val note = repo.notes.value.first { it.id == noteId }
                val parts = repo.loadPages(noteId).map { it to repo.loadContent(noteId, it.id) }
                WordExport.write(note.title, parts, repo.noteDir(noteId), repo.wordInfo(noteId), out) {}
            }
            done.writeText(r.exceptionOrNull()?.let { "GAGAL ${it.javaClass.simpleName}: ${it.message}" } ?: "OK")
        }.start()
    }

    /** Uji (APK debug): "uji_ekspor_pptx" = catatan itu diekspor ke PowerPoint (files/ekspor.pptx). */
    private fun handlePptxExportTest(intent: Intent?) {
        val noteId = intent?.getStringExtra("uji_ekspor_pptx") ?: return
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) return
        intent.removeExtra("uji_ekspor_pptx")
        val repo = Repository.get(applicationContext)
        Thread {
            val out = java.io.File(filesDir, "ekspor.pptx")
            val done = java.io.File(filesDir, "ekspor-selesai.txt")
            out.delete()
            done.delete()
            val r = runCatching {
                val note = repo.notes.value.first { it.id == noteId }
                val parts = repo.loadPages(noteId).map { it to repo.loadContent(noteId, it.id) }
                id.hananote.ink.PptxExport.write(note.title, parts, repo.noteDir(noteId), repo.pptxInfo(noteId), out) {}
            }
            done.writeText(r.exceptionOrNull()?.let { "GAGAL ${it.javaClass.simpleName}: ${it.message}" } ?: "OK")
        }.start()
    }

    /** Uji (APK debug): "uji_ekspor_excel" = tabel-tabel catatan itu diekspor ke Excel (files/ekspor.xlsx). */
    private fun handleSheetExportTest(intent: Intent?) {
        val noteId = intent?.getStringExtra("uji_ekspor_excel") ?: return
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) return
        intent.removeExtra("uji_ekspor_excel")
        val repo = Repository.get(applicationContext)
        Thread {
            val out = java.io.File(filesDir, "ekspor.xlsx")
            val done = java.io.File(filesDir, "ekspor-selesai.txt")
            out.delete()
            done.delete()
            val r = runCatching {
                val metas = repo.loadPages(noteId)
                val parts = metas.map { it to repo.loadContent(noteId, it.id) }
                val book = id.hananote.sheet.SheetLayout.export(parts, { m -> metas.indexOfFirst { it.id == m.id } + 1 }, repo.sheetInfo(noteId))
                out.outputStream().use { id.hananote.sheet.XlsxWriter.write(book, it) }
            }
            done.writeText(r.exceptionOrNull()?.let { "GAGAL ${it.javaClass.simpleName}: ${it.message}" } ?: "OK")
        }.start()
    }

    /**
     * Uji (APK debug): "uji_widget" = pasang widget "Satu catatan" untuk catatan itu di layar utama (lewat dialog
     * peluncur); setelah dipasang, peluncur memanggil kembali dengan "uji_widget_ok" + nomor widgetnya.
     */
    private fun handleWidgetTest(intent: Intent?) {
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) return
        val ok = intent?.getStringExtra("uji_widget_ok")
        if (ok != null) {
            val wid = intent.getIntExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
            intent.removeExtra("uji_widget_ok")
            if (wid >= 0) {
                HanaWidgets.setNoteFor(applicationContext, wid, ok)
                HanaWidgets.update(applicationContext, android.appwidget.AppWidgetManager.getInstance(applicationContext), wid, recent = false)
                java.io.File(filesDir, "widget-ok.txt").writeText("$wid")
            }
            return
        }
        val noteId = intent?.getStringExtra("uji_widget") ?: return
        intent.removeExtra("uji_widget")
        val mgr = android.appwidget.AppWidgetManager.getInstance(applicationContext)
        val back = Intent(this, MainActivity::class.java).putExtra("uji_widget_ok", noteId)
        val pi = android.app.PendingIntent.getActivity(
            this, 77, back, android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE,
        )
        runCatching { mgr.requestPinAppWidget(android.content.ComponentName(this, id.hananote.widget.NoteWidget::class.java), null, pi) }
    }

    /** Uji (APK debug): "uji_sinkron" = sinkron sekarang, hasilnya ditulis ke sinkron-hasil.txt di folder data. */
    private fun handleTestIntent(intent: Intent?) {
        handleExportTest(intent)
        handleWidgetTest(intent)
        // Uji (APK debug): "uji_lisensi" = kunci | coba | ok | buka (memaksa tampilan lisensi, tanpa server).
        intent?.getStringExtra("uji_lisensi")?.let { mode ->
            intent.removeExtra("uji_lisensi")
            if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                id.hananote.data.License.debugSet(
                    when (mode) {
                        "kunci" -> id.hananote.data.License.State.Locked(id.hananote.data.License.Reason.NOT_BOUGHT, "Email contoh@gmail.com belum terdaftar. Pastikan memakai akun Google yang sama dengan email saat membeli.")
                        "coba" -> id.hananote.data.License.State.Trial(5)
                        "ok" -> id.hananote.data.License.State.Ok("contoh@gmail.com", 9)
                        else -> id.hananote.data.License.State.Off
                    },
                )
            }
        }
        // Uji (APK debug): "uji_latar" = berkas di folder data (dipisah koma) ditambahkan ke pustaka latar kertas;
        // "uji_ai_teks" = teks yang dikirim tombol Asisten AI, dan jendela AI dibuka.
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            intent?.getStringExtra("uji_latar")?.let { names ->
                intent.removeExtra("uji_latar")
                val repo = Repository.get(applicationContext)
                names.split(',').forEach { n -> repo.addBackgroundFromFile(java.io.File(filesDir, n.trim())) }
            }
            intent?.getStringExtra("uji_ai_teks")?.let { txt ->
                intent.removeExtra("uji_ai_teks")
                id.hananote.ui.AiPanel.textSource = { txt }
                id.hananote.ui.AiPanel.open()
            }
        }
        // Uji (APK debug): "uji_kuki" = set | baca. Memeriksa apakah cookie WebView (login Asisten AI) bertahan setelah proses dimatikan.
        intent?.getStringExtra("uji_kuki")?.let { mode ->
            intent.removeExtra("uji_kuki")
            if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                val cm = android.webkit.CookieManager.getInstance()
                val u = "https://chatgpt.com/"
                when (mode) {
                    "set" -> {
                        cm.setCookie(u, "ujia=1; Path=/; Secure")
                        cm.setCookie(u, "ujic=1; Path=/; Secure; Max-Age=86400")
                    }
                    "setflush" -> {
                        cm.setCookie(u, "ujib=1; Path=/; Secure")
                        cm.flush()
                    }
                }
                android.util.Log.i("UJI_KUKI", mode + " => " + (cm.getCookie(u) ?: "(kosong)"))
            }
        }
        // Uji (APK debug): "uji_kunci" = kunci (atau buka bila uji_kunci_lepas) catatan itu lewat sidik jari/PIN.
        intent?.getStringExtra("uji_kunci")?.let { id ->
            intent.removeExtra("uji_kunci")
            if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                val on = !intent.getBooleanExtra("uji_kunci_lepas", false)
                NoteLock.authenticate(this, "Uji kunci") { ok -> if (ok) Repository.get(applicationContext).setNoteLocked(id, on) }
            }
        }
        if (intent?.getBooleanExtra("uji_sinkron", false) != true) return
        if (Repository.testConfig(applicationContext) == null) return
        intent.removeExtra("uji_sinkron")
        val repo0 = Repository.get(applicationContext)
        // Uji: ganti judul ("id|judul") atau hapus catatan sebelum sinkron.
        intent.getStringExtra("uji_judul")?.split("|", limit = 2)?.takeIf { it.size == 2 }?.let { repo0.renameNote(it[0], it[1]) }
        intent.getStringExtra("uji_hapus")?.let { repo0.deleteNote(it) }
        val repo = Repository.get(applicationContext)
        Thread {
            val out = java.io.File(repo.dataRoot, "sinkron-hasil.txt")
            out.delete()
            val r = Sync.runNowBlocking()
            out.writeText(r)
        }.start()
    }

    /**
     * Tombol panah dari keyboard fisik: kolom teks Compose menganggap keyboard yang punya tombol arah sebagai
     * "D-pad" dan memindahkan sorotan fokus ke tombol lain, bukan memindahkan kursor. Diteruskan seolah dari keyboard
     * virtual, supaya di kolom teks mana pun kursornya yang bergerak.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val arrow = event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
            event.keyCode == KeyEvent.KEYCODE_DPAD_UP || event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
        val dev = event.device
        if (arrow && dev != null && !dev.isVirtual && dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC) {
            val copy = KeyEvent(
                event.downTime, event.eventTime, event.action, event.keyCode, event.repeatCount, event.metaState,
                KeyCharacterMap.VIRTUAL_KEYBOARD, event.scanCode, event.flags, event.source,
            )
            return super.dispatchKeyEvent(copy)
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        preferHighRefreshRate()
    }

    /**
     * Minta laju layar tertinggi yang didukung (Xiaomi Pad 7: 144 Hz) dengan resolusi yang sama. Tanpa ini
     * banyak sistem, termasuk HyperOS, menjalankan aplikasi pada 60 Hz sehingga tulisan terasa tertinggal pena.
     */
    @Suppress("DEPRECATION")
    private fun preferHighRefreshRate() {
        runCatching {
            val d = (if (Build.VERSION.SDK_INT >= 30) display else null)
                ?: windowManager.defaultDisplay
                ?: return
            val cur = d.mode
            val best = d.supportedModes
                .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
                .maxByOrNull { it.refreshRate } ?: return
            val lp = window.attributes
            if (lp.preferredDisplayModeId != best.modeId) {
                lp.preferredDisplayModeId = best.modeId
                lp.preferredRefreshRate = best.refreshRate
                window.attributes = lp
            }
        }
        // Android 15 ke atas: jangan turunkan kecepatan layar untuk hemat daya saat ada gerak, dan naikkan saat disentuh.
        if (Build.VERSION.SDK_INT >= 35) runCatching {
            window.setFrameRatePowerSavingsBalanced(false)
            window.setFrameRateBoostOnTouchEnabled(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        preferHighRefreshRate()
        val repo = Repository.get(applicationContext)
        id.hananote.data.License.init(applicationContext)
        Sync.init(applicationContext)
        // Pengingat tenggat: pasang alarm berikutnya (juga sesudah aplikasi diperbarui).
        id.hananote.data.Reminders.poke(applicationContext, 4_000L)
        if (savedInstanceState == null) {
            handleTestIntent(intent)
            if (!handleFileIntent(intent)) handleWidgetIntent(intent)
        }
        Handwriting.language = runCatching {
            InkLanguage.valueOf(repo.prefs.getString("hw_lang", InkLanguage.AUTO.name) ?: InkLanguage.AUTO.name)
        }.getOrDefault(InkLanguage.AUTO)
        if (savedInstanceState == null) id.hananote.ui.preloadCovers(repo)
        setContent {
            val theme by repo.theme.collectAsState()
            val dark = isDarkTheme(theme)
            // Ikon bilah status ikut terang/gelap sesuai tema yang dipilih, bukan tema sistem.
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            HanaTheme(theme) {
                // Liquid Glass: bila latar rak dipilih (foto, warna, gradasi), semua kaca di aplikasi (termasuk menu dan
                // jendela) memburamkan latar itu, bukan hutan hijau bawaan. Editor dan buku berlatar sendiri menimpanya.
                val shelfBg by repo.shelfBackdrop.collectAsState()
                var appSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
                val appGlass = id.hananote.ui.rememberLibraryGlass(repo, shelfBg, appSize)
                androidx.compose.runtime.CompositionLocalProvider(
                    id.hananote.ui.theme.LocalLiquidBackdrop provides (appGlass ?: id.hananote.ui.theme.LocalLiquidBackdrop.current),
                ) {
                    id.hananote.ui.LicenseGate {
                        androidx.compose.foundation.layout.Box(
                            androidx.compose.ui.Modifier.fillMaxSize().onSizeChanged { appSize = it },
                        ) {
                            HanaApp(repo, openRequest)
                            id.hananote.ui.AiPanelHost()
                        }
                    }
                }
            }
        }
    }
}
