package id.hananote.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import id.hananote.data.Repository
import id.hananote.data.Backups
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.TransformOrigin

/**
 * Tablet (lebar terpendek layar 600 dp ke atas) dan HP memakai tata letak yang berbeda:
 * tablet menampilkan rak dan isi buku sekaligus, HP memisahkannya ke dua layar.
 */
@Composable
fun HanaApp(repo: Repository, openRequest: MutableStateFlow<String?> = MutableStateFlow(null)) {
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    var openNote by rememberSaveable { mutableStateOf<String?>(null) }
    var openBook by rememberSaveable { mutableStateOf<String?>(null) }
    val appCtx = LocalContext.current

    // Dibuka dari widget layar utama.
    val request by openRequest.collectAsState()
    LaunchedEffect(request) {
        val id = request ?: return@LaunchedEffect
        repo.note(id)?.let { n ->
            openBook = n.bookId
            if (n.art.isNotEmpty()) openDrawingLocked(repo, appCtx, n) else openNote = n.id
        }
        openRequest.value = null
    }

    // Catatan terkunci terkunci lagi begitu ditutup atau berganti ke catatan lain.
    LaunchedEffect(openNote) { NoteLock.keepOnly(openNote) }
    // Dibaca langsung di pemeriksaan kunci, supaya layar berganti begitu sidik jari/PIN berhasil.
    val unlocked by NoteLock.open.collectAsState()
    val notes by repo.notes.collectAsState()
    val books by repo.books.collectAsState()
    val current = openNote?.let { id -> notes.firstOrNull { it.id == id } }
    val showLocked = current != null && (current.locked || repo.lockedBooksFor(current.bookId, books).isNotEmpty())
    DisposableEffect(showLocked) {
        NoteLock.hideFromRecents(appCtx, showLocked)
        onDispose { if (showLocked) NoteLock.hideFromRecents(appCtx, false) }
    }

    // Kembali dari catatan ke rak: kesempatan untuk cadangan otomatis.
    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(openNote) {
        if (openNote == null) repo.appScope.launch { Backups.maybeAuto(appContext) }
    }

    // Catatan yang sudah tidak ada (misalnya dihapus di perangkat lain): kembali ke rak.
    LaunchedEffect(openNote, notes) {
        if (openNote != null && current == null) openNote = null
    }
    // Titik asal zoom catatan yang sedang dibuka (tempat catatannya diketuk), supaya menutupnya mengecil ke sana lagi.
    val zoomFrom = remember { arrayOf(TransformOrigin.Center) }

    // Latar yang sedang tampil (latar buku yang dibuka, atau latar rak): digambar di bawah semua layar, supaya selama
    // gerak zoom/geser yang terlihat di sela-selanya latar itu sendiri, bukan hutan bawaan Liquid Glass.
    val shelfBg by repo.shelfBackdrop.collectAsState()
    val levelBg = openBook?.let { bid -> id.hananote.data.bookPath(books, bid).lastOrNull { it.backdrop.isNotBlank() }?.backdrop } ?: shelfBg

    Surface(Modifier.fillMaxSize().trackTouch(), color = MaterialTheme.colorScheme.background) {
     Box(Modifier.fillMaxSize()) {
      BackdropLayer(repo, levelBg, Modifier.matchParentSize())
      // Buka catatan: membesar dari catatan yang diketuk; tutup: mengecil kembali ke sana. Pindah antarcatatan: langsung.
      AnimatedContent(
        targetState = openNote,
        transitionSpec = {
            when {
                initialState == null && targetState != null -> TouchSpot.origin().let { o -> zoomFrom[0] = o; zoomOpen(o, wait = 100) }
                initialState != null && targetState == null -> zoomClose(zoomFrom[0], wait = 110)
                else -> noMotion()
            }
        },
        modifier = Modifier.fillMaxSize(),
        label = "catatan",
      ) { noteId ->
        val shown = noteId?.let { id -> notes.firstOrNull { it.id == id } }
        if (noteId != null && shown == null) {
            // Catatan yang baru saja hilang: kosong selama gerak penutupnya.
            Box(Modifier.fillMaxSize())
        } else if (noteId != null && shown != null && shown.art.isEmpty() && !NoteLock.canSee(repo, shown, unlocked, books)) {
            MotionPane(Modifier.blockTouches()) {
                LockedNoteScreen(shown, onBack = { openNote = null }, onUnlocked = {
                    // Sudah memakai sidik jari/PIN: catatan ini dan buku-buku terkuncinya terbuka.
                    NoteLock.markBooksOpen(repo.lockedBooksFor(shown.bookId))
                    NoteLock.markOpen(noteId)
                })
            }
        } else if (noteId != null && repo.note(noteId)?.let { it.art.isEmpty() } == true) {
            // Layar menulis dengan akar geraknya sendiri: kacanya tidak diukur ulang selama zoom buka/tutup.
            key(noteId) { MotionPane(Modifier.blockTouches()) {
                EditorScreen(
                    repo, noteId, isTablet,
                    onBack = { openNote = null },
                    onOpenNote = { id, page ->
                        if (page >= 0) {
                            repo.prefs.edit().putInt("page_$id", page).apply()
                            repo.pageJump.value = id to page
                        }
                        repo.note(id)?.let { openBook = it.bookId }
                        openNote = id
                    },
                )
            } }
        } else {
            LibraryScreen(
                repo = repo,
                isTablet = isTablet,
                selectedBookId = openBook,
                onSelectBook = { openBook = it },
                onOpenNote = { n ->
                    openBook = n.bookId
                    if (n.art.isNotEmpty()) openDrawingLocked(repo, appCtx, n) else openNote = n.id
                },
            )
        }
      }
     }
    }
}

/** Gambar yang dikunci: minta sidik jari/PIN dulu. */
private fun openDrawingLocked(repo: Repository, ctx: android.content.Context, n: id.hananote.data.Note) {
    if (NoteLock.canSee(repo, n)) { openDrawing(ctx, n); return }
    NoteLock.authenticate(ctx, "Buka “${n.title}”") { ok -> if (ok) openDrawing(ctx, n) }
}

/** Gambar di dalam buku dibuka di ruang gambar. */
private fun openDrawing(ctx: android.content.Context, n: id.hananote.data.Note) {
    if (!java.io.File(id.goresan.engine.Storage.dir(ctx, n.art), "doc.json").exists()) {
        android.widget.Toast.makeText(ctx, "Berkas gambar “${n.title}” tidak ditemukan.", android.widget.Toast.LENGTH_LONG).show()
        return
    }
    startDrawing(ctx, open = n.art)
}
