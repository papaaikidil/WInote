package id.hananote.ui

import androidx.compose.foundation.background
import id.hananote.ui.theme.LocalGlass
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.Icons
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.hananote.data.EditorGlass
import id.hananote.data.Repository
import id.hananote.ui.theme.GlassSurface
import id.hananote.ui.theme.LIQUID_TINTS
import id.hananote.ui.theme.liquidTintColor
import id.hananote.ui.theme.liquidTintLabel
import id.hananote.ui.theme.readableTint
import kotlin.math.roundToInt

/**
 * Panel "Tampilan layar menulis" (titik tiga di layar menulis): semua tampilan layar menulis di satu tempat, yaitu
 * latar layar menulis, bentuk kertas, gaya kaca, warna tulisan dan ikon bilah, dan tanda tombol aktif.
 */
@Composable
internal fun EditorLookPanel(repo: Repository, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val eg by repo.editorGlass.collectAsState()
    val colors by repo.textColors.collectAsState()
    val lq = LocalGlass.current.liquid
    var writePicker by remember { mutableStateOf(false) }
    if (writePicker) {
        val cur by repo.writeBackdrop.collectAsState()
        BackdropPickerDialog(repo, "Latar layar menulis", cur, inheritLabel = null, onDismiss = { writePicker = false }, forest = true) { spec ->
            val old = cur
            repo.setWriteBackdrop(spec)
            id.hananote.data.Backdrop.imageOf(old).takeIf { it.isNotBlank() && it != id.hananote.data.Backdrop.imageOf(spec) }
                ?.let { repo.dropUnusedCover(it) }
            writePicker = false
        }
    }
    LevelPanel("Tampilan layar menulis", onClose, modifier) { pick, setPick, ink, soft ->
        Text(
            "Khusus layar menulis dan Mode baca, terpisah dari beranda dan daftar catatan.",
            style = MaterialTheme.typography.bodySmall, color = soft,
        )
        PanelHeading("Latar layar menulis", ink)
        PanelButton(Icons.Filled.Wallpaper, "Ganti latar layar menulis…") { writePicker = true }
        PaperShapeOptions(repo, onWriteBackdrop = null)
        if (lq) {
            GlassSection(
                eg, { repo.setEditorGlass(it) }, pick, setPick, ink, soft,
                what = "tombol bulat, pil Sisipkan sampai AI, wadah tombol, pil halaman, urungkan/ulangi, +, bilah kuas, bilah Mode baca, dan menu",
            )
            ColorChoice(
                "Tulisan & ikon bilah",
                "Judul catatan, nomor halaman, ikon tombol, dan tulisan di bilah. \"A\" = otomatis (putih di kaca gelap, gelap di kaca terang).",
                colors["warna_bilah_editor"] ?: 0, ink, soft,
                picking = pick == "warna_bilah_editor",
                onTogglePick = { setPick(if (pick == "warna_bilah_editor") null else "warna_bilah_editor") },
            ) { setPick(null); repo.setTextColor("warna_bilah_editor", it) }
            ColorChoice(
                "Tanda tombol aktif",
                "Latar tombol fitur yang menyala, ikon Mode baca atau Cari yang aktif, tombol \"Sunting\", dan lencana. \"A\" = otomatis.",
                colors["warna_aktif_editor"] ?: 0, ink, soft,
                picking = pick == "warna_aktif_editor",
                onTogglePick = { setPick(if (pick == "warna_aktif_editor") null else "warna_aktif_editor") },
            ) { setPick(null); repo.setTextColor("warna_aktif_editor", it) }
        }
    }
}

/**
 * Panel "Tampilan daftar catatan" (titik tiga di dalam buku): latar isi buku, foto kepala buku, gaya tulisan di dalam
 * buku, label judul catatan, dan gaya kaca daftar catatan (untuk semua buku).
 */
@Composable
internal fun BookLookPanel(
    repo: Repository,
    onClose: () -> Unit,
    onBackdrop: () -> Unit,
    onPickHead: () -> Unit,
    onAdjustHead: (() -> Unit)?,
    onResetHead: (() -> Unit)?,
    onEditText: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by repo.bookGlass.collectAsState()
    val labels by repo.bookLabels.collectAsState()
    val lq = LocalGlass.current.liquid
    LevelPanel("Tampilan daftar catatan", onClose, modifier) { pick, setPick, ink, soft ->
        Text(
            "Untuk daftar catatan di dalam buku, terpisah dari beranda dan layar menulis. Latar dan foto kepala milik buku ini; " +
                "tulisan dan kaca berlaku untuk semua buku.",
            style = MaterialTheme.typography.bodySmall, color = soft,
        )
        PanelHeading("Latar isi buku", ink)
        PanelButton(Icons.Filled.Wallpaper, "Ganti latar isi buku…", onBackdrop)
        PanelHeading("Foto kepala buku", ink)
        PanelButton(Icons.Filled.AddPhotoAlternate, "Ganti foto kepala…", onPickHead)
        onAdjustHead?.let { PanelButton(Icons.Filled.Crop, "Atur posisi foto kepala", it) }
        onResetHead?.let { PanelButton(Icons.Filled.Restore, "Foto kepala bawaan", it) }
        val headLen by repo.bookHeadLength.collectAsState()
        HeadLengthSlider(headLen, ink, soft) { repo.setBookHeadLength(it) }
        PanelHeading("Tulisan", ink)
        PanelButton(Icons.Filled.FormatColorText, "Gaya tulisan daftar catatan (warna, huruf, ukuran)…", onEditText)
        ReadBarSection(repo, pick, setPick, ink, soft)
        if (lq) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Label judul berlatar kaca") { repo.setBookLabels(!labels) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Label judul berlatar kaca", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink)
                    Text(
                        "Judul dan tanggal di bawah sampul catatan diberi label kaca supaya terbaca di atas foto latar.",
                        style = MaterialTheme.typography.bodySmall, color = soft,
                    )
                }
                Spacer(Modifier.width(10.dp))
                androidx.compose.material3.Switch(checked = labels, onCheckedChange = { repo.setBookLabels(it) })
            }
            GlassSection(
                bg, { repo.setBookGlass(it) }, pick, setPick, ink, soft,
                what = "tombol bulat di atas, label jumlah catatan, label judul catatan, menu, dan jendela",
            )
        }
    }
}

/** Tampilan bar kemajuan pada catatan yang ditandai buku bacaan: pratinjau, gradasi, dan kacanya. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadBarSection(repo: Repository, pick: String?, setPick: (String?) -> Unit, ink: Color, soft: Color) {
    val colors by repo.textColors.collectAsState()
    val clear by repo.readBarClear.collectAsState()
    val shine by repo.readBarShine.collectAsState()
    val start = colors["warna_bar_awal"] ?: 0
    val end = colors["warna_bar_akhir"] ?: 0
    PanelHeading("Bar kemajuan baca", ink)
    ReadBar(
        0.72f, true,
        Color(if (start != 0) start else READ_BAR_START), Color(if (end != 0) end else READ_BAR_END),
        clear, shine,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((name, a, z) in READ_BAR_PRESETS) {
            Box(
                Modifier
                    .size(width = 64.dp, height = 30.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(a), Color(z))))
                    .clickable(onClickLabel = "Gradasi $name") {
                        setPick(null)
                        repo.setTextColor("warna_bar_awal", a)
                        repo.setTextColor("warna_bar_akhir", z)
                    }
                    .semantics { contentDescription = "Gradasi $name" },
            )
        }
    }
    for ((key, title, help) in listOf(
        Triple("warna_bar_awal", "Warna awal bar", "Ujung kiri gradasi. \"A\" = bawaan."),
        Triple("warna_bar_akhir", "Warna akhir bar", "Ujung kanan gradasi. \"A\" = bawaan."),
        Triple("warna_ket_baca", "Warna tulisan halaman", "Tulisan \"hal. 8/20\" di bawah bar. \"A\" = warna tema."),
    )) {
        ColorChoice(
            title, help, colors[key] ?: 0, ink, soft,
            picking = pick == key,
            onTogglePick = { setPick(if (pick == key) null else key) },
        ) { setPick(null); repo.setTextColor(key, it) }
    }
    PanelSlider("Transparansi kaca bar", "$clear%", clear.toFloat(), 0f..100f, ink, soft) { v ->
        repo.setReadBarGlass((v / 5f).roundToInt() * 5, shine)
    }
    PanelSlider("Kilap kaca bar", "$shine%", shine.toFloat(), 0f..100f, ink, soft) { v ->
        repo.setReadBarGlass(clear, (v / 5f).roundToInt() * 5)
    }
}

@Composable
private fun PanelHeading(text: String, ink: Color) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun PanelButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    // Tulisan tombol mengikuti warna tulisan panel (putih di kaca gelap) supaya kontrasnya kuat.
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        androidx.compose.material3.Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text("  $label")
    }
}

/**
 * Kerangka panel tampilan satu tingkat (layar menulis atau daftar catatan), di bawah layar supaya tombol dan bilah
 * di atasnya langsung terlihat berubah. Judul dan "Selesai" tetap di atas walau isinya digulir.
 */
@Composable
private fun LevelPanel(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier,
    content: @Composable (pick: String?, setPick: (String?) -> Unit, ink: Color, soft: Color) -> Unit,
) {
    // Bagian yang sedang membuka palet warna sendiri ("kaca" atau kunci warna).
    var pick by remember { mutableStateOf<String?>(null) }
    GlassSurface(
        modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp),
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 8.dp,
    ) {
        val ink = MaterialTheme.colorScheme.onSurface
        val soft = MaterialTheme.colorScheme.onSurfaceVariant
        Column {
            Row(Modifier.padding(start = 18.dp, end = 10.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ink, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Selesai", color = ink, fontWeight = FontWeight.SemiBold) }
            }
            Column(
                Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                content(pick, { pick = it }, ink, soft)
            }
        }
    }
}

/** Gaya kaca satu tingkat: warna badan kaca, transparansi, blur, kilau, dan pembiasan. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlassSection(
    g: EditorGlass,
    set: (EditorGlass) -> Unit,
    pick: String?,
    setPick: (String?) -> Unit,
    ink: Color,
    soft: Color,
    what: String,
) {
    val custom = g.tint.startsWith("#")
    PanelHeading("Warna kaca · " + liquidTintLabel(g.tint), ink)
    Text("Mewarnai semua kaca: $what. Bening = kaca tanpa warna.", style = MaterialTheme.typography.bodySmall, color = soft)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LIQUID_TINTS.forEach { (k, label) ->
            TintSwatch(label, liquidTintColor(k), g.tint == k, ink) { setPick(null); set(g.copy(tint = k)) }
        }
        TintSwatch(if (custom) "Sendiri" else "Pilih…", if (custom) liquidTintColor(g.tint) else null, custom, ink) {
            setPick(if (pick == "kaca") null else "kaca")
        }
    }
    if (pick == "kaca") key("kaca") {
        InlineColorPicker(
            initial = (if (g.tint == "BENING") liquidTintColor("DAUN") else liquidTintColor(g.tint)).toArgb(),
            adjust = { readableTint(it) },
            note = "Warna yang terlalu terang otomatis digelapkan sedikit supaya tulisan putih di atas kaca tetap terbaca.",
            onCancel = { setPick(null) },
        ) { argb ->
            setPick(null)
            set(g.copy(tint = "#" + Integer.toHexString(argb and 0xFFFFFF).padStart(6, '0').uppercase()))
        }
    }
    val see = g.see
    PanelSlider(
        "Transparansi kaca", when { see <= 5 -> "$see% · padat"; see >= 95 -> "$see% · bening"; else -> "$see%" },
        see.toFloat(), 0f..100f, ink, soft,
    ) { v -> set(g.copy(see = ((v / 5f).roundToInt() * 5).coerceIn(0, 100))) }
    Text("0% = padat, 100% = paling bening.", style = MaterialTheme.typography.bodySmall, color = soft)
    PanelSlider("Kekuatan blur", "${g.blur} dp", g.blur.toFloat(), 0f..40f, ink, soft) { v ->
        set(g.copy(blur = ((v / 2f).roundToInt() * 2).coerceIn(0, 40)))
    }
    PanelSlider("Kilau tepi", "${g.shine}%", g.shine.toFloat(), 0f..100f, ink, soft) { v ->
        set(g.copy(shine = ((v / 5f).roundToInt() * 5).coerceIn(0, 100)))
    }
    PanelSlider("Pembiasan tepi", "${g.refract}", g.refract.toFloat(), 0f..5f, ink, soft, steps = 4) { v ->
        set(g.copy(refract = v.roundToInt().coerceIn(0, 5)))
    }
}

/** Satu pilihan warna: lingkaran siap pakai ("A" = otomatis) dan lingkaran pelangi untuk palet sentuh/geser. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorChoice(
    title: String,
    help: String,
    current: Int,
    ink: Color,
    soft: Color,
    picking: Boolean,
    onTogglePick: () -> Unit,
    onPick: (Int) -> Unit,
) {
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink)
    val preset = TEXT_SWATCHES.any { it.first == current }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((argb, name) in TEXT_SWATCHES) {
            val on = !picking && current == argb
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (argb == 0) ink.copy(alpha = 0.10f) else Color(argb))
                    .border(if (on) 3.dp else 1.dp, if (on) ink else ink.copy(alpha = 0.35f), CircleShape)
                    .clickable(onClickLabel = "$title: $name") { onPick(argb) }
                    .semantics { contentDescription = "$title: $name" },
                contentAlignment = Alignment.Center,
            ) {
                if (argb == 0) Text("A", style = MaterialTheme.typography.labelMedium, color = ink)
            }
        }
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (!preset && current != 0) Brush.linearGradient(listOf(Color(current), Color(current)))
                    else Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))
                )
                .border(if (picking || (!preset && current != 0)) 3.dp else 1.dp, if (picking || !preset) ink else ink.copy(alpha = 0.35f), CircleShape)
                .clickable(onClickLabel = "$title: warna sendiri", onClick = onTogglePick),
        )
    }
    Text(help, style = MaterialTheme.typography.bodySmall, color = soft)
    if (picking) key(title) {
        InlineColorPicker(
            initial = if (current != 0) current else 0xFFFFD54F.toInt(),
            onCancel = onTogglePick,
        ) { onPick(it or 0xFF000000.toInt()) }
    }
}

/** Palet sentuh/geser di dalam panel, dengan contoh warna dan kodenya; dipakai saat "Pakai warna ini" diketuk. */
@Composable
private fun InlineColorPicker(
    initial: Int,
    adjust: (Int) -> Int = { it },
    note: String? = null,
    onCancel: () -> Unit,
    onApply: (Int) -> Unit,
) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var h by remember { mutableFloatStateOf(start[0]) }
    var s by remember { mutableFloatStateOf(start[1]) }
    var v by remember { mutableFloatStateOf(start[2]) }
    val c = adjust(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
    val ink = MaterialTheme.colorScheme.onSurface
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ink.copy(alpha = 0.06f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ColorSpectrum(h, s, v, onChange = { nh, ns, nv -> h = nh; s = ns; v = nv })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(width = 56.dp, height = 32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(c))
                    .border(1.dp, ink.copy(alpha = 0.3f), RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "#" + Integer.toHexString(c and 0xFFFFFF).padStart(6, '0').uppercase(),
                style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace, color = ink,
            )
        }
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            TextButton(onClick = onCancel) { Text("Batal") }
            Button(onClick = { onApply(c) }) { Text("Pakai warna ini") }
        }
    }
}

/** Satu slider panel: judul dan nilainya di atas, slider di bawah. */
@Composable
private fun PanelSlider(
    title: String,
    value: String,
    v: Float,
    range: ClosedFloatingPointRange<Float>,
    ink: Color,
    soft: Color,
    steps: Int = 0,
    onChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelLarge, color = soft)
    }
    Slider(
        value = v, onValueChange = onChange, valueRange = range, steps = steps,
        modifier = Modifier.semantics { contentDescription = "$title layar menulis" },
    )
}
