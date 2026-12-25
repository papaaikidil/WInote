package id.hananote.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.hananote.data.Scene
import kotlin.math.max
import kotlin.math.min

/**
 * Mode Susun presentasi kanvas: halaman yang sama ditampilkan utuh, lalu ditandai dengan kotak bernomor.
 * Kamera mengunjungi kotak menurut nomornya. Animasi tiap benda diatur dengan alat Animasi seperti biasa.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SceneEditor(c: EditorController) {
    val context = LocalContext.current
    val page = c.page
    val scheme = MaterialTheme.colorScheme
    val preview = remember(page.id, page.width, page.height) { c.pagePreview(1600)?.asImageBitmap() }
    var scenes by remember(page.id) { mutableStateOf(page.scenes) }
    var selected by remember(page.id) { mutableStateOf(if (page.scenes.isEmpty()) -1 else 0) }
    var skip by remember(page.id) { mutableStateOf(page.skip) }
    var cut by remember(page.id) { mutableStateOf(page.cut) }
    var lookTab by remember { mutableStateOf(false) }
    var look by remember { mutableStateOf(SlideLook.load(context)) }
    fun changeLook(value: SlideLook) {
        look = value
        value.save(context.applicationContext)
    }
    fun save() = c.setPagePresentation(scenes, skip, cut)
    fun close() {
        save()
        c.scenesOpen = false
    }
    fun swap(to: Int) {
        if (selected !in scenes.indices || to !in scenes.indices) return
        val list = scenes.toMutableList()
        list.add(to, list.removeAt(selected))
        scenes = list
        selected = to
    }
    // Jendela penuh yang mengurus sendiri tepi layar, supaya tombol paling bawah tidak terpotong.
    Dialog(onDismissRequest = { close() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = scheme.surface.copy(alpha = 1f)) {
            val preview0: @Composable (Modifier) -> Unit = { modifier ->
                BoxWithConstraints(modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                    val density = LocalDensity.current
                    val maxW = with(density) { maxWidth.toPx() }
                    val maxH = with(density) { maxHeight.toPx() }
                    val s = min(maxW / page.width, maxH / page.height)
                    val w = with(density) { (page.width * s).toDp() }
                    val h = with(density) { (page.height * s).toDp() }
                    Box(Modifier.size(w, h)) {
                        if (preview != null) Image(preview, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                        else Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White))
                        val latest by rememberUpdatedState(scenes)
                        val handle = with(density) { 28.dp.toPx() }
                        fun hit(at: Offset): Int {
                            val x = at.x / s
                            val y = at.y / s
                            if (selected in latest.indices) {
                                val b = latest[selected]
                                if (kotlin.math.abs(at.x - b.r * s) < handle && kotlin.math.abs(at.y - b.b * s) < handle) return selected
                            }
                            // Kotak terkecil yang memuat titik ini, supaya kotak di dalam kotak tetap bisa dipilih.
                            return latest.indices.filter { val b = latest[it]; x >= b.l && x <= b.r && y >= b.t && y <= b.b }
                                .minByOrNull { val b = latest[it]; (b.r - b.l) * (b.b - b.t) } ?: -1
                        }
                        val primary = scheme.primary
                        val onPrimary = scheme.onPrimary.toArgb()
                        androidx.compose.foundation.Canvas(
                            Modifier
                                .fillMaxSize()
                                .semantics { contentDescription = "Halaman kanvas" }
                                .pointerInput(page.id, s) { detectTapGestures { selected = hit(it) } }
                                .pointerInput(page.id, s) {
                                    var resize = false
                                    detectDragGestures(
                                        onDragStart = { at ->
                                            selected = hit(at)
                                            val b = latest.getOrNull(selected)
                                            resize = b != null && kotlin.math.abs(at.x - b.r * s) < handle && kotlin.math.abs(at.y - b.b * s) < handle
                                        },
                                    ) { change, drag ->
                                        val i = selected
                                        val b = latest.getOrNull(i) ?: return@detectDragGestures
                                        change.consume()
                                        val dx = drag.x / s
                                        val dy = drag.y / s
                                        val next = if (resize) {
                                            Scene(b.l, b.t, (b.r + dx).coerceIn(b.l + 40f, max(b.l + 40f, page.width)), (b.b + dy).coerceIn(b.t + 30f, max(b.t + 30f, page.height)))
                                        } else {
                                            val mx = dx.coerceIn(min(0f, -b.l), max(0f, page.width - b.r))
                                            val my = dy.coerceIn(min(0f, -b.t), max(0f, page.height - b.b))
                                            Scene(b.l + mx, b.t + my, b.r + mx, b.b + my)
                                        }
                                        scenes = latest.toMutableList().also { it[i] = next }
                                    }
                                },
                        ) {
                            val dash = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))
                            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                color = onPrimary
                                textSize = 14.dp.toPx()
                                textAlign = android.graphics.Paint.Align.CENTER
                                isFakeBoldText = true
                            }
                            scenes.forEachIndexed { i, b ->
                                val on = i == selected
                                val top = Offset(b.l * s, b.t * s)
                                val box = Size((b.r - b.l) * s, (b.b - b.t) * s)
                                if (on) drawRect(primary.copy(alpha = 0.10f), top, box)
                                drawRect(primary, top, box, style = Stroke(if (on) 3.dp.toPx() else 2.dp.toPx(), pathEffect = if (on) null else dash))
                                val badge = Offset(top.x + 14.dp.toPx(), top.y + 14.dp.toPx())
                                drawCircle(primary, 12.dp.toPx(), badge)
                                drawContext.canvas.nativeCanvas.drawText("${i + 1}", badge.x, badge.y + 5.dp.toPx(), paint)
                                if (on) drawCircle(primary, 9.dp.toPx(), Offset(b.r * s, b.b * s))
                            }
                        }
                    }
                }
            }
            val boxControls: @Composable () -> Unit = {
                Text(
                    if (scenes.isEmpty()) "Ketuk “+ Kotak” untuk menandai bagian yang mau dikunjungi kamera."
                    else "Geser kotak untuk memindahkan, tarik bulatan di sudut untuk mengubah ukurannya.",
                    Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    scenes.indices.forEach { i ->
                        FilterChip(selected = i == selected, onClick = { selected = i }, label = { Text("Adegan ${i + 1}") })
                    }
                    Button(onClick = {
                        val bw = page.width * 0.36f
                        val bh = bw * 9f / 16f
                        val step = (scenes.size % 6) * page.width * 0.04f
                        val l = (page.width * 0.08f + step).coerceAtMost(max(0f, page.width - bw))
                        val t = (page.height * 0.08f + step).coerceAtMost(max(0f, page.height - bh))
                        scenes = scenes + Scene(l, t, l + bw, t + min(bh, page.height))
                        selected = scenes.lastIndex
                    }) { Text("+ Kotak") }
                }
                FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    if (selected in scenes.indices) {
                        TextButton(onClick = { swap(selected - 1) }, enabled = selected > 0) { Text("← Lebih awal") }
                        TextButton(onClick = { swap(selected + 1) }, enabled = selected < scenes.lastIndex) { Text("Lebih akhir →") }
                        TextButton(onClick = {
                            scenes = scenes.filterIndexed { i, _ -> i != selected }
                            selected = min(selected, scenes.lastIndex)
                        }) { Text("Hapus kotak", color = scheme.error) }
                    }
                    TextButton(onClick = { save(); c.addCanvasPage() }) { Text("+ Halaman kanvas") }
                }
                listOf("Ikut presentasi", "Kamera terbang").forEachIndexed { i, label ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = if (i == 0) !skip else !cut, onCheckedChange = { if (i == 0) skip = !it else cut = !it })
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            val controls: @Composable () -> Unit = {
                Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = !lookTab, onClick = { lookTab = false }, label = { Text("Kotak") })
                    FilterChip(selected = lookTab, onClick = { lookTab = true }, label = { Text("Sorotan dan gerak") })
                }
                if (lookTab) {
                    if (scenes.size > 1) FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        scenes.indices.forEach { i ->
                            FilterChip(selected = i == selected, onClick = { selected = i }, label = { Text("${i + 1}") })
                        }
                    }
                    SlideLookControls(look, ::changeLook)
                } else boxControls()
            }
            val shown: @Composable (Modifier) -> Unit = { modifier ->
                if (lookTab && scenes.isNotEmpty()) SlideLookSample(preview, page.width, page.height, scenes[selected.coerceIn(scenes.indices)], look, modifier)
                else preview0(modifier)
            }
            Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Susun presentasi · halaman ${c.index + 1}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Button(onClick = { close(); c.startSlideShow(context) }) { Text("Tampilkan") }
                    TextButton(onClick = { close() }) { Text("Selesai") }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    // Layar mendatar: pengaturan di samping. Layar tegak: di bawah halaman. Keduanya bisa digulir.
                    val tall = maxHeight
                    if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
                        shown(Modifier.weight(1f).fillMaxHeight())
                        Column(Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState())) { controls() }
                    } else Column(Modifier.fillMaxSize()) {
                        shown(Modifier.weight(1f).fillMaxWidth())
                        Column(Modifier.fillMaxWidth().heightIn(max = tall * 0.45f).verticalScroll(rememberScrollState())) { controls() }
                    }
                }
            }
        }
    }
}
