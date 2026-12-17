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
import androidx.compose.ui.graphics.toArgb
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
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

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
    /** Warna kaca untuk menu samping, pil, dan tombol utama (lihat [LIQUID_TINTS]). */
    val tint: String = "DAUN",
    /** Pembiasan tepi kaca, 0..5 (Android 13 ke atas). */
    val refract: Int = 2,
    /** Transparansi tombol Liquid Glass (pil, tombol bulat, tombol halaman): 0 = padat, 100 = paling bening (bawaan 70). */
    val see: Int = 70,
    /** Transparansi bilah dan wadah Liquid Glass (bilah kuas, wadah tombol, bilah atas, panel): 0..100, bawaan 70. */
    val seeBar: Int = 70,
    /**
     * Warna badan kaca (Gaya kaca layar menulis): bila diisi, semua kaca tanpa warna khusus (tombol, bilah, wadah)
     * jadi kaca berwarna ini dengan tulisan putih. [Color.Unspecified] = kaca bening/susu biasa.
     */
    val body: Color = Color.Unspecified,
) {
    /** Kaca gelap: tema gelap atau kaca berwarna (tulisan dan ikon di atasnya putih). */
    val darkGlass: Boolean get() = dark || body != Color.Unspecified

    fun seeFor(button: Boolean): Int = if (button) see else seeBar

    /** Bening kaca (0..[MAX_CLEAR]) untuk transparansi [s]: menipiskan isi kaca susu, kaca bening, dan kaca berwarna. */
    fun clearOf(s: Int): Int = if (liquid) s.coerceIn(0, 100) * MAX_CLEAR / 100 else clear

    /**
     * Seberapa padat lapisan warna di atas kaca: 0 pada transparansi 70 ke atas (kaca seperti biasa), naik sampai
     * padat pada transparansi 0, supaya tombol dan bilah tetap terbaca di atas kertas atau foto yang ramai.
     */
    fun solidOf(s: Int): Float = if (reduce) 0f else ((SEE_DEFAULT - s.coerceIn(0, 100)) / SEE_DEFAULT.toFloat()).coerceIn(0f, 1f)

    /** Di atas transparansi 70: lapisan kaca makin tipis sampai hampir tak terlihat pada 100 (1 = normal). */
    fun thinOf(s: Int): Float = if (reduce) 1f else 1f - (s.coerceIn(0, 100) - SEE_DEFAULT).coerceAtLeast(0) / (100f - SEE_DEFAULT) * 0.88f

    val alpha: Float get() = if (reduce) 0.95f else 1f - clear.coerceIn(0, MAX_CLEAR) / 100f

    /** Warna dasar kaca berwarna. Bening = putih tembus. */
    val tintColor: Color get() = liquidTintColor(tint)

    /** Kaca bening (tanpa warna): tulisan di atasnya ikut warna latar, bukan putih di atas warna. */
    val clearTint: Boolean get() = tint == "BENING"

    /** Keterlihatan isi kaca Liquid Glass: lebih bening daripada kaca biasa supaya latarnya terasa. */
    val liquidFill: Float get() = if (reduce) 0.95f else (alpha * 0.78f).coerceIn(0.2f, 0.95f)

    companion object {
        const val MAX_CLEAR = 60
        const val SEE_DEFAULT = 70
    }
}

val LocalGlass = staticCompositionLocalOf { Glass() }

/** Pilihan warna kaca: kunci → nama. Selain ini, warna sendiri disimpan sebagai "#RRGGBB". */
val LIQUID_TINTS = listOf(
    "BENING" to "Bening", "DAUN" to "Daun", "MINT" to "Mint", "TOSKA" to "Toska", "LANGIT" to "Langit",
    "LAUT" to "Laut", "LAVENDER" to "Lavender", "ANGGUR" to "Anggur", "MAWAR" to "Mawar", "MERAH" to "Merah",
    "SENJA" to "Senja", "EMAS" to "Emas", "KOPI" to "Kopi", "GRAFIT" to "Grafit", "ARANG" to "Arang",
)

fun liquidTintColor(name: String): Color = when (name) {
    "BENING" -> Color.White
    "MINT" -> Color(0xFF2F9A72)
    "TOSKA" -> Color(0xFF1F8A8A)
    "LANGIT" -> Color(0xFF3F7BC0)
    "LAUT" -> Color(0xFF2B4F8E)
    "LAVENDER" -> Color(0xFF7262C4)
    "ANGGUR" -> Color(0xFF7A3C74)
    "MAWAR" -> Color(0xFFC0466C)
    "MERAH" -> Color(0xFFB8382E)
    "SENJA" -> Color(0xFFCC6434)
    "EMAS" -> Color(0xFFB0822A)
    "KOPI" -> Color(0xFF7A5236)
    "GRAFIT" -> Color(0xFF59616B)
    "ARANG" -> Color(0xFF2F3437)
    else -> if (name.startsWith("#")) runCatching { Color(readableTint(android.graphics.Color.parseColor(name))) }.getOrDefault(Color(0xFF508C3A))
        else Color(0xFF508C3A)
}

/** Nama warna kaca untuk ditampilkan. */
fun liquidTintLabel(name: String): String =
    LIQUID_TINTS.firstOrNull { it.first == name }?.second ?: if (name.startsWith("#")) "Warna sendiri" else "Daun"

/** Warna kaca sendiri dibuat cukup gelap supaya tulisan dan ikon putih di atasnya tetap terbaca. */
fun readableTint(argb: Int): Int {
    var c = Color(argb).copy(alpha = 1f)
    var i = 0
    while (c.luminance() > 0.3f && i < 24) { c = lerp(c, Color.Black, 0.07f); i++ }
    return c.toArgb()
}

/** Warna bagian atas (yang kena cahaya) kaca berwarna: lebih terang dan tetap jenuh, seperti kaca hijau di desain. */
private fun tintTop(t: Color): Color = when (t) {
    Color(0xFF508C3A) -> Color(0xFF96CD64)
    Color(0xFF3F7BC0) -> Color(0xFF8EC1F2)
    Color(0xFF7A3C74) -> Color(0xFFC38BBE)
    Color(0xFFCC6434) -> Color(0xFFF6B07A)
    else -> lerp(t, Color.White, 0.3f)
}

/**
 * Asal koordinat latar kaca. Biasanya (0, 0) = pojok jendela utama; di pratinjau pengaturan diisi posisi kotak
 * pratinjau, supaya kaca di dalamnya memotong latar pratinjau, bukan latar layar.
 */
val LocalLiquidOrigin = staticCompositionLocalOf<() -> Offset> { { Offset.Zero } }

/**
 * Akar satu layar (beranda, daftar catatan, layar menulis) di dalam gerak perpindahannya. Kaca mengukur posisinya
 * terhadap akar ini, bukan terhadap layar HP: selama layar di-zoom atau digeser, posisinya tidak berubah, jadi kaca
 * tidak digambar ulang dan latarnya tidak diukur ulang di setiap bingkai (gerak tetap mulus). Layarnya sendiri selalu
 * penuh dan berada di pojok kiri atas jendela, jadi posisi terhadap akarnya sama dengan posisi di jendela saat diam.
 */
class MotionRoot {
    var coords: androidx.compose.ui.layout.LayoutCoordinates? = null
}

val LocalMotionRoot = staticCompositionLocalOf<MotionRoot?> { null }

/** Tandai akar layar untuk [LocalMotionRoot]. */
fun Modifier.motionRoot(root: MotionRoot): Modifier = this.onGloballyPositioned { root.coords = it }

/** Posisi [c] untuk kaca: terhadap akar layarnya bila ada (di jendela yang sama), selain itu terhadap jendela. */
internal fun glassPosition(c: androidx.compose.ui.layout.LayoutCoordinates, root: MotionRoot?, origin: () -> Offset): Offset {
    val r = root?.coords
    if (r != null && r.isAttached && c.isAttached) {
        val same = runCatching { r.findRootCoordinates() === c.findRootCoordinates() }.getOrDefault(false)
        if (same) return runCatching { r.localPositionOf(c, Offset.Zero) }.getOrNull() ?: (c.positionOnScreen() - origin())
    }
    return c.positionOnScreen() - origin()
}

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
    fun paint(c: android.graphics.Canvas, w: Float, h: Float, dark: Boolean, vivid: Boolean, fade: Boolean = false) {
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
        // Latar layar: hutan pekat di atas, memudar ke hijau muda di bawah supaya tulisan gelap tetap terbaca.
        if (fade) {
            val top = if (dark) 0x0010170F else 0x00EEF3E4
            p.shader = android.graphics.LinearGradient(0f, h * 0.22f, 0f, h * 0.62f,
                intArrayOf(top, (if (dark) 0x66 else 0xB8) shl 24 or top), null, android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, h, p)
            p.shader = null
        }
    }

    /** Latar setengah resolusi dan salinan buramnya (diperkecil 8×, lalu diburamkan kotak tiga kali). */
    fun build(w: Int, h: Int, dark: Boolean, blurPx: Float): LiquidBackdrop =
        buildWith(w, h, blurPx) { c, sw, sh -> paint(c, sw, sh, dark, vivid = true, fade = true) }

    /** Seperti [build], tetapi gambarnya dari [painter] (mis. pemandangan pratinjau di pengaturan kaca). */
    fun buildWith(w: Int, h: Int, blurPx: Float, painter: (android.graphics.Canvas, Float, Float) -> Unit): LiquidBackdrop {
        val sw = (w / 2).coerceAtLeast(1)
        val sh = (h / 2).coerceAtLeast(1)
        val sharp = android.graphics.Bitmap.createBitmap(sw, sh, android.graphics.Bitmap.Config.ARGB_8888)
        painter(android.graphics.Canvas(sharp), sw.toFloat(), sh.toFloat())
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
 * Kaca Liquid Glass di balik sebuah komponen: potongan latar yang sudah buram (bila [slice]), isi bening atau
 * berwarna ([tint], gradasi seperti kaca berwarna), kilau di bagian atas, lalu tepi bercahaya dengan sedikit bias
 * warna (merah muda di kiri atas, biru di kanan bawah) di atas isinya. Di Android 13 ke atas pinggir kaca juga
 * membiaskan latar seperti lensa ([Glass.refract]). [float] = panel melayang dengan bayangan lembut di luarnya.
 * Tanpa Liquid Glass, modifier ini tidak melakukan apa-apa.
 */
@Composable
fun Modifier.liquid(
    shape: Shape,
    slice: Boolean = true,
    fill: Color = Color.Unspecified,
    tint: Color = Color.Unspecified,
    float: Boolean = false,
    probe: GlassProbe? = null,
    /** Tombol (pil, tombol bulat, tombol halaman) mengikuti slider Transparansi tombol; selain itu bilah dan wadah. */
    button: Boolean = false,
    /** Selalu kaca susu di tema terang (tidak berganti bening/susu mengikuti latar), mis. label judul di rak yang digulir. */
    milky: Boolean = false,
    /** Pembiasan tepi (lensa); dimatikan untuk kaca kecil yang banyak sekaligus supaya gulir tetap ringan. */
    lens: Boolean = true,
): Modifier {
    val g = LocalGlass.current
    if (!g.liquid) return this
    // Kaca berwarna (Gaya kaca layar menulis): kaca tanpa warna atau isi khusus ikut warna badan kaca.
    val tint = if (tint == Color.Unspecified && fill == Color.Unspecified && g.body != Color.Unspecified) g.body else tint
    val see = g.seeFor(button)
    val clr = g.clearOf(see)
    val back = LocalLiquidBackdrop.current
    val origin = LocalLiquidOrigin.current
    val motionRoot = LocalMotionRoot.current
    val pos = remember { mutableStateOf(Offset.Zero) }
    val measured = remember(back) { androidx.compose.ui.geometry.MutableRect(0f, 0f, -1f, -1f) }
    // Terang latar di balik kaca (0..1, -1 = belum diukur): kaca di atas latar gelap dibuat bening, di atas latar
    // terang dibuat kaca susu, supaya tulisan selalu terbaca apa pun latarnya.
    val ownProbe = remember { GlassProbe() }
    val group = LocalGlassGroup.current
    val lum = group ?: probe ?: ownProbe
    // Kaca berwarna tetap pekat warnanya; slider Bening hanya sedikit menipiskannya.
    val thin = g.thinOf(see)
    val ta = if (g.reduce) 0.96f else (0.9f - clr.coerceIn(0, Glass.MAX_CLEAR) * 0.004f).coerceIn(0.6f, 0.92f) * (0.25f + 0.75f * thin)
    val fillBrush: Brush? = when {
        tint != Color.Unspecified -> Brush.linearGradient(
            listOf(tintTop(tint).copy(alpha = ta), tint.copy(alpha = (ta - 0.06f).coerceAtLeast(0.5f * (0.25f + 0.75f * thin)))),
        )
        fill != Color.Unspecified -> androidx.compose.ui.graphics.SolidColor(fill)
        else -> null
    }
    // Kaca bening (seperti referensi): tipis keputihan, sedikit menggelapkan supaya tulisan putih menonjol.
    val clearK = if (g.reduce) 1f else (1.25f - clr.coerceIn(0, Glass.MAX_CLEAR) / 100f).coerceIn(0.6f, 1.25f)
    val milkA = if (g.reduce) 0.95f else ((1f - clr.coerceIn(0, Glass.MAX_CLEAR) / 100f) * 0.78f).coerceIn(0.2f, 0.95f)
    val clearBrush: Brush = if (g.reduce) androidx.compose.ui.graphics.SolidColor((if (g.dark) Color(0xFF16261B) else Color(0xFF2B3A2E)).copy(alpha = 0.92f))
        else Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.20f * clearK * thin), Color.White.copy(alpha = 0.07f * clearK * thin), Color(0xFF0E1A10).copy(alpha = 0.10f * clearK * thin)),
        )
    val milkyBrush: Brush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = (milkA + 0.14f).coerceAtMost(0.97f) * thin), Color(0xFFF7FAF2).copy(alpha = milkA * thin)),
    )
    val shine = g.shine.coerceIn(0f, 1f)
    val solidK = g.solidOf(see)
    val useSlice = slice && !g.reduce
    val refract = if (useSlice && !g.reduce && lens) g.refract.coerceIn(0, 5) else 0
    return this
        .onGloballyPositioned {
            val p = glassPosition(it, motionRoot, origin)
            val w = it.size.width.toFloat()
            val h = it.size.height.toFloat()
            // Tidak berpindah (mis. selama gerak zoom/geser layar): tidak perlu digambar ulang atau diukur ulang.
            if (measured.left == p.x && measured.top == p.y && measured.right == p.x + w && measured.bottom == p.y + h) return@onGloballyPositioned
            measured.set(p.x, p.y, p.x + w, p.y + h)
            pos.value = p
            val b = back
            // Di dalam kelompok, terang latar diukur oleh kelompoknya, bukan oleh tiap kaca.
            if (b != null && useSlice && group == null) lum.lum = sampleLum(b, p, w, h)
        }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = Path().apply { addOutline(outline) }
            val sw = 1.dp.toPx()
            // Cahaya di bagian dalam tepi (kaca tebal): dua garis tepi lebar yang hanya separuh dalamnya terlihat.
            val glowA = Color.White.copy(alpha = (if (g.dark) 0.06f else 0.10f) * shine)
            val glowB = Color.White.copy(alpha = (if (g.dark) 0.10f else 0.18f) * shine)
            val bottom = Brush.verticalGradient(
                0.72f to Color.White.copy(alpha = 0f),
                1f to Color.White.copy(alpha = (if (g.dark) 0.06f else 0.16f) * shine),
                endY = size.height.coerceAtLeast(1f),
            )
            val top = Brush.verticalGradient(
                0f to Color.White.copy(alpha = (if (g.dark) 0.16f else 0.55f) * shine),
                0.4f to Color.White.copy(alpha = 0f),
                endY = size.height.coerceAtLeast(1f),
            )
            val rim = Brush.linearGradient(
                listOf(
                    Color(0xFFFFC6DE).copy(alpha = 0.75f * shine),
                    Color.White.copy(alpha = (if (g.dark) 0.5f else 1f) * shine),
                    Color.White.copy(alpha = 0.3f * shine),
                    Color(0xFFB6DCFF).copy(alpha = 0.75f * shine),
                ),
                start = Offset.Zero, end = Offset(size.width, size.height),
            )
            // Sudut panel untuk lensa: jari-jari sudut dari bentuknya (lingkaran/pil = setengah tinggi).
            val corner = when (outline) {
                is androidx.compose.ui.graphics.Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
                else -> 0f
            }.coerceAtMost(minOf(size.width, size.height) / 2f)
            val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
            val shadow = if (!float) null else android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.BLACK
                setShadowLayer(16.dp.toPx(), 0f, 6.dp.toPx(), if (g.dark) 0x66000000 else 0x3A14321A)
            }
            val lens = if (refract > 0 && android.os.Build.VERSION.SDK_INT >= 33) Refraction.paint() else null
            onDrawWithContent {
                if (shadow != null) drawIntoCanvas { c ->
                    val n = c.nativeCanvas
                    n.save()
                    val ap = path.asAndroidPath()
                    if (android.os.Build.VERSION.SDK_INT >= 26) n.clipOutPath(ap)
                    n.drawPath(ap, shadow)
                    n.restore()
                }
                clipPath(path) {
                    val b = back
                    val img = b?.soft
                    if (useSlice && b != null && img != null && b.rootW > 0 && b.rootH > 0) drawIntoCanvas { c ->
                        val n = c.nativeCanvas
                        val p = pos.value
                        if (lens != null && android.os.Build.VERSION.SDK_INT >= 33) {
                            Refraction.draw(n, lens, b, img, p.x, p.y, size.width, size.height, corner, refract * 2.dp.toPx())
                        } else {
                            n.save()
                            n.translate(-p.x, -p.y)
                            n.scale(b.rootW.toFloat() / img.width, b.rootH.toFloat() / img.height)
                            n.drawBitmap(img, 0f, 0f, paint)
                            n.restore()
                        }
                    }
                    // Isi: warna pilihan, kaca berwarna, atau otomatis (bening di atas latar gelap, susu di atas latar terang).
                    // Kaca tanpa potongan latar (mis. di atas foto kepala) tidak bisa mengukur latarnya: selalu kaca susu
                    // di tema terang, supaya tidak berganti-ganti saat digulir.
                    val clearStyle = fillBrush == null && (g.dark || (!milky && useSlice && lum.dark))
                    val brush = fillBrush ?: if (clearStyle) clearBrush else milkyBrush
                    drawRect(brush)
                    // Transparansi tombol rendah: lapisan warna padat di atas kaca (warna kaca berwarna, kaca gelap,
                    // atau kaca susu). Kaca dengan isi khusus (ubin fitur di dalam wadah, sorotan, menu) tidak ikut:
                    // wadahnya sendiri sudah memadat, jadi ubinnya tetap terlihat sebagai ubin.
                    if (solidK > 0f) {
                        val over = when {
                            tint != Color.Unspecified -> tint
                            fill != Color.Unspecified -> Color.Unspecified
                            clearStyle -> if (g.dark) Color(0xFF1A2420) else Color(0xFF2C3530)
                            else -> Color(0xFFF7FAF2)
                        }
                        if (over != Color.Unspecified) drawRect(over.copy(alpha = solidK))
                    }
                    drawRect(top)
                    drawRect(bottom)
                    if (shine > 0f) {
                        drawPath(path, glowA, style = Stroke(sw * 9f))
                        drawPath(path, glowB, style = Stroke(sw * 3.5f))
                    }
                }
                drawContent()
                if (shine > 0f) drawPath(path, rim, style = Stroke(sw * 1.7f))
            }
        }
}

/** Hanya mengukur terang latar di balik komponen ini (tanpa menggambar kaca), mis. untuk warna tulisan bilah judul. */
@Composable
fun Modifier.probeLum(probe: GlassProbe): Modifier {
    val back = LocalLiquidBackdrop.current ?: return this
    val origin = LocalLiquidOrigin.current
    val motionRoot = LocalMotionRoot.current
    val measured = remember(back) { androidx.compose.ui.geometry.MutableRect(0f, 0f, -1f, -1f) }
    return onGloballyPositioned {
        val p = glassPosition(it, motionRoot, origin)
        val w = it.size.width.toFloat()
        val h = it.size.height.toFloat()
        if (measured.left == p.x && measured.top == p.y && measured.right == p.x + w && measured.bottom == p.y + h) return@onGloballyPositioned
        measured.set(p.x, p.y, p.x + w, p.y + h)
        probe.lum = sampleLum(back, p, w, h)
    }
}

/**
 * Kaca yang tampil sebagai satu kelompok (mis. semua tombol di bilah atas editor): semuanya memakai satu ukuran
 * terang latar milik kelompok, jadi gayanya seragam. Tanpa ini, tombol di atas bagian latar yang lebih terang jadi
 * kaca susu sendiri dan tampak seperti sedang menyala.
 */
val LocalGlassGroup = androidx.compose.runtime.compositionLocalOf<GlassProbe?> { null }

/** Ukuran terang latar yang dipakai: milik kelompok bila ada, selain itu milik kaca ini sendiri. */
@Composable
@ReadOnlyComposable
fun GlassProbe.effective(): GlassProbe = LocalGlassGroup.current ?: this

/** Batas terang latar: di atasnya kaca jadi kaca susu bertulisan gelap. */
const val LIGHT_BEHIND = 0.62f

/**
 * Hasil ukur terang latar di balik sebuah kaca (diisi oleh [liquid]). [dark] baru berganti bila terangnya jelas
 * melewati batas (dengan jeda naik-turun), jadi kaca yang bergeser saat digulir tidak berkedip bolak-balik antara
 * kaca bening dan kaca susu. Terangnya sendiri bukan state, jadi menggulir tidak membuat isi panel digambar ulang.
 */
class GlassProbe {
    /** Latar di belakang gelap (kaca bening, tulisan putih). Awalnya terang (kaca susu) sampai diukur. */
    var dark by androidx.compose.runtime.mutableStateOf(false)
        private set
    var lum: Float = -1f
        set(v) {
            field = v
            if (v < 0f) return
            if (!dark && v < LIGHT_BEHIND - 0.06f) dark = true
            else if (dark && v > LIGHT_BEHIND + 0.06f) dark = false
        }
}

/** Rata-rata terang latar buram di kotak ([x], [y], [w], [h]) layar: beberapa titik saja, jadi murah. */
private fun sampleLum(b: LiquidBackdrop, x: Float, y: Float, w: Float, h: Float): Float = runCatching {
    val img = b.soft ?: b.sharp
    val sx = img.width.toFloat() / b.rootW.coerceAtLeast(1)
    val sy = img.height.toFloat() / b.rootH.coerceAtLeast(1)
    var sum = 0f
    var n = 0
    for (i in 0..4) for (j in 0..2) {
        val px = ((x + w * (0.1f + 0.2f * i)) * sx).toInt().coerceIn(0, img.width - 1)
        val py = ((y + h * (0.2f + 0.3f * j)) * sy).toInt().coerceIn(0, img.height - 1)
        val c = img.getPixel(px, py)
        sum += (0.2126f * ((c shr 16) and 255) + 0.7152f * ((c shr 8) and 255) + 0.0722f * (c and 255)) / 255f
        n++
    }
    sum / n
}.getOrDefault(-1f)

private fun sampleLum(b: LiquidBackdrop, p: Offset, w: Float, h: Float) = sampleLum(b, p.x, p.y, w, h)

/**
 * Lensa di pinggir kaca (Android 13 ke atas): di dekat tepi, latar ditarik ke dalam dan sedikit dipisah warnanya
 * (merah dan biru bergeser berbeda), seperti tepi kaca tebal. Bagian tengah tetap latar buram biasa.
 */
@androidx.annotation.RequiresApi(33)
private object Refraction {
    private const val SRC = """
        uniform shader soft;
        uniform shader sharp;
        uniform float2 size;
        uniform float radius;
        uniform float k;
        uniform float2 origin;
        uniform float2 softScale;
        uniform float2 sharpScale;
        half4 main(float2 p) {
            float2 h = size * 0.5;
            float2 d = p - h;
            float2 q = abs(d) - (h - float2(radius));
            float sd = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
            float band = 4.0 + k * 3.0;
            float t = clamp(1.0 + sd / band, 0.0, 1.0);
            t = t * t;
            float2 n = float2(0.0);
            if (q.x > 0.0 && q.y > 0.0) { n = normalize(q) * sign(d); }
            else if (q.x > q.y) { n = float2(sign(d.x), 0.0); }
            else { n = float2(0.0, sign(d.y)); }
            float2 off = -n * t * k * 2.5;
            float2 b = p + origin;
            half4 s0 = soft.eval((b + off) * softScale);
            half4 e0 = sharp.eval((b + off) * sharpScale);
            half er = sharp.eval((b + off * 1.4) * sharpScale).r;
            half eb = sharp.eval((b + off * 0.6) * sharpScale).b;
            half4 edge = half4(er, e0.g, eb, e0.a);
            return mix(s0, edge, half(t * 0.75));
        }
    """
    private var shader: android.graphics.RuntimeShader? = null
    private var failed = false
    private var bound: LiquidBackdrop? = null

    fun paint(): android.graphics.Paint? {
        if (failed) return null
        if (shader == null) shader = runCatching { android.graphics.RuntimeShader(SRC) }.onFailure { failed = true }.getOrNull()
        return shader?.let { android.graphics.Paint().apply { this.shader = it } }
    }

    fun draw(
        c: android.graphics.Canvas, paint: android.graphics.Paint, b: LiquidBackdrop, soft: android.graphics.Bitmap,
        x: Float, y: Float, w: Float, h: Float, radius: Float, k: Float,
    ) {
        val s = shader ?: return
        runCatching {
            if (bound !== b) {
                val clamp = android.graphics.Shader.TileMode.CLAMP
                s.setInputShader("soft", android.graphics.BitmapShader(soft, clamp, clamp))
                s.setInputShader("sharp", android.graphics.BitmapShader(b.sharp, clamp, clamp))
                bound = b
            }
            s.setFloatUniform("size", w, h)
            s.setFloatUniform("radius", radius)
            s.setFloatUniform("k", k)
            s.setFloatUniform("origin", x, y)
            s.setFloatUniform("softScale", soft.width.toFloat() / b.rootW, soft.height.toFloat() / b.rootH)
            s.setFloatUniform("sharpScale", b.sharp.width.toFloat() / b.rootW, b.sharp.height.toFloat() / b.rootH)
            paint.shader = s
            c.drawRect(0f, 0f, w, h, paint)
        }.onFailure { failed = true }
    }
}

/** Isi kaca di atas foto atau warna sendiri (tanpa potongan latar), mis. untuk pil di kepala halaman. */
@Composable
@ReadOnlyComposable
fun glassTint(): Color {
    val g = LocalGlass.current
    return if (g.clearTint) Color.Unspecified else g.tintColor
}

/** Warna tulisan di atas kaca berwarna: putih; di atas kaca bening ikut tema. */
@Composable
@ReadOnlyComposable
fun onGlassTint(): Color {
    val g = LocalGlass.current
    return if (g.clearTint && !g.dark) Color(0xFF1C2A1E) else Color.White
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
    /** Liquid Glass: ikut slider Transparansi tombol (mis. pil halaman ‹ ›), bukan Transparansi bilah. */
    button: Boolean = false,
    content: @Composable () -> Unit,
) {
    val g = LocalGlass.current
    if (!g.liquid) {
        Surface(modifier, shape, color, contentColor, tonalElevation, shadowElevation, border, content)
        return
    }
    val custom = color != MaterialTheme.colorScheme.surface
    val fill = if (custom) color.copy(alpha = (color.alpha * 0.85f).coerceAtMost(0.85f)) else Color.Unspecified
    val probe = remember { GlassProbe() }
    // Bilah dan panel bersudut bulat melayang dengan bayangan lembut; bilah persegi menempel di tepi layar.
    val m = modifier.liquid(shape, fill = fill, float = shape != RectangleShape, probe = probe, button = button)
    if (custom) {
        Surface(m, shape, Color.Transparent, contentColor, 0.dp, 0.dp, null, content)
        return
    }
    // Kaca bening di atas latar gelap: tulisan dan ikon di dalamnya jadi putih (warna tema di-dalam-kan sementara).
    GlassInk(dark = g.darkGlass || probe.effective().dark) { ink ->
        Surface(m, shape, Color.Transparent, ink, 0.dp, 0.dp, null, content)
    }
}

/**
 * Warna tulisan di atas kaca: [dark] = latar di belakangnya gelap, jadi tulisan, ikon, dan garis bantu tema dibuat
 * terang; selain itu warna tema biasa.
 */
@Composable
fun GlassInk(dark: Boolean, content: @Composable (Color) -> Unit) {
    val cs = MaterialTheme.colorScheme
    // Warna dasar tema aplikasi (bukan warna kaca di luarnya), supaya kaca di dalam kaca tetap benar.
    val base = LocalBaseScheme.current ?: cs
    val light = dark && !LocalGlass.current.dark
    // Pilihan pengguna untuk layar menulis dan baca (Gaya tulisan); kosong = otomatis.
    val bar = LocalBarInk.current
    val custom = bar.ink != Color.Unspecified
    val ink = if (custom) bar.ink.copy(alpha = 1f) else if (light) Color.White else base.onSurface
    // Warna utama untuk ikon aktif, tombol teks ("Sunting"), dan lencana. Di atas kaca gelap warna utama yang gelap
    // (mis. Daun, Anggur) dibuat jauh lebih terang supaya tetap terbaca dan tetap tampak berwarna.
    val bp = base.primary
    val primary = when {
        bar.active != Color.Unspecified -> bar.active.copy(alpha = 1f)
        light && bp.luminance() < 0.45f -> androidx.compose.ui.graphics.lerp(bp, Color.White, 0.62f)
        else -> bp
    }
    val onPrimary = if (primary.luminance() > 0.5f) Color(0xFF14201A) else Color.White
    // Susunannya selalu sama (tema lalu warna isi), jadi isi panel tidak dibuat ulang saat tulisannya berganti warna.
    MaterialTheme(
        colorScheme = if (light || custom) cs.copy(
            primary = primary, onPrimary = onPrimary,
            onSurface = ink, onSurfaceVariant = ink.copy(alpha = 0.8f), onBackground = ink,
            outline = ink.copy(alpha = 0.45f), outlineVariant = ink.copy(alpha = 0.22f),
            // Banyak tombol memakai surfaceVariant dengan alfa sendiri (mis. 0,7): di kaca gelap warnanya dibuat hijau
            // keabuan gelap supaya tombol tetap tampak kaca gelap dan tulisan putihnya terbaca.
            surfaceVariant = if (light) Color(0xFF4A5C4C).copy(alpha = 0.35f) else base.surfaceVariant,
        ) else cs.copy(
            primary = primary, onPrimary = onPrimary,
            onSurface = base.onSurface, onSurfaceVariant = base.onSurfaceVariant, onBackground = base.onBackground,
            outline = base.outline, outlineVariant = base.outlineVariant, surfaceVariant = base.surfaceVariant,
        ),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides ink) { content(ink) }
    }
}

/**
 * Warna tulisan dan ikon bilah serta tanda tombol aktif pilihan pengguna di layar menulis dan Mode baca (Gaya tulisan).
 * [Color.Unspecified] = otomatis (putih di kaca gelap, gelap di kaca terang). Menu dan jendela tidak ikut.
 */
data class BarInk(val ink: Color = Color.Unspecified, val active: Color = Color.Unspecified)

val LocalBarInk = staticCompositionLocalOf { BarInk() }

/** Warna tema aplikasi yang asli (diisi HanaTheme), untuk mengembalikan warna tulisan di dalam kaca bersarang. */
val LocalBaseScheme = staticCompositionLocalOf<androidx.compose.material3.ColorScheme?> { null }

/**
 * Warna tanda aktif (pil kelompok terbuka, tombol fitur menyala): pilihan pengguna; di kaca berwarna versi pucat warna
 * kaca (bertulisan gelap) supaya beda dari kaca biasa; selain itu warna kaca atau warna utama.
 */
@Composable
fun glassActiveColor(): Color {
    val g = LocalGlass.current
    val bar = LocalBarInk.current
    if (bar.active != Color.Unspecified) return bar.active
    if (g.body != Color.Unspecified) return lerp(g.body, Color.White, 0.8f)
    return glassTint().let { if (it == Color.Unspecified) (LocalBaseScheme.current ?: MaterialTheme.colorScheme).primary else it }
}
