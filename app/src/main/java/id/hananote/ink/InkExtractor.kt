package id.hananote.ink

import android.graphics.Bitmap
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Ambil hanya tulisannya dari foto atau gambar kertas bertulisan (kaligrafi Arab, tulisan tangan, cap): latar jadi
 * transparan, termasuk bagian di dalam huruf, dan hasilnya PNG berwarna tinta asli.
 *
 * Cara kerja: warna kertas diperkirakan per bagian (filter maksimum lalu diperhalus pada salinan kecil), jadi kertas
 * yang tidak rata terangnya atau bernoda bayangan tetap terbaca sebagai latar. Seberapa gelap/berbeda sebuah titik
 * dari kertas di sekitarnya menentukan transparansinya; ambangnya dicari otomatis (Otsu) dan bisa digeser dengan
 * kepekaan. Warna tepi dibersihkan dari campuran warna kertas supaya tidak ada pinggiran putih.
 */
object InkExtractor {
    private const val MAX_SIDE = 3200

    /** [sensitivity] 0..1: makin besar makin banyak coretan tipis/pucat yang ikut. */
    fun extract(source: Bitmap, sensitivity: Float): Bitmap {
        var src = source
        val big = max(src.width, src.height)
        if (big > MAX_SIDE) {
            val s = MAX_SIDE.toFloat() / big
            src = Bitmap.createScaledBitmap(src, (src.width * s).toInt().coerceAtLeast(1), (src.height * s).toInt().coerceAtLeast(1), true)
        }
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)

        // Perkiraan warna kertas pada salinan kecil (±400 px).
        val sc = max(1f, max(w, h) / 400f)
        val sw = ceil(w / sc).toInt().coerceAtLeast(1)
        val sh = ceil(h / sc).toInt().coerceAtLeast(1)
        val smallBmp = Bitmap.createScaledBitmap(src, sw, sh, true)
        val sp = IntArray(sw * sh)
        smallBmp.getPixels(sp, 0, sw, 0, 0, sw, sh)
        if (smallBmp !== src) smallBmp.recycle()
        val r = max(3, (0.035f * max(sw, sh)).toInt())
        val bgC = Array(3) { c ->
            val shift = 16 - 8 * c
            val ch = FloatArray(sw * sh) { ((sp[it] shr shift) and 0xFF).toFloat() }
            blur(maxFilter(ch, sw, sh, r), sw, sh, r)
        }

        // Selisih relatif terhadap kertas (0 = sama dengan kertas, 1 = hitam pekat).
        val d = FloatArray(w * h)
        for (y in 0 until h) {
            val fy = ((y + 0.5f) / sc - 0.5f).coerceIn(0f, (sh - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = min(y0 + 1, sh - 1)
            val ty = fy - y0
            for (x in 0 until w) {
                val fx = ((x + 0.5f) / sc - 0.5f).coerceIn(0f, (sw - 1).toFloat())
                val x0 = fx.toInt()
                val x1 = min(x0 + 1, sw - 1)
                val tx = fx - x0
                var best = 0f
                val p = px[y * w + x]
                for (c in 0 until 3) {
                    val a = bgC[c]
                    val top = a[y0 * sw + x0] * (1 - tx) + a[y0 * sw + x1] * tx
                    val bot = a[y1 * sw + x0] * (1 - tx) + a[y1 * sw + x1] * tx
                    val b = top * (1 - ty) + bot * ty
                    val v = (p shr (16 - 8 * c)) and 0xFF
                    val rel = ((b - v) / max(b, 1f)).coerceIn(0f, 1f)
                    if (rel > best) best = rel
                }
                d[y * w + x] = best
            }
        }

        // Ambang otomatis (Otsu) pada histogram selisih.
        val hist = IntArray(256)
        for (v in d) hist[(v * 255f).toInt().coerceIn(0, 255)]++
        var sumAll = 0.0
        for (i in 0 until 256) sumAll += i.toDouble() * hist[i]
        var wB = 0L
        var sB = 0.0
        var bestVar = -1.0
        var t = 0
        val total = d.size.toLong()
        for (i in 0 until 256) {
            wB += hist[i]
            if (wB == 0L) continue
            val wF = total - wB
            if (wF == 0L) break
            sB += i.toDouble() * hist[i]
            val mB = sB / wB
            val mF = (sumAll - sB) / wF
            val v = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (v > bestVar) { bestVar = v; t = i }
        }
        val thr = (t / 255f).coerceIn(0.08f, 0.5f)
        val k = 1.5f - sensitivity.coerceIn(0f, 1f)
        val lo = thr * k * 0.5f
        val hi = thr * k * 1.1f

        // Warna tinta: median warna titik yang pasti tinta; selisih tinta penuh: persentil 75.
        val dHist = IntArray(256)
        val cHist = Array(3) { IntArray(256) }
        var solid = 0
        for (i in d.indices step 3) {
            if (d[i] > hi) {
                solid++
                dHist[(d[i] * 255f).toInt().coerceIn(0, 255)]++
                for (c in 0 until 3) cHist[c][(px[i] shr (16 - 8 * c)) and 0xFF]++
            }
        }
        val out = IntArray(w * h)
        if (solid == 0) return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
        fun percentile(hs: IntArray, q: Float): Int {
            var acc = 0
            val goal = (solid * q).toInt()
            for (i in 0 until 256) { acc += hs[i]; if (acc >= goal) return i }
            return 255
        }
        val dInk = max(percentile(dHist, 0.75f) / 255f, 0.05f)
        val ink = IntArray(3) { percentile(cHist[it], 0.5f) }

        for (y in 0 until h) {
            val fy = ((y + 0.5f) / sc - 0.5f).coerceIn(0f, (sh - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = min(y0 + 1, sh - 1)
            val ty = fy - y0
            for (x in 0 until w) {
                val i = y * w + x
                val dv = d[i]
                if (dv <= lo) continue
                val u = ((dv - lo) / max(hi - lo, 1e-6f)).coerceIn(0f, 1f)
                val alpha = u * u * (3 - 2 * u)
                if (alpha <= 0.004f) continue
                val cov = (dv / dInk).coerceIn(0f, 1f)
                var rr = ink[0]
                var gg = ink[1]
                var bb = ink[2]
                if (cov > 0.35f) {
                    // Buang campuran warna kertas di tepi: warna = (piksel - kertas·(1-cov)) / cov.
                    val fx = ((x + 0.5f) / sc - 0.5f).coerceIn(0f, (sw - 1).toFloat())
                    val x0 = fx.toInt()
                    val x1 = min(x0 + 1, sw - 1)
                    val tx = fx - x0
                    val p = px[i]
                    val res = IntArray(3)
                    for (c in 0 until 3) {
                        val a = bgC[c]
                        val top = a[y0 * sw + x0] * (1 - tx) + a[y0 * sw + x1] * tx
                        val bot = a[y1 * sw + x0] * (1 - tx) + a[y1 * sw + x1] * tx
                        val b = top * (1 - ty) + bot * ty
                        val v = (p shr (16 - 8 * c)) and 0xFF
                        res[c] = ((v - b * (1 - cov)) / cov).toInt().coerceIn(0, 255)
                    }
                    rr = res[0]; gg = res[1]; bb = res[2]
                }
                out[i] = ((alpha * 255f + 0.5f).toInt() shl 24) or (rr shl 16) or (gg shl 8) or bb
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Apakah gambar ini tulisan/kaligrafi di atas kertas? Ya bila sebagian besar gambar mirip warna kertas di sekitarnya
     * (±60%+), tintanya sedikit tetapi nyata (0,5–35%), dan warna intinya seragam. Foto biasa dan tangkapan layar tidak
     * memenuhi syarat ini, jadi tetap memakai cara Otomatis.
     */
    fun looksLikeWriting(source: Bitmap): Boolean {
        val sc = max(1f, max(source.width, source.height) / 200f)
        val sw = (source.width / sc).toInt().coerceAtLeast(1)
        val sh = (source.height / sc).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(source, sw, sh, true)
        val sp = IntArray(sw * sh)
        small.getPixels(sp, 0, sw, 0, 0, sw, sh)
        if (small !== source) small.recycle()
        val r = max(3, (0.035f * max(sw, sh)).toInt())
        val bg = Array(3) { c ->
            val shift = 16 - 8 * c
            blur(maxFilter(FloatArray(sw * sh) { ((sp[it] shr shift) and 0xFF).toFloat() }, sw, sh, r), sw, sh, r)
        }
        var paper = 0
        var ink = 0
        var core = 0
        val sum = DoubleArray(3)
        val sq = DoubleArray(3)
        for (i in sp.indices) {
            var d = 0f
            for (c in 0 until 3) {
                val v = (sp[i] shr (16 - 8 * c)) and 0xFF
                d = max(d, ((bg[c][i] - v) / max(bg[c][i], 1f)).coerceIn(0f, 1f))
            }
            if (d < 0.08f) paper++
            if (d > 0.35f) ink++
            if (d > 0.6f) {
                core++
                for (c in 0 until 3) {
                    val v = ((sp[i] shr (16 - 8 * c)) and 0xFF).toDouble()
                    sum[c] += v; sq[c] += v * v
                }
            }
        }
        val n = sp.size.toFloat()
        if (core < 20) return false
        var sd = 0.0
        for (c in 0 until 3) {
            val m = sum[c] / core
            sd = max(sd, Math.sqrt(max(sq[c] / core - m * m, 0.0)))
        }
        return paper / n >= 0.6f && ink / n in 0.005f..0.35f && sd < 40.0
    }

    private fun maxFilter(a: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val t = FloatArray(a.size)
        for (y in 0 until h) for (x in 0 until w) {
            var m = 0f
            for (k in max(0, x - r)..min(w - 1, x + r)) m = max(m, a[y * w + k])
            t[y * w + x] = m
        }
        val o = FloatArray(a.size)
        for (y in 0 until h) for (x in 0 until w) {
            var m = 0f
            for (k in max(0, y - r)..min(h - 1, y + r)) m = max(m, t[k * w + x])
            o[y * w + x] = m
        }
        return o
    }

    /** Rata-rata kotak berukuran [r] (diperhalus). */
    private fun blur(a: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val half = max(1, r / 2)
        val t = FloatArray(a.size)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f
            var n = 0
            for (k in max(0, x - half)..min(w - 1, x + half)) { s += a[y * w + k]; n++ }
            t[y * w + x] = s / n
        }
        val o = FloatArray(a.size)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f
            var n = 0
            for (k in max(0, y - half)..min(h - 1, y + half)) { s += t[k * w + x]; n++ }
            o[y * w + x] = s / n
        }
        return o
    }
}
