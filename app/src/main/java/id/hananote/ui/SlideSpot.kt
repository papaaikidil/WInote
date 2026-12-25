package id.hananote.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Pengaturan sorotan frame dan gerak kamera saat presentasi kanvas. Semua nilai 0..1. */
data class SlideLook(
    /** Menjauh dulu sebelum pindah ke frame berikutnya; bila mati, meluncur lurus. */
    val arc: Boolean = true,
    val depth: Float = 0.55f,
    val dim: Float = 0.62f,
    val soft: Float = 0.45f,
    val blur: Float = 0.35f,
    val distance: Float = 0.2f,
    /** Seberapa jauh gradasi gelap merambat masuk ke dalam frame. */
    val inward: Float = 0f,
    /** Kecepatan kamera: 0,5 = biasa. */
    val speed: Float = 0.5f,
) {
    /** Pengali lama gerak kamera: 2 (paling pelan) sampai 0,5 (paling cepat). */
    val slowness: Float get() = 2f.pow(1f - 2f * speed)

    fun save(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("arc", arc).putFloat("depth", depth).putFloat("dim", dim)
            .putFloat("soft", soft).putFloat("blur", blur).putFloat("distance", distance)
            .putFloat("inward", inward).putFloat("speed", speed).apply()
    }

    companion object {
        private const val PREFS = "sorotan_slide"

        fun load(context: Context): SlideLook {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val d = SlideLook()
            return SlideLook(
                p.getBoolean("arc", d.arc), p.getFloat("depth", d.depth), p.getFloat("dim", d.dim),
                p.getFloat("soft", d.soft), p.getFloat("blur", d.blur), p.getFloat("distance", d.distance),
                p.getFloat("inward", d.inward), p.getFloat("speed", d.speed),
            )
        }

        /** Pilihan siap pakai: hanya sorotannya, gerak kamera tidak diubah. */
        val PRESETS = listOf(
            "Lembut" to SlideLook(dim = 0.42f, soft = 0.7f, blur = 0.15f, distance = 0.25f),
            "Fokus" to SlideLook(),
            "Sinema" to SlideLook(dim = 0.85f, soft = 0.35f, blur = 0.7f, distance = 0.08f),
        )
    }
}

/**
 * Lampu sorot: di dalam frame tetap terang dan tajam; di luarnya menggelap bergradasi dan makin buram.
 * Dipakai satu tampilan saja (tidak aman dipakai bersama antarutas).
 */
class Spotlight {
    private var dimMask: Bitmap? = null
    private var blurMask: Bitmap? = null
    private var dimPx = IntArray(0)
    private var blurPx = IntArray(0)
    private val blurred = object : LinkedHashMap<String, Bitmap>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 3
    }
    private val filter = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val keep = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val full = RectF()
    private val matrix = Matrix()

    fun clear() {
        blurred.clear()
    }

    /**
     * Gambar sorotan di atas isi yang sudah tergambar. [source] adalah gambar isi yang sama, yang di layar
     * terletak di [at]; [radius] jarak buram dalam piksel layar ketika lebarnya [settledWidth].
     */
    fun draw(
        c: Canvas, width: Int, height: Int, box: RectF, strength: Float, look: SlideLook,
        key: String, source: Bitmap, at: RectF, settledWidth: Float, density: Float,
    ) {
        if (strength <= 0f || width <= 0 || height <= 0) return
        val mw = max(2, width / 8)
        val mh = max(2, height / 8)
        if (dimMask?.width != mw || dimMask?.height != mh) {
            dimMask = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
            blurMask = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
            dimPx = IntArray(mw * mh)
            blurPx = IntArray(mw * mh)
        }
        val short = min(width, height).toFloat()
        val feather = max(2f, look.soft * short * 0.45f)
        val from = look.distance * short * 0.35f
        val ramp = max(short * 0.08f, feather * 0.7f)
        // Gradasi gelap boleh mulai dari dalam frame; buramnya tetap dihitung dari tepi frame.
        val inset = look.inward * min(box.width(), box.height()).coerceAtLeast(0f) * 0.45f
        val reach = feather + inset
        val sx = width.toFloat() / mw
        val sy = height.toFloat() / mh
        var i = 0
        for (y in 0 until mh) {
            val py = (y + 0.5f) * sy
            val dy = max(0f, max(box.top - py, py - box.bottom))
            for (x in 0 until mw) {
                val px = (x + 0.5f) * sx
                val dx = max(0f, max(box.left - px, px - box.right))
                val d = if (dx == 0f) dy else if (dy == 0f) dx else hypot(dx, dy)
                val ix = max(0f, max(box.left + inset - px, px - (box.right - inset)))
                val iy = max(0f, max(box.top + inset - py, py - (box.bottom - inset)))
                val inner = if (ix == 0f) iy else if (iy == 0f) ix else hypot(ix, iy)
                dimPx[i] = (look.dim * 255f * smooth(inner / reach) * strength).roundToInt() shl 24
                blurPx[i] = (255f * smooth((d - from) / ramp) * strength).roundToInt() shl 24
                i++
            }
        }
        full.set(0f, 0f, width.toFloat(), height.toFloat())
        if (look.blur > 0.01f) {
            val small = blurred(key, source, look.blur * 14f * density, settledWidth)
            if (small != null) {
                val mask = blurMask!!
                mask.setPixels(blurPx, 0, mw, 0, 0, mw, mh)
                val save = c.saveLayer(full, null)
                c.drawBitmap(small, null, at, filter)
                c.drawBitmap(mask, null, full, keep)
                c.restoreToCount(save)
            }
        }
        val mask = dimMask!!
        mask.setPixels(dimPx, 0, mw, 0, 0, mw, mh)
        c.drawBitmap(mask, null, full, filter)
    }

    private fun smooth(t: Float): Float {
        val v = t.coerceIn(0f, 1f)
        return v * v * (3f - 2f * v)
    }

    /** Salinan kecil [source] yang sudah diburamkan; dibuat sekali per [key] dan tingkat buram. */
    private fun blurred(key: String, source: Bitmap, screenRadius: Float, settledWidth: Float): Bitmap? {
        if (source.isRecycled || settledWidth <= 0f) return null
        val w = max(2, min(480, source.width / 2))
        val h = max(2, (w.toFloat() * source.height / source.width).roundToInt())
        val radius = (screenRadius * w / settledWidth).roundToInt().coerceIn(1, 24)
        val name = "$key:$radius"
        blurred[name]?.let { return it }
        return runCatching {
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            matrix.setScale(w.toFloat() / source.width, h.toFloat() / source.height)
            Canvas(out).drawBitmap(source, matrix, filter)
            val a = IntArray(w * h)
            val b = IntArray(w * h)
            out.getPixels(a, 0, w, 0, 0, w, h)
            repeat(2) {
                box(a, b, w, h, radius, 1, w)
                box(b, a, h, w, radius, w, 1)
            }
            out.setPixels(a, 0, w, 0, 0, w, h)
            blurred[name] = out
            out
        }.getOrNull()
    }

    /** Rata-rata bergerak satu arah: [lines] baris sepanjang [len], langkah antar piksel [step], antar baris [next]. */
    private fun box(src: IntArray, dst: IntArray, len: Int, lines: Int, r: Int, step: Int, next: Int) {
        val n = r * 2 + 1
        for (line in 0 until lines) {
            val start = line * next
            var a = 0
            var red = 0
            var g = 0
            var bl = 0
            for (k in -r..r) {
                val p = src[start + k.coerceIn(0, len - 1) * step]
                a += p ushr 24; red += p shr 16 and 0xFF; g += p shr 8 and 0xFF; bl += p and 0xFF
            }
            for (x in 0 until len) {
                dst[start + x * step] = (a / n shl 24) or (red / n shl 16) or (g / n shl 8) or (bl / n)
                val add = src[start + min(len - 1, x + r + 1) * step]
                val sub = src[start + max(0, x - r) * step]
                a += (add ushr 24) - (sub ushr 24)
                red += (add shr 16 and 0xFF) - (sub shr 16 and 0xFF)
                g += (add shr 8 and 0xFF) - (sub shr 8 and 0xFF)
                bl += (add and 0xFF) - (sub and 0xFF)
            }
        }
    }
}
