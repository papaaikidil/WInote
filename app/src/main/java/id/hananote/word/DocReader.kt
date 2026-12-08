package id.hananote.word

/**
 * Pembaca dokumen Word lama (.doc, Word 97–2003, format biner): teks dokumen utama, gaya huruf (tebal, miring,
 * garis bawah, coret, ukuran, warna, font), perataan dan indentasi paragraf, gaya paragraf (judul), daftar
 * berpoin/bernomor, tabel (lebar kolom, sel gabungan, warna sel), gambar sisipan, dan ukuran kertas.
 */
object DocReader {
    fun read(bytes: ByteArray): WDoc {
        val cfb = try {
            Cfb(bytes)
        } catch (e: WordException) {
            throw e
        } catch (e: Exception) {
            throw WordException("Dokumen Word lama ini rusak dan tidak bisa dibaca.")
        }
        val wd = cfb.stream("WordDocument") ?: throw WordException("Berkas ini bukan dokumen Word.")
        return try {
            Parser(cfb, wd).run()
        } catch (e: WordException) {
            throw e
        } catch (e: Exception) {
            throw WordException("Dokumen Word lama ini rusak dan tidak bisa dibaca.")
        }
    }

    // ---------------- angka dari byte ----------------

    private fun u8(b: ByteArray, p: Int): Int = if (p in b.indices) b[p].toInt() and 0xFF else 0
    private fun u16(b: ByteArray, p: Int): Int = u8(b, p) or (u8(b, p + 1) shl 8)
    private fun s16(b: ByteArray, p: Int): Int = u16(b, p).toShort().toInt()
    private fun i32(b: ByteArray, p: Int): Int = u16(b, p) or (u16(b, p + 2) shl 16)

    // ---------------- wadah OLE (Compound File) ----------------

    private class Cfb(val b: ByteArray) {
        val sec: Int
        private val mini: Int
        private val cutoff: Int
        private val fat: IntArray
        private val miniFat: IntArray
        private val miniStream: ByteArray
        private val entries = ArrayList<Triple<String, Int, Pair<Int, Long>>>()

        init {
            val sig = longArrayOf(0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1)
            for (i in sig.indices) if (u8(b, i).toLong() != sig[i]) throw WordException("Berkas ini bukan dokumen Word.")
            sec = 1 shl u16(b, 0x1E).coerceIn(7, 16)
            mini = 1 shl u16(b, 0x20).coerceIn(4, 10)
            val nFat = i32(b, 0x2C)
            val dirStart = i32(b, 0x30)
            cutoff = i32(b, 0x38).takeIf { it > 0 } ?: 4096
            val miniFatStart = i32(b, 0x3C)
            val difatStart = i32(b, 0x44)
            val fatSectors = ArrayList<Int>()
            for (i in 0 until 109) {
                val s = i32(b, 0x4C + i * 4)
                if (s >= 0) fatSectors.add(s)
            }
            var d = difatStart
            var guard = 0
            while (d >= 0 && guard++ < 10_000 && fatSectors.size < nFat) {
                val off = offset(d)
                val per = sec / 4 - 1
                for (i in 0 until per) {
                    val s = i32(b, off + i * 4)
                    if (s >= 0) fatSectors.add(s)
                }
                d = i32(b, off + per * 4)
            }
            val per = sec / 4
            fat = IntArray(fatSectors.size * per)
            fatSectors.forEachIndexed { k, s ->
                val off = offset(s)
                for (i in 0 until per) fat[k * per + i] = i32(b, off + i * 4)
            }
            val dir = chain(dirStart, Long.MAX_VALUE)
            var p = 0
            while (p + 128 <= dir.size) {
                val len = u16(dir, p + 0x40).coerceIn(0, 64)
                val name = String(dir, p, (len - 2).coerceAtLeast(0), Charsets.UTF_16LE)
                val type = u8(dir, p + 0x42)
                val start = i32(dir, p + 0x74)
                val size = i32(dir, p + 0x78).toLong() and 0xFFFFFFFFL
                entries.add(Triple(name, type, start to size))
                p += 128
            }
            val root = entries.firstOrNull { it.second == 5 }
            miniStream = if (root != null) chain(root.third.first, root.third.second) else ByteArray(0)
            val mf = chain(miniFatStart, Long.MAX_VALUE)
            miniFat = IntArray(mf.size / 4) { i32(mf, it * 4) }
        }

        private fun offset(s: Int) = (s + 1) * sec

        /** Rantai sektor biasa mulai [start], dipotong sepanjang [size]. */
        private fun chain(start: Int, size: Long): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            var s = start
            var guard = 0
            while (s >= 0 && guard++ < 2_000_000) {
                val off = offset(s)
                if (off >= b.size) break
                out.write(b, off, minOf(sec, b.size - off))
                if (out.size() >= size) break
                s = if (s < fat.size) fat[s] else -2
            }
            val all = out.toByteArray()
            return if (size < all.size) all.copyOf(size.toInt()) else all
        }

        private fun miniChain(start: Int, size: Long): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            var s = start
            var guard = 0
            while (s >= 0 && guard++ < 2_000_000) {
                val off = s * mini
                if (off >= miniStream.size) break
                out.write(miniStream, off, minOf(mini, miniStream.size - off))
                if (out.size() >= size) break
                s = if (s < miniFat.size) miniFat[s] else -2
            }
            val all = out.toByteArray()
            return if (size < all.size) all.copyOf(size.toInt()) else all
        }

        fun stream(name: String): ByteArray? {
            val e = entries.firstOrNull { it.second == 2 && it.first.equals(name, ignoreCase = true) } ?: return null
            val (start, size) = e.third
            return if (size < cutoff) miniChain(start, size) else chain(start, size)
        }
    }

    // ---------------- sifat ----------------

    private class Chp(
        var bold: Boolean = false,
        var italic: Boolean = false,
        var underline: Boolean = false,
        var strike: Boolean = false,
        var hps: Int = 20,
        var color: Int = BLACK,
        var font: Int = -1,
        var hidden: Boolean = false,
        var caps: Boolean = false,
        var spec: Boolean = false,
        var pic: Int = -1,
        var data: Boolean = false,
    ) {
        fun copy() = Chp(bold, italic, underline, strike, hps, color, font, hidden, caps, spec, pic, data)
    }

    private class Pap(
        var jc: Int = 0,
        var left: Int = 0,
        var right: Int = 0,
        var first: Int = 0,
        var before: Int = 0,
        var after: Int = 0,
        var line: Float = 1f,
        var lineExact: Float = 0f,
        var pageBreak: Boolean = false,
        var inTable: Boolean = false,
        var ttp: Boolean = false,
        var itap: Int = 0,
        var ilfo: Int = 0,
        var ilvl: Int = 0,
        var istd: Int = 0,
        /** Baris tabel (dari tanda akhir baris): batas kolom (twip), sifat sel, warna sel, garis. */
        var centers: IntArray? = null,
        var tcFlags: IntArray? = null,
        var tcBorders: BooleanArray? = null,
        var shades: IntArray? = null,
        var borders: Boolean? = null,
        var rowHeight: Int = 0,
        /** Indentasi diatur langsung di paragraf (bukan dari gayanya): menang atas indentasi tingkat daftar. */
        var leftSet: Boolean = false,
        var firstSet: Boolean = false,
    ) {
        fun copy() = Pap(jc, left, right, first, before, after, line, lineExact, pageBreak, inTable, ttp, itap, ilfo, ilvl, istd)
    }

    private class Style(val type: Int, val base: Int, val papx: ByteArray?, val chpx: ByteArray?)

    private class Lvl(val start: Int, val nfc: Int, val text: String, val papx: ByteArray)

    private val ICO = intArrayOf(
        BLACK, 0xFF000000.toInt(), 0xFF0000FF.toInt(), 0xFF00FFFF.toInt(), 0xFF00FF00.toInt(), 0xFFFF00FF.toInt(),
        0xFFFF0000.toInt(), 0xFFFFFF00.toInt(), 0xFFFFFFFF.toInt(), 0xFF000080.toInt(), 0xFF008080.toInt(),
        0xFF008000.toInt(), 0xFF800080.toInt(), 0xFF800000.toInt(), 0xFF808000.toInt(), 0xFF808080.toInt(),
        0xFFC0C0C0.toInt(),
    )

    private fun cv(b: ByteArray, p: Int): Int? {
        if (u8(b, p + 3) == 0xFF) return null
        return (0xFF shl 24) or (u8(b, p) shl 16) or (u8(b, p + 1) shl 8) or u8(b, p + 2)
    }

    /** Jalani daftar sprm (perintah sifat) di [g] mulai [from]: (kode, posisi operand, panjang operand). */
    private inline fun sprms(g: ByteArray, from: Int, f: (Int, Int, Int) -> Unit) {
        var p = from
        while (p + 2 <= g.size) {
            val sprm = u16(g, p)
            p += 2
            val size = when (sprm ushr 13) {
                0, 1 -> 1
                2, 4, 5 -> 2
                3 -> 4
                7 -> 3
                else -> when (sprm) {
                    0xD608 -> { val cb = u16(g, p); p += 2; cb - 1 }
                    else -> { val cb = u8(g, p); p += 1; cb }
                }
            }
            if (size < 0 || p + size > g.size) break
            f(sprm, p, size)
            p += size
        }
    }

    private class Parser(val cfb: Cfb, val wd: ByteArray) {
        val flags = u16(wd, 0x0A)
        val table: ByteArray = cfb.stream(if (flags and 0x0200 != 0) "1Table" else "0Table")
            ?: throw WordException("Dokumen Word lama ini rusak (tabel isinya hilang).")
        val data: ByteArray? = cfb.stream("Data")
        private val lwStart: Int
        private val fcStart: Int
        private val fcCount: Int
        val styles = HashMap<Int, Style>()
        val fonts = ArrayList<String>()
        private val stdChp = HashMap<Int, Chp>()
        private val stdPap = HashMap<Int, Pap>()
        var defaultFont = 0
        private val lists = HashMap<Int, List<Lvl>>()
        private val lfoLsid = ArrayList<Int>()
        private val counters = HashMap<Int, IntArray>()

        init {
            if (u16(wd, 0) != 0xA5EC) throw WordException("Berkas ini bukan dokumen Word.")
            if (u16(wd, 2) < 0xC1) throw WordException("Dokumen Word versi sangat lama (Word 95 atau sebelumnya) belum bisa dibuka. Simpan ulang sebagai .docx di Word.")
            if (flags and 0x0100 != 0) throw WordException("Dokumen Word ini dikunci kata sandi.")
            var pos = 32
            val csw = u16(wd, pos)
            pos += 2 + csw * 2
            val cslw = u16(wd, pos)
            lwStart = pos + 2
            pos = lwStart + cslw * 4
            fcCount = u16(wd, pos)
            fcStart = pos + 2
        }

        fun lw(i: Int) = i32(wd, lwStart + i * 4)
        fun fc(i: Int) = if (i < fcCount) i32(wd, fcStart + i * 8) else 0
        fun lcb(i: Int) = if (i < fcCount) i32(wd, fcStart + i * 8 + 4) else 0

        // ---------- daftar font, gaya, daftar ----------

        private fun loadFonts() {
            val at = fc(15)
            val len = lcb(15)
            if (len <= 4) return
            var p = at
            val ext = u16(table, p) == 0xFFFF
            if (ext) p += 2
            val count = u16(table, p)
            p += 2
            p += 2 // cbExtra
            for (i in 0 until count) {
                val cb = u8(table, p)
                val start = p + 1
                var q = start + 39
                val sb = StringBuilder()
                while (q + 1 < start + cb) {
                    val ch = u16(table, q)
                    if (ch == 0) break
                    sb.append(ch.toChar())
                    q += 2
                }
                fonts.add(sb.toString())
                p = start + cb
            }
        }

        private fun loadStyles() {
            val at = fc(1)
            val len = lcb(1)
            if (len <= 0) return
            val cbStshi = u16(table, at)
            val shi = at + 2
            val cstd = u16(table, shi)
            val cbBase = u16(table, shi + 2)
            defaultFont = u16(table, shi + 12)
            var p = at + 2 + cbStshi
            val end = at + len
            for (istd in 0 until cstd) {
                if (p + 2 > end) break
                val cb = u16(table, p)
                val std = p + 2
                p = std + cb
                if (cb == 0) continue
                val stk = u16(table, std + 2) and 0xF
                val base = u16(table, std + 2) ushr 4
                val cupx = u16(table, std + 4) and 0xF
                var q = std + cbBase
                val cch = u16(table, q)
                q += 2 + cch * 2 + 2
                val upx = ArrayList<ByteArray>()
                for (k in 0 until cupx) {
                    if (q + 2 > std + cb) break
                    val n = u16(table, q)
                    q += 2
                    upx.add(table.copyOfRange(q.coerceAtMost(table.size), (q + n).coerceAtMost(table.size)))
                    q += n + (n and 1)
                }
                styles[istd] = when (stk) {
                    1 -> Style(1, base, upx.getOrNull(0), upx.getOrNull(1))
                    2 -> Style(2, base, null, upx.getOrNull(0))
                    else -> Style(stk, base, null, null)
                }
            }
        }

        private fun loadLists() {
            val at = fc(73)
            if (lcb(73) <= 0) return
            val cLst = s16(table, at).coerceAtLeast(0)
            var lvlAt = at + 2 + cLst * 28
            for (i in 0 until cLst) {
                val lstf = at + 2 + i * 28
                val lsid = i32(table, lstf)
                val simple = u8(table, lstf + 26) and 1 != 0
                val levels = ArrayList<Lvl>()
                for (k in 0 until if (simple) 1 else 9) {
                    val start = i32(table, lvlAt)
                    val nfc = u8(table, lvlAt + 4)
                    val cbChpx = u8(table, lvlAt + 24)
                    val cbPapx = u8(table, lvlAt + 25)
                    var q = lvlAt + 28
                    val papx = table.copyOfRange(q.coerceAtMost(table.size), (q + cbPapx).coerceAtMost(table.size))
                    q += cbPapx + cbChpx
                    val cch = u16(table, q)
                    q += 2
                    val sb = StringBuilder()
                    for (c in 0 until cch) sb.append(u16(table, q + c * 2).toChar())
                    q += cch * 2
                    levels.add(Lvl(start, nfc, sb.toString(), papx))
                    lvlAt = q
                }
                lists[lsid] = levels
            }
            val lfo = fc(74)
            if (lcb(74) > 0) {
                val n = i32(table, lfo).coerceIn(0, 10_000)
                for (i in 0 until n) lfoLsid.add(i32(table, lfo + 4 + i * 16))
            }
        }

        // ---------- sifat dari gaya ----------

        fun styleChp(istd: Int, depth: Int = 0): Chp {
            stdChp[istd]?.let { return it.copy() }
            val st = styles[istd]
            val c = if (st == null || depth > 10 || st.base == 0xFFF || st.base == istd) Chp(font = defaultFont) else styleChp(st.base, depth + 1)
            st?.chpx?.let { applyChp(c, it, 0, c.copy()) }
            stdChp[istd] = c.copy()
            return c
        }

        fun stylePap(istd: Int, depth: Int = 0): Pap {
            stdPap[istd]?.let { return it.copy() }
            val st = styles[istd]
            val p = if (st == null || depth > 10 || st.base == 0xFFF || st.base == istd) Pap() else stylePap(st.base, depth + 1)
            st?.papx?.let { if (it.size > 2) applyPap(p, it, 2) }
            p.istd = istd
            p.leftSet = false
            p.firstSet = false
            stdPap[istd] = p.copy()
            return p
        }

        private fun toggle(v: Int, style: Boolean): Boolean = when (v) {
            0 -> false
            1 -> true
            0x80 -> style
            0x81 -> !style
            else -> v != 0
        }

        fun applyChp(c: Chp, g: ByteArray, from: Int, style: Chp) {
            sprms(g, from) { sprm, p, _ ->
                when (sprm) {
                    0x0835 -> c.bold = toggle(u8(g, p), style.bold)
                    0x0836 -> c.italic = toggle(u8(g, p), style.italic)
                    0x0837, 0x2A53 -> c.strike = toggle(u8(g, p), style.strike)
                    0x083C -> c.hidden = toggle(u8(g, p), style.hidden)
                    0x083A, 0x083B -> c.caps = toggle(u8(g, p), style.caps)
                    0x0855 -> c.spec = u8(g, p) != 0
                    0x0806 -> c.data = u8(g, p) != 0
                    0x2A3E -> c.underline = u8(g, p) != 0
                    0x4A43 -> c.hps = u16(g, p).coerceIn(2, 3276)
                    0x2A42 -> c.color = ICO.getOrElse(u8(g, p)) { BLACK }
                    0x6870 -> c.color = cv(g, p) ?: BLACK
                    0x4A4F -> c.font = u16(g, p)
                    0x6A03 -> c.pic = i32(g, p)
                    0x4A30 -> charStyle(c, u16(g, p), 0)
                }
            }
        }

        /** Gaya karakter: hanya sifat yang diaturnya yang dipasang (beserta gaya dasarnya). */
        private fun charStyle(c: Chp, istd: Int, depth: Int) {
            val st = styles[istd] ?: return
            if (st.type != 2) return
            if (depth < 10 && st.base != 0xFFF && st.base != istd) charStyle(c, st.base, depth + 1)
            st.chpx?.let { applyChp(c, it, 0, c.copy()) }
        }

        fun applyPap(pp: Pap, g: ByteArray, from: Int) {
            sprms(g, from) { sprm, p, size ->
                when (sprm) {
                    0x2403, 0x2461 -> pp.jc = u8(g, p)
                    0x2416 -> pp.inTable = u8(g, p) != 0
                    0x2417 -> pp.ttp = u8(g, p) != 0
                    0x6649 -> pp.itap = i32(g, p)
                    0x244C -> if (u8(g, p) != 0) pp.ttp = pp.itap <= 1
                    0x840F, 0x845E -> { pp.left = s16(g, p); pp.leftSet = true }
                    0x840E, 0x845D -> pp.right = s16(g, p)
                    0x8411, 0x8460 -> { pp.first = s16(g, p); pp.firstSet = true }
                    0xA413 -> pp.before = u16(g, p)
                    0xA414 -> pp.after = u16(g, p)
                    0x6412 -> {
                        val dya = s16(g, p)
                        val mult = u16(g, p + 2) != 0
                        if (mult) { pp.line = dya / 240f; pp.lineExact = 0f } else { pp.lineExact = kotlin.math.abs(dya) / 20f; pp.line = 1f }
                    }
                    0x2407 -> pp.pageBreak = u8(g, p) != 0
                    0x460B -> pp.ilfo = u16(g, p)
                    0x260A -> pp.ilvl = u8(g, p)
                    0xD608 -> {
                        val n = u8(g, p)
                        if (n in 1..63) {
                            pp.centers = IntArray(n + 1) { s16(g, p + 1 + it * 2) }
                            val tcs = p + 1 + (n + 1) * 2
                            val avail = ((size - 1 - (n + 1) * 2) / 20).coerceIn(0, n)
                            pp.tcFlags = IntArray(n) { if (it < avail) u16(g, tcs + it * 20) else 0 }
                            pp.tcBorders = BooleanArray(n) { i ->
                                if (i >= avail) false else (0 until 4).any { e ->
                                    val brc = tcs + i * 20 + 4 + e * 4
                                    i32(g, brc) != -1 && u8(g, brc + 1) != 0
                                }
                            }
                        }
                    }
                    0xD612 -> {
                        val n = size / 2
                        pp.shades = IntArray(n) { i ->
                            val shd = u16(g, p + i * 2)
                            val fore = shd and 0x1F
                            val back = (shd shr 5) and 0x1F
                            val pat = shd shr 10
                            val ico = if (pat == 1) fore else back
                            if (ico == 0 || (pat != 0 && pat != 1)) 0 else ICO.getOrElse(ico) { 0 }
                        }
                    }
                    0xD670 -> {
                        val n = size / 10
                        pp.shades = IntArray(n) { i -> cv(g, p + i * 10 + 4)?.takeIf { it != 0xFFFFFFFF.toInt() } ?: 0 }
                    }
                    0xD605 -> pp.borders = (0 until 6).any { e -> i32(g, p + e * 4) != -1 && u8(g, p + e * 4 + 1) != 0 }
                    0xD613 -> pp.borders = (0 until 6).any { e -> u8(g, p + e * 8 + 5) != 0 }
                    0x9407 -> pp.rowHeight = s16(g, p)
                }
            }
        }

        // ---------- FKP: sifat per rentang byte di dokumen ----------

        private class Span(val from: Int, val to: Int, val bytes: ByteArray?)

        private fun fkp(index: Int, para: Boolean): List<Span> {
            val at = fc(index)
            val len = lcb(index)
            if (len < 12) return emptyList()
            val n = (len - 4) / 8
            val out = ArrayList<Span>()
            for (i in 0 until n) {
                val pn = i32(table, at + (n + 1) * 4 + i * 4) and 0x3FFFFF
                val page = pn * 512
                if (page + 512 > wd.size) continue
                val cnt = u8(wd, page + 511)
                for (j in 0 until cnt) {
                    val a = i32(wd, page + j * 4)
                    val b = i32(wd, page + (j + 1) * 4)
                    val bytes = if (!para) {
                        val off = u8(wd, page + (cnt + 1) * 4 + j) * 2
                        if (off == 0) null else {
                            val cb = u8(wd, page + off)
                            wd.copyOfRange(page + off + 1, (page + off + 1 + cb).coerceAtMost(wd.size))
                        }
                    } else {
                        val off = u8(wd, page + (cnt + 1) * 4 + j * 13) * 2
                        if (off == 0) null else {
                            val cb = u8(wd, page + off)
                            if (cb != 0) wd.copyOfRange(page + off + 1, (page + off + 1 + 2 * cb - 1).coerceAtMost(wd.size))
                            else {
                                val cb2 = u8(wd, page + off + 1)
                                wd.copyOfRange(page + off + 2, (page + off + 2 + 2 * cb2).coerceAtMost(wd.size))
                            }
                        }
                    }
                    out.add(Span(a, b, bytes))
                }
            }
            out.sortBy { it.from }
            return out
        }

        private fun find(spans: List<Span>, pos: Int): Span? {
            var lo = 0
            var hi = spans.size - 1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                val s = spans[mid]
                when {
                    pos < s.from -> hi = mid - 1
                    pos >= s.to -> lo = mid + 1
                    else -> return s
                }
            }
            return null
        }

        // ---------- isi ----------

        fun run(): WDoc {
            loadFonts()
            loadStyles()
            loadLists()
            val ccp = lw(3)
            val (text, fcs) = pieces(ccp)
            val chpx = fkp(12, false)
            val papx = fkp(13, true)
            val cp1 = stylePap(0)
            val normal = styleChp(0)
            val out = ArrayList<Any>()
            val chpCache = HashMap<Span?, Chp>()
            val papCache = HashMap<Span?, Pap>()

            fun papAt(fcPos: Int): Pap {
                val sp = find(papx, fcPos)
                papCache[sp]?.let { return it }
                val pp = if (sp?.bytes != null && sp.bytes.size >= 2) {
                    val istd = u16(sp.bytes, 0)
                    stylePap(istd).also { applyPap(it, sp.bytes, 2); it.istd = istd }
                } else cp1.copy()
                papCache[sp] = pp
                return pp
            }

            fun chpAt(fcPos: Int, pap: Pap): Chp {
                val sp = find(chpx, fcPos)
                val key = sp
                val base = styleChp(pap.istd)
                if (sp?.bytes == null) return base
                val cached = chpCache[key]
                if (cached != null && pap.istd == 0) return cached
                val c = base.copy()
                applyChp(c, sp.bytes, 0, base)
                if (pap.istd == 0) chpCache[key] = c
                return c
            }

            // Tabel yang sedang disusun.
            var rows = ArrayList<Pair<Pap, List<WCell>>>()
            var cells = ArrayList<WCell>()
            var cellParas = ArrayList<WPara>()

            fun finishTable() {
                if (rows.isEmpty() && cells.isEmpty()) return
                if (cells.isNotEmpty()) rows.add(Pap() to cells)
                buildTable(rows)?.let { out.add(it) }
                rows = ArrayList()
                cells = ArrayList()
                cellParas = ArrayList()
            }

            var start = 0
            var fields = ArrayList<Boolean>()
            val n = text.length
            var i = 0
            while (i < n) {
                val ch = text[i]
                if (ch != '\r' && ch != '\u0007' && ch != '\u000C' && i != n - 1) { i++; continue }
                // Satu paragraf: [start, i] dengan tanda akhirnya di i.
                val pap = papAt(fcs[i])
                val (para, broke, f2) = paragraph(text, fcs, start, i, pap, fields, ::chpAt)
                fields = f2
                val inCell = pap.inTable || pap.itap >= 1
                val empty = para.text.isEmpty() && para.images.isEmpty()
                when {
                    // Akhir baris tabel (tanda baris).
                    inCell && pap.itap <= 1 && pap.ttp -> {
                        if (cellParas.isNotEmpty()) { cells.add(WCell(cellParas, formula = cellFormula.orEmpty())); cellParas = ArrayList() }
                        cellFormula = null
                        rows.add(pap to cells)
                        cells = ArrayList()
                    }
                    inCell && pap.itap <= 1 -> {
                        cellParas.add(para)
                        if (ch == '\u0007') {
                            cells.add(WCell(cellParas, formula = cellFormula.orEmpty()))
                            cellFormula = null
                            cellParas = ArrayList()
                        }
                    }
                    // Tabel di dalam tabel: isinya ikut sebagai teks sel luarnya.
                    inCell -> if (!empty) cellParas.add(para)
                    else -> {
                        finishTable()
                        if (!(ch == '\u000C' && empty)) out.add(para)
                    }
                }
                if ((broke || ch == '\u000C') && rows.isEmpty() && cells.isEmpty()) out.add(WBreak)
                start = i + 1
                i++
            }
            finishTable()
            if (fonts.isEmpty()) fonts.add("")
            val (pg, mar) = section()
            return WDoc(
                pg.first, pg.second, mar[0], mar[1], mar[2], mar[3], out,
                fonts.getOrElse(normal.font.coerceAtLeast(0)) { "" }, normal.hps / 2f,
            )
        }

        /** Teks dokumen utama dan posisi byte tiap hurufnya di WordDocument (untuk mencari sifatnya). */
        private fun pieces(ccp: Int): Pair<String, IntArray> {
            val at = fc(33)
            val end = at + lcb(33)
            var p = at
            var plc = -1
            var plcLen = 0
            while (p < end) {
                when (u8(table, p)) {
                    1 -> p += 3 + s16(table, p + 1).coerceAtLeast(0)
                    2 -> { plcLen = i32(table, p + 1); plc = p + 5; break }
                    else -> break
                }
            }
            if (plc < 0) throw WordException("Dokumen Word lama ini rusak (teksnya tidak ditemukan).")
            val n = (plcLen - 4) / 12
            val sb = StringBuilder()
            val fcs = IntArray(ccp.coerceAtLeast(0))
            val cp1252 = String(ByteArray(256) { it.toByte() }, charset("windows-1252"))
            for (k in 0 until n) {
                val a = i32(table, plc + k * 4)
                val b = i32(table, plc + (k + 1) * 4)
                if (a >= ccp) break
                val e = minOf(b, ccp)
                val raw = i32(table, plc + (n + 1) * 4 + k * 8 + 2)
                val compressed = raw and 0x40000000 != 0
                val f = raw and 0x3FFFFFFF
                for (c in 0 until e - a) {
                    val pos = if (compressed) f / 2 + c else f + c * 2
                    sb.append(if (compressed) cp1252[u8(wd, pos)] else u16(wd, pos).toChar())
                    if (a + c < fcs.size) fcs[a + c] = pos
                }
            }
            return sb.toString() to fcs
        }

        private data class ParaResult(val para: WPara, val broke: Boolean, val fields: ArrayList<Boolean>)

        /** Kode kolom isian yang sedang dibaca, dan rumus tabel terakhir ({ =SUM(ABOVE) }) untuk sel berikutnya. */
        private val fieldInstr = StringBuilder()
        private var cellFormula: String? = null

        /** Paragraf dari huruf [a, markAt) (tanda akhir di [markAt]). */
        private fun paragraph(
            text: String, fcs: IntArray, a: Int, markAt: Int, pap: Pap, fieldsIn: ArrayList<Boolean>, chpAt: (Int, Pap) -> Chp,
        ): ParaResult {
            val fields = fieldsIn
            val runs = ArrayList<WRun>()
            val images = ArrayList<WImage>()
            var broke = false
            val sb = StringBuilder()
            var cur: Chp? = null
            fun flush() {
                val c = cur ?: return
                if (sb.isNotEmpty()) {
                    val t = if (c.caps) sb.toString().uppercase() else sb.toString()
                    runs.add(WRun(t, c.bold, c.italic, c.underline, c.strike, c.hps / 2f, c.color, fonts.getOrElse(c.font) { "" }))
                }
                sb.setLength(0)
            }
            val endAt = if (markAt == text.length - 1 && text[markAt] != '\r' && text[markAt] != '\u0007' && text[markAt] != '\u000C') markAt + 1 else markAt
            for (k in a until endAt) {
                val ch = text[k]
                val c = chpAt(fcs[k], pap)
                when (ch.code) {
                    0x13 -> { flush(); if (fields.isEmpty()) fieldInstr.setLength(0); fields.add(false); continue }
                    0x14 -> {
                        flush()
                        if (fields.size == 1) fieldInstr.toString().trim().takeIf { it.startsWith("=") }?.let { cellFormula = it }
                        if (fields.isNotEmpty()) fields[fields.size - 1] = true
                        continue
                    }
                    0x15 -> { flush(); if (fields.isNotEmpty()) fields.removeAt(fields.size - 1); continue }
                }
                if (fields.size == 1 && !fields[0] && fieldInstr.length < 400) fieldInstr.append(ch)
                if (!fields.all { it } || c.hidden) continue
                if (c.spec || ch.code < 0x20 && ch != '\t' && ch != '\u000B') {
                    when (ch.code) {
                        0x01 -> if (c.pic >= 0 && !c.data) picture(c.pic)?.let { images.add(it) }
                        0x0C -> broke = true
                        0x1E, 0x0E -> {
                            if (cur != null && !same(cur!!, c)) flush()
                            cur = c
                            sb.append(if (ch.code == 0x1E) '-' else '\n')
                        }
                    }
                    continue
                }
                if (cur != null && !same(cur!!, c)) flush()
                cur = c
                sb.append(if (ch == '\u000B') '\n' else ch)
            }
            flush()
            val markChp = chpAt(fcs[markAt.coerceAtMost(fcs.size - 1).coerceAtLeast(0)], pap)
            if (runs.isEmpty()) runs.add(WRun("", size = markChp.hps / 2f, font = fonts.getOrElse(markChp.font) { "" }))
            val list = listMarker(pap)
            val pp = if (list != null) pap.copy().also { lp -> list.second?.let { applyPap(lp, it, 0) }; applyLevelOverride(lp, pap) } else pap
            val para = WPara(
                runs,
                when (pp.jc) { 1 -> WAlign.CENTER; 2 -> WAlign.RIGHT; 3, 4, 5 -> WAlign.JUSTIFY; else -> WAlign.LEFT },
                pp.left / 20f, pp.right / 20f, pp.first / 20f, pp.before / 20f, pp.after / 20f, pp.line, pp.lineExact,
                list?.first, pp.pageBreak, images, "s${pp.istd}", false,
            )
            return ParaResult(para, broke, fields)
        }

        /** Indentasi yang diatur langsung di paragraf menang atas indentasi tingkat daftar. */
        private fun applyLevelOverride(lp: Pap, direct: Pap) {
            if (direct.leftSet) lp.left = direct.left
            if (direct.firstSet) lp.first = direct.first
        }

        private fun same(a: Chp, b: Chp) = a.bold == b.bold && a.italic == b.italic && a.underline == b.underline &&
            a.strike == b.strike && a.hps == b.hps && a.color == b.color && a.font == b.font && a.caps == b.caps

        private fun listMarker(pap: Pap): Pair<String, ByteArray?>? {
            if (pap.ilfo <= 0 || pap.ilfo == 2047) return null
            val lsid = lfoLsid.getOrNull(pap.ilfo - 1) ?: return "• " to null
            val levels = lists[lsid] ?: return "• " to null
            val lv = pap.ilvl.coerceIn(0, levels.size - 1)
            val lvl = levels[lv]
            val c = counters.getOrPut(lsid) { IntArray(9) { -1 } }
            c[lv] = if (c[lv] < 0) lvl.start else c[lv] + 1
            for (k in lv + 1 until 9) c[k] = -1
            if (lvl.nfc == 23) return "• " to lvl.papx
            if (lvl.nfc == 255) return null
            val sb = StringBuilder()
            for (ch in lvl.text) {
                if (ch.code < 9) {
                    val k = ch.code
                    val l = levels.getOrNull(k) ?: continue
                    val v = if (c[k] < 0) l.start else c[k]
                    sb.append(WordFiles.formatNumber(v, nfcName(l.nfc)))
                } else sb.append(ch)
            }
            val t = sb.toString().trim()
            return (if (t.isEmpty()) "• " else "$t ") to lvl.papx
        }

        private fun nfcName(nfc: Int) = when (nfc) {
            1 -> "upperRoman"
            2 -> "lowerRoman"
            3 -> "upperLetter"
            4 -> "lowerLetter"
            22 -> "decimalZero"
            else -> "decimal"
        }

        /** Gambar sisipan: data PICF di aliran Data; isinya dicari sebagai PNG atau JPEG. */
        private fun picture(at: Int): WImage? {
            val d = data ?: return null
            if (at < 0 || at + 68 > d.size) return null
            val lcb = i32(d, at)
            val end = (at + lcb).coerceAtMost(d.size)
            if (lcb < 68 || end <= at) return null
            val mx = u16(d, at + 32).takeIf { it > 0 } ?: 1000
            val my = u16(d, at + 34).takeIf { it > 0 } ?: 1000
            val w = s16(d, at + 28) * mx / 1000f / 20f
            val h = s16(d, at + 30) * my / 1000f / 20f
            var p = at + u16(d, at + 4)
            while (p + 8 < end) {
                if (u8(d, p) == 0x89 && u8(d, p + 1) == 0x50 && u8(d, p + 2) == 0x4E && u8(d, p + 3) == 0x47) {
                    // PNG: sampai potongan IEND.
                    var q = p + 8
                    while (q + 12 <= end) {
                        val len = (u8(d, q) shl 24) or (u8(d, q + 1) shl 16) or (u8(d, q + 2) shl 8) or u8(d, q + 3)
                        val type = String(d, q + 4, 4, Charsets.ISO_8859_1)
                        q += 12 + len.coerceAtLeast(0)
                        if (type == "IEND") break
                    }
                    return WImage(d.copyOfRange(p, q.coerceAtMost(end)), "png", w, h)
                }
                if (u8(d, p) == 0xFF && u8(d, p + 1) == 0xD8 && u8(d, p + 2) == 0xFF) {
                    return WImage(d.copyOfRange(p, end), "jpg", w, h)
                }
                p++
            }
            return null
        }

        /** Baris-baris tabel menjadi satu tabel dengan kolom grid gabungan dari batas kolom semua baris. */
        private fun buildTable(rows: List<Pair<Pap, List<WCell>>>): WTable? {
            if (rows.isEmpty()) return null
            val edges = java.util.TreeSet<Int>()
            for ((pap, cells) in rows) {
                val c = pap.centers
                if (c != null && c.size >= 2) c.forEach { edges.add(it) }
                else {
                    for (k in 0..cells.size) edges.add(k * 1440)
                }
            }
            val e = edges.toList()
            if (e.size < 2) return null
            val grid = (0 until e.size - 1).map { (e[it + 1] - e[it]) / 20f }
            var borders = false
            var bordersKnown = false
            val out = ArrayList<WRow>()
            for ((pap, cells) in rows) {
                pap.borders?.let { bordersKnown = true; if (it) borders = true }
                if (pap.tcBorders?.any { it } == true) borders = true
                val c = pap.centers ?: IntArray(cells.size + 1) { it * 1440 }
                val row = ArrayList<WCell>()
                val skip = e.indexOf(c.first()).coerceAtLeast(0)
                for ((k, cell) in cells.withIndex()) {
                    if (k + 1 >= c.size) break
                    val from = e.indexOf(c[k]).coerceAtLeast(0)
                    val to = e.indexOf(c[k + 1]).coerceAtLeast(from + 1)
                    val tf = pap.tcFlags?.getOrNull(k) ?: 0
                    val horz = tf and 0x3
                    val vert = (tf shr 5) and 0x3
                    val fill = pap.shades?.getOrNull(k) ?: 0
                    if (horz >= 2 && row.isNotEmpty()) {
                        val prev = row.removeAt(row.size - 1)
                        row.add(WCell(prev.paras + cell.paras.filter { it.text.isNotBlank() }, prev.span + (to - from), prev.vMerge, prev.fill, prev.formula))
                        continue
                    }
                    row.add(WCell(cell.paras, to - from, when (vert) { 3 -> 1; 1 -> 2; else -> 0 }, fill, cell.formula))
                }
                if (row.isNotEmpty()) out.add(WRow(row, kotlin.math.abs(pap.rowHeight) / 20f, skip))
            }
            if (out.isEmpty()) return null
            return WTable(grid, out, if (bordersKnown) borders else true, (e.first() / 20f).coerceAtLeast(0f), WAlign.LEFT)
        }

        /** Ukuran kertas dan batas dari bagian pertama dokumen. */
        private fun section(): Pair<Pair<Float, Float>, FloatArray> {
            var w = 12240
            var h = 15840
            var l = 1800
            var r = 1800
            var t = 1440
            var b = 1440
            val at = fc(6)
            if (lcb(6) >= 16) {
                val n = (lcb(6) - 4) / 16
                if (n >= 1) {
                    val sed = at + (n + 1) * 4
                    val fcSepx = i32(table, sed + 2)
                    if (fcSepx > 0 && fcSepx + 2 < wd.size) {
                        val cb = u16(wd, fcSepx)
                        val g = wd.copyOfRange(fcSepx + 2, (fcSepx + 2 + cb).coerceAtMost(wd.size))
                        sprms(g, 0) { sprm, p, _ ->
                            when (sprm) {
                                0xB01F -> w = u16(g, p)
                                0xB020 -> h = u16(g, p)
                                0xB021 -> l = u16(g, p)
                                0xB022 -> r = u16(g, p)
                                0x9023 -> t = kotlin.math.abs(s16(g, p))
                                0x9024 -> b = kotlin.math.abs(s16(g, p))
                            }
                        }
                    }
                }
            }
            val pw = (w / 20f).coerceIn(72f, 5000f)
            val ph = (h / 20f).coerceIn(72f, 5000f)
            val lim = minOf(pw, ph) / 3f
            return (pw to ph) to floatArrayOf((l / 20f).coerceIn(0f, lim), (t / 20f).coerceIn(0f, lim), (r / 20f).coerceIn(0f, lim), (b / 20f).coerceIn(0f, lim))
        }
    }
}
