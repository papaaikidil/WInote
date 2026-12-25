package id.hananote.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import id.hananote.data.CardLayout
import id.hananote.data.CardLook
import id.hananote.data.CardShape
import id.hananote.data.FrameShape
import id.hananote.voice.VoiceRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/** Warna kartu siap pilih (0 = bawaan: putih, kuning untuk kertas tempel). */
private val CardColors = listOf(
    0,
    0xFFFFF8EC.toInt(),
    0xFFFFF1A8.toInt(),
    0xFFE3F4E1.toInt(),
    0xFFDDEBFA.toInt(),
    0xFFFBE1E6.toInt(),
    0xFFEDE3FA.toInt(),
    0xFF27324A.toInt(),
    0xFF1D1F24.toInt(),
)

/** Seberapa tertutup gambar latar oleh warna kartu. */
private val BgFades = listOf("Gambar jelas" to 0.2f, "Sedang" to 0.55f, "Samar" to 0.82f)

private fun timeText(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

/**
 * Jendela kartu penjelasan ide mind map yang dipilih: teks; gambar, GIF bergerak, atau video; suara (rekam atau
 * pilih berkas); bingkai media seperti bingkai di catatan; bentuk, warna, dan gambar latar kartu. Pratinjau kartu
 * ikut berubah.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MapNoteDialog(c: EditorController) {
    val ctx = LocalContext.current
    val node = remember { c.mapNoteNode() }
    if (node == null) {
        LaunchedEffect(Unit) { c.closeMapNote() }
        return
    }
    val dir = remember { c.noteImageDir() }
    var note by remember { mutableStateOf(node.note) }
    var image by remember { mutableStateOf(node.image) }
    var look by remember { mutableStateOf(node.look) }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var colorPick by remember { mutableStateOf(false) }
    var textPick by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    fun result(name: String?, msg: String?, apply: (String) -> Unit) {
        busy = null
        error = msg
        if (name != null) apply(name)
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            busy = "Menyiapkan gambar…"
            c.importCardImage(ctx, uri) { name, msg -> result(name, msg) { image = it; look = look.copy(video = "") } }
        }
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            busy = "Menyalin video…"
            c.importCardVideo(ctx, uri) { name, msg -> result(name, msg) { look = look.copy(video = it); image = "" } }
        }
    }
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busy = "Menyalin suara…"
            c.importCardAudio(ctx, uri) { name, msg -> result(name, msg) { look = look.copy(audio = it) } }
        }
    }
    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            busy = "Menyiapkan gambar latar…"
            c.importBackground(ctx, uri) { name -> busy = null; look = look.copy(bg = name) }
        }
    }

    // Foto langsung dari kamera.
    var shot by remember { mutableStateOf<File?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = shot
        shot = null
        if (f != null && ok) {
            busy = "Menyiapkan foto…"
            c.importCardImage(ctx, androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)) { name, msg -> f.delete(); result(name, msg) { image = it; look = look.copy(video = "") } }
        } else f?.delete()
    }
    fun launchCamera() {
        val f = File(File(ctx.cacheDir, "foto").apply { mkdirs() }, "kartu-${System.currentTimeMillis()}.jpg")
        shot = f
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        if (runCatching { takePhoto.launch(uri) }.isFailure) { shot = null; error = "Aplikasi kamera tidak ditemukan." }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) launchCamera() else error = "Izin kamera belum diberikan."
    }

    // Rekam suara langsung di kartu.
    var recorder by remember { mutableStateOf<VoiceRecorder?>(null) }
    var recordFile by remember { mutableStateOf<File?>(null) }
    var recordMs by remember { mutableLongStateOf(0L) }
    fun startRecording() {
        val f = c.newCardRecording()
        val r = VoiceRecorder(ctx.applicationContext)
        runCatching { r.start(f) }.onSuccess {
            recorder = r
            recordFile = f
            recordMs = 0L
            error = null
        }.onFailure {
            f.delete()
            error = "Mikrofon tidak bisa dipakai. Tutup aplikasi lain yang sedang merekam, lalu coba lagi."
        }
    }
    fun stopRecording(keep: Boolean) {
        val r = recorder ?: return
        val f = recordFile
        recorder = null
        recordFile = null
        val ms = if (keep) r.stop() else { r.cancel(); -1L }
        if (f != null) {
            if (ms > 0) look = look.copy(audio = f.name) else {
                f.delete()
                if (keep) error = "Rekaman terlalu pendek, jadi tidak disimpan."
            }
        }
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startRecording() else error = "Izin mikrofon belum diberikan."
    }
    LaunchedEffect(recorder) {
        val r = recorder ?: return@LaunchedEffect
        while (recorder === r) {
            recordMs = r.elapsedMs()
            delay(200)
        }
    }

    // Dengarkan suara kartu.
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    fun stopListening() {
        player?.let { p -> runCatching { p.stop() }; runCatching { p.release() } }
        player = null
    }
    fun listen() {
        stopListening()
        val f = File(dir, look.audio)
        if (!f.exists()) return
        val p = MediaPlayer()
        runCatching {
            p.setDataSource(f.path)
            p.setOnCompletionListener { if (player === it) stopListening() }
            p.prepare()
            p.start()
            player = p
        }.onFailure { runCatching { p.release() }; error = "Suara tidak bisa diputar." }
    }
    DisposableEffect(Unit) {
        onDispose {
            stopListening()
            recorder?.cancel()
            recordFile?.delete()
        }
    }
    val audioMs = remember(look.audio) { if (look.audio.isEmpty()) 0L else CardFiles.durationMs(File(dir, look.audio)) }
    val videoMs = remember(look.video) { if (look.video.isEmpty()) 0L else CardFiles.durationMs(File(dir, look.video)) }

    // Pratinjau kartu.
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(note, image, look) {
        preview = withContext(Dispatchers.Default) {
            runCatching { MindCard(node.withNote(note.trim(), image, look), dir).render(2f).asImageBitmap() }.getOrNull()
        }
    }

    val hasVisual = image.isNotEmpty() || look.video.isNotEmpty()
    AlertDialog(
        onDismissRequest = { c.closeMapNote() },
        title = { Text("Kartu penjelasan") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(
                    "Muncul saat mind map dipresentasikan dan kamera masuk ke ide ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                preview?.let { p ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF6F3EC))
                            .padding(6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            p,
                            contentDescription = "Pratinjau kartu",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.heightIn(max = 300.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Penjelasan") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                busy?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.primary)
                }
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.error)
                }

                Section("Gambar, GIF, atau video")
                Text(
                    when {
                        look.video.isNotEmpty() -> "Video ${timeText(videoMs)} · diputar berulang tanpa suara; ketuk ikon suara di kartu untuk bersuara."
                        image.isNotEmpty() && CardFiles.isGif(image) -> "GIF · bergerak saat presentasi."
                        image.isNotEmpty() -> "Gambar."
                        else -> "Belum ada. GIF tetap bergerak saat presentasi."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (image.isEmpty()) "+ Gambar/GIF" else "Ganti gambar")
                    }
                    TextButton(onClick = {
                        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) launchCamera()
                        else cameraPermission.launch(Manifest.permission.CAMERA)
                    }) { Text("+ Kamera") }
                    TextButton(onClick = { pickVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }) {
                        Text(if (look.video.isEmpty()) "+ Video" else "Ganti video")
                    }
                    if (hasVisual) {
                        TextButton(onClick = { image = ""; look = look.copy(video = "") }) {
                            Text(if (look.video.isNotEmpty()) "Hapus video" else "Hapus gambar", color = scheme.error)
                        }
                    }
                }

                if (hasVisual) {
                    Section("Model kartu foto")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        CardLayout.entries.forEach { l ->
                            FilterChip(
                                selected = look.cardLayout == l,
                                onClick = { look = look.copy(layout = if (l == CardLayout.PLAIN) "" else l.name) },
                                label = { Text(l.label) },
                            )
                        }
                    }
                    run {
                        Text("Geser foto (terasa bila ada bagian foto yang terpotong)", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        Text("Geser foto ke samping", style = MaterialTheme.typography.labelLarge)
                        androidx.compose.material3.Slider(value = look.focusX, onValueChange = { look = look.copy(focusX = it) })
                        Text("Geser foto naik-turun", style = MaterialTheme.typography.labelLarge)
                        androidx.compose.material3.Slider(value = look.focusY, onValueChange = { look = look.copy(focusY = it) })
                    }
                }

                if (hasVisual) {
                    val plain = look.cardLayout == CardLayout.PLAIN
                    Section("Bingkai")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Model foto punya bentuk bawaan sendiri (mis. bulat), jadi "Bawaan" terpisah dari "Kotak".
                        if (!plain) FilterChip(selected = look.frame.isEmpty(), onClick = { look = look.copy(frame = "", feather = 0f) }, label = { Text("Bawaan") })
                        FrameShape.entries.filter { it != FrameShape.CUSTOM }.forEach { s ->
                            val selected = (plain && look.frame.isEmpty() && s == FrameShape.RECT) || look.frame == s.name
                            FrameTile(s.label, s, if (s.decorated) 0f else look.feather, selected = selected) {
                                look = look.copy(frame = if (s == FrameShape.RECT && plain) "" else s.name, feather = if (s.decorated) 0f else look.feather)
                            }
                        }
                    }
                    val f = look.frameShape
                    if (f == null || !f.decorated) {
                        Spacer(Modifier.height(6.dp))
                        Text("Tepi pudar", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val on = featherLevelOf(look.feather)
                            FEATHER_LEVELS.forEachIndexed { k, (label, v) ->
                                FilterChip(
                                    selected = k == on,
                                    onClick = { look = look.copy(feather = v, frame = if (look.frame.isEmpty() && v > 0f) FrameShape.RECT.name else look.frame) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }

                Section("Suara")
                val rec = recorder
                when {
                    rec != null -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFE53935)))
                            Spacer(Modifier.width(8.dp))
                            Text("Merekam ${timeText(recordMs)}", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { stopRecording(keep = false) }) { Text("Batal") }
                            OutlinedButton(onClick = { stopRecording(keep = true) }) { Text("Selesai") }
                        }
                    }
                    look.audio.isNotEmpty() -> {
                        Text(
                            "Suara ${timeText(audioMs)} · diputar sekali saat kartu muncul; ketuk ikon suara di kartu untuk mengulang.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { if (player != null) stopListening() else listen() }) {
                                Text(if (player != null) "Hentikan" else "Dengarkan")
                            }
                            TextButton(onClick = {
                                stopListening()
                                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRecording()
                                else mic.launch(Manifest.permission.RECORD_AUDIO)
                            }) { Text("Rekam ulang") }
                            TextButton(onClick = { stopListening(); pickAudio.launch("audio/*") }) { Text("Ganti berkas") }
                            TextButton(onClick = { stopListening(); look = look.copy(audio = "") }) { Text("Hapus suara", color = scheme.error) }
                        }
                    }
                    else -> {
                        Text(
                            "Misalnya penjelasan lisan Mas sendiri, diputar saat kamera masuk ke ide ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = {
                                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRecording()
                                else mic.launch(Manifest.permission.RECORD_AUDIO)
                            }) { Text("● Rekam suara") }
                            TextButton(onClick = { pickAudio.launch("audio/*") }) { Text("+ Berkas suara") }
                        }
                    }
                }

                Section("Bentuk kartu")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CardShape.entries.forEach { s ->
                        FilterChip(
                            selected = look.cardShape == s,
                            onClick = { look = look.copy(shape = if (s == CardShape.ROUNDED) "" else s.name) },
                            label = { Text(s.label) },
                        )
                    }
                }

                if (look.cardShape == CardShape.NONE) {
                    Text(
                        "Tanpa kartu: hanya gambar dan penjelasan. Judul, warna, dan gambar latar kartu tidak ditampilkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }

                Section("Lebar kartu")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Ramping" to 270f, "Sedang" to 0f, "Lebar" to 420f).forEach { (label, w) ->
                        FilterChip(selected = look.wide == w, onClick = { look = look.copy(wide = w) }, label = { Text(label) })
                    }
                }

                Section("Warna kartu")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardColors.forEach { col ->
                        val shown = if (col == 0) (if (look.cardShape == CardShape.STICKY) 0xFFFFF1A8.toInt() else 0xFFFFFFFF.toInt()) else col
                        val on = look.color == col
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(shown))
                                .border(if (on) 3.dp else 1.dp, if (on) scheme.primary else scheme.outlineVariant, CircleShape)
                                .clickable { look = look.copy(color = col) }
                                .semantics { contentDescription = if (col == 0) "Warna bawaan" else "Warna kartu" },
                        )
                    }
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(1.dp, scheme.outline, CircleShape)
                            .clickable { colorPick = true }
                            .semantics { contentDescription = "Warna lain" },
                        contentAlignment = Alignment.Center,
                    ) { Text("+", style = MaterialTheme.typography.titleMedium) }
                }

                Section("Warna teks")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val presets = listOf(0, 0xFFFFFFFF, 0xFF1F232B, 0xFFD32F2F, 0xFFE65100, 0xFFFFD54F, 0xFF2E7D32, 0xFF1565C0, 0xFF7B1FA2).map { it.toInt() }
                    val custom = look.textColor != 0 && look.textColor !in presets
                    (if (custom) presets + look.textColor else presets).forEach { col ->
                        val on = look.textColor == col
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (col == 0) scheme.surfaceVariant else Color(col))
                                .border(if (on) 3.dp else 1.dp, if (on) scheme.primary else scheme.outlineVariant, CircleShape)
                                .clickable { look = look.copy(textColor = col) }
                                .semantics { contentDescription = if (col == 0) "Warna teks otomatis" else "Warna teks" },
                            contentAlignment = Alignment.Center,
                        ) { if (col == 0) Text("A", style = MaterialTheme.typography.titleMedium) }
                    }
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                            .border(1.dp, scheme.outline, CircleShape)
                            .clickable { textPick = true }
                            .semantics { contentDescription = "Palet warna teks" },
                    )
                }

                Section("Perataan teks")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Otomatis" to "", "Kiri" to "LEFT", "Tengah" to "CENTER", "Kanan" to "RIGHT", "Kanan-kiri" to "JUSTIFY").forEach { (label, v) ->
                        FilterChip(selected = look.align == v, onClick = { look = look.copy(align = v) }, label = { Text(label) })
                    }
                }

                Section("Font judul")
                MindFontPicker(c, look.titleFont) { look = look.copy(titleFont = it) }
                Section("Font isi")
                MindFontPicker(c, look.bodyFont) { look = look.copy(bodyFont = it) }

                Section("Gambar latar kartu")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { pickBg.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (look.bg.isEmpty()) "+ Gambar latar" else "Ganti latar")
                    }
                    if (look.bg.isNotEmpty()) TextButton(onClick = { look = look.copy(bg = "") }) { Text("Hapus latar", color = scheme.error) }
                }
                if (look.bg.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BgFades.forEach { (label, v) ->
                            FilterChip(
                                selected = kotlin.math.abs(look.bgFade - v) < 0.05f,
                                onClick = { look = look.copy(bgFade = v) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    stopRecording(keep = true)
                    stopListening()
                    c.setMapNote(note.trim(), image, look)
                    c.closeMapNote()
                },
                enabled = busy == null,
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = { c.closeMapNote() }) { Text("Batal") } },
    )
    if (textPick) {
        ColorPickerDialog(if (look.textColor != 0) look.textColor else 0xFF1565C0.toInt(), onDismiss = { textPick = false }, title = "Warna teks") { col ->
            textPick = false
            look = look.copy(textColor = col)
        }
    }
    if (colorPick) {
        ColorPickerDialog(if (look.color != 0) look.color else 0xFFDDEBFA.toInt(), onDismiss = { colorPick = false }) { col ->
            colorPick = false
            look = look.copy(color = col)
        }
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(14.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    Spacer(Modifier.height(8.dp))
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(2.dp))
}
