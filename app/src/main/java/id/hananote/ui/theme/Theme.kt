package id.hananote.ui.theme

import id.hananote.data.Accent
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import id.hananote.data.ThemeMode
import id.hananote.data.ThemeSettings

private val LightColors = lightColorScheme(
    primary = Color(0xFF6E3A5E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF4DDEA),
    onPrimaryContainer = Color(0xFF2C0E22),
    secondary = Color(0xFF2F43B5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E4FA),
    onSecondaryContainer = Color(0xFF0F1A5C),
    background = Color(0xFFF4F5F7),
    onBackground = Color(0xFF1A1C21),
    surface = Color(0xFFFBFBFC),
    onSurface = Color(0xFF1A1C21),
    surfaceVariant = Color(0xFFE6E7EB),
    onSurfaceVariant = Color(0xFF55596A),
    outline = Color(0xFFB4B7C2),
    outlineVariant = Color(0xFFDADCE2),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE8B6D3),
    onPrimary = Color(0xFF45173A),
    primaryContainer = Color(0xFF5A2B4C),
    onPrimaryContainer = Color(0xFFFCE3F0),
    secondary = Color(0xFFB3BEFF),
    onSecondary = Color(0xFF14207A),
    secondaryContainer = Color(0xFF2A3584),
    onSecondaryContainer = Color(0xFFE0E4FF),
    background = Color(0xFF121317),
    onBackground = Color(0xFFE4E5EA),
    surface = Color(0xFF1A1B20),
    onSurface = Color(0xFFE4E5EA),
    surfaceVariant = Color(0xFF292A31),
    onSurfaceVariant = Color(0xFFB2B4C0),
    outline = Color(0xFF6E7180),
    outlineVariant = Color(0xFF3A3C45),
)

private val Base = Typography()

/** Judul memakai huruf berkait supaya terasa seperti buku; teks lain tetap huruf sistem. */
val HanaTypography = Base.copy(
    headlineLarge = Base.headlineLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    headlineMedium = Base.headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    headlineSmall = Base.headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
    titleLarge = Base.titleLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
)

@Composable
fun isDarkTheme(settings: ThemeSettings): Boolean = when (settings.mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/**
 * Empat nada warna utama: terang, wadah terang, gelap, wadah gelap. Warna bebas dari palet disesuaikan dulu
 * supaya tulisan putih di atas tombol tetap terbaca (mode terang) dan tombol tetap menyala di mode gelap.
 */
fun accentTones(a: Accent, custom: Int): List<Color> {
    if (custom == 0) return listOf(Color(a.light), Color(a.lightContainer), Color(a.dark), Color(a.darkContainer))
    val c = Color(custom).copy(alpha = 1f)
    var light = c
    repeat(14) { if (light.luminance() > 0.30f) light = lerp(light, Color.Black, 0.12f) }
    var darkP = c
    repeat(14) { if (darkP.luminance() < 0.40f) darkP = lerp(darkP, Color.White, 0.12f) }
    return listOf(light, lerp(c, Color.White, 0.80f), darkP, lerp(light, Color.Black, 0.45f))
}

/** Tema aplikasi mengikuti pilihan warna aksen, mode terang/gelap, dan gaya huruf judul. */
@Composable
fun HanaTheme(settings: ThemeSettings = ThemeSettings(), content: @Composable () -> Unit) {
    val a = settings.accent
    val dark = isDarkTheme(settings)
    // Mode hemat baterai: kaca diganti versi ringan (hampir padat, tanpa lensa) bila pengguna memilihnya.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var saver by remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(settings.liquid, settings.liquidSaver) {
        val pm = ctx.getSystemService(android.os.PowerManager::class.java)
        fun check() { saver = settings.liquid && settings.liquidSaver && pm?.isPowerSaveMode == true }
        check()
        val r = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context?, i: android.content.Intent?) = check()
        }
        val on = settings.liquid && settings.liquidSaver
        if (on) runCatching {
            androidx.core.content.ContextCompat.registerReceiver(
                ctx, r, android.content.IntentFilter(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        onDispose { if (on) runCatching { ctx.unregisterReceiver(r) } }
    }
    // Liquid Glass: slider Transparansi bilah (0..100) juga menentukan beningnya panel tema (menu, dialog).
    val glass = Glass(
        on = settings.glass || settings.liquid,
        clear = if (settings.liquid) (settings.liquidSeeBar * Glass.MAX_CLEAR / 100) else settings.glassClear,
        see = settings.liquidSee,
        seeBar = settings.liquidSeeBar,
        dark = dark,
        liquid = settings.liquid, blur = settings.liquidBlur, shine = settings.liquidShine / 100f,
        reduce = settings.reduceClear || saver, tint = settings.liquidTint, refract = settings.liquidRefract,
    )
    val tones = accentTones(a, settings.customAccent)
    val base = if (dark) {
        DarkColors.copy(
            primary = tones[2],
            onPrimary = Color(0xFF16171B),
            primaryContainer = tones[3],
            onPrimaryContainer = Color(0xFFF3F3F6),
        )
    } else {
        LightColors.copy(
            primary = tones[0],
            onPrimary = Color.White,
            primaryContainer = tones[1],
            onPrimaryContainer = Color(0xFF1A1C21),
        )
    }
    // Gaya kaca: latar dibuat bening (gradasi digambar di bawahnya) dan permukaan panel setengah bening.
    // Warna dasar tetap putih/hitam supaya pemeriksaan terang-gelap berdasarkan luminansi tetap benar.
    val scheme = if (!glass.on) base else base.copy(
        background = if (dark) Color.Black.copy(alpha = 0f) else Color.White.copy(alpha = 0f),
        surface = (if (glass.liquid) (if (dark) Color(0xFF16261B) else Color(0xFFF7FAF2))
            else if (dark) Color(0xFF1A1D27) else Color(0xFFF8FAFF)).copy(alpha = glass.alpha),
    )
    MaterialTheme(
        colorScheme = scheme,
        typography = if (settings.serifTitles) HanaTypography else Base,
    ) {
        // Ukuran tulisan pilihan pengguna dikalikan ke ukuran huruf sistem HP (semua teks sp ikut).
        val d = androidx.compose.ui.platform.LocalDensity.current
        val scaled = remember(d, settings.textScale) {
            androidx.compose.ui.unit.Density(d.density, d.fontScale * settings.textScale.coerceIn(80, 140) / 100f)
        }
        // Liquid Glass: latar hutan dan salinan buramnya dibuat sekali per ukuran jendela (bukan tiap bingkai),
        // jadi kaca buram tidak menambah beban saat menulis.
        var root by remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
        val blurPx = glass.blur * d.density
        val liquid = remember(glass.liquid, glass.dark, root, blurPx) {
            if (!glass.liquid || root.width <= 0 || root.height <= 0) null
            else runCatching { LiquidScene.build(root.width, root.height, glass.dark, blurPx) }.getOrNull()
        }
        // Posisi jendela utama di layar: kaca di menu melayang dan dialog (jendela lain) memotong latar dari tempat
        // yang benar karena posisinya dihitung dari layar, bukan dari jendelanya sendiri.
        val rootAt = remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        CompositionLocalProvider(
            LocalGlass provides glass,
            LocalLiquidBackdrop provides liquid,
            LocalLiquidOrigin provides { rootAt.value },
            LocalBaseScheme provides scheme,
            androidx.compose.ui.platform.LocalDensity provides scaled,
        ) {
            Box(
                Modifier.fillMaxSize()
                    .then(
                        if (glass.liquid) Modifier.onSizeChanged { root = it }
                            .onGloballyPositioned { rootAt.value = it.positionOnScreen() }
                        else Modifier
                    )
                    .glassBackdrop(glass, liquid)
            ) { content() }
        }
    }
}
