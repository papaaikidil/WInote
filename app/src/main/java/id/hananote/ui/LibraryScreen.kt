@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package id.hananote.ui

import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Mic
import java.io.File
import id.hananote.ui.theme.Glass
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.grid.LazyGridState
import id.hananote.ui.theme.LIQUID_TINTS
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import id.hananote.ui.theme.LocalGlass
import id.hananote.ui.theme.liquid
import id.hananote.ui.theme.glassTint
import id.hananote.ui.theme.onGlassTint
import androidx.compose.material.icons.filled.Tune
import kotlin.math.roundToInt
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import id.hananote.word.WordException
import android.content.Context
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DocumentScanner
import android.content.Intent
import android.widget.Toast
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.goresan.DrawActivity
import id.goresan.engine.Storage
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.FloatingActionButton
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Wallpaper
import id.hananote.data.Backdrop
import id.hananote.data.Reminders
import androidx.compose.material.icons.filled.Update
import id.hananote.data.notesOrder
import id.hananote.data.shelfOrder
import id.hananote.data.topBooks
import id.hananote.data.childBooks
import id.hananote.data.bookPath
import id.hananote.data.bookTree
import id.hananote.data.descendantBooks
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.ui.text.font.FontFamily
import id.hananote.data.CrashLog
import id.hananote.data.Accent
import id.hananote.data.ThemeMode
import id.hananote.data.Book
import id.hananote.data.BookColors
import id.hananote.data.Note
import id.hananote.data.PaperColors
import id.hananote.data.PaperSize
import id.hananote.data.PaperTemplate
import id.hananote.data.Repository
import id.hananote.data.SearchHit
import id.hananote.ink.PageIndexer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import androidx.compose.foundation.layout.fillMaxHeight

/** Apa yang akan disimpan di buku pilihan. */
private enum class Pick(val title: String) {
    NOTE("Simpan catatan di buku mana?"),
    SCAN("Pindai ke buku mana?"),
    DRAW("Simpan gambar di buku mana?"),
}

private sealed interface LibDialog {
    /** Pindahkan catatan cepat ke sebuah buku. */
    data class MoveQuick(val note: Note) : LibDialog
    data object Theme : LibDialog
    data object Backup : LibDialog
    data object Sync : LibDialog
    data class Crash(val fresh: Boolean) : LibDialog
    /** Buku baru; [parent] tidak kosong = sub-buku. [then] = lanjutan setelah bukunya jadi (catatan, pindai, gambar). */
    data class NewBook(val parent: String = "", val then: Pick? = null) : LibDialog
    data class MoveBook(val book: Book) : LibDialog
    data class EditBook(val book: Book) : LibDialog
    data class DeleteBook(val book: Book, val count: Int) : LibDialog
    data class NewNote(val bookId: String) : LibDialog
    data class RenameNote(val note: Note) : LibDialog
    data class MoveNote(val note: Note) : LibDialog
    data class DeleteNote(val note: Note) : LibDialog
    /** Banyak buku/catatan sekaligus (mode pilih banyak). */
    data class DeleteMany(val books: List<Book>, val notes: List<Note>) : LibDialog
    data class MoveMany(val books: List<Book>, val notes: List<Note>) : LibDialog
    data object Trash : LibDialog
    /** Mengunci catatan butuh kunci layar HP. */
    data object ScreenLock : LibDialog
    /** Semua tugas bertenggat yang belum selesai. */
    data object Deadlines : LibDialog
    /** Pilih buku tujuan untuk catatan baru, pindaian, atau gambar dari tombol tambah di beranda. */
    data class PickBook(val pick: Pick) : LibDialog
    /** Latar di dalam buku ini. */
    data class BookBackdrop(val book: Book) : LibDialog
}

/** Aksi yang dipakai kartu buku dan kartu catatan. */
/** Jenis berkas Word yang bisa dibuka (.docx, .doc, .docm). */
private val WORD_TYPES = arrayOf(
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/msword",
    "application/vnd.ms-word.document.macroEnabled.12",
)

/** Presentasi PowerPoint (.pptx, juga .ppt lama yang diberi tahu supaya disimpan ulang). */
private val PPTX_TYPES = arrayOf(
    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    "application/vnd.openxmlformats-officedocument.presentationml.slideshow",
    "application/vnd.ms-powerpoint",
)

/** Jenis lembar kerja yang bisa dibuka (.xlsx, .csv; .xls lama diberi tahu supaya disimpan ulang). */
private val SHEET_TYPES = arrayOf(
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.ms-excel",
    "text/csv",
    "text/comma-separated-values",
    "text/tab-separated-values",
    "application/csv",
)

/** Pilihan banyak buku/catatan: aktif begitu ada yang dipilih (lewat menu tahan → Pilih). */
private class LibSelect {
    var active by mutableStateOf(false)
    var ids by mutableStateOf(setOf<String>())
    fun start(id: String) { active = true; ids = setOf(id) }
    fun toggle(id: String) {
        ids = if (id in ids) ids - id else ids + id
        if (ids.isEmpty()) active = false
    }
    fun clear() { active = false; ids = emptySet() }
}

private class LibActions(
    val sel: LibSelect,
    val pinMany: (List<Book>, List<Note>, Boolean) -> Unit,
    val lockMany: (List<Book>, List<Note>, Boolean) -> Unit,
    val selectBook: (String?) -> Unit,
    val openNote: (Note) -> Unit,
    val search: () -> Unit,
    val show: (LibDialog?) -> Unit,
    val importPdf: (bookId: String) -> Unit,
    val importWord: (bookId: String) -> Unit,
    val importSheet: (bookId: String) -> Unit,
    val importPptx: (bookId: String) -> Unit,
    val scanDoc: (bookId: String) -> Unit,
    val pinBook: (Book, Boolean) -> Unit,
    val pinNote: (Note, Boolean) -> Unit,
    val lockNote: (Note, Boolean) -> Unit,
    val lockBook: (Book, Boolean) -> Unit,
    val reorderBooks: (List<String>) -> Unit,
    val reorderNotes: (bookId: String, ids: List<String>) -> Unit,
    val autoNoteOrder: (bookId: String) -> Unit,
)

/**
 * Hubungkan seretan dengan daftar yang sedang tampil: yang disematkan hanya bisa berpindah di antara
 * yang disematkan, begitu juga yang tidak. Hasil urutan baru (id) diteruskan ke [commit].
 */
private fun <T> bindReorder(r: ReorderState, list: List<T>, pinned: (T) -> Boolean, id: (T) -> String, commit: (List<String>) -> Unit) {
    val pinnedCount = list.count(pinned)
    r.clamp = { from, to ->
        val item = list.getOrNull(from)
        when {
            item == null || list.isEmpty() -> from
            pinned(item) -> to.coerceIn(0, maxOf(0, pinnedCount - 1))
            else -> to.coerceIn(minOf(pinnedCount, list.lastIndex), list.lastIndex)
        }
    }
    r.onMove = { from, to ->
        if (from in list.indices && to in list.indices) {
            val l = list.toMutableList()
            l.add(to, l.removeAt(from))
            commit(l.map(id))
        }
    }
}

/** Tanda kecil untuk buku atau catatan yang disematkan. */
@Composable
private fun PinBadge(modifier: Modifier) {
    Box(
        modifier
            .size(26.dp)
            .shadow(2.dp, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.PushPin, contentDescription = "Disematkan", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(15.dp))
    }
}

/** Tanda gembok di sampul buku yang dikunci. */
@Composable
private fun LockBadge(modifier: Modifier, small: Boolean = false) {
    Box(
        modifier
            .size(if (small) 22.dp else 26.dp)
            .shadow(2.dp, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 1f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Lock, contentDescription = "Dikunci", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(if (small) 13.dp else 15.dp))
    }
}

@Composable
fun LibraryScreen(
    repo: Repository,
    isTablet: Boolean,
    selectedBookId: String?,
    onSelectBook: (String?) -> Unit,
    onOpenNote: (Note) -> Unit,
    /** Tertutup layar menulis: tidak ikut diperbarui setiap kali catatan disimpan (menulis tetap ringan). */
    paused: Boolean = false,
) {
    val books = repo.books.collectUnlessPaused(paused)
    val notes = repo.notes.collectUnlessPaused(paused)
    val thumbs = repo.thumbsVersion.collectUnlessPaused(paused)
    var dialog by remember { mutableStateOf<LibDialog?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }

    val shelf = remember(books) { shelfOrder(topBooks(books)) }
    val counts = remember(notes) { notes.groupingBy { it.bookId }.eachCount() }
    // Tiap kali layar ini tampil lagi (misalnya selesai menggambar), gambar baru dimasukkan ke bukunya.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, ev -> if (ev == Lifecycle.Event.ON_RESUME) repo.appScope.launch { repo.syncArtNotes() } }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    // Impor PDF: pemilih berkas harus tetap ada sampai hasilnya kembali, jadi dipasang di layar rak.
    val context = LocalContext.current
    var pdfBook by remember { mutableStateOf<String?>(null) }
    var pdfBusy by remember { mutableStateOf(false) }
    var pdfError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val book = pdfBook
        if (uri != null && book != null) {
            pdfBusy = true
            scope.launch {
                val note = withContext(Dispatchers.IO) { runCatching { repo.createNoteFromPdf(context.applicationContext, book, uri) }.getOrNull() }
                pdfBusy = false
                if (note != null) onOpenNote(note) else pdfError = true
            }
        }
    }
    // Dokumen Word: jadi catatan baru yang teks dan tabelnya bisa diedit.
    var wordBusy by remember { mutableStateOf(false) }
    var wordError by remember { mutableStateOf<String?>(null) }
    val pickWord = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val book = pdfBook
        if (uri != null && book != null) {
            wordBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) { runCatching { repo.createNoteFromWord(context.applicationContext, book, uri) } }
                wordBusy = false
                res.onSuccess { onOpenNote(it) }.onFailure { e ->
                    CrashLog.note("buka Word gagal: ${e.javaClass.simpleName}: ${e.message}")
                    wordError = (e as? WordException)?.message
                        ?: if (e is OutOfMemoryError) "Dokumen terlalu besar untuk dibuka." else "Dokumen ini tidak bisa dibuka."
                }
            }
        }
    }
    // Lembar kerja Excel/CSV: jadi catatan baru berisi tabel yang bisa diedit (satu halaman per sheet).
    var sheetBusy by remember { mutableStateOf(false) }
    val pickSheet = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val book = pdfBook
        if (uri != null && book != null) {
            sheetBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) { runCatching { repo.createNoteFromSheet(context.applicationContext, book, uri) } }
                sheetBusy = false
                res.onSuccess { onOpenNote(it) }.onFailure { e ->
                    CrashLog.note("buka lembar kerja gagal: ${e.javaClass.simpleName}: ${e.message}")
                    wordError = (e as? id.hananote.sheet.SheetException)?.message
                        ?: if (e is OutOfMemoryError) "Lembar kerja terlalu besar untuk dibuka." else "Lembar kerja ini tidak bisa dibuka."
                }
            }
        }
    }
    // Presentasi PowerPoint: jadi catatan baru, satu halaman per slide, bisa diedit dan diputar.
    var pptxBusy by remember { mutableStateOf(false) }
    val pickPptx = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val book = pdfBook
        if (uri != null && book != null) {
            pptxBusy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) { runCatching { repo.createNoteFromPptx(context.applicationContext, book, uri) } }
                pptxBusy = false
                res.onSuccess { onOpenNote(it) }.onFailure { e ->
                    CrashLog.note("buka presentasi gagal: ${e.javaClass.simpleName}: ${e.message}")
                    wordError = (e as? id.hananote.slide.SlideException)?.message
                        ?: if (e is OutOfMemoryError) "Presentasi terlalu besar untuk dibuka." else "Presentasi ini tidak bisa dibuka."
                }
            }
        }
    }
    // Pindai dokumen: hasil PDF-nya langsung jadi catatan baru di buku yang dipilih.
    var scanError by remember { mutableStateOf<String?>(null) }
    val scanner = rememberDocScanner(
        onPdf = { uri, _ ->
            val book = pdfBook
            if (book != null) {
                pdfBusy = true
                scope.launch {
                    val note = withContext(Dispatchers.IO) { runCatching { repo.createNoteFromPdf(context.applicationContext, book, uri, "Pindaian") }.getOrNull() }
                    pdfBusy = false
                    if (note != null) onOpenNote(note) else pdfError = true
                }
            }
        },
        onError = { scanError = it },
    )
    scanError?.let { msg ->
        AlertDialog(
            onDismissRequest = { scanError = null },
            title = { Text("Pemindai belum bisa dipakai") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { scanError = null }) { Text("OK") } },
        )
    }
    val actions = remember {
        LibActions(
            sel = LibSelect(),
            pinMany = { bs, ns, on ->
                bs.forEach { repo.setBookPinned(it.id, on) }
                ns.forEach { repo.setNotePinned(it.id, on) }
            },
            lockMany = { bs, ns, on ->
                if (on && !NoteLock.deviceSecure(context)) dialog = LibDialog.ScreenLock
                else NoteLock.authenticate(context, if (on) "Kunci yang dipilih" else "Lepas kunci yang dipilih") { ok ->
                    if (ok) {
                        bs.forEach { repo.setBookLocked(it.id, on) }
                        ns.forEach { repo.setNoteLocked(it.id, on) }
                        if (on) NoteLock.markBooksOpen(bs.map { it.id })
                    }
                }
            },
            selectBook = onSelectBook,
            openNote = onOpenNote,
            search = { searching = true },
            show = { dialog = it },
            importPdf = { book ->
                pdfBook = book
                runCatching { pickPdf.launch(arrayOf("application/pdf")) }
            },
            importWord = { book ->
                pdfBook = book
                runCatching { pickWord.launch(WORD_TYPES) }
            },
            importSheet = { book ->
                pdfBook = book
                runCatching { pickSheet.launch(SHEET_TYPES) }
            },
            importPptx = { book ->
                pdfBook = book
                runCatching { pickPptx.launch(PPTX_TYPES) }
            },
            scanDoc = { book ->
                pdfBook = book
                scanner()
            },
            pinBook = { b, on -> repo.setBookPinned(b.id, on) },
            pinNote = { n, on -> repo.setNotePinned(n.id, on) },
            lockBook = { b, on ->
                if (on && !NoteLock.deviceSecure(context)) dialog = LibDialog.ScreenLock
                else NoteLock.authenticate(context, if (on) "Kunci buku “${b.title}”" else "Lepas kunci buku “${b.title}”") { ok ->
                    if (ok) {
                        repo.setBookLocked(b.id, on)
                        // Yang baru dikunci sedang terbuka di layar: tetap terbuka sampai ditinggalkan.
                        if (on) NoteLock.markBooksOpen(listOf(b.id))
                    }
                }
            },
            lockNote = { n, on ->
                if (on && !NoteLock.deviceSecure(context)) dialog = LibDialog.ScreenLock
                else NoteLock.authenticate(context, if (on) "Kunci “${n.title}”" else "Lepas kunci “${n.title}”") { ok ->
                    if (ok) repo.setNoteLocked(n.id, on)
                }
            },
            reorderBooks = { ids -> repo.reorderBooks(ids) },
            reorderNotes = { bookId, ids -> repo.reorderNotes(bookId, ids) },
            autoNoteOrder = { bookId -> repo.autoNoteOrder(bookId) },
        )
    }
    if (pdfBusy) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Membuka PDF") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(14.dp))
                    Text("Menyiapkan halaman…")
                }
            },
            confirmButton = {},
        )
    }
    if (pptxBusy) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Membuka presentasi") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(14.dp))
                    Text("Menyusun slide…")
                }
            },
            confirmButton = {},
        )
    }
    if (sheetBusy) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Membuka lembar kerja") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(14.dp))
                    Text("Menyusun tabel…")
                }
            },
            confirmButton = {},
        )
    }
    if (wordBusy) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Membuka dokumen Word") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(14.dp))
                    Text("Menyusun halaman…")
                }
            },
            confirmButton = {},
        )
    }
    wordError?.let { msg ->
        AlertDialog(
            onDismissRequest = { wordError = null },
            title = { Text("Berkas tidak bisa dibuka") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { wordError = null }) { Text("OK") } },
        )
    }
    if (pdfError) {
        AlertDialog(
            onDismissRequest = { pdfError = false },
            title = { Text("PDF tidak bisa dibuka") },
            text = { Text("Berkasnya mungkin rusak atau dikunci kata sandi.") },
            confirmButton = { TextButton(onClick = { pdfError = false }) { Text("OK") } },
        )
    }

    if (searching) {
        SearchScreen(
            repo = repo,
            onClose = { searching = false },
            onOpen = { hit ->
                // Buka catatan tepat di halaman yang cocok.
                if (hit.pageIndex >= 0) repo.prefs.edit().putInt("page_${hit.note.id}", hit.pageIndex).apply()
                searching = false
                onOpenNote(hit.note)
            },
        )
        return
    }

    // Rak berupa kisi sampul buku; buka buku untuk melihat catatannya (tablet dan HP sama).
    val current = books.firstOrNull { it.id == selectedBookId }
    // Kembali dari sub-buku ke buku induknya, dari buku paling atas ke rak.
    val up = current?.parent?.takeIf { p -> p.isNotEmpty() && books.any { it.id == p } }
    BackHandler(enabled = current != null) { onSelectBook(up) }
    // Pilihan banyak: tombol kembali membatalkan pilihan dulu; pindah buku juga membatalkannya.
    BackHandler(enabled = actions.sel.active) { actions.sel.clear() }
    LaunchedEffect(selectedBookId) { actions.sel.clear() }
    // Buku terkunci terkunci lagi begitu ditinggalkan (buku yang sedang dibuka dan induknya tetap terbuka).
    val unlocked by NoteLock.open.collectAsState()
    LaunchedEffect(selectedBookId, books) { NoteLock.keepBooks(bookPath(books, selectedBookId ?: "").map { it.id }) }
    val shelfBg by repo.shelfBackdrop.collectAsState()
    // Liquid Glass: kaca (menu samping, label judul, menu) memburamkan latar yang benar-benar tampil (foto, warna,
    // atau gradasi rak/buku), bukan latar bawaan, supaya warnanya sesuai foto.
    // Latar rak sudah disediakan untuk seluruh aplikasi (MainActivity); di sini hanya latar milik buku.
    // Di dalam buku: gaya kaca daftar catatan sendiri (titik tiga › Gaya kaca daftar catatan), terpisah dari beranda.
    val bookG by repo.bookGlass.collectAsState()
    val gHome = LocalGlass.current
    fun glassFor(level: Book?) = if (level == null || !gHome.liquid) gHome else gHome.copy(
        tint = bookG.tint, see = bookG.see, seeBar = bookG.see,
        clear = bookG.see * id.hananote.ui.theme.Glass.MAX_CLEAR / 100,
        blur = bookG.blur, shine = bookG.shine / 100f, refract = bookG.refract,
        body = if (bookG.tint == "BENING") Color.Unspecified else id.hananote.ui.theme.liquidTintColor(bookG.tint),
    )
    // Arah perpindahan: masuk lebih dalam (buka buku/sub-buku) atau kembali (ke buku induk atau beranda).
    val shownId = current?.id
    val atHome = shownId == null
    val nav = remember { arrayOf<String?>(shownId) }
    val back = remember { booleanArrayOf(false) }
    if (nav[0] != shownId) {
        val depth = { id: String? -> if (id == null) 0 else bookPath(books, id).size }
        back[0] = depth(shownId) < depth(nav[0])
        nav[0] = shownId
    }
    val goingBack = back[0]

    // Satu tingkat (beranda, atau isi satu buku): latar, kaca, dan layarnya, di dalam akar geraknya sendiri.
    val pane: @Composable (Book?, Modifier) -> Unit = { level, mod ->
        val levelUp = level?.parent?.takeIf { p -> p.isNotEmpty() && books.any { it.id == p } }
        // Latar: milik buku ini, atau buku induk terdekat yang punya latar, atau latar rak.
        val bg = if (level == null) shelfBg else bookPath(books, level.id).lastOrNull { it.backdrop.isNotBlank() }?.backdrop ?: shelfBg
        val custom = Backdrop.parse(bg).kind != Backdrop.Kind.DEFAULT
        CompositionLocalProvider(LocalGlass provides glassFor(level)) {
            var libSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
            // Di dalam buku latar buram dibuat sendiri (blur daftar catatan); di beranda memakai latar rak seluruh aplikasi.
            val libGlass = rememberLibraryGlass(repo, if (level != null || bg != shelfBg) bg else "", libSize)
            Box(Modifier.fillMaxSize().then(mod).onSizeChanged { libSize = it }) {
              MotionPane {
                if (custom) BackdropLayer(repo, bg, Modifier.fillMaxSize())
                val scheme = MaterialTheme.colorScheme
                val textColorMap by repo.textColors.collectAsState()
                val textFontMap by repo.textFonts.collectAsState()
                val textSizeMap by repo.textSizes.collectAsState()
                MaterialTheme(colorScheme = if (custom) scheme.copy(background = Color.Transparent) else scheme, typography = MaterialTheme.typography) {
                  CompositionLocalProvider(
                      LocalTextColors provides TextColors(textColorMap, textFontMap, textSizeMap),
                      id.hananote.ui.theme.LocalLiquidBackdrop provides (libGlass ?: id.hananote.ui.theme.LocalLiquidBackdrop.current),
                  ) {
                    if (level == null) ShelfScreen(repo, shelf, counts, actions, books)
                    else if (!NoteLock.canSeeBook(repo, level.id, unlocked, books)) LockedBookScreen(level, onBack = { onSelectBook(levelUp) }, onUnlocked = {
                        NoteLock.markBooksOpen(repo.lockedBooksFor(level.id))
                    })
                    else BookScreen(repo, level, notes, counts[level.id] ?: 0, thumbs, actions, books, counts, onUp = { onSelectBook(levelUp) })
                  }
                }
              }
            }
        }
    }

    // Beranda tetap tersusun di bawah daftar catatan (hanya tidak digambar), jadi kembali ke beranda tidak perlu
    // menyusunnya dari awal: geraknya tidak tersendat. Bila dibuka langsung di dalam buku (mis. sesudah menutup
    // catatan), beranda disusun sebentar kemudian, sesudah gerak penutupnya selesai.
    var shelfAlive by remember { mutableStateOf(atHome) }
    LaunchedEffect(atHome) {
        if (atHome) shelfAlive = true
        else if (!shelfAlive) { kotlinx.coroutines.delay(900); shelfAlive = true }
    }
    // Gerak beranda: memudar sambil membesar saat buku dibuka; masuk bergeser seperti karet saat kembali.
    val shelfFade = remember { androidx.compose.animation.core.Animatable(if (atHome) 1f else 0f) }
    val shelfSlide = remember { androidx.compose.animation.core.Animatable(1f) }
    val shelfOrigin = remember { arrayOf(androidx.compose.ui.graphics.TransformOrigin.Center) }
    val shelfDrawn by remember { androidx.compose.runtime.derivedStateOf { shelfFade.value > 0.002f } }
    val firstNav = remember { booleanArrayOf(true) }
    LaunchedEffect(atHome) {
        if (firstNav[0]) { firstNav[0] = false; return@LaunchedEffect }
        MotionClock.busyFor(ZOOM_TOTAL_MS + 200)
        if (atHome) {
            shelfFade.snapTo(1f)
            shelfSlide.snapTo(0f)
            shelfSlide.animateTo(1f, shelfBackSpec())
        } else {
            shelfOrigin[0] = TouchSpot.origin()
            shelfSlide.snapTo(1f)
            shelfFade.animateTo(0f, shelfOpenSpec())
        }
    }

    CompositionLocalProvider(LocalGlass provides glassFor(current)) {
    Box(Modifier.fillMaxSize()) {
        if (atHome || shelfAlive) pane(
            null,
            Modifier
                .graphicsLayer {
                    val f = shelfFade.value
                    val q = shelfSlide.value
                    // Selama bergerak: beranda digambar sekali ke lapisan perangkat keras, lalu hanya gambar itu
                    // yang diperbesar/digeser di setiap bingkai (tidak digambar ulang tiap bingkai).
                    compositingStrategy = if ((f > 0.002f && f < 0.998f) || q < 0.999f || q > 1.001f)
                        androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                        else androidx.compose.ui.graphics.CompositingStrategy.Auto
                    if (f < 1f) {
                        val sc = 1f + 0.08f * (1f - f)
                        scaleX = sc
                        scaleY = sc
                        alpha = f.coerceIn(0f, 1f)
                        transformOrigin = shelfOrigin[0]
                    } else {
                        val k = 1f - q
                        translationX = -size.width / 6f * k
                        scaleX = 1f + 0.07f * k
                        scaleY = 1f - 0.025f * k
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                    }
                }
                // Tersembunyi di bawah daftar catatan: tidak digambar sama sekali.
                .drawWithContent { if (atHome || shelfDrawn) drawContent() },
        )
        // Buka buku: membesar dari buku yang diketuk. Kembali ke beranda: daftar catatan bergeser keluar ke kanan.
        AnimatedContent(
            targetState = shownId,
            transitionSpec = {
                MotionClock.busyFor(ZOOM_TOTAL_MS + 200)
                when {
                    initialState == null && targetState != null -> bookOpen(TouchSpot.origin())
                    initialState != null && targetState == null -> bookLeave()
                    goingBack -> slideBack()
                    else -> zoomOpen(TouchSpot.origin(), from = 0.5f)
                }
            },
            modifier = Modifier.fillMaxSize(),
            label = "buku",
        ) { levelId ->
            val level = levelId?.let { id -> books.firstOrNull { it.id == id } }
            if (level == null) {
                // Beranda (digambar di bawah), atau buku yang baru saja dihapus: kosong.
                Box(Modifier.fillMaxSize())
            } else {
                // Sentuhan berhenti di daftar catatan, tidak tembus ke beranda di bawahnya.
                // Buka buku: memudar masuk; kembali: tanpa pudar (bergeser).
                pane(level, paneFade(fadeIn = !goingBack, fadeOut = !goingBack).then(rubberStretch(on = goingBack)).then(Modifier.blockTouches()))
            }
        }
    }

    // Gambar kecil catatan terbaru disiapkan di latar, supaya buku yang dibuka langsung menampilkannya.
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1500)
        withContext(Dispatchers.IO) {
            repo.notes.value.asSequence().filter { !it.locked && it.art.isEmpty() }.sortedByDescending { it.updated }.take(48)
                .forEach { n -> runCatching { NoteThumbCache.load(n.id, repo.thumbFile(n.id)) } }
        }
    }
    // Aplikasi sempat tertutup sendiri: tawarkan laporan galatnya sekali.
    LaunchedEffect(Unit) {
        if (dialog == null && CrashLog.unseen(context).isNotEmpty()) dialog = LibDialog.Crash(fresh = true)
    }
    LibraryDialogs(repo, dialog, shelf, onDismiss = { dialog = null }, actions = actions)
    }
}

/** Gambar kecil catatan yang sudah dibaca (beberapa puluh terakhir), supaya tidak dibaca ulang dari berkas. */
internal object NoteThumbCache {
    private class Entry(val modified: Long, val img: ImageBitmap)

    private val cache = object : android.util.LruCache<String, Entry>(
        (Runtime.getRuntime().maxMemory() / 12).coerceAtMost(48L * 1024 * 1024).toInt(),
    ) {
        override fun sizeOf(key: String, value: Entry) = value.img.width * value.img.height * 4
    }

    fun peek(id: String): ImageBitmap? = cache.get(id)?.img

    /** Baca dari ingatan bila berkasnya belum berubah; selain itu baca berkasnya (di utas latar). */
    fun load(id: String, file: java.io.File): ImageBitmap? {
        if (!file.exists()) { cache.remove(id); return null }
        val modified = file.lastModified()
        cache.get(id)?.let { if (it.modified == modified) return it.img }
        val img = BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() ?: return null
        cache.put(id, Entry(modified, img))
        return img
    }
}

// ================= rak: kisi sampul buku =================

/** Banyak kolom kisi buku dan catatan menurut lebar layar. */
@Composable
private fun gridColumns(): Int {
    val w = LocalConfiguration.current.screenWidthDp
    return when {
        w < 560 -> 2
        w < 900 -> 3
        w < 1200 -> 4
        else -> 5
    }
}

@Composable
private fun wideScreen(): Boolean = LocalConfiguration.current.screenWidthDp >= 600

/** Bilah atas saat memilih banyak: jumlah, pilih semua, pindahkan, hapus, dan pilihan lain. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionBar(actions: LibActions, visibleBooks: List<Book>, visibleNotes: List<Note>) {
    val sel = actions.sel
    val books = visibleBooks.filter { it.id in sel.ids }
    val notes = visibleNotes.filter { it.id in sel.ids }
    var more by remember { mutableStateOf(false) }
    val allPinned = (books.map { it.pinned } + notes.map { it.pinned }).all { it }
    val allLocked = (books.map { it.locked } + notes.map { it.locked }).all { it }
    TopAppBar(
        navigationIcon = { IconButton(onClick = { sel.clear() }) { Icon(Icons.Filled.Close, contentDescription = "Batal memilih") } },
        title = { Text("${books.size + notes.size} dipilih", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) },
        actions = {
            IconButton(onClick = { sel.ids = (visibleBooks.map { it.id } + visibleNotes.map { it.id }).toSet() }) {
                Icon(Icons.Filled.SelectAll, contentDescription = "Pilih semua")
            }
            IconButton(onClick = { actions.show(LibDialog.MoveMany(books, notes)) }) {
                Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = "Pindahkan yang dipilih")
            }
            IconButton(onClick = { actions.show(LibDialog.DeleteMany(books, notes)) }) {
                Icon(Icons.Filled.Delete, contentDescription = "Hapus yang dipilih")
            }
            Box {
                IconButton(onClick = { more = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Pilihan lain") }
                DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                    DropdownMenuItem(
                        text = { Text(if (allPinned) "Lepas sematan" else "Sematkan") },
                        leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                        onClick = { more = false; actions.pinMany(books, notes, !allPinned); sel.clear() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (allLocked) "Lepas kunci" else "Kunci") },
                        leadingIcon = { Icon(if (allLocked) Icons.Filled.LockOpen else Icons.Filled.Lock, contentDescription = null) },
                        onClick = { more = false; actions.lockMany(books, notes, !allLocked); sel.clear() },
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    )
}

/** Tanda centang di pojok kartu saat mode pilih banyak. */
@Composable
private fun SelectMark(sel: LibSelect, id: String, modifier: Modifier) {
    if (!sel.active) return
    val on = id in sel.ids
    Icon(
        if (on) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
        contentDescription = if (on) "Terpilih" else "Belum dipilih",
        tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        modifier = modifier.size(28.dp).background(Color.White.copy(alpha = 0.85f), CircleShape),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShelfScreen(repo: Repository, shelf: List<Book>, counts: Map<String, Int>, actions: LibActions, all: List<Book>) {
    val gridState = rememberLazyGridState()
    val reorder = remember { ReorderState() }
    bindReorder(reorder, shelf, { it.pinned }, { it.id }, actions.reorderBooks)
    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    LaunchedEffect(reorder.dragKey) { reorder.autoScroll(gridState, edge) }
    val wide = wideScreen()
    // Pengaturan tampilan bisa berubah dari perangkat lain (sinkron): dibaca ulang saat versinya naik.
    val dv by repo.designVersion.collectAsState()
    var compact by remember(dv) { mutableStateOf(repo.prefs.getBoolean("rak_daftar", false)) }
    // Kepala beranda: foto pilihan (nama berkas di filesDir) dan sapaan yang bisa diubah.
    val ctx = LocalContext.current
    val headScope = rememberCoroutineScope()
    var headName by remember(dv) { mutableStateOf(repo.prefs.getString("kepala_beranda", "") ?: "") }
    val headFirst = remember {
        if (headName.isEmpty()) null else runCatching { id.hananote.ink.ImageCache.get(java.io.File(ctx.filesDir, headName), 1024)?.asImageBitmap() }.getOrNull()
    }
    val headPhoto by produceState<ImageBitmap?>(headFirst, headName, dv) {
        value = if (headName.isEmpty()) null else withContext(Dispatchers.IO) {
            runCatching { id.hananote.ink.ImageCache.get(java.io.File(ctx.filesDir, headName), 1024)?.asImageBitmap() }.getOrNull()
        }
    }
    var headAspect by remember { mutableStateOf(1.6f) }
    val headLen by repo.headLength.collectAsState()
    var cropSrc by remember { mutableStateOf<java.io.File?>(null) }
    // Foto asli disimpan supaya posisinya bisa diatur ulang tanpa memilih foto lagi.
    val headOriginal = remember { java.io.File(ctx.filesDir, "kepala_asli.jpg") }
    val cropIsOriginal = cropSrc?.path == headOriginal.path
    // Foto kepala dipilih dari latar tersimpan (atau ditambah dari galeri ke sana), lalu diatur posisinya.
    var headPicker by remember { mutableStateOf(false) }
    cropSrc?.let { src ->
        HeaderCropDialog(
            source = src,
            aspect = headAspect,
            initial = if (cropIsOriginal) repo.prefs.getString("kepala_potong", null)
                ?.split(',')?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 4 }?.toFloatArray() else null,
            onCancel = { if (!cropIsOriginal) runCatching { src.delete() }; cropSrc = null },
            onDone = { bmp, rect ->
                val fromOriginal = cropIsOriginal
                headScope.launch {
                    val name = "kepala_${System.currentTimeMillis()}.jpg"
                    val ok = withContext(Dispatchers.IO) {
                        runCatching {
                            java.io.File(ctx.filesDir, name).outputStream().use { o -> bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, o) }
                            if (!fromOriginal) src.copyTo(headOriginal, overwrite = true)
                            true
                        }.getOrDefault(false)
                    }
                    if (ok) {
                        val old = headName
                        if (old.isNotEmpty()) runCatching { java.io.File(ctx.filesDir, old).delete() }
                        headName = name
                        repo.prefs.edit().putString("kepala_beranda", name).putString("kepala_potong", rect.joinToString(",")).apply()
                    }
                    if (!fromOriginal) runCatching { src.delete() }
                    cropSrc = null
                }
            },
        )
    }
    val pickHeadPhoto = { headPicker = true }
    /** Atur ulang posisi foto latar: dari foto aslinya (foto lama dari versi sebelumnya: dari potongannya sendiri). */
    val adjustHead = {
        if (headOriginal.exists()) cropSrc = headOriginal
        else if (headName.isNotEmpty()) headScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { java.io.File(ctx.filesDir, headName).copyTo(headOriginal, overwrite = true); true }.getOrDefault(false)
            }
            if (ok) {
                repo.prefs.edit().remove("kepala_potong").apply()
                cropSrc = headOriginal
            }
        }
        Unit
    }
    val resetHead = {
        val old = headName
        if (old.isNotEmpty()) runCatching { java.io.File(ctx.filesDir, old).delete() }
        runCatching { headOriginal.delete() }
        headName = ""
        repo.prefs.edit().remove("kepala_beranda").remove("kepala_potong").apply()
    }
    var greetText by remember(dv) { mutableStateOf(repo.prefs.getString("sapaan", "") ?: "") }
    var subText by remember(dv) { mutableStateOf(repo.prefs.getString("sapaan_bawah", "") ?: "") }
    val textColorMap by repo.textColors.collectAsState()
    val greetColor = textColorMap["sapaan_warna"] ?: 0
    var editGreet by remember { mutableStateOf(false) }
    var editTextColors by remember { mutableStateOf(false) }
    var homeLook by remember { mutableStateOf(false) }
    val addTextFont = rememberAddTextFont(repo)
    if (editTextColors) {
        val fm by repo.textFonts.collectAsState()
        val fl by repo.fonts.collectAsState()
        val zm by repo.textSizes.collectAsState()
        // Beranda: hanya tulisan beranda (dan menu samping tablet); daftar catatan punya Gaya tulisan sendiri.
        TextColorsDialog(
            textColorMap, fm, fl, zm, onSize = { k, z -> repo.setTextSize(k, z) },
            onChange = { k, c -> repo.setTextColor(k, c) }, onFont = { k, f -> repo.setTextFont(k, f) }, onAddFont = addTextFont,
            onReset = { repo.resetTextColors(textRowKeys(HOME_TEXT_GROUPS)) }, onDismiss = { editTextColors = false },
            labelGlass = repo.tileLabels.collectAsState().value, onLabelGlass = { repo.setTileLabels(it) },
            groups = HOME_TEXT_GROUPS,
            labelHelp = "Nama buku dan jumlah catatan di bawah sampul buku di beranda diberi label kaca supaya terbaca di atas foto latar.",
        )
    }
    if (homeLook) ThemeDialog(
        repo, onDismiss = { homeLook = false },
        home = HomeLook(
            pickHead = { pickHeadPhoto() },
            adjustHead = if (headName.isNotEmpty()) ({ adjustHead() }) else null,
            resetHead = if (headName.isNotEmpty()) ({ resetHead() }) else null,
            editGreet = { editGreet = true },
            editText = { editTextColors = true },
        ),
    )
    if (headPicker) HeadPhotoPickerDialog(repo, "Foto kepala beranda", onDismiss = { headPicker = false }) { f ->
        headPicker = false
        cropSrc = f
    }
    if (editGreet) GreetingDialog(greetText, subText, greetColor, onDismiss = { editGreet = false }) { g, sub, col ->
        greetText = g
        subText = sub
        repo.prefs.edit().putString("sapaan", g).putString("sapaan_bawah", sub).apply()
        repo.setTextColor("sapaan_warna", col)
        editGreet = false
    }
    val openTasks by Reminders.open.collectAsState()
    val late = openTasks.count { Reminders.remindAt(it.due) < System.currentTimeMillis() }
    val trashNotes by repo.trashNotes.collectAsState()
    val trashBooks by repo.trashBooks.collectAsState()
    val trashN = trashBooks.count { it.withBook == null } + trashNotes.count { it.withBook == null }
    val syncSt by id.hananote.data.Sync.state.collectAsState()
    val syncText = when {
        !syncSt.on -> "Sinkron Google Drive (mati)"
        syncSt.busy -> "Sedang sinkron…"
        syncSt.error != null -> "Sinkron bermasalah"
        else -> "Sinkron Google Drive"
    }
    val newBook = { actions.show(LibDialog.NewBook()) }
    val newNote = { actions.show(LibDialog.PickBook(Pick.NOTE)) }
    val scan = { actions.show(LibDialog.PickBook(Pick.SCAN)) }
    val newDrawing = { actions.show(LibDialog.PickBook(Pick.DRAW)) }
    val agenda = { actions.show(LibDialog.Deadlines) }
    // Menu "Lainnya": semua fitur beranda yang tidak punya tombol sendiri (Cari sudah ada di kepala). Saat menu
    // samping tablet terbuka, tombol Lainnya disembunyikan karena semua isinya sudah ada di menu samping.
    val moreItems: @Composable ColumnScope.(() -> Unit) -> Unit = { dismiss ->
        DropdownMenuItem(
            text = { Text(syncText) },
            leadingIcon = { Icon(Icons.Filled.CloudSync, contentDescription = null) },
            onClick = { dismiss(); actions.show(LibDialog.Sync) },
        )
        DropdownMenuItem(
            text = { Text("Cadangan") },
            leadingIcon = { Icon(Icons.Filled.Backup, contentDescription = null) },
            onClick = { dismiss(); actions.show(LibDialog.Backup) },
        )
        DropdownMenuItem(
            text = { Text(if (trashN > 0) "Sampah ($trashN)" else "Sampah") },
            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            onClick = { dismiss(); actions.show(LibDialog.Trash) },
        )
        // Semua tampilan beranda di satu pintu (latar, foto kepala, sapaan, tulisan, kaca, dan seluruh aplikasi).
        DropdownMenuItem(
            text = { Text("Tampilan beranda") },
            leadingIcon = { Icon(Icons.Filled.Palette, contentDescription = null) },
            onClick = { dismiss(); homeLook = true },
        )
    }
    // Isi tombol tambah (+) di pojok kiri bawah beranda.
    val addItems: @Composable ColumnScope.(() -> Unit) -> Unit = { dismiss ->
        @Composable
        fun item(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) = DropdownMenuItem(
            text = { Text(label) },
            leadingIcon = { Icon(icon, contentDescription = null) },
            onClick = { dismiss(); onClick() },
        )
        item("Catatan baru", Icons.Filled.Edit) { newNote() }
        item("Buku baru", Icons.AutoMirrored.Filled.MenuBook) { newBook() }
        item("Gambar baru", Icons.Filled.Brush) { newDrawing() }
        item("Pindai dokumen", Icons.Filled.DocumentScanner) { scan() }
        item(if (late > 0) "Agenda ($late telat)" else "Agenda", Icons.Filled.Alarm) { agenda() }
    }
    // Menu samping tablet bisa disembunyikan (tersimpan di perangkat ini saja).
    var sideOpen by remember { mutableStateOf(repo.prefs.getBoolean("rak_samping", true)) }
    val liquidOn = LocalGlass.current.liquid
    val setSide = { open: Boolean -> sideOpen = open; repo.prefs.edit().putBoolean("rak_samping", open).apply() }
    Row(Modifier.fillMaxSize()) {
        androidx.compose.animation.AnimatedVisibility(
            visible = wide && sideOpen,
            enter = androidx.compose.animation.expandHorizontally() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkHorizontally() + androidx.compose.animation.fadeOut(),
        ) {
            ShelfSidebar(
                onHide = { setSide(false) },
                books = shelf,
                items = listOf(
                    SideEntry(if (liquidOn) Icons.Outlined.Home else Icons.Filled.Home, "Beranda", selected = true) {},
                ),
                onBook = { actions.selectBook(it.id) },
            )
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            topBar = { if (actions.sel.active) SelectionBar(actions, shelf, emptyList()) },
            containerColor = MaterialTheme.colorScheme.background,
        ) { pad ->
            val cols = if (compact) (if (wide) 2 else 1) else gridColumns()
            val cellPad = if (wide) 22.dp else 14.dp
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                state = gridState,
                modifier = Modifier.fillMaxSize().onGloballyPositioned { reorder.listBounds = rectInRoot(it) },
                // Kepala bergambar naik sampai tepi atas layar (di belakang status bar).
                contentPadding = PaddingValues(top = if (actions.sel.active) pad.calculateTopPadding() else 0.dp, bottom = pad.calculateBottomPadding() + 104.dp),
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else if (wide) 30.dp else 22.dp),
            ) {
                item(key = "kepala", span = { GridItemSpan(maxLineSpan) }) {
                    ShelfHeader(
                        showBrand = !wide || !sideOpen,
                        leading = {
                            if (wide && !sideOpen) HeadButton({ setSide(true) }, "Tampilkan menu samping", Icons.Filled.Menu)
                        },
                        photo = headPhoto,
                        greeting = greetText.ifBlank { shelfGreeting() },
                        subtitle = subText.ifBlank { SHELF_SUBTITLE },
                        onEditGreeting = { editGreet = true },
                        textColor = greetingColor(greetColor),
                        subtitleColor = LocalTextColors.current.pick("warna_sapaan_bawah", greetingColor(greetColor).copy(alpha = 0.92f)),
                        titleFont = LocalTextColors.current.family("sapaan_warna"),
                        subtitleFont = LocalTextColors.current.family("warna_sapaan_bawah"),
                        onMeasured = { w, h -> if (h > 0) headAspect = w.toFloat() / h },
                        scroll = { if (gridState.firstVisibleItemIndex == 0) gridState.firstVisibleItemScrollOffset else 6000 },
                        length = headLen,
                        trailing = {
                            if (wide) {
                                val lq = LocalGlass.current.liquid
                                Surface(
                                    onClick = actions.search,
                                    shape = RoundedCornerShape(26.dp),
                                    color = if (lq) Color.Transparent else MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                                    contentColor = if (lq) onGlassTint().copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    shadowElevation = if (lq) 0.dp else 3.dp,
                                    // Liquid Glass: kolom cari berupa pil kaca berwarna.
                                    modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(0.6f)
                                        .then(if (lq) Modifier.liquid(RoundedCornerShape(26.dp), slice = false, tint = glassTint(), float = true, button = true) else Modifier),
                                ) {
                                    Row(Modifier.height(48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Search, contentDescription = "Cari catatan")
                                        Spacer(Modifier.width(10.dp))
                                        Text("Cari catatan atau buku…", style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            } else {
                                HeadButton(actions.search, "Cari catatan", Icons.Filled.Search)
                            }
                        },
                        bottom = {
                            // Judul Koleksi Buku ikut di dalam kepala supaya gradasi foto turun halus di belakangnya.
                            Column {
                                val everyNote by repo.notes.collectAsState()
                                val loose = everyNote.filter { it.bookId.isEmpty() && it.art.isEmpty() }.sortedByDescending { it.updated }
                                if (loose.isNotEmpty()) QuickNotesRow(repo, loose, actions)
                                ShelfSectionBar(shelf.size, compact, inset = 2.dp) { c ->
                                    compact = c
                                    repo.prefs.edit().putBoolean("rak_daftar", c).apply()
                                }
                            }
                        },
                    )
                }
                itemsIndexed(shelf, key = { _, b -> b.id }) { i, b ->
                    BookTile(
                        repo = repo, book = b, count = counts[b.id] ?: 0,
                        modifier = (if (reorder.dragKey == b.id) Modifier else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null))
                            .padding(horizontal = cellPad),
                        actions = actions, reorder = reorder, index = i,
                        subCount = childBooks(all, b.id).size,
                        row = compact,
                    )
                }
            }
            if (!actions.sel.active) HeaderStatusBar(gridState)
            // Dua tombol melayang di pojok kanan bawah: tambah (+) dan pengaturan (gerigi).
            if (!actions.sel.active) {
                Box(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 18.dp, bottom = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        var adding by remember { mutableStateOf(false) }
                        var more by remember { mutableStateOf(false) }
                        val corner = androidx.compose.ui.graphics.TransformOrigin(1f, 1f)
                        Box {
                            ShelfFab(Icons.Filled.Settings, "Pengaturan beranda") { more = true }
                            DropdownMenu(expanded = more, onDismissRequest = { more = false }, popFrom = corner) { moreItems(this) { more = false } }
                        }
                        Box {
                            ShelfFab(Icons.Filled.Add, "Tambah", primary = true, badge = late) { adding = true }
                            DropdownMenu(expanded = adding, onDismissRequest = { adding = false }, popFrom = corner) { addItems(this) { adding = false } }
                        }
                    }
                }
            }
        }
    }
}

// ================= gambar (ruang gambar Goresan) =================

/** Buka ruang gambar: karya [open], kanvas baru, atau galerinya ([gallery]). */
fun startDrawing(ctx: Context, open: String? = null, gallery: Boolean = false) {
    if (!DrawActivity.supported()) {
        Toast.makeText(ctx, "Fitur gambar butuh Android 10 ke atas.", Toast.LENGTH_LONG).show()
        return
    }
    // Satu ruang gambar saja: yang lama ditutup (sudah tersimpan saat dijeda) lalu dibuka sesuai permintaan.
    val i = Intent(ctx, DrawActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    when {
        open != null -> i.putExtra(DrawActivity.EXTRA_OPEN, open)
        !gallery -> i.putExtra(DrawActivity.EXTRA_NEW, true)
    }
    ctx.startActivity(i)
}

/**
 * Tombol + di dalam buku: [firstLabel] (catatan baru) dan Gambar baru, yang membuka ruang gambar dengan kuas,
 * layer, Alpha Lock, dan ColorDrop. Gambarnya disimpan di buku [bookId].
 */
@Composable
private fun AddMenu(
    firstLabel: String,
    onFirst: () -> Unit,
    repo: Repository,
    bookId: String,
    onSubBook: (() -> Unit)? = null,
    anchor: @Composable (open: () -> Unit) -> Unit,
) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box {
        anchor { open = true }
        // Menu tambah menyembul halus dari tombol + (pojok kanan atas).
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, popFrom = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)) {
            DropdownMenuItem(
                text = { Text(firstLabel) },
                leadingIcon = { Icon(if (firstLabel.startsWith("Buku")) Icons.AutoMirrored.Filled.MenuBook else Icons.Filled.Description, contentDescription = null) },
                onClick = { open = false; onFirst() },
            )
            if (onSubBook != null) {
                DropdownMenuItem(
                    text = { Text("Sub-buku baru") },
                    leadingIcon = { Icon(Icons.Filled.CreateNewFolder, contentDescription = null) },
                    onClick = { open = false; onSubBook() },
                )
            }
            DropdownMenuItem(
                text = {
                    Column {
                        Text("Gambar baru")
                        Text(
                            "Kuas, layer, Alpha Lock, isi warna",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                leadingIcon = { Icon(Icons.Filled.Brush, contentDescription = null) },
                onClick = { open = false; repo.markDrawingBook(bookId); startDrawing(ctx) },
            )
        }
    }
}

// ================= isi buku: kisi catatan =================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookScreen(
    repo: Repository,
    book: Book,
    notes: List<Note>,
    count: Int,
    thumbs: Long,
    actions: LibActions,
    all: List<Book>,
    counts: Map<String, Int>,
    onUp: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val wide = wideScreen()
    val children = remember(all, book.id) { shelfOrder(childBooks(all, book.id)) }
    val path = remember(all, book.id) { bookPath(all, book.id) }
    val parentTitle = path.getOrNull(path.size - 2)?.title
    // Kepala bergambar seperti beranda: foto latar beranda (atau gambar bawaan), judul, dan keterangan buku.
    val ctx = LocalContext.current
    val dv by repo.designVersion.collectAsState()
    val headName = remember(dv) { repo.prefs.getString("kepala_beranda", "") ?: "" }
    // Foto dari ingatan bila sudah pernah dibuka: langsung tampil sejak bingkai pertama (juga selama zoom buka buku).
    val homeCached = remember(headName, dv) {
        if (headName.isEmpty()) null else runCatching { id.hananote.ink.ImageCache.get(java.io.File(ctx.filesDir, headName), 1024)?.asImageBitmap() }.getOrNull()
    }
    val homePhoto by produceState(homeCached, headName, dv) {
        if (homeCached != null) { value = homeCached; return@produceState }
        val loaded = if (headName.isEmpty()) null else withContext(Dispatchers.IO) {
            runCatching { id.hananote.ink.ImageCache.get(java.io.File(ctx.filesDir, headName), 1024)?.asImageBitmap() }.getOrNull()
        }
        if (loaded !== value) { MotionClock.awaitIdle(); value = loaded }
    }
    // Foto kepala buku: pilihan sendiri untuk buku ini, lalu sampul foto bukunya, lalu foto latar beranda.
    val bookPhoto = rememberCover(repo, book.head.ifBlank { book.cover })
    val headPhoto = bookPhoto ?: homePhoto
    var headAspect by remember { mutableStateOf(2.4f) }
    val bookHeadLen by repo.bookHeadLength.collectAsState()
    var headCropSrc by remember { mutableStateOf<java.io.File?>(null) }
    val headScope = rememberCoroutineScope()
    var headPicker by remember { mutableStateOf(false) }
    if (headPicker) HeadPhotoPickerDialog(repo, "Foto kepala buku", onDismiss = { headPicker = false }) { f ->
        headPicker = false
        headCropSrc = f
    }
    val origFile = book.headOrig.takeIf { it.isNotBlank() }?.let { repo.coverFile(it) }
    headCropSrc?.let { src ->
        val fromOrig = origFile != null && src.path == origFile.path
        HeaderCropDialog(
            source = src,
            aspect = headAspect,
            initial = if (fromOrig) book.headCrop.split(',').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 4 }?.toFloatArray() else null,
            onCancel = { if (!fromOrig && src.parentFile == ctx.cacheDir) runCatching { src.delete() }; headCropSrc = null },
            onDone = { bmp, rect ->
                headScope.launch {
                    val res = withContext(Dispatchers.IO) {
                        runCatching {
                            val shown = repo.saveCoverBitmap(bmp, "hd_")
                            val orig = if (fromOrig) book.headOrig else (repo.importRawCover(src, "hdo_") ?: "")
                            shown to orig
                        }.getOrNull()
                    }
                    if (res != null) repo.setBookHead(book.id, res.first, res.second, rect.joinToString(","))
                    if (src.parentFile == ctx.cacheDir) runCatching { src.delete() }
                    headCropSrc = null
                }
            },
        )
    }
    val tcLocal = LocalTextColors.current
    val titleColor = tcLocal.pick("warna_judul_isi", greetingColor(repo.textColors.collectAsState().value["sapaan_warna"] ?: 0))
    var editTextColors by remember { mutableStateOf(false) }
    val addTextFont = rememberAddTextFont(repo)
    if (editTextColors) {
        val m by repo.textColors.collectAsState()
        val fm by repo.textFonts.collectAsState()
        val fl by repo.fonts.collectAsState()
        val zm by repo.textSizes.collectAsState()
        // Daftar catatan: hanya tulisan di dalam buku. Label kaca catatan ada di Gaya kaca daftar catatan.
        TextColorsDialog(
            m, fm, fl, zm, onSize = { k, z -> repo.setTextSize(k, z) },
            onChange = { k, c -> repo.setTextColor(k, c) }, onFont = { k, f -> repo.setTextFont(k, f) }, onAddFont = addTextFont,
            onReset = { repo.resetTextColors(textRowKeys(BOOK_TEXT_GROUPS)) }, onDismiss = { editTextColors = false },
            groups = BOOK_TEXT_GROUPS,
        )
    }
    var editDesc by remember { mutableStateOf(false) }
    var lookOpen by remember { mutableStateOf(false) }
    if (editDesc) BookDescDialog(book.title, book.desc, onDismiss = { editDesc = false }) { d ->
        repo.setBookDesc(book.id, d)
        editDesc = false
    }
    val side = if (wide) 40.dp else 20.dp
    val notesGrid = rememberLazyGridState()
    val header: @Composable () -> Unit = {
        ShelfHeader(
            showBrand = false,
            photo = headPhoto,
            greeting = book.title,
            subtitle = book.desc.ifBlank { "Tahan lama judul untuk menulis keterangan buku ini." },
            onEditGreeting = { editDesc = true },
            textColor = titleColor,
            subtitleColor = tcLocal.pick("warna_ket_isi", titleColor.copy(alpha = 0.92f)),
            titleFont = tcLocal.family("warna_judul_isi"),
            subtitleFont = tcLocal.family("warna_ket_isi"),
            titleKey = "warna_judul_isi",
            subtitleKey = "warna_ket_isi",
            leading = {
                HeadButton(onUp, if (parentTitle != null) "Kembali ke $parentTitle" else "Kembali ke rak", Icons.AutoMirrored.Filled.ArrowBack)
            },
            editLabel = "Ubah keterangan buku",
            editDescription = "Judul dan keterangan buku, tahan lama untuk mengubah keterangan",
            onMeasured = { w, h -> if (h > 0) headAspect = w.toFloat() / h },
            scroll = { if (notesGrid.firstVisibleItemIndex == 0) notesGrid.firstVisibleItemScrollOffset else 6000 },
            length = bookHeadLen,
            trailing = {
                HeadButton(actions.search, "Cari catatan", Icons.Filled.Search)
                AddMenu(
                    firstLabel = "Catatan baru", onFirst = { actions.show(LibDialog.NewNote(book.id)) }, repo = repo, bookId = book.id,
                    onSubBook = { actions.show(LibDialog.NewBook(book.id)) },
                ) { open ->
                    HeadButton(open, "Tambah catatan atau gambar", Icons.Filled.Add)
                }
                Box {
                    HeadButton({ menu = true }, "Pilihan buku", Icons.Filled.MoreVert)
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Ubah keterangan buku") },
                            leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null) },
                            onClick = { menu = false; editDesc = true },
                        )
                        // Semua tampilan daftar catatan (latar, foto kepala, tulisan, label, kaca) di satu panel.
                        DropdownMenuItem(
                            text = { Text("Tampilan daftar catatan") },
                            leadingIcon = { Icon(Icons.Filled.Palette, contentDescription = null) },
                            onClick = { menu = false; lookOpen = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Ubah nama & sampul") },
                            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                            onClick = { menu = false; actions.show(LibDialog.EditBook(book)) },
                        )
                        DropdownMenuItem(
                            text = { Text("Pindahkan buku ke…") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) },
                            onClick = { menu = false; actions.show(LibDialog.MoveBook(book)) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (book.pinned) "Lepas sematan buku" else "Sematkan buku di depan") },
                            leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                            onClick = { menu = false; actions.pinBook(book, !book.pinned) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (book.locked) "Lepas kunci buku" else "Kunci buku") },
                            leadingIcon = { Icon(if (book.locked) Icons.Filled.LockOpen else Icons.Filled.Lock, contentDescription = null) },
                            onClick = { menu = false; actions.lockBook(book, !book.locked) },
                        )
                        if (book.manualNotes) {
                            DropdownMenuItem(
                                text = { Text("Urutkan catatan: terakhir diubah") },
                                leadingIcon = { Icon(Icons.Filled.Update, contentDescription = null) },
                                onClick = { menu = false; actions.autoNoteOrder(book.id) },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Hapus buku") },
                            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                            onClick = { menu = false; actions.show(LibDialog.DeleteBook(book, count)) },
                        )
                    }
                }
            },
            bottom = {
                // Jalur folder: Rak › Seminar › TDA, lalu isinya.
                val trail = if (path.size > 1) (listOf("Rak") + path.dropLast(1).map { it.title }).joinToString(" › ") + " · " else ""
                val lq = LocalGlass.current.liquid
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (lq) Color.Transparent else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    contentColor = if (lq) onGlassTint() else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = if (lq) Modifier.liquid(RoundedCornerShape(50), slice = false, tint = glassTint(), float = true, button = true) else Modifier,
                ) {
                    Text(
                        trail + "$count catatan" + if (children.isNotEmpty()) " · ${children.size} sub-buku" else "",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                // Ruang di bawah supaya gradasi foto turun lebih rendah dan memudar halus.
                Spacer(Modifier.height(28.dp))
            },
        )
    }
    Scaffold(
        topBar = {
            if (actions.sel.active) SelectionBar(actions, children, notes.filter { it.bookId == book.id })
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        NotesGrid(
            repo = repo,
            bookId = book.id,
            notes = notesOrder(notes.filter { it.bookId == book.id }, book.manualNotes),
            thumbs = thumbs,
            padding = PaddingValues(start = side, end = side, top = if (actions.sel.active) pad.calculateTopPadding() else 0.dp, bottom = pad.calculateBottomPadding() + 32.dp),
            gridState = notesGrid,
            actions = actions,
            onCreate = { actions.show(LibDialog.NewNote(book.id)) },
            header = {
                Column(Modifier.fullBleed(side)) {
                    header()
                    if (children.isNotEmpty()) {
                        SubBooksRow(repo, children, all, counts, actions, side)
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.padding(horizontal = side),
                        )
                    }
                    Spacer(Modifier.height(if (wide) 20.dp else 12.dp))
                }
            },
        )
        if (!actions.sel.active) HeaderStatusBar(notesGrid)
        // Panel Tampilan daftar catatan di bawah layar: daftar dan tombol di atasnya langsung terlihat berubah.
        if (lookOpen) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            BookLookPanel(
                repo,
                onClose = { lookOpen = false },
                onBackdrop = { actions.show(LibDialog.BookBackdrop(book)) },
                onPickHead = { headPicker = true },
                onAdjustHead = if (book.head.isNotBlank()) ({
                    headCropSrc = origFile?.takeIf { it.exists() } ?: repo.coverFile(book.head)?.takeIf { it.exists() }
                }) else null,
                onResetHead = if (book.head.isNotBlank()) ({ repo.setBookHead(book.id, "", "", "") }) else null,
                onEditText = { editTextColors = true },
                modifier = Modifier.widthIn(max = 640.dp),
            )
        }
    }
}


/** Melebar menembus jarak tepi kiri-kanan daftar (untuk kepala bergambar di dalam kisi). */
private fun Modifier.fullBleed(side: androidx.compose.ui.unit.Dp): Modifier = layout { m, c ->
    val extra = side.roundToPx() * 2
    val w = c.maxWidth + extra
    val p = m.measure(c.copy(minWidth = w, maxWidth = w))
    layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
}

/** Sub-buku di dalam buku ini: satu baris sampul kecil yang bisa digeser ke samping. */
@Composable
private fun SubBooksRow(repo: Repository, children: List<Book>, all: List<Book>, counts: Map<String, Int>, actions: LibActions, side: androidx.compose.ui.unit.Dp) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp)) {
        Text(
            "Sub-buku",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = side, bottom = 10.dp),
        )
        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = PaddingValues(horizontal = side),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            items(children.size, key = { children[it].id }) { k ->
                val b = children[k]
                val cover = rememberCover(repo, b.cover)
                val coverPending = remember(b.cover) { repo.coverFile(b.cover)?.exists() == true }
                var menu by remember { mutableStateOf(false) }
                val sub = childBooks(all, b.id).size
                Column(
                    Modifier
                        .width(96.dp)
                        .combinedClickable(
                            onClickLabel = "Buka buku",
                            onLongClick = { if (actions.sel.active) actions.sel.toggle(b.id) else menu = true },
                            onClick = { if (actions.sel.active) actions.sel.toggle(b.id) else actions.selectBook(b.id) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        BookCover(title = b.title, subtitle = "", color = b.color, selected = false, image = cover, pending = coverPending, label = false, modifier = Modifier.fillMaxWidth())
                        if (b.locked) LockBadge(Modifier.align(Alignment.TopStart).padding(top = 6.dp, start = 10.dp), small = true)
                        SelectMark(actions.sel, b.id, Modifier.align(Alignment.BottomEnd).padding(4.dp))
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Pilih banyak") },
                                leadingIcon = { Icon(Icons.Filled.Checklist, contentDescription = null) },
                                onClick = { menu = false; actions.sel.start(b.id) },
                            )
                            DropdownMenuItem(
                                text = { Text(if (b.locked) "Lepas kunci buku" else "Kunci buku") },
                                leadingIcon = { Icon(if (b.locked) Icons.Filled.LockOpen else Icons.Filled.Lock, contentDescription = null) },
                                onClick = { menu = false; actions.lockBook(b, !b.locked) },
                            )
                            DropdownMenuItem(
                                text = { Text("Ubah nama & sampul") },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                onClick = { menu = false; actions.show(LibDialog.EditBook(b)) },
                            )
                            DropdownMenuItem(
                                text = { Text("Pindahkan buku ke…") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) },
                                onClick = { menu = false; actions.show(LibDialog.MoveBook(b)) },
                            )
                            DropdownMenuItem(
                                text = { Text("Hapus buku") },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                                onClick = { menu = false; actions.show(LibDialog.DeleteBook(b, counts[b.id] ?: 0)) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(b.title, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${counts[b.id] ?: 0} catatan" + if (sub > 0) "\n$sub sub-buku" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

// ================= cari catatan =================

/**
 * Cari di semua catatan: judul, teks ketik, isi stiker, dan tulisan tangan yang sudah dibaca.
 * Tulisan tangan dari catatan lama dibaca di latar selama layar ini terbuka.
 */
@Composable
private fun SearchScreen(repo: Repository, onClose: () -> Unit, onOpen: (SearchHit) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    var indexing by remember { mutableStateOf(true) }
    var round by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) {
        runCatching { focus.requestFocus() }
        runCatching { withContext(Dispatchers.IO) { PageIndexer.indexMissing(repo) } }
        indexing = false
        round++
    }
    LaunchedEffect(query, round) {
        val q = query.trim()
        if (q.isEmpty()) {
            hits = emptyList(); searched = false
            return@LaunchedEffect
        }
        delay(220)
        hits = withContext(Dispatchers.IO) { runCatching { repo.search(q) }.getOrDefault(emptyList()) }
        searched = true
    }
    // Latar sama dengan beranda (latar rak); tanpa latar rak: latar tema (foto meja di Liquid Glass).
    val shelfBg by repo.shelfBackdrop.collectAsState()
    val customBg = Backdrop.parse(shelfBg).kind != Backdrop.Kind.DEFAULT
    val lq = LocalGlass.current.liquid
    // Kaca memburamkan latar rak: disediakan untuk seluruh aplikasi (MainActivity).
    Box(Modifier.fillMaxSize()) {
    if (customBg) BackdropLayer(repo, shelfBg, Modifier.matchParentSize())
    run {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Tutup pencarian") }
                },
                title = {
                    val wideBar = wideScreen()
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        // HP: petunjuk pendek supaya tidak terpotong; tablet cukup lebar untuk petunjuk lengkap.
                        placeholder = { Text(if (wideBar) "Cari judul, teks, atau tulisan tangan" else "Cari catatan…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        // Liquid Glass: kolom cari berupa pil kaca (tanpa garis kotak).
                        shape = if (lq) RoundedCornerShape(28.dp) else OutlinedTextFieldDefaults.shape,
                        colors = if (lq) OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        ) else OutlinedTextFieldDefaults.colors(),
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Hapus") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(end = 12.dp)
                            .then(if (lq) Modifier.liquid(RoundedCornerShape(28.dp), slice = false, float = true) else Modifier)
                            .focusRequester(focus),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = if (customBg) Color.Transparent else MaterialTheme.colorScheme.background),
            )
        },
        containerColor = if (customBg) Color.Transparent else MaterialTheme.colorScheme.background,
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (indexing) {
                item(key = "indexing") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Menyiapkan tulisan tangan untuk pencarian…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (searched && hits.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "Tidak ada catatan yang cocok dengan “${query.trim()}”.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
            items(hits.size) { i -> SearchRow(hits[i], onOpen) }
        }
    }
    }
    }
}

@Composable
private fun SearchRow(hit: SearchHit, onOpen: (SearchHit) -> Unit) {
    val mark = MaterialTheme.colorScheme.primaryContainer
    val snippet = remember(hit) {
        buildAnnotatedString {
            append(hit.snippet)
            val start = hit.matchStart.coerceIn(0, hit.snippet.length)
            val end = (hit.matchStart + hit.matchLength).coerceIn(start, hit.snippet.length)
            addStyle(SpanStyle(background = mark, fontWeight = FontWeight.SemiBold), start, end)
        }
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clickable { onOpen(hit) },
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(hit.note.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                hit.bookTitle + if (hit.pageIndex >= 0) " · Halaman ${hit.pageIndex + 1}" else " · Judul",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (hit.pageIndex >= 0) Text(snippet, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ================= kartu =================

/**
 * Buka sampul rak lebih dulu sebelum layar pertama digambar, supaya tidak ada sampul kosong sekilas. Menunggu paling
 * lama [waitMs]; yang belum selesai menyusul di latar.
 */
internal fun preloadCovers(repo: Repository, waitMs: Long = 900) {
    preloadBackdrop(repo)
    // Foto kepala beranda masuk ke simpanan gambar, lalu dipasang sejak bingkai pertama.
    repo.prefs.getString("kepala_beranda", "").orEmpty().takeIf { it.isNotEmpty() }?.let { n ->
        runCatching { id.hananote.ink.ImageCache.get(repo.headerFile(n), 1024) }
    }
    val names = repo.books.value.sortedByDescending { it.pinned }.map { it.cover }.filter { it.isNotBlank() }.take(16)
    if (names.isEmpty()) return
    val pool = java.util.concurrent.Executors.newFixedThreadPool(4)
    names.forEach { n -> pool.execute { runCatching { CoverCache.load(n, repo.coverFile(n)) } } }
    pool.shutdown()
    runCatching { pool.awaitTermination(waitMs, java.util.concurrent.TimeUnit.MILLISECONDS) }
}

/** Gambar sampul yang sudah dibuka, supaya tidak dibaca ulang saat menggulir. */
private object CoverCache {
    private val cache = object : android.util.LruCache<String, ImageBitmap>(32) {}

    fun peek(name: String): ImageBitmap? = if (name.isBlank()) null else cache.get(name)

    fun load(name: String, file: java.io.File?): ImageBitmap? {
        if (file == null || !file.exists()) return null
        cache.get(name)?.let { return it }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 720) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        return bmp.asImageBitmap().also { cache.put(name, it) }
    }
}

@Composable
private fun rememberCover(repo: Repository, name: String): ImageBitmap? {
    val img by produceState(initialValue = CoverCache.peek(name), name) {
        val loaded = if (name.isBlank()) null
        else CoverCache.peek(name) ?: withContext(Dispatchers.IO) { runCatching { CoverCache.load(name, repo.coverFile(name)) }.getOrNull() }
        // Selesai dibuka di tengah gerak buka buku: dipasang sesudah geraknya selesai.
        if (loaded !== value) { MotionClock.awaitIdle(); value = loaded }
    }
    return img
}

@Composable
private fun BookTile(
    repo: Repository,
    book: Book,
    count: Int,
    modifier: Modifier,
    actions: LibActions,
    reorder: ReorderState,
    index: Int,
    subCount: Int = 0,
    /** Tampilan daftar: sampul kecil di kiri, judul dan jumlah di kanan. */
    row: Boolean = false,
) {
    var menu by remember { mutableStateOf(false) }
    val dragging = reorder.dragKey == book.id
    val isTarget = reorder.dragging && !dragging && reorder.target == index
    val cover = rememberCover(repo, book.cover)
    val coverPending = remember(book.cover) { repo.coverFile(book.cover)?.exists() == true }
    val tap = modifier
        .reorderItem(reorder, book.id, index)
        .let {
            if (actions.sel.active) it.clickable(onClickLabel = "Pilih atau batal pilih") { actions.sel.toggle(book.id) }
            else it.clickable(onClickLabel = "Buka buku") { actions.selectBook(book.id) }
                // Tahan lalu geser untuk memindah; tahan lalu lepas untuk pilihan lain.
                .reorderOnLongPress(reorder, book.id) { menu = true }
        }
    val countText = "$count catatan" + if (subCount > 0) " · $subCount sub-buku" else ""
    val coverBox: @Composable (Modifier) -> Unit = { m ->
        Box(m) {
            BookCover(
                title = book.title,
                subtitle = "",
                color = book.color,
                selected = dragging,
                image = cover,
                pending = coverPending,
                label = false,
                modifier = Modifier.fillMaxWidth(),
            )
            if (book.pinned) PinBadge(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp))
            if (book.locked) LockBadge(Modifier.align(Alignment.TopStart).padding(top = 8.dp, start = 14.dp))
            SelectMark(actions.sel, book.id, Modifier.align(Alignment.BottomEnd).padding(8.dp))
            if (actions.sel.active && book.id in actions.sel.ids) {
                Box(Modifier.matchParentSize().border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp)))
            }
            if (isTarget) {
                Box(
                    Modifier
                        .matchParentSize()
                        .border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp))
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Pilih banyak") },
                    leadingIcon = { Icon(Icons.Filled.Checklist, contentDescription = null) },
                    onClick = { menu = false; actions.sel.start(book.id) },
                )
                DropdownMenuItem(
                    text = { Text(if (book.pinned) "Lepas sematan" else "Sematkan di depan") },
                    leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                    onClick = { menu = false; actions.pinBook(book, !book.pinned) },
                )
                DropdownMenuItem(
                    text = { Text(if (book.locked) "Lepas kunci buku" else "Kunci buku") },
                    leadingIcon = { Icon(if (book.locked) Icons.Filled.LockOpen else Icons.Filled.Lock, contentDescription = null) },
                    onClick = { menu = false; actions.lockBook(book, !book.locked) },
                )
                DropdownMenuItem(
                    text = { Text("Ubah nama & sampul") },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = { menu = false; actions.show(LibDialog.EditBook(book)) },
                )
                DropdownMenuItem(
                    text = { Text("Pindahkan buku ke…") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) },
                    onClick = { menu = false; actions.show(LibDialog.MoveBook(book)) },
                )
                DropdownMenuItem(
                    text = { Text("Hapus buku") },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                    onClick = { menu = false; actions.show(LibDialog.DeleteBook(book, count)) },
                )
            }
        }
    }
    if (row) {
        Row(
            tap
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            coverBox(Modifier.width(58.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    book.title,
                    style = LocalTextColors.current.style("warna_nama_buku", MaterialTheme.typography.titleMedium),
                    fontWeight = FontWeight.SemiBold,
                    color = LocalTextColors.current.pick("warna_nama_buku", Color.Unspecified),
                    fontFamily = LocalTextColors.current.family("warna_nama_buku"),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(countText, style = LocalTextColors.current.style("warna_info_buku", MaterialTheme.typography.labelMedium), color = LocalTextColors.current.pick("warna_info_buku", MaterialTheme.colorScheme.onSurfaceVariant), fontFamily = LocalTextColors.current.family("warna_info_buku"))
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Column(tap, horizontalAlignment = Alignment.CenterHorizontally) {
        coverBox(Modifier.fillMaxWidth())
        Spacer(Modifier.height(if (tileLabelsOn(repo, inBook = false)) 10.dp else 14.dp))
        TileLabel(repo, inBook = false) {
        Text(
            book.title,
            style = LocalTextColors.current.style("warna_nama_buku", MaterialTheme.typography.titleMedium),
            fontWeight = FontWeight.Normal,
            color = LocalTextColors.current.pick("warna_nama_buku", Color.Unspecified),
                    fontFamily = LocalTextColors.current.family("warna_nama_buku"),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            countText,
            style = LocalTextColors.current.style("warna_info_buku", MaterialTheme.typography.labelSmall),
            color = LocalTextColors.current.pick("warna_info_buku", MaterialTheme.colorScheme.onSurfaceVariant),
            fontFamily = LocalTextColors.current.family("warna_info_buku"),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        }
    }
}

@Composable
private fun tileLabelsOn(repo: Repository, inBook: Boolean): Boolean =
    LocalGlass.current.liquid && (if (inBook) repo.bookLabels else repo.tileLabels).collectAsState().value

/**
 * Judul dan keterangan di bawah sampul buku atau catatan. Di Liquid Glass (bila "Label judul berlatar kaca" menyala)
 * diberi label kaca susu, supaya tetap terbaca di atas foto latar yang terang di satu sisi dan gelap di sisi lain.
 * Kepadatannya ikut slider Transparansi kaca.
 */
@Composable
private fun TileLabel(repo: Repository, inBook: Boolean, content: @Composable ColumnScope.() -> Unit) {
    if (!tileLabelsOn(repo, inBook)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, content = content)
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .liquid(RoundedCornerShape(14.dp), button = true, milky = true, lens = false)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
private fun NotesGrid(
    repo: Repository,
    bookId: String,
    notes: List<Note>,
    thumbs: Long,
    padding: PaddingValues,
    actions: LibActions,
    onCreate: () -> Unit,
    header: (@Composable () -> Unit)? = null,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState = rememberLazyGridState(),
) {
    if (notes.isEmpty()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)) {
        header?.let { Box(Modifier.fullBleed(0.dp)) { it() } }
        Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PaperPreview(
                    PaperTemplate.LINED, PaperColors[0].second,
                    Modifier.width(84.dp).aspectRatio(0.72f).shadow(3.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)),
                )
                Text("Buku ini masih kosong", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Ketuk + di kanan atas untuk membuat catatan pertama.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        }
        return
    }
    val reorder = remember(bookId) { ReorderState() }
    bindReorder(reorder, notes, { it.pinned }, { it.id }) { ids -> actions.reorderNotes(bookId, ids) }
    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    LaunchedEffect(reorder.dragKey) { reorder.autoScroll(gridState, edge) }
    val wide = wideScreen()
    LazyVerticalGrid(
        columns = GridCells.Fixed(gridColumns()),
        state = gridState,
        modifier = Modifier.fillMaxSize().onGloballyPositioned { reorder.listBounds = rectInRoot(it) },
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(if (wide) 44.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(if (wide) 34.dp else 24.dp),
    ) {
        if (header != null) item(key = "kepala", span = { GridItemSpan(maxLineSpan) }) { header() }
        itemsIndexed(notes, key = { _, n -> n.id }) { i, n ->
            NoteCard(
                repo, n, thumbs, actions, reorder, i,
                modifier = if (reorder.dragKey == n.id) Modifier else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
            )
        }
    }
}

@Composable
private fun NoteCard(
    repo: Repository,
    note: Note,
    thumbs: Long,
    actions: LibActions,
    reorder: ReorderState,
    index: Int,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    val dragging = reorder.dragKey == note.id
    val isTarget = reorder.dragging && !dragging && reorder.target == index
    val file = remember(note.id) { repo.thumbFile(note.id) }
    // Gambar kecil dari ingatan (langsung tampil sejak bingkai pertama, juga saat buku dibuka dengan zoom); berkasnya
    // hanya dibaca ulang bila berubah. Hasil baru yang selesai di tengah gerak dipasang sesudah geraknya selesai.
    val bmp by produceState(initialValue = if (note.locked) null else NoteThumbCache.peek(note.id), note.id, note.updated, thumbs, note.locked) {
        if (note.locked) { value = null; return@produceState }
        val fresh = withContext(Dispatchers.IO) { runCatching { NoteThumbCache.load(note.id, file) }.getOrNull() }
        if (fresh !== value) {
            MotionClock.awaitIdle()
            value = fresh
        }
    }
    val shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp)
    Column(
        modifier
            .reorderItem(reorder, note.id, index)
            .let {
                if (actions.sel.active) it.clickable(onClickLabel = "Pilih atau batal pilih") { actions.sel.toggle(note.id) }
                else it.clickable(onClickLabel = "Buka catatan") { actions.openNote(note) }
                    // Tahan lalu geser untuk memindah; tahan lalu lepas untuk pilihan lain.
                    .reorderOnLongPress(reorder, note.id) { menu = true }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Surface(
                shape = shape,
                shadowElevation = if (dragging) 10.dp else 4.dp,
                color = Color.White,
                border = if (isTarget || (actions.sel.active && note.id in actions.sel.ids)) androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
                modifier = Modifier.fillMaxWidth().aspectRatio(0.78f),
            ) {
                val b = bmp
                if (note.locked) {
                    LockedThumb()
                } else if (b != null) {
                    val isArt = note.art.isNotEmpty()
                    Image(
                        bitmap = b,
                        contentDescription = null,
                        contentScale = if (isArt) ContentScale.Fit else ContentScale.Crop,
                        alignment = if (isArt) Alignment.Center else Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize().then(if (isArt) Modifier.padding(6.dp) else Modifier),
                    )
                } else {
                    PaperPreview(PaperTemplate.BLANK, PaperColors[0].second, Modifier.fillMaxSize())
                }
            }
            if (note.pinned) PinBadge(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp))
            SelectMark(actions.sel, note.id, Modifier.align(Alignment.BottomEnd).padding(8.dp))
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Pilih banyak") },
                    leadingIcon = { Icon(Icons.Filled.Checklist, contentDescription = null) },
                    onClick = { menu = false; actions.sel.start(note.id) },
                )
                DropdownMenuItem(
                    text = { Text(if (note.pinned) "Lepas sematan" else "Sematkan di atas") },
                    leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                    onClick = { menu = false; actions.pinNote(note, !note.pinned) },
                )
                if (note.art.isEmpty()) DropdownMenuItem(
                    text = { Text(if (note.reading) "Bukan buku bacaan lagi" else "Tandai sebagai buku bacaan") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
                    onClick = { menu = false; repo.setNoteReading(note.id, !note.reading) },
                )
                DropdownMenuItem(
                    text = { Text(if (note.locked) "Lepas kunci" else "Kunci catatan") },
                    leadingIcon = { Icon(if (note.locked) Icons.Filled.LockOpen else Icons.Filled.Lock, contentDescription = null) },
                    onClick = { menu = false; actions.lockNote(note, !note.locked) },
                )
                DropdownMenuItem(
                    text = { Text("Ganti nama") },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = { menu = false; actions.show(LibDialog.RenameNote(note)) },
                )
                DropdownMenuItem(
                    text = { Text("Pindahkan ke buku lain") },
                    leadingIcon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null) },
                    onClick = { menu = false; actions.show(LibDialog.MoveNote(note)) },
                )
                DropdownMenuItem(
                    text = { Text("Hapus catatan") },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                    onClick = { menu = false; actions.show(LibDialog.DeleteNote(note)) },
                )
            }
        }
        Spacer(Modifier.height(if (tileLabelsOn(repo, inBook = true)) 10.dp else 14.dp))
        TileLabel(repo, inBook = true) {
        Text(
            note.title,
            style = LocalTextColors.current.style("warna_judul_catatan", MaterialTheme.typography.titleMedium),
            fontWeight = FontWeight.Normal,
            color = LocalTextColors.current.pick("warna_judul_catatan", Color.Unspecified),
                    fontFamily = LocalTextColors.current.family("warna_judul_catatan"),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            if (note.art.isNotEmpty()) "${formatWhen(note.updated)} · Gambar" else "${formatWhen(note.updated)} · ${note.pageCount} halaman",
            style = LocalTextColors.current.style("warna_info_catatan", MaterialTheme.typography.labelSmall),
            color = LocalTextColors.current.pick("warna_info_catatan", MaterialTheme.colorScheme.onSurfaceVariant),
            fontFamily = LocalTextColors.current.family("warna_info_catatan"),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
        )
        }
        if (note.reading && note.art.isEmpty()) {
            val tick by repo.readTick.collectAsState()
            val pos = remember(note.id, tick) { repo.readPos(note.id) }
            val total = note.pageCount.coerceAtLeast(1)
            val frac = if (pos < 0) 0f else ((pos + 1).toFloat() / total).coerceIn(0f, 1f)
            val pct = (frac * 100).toInt()
            val label = if (pos < 0) "Belum mulai dibaca" else if (pos + 1 >= total) "Selesai dibaca" else "hal. ${pos + 1}/$total"
            val colors = LocalTextColors.current
            val clear by repo.readBarClear.collectAsState()
            val shine by repo.readBarShine.collectAsState()
            Spacer(Modifier.height(6.dp))
            ReadBar(
                frac, pos >= 0,
                colors.pick("warna_bar_awal", Color(READ_BAR_START)), colors.pick("warna_bar_akhir", Color(READ_BAR_END)),
                clear, shine,
                Modifier.fillMaxWidth(0.9f).semantics { contentDescription = "Kemajuan membaca: $pct%, $label" },
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.pick("warna_ket_baca", MaterialTheme.colorScheme.primary),
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

// ================= dialog =================

@Composable
private fun LibraryDialogs(
    repo: Repository,
    dialog: LibDialog?,
    shelf: List<Book>,
    onDismiss: () -> Unit,
    actions: LibActions,
) {
    val ctx = LocalContext.current
    when (dialog) {
        null -> Unit
        LibDialog.Theme -> ThemeDialog(repo, onDismiss)
        LibDialog.Backup -> BackupDialog(repo, onDismiss)
        LibDialog.Sync -> SyncDialog(onDismiss)
        is LibDialog.Crash -> CrashDialog(dialog.fresh, onDismiss)
        is LibDialog.NewBook -> BookDialog(
            repo = repo,
            heading = if (dialog.parent.isEmpty()) "Buku baru" else "Sub-buku baru",
            initialTitle = "",
            initialColor = BookColors[shelf.size % BookColors.size],
            initialCover = "",
            confirm = "Buat buku",
            onDismiss = onDismiss,
        ) { title, color, cover ->
            val b = repo.createBook(title, color, cover, parent = dialog.parent)
            onDismiss()
            when (dialog.then) {
                null -> actions.selectBook(b.id)
                Pick.NOTE -> actions.show(LibDialog.NewNote(b.id))
                Pick.SCAN -> actions.scanDoc(b.id)
                Pick.DRAW -> { repo.markDrawingBook(b.id); startDrawing(ctx) }
            }
        }
        is LibDialog.MoveBook -> {
            val all = repo.books.value
            val blocked = descendantBooks(all, dialog.book.id) + dialog.book.id
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Pindahkan “${dialog.book.title}” ke") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (dialog.book.parent.isNotEmpty()) {
                            BookPickRow(title = "Rak (paling atas)", color = null, depth = 0) {
                                repo.moveBook(dialog.book.id, "")
                                onDismiss()
                            }
                        }
                        for ((b, depth) in bookTree(all)) {
                            if (b.id in blocked || b.id == dialog.book.parent) continue
                            BookPickRow(title = b.title, color = b.color, depth = depth) {
                                repo.moveBook(dialog.book.id, b.id)
                                onDismiss()
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
            )
        }
        is LibDialog.EditBook -> BookDialog(
            repo = repo,
            heading = "Ubah buku",
            initialTitle = dialog.book.title,
            initialColor = dialog.book.color,
            initialCover = dialog.book.cover,
            confirm = "Simpan",
            onDismiss = onDismiss,
        ) { title, color, cover ->
            repo.updateBook(dialog.book.id, title, color, cover)
            onDismiss()
        }
        is LibDialog.DeleteBook -> ConfirmDialog(
            title = "Hapus “${dialog.book.title}”?",
            message = (if (dialog.count == 0) "Buku ini kosong dan akan dipindah ke Sampah." else "Buku ini beserta ${dialog.count} catatan di dalamnya akan dipindah ke Sampah.") +
                " Masih bisa dipulihkan selama ${Repository.TRASH_DAYS} hari.",
            confirm = "Hapus",
            onDismiss = onDismiss,
        ) {
            repo.deleteBook(dialog.book.id)
            onDismiss()
            // Sub-buku dihapus: kembali ke buku induknya.
            actions.selectBook(dialog.book.parent.ifEmpty { null })
        }
        is LibDialog.MoveQuick -> MoveQuickDialog(repo, dialog.note, onDismiss) { actions.show(LibDialog.DeleteNote(dialog.note)) }
        is LibDialog.NewNote -> NewNoteDialog(
            repo.prefs, onDismiss,
            onPdf = { actions.importPdf(dialog.bookId); onDismiss() },
            onWord = { actions.importWord(dialog.bookId); onDismiss() },
            onSheet = { actions.importSheet(dialog.bookId); onDismiss() },
            onPptx = { actions.importPptx(dialog.bookId); onDismiss() },
            onScan = { actions.scanDoc(dialog.bookId); onDismiss() },
            onShow = { title ->
                val n = repo.createNote(dialog.bookId, title, 1684f, 1191f, PaperTemplate.BLANK, 0xFFFFFFFF.toInt())
                repo.prefs.edit().putBoolean("susun_${n.id}", true).apply()
                onDismiss()
                actions.openNote(n)
            },
        ) { title, w, h, template, color ->
            val n = repo.createNote(dialog.bookId, title, w, h, template, color)
            onDismiss()
            actions.openNote(n)
        }
        is LibDialog.RenameNote -> TextInputDialog(
            title = "Ganti nama catatan",
            initial = dialog.note.title,
            label = "Nama catatan",
            confirm = "Simpan",
            onDismiss = onDismiss,
        ) {
            repo.renameNote(dialog.note.id, it)
            onDismiss()
        }
        is LibDialog.PickBook -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(dialog.pick.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val tree = bookTree(repo.books.value)
                    for ((b, depth) in tree) {
                        BookPickRow(title = b.title, color = b.color, depth = depth) {
                            onDismiss()
                            when (dialog.pick) {
                                Pick.NOTE -> actions.show(LibDialog.NewNote(b.id))
                                Pick.SCAN -> actions.scanDoc(b.id)
                                Pick.DRAW -> { repo.markDrawingBook(b.id); startDrawing(ctx) }
                            }
                        }
                    }
                    TextButton(onClick = { onDismiss(); actions.show(LibDialog.NewBook(then = dialog.pick)) }) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text("Buku baru")
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
        )
        is LibDialog.MoveNote -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Pindahkan ke buku") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    // Semua buku dan sub-buku, berjenjang seperti di rak.
                    val tree = bookTree(repo.books.value)
                    for ((b, depth) in tree) {
                        if (b.id == dialog.note.bookId) continue
                        BookPickRow(title = b.title, color = b.color, depth = depth) {
                            repo.moveNote(dialog.note.id, b.id)
                            onDismiss()
                        }
                    }
                    if (tree.size < 2) Text("Belum ada buku lain. Buat buku baru dulu dari rak.")
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
        )
        is LibDialog.DeleteNote -> ConfirmDialog(
            title = "Hapus “${dialog.note.title}”?",
            message = "Catatan ini dipindah ke Sampah dan masih bisa dipulihkan selama ${Repository.TRASH_DAYS} hari.",
            confirm = "Hapus",
            onDismiss = onDismiss,
        ) {
            repo.deleteNote(dialog.note.id)
            onDismiss()
        }
        is LibDialog.DeleteMany -> {
            // Buku yang ada di dalam buku lain yang ikut dipilih tidak dihitung dua kali.
            val all = repo.books.value
            val chosen = dialog.books.map { it.id }.toSet()
            val tops = dialog.books.filter { b -> bookPath(all, b.id).dropLast(1).none { it.id in chosen } }
            val total = tops.size + dialog.notes.size
            ConfirmDialog(
                title = "Hapus $total yang dipilih?",
                message = listOfNotNull(
                    if (tops.isNotEmpty()) "${tops.size} buku (beserta isinya)" else null,
                    if (dialog.notes.isNotEmpty()) "${dialog.notes.size} catatan" else null,
                ).joinToString(" dan ") + " dipindah ke Sampah dan masih bisa dipulihkan selama ${Repository.TRASH_DAYS} hari.",
                confirm = "Hapus",
                onDismiss = onDismiss,
            ) {
                dialog.notes.forEach { repo.deleteNote(it.id) }
                tops.forEach { repo.deleteBook(it.id) }
                actions.sel.clear()
                onDismiss()
            }
        }
        is LibDialog.MoveMany -> {
            val all = repo.books.value
            val chosen = dialog.books.map { it.id }.toSet()
            // Buku tidak boleh dipindah ke dirinya atau ke isinya sendiri.
            val blocked = dialog.books.flatMap { descendantBooks(all, it.id) + it.id }.toSet()
            val count = dialog.books.size + dialog.notes.size
            fun done() { actions.sel.clear(); onDismiss() }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Pindahkan $count yang dipilih ke") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (dialog.notes.isEmpty()) {
                            BookPickRow(title = "Rak (paling atas)", color = null, depth = 0) {
                                dialog.books.filter { b -> bookPath(all, b.id).dropLast(1).none { it.id in chosen } }.forEach { repo.moveBook(it.id, "") }
                                done()
                            }
                        }
                        for ((b, depth) in bookTree(all)) {
                            if (b.id in blocked) continue
                            BookPickRow(title = b.title, color = b.color, depth = depth) {
                                dialog.notes.forEach { repo.moveNote(it.id, b.id) }
                                dialog.books.filter { x -> bookPath(all, x.id).dropLast(1).none { it.id in chosen } }.forEach { repo.moveBook(it.id, b.id) }
                                done()
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
            )
        }
        LibDialog.Trash -> TrashDialog(repo, onDismiss)
        LibDialog.ScreenLock -> ScreenLockDialog(onDismiss)
        is LibDialog.BookBackdrop -> BackdropPickerDialog(
            repo, "Latar isi “${dialog.book.title}”", dialog.book.backdrop, inheritLabel = "Ikut rak", onDismiss = onDismiss,
        ) { spec ->
            val old = dialog.book.backdrop
            repo.setBookBackdrop(dialog.book.id, spec)
            Backdrop.imageOf(old).takeIf { it.isNotBlank() && it != Backdrop.imageOf(spec) }?.let { repo.dropUnusedCover(it) }
            onDismiss()
        }
        LibDialog.Deadlines -> DeadlinesDialog(repo, onDismiss) { e ->
            onDismiss()
            repo.note(e.noteId)?.let { n ->
                repo.prefs.edit().putInt("page_${n.id}", e.pageIndex).apply()
                actions.openNote(n)
            }
        }
    }
}

/** Tombol Tenggat di rak: hanya tampil bila ada tugas bertenggat yang belum selesai. */
@Composable
private fun DeadlineButton(onClick: () -> Unit) {
    val open by Reminders.open.collectAsState()
    if (open.isEmpty()) return
    val late = open.count { Reminders.remindAt(it.due) < System.currentTimeMillis() }
    IconButton(onClick = onClick) {
        BadgedBox(badge = { if (late > 0) Badge { Text("$late") } }) {
            Icon(Icons.Filled.Alarm, contentDescription = if (late > 0) "Tenggat, $late terlewat" else "Tenggat")
        }
    }
}

/** Daftar semua tugas bertenggat yang belum dicentang, dari yang paling dekat. */
@Composable
private fun DeadlinesDialog(repo: Repository, onDismiss: () -> Unit, onOpen: (Reminders.Entry) -> Unit) {
    val open by Reminders.open.collectAsState()
    val notes by repo.notes.collectAsState()
    val now = System.currentTimeMillis()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Alarm, contentDescription = null) },
        title = { Text("Tenggat") },
        text = {
            if (open.isEmpty()) {
                Text("Tidak ada tugas bertenggat. Ketik daftar centang, lalu ketuk ikon jam di bilah teks untuk memberi tenggat.")
            } else {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 460.dp)) {
                    items(open.size) { i ->
                        val e = open[i]
                        val note = notes.firstOrNull { it.id == e.noteId }
                        val late = Reminders.remindAt(e.due) < now
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onOpen(e) }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                        ) {
                            Text(
                                if (note != null && repo.lockedNote(note)) "Tugas di catatan terkunci" else e.text.ifBlank { "Tugas" },
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                (if (late) "Terlewat · " else "") + Reminders.label(e.due) + (note?.title?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
    )
}

/** Mengunci catatan memakai kunci layar HP; bila belum ada, arahkan ke Pengaturan. */
@Composable
private fun ScreenLockDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
        title = { Text("Pasang kunci layar dulu") },
        text = {
            Text(
                "Catatan dikunci dengan kunci layar HP: sidik jari, wajah, atau PIN/pola/sandi. HP ini belum memakai kunci " +
                    "layar. Pasang dulu di Pengaturan › Keamanan, lalu kunci catatannya lagi.",
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                runCatching {
                    ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS))
                }
            }) { Text("Buka Pengaturan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Nanti") } },
    )
}

/** Pengganti gambar kecil catatan terkunci. */
@Composable
private fun LockedThumb(iconSize: Int = 34) {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Lock, contentDescription = "Terkunci",
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(iconSize.dp),
        )
    }
}

/** Satu pilihan buku tujuan (berjenjang menurut [depth]); [color] null = rak. */
@Composable
private fun BookPickRow(title: String, color: Int?, depth: Int, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(start = 8.dp + 22.dp * depth, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (color != null) {
            Box(Modifier.size(width = 18.dp, height = 24.dp).clip(RoundedCornerShape(2.dp, 5.dp, 5.dp, 2.dp)).background(Color(color)))
        } else {
            Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Tombol Sampah di rak, dengan jumlah isinya. */
@Composable
private fun TrashButton(repo: Repository, onClick: () -> Unit) {
    val notes by repo.trashNotes.collectAsState()
    val books by repo.trashBooks.collectAsState()
    val n = books.count { it.withBook == null } + notes.count { it.withBook == null }
    IconButton(onClick = onClick) {
        BadgedBox(badge = { if (n > 0) Badge { Text(if (n > 99) "99+" else "$n") } }) {
            Icon(Icons.Filled.Delete, contentDescription = if (n > 0) "Sampah, $n isi" else "Sampah")
        }
    }
}

private sealed interface TrashAsk {
    data class Note(val id: String, val title: String) : TrashAsk
    data class Book(val id: String, val title: String, val count: Int) : TrashAsk
    data object Empty : TrashAsk
}

/** Isi Sampah: pulihkan atau hapus permanen; isi yang lebih dari 30 hari terhapus sendiri. */
@Composable
private fun TrashDialog(repo: Repository, onDismiss: () -> Unit) {
    val tNotes by repo.trashNotes.collectAsState()
    val tBooks by repo.trashBooks.collectAsState()
    val books by repo.books.collectAsState()
    var ask by remember { mutableStateOf<TrashAsk?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    val loose = tNotes.filter { it.withBook == null }
    // Buku dan catatan dicampur, yang terakhir dihapus di atas.
    val rows: List<Any> = (tBooks.filter { it.withBook == null }.map { it as Any } + loose.map { it as Any })
        .sortedByDescending { if (it is Repository.TrashedBook) it.at else (it as Repository.TrashedNote).at }
    val empty = rows.isEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sampah") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "Catatan dan buku yang dihapus disimpan di sini selama ${Repository.TRASH_DAYS} hari, lalu terhapus permanen dengan sendirinya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                info?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(10.dp))
                if (empty) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Sampah kosong.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp)) {
                        items(rows, key = { if (it is Repository.TrashedBook) "b" + it.book.id else "n" + (it as Repository.TrashedNote).note.id }) { r ->
                            when (r) {
                                is Repository.TrashedBook -> {
                                    val count = tNotes.count { it.withBook == r.book.id }
                                    TrashRow(
                                        icon = {
                                            Box(
                                                Modifier
                                                    .size(width = 30.dp, height = 40.dp)
                                                    .clip(RoundedCornerShape(3.dp, 7.dp, 7.dp, 3.dp))
                                                    .background(Color(r.book.color))
                                            )
                                        },
                                        title = r.book.title,
                                        subtitle = "Buku · $count catatan · " + trashAge(r.at),
                                        onRestore = {
                                            repo.restoreBook(r.book.id)
                                            info = "“${r.book.title}” kembali ke rak."
                                        },
                                        onDelete = { ask = TrashAsk.Book(r.book.id, r.book.title, count) },
                                    )
                                }
                                is Repository.TrashedNote -> {
                                    val from = books.firstOrNull { it.id == r.note.bookId }?.title
                                    TrashRow(
                                        icon = { TrashThumb(repo, r.note.id) },
                                        title = r.note.title,
                                        subtitle = (if (from != null) "Dari $from · " else "") + trashAge(r.at),
                                        onRestore = {
                                            val to = repo.restoreNote(r.note.id)
                                            val name = books.firstOrNull { it.id == to }?.title ?: repo.books.value.firstOrNull { it.id == to }?.title
                                            info = "“${r.note.title}” kembali" + (if (name != null) " ke buku $name." else ".")
                                        },
                                        onDelete = { ask = TrashAsk.Note(r.note.id, r.note.title) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
        dismissButton = {
            if (!empty) TextButton(onClick = { ask = TrashAsk.Empty }) { Text("Kosongkan sampah", color = MaterialTheme.colorScheme.error) }
        },
    )
    when (val a = ask) {
        is TrashAsk.Note -> ConfirmDialog(
            title = "Hapus permanen “${a.title}”?",
            message = "Catatan ini dan semua halamannya dihapus selamanya dan tidak bisa dipulihkan.",
            confirm = "Hapus permanen",
            onDismiss = { ask = null },
        ) {
            repo.deleteNoteForever(a.id)
            ask = null
        }
        is TrashAsk.Book -> ConfirmDialog(
            title = "Hapus permanen “${a.title}”?",
            message = "Buku ini beserta ${a.count} catatannya dihapus selamanya dan tidak bisa dipulihkan.",
            confirm = "Hapus permanen",
            onDismiss = { ask = null },
        ) {
            repo.deleteBookForever(a.id)
            ask = null
        }
        TrashAsk.Empty -> ConfirmDialog(
            title = "Kosongkan sampah?",
            message = "Semua isi Sampah dihapus selamanya dan tidak bisa dipulihkan.",
            confirm = "Kosongkan",
            onDismiss = { ask = null },
        ) {
            repo.emptyTrash()
            ask = null
            info = null
        }
        null -> Unit
    }
}

@Composable
private fun TrashRow(icon: @Composable () -> Unit, title: String, subtitle: String, onRestore: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 36.dp, height = 46.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        TextButton(onClick = onRestore) { Text("Pulihkan") }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.DeleteForever, contentDescription = "Hapus permanen", tint = MaterialTheme.colorScheme.error)
        }
    }
}

/** Gambar kecil catatan di Sampah. */
@Composable
private fun TrashThumb(repo: Repository, noteId: String) {
    val bmp by produceState<ImageBitmap?>(initialValue = null, noteId) {
        value = withContext(Dispatchers.IO) {
            val f = repo.thumbFile(noteId)
            if (!f.exists() || repo.isLocked(noteId)) null else runCatching {
                BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap()
            }.getOrNull()
        }
    }
    Surface(
        shape = RoundedCornerShape(3.dp, 6.dp, 6.dp, 3.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.size(width = 34.dp, height = 44.dp),
    ) {
        val b = bmp
        if (b != null) {
            Image(b, contentDescription = null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize())
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Description, contentDescription = null, tint = Color(0xFF9A97A0), modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** "Dihapus hari ini · sisa 30 hari". */
private fun trashAge(at: Long): String {
    val days = ((System.currentTimeMillis() - at) / (24L * 3600_000L)).toInt().coerceAtLeast(0)
    val left = (Repository.TRASH_DAYS - days).coerceAtLeast(1)
    val ago = when (days) {
        0 -> "dihapus hari ini"
        1 -> "dihapus kemarin"
        else -> "dihapus $days hari lalu"
    }
    return "$ago · sisa $left hari"
}

@Composable
private fun BookDialog(
    repo: Repository,
    heading: String,
    initialTitle: String,
    initialColor: Int,
    initialCover: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Int, String) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var color by remember { mutableStateOf(initialColor) }
    var cover by remember { mutableStateOf(initialCover) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Gambar yang dipilih tapi tidak jadi dipakai dibuang.
    fun drop(name: String) { if (name.isNotBlank() && name != initialCover) repo.dropUnusedCover(name) }
    // Gambar yang baru dipilih: diatur posisinya dulu sebelum jadi sampul.
    var crop by remember { mutableStateOf<Pair<String, android.graphics.Bitmap>?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            busy = true
            failed = false
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = repo.importCover(context.applicationContext, uri) ?: return@runCatching null
                        loadForCrop(repo.coverFile(raw))?.let { raw to it }
                    }.getOrNull()
                }
                busy = false
                if (loaded != null) crop = loaded else failed = true
            }
        }
    }
    crop?.let { (raw, bmp) ->
        ImageCropDialog(
            bitmap = bmp,
            aspect = 0.78f,
            title = "Atur posisi sampul",
            hint = "Geser gambar dan cubit (atau pakai penggeser) untuk memperbesar. Yang di dalam bingkai menjadi sampul buku.",
            onCancel = { crop = null; repo.dropUnusedCover(raw) },
            onDone = { r ->
                crop = null
                busy = true
                scope.launch {
                    val name = withContext(Dispatchers.IO) {
                        runCatching {
                            val out = cropBitmap(bmp, r, 900, 1160)
                            repo.saveCoverBitmap(out).also { out.recycle() }
                        }.getOrNull()
                    }
                    repo.dropUnusedCover(raw)
                    busy = false
                    if (name != null) { drop(cover); cover = name } else failed = true
                }
            },
        )
    }
    val image = rememberCover(repo, cover)
    AlertDialog(
        pop = true,
        onDismissRequest = { drop(cover); onDismiss() },
        title = { Text(heading) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BookCover(
                        title = title.ifBlank { "Judul buku" }, subtitle = "", color = color,
                        image = image, label = false, modifier = Modifier.width(84.dp),
                    )
                    Spacer(Modifier.width(16.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Nama buku") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("Gambar sampul", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { runCatching { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } },
                        enabled = !busy,
                    ) {
                        Text(if (cover.isBlank()) "Pilih dari galeri…" else "Ganti gambar…")
                    }
                    if (busy) {
                        Spacer(Modifier.width(12.dp))
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                    if (cover.isNotBlank() && !busy) {
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { drop(cover); cover = "" }) { Text("Pakai warna saja") }
                    }
                }
                if (failed) {
                    Text("Gambar itu tidak bisa dibuka. Coba gambar lain.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Text(if (cover.isBlank()) "Warna sampul" else "Warna sampul (dipakai bila gambar dihapus)", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    BookColors.forEach { c -> ColorDot(Color(c), c == color, { color = c }, size = 26.dp, description = "Warna sampul") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(title.trim(), color, cover) }, enabled = !busy) { Text(confirm) } },
        dismissButton = { TextButton(onClick = { drop(cover); onDismiss() }) { Text("Batal") } },
    )
}

@Composable
private fun NewNoteDialog(
    prefs: SharedPreferences,
    onDismiss: () -> Unit,
    onPdf: () -> Unit,
    onWord: () -> Unit,
    onSheet: () -> Unit,
    onPptx: () -> Unit,
    onScan: () -> Unit,
    imports: Boolean = true,
    onShow: (String) -> Unit = {},
    onCreate: (String, Float, Float, PaperTemplate, Int) -> Unit,
) {
    val defaultTitle = remember { "Catatan " + SimpleDateFormat("d MMM", Locale.forLanguageTag("id-ID")).format(System.currentTimeMillis()) }
    var title by remember { mutableStateOf(defaultTitle) }
    var paper by remember {
        mutableStateOf(
            PaperChoice(
                size = runCatching { PaperSize.valueOf(prefs.getString("paper_size", "A4") ?: "A4") }.getOrNull(),
                landscape = prefs.getBoolean("paper_land", false),
                customW = prefs.getString("paper_custom_w", "200") ?: "200",
                customH = prefs.getString("paper_custom_h", "200") ?: "200",
            )
        )
    }
    var template by remember { mutableStateOf(runCatching { PaperTemplate.valueOf(prefs.getString("paper_tpl", "LINED") ?: "LINED") }.getOrDefault(PaperTemplate.LINED)) }
    var color by remember { mutableStateOf(prefs.getInt("paper_color", PaperColors[0].second)) }
    AlertDialog(
        pop = true,
        onDismissRequest = onDismiss,
        title = { Text("Catatan baru") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama catatan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                PaperOptions(
                    paper = paper, template = template, color = color,
                    onPaper = { paper = it }, onTemplate = { template = it }, onColor = { color = it },
                )
                if (imports) {
                OutlinedButton(onClick = { onShow(title.trim()) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.CenterFocusStrong, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Presentasi kanvas")
                }
                OutlinedButton(onClick = onPdf, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Buka PDF untuk ditulisi…")
                }
                OutlinedButton(onClick = onWord, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Description, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Buka dokumen Word…")
                }
                OutlinedButton(onClick = onSheet, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.TableChart, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Buka Excel / Google Sheets / CSV…")
                }
                OutlinedButton(onClick = onPptx, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Slideshow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Buka PowerPoint / Google Slides…")
                }
                OutlinedButton(onClick = onScan, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.DocumentScanner, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Pindai dokumen dengan kamera…")
                }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val w = paper.widthPt() ?: return@TextButton
                    val h = paper.heightPt() ?: return@TextButton
                    prefs.edit()
                        .putString("paper_size", paper.size?.name ?: "CUSTOM")
                        .putBoolean("paper_land", paper.landscape)
                        .putString("paper_custom_w", paper.customW)
                        .putString("paper_custom_h", paper.customH)
                        .putString("paper_tpl", template.name)
                        .putInt("paper_color", color)
                        .apply()
                    onCreate(title.trim(), w, h, template, color)
                },
                enabled = paper.valid,
            ) { Text("Buat") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

/** Pilihan kertas: dipakai saat membuat catatan dan saat mengubah kertas di editor. */
@Composable
fun PaperOptions(
    paper: PaperChoice,
    template: PaperTemplate,
    color: Int,
    onPaper: (PaperChoice) -> Unit,
    onTemplate: (PaperTemplate) -> Unit,
    onColor: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Ukuran kertas", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PaperSize.entries.forEach { s ->
                FilterChip(selected = s == paper.size, onClick = { onPaper(paper.copy(size = s)) }, label = { Text(s.label) })
            }
            FilterChip(selected = paper.size == null, onClick = { onPaper(paper.copy(size = null)) }, label = { Text("Custom") })
        }
        val size = paper.size
        if (size != null) {
            Text(
                "${mm(size.wMm)} × ${mm(size.hMm)} mm",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Arah", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !paper.landscape, onClick = { onPaper(paper.copy(landscape = false)) }, label = { Text("Tegak") })
                FilterChip(selected = paper.landscape, onClick = { onPaper(paper.copy(landscape = true)) }, label = { Text("Mendatar") })
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = paper.customW,
                    onValueChange = { onPaper(paper.copy(customW = it.take(6))) },
                    label = { Text("Lebar (mm)") },
                    singleLine = true,
                    isError = PaperChoice.parseMm(paper.customW) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onPaper(paper.copy(customW = paper.customH, customH = paper.customW)) }) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = "Tukar lebar dan tinggi")
                }
                OutlinedTextField(
                    value = paper.customH,
                    onValueChange = { onPaper(paper.copy(customH = it.take(6))) },
                    label = { Text("Tinggi (mm)") },
                    singleLine = true,
                    isError = PaperChoice.parseMm(paper.customH) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                if (paper.valid) "Ukuran custom ${paper.customW} × ${paper.customH} mm"
                else "Isi lebar dan tinggi antara ${PaperSize.CUSTOM_MIN_MM.toInt()} dan ${PaperSize.CUSTOM_MAX_MM.toInt()} mm.",
                style = MaterialTheme.typography.bodySmall,
                color = if (paper.valid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            )
        }
        Text("Pola", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PaperTemplate.entries.forEach { t ->
                val sel = t == template
                Column(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable { onTemplate(t) }.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PaperPreview(
                        t, color,
                        Modifier
                            .width(46.dp)
                            .aspectRatio(0.72f)
                            .clip(RoundedCornerShape(4.dp))
                            .border(
                                if (sel) 2.dp else 1.dp,
                                if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(4.dp),
                            ),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        t.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text("Warna kertas", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            PaperColors.forEach { (name, c) -> ColorDot(Color(c), c == color, { onColor(c) }, size = 24.dp, description = "Kertas $name") }
        }
    }
}

/** Pengaturan tampilan: warna utama, terang/gelap, dan gaya huruf judul. Langsung berlaku. */
/** Tombol beranda di jendela Tampilan beranda (foto kepala, sapaan, gaya tulisan); null = tidak ditampilkan. */
internal class HomeLook(
    val pickHead: () -> Unit,
    val adjustHead: (() -> Unit)?,
    val resetHead: (() -> Unit)?,
    val editGreet: () -> Unit,
    val editText: () -> Unit,
)

@Composable
private fun LookButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text("  $label")
    }
}

/** Penggeser panjang foto kepala: ke kanan memanjang ke bawah, ke kiri memendek ke atas. */
@Composable
internal fun HeadLengthSlider(value: Int, color: Color = Color.Unspecified, soft: Color = Color.Unspecified, onChange: (Int) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Panjang foto kepala", style = MaterialTheme.typography.labelLarge, color = color, modifier = Modifier.weight(1f))
            Text(
                when {
                    value == 0 -> "Bawaan"
                    value > 0 -> "+$value%"
                    else -> "−${-value}%"
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (soft == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else soft,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange((it / 10f).roundToInt() * 10) },
            valueRange = Repository.HEAD_LENGTH_MIN.toFloat()..Repository.HEAD_LENGTH_MAX.toFloat(),
            steps = (Repository.HEAD_LENGTH_MAX - Repository.HEAD_LENGTH_MIN) / 10 - 1,
            modifier = Modifier.semantics { contentDescription = "Panjang foto kepala" },
        )
        Text(
            "Geser ke kanan supaya foto kepala memanjang ke bawah, ke kiri supaya lebih pendek.",
            style = MaterialTheme.typography.bodySmall,
            color = if (soft == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else soft,
        )
    }
}

@Composable
private fun LookSection(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun ThemeDialog(repo: Repository, onDismiss: () -> Unit, home: HomeLook? = null) {
    val t by repo.theme.collectAsState()
    val fonts by repo.fonts.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fontMessage by remember { mutableStateOf<String?>(null) }
    var showCrash by remember { mutableStateOf(false) }
    var shelfPicker by remember { mutableStateOf(false) }
    var glassStyle by remember { mutableStateOf(false) }
    var writePicker by remember { mutableStateOf(false) }
    if (writePicker) {
        val cur by repo.writeBackdrop.collectAsState()
        BackdropPickerDialog(repo, "Latar layar menulis", cur, inheritLabel = null, onDismiss = { writePicker = false }, forest = true) { spec ->
            val old = cur
            repo.setWriteBackdrop(spec)
            Backdrop.imageOf(old).takeIf { it.isNotBlank() && it != Backdrop.imageOf(spec) }?.let { repo.dropUnusedCover(it) }
            writePicker = false
        }
    }
    if (glassStyle) GlassStyleDialog(repo, onDismiss = { glassStyle = false })
    if (shelfPicker) {
        val cur by repo.shelfBackdrop.collectAsState()
        BackdropPickerDialog(repo, "Latar rak", cur, inheritLabel = null, onDismiss = { shelfPicker = false }) { spec ->
            val old = cur
            repo.setShelfBackdrop(spec)
            Backdrop.imageOf(old).takeIf { it.isNotBlank() && it != Backdrop.imageOf(spec) }?.let { repo.dropUnusedCover(it) }
            shelfPicker = false
        }
    }
    val pickFont =rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val r = withContext(Dispatchers.IO) {
                    runCatching { repo.importFont(context.applicationContext, uri) }
                        .getOrElse { Repository.FontImport(emptyList(), "Berkas itu tidak bisa dibaca.") }
                }
                val entry = r.added.firstOrNull()
                fontMessage = when {
                    entry == null -> r.error ?: "Berkas itu bukan font yang bisa dipakai."
                    r.added.size == 1 -> "Font “${entry.name}” ditambahkan."
                    else -> "${r.added.size} font ditambahkan: ${r.added.joinToString { it.name }}."
                }
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tampilan beranda") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Semua tampilan beranda di satu jendela. Daftar catatan dan layar menulis punya Tampilan sendiri
                // (titik tiga di masing-masing layar).
                LookSection("Beranda")
                Text("Latar rak", style = MaterialTheme.typography.labelLarge)
                LookButton(Icons.Filled.Wallpaper, "Ganti latar rak…") { shelfPicker = true }
                if (home != null) {
                    Text("Foto kepala dan sapaan", style = MaterialTheme.typography.labelLarge)
                    LookButton(Icons.Filled.AddPhotoAlternate, "Ganti foto kepala…", home.pickHead)
                    home.adjustHead?.let { LookButton(Icons.Filled.Crop, "Atur posisi foto kepala", it) }
                    home.resetHead?.let { LookButton(Icons.Filled.Restore, "Foto kepala bawaan", it) }
                    val headLen by repo.headLength.collectAsState()
                    HeadLengthSlider(headLen) { repo.setHeadLength(it) }
                    LookButton(Icons.Filled.EditNote, "Ubah sapaan…", home.editGreet)
                    Text("Tulisan", style = MaterialTheme.typography.labelLarge)
                    LookButton(Icons.Filled.FormatColorText, "Gaya tulisan beranda (warna, huruf, ukuran, label)…", home.editText)
                }
                if (t.liquid) {
                    Text("Kaca beranda", style = MaterialTheme.typography.labelLarge)
                    // Semua pengaturan kaca beranda (blur, transparansi, kilau, bias, warna) dengan pratinjau.
                    LookButton(Icons.Filled.Opacity, "Gaya kaca beranda…") { glassStyle = true }
                    Text(
                        "Blur ${t.liquidBlur} dp · transparansi ${t.liquidSee}% · kilau ${t.liquidShine}% · bias ${t.liquidRefract} · " +
                            id.hananote.ui.theme.liquidTintLabel(t.liquidTint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LookSection("Seluruh aplikasi")
                Text("Warna utama", style = MaterialTheme.typography.labelLarge)
                var palette by remember { mutableStateOf(t.customAccent != 0) }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    // Warna bebas: membuka palet yang bisa disentuh dan digeser.
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { palette = !palette }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (t.customAccent != 0) Box(Modifier.size(44.dp).border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape))
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(
                                    if (t.customAccent != 0) androidx.compose.ui.graphics.SolidColor(Color(t.customAccent))
                                    else Brush.sweepGradient(
                                        listOf(Color(0xFFE53935), Color(0xFFFDD835), Color(0xFF43A047), Color(0xFF00ACC1), Color(0xFF3949AB), Color(0xFFD81B60), Color(0xFFE53935))
                                    )
                                )
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Bebas", style = MaterialTheme.typography.labelSmall)
                    }
                    Accent.entries.forEach { a ->
                        val sel = a == t.accent && t.customAccent == 0
                        Column(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { repo.setTheme(t.copy(accent = a, customAccent = 0)) }
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (sel) Box(Modifier.size(44.dp).border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape))
                                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(a.light)))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(a.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (palette) {
                    Text(
                        "Sentuh atau geser di palet. Saat jari diangkat, warnanya dipakai di seluruh aplikasi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AccentPalette(
                        color = if (t.customAccent != 0) t.customAccent else t.accent.light.toInt(),
                        onChange = { c -> repo.setTheme(repo.theme.value.copy(customAccent = c or 0xFF000000.toInt())) },
                    )
                }
                Text("Mode", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        FilterChip(selected = m == t.mode, onClick = { repo.setTheme(t.copy(mode = m)) }, label = { Text(m.label) })
                    }
                }
                Text("Gaya tampilan", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = t.liquid,
                        onClick = {
                            // Pertama kali memilih Liquid Glass dengan warna bawaan: warna utama ikut hijau daun.
                            val acc = if (t.accent == id.hananote.data.Accent.HANA && t.customAccent == 0) id.hananote.data.Accent.DAUN else t.accent
                            repo.setTheme(t.copy(glass = true, liquid = true, accent = acc, glassClear = if (t.liquid) t.glassClear else maxOf(t.glassClear, 40)))
                            if (!t.liquid) glassStyle = true
                        },
                        label = { Text("Liquid Glass") },
                    )
                    FilterChip(selected = !t.glass && !t.liquid, onClick = { repo.setTheme(t.copy(glass = false, liquid = false)) }, label = { Text("Tampilan lama") })
                }
                // Gaya kaca beranda ada di bagian Beranda di atas.
                Text("Ukuran tulisan aplikasi: ${t.textScale}%", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = t.textScale.toFloat(),
                    onValueChange = { v -> repo.setTheme(repo.theme.value.copy(textScale = ((v / 5f).roundToInt() * 5).coerceIn(80, 140))) },
                    valueRange = 80f..140f,
                    steps = 11,
                    modifier = Modifier.semantics { contentDescription = "Ukuran tulisan aplikasi" },
                )
                Text(
                    "Mengubah ukuran semua tulisan di aplikasi ini (menu, tombol, daftar). Isi catatan di kertas tidak ikut berubah. Pengaturan ini khusus perangkat ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Huruf judul", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = t.serifTitles,
                        onClick = { repo.setTheme(t.copy(serifTitles = true)) },
                        label = { Text("Klasik", fontFamily = FontFamily.Serif) },
                    )
                    FilterChip(
                        selected = !t.serifTitles,
                        onClick = { repo.setTheme(t.copy(serifTitles = false)) },
                        label = { Text("Modern", fontFamily = FontFamily.SansSerif) },
                    )
                }
                Text("Font tambahan", style = MaterialTheme.typography.labelLarge)
                val imported = fonts.filter { it.imported }
                if (imported.isEmpty()) {
                    Text(
                        "Belum ada. Tambahkan berkas font .ttf atau .otf (juga .woff, atau ZIP unduhan Google Fonts).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                imported.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(f.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { repo.deleteFont(f) }) { Icon(Icons.Filled.Delete, contentDescription = "Hapus font ${f.name}") }
                    }
                }
                if (fontMessage != null) {
                    Text(fontMessage!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                FilledTonalButton(onClick = {
                    pickFont.launch(arrayOf("*/*"))
                }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Tambah font")
                }
                Text(
                    "Warna sampul buku dan warna kertas diatur dari masing-masing buku dan catatan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider()
                Text("Bantuan", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Bila aplikasi pernah tertutup sendiri, penyebabnya tersimpan di sini dan bisa dibagikan ke Claude.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = { showCrash = true }) { Text("Laporan galat…") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Selesai") } },
    )
    if (showCrash) CrashDialog(fresh = false, onDismiss = { showCrash = false })
}

private fun mm(v: Float): String =
    if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v).replace('.', ',')

/** Pilihan ukuran kertas: salah satu ukuran baku, atau ukuran custom dalam milimeter. */
data class PaperChoice(
    val size: PaperSize?,
    val landscape: Boolean,
    val customW: String,
    val customH: String,
) {
    fun widthPt(): Float? = if (size != null) size.widthPt(landscape) else parseMm(customW)?.let { PaperSize.mmToPt(it) }
    fun heightPt(): Float? = if (size != null) size.heightPt(landscape) else parseMm(customH)?.let { PaperSize.mmToPt(it) }
    val valid: Boolean get() = widthPt() != null && heightPt() != null

    companion object {
        fun parseMm(s: String): Float? =
            s.trim().replace(',', '.').toFloatOrNull()?.takeIf { it >= PaperSize.CUSTOM_MIN_MM && it <= PaperSize.CUSTOM_MAX_MM }

        /** Pilihan awal dari ukuran halaman yang sudah ada. */
        fun fromPage(w: Float, h: Float): PaperChoice {
            val (size, land) = PaperSize.match(w, h)
            val wMm = mmText(PaperSize.ptToMm(w))
            val hMm = mmText(PaperSize.ptToMm(h))
            return PaperChoice(size, land, wMm, hMm)
        }

        private fun mmText(v: Float): String {
            val r = Math.round(v * 10f) / 10f
            return if (r % 1f == 0f) r.toInt().toString() else r.toString().replace('.', ',')
        }
    }
}


/** Impor font (.ttf/.otf) dari dialog Warna & huruf tulisan, lalu langsung dipakai untuk tulisan [key] yang sedang diatur. */
@Composable
private fun rememberAddTextFont(repo: Repository): (String) -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { repo.importFont(ctx.applicationContext, uri) }.getOrNull() }
            val entry = r?.added?.firstOrNull()
            val msg = if (entry != null) {
                if (target.isNotEmpty()) repo.setTextFont(target, entry.id)
                "Font “${entry.name}” ditambahkan."
            } else r?.error ?: "Berkas itu bukan font yang bisa dipakai. Pilih berkas .ttf atau .otf."
            android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    return { key -> target = key; runCatching { pick.launch(arrayOf("*/*")) } }
}

/** Latar buram kaca dari latar rak atau buku (foto, warna, gradasi); null = latar bawaan (foto meja) dipakai. */
@Composable
internal fun rememberLibraryGlass(repo: Repository, spec: String, size: androidx.compose.ui.unit.IntSize): id.hananote.ui.theme.LiquidBackdrop? {
    val g = LocalGlass.current
    val b = remember(spec) { Backdrop.parse(spec) }
    val own = b.kind == Backdrop.Kind.IMAGE || b.kind == Backdrop.Kind.COLOR || b.kind == Backdrop.Kind.GRADIENT
    return rememberWriteGlass(repo, b, g.dark, size, enabled = g.liquid && own)
}

/** Rekam suara dari pintasan ikon aplikasi: merekam, pilih buku, lalu catatan baru berisi rekamannya dibuat. */
@Composable
internal fun HomeRecordDialog(repo: Repository, onDismiss: () -> Unit, onDone: (Note) -> Unit) {
    val context = LocalContext.current
    val recorder = remember { id.hananote.voice.VoiceRecorder(context.applicationContext) }
    val file = remember { File(File(context.cacheDir, "rekam").apply { mkdirs() }, "beranda.m4a") }
    var started by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var elapsed by remember { mutableStateOf(0L) }
    // -1: masih merekam; selain itu lama rekaman yang siap disimpan.
    var length by remember { mutableStateOf(-1L) }
    var problem by remember { mutableStateOf("") }
    var newBook by remember { mutableStateOf("") }
    fun start() {
        file.delete()
        runCatching { recorder.start(file) }
            .onSuccess { started = true; problem = "" }
            .onFailure { problem = "Mikrofon tidak bisa dipakai. Tutup aplikasi lain yang sedang merekam, lalu coba lagi." }
    }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { ok -> if (ok) start() else problem = "Izinkan mikrofon dulu untuk merekam." }
    fun begin() {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) start() else ask.launch(android.Manifest.permission.RECORD_AUDIO)
    }
    androidx.compose.runtime.LaunchedEffect(started) {
        while (started && length < 0) {
            elapsed = recorder.elapsedMs()
            kotlinx.coroutines.delay(200)
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { recorder.cancel(); file.delete() } }
    val clock = { ms: Long -> "${ms / 60000}:${(ms / 1000 % 60).toString().padStart(2, '0')}" }
    fun save(bookId: String) {
        val n = repo.createAudioNote(bookId, file, length)
        if (n != null) onDone(n) else problem = "Rekaman belum bisa disimpan. Coba lagi."
    }
    AlertDialog(
        // Ketukan di luar jendela tidak menutupnya, supaya rekaman tidak hilang tak sengaja.
        onDismissRequest = {},
        title = { Text(if (length < 0) "Rekam suara" else "Simpan di buku mana?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (problem.isNotEmpty()) Text(problem, color = MaterialTheme.colorScheme.error)
                if (length < 0) {
                    Text(clock(elapsed), style = MaterialTheme.typography.displaySmall, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Text(if (!started) "Ketuk Mulai saat siap merekam." else if (paused) "Dijeda." else "Merekam… Ketuk Selesai bila sudah.", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                } else {
                    Text("Rekaman ${clock(length)}")
                    for ((b, depth) in bookTree(repo.books.value)) {
                        BookPickRow(title = b.title, color = b.color, depth = depth) { save(b.id) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newBook,
                            onValueChange = { newBook = it },
                            label = { Text("Atau buku baru") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            enabled = newBook.isNotBlank(),
                            onClick = { save(repo.createBook(newBook.trim(), BookColors[repo.books.value.size % BookColors.size]).id) },
                        ) { Text("Simpan") }
                    }
                }
            }
        },
        confirmButton = {
            if (length < 0 && !started) {
                Button(onClick = { begin() }) { Text("Mulai") }
            } else if (length < 0) {
                TextButton(onClick = {
                    if (recorder.paused) recorder.resume() else recorder.pause()
                    paused = recorder.paused
                }) { Text(if (paused) "Lanjut" else "Jeda") }
                Button(onClick = {
                    val ms = recorder.stop()
                    started = false
                    if (ms < 0) problem = "Rekaman terlalu pendek. Ketuk Batal lalu ulangi." else length = ms
                }) { Text("Selesai") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (length < 0) "Batal" else "Buang") } },
    )
}

/** Permintaan dari pintasan ikon aplikasi untuk membuka jendela catatan cepat. */
object QuickNote {
    val ask = kotlinx.coroutines.flow.MutableStateFlow(false)
    /** Pintasan "Rekam suara" dan "Kamera". */
    val record = kotlinx.coroutines.flow.MutableStateFlow(false)
    val camera = kotlinx.coroutines.flow.MutableStateFlow(false)
}

@Composable
internal fun QuickNoteDialog(repo: Repository, onDismiss: () -> Unit, onCreated: (Note) -> Unit) {
    NewNoteDialog(repo.prefs, onDismiss, onPdf = {}, onWord = {}, onSheet = {}, onPptx = {}, onScan = {}, imports = false) { title, w, h, template, color ->
        onCreated(repo.createNote("", title, w, h, template, color))
    }
}

/** Catatan cepat yang belum dimasukkan ke buku: ketuk untuk membuka, tahan lama untuk memindahkan. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun QuickNotesRow(repo: Repository, notes: List<Note>, actions: LibActions) {
    // Gambar kecil ditulis sesudah catatan ditutup: muat ulang begitu versinya naik.
    val thumbs by repo.thumbsVersion.collectAsState()
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        // Bawaan ketiga tulisan ini mengikuti warna judul Koleksi Buku.
        val tc = LocalTextColors.current
        val base = tc.pick("warna_judul_bagian", LocalContentColor.current)
        Text(
            "Catatan cepat · belum masuk buku", style = tc.style("warna_judul_cepat", MaterialTheme.typography.titleMedium), fontWeight = FontWeight.Bold,
            color = tc.pick("warna_judul_cepat", base), fontFamily = tc.family("warna_judul_cepat"),
        )
        Text(
            "Tahan lama untuk memindahkan ke buku.", style = tc.style("warna_ket_cepat", MaterialTheme.typography.bodySmall),
            color = tc.pick("warna_ket_cepat", base), fontFamily = tc.family("warna_ket_cepat"),
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            notes.forEach { note ->
                val bmp by produceState(initialValue = if (note.locked) null else NoteThumbCache.peek(note.id), note.id, note.updated, thumbs, note.locked) {
                    value = if (note.locked) null else withContext(Dispatchers.IO) { runCatching { NoteThumbCache.load(note.id, repo.thumbFile(note.id)) }.getOrNull() }
                }
                Column(
                    Modifier
                        .width(92.dp)
                        .combinedClickable(
                            onClickLabel = "Buka catatan cepat",
                            onLongClickLabel = "Pindahkan ke buku",
                            onLongClick = { actions.show(LibDialog.MoveQuick(note)) },
                        ) { actions.openNote(note) },
                ) {
                    Box(Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)) {
                        bmp?.let { androidx.compose.foundation.Image(it, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                    }
                    Text(
                        note.title, style = tc.style("warna_nama_cepat", MaterialTheme.typography.bodySmall), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        color = tc.pick("warna_nama_cepat", base), fontFamily = tc.family("warna_nama_cepat"),
                    )
                }
            }
        }
    }
}

@Composable
private fun MoveQuickDialog(repo: Repository, note: Note, onDismiss: () -> Unit, onDelete: () -> Unit) {
    var newBook by remember { mutableStateOf("") }
    fun move(bookId: String) {
        repo.moveNote(note.id, bookId)
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pindahkan ke buku mana?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for ((b, depth) in bookTree(repo.books.value)) {
                    BookPickRow(title = b.title, color = b.color, depth = depth) { move(b.id) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newBook, onValueChange = { newBook = it }, label = { Text("Atau buku baru") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(
                        enabled = newBook.isNotBlank(),
                        onClick = { move(repo.createBook(newBook.trim(), BookColors[repo.books.value.size % BookColors.size]).id) },
                    ) { Text("Pindah") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
        dismissButton = { TextButton(onClick = onDelete) { Text("Hapus catatan") } },
    )
}

/** Foto dari pintasan ikon aplikasi: buka kamera, lalu pilih jadikan catatan atau buang. */
@Composable
internal fun HomeCameraDialog(repo: Repository, onDismiss: () -> Unit, onDone: (Note) -> Unit) {
    val context = LocalContext.current
    val file = remember {
        val dir = File(context.cacheDir, "foto").apply { mkdirs() }
        File(dir, "beranda-${System.currentTimeMillis()}.jpg")
    }
    var preview by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var problem by remember { mutableStateOf("") }
    val take = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.TakePicture(),
    ) { ok ->
        if (!ok || file.length() == 0L) { file.delete(); onDismiss() }
        else {
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 }
            val raw = android.graphics.BitmapFactory.decodeFile(file.path, opts)
            val turn = runCatching {
                when (android.media.ExifInterface(file.path).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                    6 -> 90f
                    3 -> 180f
                    8 -> 270f
                    else -> 0f
                }
            }.getOrDefault(0f)
            preview = if (raw != null && turn != 0f) {
                android.graphics.Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, android.graphics.Matrix().apply { postRotate(turn) }, true)
            } else raw
            if (preview == null) problem = "Fotonya tidak bisa dibuka."
        }
    }
    fun shoot() {
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", file)
        if (runCatching { take.launch(uri) }.isFailure) problem = "Aplikasi kamera tidak ditemukan."
    }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { ok -> if (ok) shoot() else problem = "Izinkan kamera dulu untuk memotret." }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) shoot() else ask.launch(android.Manifest.permission.CAMERA)
    }
    val shown = preview
    if (shown == null && problem.isEmpty()) return
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Foto") },
        text = {
            Column {
                if (problem.isNotEmpty()) Text(problem, color = MaterialTheme.colorScheme.error)
                shown?.let {
                    androidx.compose.foundation.Image(it.asImageBitmap(), contentDescription = "Hasil foto", modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp))
                }
            }
        },
        confirmButton = {
            if (shown != null) Button(onClick = {
                val n = repo.createPhotoNote(context, file)
                if (n != null) onDone(n) else problem = "Catatan belum bisa dibuat. Coba lagi."
            }) { Text("Buat catatan") }
        },
        dismissButton = { TextButton(onClick = { file.delete(); onDismiss() }) { Text("Buang") } },
    )
}
