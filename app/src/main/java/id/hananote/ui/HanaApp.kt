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

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val noteId = openNote
        if (noteId != null && current != null && current.art.isEmpty() && !NoteLock.canSee(repo, current, unlocked, books)) {
            LockedNoteScreen(current, onBack = { openNote = null }, onUnlocked = {
                // Sudah memakai sidik jari/PIN: catatan ini dan buku-buku terkuncinya terbuka.
                NoteLock.markBooksOpen(repo.lockedBooksFor(current.bookId))
                NoteLock.markOpen(noteId)
            })
        } else if (noteId != null && repo.note(noteId)?.let { it.art.isEmpty() } == true) {
            key(noteId) {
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
            }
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
