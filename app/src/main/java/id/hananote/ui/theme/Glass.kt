package id.hananote.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * Gaya kaca yang ringan: panel setengah bening, tepi berkilau, latar gradasi diam.
 * Sengaja TANPA blur sungguhan, supaya tidak menambah beban saat menulis dengan pena.
 * [clear] = tingkat transparansi panel dalam persen (0 = padat, 60 = paling bening).
 */
data class Glass(val on: Boolean = false, val clear: Int = 30, val dark: Boolean = false) {
    val alpha: Float get() = 1f - clear.coerceIn(0, MAX_CLEAR) / 100f

    companion object { const val MAX_CLEAR = 60 }
}

val LocalGlass = staticCompositionLocalOf { Glass() }

/** Bayangan menembus panel bening dan tampak kotor, jadi di gaya kaca bayangan diganti garis tepi. */
@Composable
@ReadOnlyComposable
fun glassShadow(d: Dp): Dp = if (LocalGlass.current.on) 0.dp else d

/** Tepi kaca: terang di atas, sedikit gelap di bawah, supaya panel tetap terlihat di atas kertas putih. */
@Composable
@ReadOnlyComposable
fun glassBorder(): BorderStroke? {
    val g = LocalGlass.current
    if (!g.on) return null
    val colors = if (g.dark) listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f))
    else listOf(Color.White.copy(alpha = 0.95f), Color(0xFF1B2A4A).copy(alpha = 0.18f))
    return BorderStroke(1.dp, Brush.verticalGradient(colors))
}

/** Latar gradasi lembut di belakang seluruh aplikasi. Digambar sekali lalu dipakai ulang. */
fun Modifier.glassBackdrop(g: Glass): Modifier = if (!g.on) this else drawWithCache {
    val w = size.width
    val h = size.height
    val r = max(w, h) * 0.65f
    val base = if (g.dark) Color(0xFF0E111B) else Color(0xFFEEF2FB)
    val blobs = if (g.dark) listOf(
        Offset(0.05f, 0.05f) to Color(0xFF1C2B5A),
        Offset(0.95f, 0.12f) to Color(0xFF33205A),
        Offset(0.8f, 1f) to Color(0xFF3D2620),
    ) else listOf(
        Offset(0.05f, 0.05f) to Color(0xFFBFD6FF),
        Offset(0.95f, 0.1f) to Color(0xFFE3CCFF),
        Offset(0.8f, 1f) to Color(0xFFFFD9C2),
    )
    val brushes = blobs.map { (o, c) ->
        Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), center = Offset(o.x * w, o.y * h), radius = r)
    }
    onDrawBehind {
        drawRect(base)
        brushes.forEach { drawRect(it) }
    }
}
