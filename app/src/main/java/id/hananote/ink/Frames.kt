package id.hananote.ink

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.LruCache
import id.hananote.data.FrameItem
import id.hananote.data.FrameShape
import java.io.File
import java.util.EnumMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Bingkai foto: bentuknya, foto yang menutupi bentuk itu, dan tepi yang memudar sampai bening.
 *
 * Bingkai bertepi tegas digambar dengan foto sebagai shader yang mengisi jalur bentuknya (tepi halus di layar,
 * tetap vektor di PDF). Bingkai bertepi pudar memakai topeng bentuk yang dikaburkan: foto digambar di lapisan
 * sendiri lalu hanya bagian yang tertutup topeng yang dibiarkan, jadi tepinya menyatu dengan kertas di bawahnya.
 */
object Frames {
    private const val EMPTY_FILL = 0xFFE3E7EF.toInt()
    private const val EMPTY_INK = 0xFF98A0AE.toInt()

    private val unitPaths = EnumMap<FrameShape, Path>(FrameShape::class.java)
    private val tmpPath = ThreadLocal.withInitial { Path() }
    private val tmpRect = ThreadLocal.withInitial { RectF() }
    private val tmpRect2 = ThreadLocal.withInitial { RectF() }
    private val tmpMatrix = ThreadLocal.withInitial { Matrix() }
    private val maskPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val srcIn = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)

    /** Topeng tepi pudar yang sudah dibuat (ukurannya kecil; diperbesar halus saat digambar). */
    private val masks = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    // ---------------- bentuk ----------------

    /** Perbandingan tinggi : lebar bingkai baru untuk bentuk ini. */
    fun aspect(shape: FrameShape): Float = when {
        shape.square -> 1f
        shape == FrameShape.POLAROID -> FrameItem.POLAROID_RATIO
        else -> when (shape) {
            FrameShape.ARCH -> 1.3f
            FrameShape.LEAF, FrameShape.DIAMOND -> 1f
            FrameShape.TRIANGLE, FrameShape.HEXAGON -> 0.87f
            FrameShape.PENTAGON -> 0.95f
            FrameShape.CLOUD -> 0.68f
            FrameShape.BLOB -> 0.9f
            FrameShape.SPEECH, FrameShape.FILM -> 0.8f
            else -> 0.75f
        }
    }

    /** Jalur bentuk [shape] yang mengisi kotak (l, t, w, h). */
    fun path(shape: FrameShape, l: Float, t: Float, w: Float, h: Float, out: Path, custom: FloatArray? = null): Path {
        out.reset()
        val r = l + w
        val b = t + h
        val m = min(w, h)
        when (shape) {
            FrameShape.RECT, FrameShape.POLAROID -> out.addRect(l, t, r, b, Path.Direction.CW)
            FrameShape.CUSTOM -> {
                if (custom == null || custom.size < 6) {
                    out.addRect(l, t, r, b, Path.Direction.CW)
                } else {
                    out.moveTo(l + custom[0] * w, t + custom[1] * h)
                    var i = 2
                    while (i + 1 < custom.size) { out.lineTo(l + custom[i] * w, t + custom[i + 1] * h); i += 2 }
                    out.close()
                }
            }
            FrameShape.ROUNDED -> out.addRoundRect(l, t, r, b, m * 0.16f, m * 0.16f, Path.Direction.CW)
            FrameShape.FILM -> out.addRoundRect(l, t, r, b, m * 0.025f, m * 0.025f, Path.Direction.CW)
            FrameShape.CIRCLE, FrameShape.OVAL -> out.addOval(l, t, r, b, Path.Direction.CW)
            FrameShape.ARCH -> {
                val rad = min(w / 2f, h)
                out.moveTo(l, b)
                out.lineTo(l, t + rad)
                out.arcTo(RectF(l, t, r, t + rad * 2f), 180f, 180f, false)
                out.lineTo(r, b)
                out.close()
            }
            FrameShape.LEAF -> {
                val k = m * 0.5f
                out.addRoundRect(RectF(l, t, r, b), floatArrayOf(k, k, 0f, 0f, k, k, 0f, 0f), Path.Direction.CW)
            }
            else -> {
                val unit = unitPath(shape)
                val mx = tmpMatrix.get() ?: Matrix()
                mx.setScale(w, h)
                mx.postTranslate(l, t)
                out.set(unit)
                out.transform(mx)
            }
        }
        return out
    }

    /** Bentuk dalam kotak satuan 0..1 (dihitung sekali). */
    private fun unitPath(shape: FrameShape): Path = synchronized(unitPaths) {
        unitPaths.getOrPut(shape) { buildUnit(shape) }
    }

    private fun buildUnit(shape: FrameShape): Path {
        val p = Path()
        when (shape) {
            FrameShape.TRIANGLE -> polygon(p, listOf(0.5f to 0f, 1f to 1f, 0f to 1f))
            FrameShape.DIAMOND -> polygon(p, listOf(0.5f to 0f, 1f to 0.5f, 0.5f to 1f, 0f to 0.5f))
            FrameShape.PENTAGON -> polygon(p, regular(5, -90f) { 0.5f })
            FrameShape.HEXAGON -> polygon(p, listOf(0.25f to 0f, 0.75f to 0f, 1f to 0.5f, 0.75f to 1f, 0.25f to 1f, 0f to 0.5f))
            FrameShape.STAR -> polygon(p, regular(10, -90f) { if (it % 2 == 0) 0.5f else 0.25f })
            FrameShape.HEART -> {
                p.moveTo(0.5f, 1f)
                p.cubicTo(0.18f, 0.80f, 0f, 0.58f, 0f, 0.32f)
                p.cubicTo(0f, 0.13f, 0.14f, 0f, 0.29f, 0f)
                p.cubicTo(0.39f, 0f, 0.46f, 0.06f, 0.5f, 0.16f)
                p.cubicTo(0.54f, 0.06f, 0.61f, 0f, 0.71f, 0f)
                p.cubicTo(0.86f, 0f, 1f, 0.13f, 1f, 0.32f)
                p.cubicTo(1f, 0.58f, 0.82f, 0.80f, 0.5f, 1f)
                p.close()
            }
            FrameShape.FLOWER -> {
                val n = 8
                val pr = 0.17f
                val d = 0.33f
                p.addCircle(0.5f, 0.5f, d, Path.Direction.CW)
                for (k in 0 until n) {
                    val a = k * 2.0 * PI / n - PI / 2
                    val petal = Path().apply { addCircle(0.5f + d * cos(a).toFloat(), 0.5f + d * sin(a).toFloat(), pr, Path.Direction.CW) }
                    p.op(petal, Path.Op.UNION)
                }
            }
            FrameShape.CLOUD -> {
                p.addRoundRect(RectF(0.04f, 0.50f, 0.96f, 0.92f), 0.2f, 0.2f, Path.Direction.CW)
                for ((cx, cy, r) in listOf(Triple(0.24f, 0.60f, 0.22f), Triple(0.47f, 0.38f, 0.30f), Triple(0.74f, 0.52f, 0.24f))) {
                    p.op(Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }, Path.Op.UNION)
                }
            }
            FrameShape.BLOB -> {
                val rad = floatArrayOf(0.50f, 0.43f, 0.49f, 0.41f, 0.47f, 0.44f)
                smoothClosed(p, regular(6, -75f) { rad[it] })
            }
            FrameShape.SPEECH -> {
                p.addRoundRect(RectF(0f, 0f, 1f, 0.8f), 0.16f, 0.16f, Path.Direction.CW)
                val tail = Path().apply {
                    moveTo(0.2f, 0.7f)
                    lineTo(0.42f, 0.78f)
                    lineTo(0.14f, 1f)
                    close()
                }
                p.op(tail, Path.Op.UNION)
            }
            else -> p.addRect(0f, 0f, 1f, 1f, Path.Direction.CW)
        }
        // Rentangkan supaya bentuknya tepat mengisi kotak satuan.
        val b = RectF()
        p.computeBounds(b, true)
        if (b.width() > 0f && b.height() > 0f) {
            val mx = Matrix()
            mx.setRectToRect(b, RectF(0f, 0f, 1f, 1f), Matrix.ScaleToFit.FILL)
            p.transform(mx)
        }
        return p
    }

    private fun regular(n: Int, startDeg: Float, radius: (Int) -> Float): List<Pair<Float, Float>> =
        List(n) { k ->
            val a = Math.toRadians((startDeg + k * 360f / n).toDouble())
            val r = radius(k)
            (0.5f + r * cos(a).toFloat()) to (0.5f + r * sin(a).toFloat())
        }

    private fun polygon(p: Path, pts: List<Pair<Float, Float>>) {
        p.moveTo(pts[0].first, pts[0].second)
        for (i in 1 until pts.size) p.lineTo(pts[i].first, pts[i].second)
        p.close()
    }

    /** Kurva tertutup yang halus melewati semua titik (Catmull-Rom). */
    private fun smoothClosed(p: Path, pts: List<Pair<Float, Float>>) {
        val n = pts.size
        p.moveTo(pts[0].first, pts[0].second)
        for (i in 0 until n) {
            val p0 = pts[(i - 1 + n) % n]
            val p1 = pts[i]
            val p2 = pts[(i + 1) % n]
            val p3 = pts[(i + 2) % n]
            p.cubicTo(
                p1.first + (p2.first - p0.first) / 6f, p1.second + (p2.second - p0.second) / 6f,
                p2.first - (p3.first - p1.first) / 6f, p2.second - (p3.second - p1.second) / 6f,
                p2.first, p2.second,
            )
        }
        p.close()
    }

    /** Bagian foto: seluruh kotak bingkai, kecuali bingkai berhias (polaroid, film) yang punya tepi sendiri. */
    fun photoRect(shape: FrameShape, l: Float, t: Float, w: Float, h: Float, out: RectF): RectF {
        when (shape) {
            FrameShape.POLAROID -> {
                val m = w * 0.06f
                val side = w - 2f * m
                val ph = min(side, h - m * 2.5f).coerceAtLeast(1f)
                out.set(l + m, t + m, l + w - m, t + m + ph)
            }
            FrameShape.FILM -> {
                val band = h * 0.15f
                val side = min(h * 0.05f, w * 0.05f)
                out.set(l + side, t + band, l + w - side, t + h - band)
            }
            else -> out.set(l, t, l + w, t + h)
        }
        return out
    }

    fun photoRect(f: FrameItem, out: RectF): RectF = photoRect(f.shape, f.x, f.y, f.w, f.h, out)

    /** Jalur bagian foto (tanpa tepi hiasan), untuk menggambar, menyorot, atau mengetes sentuhan. */
    fun photoPath(f: FrameItem, out: Path): Path {
        val r = photoRect(f, tmpRect2.get() ?: RectF())
        val s = if (f.shape.decorated) FrameShape.RECT else f.shape
        return path(s, r.left, r.top, r.width(), r.height(), out, f.custom)
    }

    /** Jalur bentuk luar bingkai (seluruhnya, termasuk tepi hiasan). */
    fun outerPath(f: FrameItem, out: Path): Path = path(f.shape, f.x, f.y, f.w, f.h, out, f.custom)

    // ---------------- letak foto ----------------

    /**
     * Kotak foto utuh (bw x bh piksel) yang menutupi kotak [photo] dengan perbesaran dan geseran bingkai: foto
     * selalu menutupi seluruh bagian foto, sisanya terpotong.
     */
    fun imageRect(photo: RectF, bw: Int, bh: Int, zoom: Float, panX: Float, panY: Float, out: RectF): RectF {
        val s = max(photo.width() / bw.coerceAtLeast(1), photo.height() / bh.coerceAtLeast(1)) * zoom
        val dw = bw * s
        val dh = bh * s
        val ox = (dw - photo.width()) / 2f
        val oy = (dh - photo.height()) / 2f
        val cx = photo.centerX() + panX * ox
        val cy = photo.centerY() + panY * oy
        out.set(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f)
        return out
    }

    /** Sisa foto yang terpotong di tiap sisi (setengah lebihnya), untuk mengubah geseran jari jadi [FrameItem.panX]. */
    fun overflow(f: FrameItem, bw: Int, bh: Int): Pair<Float, Float> {
        val photo = photoRect(f, RectF())
        val img = imageRect(photo, bw, bh, f.zoom, 0f, 0f, RectF())
        return ((img.width() - photo.width()) / 2f) to ((img.height() - photo.height()) / 2f)
    }

    /** Ukuran foto yang dibuka untuk bingkai ini pada skala tampilan [scale]. */
    fun bucket(f: FrameItem, scale: Float): Int {
        val need = max(f.w, f.h) * f.zoom * 1.4f * scale
        return when {
            need <= 600f -> 512
            need <= 1200f -> 1024
            else -> 2048
        }
    }

    // ---------------- menggambar ----------------

    /** Gambar bingkai (belum diputar; pemanggil yang memutar kanvas). */
    fun draw(c: Canvas, f: FrameItem, paint: Paint, imageDir: File?, scale: Float) {
        val bmp = if (f.filled && imageDir != null) ImageCache.get(File(imageDir, f.file), bucket(f, scale)) else null
        drawWith(c, f, bmp, paint)
    }

    /** Gambar bingkai dengan foto [bmp] (null: bingkai kosong, tampil abu-abu dengan lambang gambar). */
    fun drawWith(c: Canvas, f: FrameItem, bmp: Bitmap?, paint: Paint) {
        paint.reset()
        paint.isAntiAlias = true
        paint.isFilterBitmap = true
        when (f.shape) {
            FrameShape.POLAROID -> drawPolaroidCard(c, f, paint)
            FrameShape.FILM -> drawFilmStrip(c, f, paint)
            else -> Unit
        }
        if (f.feather > 0.001f && !f.shape.decorated) {
            if (InkRenderer.drawingPdf()) drawFeatheredOffscreen(c, f, bmp) else drawFeathered(c, f, bmp, paint)
        } else {
            drawHard(c, f, bmp, paint)
        }
        if (bmp == null) drawEmptyGlyph(c, f, paint)
    }

    private fun shaderFor(bmp: Bitmap, f: FrameItem, photo: RectF): BitmapShader {
        val img = imageRect(photo, bmp.width, bmp.height, f.zoom, f.panX, f.panY, RectF())
        val m = Matrix()
        m.setRectToRect(RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat()), img, Matrix.ScaleToFit.FILL)
        return BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) }
    }

    private fun drawHard(c: Canvas, f: FrameItem, bmp: Bitmap?, paint: Paint) {
        val path = photoPath(f, tmpPath.get() ?: Path())
        val photo = photoRect(f, tmpRect.get() ?: RectF())
        paint.style = Paint.Style.FILL
        if (bmp != null) {
            paint.shader = shaderFor(bmp, f, photo)
            paint.color = Color.BLACK
            c.drawPath(path, paint)
            paint.shader = null
        } else {
            paint.color = if (f.shape == FrameShape.FILM) 0xFF4A4D55.toInt() else EMPTY_FILL
            c.drawPath(path, paint)
        }
    }

    private fun drawFeathered(c: Canvas, f: FrameItem, bmp: Bitmap?, paint: Paint) {
        val box = RectF(f.x, f.y, f.x + f.w, f.y + f.h)
        val mask = featherMask(f.shape, f.w, f.h, f.feather, f.custom)
        // Topeng lebih dulu, lalu foto hanya di tempat yang tertutup topeng (SRC_IN). Kebalikannya (DST_IN) membuat
        // piksel tepi kotak yang hanya sebagian tertutup topeng tetap memuat foto: garis tipis di sekeliling bingkai.
        val save = c.saveLayer(box, null)
        c.drawBitmap(mask, null, box, maskPaint)
        paint.style = Paint.Style.FILL
        paint.xfermode = srcIn
        if (bmp != null) {
            paint.shader = shaderFor(bmp, f, box)
            paint.color = Color.BLACK
            c.drawRect(box, paint)
            paint.shader = null
        } else {
            paint.color = EMPTY_FILL
            c.drawRect(box, paint)
        }
        paint.xfermode = null
        c.restoreToCount(save)
    }

    /** PDF tidak mengenal topeng lapisan: bingkai pudar digambar dulu sebagai gambar, lalu gambar itu ditaruh. */
    private fun drawFeatheredOffscreen(c: Canvas, f: FrameItem, bmp: Bitmap?) {
        val k = min(3f, 1600f / max(f.w, f.h).coerceAtLeast(1f))
        val w = (f.w * k).roundToInt().coerceAtLeast(1)
        val h = (f.h * k).roundToInt().coerceAtLeast(1)
        val out = runCatching { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return
        try {
            val oc = Canvas(out)
            oc.scale(k, k)
            oc.translate(-f.x, -f.y)
            drawFeathered(oc, f, bmp, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            c.drawBitmap(out, null, RectF(f.x, f.y, f.x + f.w, f.y + f.h), Paint(Paint.FILTER_BITMAP_FLAG))
        } finally {
            out.recycle()
        }
    }

    /**
     * Topeng tepi pudar: bentuk diperkecil setengah lebar pudarnya lalu dikaburkan, sehingga tepat di tepi
     * bingkai hampir bening dan sejauh lebar pudar ke dalam sudah hampir pekat.
     */
    private fun featherMask(shape: FrameShape, w: Float, h: Float, feather: Float, custom: FloatArray? = null): Bitmap {
        val k = 256f / max(w, h).coerceAtLeast(1f)
        val mw = (w * k).roundToInt().coerceIn(8, 256)
        val mh = (h * k).roundToInt().coerceIn(8, 256)
        val key = "${shape.ordinal}:$mw:$mh:${(feather * 1000f).roundToInt()}:${custom?.contentHashCode() ?: 0}"
        masks.get(key)?.let { return it }
        val bmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val fade = feather * min(mw, mh)
        val sigma = fade / 4f
        val inset = fade / 2f
        val p = path(shape, inset, inset, mw - inset * 2f, mh - inset * 2f, Path(), custom)
        val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
        // Android: jari-jari kabur r setara sigma 0,57735 r + 0,5.
        val radius = (sigma - 0.5f) / 0.57735f
        if (radius > 0.5f) pt.maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
        cv.drawPath(p, pt)
        masks.put(key, bmp)
        return bmp
    }

    private fun drawPolaroidCard(c: Canvas, f: FrameItem, paint: Paint) {
        val l = f.x
        val t = f.y
        val r = f.x + f.w
        val b = f.y + f.h
        val rad = f.w * 0.012f
        val lift = max(1f, f.w * 0.012f)
        paint.style = Paint.Style.FILL
        paint.color = 0x22000000
        c.drawRoundRect(l + lift * 0.4f, t + lift, r + lift * 0.4f, b + lift, rad, rad, paint)
        paint.color = 0xFFFCFCFA.toInt()
        c.drawRoundRect(l, t, r, b, rad, rad, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(0.4f, f.w * 0.003f)
        paint.color = 0x1F000000
        c.drawRoundRect(l, t, r, b, rad, rad, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawFilmStrip(c: Canvas, f: FrameItem, paint: Paint) {
        val l = f.x
        val t = f.y
        val r = f.x + f.w
        val b = f.y + f.h
        val m = min(f.w, f.h)
        paint.style = Paint.Style.FILL
        paint.color = 0xFF1F2024.toInt()
        c.drawRoundRect(l, t, r, b, m * 0.025f, m * 0.025f, paint)
        // Lubang-lubang pita film di atas dan bawah.
        val band = f.h * 0.15f
        val hh = band * 0.42f
        val hw = hh * 1.25f
        val n = max(3, (f.w / (hw * 2.1f)).toInt())
        val step = f.w / n
        paint.color = 0xFFF2F0EA.toInt()
        for (i in 0 until n) {
            val cx = l + step * (i + 0.5f)
            for (cy in floatArrayOf(t + band / 2f, b - band / 2f)) {
                c.drawRoundRect(cx - hw / 2f, cy - hh / 2f, cx + hw / 2f, cy + hh / 2f, hh * 0.2f, hh * 0.2f, paint)
            }
        }
    }

    /** Lambang gambar kecil di tengah bingkai kosong: bingkai foto, gunung, dan matahari. */
    private fun drawEmptyGlyph(c: Canvas, f: FrameItem, paint: Paint) {
        val photo = photoRect(f, tmpRect.get() ?: RectF())
        val g = min(photo.width(), photo.height()) * 0.3f
        if (g < 6f) return
        val cx = photo.centerX()
        val cy = photo.centerY() + (if (f.shape == FrameShape.SPEECH) -photo.height() * 0.08f else if (f.shape == FrameShape.TRIANGLE) photo.height() * 0.15f else 0f)
        val gw = g
        val gh = g * 0.78f
        val l = cx - gw / 2f
        val t = cy - gh / 2f
        val ink = if (f.shape == FrameShape.FILM) 0xFFB9BCC4.toInt() else EMPTY_INK
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = g * 0.07f
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = ink
        c.drawRoundRect(l, t, l + gw, t + gh, g * 0.1f, g * 0.1f, paint)
        paint.style = Paint.Style.FILL
        val p = tmpPath.get() ?: Path()
        p.reset()
        p.moveTo(l + gw * 0.12f, t + gh * 0.84f)
        p.lineTo(l + gw * 0.38f, t + gh * 0.46f)
        p.lineTo(l + gw * 0.56f, t + gh * 0.68f)
        p.lineTo(l + gw * 0.70f, t + gh * 0.54f)
        p.lineTo(l + gw * 0.88f, t + gh * 0.84f)
        p.close()
        c.drawPath(p, paint)
        c.drawCircle(l + gw * 0.72f, t + gh * 0.28f, g * 0.08f, paint)
    }

    /** Garis sorot di sekeliling bagian foto (saat gambar diseret ke atasnya atau sedang diatur). */
    fun drawOutline(c: Canvas, f: FrameItem, paint: Paint, color: Int, width: Float, dash: Float = 0f) {
        val p = photoPath(f, Path())
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.color = color
        if (dash > 0f) paint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(dash, dash * 0.7f), 0f)
        c.drawPath(p, paint)
        paint.pathEffect = null
    }

    // ---------------- pratinjau di pemilih bingkai ----------------

    @Volatile private var sample: Bitmap? = null

    /** Foto contoh (langit senja, matahari, dan bukit) untuk pratinjau bentuk bingkai. */
    fun sampleImage(): Bitmap {
        sample?.let { return it }
        val w = 360
        val h = 270
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0xFF5BA4E6.toInt(), 0xFFB8C8EE.toInt(), 0xFFF7C59F.toInt()), floatArrayOf(0f, 0.45f, 0.75f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = RadialGradient(250f, 100f, 60f, intArrayOf(0xFFFFE9A8.toInt(), 0x00FFE9A8), null, Shader.TileMode.CLAMP)
        c.drawCircle(250f, 100f, 60f, p)
        p.shader = null
        p.color = 0xFFFFD36E.toInt()
        c.drawCircle(250f, 100f, 30f, p)
        val hill = Path()
        hill.moveTo(0f, 190f)
        hill.quadTo(100f, 125f, 220f, 185f)
        hill.quadTo(300f, 222f, 360f, 170f)
        hill.lineTo(360f, 270f)
        hill.lineTo(0f, 270f)
        hill.close()
        p.color = 0xFF7BB661.toInt()
        c.drawPath(hill, p)
        hill.reset()
        hill.moveTo(0f, 240f)
        hill.quadTo(150f, 180f, 360f, 232f)
        hill.lineTo(360f, 270f)
        hill.lineTo(0f, 270f)
        hill.close()
        p.color = 0xFF3E8E5A.toInt()
        c.drawPath(hill, p)
        sample = bmp
        return bmp
    }
}
