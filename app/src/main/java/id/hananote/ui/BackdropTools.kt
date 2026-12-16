package id.hananote.ui

import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.draw.drawBehind
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.hananote.data.Backdrop
import id.hananote.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Gambar latar yang sudah dibaca (beberapa saja, cukup untuk rak dan buku yang sedang dibuka). */
private object BackdropCache {
    private val cache = object : android.util.LruCache<String, ImageBitmap>(3) {}
    fun peek(name: String): ImageBitmap? = if (name.isBlank()) null else cache.get(name)
    fun load(name: String, file: java.io.File?): ImageBitmap? {
        if (file == null || !file.exists()) return null
        cache.get(name)?.let { return it }
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, b)
        var sample = 1
        while (maxOf(b.outWidth, b.outHeight) / (sample * 2) >= 2048) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        return bmp.asImageBitmap().also { cache.put(name, it) }
    }
}

/**
 * Latar rak/buku di belakang isi layar. Di tema gelap warna dan gradasi diredupkan supaya tulisan terang tetap
 * terbaca; gambar diberi lapisan peredup sesuai pilihan.
 */
@Composable
internal fun BackdropLayer(repo: Repository, spec: String, modifier: Modifier = Modifier) {
    val b = remember(spec) { Backdrop.parse(spec) }
    if (b.kind == Backdrop.Kind.DEFAULT) return
    val bg = MaterialTheme.colorScheme.background.let { if (it.alpha < 0.5f) MaterialTheme.colorScheme.surface.copy(alpha = 1f) else it }
    val dark = bg.luminance() < 0.4f
    Box(modifier) {
        when (b.kind) {
            Backdrop.Kind.COLOR -> Box(Modifier.fillMaxSize().background(Color(b.color)))
            Backdrop.Kind.GRADIENT -> {
                val cs = Backdrop.GRADIENTS.getOrNull(b.gradient)?.second ?: return@Box
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(cs.map { Color(it) })))
            }
            Backdrop.Kind.IMAGE -> {
                // Foto yang baru tiba dari perangkat lain (designVersion naik) dimuat ulang.
                val dv by repo.designVersion.collectAsState()
                val img by produceState(initialValue = BackdropCache.peek(b.image), b.image, dv) {
                    value = BackdropCache.peek(b.image) ?: withContext(Dispatchers.IO) {
                        runCatching { BackdropCache.load(b.image, repo.coverFile(b.image)) }.getOrNull()
                    }
                }
                img?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
            Backdrop.Kind.FOREST -> androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                drawIntoCanvas { id.hananote.ui.theme.LiquidScene.paint(it.nativeCanvas, size.width, size.height, dark = dark, vivid = true) }
            }
            Backdrop.Kind.DEFAULT -> Unit
        }
        val dim = when (b.kind) {
            Backdrop.Kind.IMAGE -> b.dim / 100f
            Backdrop.Kind.FOREST -> 0f
            else -> if (dark) 0.62f else 0f
        }
        if (dim > 0f) Box(Modifier.fillMaxSize().background(bg.copy(alpha = dim)))
    }
}

/**
 * Pilih latar: bawaan (atau sama dengan rak), warna, gradasi, atau gambar dari galeri (diatur posisinya dulu).
 * [inheritLabel] tidak null untuk latar buku: pilihan "Sama dengan rak".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackdropPickerDialog(
    repo: Repository,
    title: String,
    current: String,
    inheritLabel: String?,
    onDismiss: () -> Unit,
    /** Latar layar menulis: ada pilihan Hutan (Liquid Glass) dan "Bawaan" berarti meja abu-abu. */
    forest: Boolean = false,
    onPick: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var spec by remember { mutableStateOf(current) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var crop by remember { mutableStateOf<Pair<String, android.graphics.Bitmap>?>(null) }
    val conf = LocalConfiguration.current
    val screenAspect = (conf.screenWidthDp.toFloat() / conf.screenHeightDp.coerceAtLeast(1)).coerceIn(0.4f, 2.5f)
    // Gambar yang dipilih tapi tidak jadi dipakai dibuang.
    fun dropImage(s: String) {
        val name = Backdrop.imageOf(s)
        if (name.isNotBlank() && name != Backdrop.imageOf(current)) repo.dropUnusedCover(name)
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            busy = true
            failed = false
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = repo.importBackdrop(ctx.applicationContext, uri) ?: return@runCatching null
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
            aspect = screenAspect,
            title = "Atur posisi latar",
            hint = "Geser gambar dan cubit (atau pakai penggeser) untuk memperbesar. Yang di dalam bingkai menjadi latar layar ini.",
            corner = 8,
            onCancel = { crop = null; repo.dropUnusedCover(raw) },
            onDone = { r ->
                crop = null
                busy = true
                scope.launch {
                    val name = withContext(Dispatchers.IO) {
                        runCatching {
                            val out = cropBitmap(bmp, r, 2560, 2560)
                            repo.saveCoverBitmap(out, "bg_").also { out.recycle() }
                        }.getOrNull()
                    }
                    repo.dropUnusedCover(raw)
                    busy = false
                    if (name != null) {
                        dropImage(spec)
                        spec = Backdrop(Backdrop.Kind.IMAGE, image = name).encode()
                    } else failed = true
                }
            },
        )
    }
    val sel = remember(spec) { Backdrop.parse(spec) }
    AlertDialog(
        onDismissRequest = { dropImage(spec); onDismiss() },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Pratinjau: latar dengan beberapa sampul contoh.
                Box(
                    Modifier.fillMaxWidth().aspectRatio(screenAspect.coerceIn(0.9f, 1.8f)).clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 1f))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                ) {
                    val shown = if (sel.kind == Backdrop.Kind.DEFAULT && inheritLabel != null) repo.shelfBackdrop.value else spec
                    BackdropLayer(repo, shown, Modifier.fillMaxSize())
                    Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(0xFF6E3A5E, 0xFF2F6FD8, 0xFF2E9E6B).forEach { c ->
                            Box(Modifier.size(width = 38.dp, height = 50.dp).clip(RoundedCornerShape(3.dp, 7.dp, 7.dp, 3.dp)).background(Color(c.toInt())))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { runCatching { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } },
                        enabled = !busy,
                    ) { Text(if (sel.kind == Backdrop.Kind.IMAGE) "Ganti gambar…" else "Gambar dari galeri…") }
                    if (busy) {
                        Spacer(Modifier.width(12.dp))
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
                if (failed) {
                    Text("Gambar itu tidak bisa dibuka. Coba gambar lain.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (sel.kind == Backdrop.Kind.IMAGE) {
                    Text("Redupkan gambar supaya tulisan terbaca: ${sel.dim}%", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = sel.dim.toFloat(),
                        onValueChange = { spec = sel.copy(dim = it.toInt()).encode() },
                        valueRange = 0f..Backdrop.MAX_DIM.toFloat(),
                    )
                }
                Text("Pilihan siap pakai", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Swatch(inheritLabel ?: "Bawaan", sel.kind == Backdrop.Kind.DEFAULT, Modifier.background(if (forest) Color(0xFFE4E5EA) else MaterialTheme.colorScheme.surfaceVariant)) {
                        dropImage(spec); spec = ""
                    }
                    if (forest) Swatch("Hutan", sel.kind == Backdrop.Kind.FOREST, Modifier.drawBehind {
                        drawIntoCanvas { id.hananote.ui.theme.LiquidScene.paint(it.nativeCanvas, size.width, size.height, dark = false, vivid = true) }
                    }) {
                        dropImage(spec); spec = Backdrop(Backdrop.Kind.FOREST).encode()
                    }
                    Backdrop.GRADIENTS.forEachIndexed { i, (name, cs) ->
                        Swatch(name, sel.kind == Backdrop.Kind.GRADIENT && sel.gradient == i, Modifier.background(Brush.linearGradient(cs.map { Color(it) }))) {
                            dropImage(spec); spec = Backdrop(Backdrop.Kind.GRADIENT, gradient = i).encode()
                        }
                    }
                    Backdrop.COLORS.forEach { c ->
                        Swatch("", sel.kind == Backdrop.Kind.COLOR && sel.color == c, Modifier.background(Color(c))) {
                            dropImage(spec); spec = Backdrop(Backdrop.Kind.COLOR, color = c).encode()
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(spec) }, enabled = !busy) { Text("Pakai") } },
        dismissButton = { TextButton(onClick = { dropImage(spec); onDismiss() }) { Text("Batal") } },
    )
}

@Composable
private fun Swatch(label: String, selected: Boolean, fill: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(64.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
    ) {
        Box(
            Modifier.size(width = 56.dp, height = 40.dp).clip(shape).then(fill)
                .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape),
        )
        if (label.isNotEmpty()) {
            Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

