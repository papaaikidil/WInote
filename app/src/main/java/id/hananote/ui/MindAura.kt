package id.hananote.ui

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Lapisan gradasi di belakang ide: hidup/mati, warna, kelembutan baur (0..1), dan kepekatan (0..1). */
data class MindAlas(val on: Boolean = true, val color: Int = WHITE, val soft: Float = 0.7f, val strength: Float = 0.88f) {
    private val bright: Float get() = Color.red(color) * 0.299f + Color.green(color) * 0.587f + Color.blue(color) * 0.114f

    /** Alasnya gelap atau sangat tipis: tulisan gelap tidak akan terbaca. */
    val lightText: Boolean get() = strength < 0.4f || bright < 130f

    fun save(e: SharedPreferences.Editor): SharedPreferences.Editor =
        e.putBoolean("alas_aktif", on).putInt("alas_warna", color).putFloat("alas_gradasi", soft).putFloat("alas_pekat", strength)

    companion object {
        const val WHITE = -1
        /** Putih lama yang kekuningan; diganti putih asli. */
        private const val OLD_WHITE = 0xFFF6F3EC.toInt()

        fun read(p: SharedPreferences) = MindAlas(
            p.getBoolean("alas_aktif", true),
            p.getInt("alas_warna", WHITE).let { if (it == OLD_WHITE) WHITE else it },
            p.getFloat("alas_gradasi", 0.7f).coerceIn(0f, 1f),
            p.getFloat("alas_pekat", 0.88f).coerceIn(0f, 1f),
        )
    }
}

/**
 * Satu bayangan lembut gabungan dari kotak-kotak dan garis-garis, mengikuti bentuknya. Semua bentuk digambar
 * dulu ke gambar kecil lalu dikaburkan sekaligus, sehingga menyatu tanpa sambungan. [dst] dalam satuan peta.
 */
class MindAura private constructor(private val bitmap: Bitmap, private val dst: RectF) {
    companion object {
        fun make(boxes: List<RectF>, lines: List<Path>, soft: Float): MindAura? {
            if (boxes.isEmpty()) return null
            val pad = 6f + soft * 26f
            val blur = soft * 60f
            val area = RectF(boxes[0])
            for (b in boxes) area.union(b)
            area.inset(-pad - 4f, -pad - 4f)
            // Makin kabur, makin kecil gambarnya boleh dibuat.
            val q = min(0.6f, 800f / (max(area.width(), area.height()) + blur * 2f))
            val bmp = Bitmap.createBitmap(
                ceil(area.width() * q).toInt().coerceAtLeast(1), ceil(area.height() * q).toInt().coerceAtLeast(1), Bitmap.Config.ALPHA_8,
            )
            val c = Canvas(bmp)
            c.scale(q, q)
            c.translate(-area.left, -area.top)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val r = RectF()
            for (b in boxes) {
                r.set(b)
                r.inset(-pad, -pad)
                val corner = min(r.height() / 2f, 16f + soft * 60f)
                c.drawRoundRect(r, corner, corner, paint)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 8f + pad * 1.3f
            for (p in lines) c.drawPath(p, paint)
            val radius = blur * q
            if (radius < 1f) return MindAura(bmp, RectF(area.left, area.top, area.left + bmp.width / q, area.top + bmp.height / q))
            val offset = IntArray(2)
            val soften = Paint().apply { maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL) }
            val out = bmp.extractAlpha(soften, offset)
            val left = area.left + offset[0] / q
            val top = area.top + offset[1] / q
            return MindAura(out, RectF(left, top, left + out.width / q, top + out.height / q))
        }

        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)

        private fun one(c: Canvas, a: MindAura, color: Int, alpha: Float) {
            paint.color = (color and 0x00FFFFFF) or ((alpha.coerceIn(0f, 1f) * 255f).roundToInt() shl 24)
            c.drawBitmap(a.bitmap, null, a.dst, paint)
        }

        /** Gambar peralihan dari [a] ke [b] (kemajuan [t]) dengan kepekatan [total]; boleh salah satunya kosong. */
        fun blend(c: Canvas, a: MindAura?, b: MindAura?, t: Float, color: Int, total: Float) {
            if (total <= 0f) return
            if (a === b || t >= 1f) {
                if (b != null) one(c, b, color, total)
                return
            }
            val area = RectF()
            a?.let { area.set(it.dst) }
            b?.let { if (area.isEmpty) area.set(it.dst) else area.union(it.dst) }
            if (area.isEmpty) return
            val save = c.saveLayerAlpha(area, (total.coerceIn(0f, 1f) * 255f).roundToInt())
            if (a != null) one(c, a, color, 1f - t)
            if (b != null) {
                paint.xfermode = add
                one(c, b, color, t)
                paint.xfermode = null
            }
            c.restoreToCount(save)
        }
    }
}
