package id.hananote.ink

import android.graphics.Paint
import android.graphics.RectF
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.LineHeightSpan
import id.hananote.data.PageItem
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
    private val buf = ThreadLocal.withInitial { FloatArray(64) }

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
                if (n + 4 > b.size) { b = b.copyOf(b.size * 2); buf.set(b) }
                b[n] = r.left; b[n + 1] = r.top; b[n + 2] = r.right; b[n + 3] = r.bottom
                n += 4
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
        val g = gap(t)
        val minW = minWidth(t)
        val asc = p.ascent()
        val desc = p.descent()
        var maxBottom = t.y
        var k = 0
        while (k + 3 < rects.size) { maxBottom = max(maxBottom, rects[k + 3]); k += 4 }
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
            while (k + 3 < rects.size) {
                val ol = rects[k]; val ot = rects[k + 1]; val orr = rects[k + 2]; val ob = rects[k + 3]
                k += 4
                if (ob <= top || ot >= bottom) continue
                if (orr <= lo || ol >= hi) continue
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
                while (k + 3 < rects.size) {
                    val ol = rects[k]; val ot = rects[k + 1]; val orr = rects[k + 2]; val ob = rects[k + 3]
                    k += 4
                    val a = top + push
                    if (ob <= a || ot >= a + h) continue
                    if (orr <= x0 || ol >= x1) continue
                    if (max(ol - g - x0, x1 - (orr + g)) < minW) need = max(need, ob + g - a)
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
