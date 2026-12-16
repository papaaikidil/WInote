package id.hananote.ink

import android.graphics.Paint
import android.graphics.RectF
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.LineHeightSpan
import id.hananote.data.PageItem
import id.hananote.data.FrameItem
import id.hananote.data.FrameShape
import id.hananote.data.ShapeItem
import id.hananote.data.TextItem
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Teks ketik yang mengalir minggir di sekitar benda (gambar dan lainnya) yang "dihindari teks", seperti pilihan
 * Wrap Text → Square di Word. Baris di samping benda diberi lekukan kiri/kanan; baris yang sama sekali tidak muat
 * di samping benda turun ke bawahnya.
 */
object TextWrap {
    /** Jarak teks dari tepi benda (poin). */
    fun gap(t: TextItem) = max(5f, t.size * 0.45f)

    /** Lebar tersisa paling kecil supaya satu baris masih ditulis di samping benda. */
    fun minWidth(t: TextItem) = t.size * 3f

    private val box = ThreadLocal.withInitial { RectF() }
    private val buf = ThreadLocal.withInitial { FloatArray(160) }

    /** Satu penghalang di [TextItem.wrapRects]: kiri, atas, kanan, bawah, jarak (negatif = otomatis). */
    const val STRIDE = 5

    /** Bentuk benda per pita mendatar (kiri, atas, kanan, bawah berurutan), disimpan per benda. */
    private val contours = java.util.WeakHashMap<PageItem, FloatArray>()

    /**
     * Bagian benda [o] yang benar-benar tergambar, sebagai tumpukan pita mendatar tipis (kiri, atas, kanan, bawah;
     * satuan halaman, sudah termasuk putaran). Teks lalu minggir mengikuti lekuk bentuknya, bukan kotak luarnya.
     * Null untuk benda kotak biasa (gambar, bingkai kotak tanpa tepi pudar).
     */
    fun contour(o: PageItem): FloatArray? {
        val shaped = when (o) {
            is FrameItem -> o.rotation != 0f || o.feather > 0.001f ||
                !(o.shape == FrameShape.RECT || o.shape == FrameShape.POLAROID || o.shape == FrameShape.FILM)
            is ShapeItem -> true
            else -> false
        }
        if (!shaped) return null
        synchronized(contours) { contours[o]?.let { return it } }
        val r = RectF()
        InkRenderer.itemBounds(o, r)
        val bw = r.width()
        val bh = r.height()
        if (bw < 1f || bh < 1f) return null
        val k = 180f / max(bw, bh)
        val w = ceil(bw * k).toInt().coerceIn(4, 200)
        val h = ceil(bh * k).toInt().coerceIn(4, 200)
        val out = runCatching {
            val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            try {
                val c = android.graphics.Canvas(bmp)
                c.scale(w / bw, h / bh)
                c.translate(-r.left, -r.top)
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                if (o is FrameItem) {
                    c.save()
                    if (o.rotation != 0f) c.rotate(o.rotation, o.cx, o.cy)
                    Frames.drawWith(c, o, null, p)
                    c.restore()
                } else {
                    InkRenderer.drawItem(c, o, p, null, k)
                }
                val px = IntArray(w * h)
                bmp.getPixels(px, 0, w, 0, 0, w, h)
                // Pita setinggi beberapa baris piksel: cukup halus untuk lekuk, tetapi tidak terlalu banyak kotak.
                val band = max(1, h / 90)
                val list = ArrayList<Float>()
                var y = 0
                while (y < h) {
                    var lo = Int.MAX_VALUE
                    var hi = -1
                    for (yy in y until min(h, y + band)) {
                        val row = yy * w
                        for (x in 0 until w) if ((px[row + x] ushr 24) > 100) { if (x < lo) lo = x; break }
                        for (x in w - 1 downTo 0) if ((px[row + x] ushr 24) > 100) { if (x > hi) hi = x; break }
                    }
                    if (hi >= lo) {
                        list.add(r.left + lo / k); list.add(r.top + y / k)
                        list.add(r.left + (hi + 1) / k); list.add(r.top + min(h, y + band) / k)
                    }
                    y += band
                }
                list.toFloatArray()
            } finally {
                bmp.recycle()
            }
        }.getOrNull() ?: return null
        synchronized(contours) { contours[o] = out }
        return out
    }

    /** Perbarui daftar benda yang dihindari tiap teks di halaman ini; tata letak teks yang berubah dihitung ulang. */
    fun update(ts: List<TextItem>, its: List<PageItem>) {
        if (ts.isEmpty()) return
        var obs: ArrayList<PageItem>? = null
        for (it in its) if (it.wrap) (obs ?: ArrayList<PageItem>().also { l -> obs = l }).add(it)
        val list = obs
        if (list == null) {
            for (t in ts) if (t.wrapRects != null) { t.wrapRects = null; t.layout = null }
            return
        }
        val r = box.get()!!
        for (t in ts) {
            var b = buf.get()!!
            var n = 0
            val right = t.x + t.width
            for (o in list) {
                if (t.group != 0L && t.group == o.group) continue
                InkRenderer.itemBounds(o, r)
                if (r.right <= t.x || r.left >= right || r.bottom <= t.y) continue
                // Teks yang sengaja ditaruh di atas benda (mulai di dalamnya) tidak didorong keluar.
                if (r.contains(t.x + 1f, t.y + 1f)) continue
                val shape = contour(o)
                if (shape == null) {
                    if (n + STRIDE > b.size) { b = b.copyOf(b.size * 2 + STRIDE); buf.set(b) }
                    b[n] = r.left; b[n + 1] = r.top; b[n + 2] = r.right; b[n + 3] = r.bottom; b[n + 4] = o.wrapGap
                    n += STRIDE
                } else {
                    var k = 0
                    while (k + 3 < shape.size) {
                        if (n + STRIDE > b.size) { b = b.copyOf(b.size * 2 + STRIDE); buf.set(b) }
                        b[n] = shape[k]; b[n + 1] = shape[k + 1]; b[n + 2] = shape[k + 2]; b[n + 3] = shape[k + 3]; b[n + 4] = o.wrapGap
                        n += STRIDE
                        k += 4
                    }
                }
            }
            val cur = t.wrapRects
            if (n == 0) {
                if (cur != null) { t.wrapRects = null; t.layout = null }
                continue
            }
            var same = cur != null && cur.size == n
            if (same) for (k in 0 until n) if (cur!![k] != b[k]) { same = false; break }
            if (!same) {
                t.wrapRects = b.copyOf(n)
                t.layout = null
            }
        }
    }

    /**
     * Lekukan kiri dan kanan tiap baris dari letak baris pada tata letak [l] (null bila tidak ada baris yang
     * perlu minggir). Baris sesudah baris terakhir diperkirakan dengan jarak baris rata-rata.
     */
    fun indents(t: TextItem, l: StaticLayout, p: TextPaint, rects: FloatArray, w: Int): Pair<IntArray, IntArray>? {
        val lc = l.lineCount
        if (lc == 0) return null
        val auto = gap(t)
        val minW = minWidth(t)
        val asc = p.ascent()
        val desc = p.descent()
        var maxBottom = t.y
        var k = 0
        while (k + STRIDE - 1 < rects.size) { maxBottom = max(maxBottom, rects[k + 3]); k += STRIDE }
        val step = if (lc > 1) (l.getLineBaseline(lc - 1) - l.getLineBaseline(0)).toFloat() / (lc - 1) else (desc - asc) * 1.15f
        if (step < 0.5f) return null
        val lastBase = t.y + l.getLineBaseline(lc - 1)
        val extra = if (maxBottom > lastBase) ((maxBottom - lastBase) / step).toInt() + 2 else 1
        val n = (lc + extra).coerceAtMost(4000)
        val left = IntArray(n)
        val rightArr = IntArray(n)
        var any = false
        val x0 = t.x
        val x1 = t.x + w
        for (i in 0 until n - 1) {
            val base = if (i < lc) t.y + l.getLineBaseline(i) else lastBase + (i - lc + 1) * step
            val top = base + asc
            val bottom = base + desc
            var lo = x0
            var hi = x1
            k = 0
            while (k + STRIDE - 1 < rects.size) {
                val g = rects[k + 4].let { if (it >= 0f) it else auto }
                val ol = rects[k]; val ot = rects[k + 1] - g; val orr = rects[k + 2]; val ob = rects[k + 3] + g
                k += STRIDE
                if (ob <= top || ot >= bottom) continue
                if (orr + g <= lo || ol - g >= hi) continue
                val leftSpace = ol - g - lo
                val rightSpace = hi - (orr + g)
                if (leftSpace >= rightSpace) hi = min(hi, ol - g) else lo = max(lo, orr + g)
            }
            if (hi - lo < minW) continue
            val li = (lo - x0).toInt().coerceAtLeast(0)
            val ri = (x1 - hi).toInt().coerceAtLeast(0)
            if (li + ri > 0 && li + ri < w - 4) {
                left[i] = li
                rightArr[i] = ri
                any = true
            }
        }
        return if (any) left to rightArr else null
    }

    /** Baris yang tidak muat di samping benda mana pun turun sampai di bawah benda itu. */
    class PushSpan(
        private val ty: Float,
        private val x0: Float,
        private val x1: Float,
        private val rects: FloatArray,
        private val minW: Float,
        private val g: Float,
        private val pitch: Float,
    ) : LineHeightSpan {
        override fun chooseHeight(text: CharSequence?, start: Int, end: Int, spanstartv: Int, v: Int, fm: Paint.FontMetricsInt) {
            val top = ty + v
            val h = (fm.descent - fm.ascent).toFloat()
            var push = 0f
            for (round in 0 until 4) {
                var need = 0f
                var k = 0
                while (k + STRIDE - 1 < rects.size) {
                    val gg = rects[k + 4].let { if (it >= 0f) it else g }
                    val ol = rects[k]; val ot = rects[k + 1] - gg; val orr = rects[k + 2]; val ob = rects[k + 3]
                    k += STRIDE
                    val a = top + push
                    if (ob <= a || ot >= a + h) continue
                    if (orr + gg <= x0 || ol - gg >= x1) continue
                    if (max(ol - gg - x0, x1 - (orr + gg)) < minW) need = max(need, ob + gg - a)
                }
                if (need <= 0f) break
                push += need
            }
            if (push <= 0f) return
            val add = if (pitch > 0f) ceil(push / pitch) * pitch else push
            val px = ceil(add).toInt()
            fm.ascent -= px
            fm.top -= px
        }
    }
}

/** Lampiran berkas di catatan: disimpan di folder catatan, ditunjuk lewat link "winote:file/<nama>". */
object Attachments {
    const val PREFIX = "winote:file/"

    fun isFile(url: String) = url.startsWith(PREFIX)
    fun url(name: String) = PREFIX + name
    fun nameOf(url: String) = url.removePrefix(PREFIX).substringBefore('/')
}
