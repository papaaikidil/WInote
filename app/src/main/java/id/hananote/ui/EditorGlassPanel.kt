package id.hananote.ui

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
 * Panel "Gaya kaca layar menulis" (titik tiga di layar menulis): warna dan transparansi kaca, warna tulisan dan ikon
 * bilah, dan tanda tombol aktif. Hanya untuk layar menulis dan Mode baca; beranda tetap memakai Tampilan aplikasi.
 * Panel ada di bawah layar sehingga bilah dan tombol di atasnya langsung terlihat berubah.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditorGlassPanel(repo: Repository, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val eg by repo.editorGlass.collectAsState()
    val theme by repo.theme.collectAsState()
    val colors by repo.textColors.collectAsState()
    // Bagian yang sedang membuka palet warna sendiri: "kaca", "warna_bilah_editor", atau "warna_aktif_editor".
    var pick by remember { mutableStateOf<String?>(null) }
    fun set(g: EditorGlass) = repo.setEditorGlass(g)

    GlassSurface(
        modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp),
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 8.dp,
    ) {
        val ink = MaterialTheme.colorScheme.onSurface
        val soft = MaterialTheme.colorScheme.onSurfaceVariant
        Column {
        // Judul dan "Selesai" tetap di atas walau isi panel digulir.
        Row(Modifier.padding(start = 18.dp, end = 10.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Gaya kaca layar menulis", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold, color = ink, modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClose) { Text("Selesai") }
        }
        Column(
            Modifier
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Hanya untuk layar menulis dan Mode baca. Beranda tetap memakai Tampilan aplikasi. \"Bawaan\" = ikut Tampilan aplikasi.",
                style = MaterialTheme.typography.bodySmall, color = soft,
            )

            // ---- Warna kaca
            val custom = eg.tint.startsWith("#")
            Text(
                "Warna kaca · " + if (eg.tint.isEmpty()) "Bawaan (${liquidTintLabel(theme.liquidTint)})" else liquidTintLabel(eg.tint),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TintSwatch("Bawaan", liquidTintColor(theme.liquidTint), eg.tint.isEmpty(), ink) { pick = null; set(eg.copy(tint = "")) }
                LIQUID_TINTS.forEach { (k, label) ->
                    TintSwatch(label, liquidTintColor(k), eg.tint == k, ink) { pick = null; set(eg.copy(tint = k)) }
                }
                TintSwatch(if (custom) "Sendiri" else "Pilih…", if (custom) liquidTintColor(eg.tint) else null, custom, ink) {
                    pick = if (pick == "kaca") null else "kaca"
                }
            }
            if (pick == "kaca") key("kaca") {
                InlineColorPicker(
                    initial = liquidTintColor(eg.tint.ifEmpty { theme.liquidTint }).toArgb(),
                    adjust = { readableTint(it) },
                    note = "Warna yang terlalu terang otomatis digelapkan sedikit supaya tulisan putih di atas kaca tetap terbaca.",
                    onCancel = { pick = null },
                ) { argb ->
                    pick = null
                    set(eg.copy(tint = "#" + Integer.toHexString(argb and 0xFFFFFF).padStart(6, '0').uppercase()))
                }
            }

            // ---- Transparansi kaca
            val see = if (eg.see < 0) theme.liquidSee else eg.see
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Transparansi kaca", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    color = ink, modifier = Modifier.weight(1f),
                )
                Text(
                    (if (eg.see < 0) "Bawaan · " else "") + when { see <= 5 -> "$see% · padat"; see >= 95 -> "$see% · bening"; else -> "$see%" },
                    style = MaterialTheme.typography.labelLarge, color = soft,
                )
            }
            Slider(
                value = see.toFloat(),
                onValueChange = { v -> set(eg.copy(see = ((v / 5f).roundToInt() * 5).coerceIn(0, 100))) },
                valueRange = 0f..100f,
                modifier = Modifier.semantics { contentDescription = "Transparansi kaca layar menulis" },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "0% = padat, 100% = paling bening. Untuk tombol, bilah, wadah tombol, bilah kuas, menu, dan jendela di layar menulis.",
                    style = MaterialTheme.typography.bodySmall, color = soft, modifier = Modifier.weight(1f),
                )
                if (eg.see >= 0) TextButton(onClick = { set(eg.copy(see = -1)) }) { Text("Bawaan") }
            }

            // ---- Warna tulisan dan tanda aktif
            ColorChoice(
                "Tulisan & ikon bilah",
                "Judul catatan, nomor halaman, ikon tombol, dan tulisan di bilah. \"A\" = otomatis (putih di kaca gelap, gelap di kaca terang).",
                colors["warna_bilah_editor"] ?: 0, ink, soft,
                picking = pick == "warna_bilah_editor",
                onTogglePick = { pick = if (pick == "warna_bilah_editor") null else "warna_bilah_editor" },
            ) { pick = null; repo.setTextColor("warna_bilah_editor", it) }
            ColorChoice(
                "Tanda tombol aktif",
                "Latar tombol fitur yang menyala, ikon Mode baca atau Cari yang aktif, tombol \"Sunting\", dan lencana. \"A\" = otomatis.",
                colors["warna_aktif_editor"] ?: 0, ink, soft,
                picking = pick == "warna_aktif_editor",
                onTogglePick = { pick = if (pick == "warna_aktif_editor") null else "warna_aktif_editor" },
            ) { pick = null; repo.setTextColor("warna_aktif_editor", it) }
        }
        }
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
