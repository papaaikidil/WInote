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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/**
 * Gaya kaca yang ringan: panel setengah bening, tepi berkilau, latar gradasi diam.
 * Sengaja TANPA blur sungguhan, supaya tidak menambah beban saat menulis dengan pena.
 * [clear] = tingkat transparansi panel dalam persen (0 = padat, 60 = paling bening).
 */
data class Glass(
    val on: Boolean = false,
    val clear: Int = 30,
    val dark: Boolean = false,
    /** Liquid Glass: latar hutan, kaca buram dari latar yang sudah diburamkan, kilau dan bias di tepi. */
    val liquid: Boolean = false,
    /** Kekuatan buram latar di balik kaca (dp, 0..40). */
    val blur: Int = 24,
    /** Kilau tepi kaca, 0..1. */
    val shine: Float = 0.8f,
    /** Kurangi transparansi: panel hampir padat, paling mudah dibaca. */
    val reduce: Boolean = false,
) {
    val alpha: Float get() = if (reduce) 0.95f else 1f - clear.coerceIn(0, MAX_CLEAR) / 100f

    /** Keterlihatan isi kaca Liquid Glass: lebih bening daripada kaca biasa supaya latarnya terasa. */
    val liquidFill: Float get() = if (reduce) 0.95f else (alpha * 0.78f).coerceIn(0.2f, 0.95f)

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
fun Modifier.glassBackdrop(g: Glass, liquid: LiquidBackdrop? = null): Modifier = if (!g.on) this else if (g.liquid) drawWithCache {
    val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
    onDrawBehind {
        val b = liquid
        if (b == null) {
            drawRect(if (g.dark) Color(0xFF12201A) else Color(0xFFDCEBCF))
        } else drawIntoCanvas { c ->
            val n = c.nativeCanvas
            n.save()
            n.scale(size.width / b.sharp.width, size.height / b.sharp.height)
            n.drawBitmap(b.sharp, 0f, 0f, paint)
            n.restore()
        }
    }
} else drawWithCache {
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


// ===================================================================================================
// Liquid Glass
// ===================================================================================================

/**
 * Latar Liquid Glass yang sudah jadi: [sharp] latar hutan setengah resolusi, [soft] salinan kecil yang sudah
 * diburamkan untuk isi kaca. Ukuran [rootW]×[rootH] = ukuran jendela dalam piksel.
 */
class LiquidBackdrop(val sharp: android.graphics.Bitmap, val soft: android.graphics.Bitmap?, val rootW: Int, val rootH: Int)

val LocalLiquidBackdrop = staticCompositionLocalOf<LiquidBackdrop?> { null }

/** Pemandangan hutan berbokeh, digambar dengan kode (tajam di semua ukuran, tanpa berkas gambar). */
object LiquidScene {
    /** [vivid] = hijau pekat seperti foto (kepala beranda, mode gelap); selain itu hijau lembut untuk latar. */
    fun paint(c: android.graphics.Canvas, w: Float, h: Float, dark: Boolean, vivid: Boolean) {
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val stops = when {
            dark -> intArrayOf(0xFF233A27.toInt(), 0xFF16291B.toInt(), 0xFF0F1D13.toInt(), 0xFF1B3020.toInt())
            vivid -> intArrayOf(0xFFB7D38F.toInt(), 0xFF6F9D52.toInt(), 0xFF446F3B.toInt(), 0xFF6E9A58.toInt(), 0xFF9CC37A.toInt())
            else -> intArrayOf(0xFFEAF3DE.toInt(), 0xFFD4E7C3.toInt(), 0xFFBFDCA8.toInt(), 0xFFDDEBCB.toInt())
        }
        p.shader = android.graphics.LinearGradient(0f, 0f, w * 0.55f, h, stops, null, android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        val m = max(w, h)
        // Lingkaran cahaya bokeh: (x, y, jari-jari) relatif, warna, kekuatan.
        val spots = listOf(
            Triple(0.62f, 0.12f, 0.18f) to 0xFFFFF6C4.toInt(),
            Triple(0.80f, 0.36f, 0.16f) to 0xFFD8F0B0.toInt(),
            Triple(0.04f, 0.58f, 0.14f) to 0xFFEEF5B8.toInt(),
            Triple(0.86f, 0.80f, 0.17f) to 0xFFC6E79E.toInt(),
            Triple(0.30f, 0.94f, 0.20f) to 0xFFF0F7C8.toInt(),
            Triple(0.52f, 0.52f, 0.10f) to 0xFFF6FAD6.toInt(),
            Triple(0.66f, 0.08f, 0.09f) to 0xFFFFFFFF.toInt(),
        )
        val strength = when { dark -> 0.22f; vivid -> 0.5f; else -> 0.55f }
        for ((t, col) in spots) {
            val cx = t.first * w; val cy = t.second * h; val r = t.third * m
            val a = (strength * 255).toInt().coerceIn(0, 255)
            val inner = (col and 0x00FFFFFF) or (a shl 24)
            p.shader = android.graphics.RadialGradient(cx, cy, r, intArrayOf(inner, inner and 0x00FFFFFF), floatArrayOf(0.35f, 1f), android.graphics.Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, p)
        }
        // Daun di pojok kanan atas.
        val s = m * 0.16f
        c.save()
        c.translate(w - s * 1.35f, -s * 0.12f)
        c.rotate(-8f)
        val leaf = android.graphics.Path().apply {
            moveTo(0.07f * s, 0.07f * s)
            cubicTo(0.5f * s, 0f, 0.93f * s, 0.21f * s, 0.86f * s, 0.79f * s)
            cubicTo(0.43f * s, 0.79f * s, 0.07f * s, 0.5f * s, 0.07f * s, 0.07f * s)
            close()
        }
        val la = if (dark) 0x99 else 0xFF
        p.shader = android.graphics.LinearGradient(0f, 0f, s, s,
            intArrayOf((la shl 24) or 0xD9F27A, (la shl 24) or 0x8CC63E, (la shl 24) or 0x4F8F25), floatArrayOf(0f, 0.6f, 1f),
            android.graphics.Shader.TileMode.CLAMP)
        c.drawPath(leaf, p)
        p.shader = null
        p.style = android.graphics.Paint.Style.STROKE
        p.strokeWidth = s * 0.014f
        p.color = (la shl 24) or 0x4D7F22
        c.drawLine(0.1f * s, 0.1f * s, 0.84f * s, 0.76f * s, p)
        p.style = android.graphics.Paint.Style.FILL
        p.color = 0xBFFFFFFF.toInt()
        c.drawOval(0.57f * s, 0.29f * s, 0.63f * s, 0.34f * s, p)
        c.restore()
    }

    /** Latar setengah resolusi dan salinan buramnya (diperkecil 8×, lalu diburamkan kotak tiga kali). */
    fun build(w: Int, h: Int, dark: Boolean, blurPx: Float): LiquidBackdrop {
        val sw = (w / 2).coerceAtLeast(1)
        val sh = (h / 2).coerceAtLeast(1)
        val sharp = android.graphics.Bitmap.createBitmap(sw, sh, android.graphics.Bitmap.Config.ARGB_8888)
        paint(android.graphics.Canvas(sharp), sw.toFloat(), sh.toFloat(), dark, vivid = dark)
        val soft = if (blurPx < 1f) null else {
            val f = 8
            val small = android.graphics.Bitmap.createScaledBitmap(sharp, (sw / f).coerceAtLeast(1), (sh / f).coerceAtLeast(1), true)
                .copy(android.graphics.Bitmap.Config.ARGB_8888, true)
            val r = (blurPx / (2f * f)).toInt().coerceIn(1, 10)
            repeat(3) { boxBlur(small, r) }
            small
        }
        return LiquidBackdrop(sharp, soft, w, h)
    }

    private fun boxBlur(b: android.graphics.Bitmap, r: Int) {
        val w = b.width; val h = b.height
        val src = IntArray(w * h); b.getPixels(src, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        pass(src, tmp, w, h, r, true)
        pass(tmp, src, w, h, r, false)
        b.setPixels(src, 0, w, 0, 0, w, h)
    }

    private fun pass(a: IntArray, out: IntArray, w: Int, h: Int, r: Int, horiz: Boolean) {
        val len = if (horiz) w else h
        val lines = if (horiz) h else w
        val n = 2 * r + 1
        for (line in 0 until lines) {
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            fun at(i: Int): Int { val k = i.coerceIn(0, len - 1); return if (horiz) a[line * w + k] else a[k * w + line] }
            for (i in -r..r) { val c = at(i); sa += c ushr 24; sr += (c shr 16) and 255; sg += (c shr 8) and 255; sb += c and 255 }
            for (i in 0 until len) {
                val idx = if (horiz) line * w + i else i * w + line
                out[idx] = ((sa / n) shl 24) or ((sr / n) shl 16) or ((sg / n) shl 8) or (sb / n)
                val o = at(i - r); val ni = at(i + r + 1)
                sa += (ni ushr 24) - (o ushr 24); sr += ((ni shr 16) and 255) - ((o shr 16) and 255)
                sg += ((ni shr 8) and 255) - ((o shr 8) and 255); sb += (ni and 255) - (o and 255)
            }
        }
    }
}

/**
 * Kaca Liquid Glass di balik sebuah komponen: potongan latar yang sudah buram (bila [slice]), isi bening,
 * kilau di bagian atas, lalu tepi bercahaya dengan sedikit bias warna (merah muda di kiri atas, biru di kanan
 * bawah) di atas isinya. Tanpa Liquid Glass, modifier ini tidak melakukan apa-apa.
 */
@Composable
fun Modifier.liquid(shape: Shape, slice: Boolean = true, fill: Color = Color.Unspecified): Modifier {
    val g = LocalGlass.current
    if (!g.liquid) return this
    val back = LocalLiquidBackdrop.current
    val pos = remember { mutableStateOf(Offset.Zero) }
    val fillColor = if (fill != Color.Unspecified) fill
        else (if (g.dark) Color(0xFF16261B) else Color(0xFFF7FAF2)).copy(alpha = g.liquidFill)
    val shine = g.shine.coerceIn(0f, 1f)
    val useSlice = slice && !g.reduce
    return this
        .onGloballyPositioned { pos.value = it.positionInRoot() }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = Path().apply { addOutline(outline) }
            val sw = 1.dp.toPx()
            val top = Brush.verticalGradient(
                0f to Color.White.copy(alpha = (if (g.dark) 0.18f else 0.5f) * shine),
                0.42f to Color.White.copy(alpha = 0f),
                endY = size.height.coerceAtLeast(1f),
            )
            val rim = Brush.linearGradient(
                listOf(
                    Color(0xFFFFC6DE).copy(alpha = 0.7f * shine),
                    Color.White.copy(alpha = (if (g.dark) 0.45f else 0.95f) * shine),
                    Color.White.copy(alpha = 0.25f * shine),
                    Color(0xFFB6DCFF).copy(alpha = 0.7f * shine),
                ),
                start = Offset.Zero, end = Offset(size.width, size.height),
            )
            val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
            onDrawWithContent {
                clipPath(path) {
                    val b = back
                    val img = b?.soft
                    if (useSlice && b != null && img != null && b.rootW > 0 && b.rootH > 0) drawIntoCanvas { c ->
                        val n = c.nativeCanvas
                        val p = pos.value
                        n.save()
                        n.translate(-p.x, -p.y)
                        n.scale(b.rootW.toFloat() / img.width, b.rootH.toFloat() / img.height)
                        n.drawBitmap(img, 0f, 0f, paint)
                        n.restore()
                    }
                    drawRect(fillColor)
                    drawRect(top)
                }
                drawContent()
                if (shine > 0f) drawPath(path, rim, style = Stroke(sw * 1.3f))
            }
        }
}

/**
 * Pengganti [Surface] untuk bilah dan panel: sama persis dengan Surface biasa, tetapi di Liquid Glass isinya
 * digambar oleh [liquid] (tanpa bayangan dan rona yang membuat kaca tampak kotor).
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    val g = LocalGlass.current
    if (!g.liquid) {
        Surface(modifier, shape, color, contentColor, tonalElevation, shadowElevation, border, content)
        return
    }
    val custom = color != MaterialTheme.colorScheme.surface
    val fill = if (custom) color.copy(alpha = (color.alpha * 0.85f).coerceAtMost(0.85f)) else Color.Unspecified
    Surface(modifier.liquid(shape, fill = fill), shape, Color.Transparent, contentColor, 0.dp, 0.dp, null, content)
}
