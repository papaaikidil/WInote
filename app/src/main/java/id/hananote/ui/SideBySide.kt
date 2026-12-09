package id.hananote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import id.hananote.data.InputMode
import id.hananote.data.Repository
import id.hananote.data.Sync
import id.hananote.data.Tool
import id.hananote.ink.InkView
import kotlin.math.roundToInt

/**
 * Dua catatan berdampingan: [main] (catatan yang sedang disunting) selalu anak pertama supaya kanvasnya tidak dibuat
 * ulang saat catatan di samping dibuka/ditutup. Layar lebar: kiri-kanan; layar tinggi: atas-bawah. Garis pembatas
 * bisa diseret (ketuk dua kali: kembali setengah-setengah).
 */
@Composable
fun SideSplit(
    c: EditorController,
    side: (@Composable (wide: Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    main: @Composable () -> Unit,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val bar = with(LocalDensity.current) { 14.dp.roundToPx() }
    val wide = size.width >= size.height
    Layout(
        modifier = modifier.onSizeChanged { size = it },
        content = {
            main()
            if (side != null) {
                SplitHandle(
                    wide = wide,
                    onDrag = { d ->
                        val total = (if (wide) size.width else size.height) - bar
                        if (total > 0) c.sideFraction = (c.sideFraction + d / total).coerceIn(0.25f, 0.75f)
                    },
                    onDone = { c.saveSideFraction() },
                    onReset = { c.sideFraction = 0.5f; c.saveSideFraction() },
                )
                side(wide)
            }
        },
    ) { ms, cons ->
        val w = cons.maxWidth
        val h = cons.maxHeight
        if (ms.size < 3) {
            val p = ms[0].measure(Constraints.fixed(w, h))
            return@Layout layout(w, h) { p.place(0, 0) }
        }
        val across = w >= h
        val total = (if (across) w else h) - bar
        val a = (total * c.sideFraction).roundToInt().coerceIn(1, total - 1)
        val b = total - a
        if (across) {
            val p0 = ms[0].measure(Constraints.fixed(a, h))
            val p1 = ms[1].measure(Constraints.fixed(bar, h))
            val p2 = ms[2].measure(Constraints.fixed(b, h))
            layout(w, h) {
                p0.place(0, 0)
                p1.place(a, 0)
                p2.place(a + bar, 0)
            }
        } else {
            val p0 = ms[0].measure(Constraints.fixed(w, a))
            val p1 = ms[1].measure(Constraints.fixed(w, bar))
            val p2 = ms[2].measure(Constraints.fixed(w, b))
            layout(w, h) {
                p0.place(0, 0)
                p1.place(0, a)
                p2.place(0, a + bar)
            }
        }
    }
}

@Composable
private fun SplitHandle(wide: Boolean, onDrag: (Float) -> Unit, onDone: () -> Unit, onReset: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .background(scheme.surfaceVariant)
            .pointerInput(wide) {
                detectDragGestures(onDragEnd = onDone, onDragCancel = onDone) { change, drag ->
                    change.consume()
                    onDrag(if (wide) drag.x else drag.y)
                }
            }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onReset() }) }
            .semantics { contentDescription = "Pembatas catatan" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(if (wide) 4.dp else 44.dp, if (wide) 44.dp else 4.dp)
                .background(scheme.outline, RoundedCornerShape(2.dp)),
        )
    }
}

/**
 * Catatan di samping: penyunting kedua yang ringan. Pena menulis memakai alat, warna, dan tebal yang sedang dipilih
 * di catatan utama; jari menggeser, memperbesar, dan membalik halaman. Bilah atas: ganti catatan, pindah halaman,
 * urungkan, kunci (hanya baca), tukar dengan catatan utama, tutup.
 */
@Composable
fun SideNotePane(
    repo: Repository,
    sideId: String,
    main: EditorController,
    wide: Boolean,
    desk: Int,
    accent: Int,
    onPick: () -> Unit,
    onSwap: (EditorController) -> Unit,
) {
    key(sideId, main.sideEpoch) {
        val sc = remember { EditorController(repo, sideId) }
        val owner = LocalLifecycleOwner.current
        DisposableEffect(owner, sc) {
            val obs = LifecycleEventObserver { _, e ->
                if (e == Lifecycle.Event.ON_STOP) { sc.flush(); sc.makeThumb(); sc.reindexChanged() }
            }
            owner.lifecycle.addObserver(obs)
            Sync.noteOpened(sideId)
            onDispose {
                owner.lifecycle.removeObserver(obs)
                sc.close()
                Sync.noteClosed(sideId)
            }
        }
        // Pesan dari catatan di samping tampil di bilah pesan catatan utama.
        val note = sc.notice
        LaunchedEffect(note) {
            if (note != null) {
                main.notice = note
                sc.notice = null
            }
        }
        val uri = LocalUriHandler.current
        val web = sc.linkToOpen
        LaunchedEffect(web) {
            if (web != null) {
                runCatching { uri.openUri(web) }.onFailure { main.notice = "Link tidak bisa dibuka." }
                sc.linkToOpen = null
            }
        }
        // Link ke catatan lain dari catatan di samping: catatan itu dibuka di samping.
        val jump = sc.noteToOpen
        LaunchedEffect(jump) {
            if (jump != null) {
                sc.noteToOpen = null
                if (jump.first == main.noteId) {
                    main.notice = "Catatan itu sedang terbuka di sebelah."
                } else {
                    if (jump.second >= 0) repo.prefs.edit().putInt("page_${jump.first}", jump.second).apply()
                    main.openSide(jump.first)
                }
            }
        }
        var locked by remember { mutableStateOf(repo.prefs.getBoolean("side_lock", false)) }
        val scheme = MaterialTheme.colorScheme
        Column(Modifier.fillMaxSize().background(scheme.surface)) {
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.height(48.dp).padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier
                            .weight(1f)
                            .clickable(onClick = onPick)
                            .semantics { contentDescription = "Ganti catatan di samping" }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            sc.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { sc.turnPage(-1) }, enabled = sc.index > 0) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Halaman sebelumnya di samping")
                    }
                    Text(
                        "${sc.index + 1}/${sc.pages.size}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.semantics { contentDescription = "Halaman ${sc.index + 1} dari ${sc.pages.size} di samping" },
                    )
                    IconButton(onClick = { sc.turnPage(1) }, enabled = sc.index < sc.pages.lastIndex) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Halaman berikutnya di samping")
                    }
                    IconButton(onClick = { sc.undo() }, enabled = sc.canUndo && !locked) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Urungkan di samping")
                    }
                    IconButton(onClick = {
                        locked = !locked
                        repo.prefs.edit().putBoolean("side_lock", locked).apply()
                        main.notice = if (locked) "Catatan di samping dikunci: hanya dibaca." else "Catatan di samping bisa ditulisi dengan pena."
                    }) {
                        Icon(
                            if (locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = if (locked) "Buka kunci catatan di samping" else "Kunci catatan di samping",
                            tint = if (locked) scheme.primary else scheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onSwap(sc) }) {
                        Icon(if (wide) Icons.Filled.SwapHoriz else Icons.Filled.SwapVert, contentDescription = "Tukar catatan")
                    }
                    IconButton(onClick = { main.closeSide() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup catatan di samping")
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                AndroidView(
                    factory = { ctx -> InkView(ctx).also { sc.attachSide(it) } },
                    modifier = Modifier.fillMaxSize(),
                    update = { v ->
                        val t = main.tool.takeIf { it != Tool.LINE && it != Tool.TAPE } ?: Tool.PEN
                        v.tool = t
                        v.inputMode = InputMode.INK
                        v.color = main.colorOf(t)
                        v.baseWidth = main.widthOf(t)
                        v.eraserWidth = main.widthOf(Tool.ERASER)
                        v.eraserMode = main.eraserMode
                        v.eraserStrength = main.eraserStrength
                        v.eraseImages = main.eraseImages
                        v.fingerDraws = false
                        v.rulerVisible = false
                        v.readOnly = locked || sc.readMode
                        v.deskColor = desk
                        v.accentColor = accent
                        v.autoShape = main.autoShape
                    },
                )
            }
        }
    }
}

/** Pilih catatan yang dibuka di samping. */
@Composable
fun SideNoteDialog(c: EditorController, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val notes = remember { c.otherNotes().sortedByDescending { it.updated } }
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buka catatan di samping") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Catatan yang dipilih tampil berdampingan dengan catatan ini, misalnya PDF kontrak di samping catatan rapat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Cari judul catatan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Cari judul catatan" },
                )
                val shown = notes.filter { query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) }
                if (shown.isEmpty()) {
                    Text("Tidak ada catatan lain.", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(shown, key = { it.id }) { n ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(if (n.id == c.sideNote) scheme.primaryContainer else scheme.surface, RoundedCornerShape(10.dp))
                                .clickable {
                                    c.openSide(n.id)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(n.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val book = c.bookTitle(n.bookId)
                            val sub = listOfNotNull(book.takeIf { it.isNotEmpty() }, "${n.pageCount} halaman").joinToString(" · ")
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            Row {
                if (c.sideNote != null) TextButton(onClick = { c.closeSide(); onDismiss() }) { Text("Tutup yang di samping") }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        },
    )
}
