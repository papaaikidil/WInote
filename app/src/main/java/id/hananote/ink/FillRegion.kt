package id.hananote.ink

/** Mencari daerah tertutup untuk seret-warna: banjiri piksel kosong dari titik lepas, lalu telusuri tepinya. */
object FillRegion {
    sealed class Result {
        /** Daftar kontur tertutup (x0, y0, x1, y1, …) dalam piksel topeng; diisi dengan aturan ganjil-genap. */
        /** [region] piksel yang terisi, [outside] piksel di luar bentuk (lubang di dalamnya tidak termasuk). */
        class Found(val contours: List<FloatArray>, val region: BooleanArray, val outside: BooleanArray) : Result()
        object OnLine : Result()
        object Open : Result()
    }

    /** [ink] bertanda pada piksel bertinta; celah garis sampai sekitar 2×[gap] piksel dianggap tertutup. */
    fun find(ink: BooleanArray, w: Int, h: Int, sx: Int, sy: Int, gap: Int): Result {
        if (sx !in 0 until w || sy !in 0 until h) return Result.Open
        val wall = grow(ink, w, h, gap)
        if (wall[sy * w + sx]) return Result.OnLine
        val area = BooleanArray(w * h)
        var stack = IntArray(1 shl 14)
        var n = 0
        fun push(i: Int) {
            if (wall[i] || area[i]) return
            area[i] = true
            if (n == stack.size) stack = stack.copyOf(n * 2)
            stack[n++] = i
        }
        push(sy * w + sx)
        while (n > 0) {
            val i = stack[--n]
            val x = i % w
            val y = i / w
            // Sampai tepi halaman: bentuknya tidak tertutup.
            if (x == 0 || y == 0 || x == w - 1 || y == h - 1) return Result.Open
            push(i - 1); push(i + 1); push(i - w); push(i + w)
        }
        // Lebarkan lagi sampai di bawah garisnya, supaya tidak ada celah putih di tepi.
        val region = grow(area, w, h, gap + 1)
        return Result.Found(trace(region, w, h), region, outsideOf(region, w, h))
    }

    private fun outsideOf(region: BooleanArray, w: Int, h: Int): BooleanArray {
        val out = BooleanArray(w * h)
        var stack = IntArray(1 shl 14)
        var n = 0
        fun push(i: Int) {
            if (region[i] || out[i]) return
            out[i] = true
            if (n == stack.size) stack = stack.copyOf(n * 2)
            stack[n++] = i
        }
        for (x in 0 until w) { push(x); push((h - 1) * w + x) }
        for (y in 0 until h) { push(y * w); push(y * w + w - 1) }
        while (n > 0) {
            val i = stack[--n]
            val x = i % w
            if (x > 0) push(i - 1)
            if (x < w - 1) push(i + 1)
            if (i >= w) push(i - w)
            if (i < w * (h - 1)) push(i + w)
        }
        return out
    }

    private fun grow(src: BooleanArray, w: Int, h: Int, r: Int): BooleanArray {
        val row = BooleanArray(w * h)
        for (y in 0 until h) {
            var last = -r - 1
            for (x in 0 until w) { if (src[y * w + x]) last = x; if (x - last <= r) row[y * w + x] = true }
            last = w + r + 1
            for (x in w - 1 downTo 0) { if (src[y * w + x]) last = x; if (last - x <= r) row[y * w + x] = true }
        }
        val out = BooleanArray(w * h)
        for (x in 0 until w) {
            var last = -r - 1
            for (y in 0 until h) { if (row[y * w + x]) last = y; if (y - last <= r) out[y * w + x] = true }
            last = h + r + 1
            for (y in h - 1 downTo 0) { if (row[y * w + x]) last = y; if (last - y <= r) out[y * w + x] = true }
        }
        return out
    }

    private fun trace(a: BooleanArray, w: Int, h: Int): List<FloatArray> {
        val vw = w + 1
        val first = IntArray(vw * (h + 1)) { -1 }
        val second = IntArray(vw * (h + 1)) { -1 }
        fun edge(from: Int, to: Int) { if (first[from] < 0) first[from] = to else second[from] = to }
        for (y in 0 until h) for (x in 0 until w) {
            if (!a[y * w + x]) continue
            val v = y * vw + x
            if (y == 0 || !a[(y - 1) * w + x]) edge(v, v + 1)
            if (x == w - 1 || !a[y * w + x + 1]) edge(v + 1, v + 1 + vw)
            if (y == h - 1 || !a[(y + 1) * w + x]) edge(v + 1 + vw, v + vw)
            if (x == 0 || !a[y * w + x - 1]) edge(v + vw, v)
        }
        fun take(v: Int): Int {
            val s = second[v]
            if (s >= 0) { second[v] = -1; return s }
            val f = first[v]
            first[v] = -1
            return f
        }
        val out = ArrayList<FloatArray>()
        for (start in first.indices) {
            while (first[start] >= 0) {
                val pts = ArrayList<Int>()
                var v = start
                do { pts.add(v); v = take(v) } while (v >= 0 && v != start)
                if (pts.size < 12) continue
                val n = pts.size
                // Haluskan tangga piksel, lalu buang titik yang segaris.
                val xs = FloatArray(n)
                val ys = FloatArray(n)
                for (i in 0 until n) {
                    var x = 0f
                    var y = 0f
                    for (k in -2..2) { val p = pts[(i + k + n) % n]; x += p % vw; y += p / vw }
                    xs[i] = x / 5f
                    ys[i] = y / 5f
                }
                out.add(simplify(xs, ys, 0.7f))
            }
        }
        return out
    }

    private fun simplify(xs: FloatArray, ys: FloatArray, eps: Float): FloatArray {
        val n = xs.size
        val keep = BooleanArray(n)
        keep[0] = true
        keep[n / 2] = true
        val todo = ArrayList<Pair<Int, Int>>()
        todo.add(0 to n / 2)
        todo.add(n / 2 to n)
        while (todo.isNotEmpty()) {
            val (a, b) = todo.removeAt(todo.size - 1)
            val ax = xs[a]; val ay = ys[a]
            val dx = xs[b % n] - ax; val dy = ys[b % n] - ay
            val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1e-3f)
            var far = -1
            var best = eps
            for (i in a + 1 until b) {
                val d = kotlin.math.abs((xs[i] - ax) * dy - (ys[i] - ay) * dx) / len
                if (d > best) { best = d; far = i }
            }
            if (far >= 0) { keep[far] = true; todo.add(a to far); todo.add(far to b) }
        }
        var m = 0
        for (i in 0 until n) if (keep[i]) m++
        val out = FloatArray(m * 2)
        var k = 0
        for (i in 0 until n) if (keep[i]) { out[k++] = xs[i]; out[k++] = ys[i] }
        return out
    }
}
