@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package id.hananote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.hananote.data.Repository
import id.hananote.data.ThemeSettings
import id.hananote.ui.theme.Glass
import id.hananote.ui.theme.GlassInk
import id.hananote.ui.theme.GlassProbe
import id.hananote.ui.theme.effective
import id.hananote.ui.theme.LIQUID_TINTS
import id.hananote.ui.theme.LiquidScene
import id.hananote.ui.theme.LocalGlass
import id.hananote.ui.theme.LocalLiquidBackdrop
import id.hananote.ui.theme.LocalLiquidOrigin
import id.hananote.ui.theme.glassTint
import id.hananote.ui.theme.liquid
import id.hananote.ui.theme.liquidTintColor
import id.hananote.ui.theme.onGlassTint
import kotlin.math.roundToInt

/** Nilai bawaan gaya kaca (tombol "Bawaan"). */
private fun ThemeSettings.glassDefaults() = copy(
    liquidBlur = 24, glassClear = 40, liquidSee = Glass.SEE_DEFAULT, liquidSeeBar = Glass.SEE_DEFAULT, liquidShine = 80, liquidRefract = 2, liquidTint = "DAUN",
    reduceClear = false, liquidSaver = true,
)

/**
 * Pengaturan Liquid Glass dengan pratinjau langsung: kekuatan blur, bening, kilau tepi, pembiasan tepi, warna kaca,
 * kurangi transparansi, dan ikut mode hemat baterai. Perubahan langsung dipakai di seluruh aplikasi.
 */
@Composable
internal fun GlassStyleDialog(repo: Repository, onDismiss: () -> Unit) {
    val t by repo.theme.collectAsState()
    val g = LocalGlass.current
    fun set(f: (ThemeSettings) -> ThemeSettings) = repo.setTheme(f(repo.theme.value))
    // Blur membuat ulang latar seluruh layar: selama slider digeser hanya pratinjau yang ikut, layar menyusul saat dilepas.
    var blur by remember(t.liquidBlur) { mutableStateOf(t.liquidBlur) }
    val ink = if (g.dark) Color(0xFFE9F1E4) else Color(0xFF1C2A1E)
    val soft = ink.copy(alpha = 0.7f)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth(0.96f)
                .liquid(
                    RoundedCornerShape(32.dp), slice = false, float = true,
                    fill = if (g.dark) Color(0xFC1A281D) else Color(0xFCF3F8EC),
                )
                .then(if (g.liquid) Modifier else Modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(32.dp)))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Gaya kaca", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = ink)
            Text("Atur bening, buram, dan kilau bilah serta panel.", style = MaterialTheme.typography.bodyMedium, color = soft)
            Spacer(Modifier.height(8.dp))
            GlassPreview(blur)
            Spacer(Modifier.height(10.dp))
            GlassSlider("Kekuatan blur", "$blur dp", blur.toFloat(), 0f..40f, 19, ink,
                onChange = { blur = ((it / 2f).roundToInt() * 2).coerceIn(0, 40) },
                onDone = { set { s -> s.copy(liquidBlur = blur) } })
            fun seeLabel(v: Int) = when { v <= 5 -> "$v% · padat"; v >= 95 -> "$v% · bening"; v == Glass.SEE_DEFAULT -> "$v% · bawaan"; else -> "$v%" }
            GlassSlider(
                "Transparansi tombol", seeLabel(t.liquidSee), t.liquidSee.toFloat(), 0f..100f, 19, ink,
                onChange = { v -> set { it.copy(liquidSee = ((v / 5f).roundToInt() * 5).coerceIn(0, 100)) } },
            )
            Text(
                "Tombol Sisipkan sampai AI, tombol bulat (kembali, cari, urungkan, ulangi), tombol halaman ‹ › dan +.",
                style = MaterialTheme.typography.bodySmall, color = soft,
            )
            GlassSlider(
                "Transparansi bilah dan wadah", seeLabel(t.liquidSeeBar), t.liquidSeeBar.toFloat(), 0f..100f, 19, ink,
                onChange = { v -> set { it.copy(liquidSeeBar = ((v / 5f).roundToInt() * 5).coerceIn(0, 100)) } },
            )
            Text(
                "Menu samping beranda (tablet), menu pilihan (mis. Lainnya, titik tiga), wadah tombol fitur, bilah kuas di bawah, bilah atas, daftar halaman, dan panel kaca lain. " +
                    "0% = padat (paling mudah dibaca di atas foto), 70% = bawaan, 100% = paling bening.",
                style = MaterialTheme.typography.bodySmall, color = soft,
            )
            GlassSlider("Kilau tepi", "${t.liquidShine}%", t.liquidShine.toFloat(), 0f..100f, 19, ink,
                onChange = { v -> set { it.copy(liquidShine = ((v / 5f).roundToInt() * 5).coerceIn(0, 100)) } })
            val lensOk = android.os.Build.VERSION.SDK_INT >= 33
            GlassSlider(
                "Pembiasan tepi", if (lensOk) "${t.liquidRefract}" else "${t.liquidRefract} (butuh Android 13)",
                t.liquidRefract.toFloat(), 0f..5f, 4, ink,
                onChange = { v -> set { it.copy(liquidRefract = v.roundToInt().coerceIn(0, 5)) } },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Warna kaca · ${id.hananote.ui.theme.liquidTintLabel(t.liquidTint)}",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink,
            )
            var picking by remember { mutableStateOf(false) }
            val custom = t.liquidTint.startsWith("#")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LIQUID_TINTS.forEach { (key, label) ->
                    TintSwatch(label, liquidTintColor(key), t.liquidTint == key, ink) { set { it.copy(liquidTint = key) } }
                }
                // Warna sendiri: palet yang disentuh atau digeser.
                TintSwatch(
                    if (custom) "Sendiri" else "Pilih…",
                    if (custom) liquidTintColor(t.liquidTint) else null, custom, ink,
                ) { picking = true }
            }
            if (picking) {
                // Palet sentuh dan geser langsung di sini (tanpa jendela kedua): pil contoh ikut berubah warna.
                val start = remember {
                    FloatArray(3).also { android.graphics.Color.colorToHSV((if (custom) liquidTintColor(t.liquidTint) else liquidTintColor("DAUN")).toArgb(), it) }
                }
                var ph by remember { mutableFloatStateOf(start[0]) }
                var ps by remember { mutableFloatStateOf(start[1]) }
                var pv by remember { mutableFloatStateOf(start[2]) }
                val picked = id.hananote.ui.theme.readableTint(android.graphics.Color.HSVToColor(floatArrayOf(ph, ps, pv)))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(ink.copy(alpha = 0.06f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Warna kaca sendiri", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink)
                    ColorSpectrum(ph, ps, pv, onChange = { nh, ns, nv -> ph = nh; ps = ns; pv = nv })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier
                                .height(44.dp)
                                .liquid(RoundedCornerShape(50), slice = false, tint = Color(picked), float = true, button = true)
                                .padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Contoh", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "#" + Integer.toHexString(picked and 0xFFFFFF).padStart(6, '0').uppercase(),
                            color = ink, style = MaterialTheme.typography.titleMedium,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        )
                    }
                    Text(
                        "Sentuh atau geser kotak dan pita warna. Warna yang terlalu terang otomatis digelapkan sedikit supaya tulisan putih di atas kaca tetap terbaca.",
                        style = MaterialTheme.typography.bodySmall, color = soft,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                        androidx.compose.material3.TextButton(onClick = { picking = false }) { Text("Batal") }
                        Button(onClick = {
                            picking = false
                            set { it.copy(liquidTint = "#" + Integer.toHexString(picked and 0xFFFFFF).padStart(6, '0').uppercase()) }
                        }) { Text("Pakai warna ini") }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            GlassSwitch("Kurangi transparansi", "Panel hampir padat, tulisan paling mudah dibaca.", t.reduceClear, ink) {
                set { s -> s.copy(reduceClear = it) }
            }
            GlassSwitch("Ikut mode hemat baterai", "Efek kaca diganti versi ringan saat baterai dihemat. Khusus perangkat ini.", t.liquidSaver, ink) {
                set { s -> s.copy(liquidSaver = it) }
            }
            Text(
                "Latar dan buramnya dibuat sekali saja (bukan tiap gambar layar), jadi kaca tidak memperlambat pena.",
                style = MaterialTheme.typography.bodySmall, color = soft,
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                FilledTonalButton(
                    onClick = { set { it.glassDefaults() }; blur = 24 },
                    colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), contentColor = ink,
                    ),
                ) { Text("Bawaan") }
                Button(onClick = onDismiss) { Text("Selesai") }
            }
        }
    }
}

/** Pratinjau: pemandangan senja dengan tulisan besar, lalu pil kaca di atasnya memakai pengaturan saat ini. */
@Composable
private fun GlassPreview(blurDp: Int) {
    val d = LocalDensity.current
    var px by remember { mutableStateOf(IntSize.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val back = remember(px, blurDp) {
        if (px.width <= 0 || px.height <= 0) null
        else runCatching { LiquidScene.buildWith(px.width, px.height, blurDp * d.density) { c, w, h -> paintPreview(c, w, h) } }.getOrNull()
    }
    val img = remember(back) { back?.sharp?.asImageBitmap() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(22.dp))
            .onSizeChanged { px = it }
            .onGloballyPositioned { origin = it.positionOnScreen() }
            .semantics { contentDescription = "Pratinjau kaca" },
        contentAlignment = Alignment.Center,
    ) {
        if (img != null) Canvas(Modifier.fillMaxSize()) {
            drawImage(img, dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()))
        }
        CompositionLocalProvider(LocalLiquidBackdrop provides back, LocalLiquidOrigin provides { origin }) {
            val tint = glassTint()
            Row(
                Modifier
                    .padding(bottom = 30.dp)
                    .fillMaxWidth(0.62f)
                    .height(52.dp)
                    .liquid(RoundedCornerShape(50), tint = tint, float = true, button = true),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val fg = if (tint == Color.Unspecified) (if (LocalGlass.current.dark) Color.White else Color(0xFF1C2A1E)) else onGlassTint()
                Icon(Icons.Filled.Edit, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Catatan Baru", color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            // Contoh bilah (mengikuti Transparansi bilah dan wadah); pil di atas mengikuti Transparansi tombol.
            val barProbe = remember { GlassProbe() }
            GlassInk(dark = LocalGlass.current.dark || barProbe.effective().dark) { barInk ->
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .fillMaxWidth(0.86f)
                        .height(36.dp)
                        .liquid(RoundedCornerShape(18.dp), float = true, probe = barProbe),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = barInk, modifier = Modifier.size(16.dp))
                    Icon(Icons.Filled.Brush, contentDescription = null, tint = barInk, modifier = Modifier.size(16.dp))
                    Text("Bilah", color = barInk, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, tint = barInk, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** Langit senja, matahari, laut, dan tulisan besar: kontras tinggi supaya buram dan bias kaca terlihat jelas. */
private fun paintPreview(c: android.graphics.Canvas, w: Float, h: Float) {
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    p.shader = android.graphics.LinearGradient(0f, 0f, w, h * 0.62f,
        intArrayOf(0xFF5B2C83.toInt(), 0xFFE0607A.toInt(), 0xFFF6A86B.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
    c.drawRect(0f, 0f, w, h * 0.62f, p)
    p.shader = null
    p.color = 0xFFFFE3A6.toInt()
    c.drawCircle(w * 0.2f, h * 0.6f, h * 0.24f, p)
    p.shader = android.graphics.LinearGradient(0f, h * 0.62f, 0f, h,
        intArrayOf(0xFF2B7A86.toInt(), 0xFF1D5662.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
    c.drawRect(0f, h * 0.62f, w, h, p)
    p.shader = null
    p.color = 0xF2FFFFFF.toInt()
    p.textSize = h * 0.34f
    p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
    p.textAlign = android.graphics.Paint.Align.CENTER
    c.drawText("Aa Bb", w * 0.56f, h * 0.42f, p)
}

@Composable
private fun GlassSlider(
    label: String, value: String, v: Float, range: ClosedFloatingPointRange<Float>, steps: Int, ink: Color,
    onChange: (Float) -> Unit, onDone: (() -> Unit)? = null,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = ink, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.7f))
        }
        Slider(
            value = v, onValueChange = onChange, valueRange = range, steps = if (steps <= 4) steps else 0,
            onValueChangeFinished = onDone,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

@Composable
private fun GlassSwitch(label: String, help: String, on: Boolean, ink: Color, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = ink)
            Text(help, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.7f))
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = on, onCheckedChange = onChange, modifier = Modifier.semantics { contentDescription = label })
    }
}

/** Satu pilihan warna kaca: lingkaran warna dan namanya; [color] null = lingkaran pelangi (pilih warna sendiri). */
@Composable
private fun TintSwatch(label: String, color: Color?, selected: Boolean, ink: Color, onClick: () -> Unit) {
    Column(
        Modifier
            .width(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = "Warna kaca $label", onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .border(if (selected) 2.5.dp else 0.dp, if (selected) ink else Color.Transparent, CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .background(
                    if (color != null) androidx.compose.ui.graphics.SolidColor(color)
                    else androidx.compose.ui.graphics.Brush.sweepGradient(
                        listOf(Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFF00FFFF), Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000))
                    )
                )
                .border(1.dp, ink.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Filled.Check, contentDescription = null,
                tint = if (color == Color.White) Color(0xFF1C2A1E) else Color.White, modifier = Modifier.size(20.dp),
            )
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1)
    }
}
