package id.hananote.data

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.pow

/**
 * Rumus di sel tabel, seperti di Word dan Excel: isi sel yang diawali "=" dihitung, dan hasilnya yang tampil.
 *
 * - Nama sel: huruf kolom + nomor baris (A1 = kolom pertama baris pertama), rentang A1:B3.
 * - Arah: ATAS/ABOVE, BAWAH/BELOW, KIRI/LEFT, KANAN/RIGHT = semua angka di arah itu (sekolom/sebaris).
 * - Fungsi: SUM/JUMLAH, AVERAGE/RATA, MIN, MAX/MAKS, COUNT/HITUNG, PRODUCT/KALI, ROUND/BULAT, ABS.
 * - Hitungan: + - * / ^, juga x × untuk kali, : ÷ untuk bagi, dan % (10% = 0,1). Isi fungsi dipisah ";".
 * - Angka ditulis cara Indonesia (150.000 dan 2,5); "Rp", "$", satuan seperti "kg", dan "%" dikenali, dan hasilnya
 *   ikut memakainya bila angka-angkanya sejenis (jumlah harga ber-"Rp" tampil ber-"Rp").
 *
 * Kode murni Kotlin (tanpa Android) supaya bisa diuji di JVM.
 */
object TableFormulas {
    const val ERR_SYNTAX = "#RUMUS?"
    const val ERR_DIV0 = "#BAGI 0"
    const val ERR_REF = "#SEL?"
    const val ERR_CYCLE = "#MELINGKAR"

    fun isFormula(s: String): Boolean {
        val t = s.trimStart()
        return t.length > 1 && t[0] == '='
    }

    /** Nama kolom: 0 → A, 25 → Z, 26 → AA. */
    fun colName(c: Int): String {
        var n = c
        val sb = StringBuilder()
        do {
            sb.insert(0, 'A' + n % 26)
            n = n / 26 - 1
        } while (n >= 0)
        return sb.toString()
    }

    fun cellName(r: Int, c: Int): String = colName(c) + (r + 1)

    private fun colIndex(letters: String): Int {
        var n = 0
        for (ch in letters.uppercase()) n = n * 26 + (ch - 'A' + 1)
        return n - 1
    }

    // ---------------------------------------------------------------- angka

    /** Angka beserta tampilannya: awalan mata uang ([pre]), satuan di belakang ([suf]), atau persen ([pct]). */
    class Num(val v: Double, val pre: String = "", val suf: String = "", val pct: Boolean = false) {
        val neutral: Boolean get() = pre.isEmpty() && suf.isEmpty() && !pct
        val key: String get() = pre.trim().uppercase().replace(".", "") + "|" + suf.trim().lowercase() + "|" + pct
        fun with(v: Double) = Num(v, pre, suf, pct)
        fun unitOf(o: Num) = Num(v, o.pre, o.suf, o.pct)
        fun plain() = Num(v)
    }

    private val CURRENCY = listOf("US$", "USD", "IDR", "Rp.", "Rp", "$", "€", "£", "¥")
    private val UNIT = Regex("[\\p{L}µ°][\\p{L}µ°²³/. ]{0,15}")

    /** Angka di isi sel ("Rp150.000", "50 kg", "2,5", "10%"), atau null bila bukan angka. */
    fun parseNumber(text: String): Num? {
        var s = text.trim()
        if (s.isEmpty()) return null
        var neg = false
        fun sign() {
            if (s.startsWith("-") || s.startsWith("−")) { neg = !neg; s = s.substring(1).trimStart() }
            else if (s.startsWith("+")) s = s.substring(1).trimStart()
        }
        sign()
        var pre = ""
        for (cur in CURRENCY) {
            if (!s.startsWith(cur, ignoreCase = true)) continue
            val rest = s.substring(cur.length)
            if (rest.isNotEmpty() && rest[0].isLetter()) continue
            pre = s.substring(0, cur.length) + if (rest.startsWith(" ")) " " else ""
            s = rest.trimStart()
            break
        }
        if (pre.isNotEmpty()) sign()
        if (s.endsWith(",-") || s.endsWith(".-")) s = s.dropLast(2).trimEnd()
        var i = 0
        while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == ',')) i++
        if (i == 0) return null
        val v = parseCore(s.substring(0, i)) ?: return null
        val rest = s.substring(i)
        val r = rest.trim()
        var pct = false
        var suf = ""
        if (r.isNotEmpty()) {
            when {
                r == "%" -> pct = true
                UNIT.matches(r) && pre.isEmpty() -> suf = (if (rest.startsWith(" ")) " " else "") + r
                else -> return null
            }
        }
        val signed = if (neg) -v else v
        return Num(if (pct) signed / 100.0 else signed, pre, suf, pct)
    }

    /** "150.000" → 150000, "2,5" → 2.5, "1.500,75" → 1500.75, "1,234.5" → 1234.5, "2.5" → 2.5. */
    fun parseCore(core: String): Double? {
        if (core.none { it.isDigit() }) return null
        val src = if (core[0] == '.' || core[0] == ',') "0$core" else core
        if (src.last() == '.' || src.last() == ',') return null
        val dots = src.count { it == '.' }
        val commas = src.count { it == ',' }
        val dec: Char?
        val thou: Char?
        when {
            dots > 0 && commas > 0 -> {
                if (src.lastIndexOf(',') > src.lastIndexOf('.')) { dec = ','; thou = '.' } else { dec = '.'; thou = ',' }
            }
            commas > 1 -> { dec = null; thou = ',' }
            commas == 1 -> { dec = ','; thou = null }
            dots > 1 -> { dec = null; thou = '.' }
            dots == 1 -> {
                val at = src.indexOf('.')
                val after = src.length - at - 1
                // "150.000" ribuan; "2.5", "0.125", "1234.567" desimal.
                if (after == 3 && at in 1..3 && src[0] != '0') { dec = null; thou = '.' } else { dec = '.'; thou = null }
            }
            else -> { dec = null; thou = null }
        }
        val decAt = if (dec != null) src.lastIndexOf(dec) else -1
        if (dec != null && src.count { it == dec } > 1) return null
        val intPart = if (decAt >= 0) src.substring(0, decAt) else src
        val frac = if (decAt >= 0) src.substring(decAt + 1) else ""
        if (frac.any { !it.isDigit() }) return null
        val groups = if (thou != null) intPart.split(thou) else listOf(intPart)
        if (thou != null && (groups[0].isEmpty() || groups[0].length > 3 || groups.drop(1).any { it.length != 3 })) return null
        val digits = groups.joinToString("")
        if (digits.any { !it.isDigit() }) return null
        return (digits.ifEmpty { "0" } + if (frac.isNotEmpty()) ".$frac" else "").toDoubleOrNull()
    }

    /** Angka cara Indonesia: titik ribuan, koma desimal, paling banyak 2 angka di belakang koma. */
    fun formatPlain(v: Double): String {
        if (v == 0.0) return "0"
        var bd = BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP)
        if (bd.signum() == 0) bd = BigDecimal.valueOf(v).round(java.math.MathContext(3)).let {
            if (it.scale() > 8) it.setScale(8, RoundingMode.HALF_UP) else it
        }
        bd = bd.stripTrailingZeros()
        if (bd.signum() == 0) return "0"
        val neg = bd.signum() < 0
        val text = bd.abs().toPlainString()
        val intPart = text.substringBefore('.')
        val frac = if ('.' in text) text.substringAfter('.') else ""
        val grouped = StringBuilder()
        for ((k, ch) in intPart.withIndex()) {
            if (k > 0 && (intPart.length - k) % 3 == 0) grouped.append('.')
            grouped.append(ch)
        }
        return (if (neg) "-" else "") + grouped + if (frac.isNotEmpty()) ",$frac" else ""
    }

    fun format(n: Num): String {
        val body = formatPlain(if (n.pct) n.v * 100.0 else n.v)
        val neg = body.startsWith("-")
        return (if (neg) "-" else "") + n.pre + body.removePrefix("-") + if (n.pct) "%" else n.suf
    }

    // ---------------------------------------------------------------- nilai

    private sealed class V
    private class N(val n: Num) : V()
    private class E(val code: String) : V()
    /** Teks yang bukan angka. */
    private data object T : V()
    /** Sel kosong. */
    private data object Z : V()

    private class Fail(val code: String) : Exception(code, null, false, false)

    /**
     * Isi tampil semua sel tabel [rows] × [cols] dengan isi asli [cells]: sel berumus diganti hasilnya, sel lain
     * tetap. [span] (baris, kolom) → [r, c, rs, cs] sel (gabungan) yang tampil di sana.
     */
    fun evaluate(rows: Int, cols: Int, cells: List<String>, span: (Int, Int) -> IntArray): List<String> =
        evaluate(rows, cols, cells, span, rawOnSyntax = true)

    /**
     * [rawOnSyntax]: sel yang isinya tidak bisa dibaca sebagai rumus (misalnya teks biasa yang kebetulan diawali "=")
     * tetap menampilkan isinya sendiri, bukan "#RUMUS?".
     */
    private fun evaluate(rows: Int, cols: Int, cells: List<String>, span: (Int, Int) -> IntArray, rawOnSyntax: Boolean): List<String> {
        if (cells.none { isFormula(it) }) return cells
        val e = Engine(rows, cols, cells, span)
        return List(rows * cols) { k ->
            if (!isFormula(cells[k])) cells[k] else when (val v = e.valueAt(k)) {
                is N -> format(v.n)
                is E -> if (rawOnSyntax && v.code == ERR_SYNTAX) cells[k] else v.code
                else -> ""
            }
        }
    }

    /** Hasil satu rumus [formula] bila ditaruh di sel ([r], [c]), untuk pratinjau. */
    fun preview(rows: Int, cols: Int, cells: List<String>, span: (Int, Int) -> IntArray, r: Int, c: Int, formula: String): String {
        val k = r * cols + c
        if (k !in cells.indices) return ""
        val next = cells.toMutableList()
        next[k] = formula
        return evaluate(rows, cols, next, span, rawOnSyntax = false)[k]
    }

    private class Engine(val rows: Int, val cols: Int, val cells: List<String>, val span: (Int, Int) -> IntArray) {
        private val state = IntArray(cells.size)
        private val memo = arrayOfNulls<V>(cells.size)

        fun anchor(r: Int, c: Int): Int {
            val s = span(r, c)
            return s[0] * cols + s[1]
        }

        fun valueAt(k: Int): V {
            memo[k]?.let { return it }
            val raw = cells[k]
            if (!isFormula(raw)) {
                val v: V = if (raw.isBlank()) Z else parseNumber(raw)?.let { N(it) } ?: T
                memo[k] = v
                return v
            }
            if (state[k] == 1) return E(ERR_CYCLE)
            state[k] = 1
            val v = try {
                val p = Parser(raw.trimStart().substring(1), this, k / cols, k % cols, k)
                N(p.parseAll())
            } catch (f: Fail) {
                E(f.code)
            } catch (_: Exception) {
                E(ERR_SYNTAX)
            }
            state[k] = 2
            memo[k] = v
            return v
        }
    }

    // ---------------------------------------------------------------- pengurai

    private class Parser(val src: String, val eng: Engine, val row: Int, val col: Int, val self: Int) {
        var i = 0

        fun parseAll(): Num {
            val v = expr()
            ws()
            if (i < src.length) throw Fail(ERR_SYNTAX)
            if (v.v.isNaN() || v.v.isInfinite()) throw Fail(ERR_DIV0)
            return v
        }

        fun ws() {
            while (i < src.length && (src[i].isWhitespace() || src[i] == '$')) i++
        }

        fun peek(): Char {
            ws()
            return if (i < src.length) src[i] else '\u0000'
        }

        fun expr(): Num {
            var a = term()
            while (true) {
                when (peek()) {
                    '+' -> { i++; a = add(a, term(), 1.0) }
                    '-', '−' -> { i++; a = add(a, term(), -1.0) }
                    else -> return a
                }
            }
        }

        fun term(): Num {
            var a = unary()
            while (true) {
                when (peek()) {
                    '*', 'x', 'X', '×', '·' -> { i++; a = mul(a, unary()) }
                    '/', ':', '÷' -> { i++; a = div(a, unary()) }
                    else -> return a
                }
            }
        }

        fun unary(): Num = when (peek()) {
            '-', '−' -> { i++; unary().let { it.with(-it.v) } }
            '+' -> { i++; unary() }
            else -> power()
        }

        fun power(): Num {
            val a = postfix()
            if (peek() == '^') {
                i++
                val b = unary()
                return Num(a.v.pow(b.v))
            }
            return a
        }

        fun postfix(): Num {
            var a = primary()
            while (peek() == '%') {
                i++
                a = if (a.neutral) Num(a.v / 100.0, pct = true) else a.with(a.v / 100.0)
            }
            return a
        }

        fun primary(): Num {
            val ch = peek()
            when {
                ch == '(' -> {
                    i++
                    val v = expr()
                    expect(')')
                    return v
                }
                ch.isDigit() || ch == '.' || ch == ',' -> return number()
                ch == '#' -> throw Fail(ERR_REF)
                ch.isLetter() -> {
                    val save = i
                    ref()?.let { (r, c) -> return scalar(cellValue(r, c)) }
                    i = save
                    val name = name()
                    if (peek() != '(') throw Fail(ERR_SYNTAX)
                    i++
                    return call(name)
                }
                else -> throw Fail(ERR_SYNTAX)
            }
        }

        fun expect(c: Char) {
            if (peek() != c) throw Fail(ERR_SYNTAX)
            i++
        }

        fun number(): Num {
            ws()
            val start = i
            while (i < src.length) {
                val ch = src[i]
                if (ch.isDigit()) { i++; continue }
                // Titik/koma hanya bagian angka bila diikuti angka ("1.500", "2,5"); "A1, 3" tetap pemisah.
                if ((ch == '.' || ch == ',') && i + 1 < src.length && src[i + 1].isDigit()) { i++; continue }
                break
            }
            val core = src.substring(start, i)
            return Num(parseCore(core) ?: throw Fail(ERR_SYNTAX))
        }

        /** Alamat sel (huruf kolom + nomor baris), atau null tanpa memajukan posisi. */
        fun ref(): Pair<Int, Int>? {
            ws()
            var j = i
            val ls = j
            while (j < src.length && src[j].isLetter() && src[j].code < 128) j++
            val letters = src.substring(ls, j)
            if (letters.isEmpty() || letters.length > 3) return null
            if (j < src.length && src[j] == '$') j++
            val ds = j
            while (j < src.length && src[j].isDigit()) j++
            if (j == ds) return null
            // "A1xB1", "A1x2": x sesudah alamat berarti kali.
            if (j < src.length && ((src[j].isLetter() && src[j] != 'x' && src[j] != 'X') || src[j] == '(')) return null
            val r = src.substring(ds, j).toIntOrNull()?.minus(1) ?: return null
            i = j
            return r to colIndex(letters)
        }

        fun name(): String {
            ws()
            val s = i
            while (i < src.length && (src[i].isLetter() || src[i] == '_' ||
                    ((src[i] == '-' || src[i] == '.') && i + 1 < src.length && src[i + 1].isLetter() && i > s))) i++
            return src.substring(s, i).uppercase().replace("-", "").replace(".", "").replace("_", "")
        }

        fun cellValue(r: Int, c: Int): V {
            if (r !in 0 until eng.rows || c !in 0 until eng.cols) throw Fail(ERR_REF)
            val k = eng.anchor(r, c)
            if (k == self) throw Fail(ERR_CYCLE)
            return eng.valueAt(k)
        }

        fun scalar(v: V): Num = when (v) {
            is N -> v.n
            is E -> throw Fail(v.code)
            else -> Num(0.0)
        }

        /** Satu isian fungsi: arah, rentang, atau hitungan biasa. */
        fun arg(out: MutableList<V>) {
            ws()
            val save = i
            if (peek().isLetter()) {
                val n = name()
                val dir = when (n) {
                    "ABOVE", "ATAS" -> 0
                    "BELOW", "BAWAH" -> 1
                    "LEFT", "KIRI" -> 2
                    "RIGHT", "KANAN" -> 3
                    else -> -1
                }
                if (dir >= 0 && peek().let { it == ')' || it == ';' || it == ',' }) {
                    direction(dir, out)
                    return
                }
                i = save
                val a = ref()
                if (a != null) {
                    val afterRef = i
                    when (peek()) {
                        ':' -> {
                            i++
                            val b = ref()
                            if (b != null) {
                                range(a, b, out)
                                return
                            }
                        }
                        // Satu sel saja: teks dan sel kosong tidak ikut dihitung (seperti rentang).
                        ')', ';', ',' -> {
                            out.add(cellValue(a.first, a.second))
                            return
                        }
                    }
                    i = afterRef
                }
                i = save
            }
            out.add(N(expr()))
        }

        fun range(a: Pair<Int, Int>, b: Pair<Int, Int>, out: MutableList<V>) {
            val r0 = minOf(a.first, b.first)
            val r1 = maxOf(a.first, b.first)
            val c0 = minOf(a.second, b.second)
            val c1 = maxOf(a.second, b.second)
            if (r0 < 0 || c0 < 0 || r1 >= eng.rows || c1 >= eng.cols) throw Fail(ERR_REF)
            val seen = HashSet<Int>()
            for (r in r0..r1) for (c in c0..c1) {
                val k = eng.anchor(r, c)
                if (k == self || !seen.add(k)) continue
                out.add(eng.valueAt(k))
            }
        }

        fun direction(dir: Int, out: MutableList<V>) {
            val sp = eng.span(row, col)
            val seen = HashSet<Int>()
            fun take(r: Int, c: Int) {
                val k = eng.anchor(r, c)
                if (k != self && seen.add(k)) out.add(eng.valueAt(k))
            }
            when (dir) {
                0 -> for (r in sp[0] - 1 downTo 0) take(r, sp[1])
                1 -> for (r in sp[0] + sp[2] until eng.rows) take(r, sp[1])
                2 -> for (c in sp[1] - 1 downTo 0) take(sp[0], c)
                else -> for (c in sp[1] + sp[3] until eng.cols) take(sp[0], c)
            }
        }

        fun call(name: String): Num {
            val args = ArrayList<V>()
            val scalars = ArrayList<Num>()
            if (peek() != ')') {
                while (true) {
                    val before = args.size
                    arg(args)
                    if (args.size == before + 1 && args[before] is N) scalars.add((args[before] as N).n) else scalars.add(Num(Double.NaN))
                    when (peek()) {
                        ';', ',' -> i++
                        ')' -> break
                        else -> throw Fail(ERR_SYNTAX)
                    }
                }
            }
            expect(')')
            args.firstOrNull { it is E }?.let { throw Fail((it as E).code) }
            val nums = args.mapNotNull { (it as? N)?.n }
            return when (name) {
                "SUM", "JUMLAH", "TOTAL" -> nums.fold(Num(0.0)) { a, b -> add(a, b, 1.0) }.let { same(nums, it.v) }
                "AVERAGE", "AVG", "RATA", "RATARATA", "RERATA" -> {
                    if (nums.isEmpty()) throw Fail(ERR_DIV0)
                    same(nums, nums.sumOf { it.v } / nums.size)
                }
                "MIN", "MINIMUM", "TERKECIL" -> if (nums.isEmpty()) Num(0.0) else same(nums, nums.minOf { it.v })
                "MAX", "MAKS", "MAKSIMUM", "TERBESAR" -> if (nums.isEmpty()) Num(0.0) else same(nums, nums.maxOf { it.v })
                "COUNT", "HITUNG", "BANYAK" -> Num(nums.size.toDouble())
                "PRODUCT", "KALI", "PERKALIAN" -> if (nums.isEmpty()) Num(0.0) else nums.drop(1).fold(nums[0]) { a, b -> mul(a, b) }
                "ROUND", "BULAT", "BULATKAN" -> {
                    if (scalars.isEmpty() || scalars.size > 2 || scalars.any { it.v.isNaN() }) throw Fail(ERR_SYNTAX)
                    val digits = scalars.getOrNull(1)?.v?.toInt() ?: 0
                    val x = scalars[0]
                    x.with(BigDecimal.valueOf(x.v).setScale(digits, RoundingMode.HALF_UP).toDouble())
                }
                "ABS", "MUTLAK" -> {
                    if (scalars.size != 1 || scalars[0].v.isNaN()) throw Fail(ERR_SYNTAX)
                    scalars[0].with(abs(scalars[0].v))
                }
                else -> throw Fail(ERR_SYNTAX)
            }
        }

        /** Hasil [v] dengan tampilan bersama angka-angka [nums] bila semuanya sejenis. */
        fun same(nums: List<Num>, v: Double): Num {
            val marked = nums.filter { !it.neutral }
            if (marked.isEmpty()) return Num(v)
            val k = marked[0].key
            return if (marked.all { it.key == k }) marked[0].with(v) else Num(v)
        }

        fun add(a: Num, b: Num, sign: Double): Num = same(listOf(a, b), a.v + sign * b.v)

        fun mul(a: Num, b: Num): Num {
            val v = a.v * b.v
            return when {
                a.pct && b.pct -> Num(v, pct = true)
                a.pct -> b.with(v)
                b.pct -> a.with(v)
                a.pre.isNotEmpty() && b.pre.isEmpty() -> Num(v, pre = a.pre)
                b.pre.isNotEmpty() && a.pre.isEmpty() -> Num(v, pre = b.pre)
                a.pre.isNotEmpty() -> Num(v)
                a.suf.isNotEmpty() && b.suf.isEmpty() -> Num(v, suf = a.suf)
                b.suf.isNotEmpty() && a.suf.isEmpty() -> Num(v, suf = b.suf)
                else -> Num(v)
            }
        }

        fun div(a: Num, b: Num): Num {
            if (b.v == 0.0) throw Fail(ERR_DIV0)
            val v = a.v / b.v
            return when {
                b.neutral || b.pct -> a.with(v)
                a.key == b.key -> Num(v)
                a.pre.isNotEmpty() && b.pre.isEmpty() -> Num(v, pre = a.pre)
                else -> Num(v)
            }
        }
    }

    // ---------------------------------------------------------------- geser alamat

    /**
     * Alamat sel di semua rumus [cells] disesuaikan setelah baris ([rowsAxis]) atau kolom
     * disisipkan/dibuang: [at] nomor baris/kolom pertama yang terkena, [delta] > 0 banyak yang disisipkan di
     * [at], < 0 banyak yang dibuang mulai [at]. Alamat yang selnya ikut terbuang jadi "#SEL".
     * [cells] adalah keadaan SESUDAH perubahan; [origin] memberi baris/kolom asal sel ke-k sebelum perubahan.
     */
    fun shift(cells: List<String>, rowsAxis: Boolean, at: Int, delta: Int, origin: (Int) -> Int): List<String> {
        if (delta == 0 || cells.none { isFormula(it) }) return cells
        return cells.mapIndexed { k, s ->
            if (!isFormula(s)) s else shiftFormula(s, rowsAxis, at, delta, origin(k))
        }
    }

    private class RefText(val end: Int, val d1: String, val letters: String, val d2: String, val row: Int) {
        val col: Int get() = colIndex(letters)
    }

    /** Alamat sel yang dimulai di [s][[i]], atau null. */
    private fun readRef(s: String, i: Int): RefText? {
        var j = i
        val d1 = if (j < s.length && s[j] == '$') { j++; "$" } else ""
        val ls = j
        while (j < s.length && s[j].isLetter() && s[j].code < 128) j++
        val letters = s.substring(ls, j)
        if (letters.isEmpty() || letters.length > 3) return null
        val d2 = if (j < s.length && s[j] == '$') { j++; "$" } else ""
        val ds = j
        while (j < s.length && s[j].isDigit()) j++
        if (j == ds) return null
        if (j < s.length && ((s[j].isLetter() && s[j] != 'x' && s[j] != 'X') || s[j] == '(' || s[j] == '_')) return null
        val row = s.substring(ds, j).toIntOrNull()?.minus(1) ?: return null
        return RefText(j, d1, letters, d2, row)
    }

    /** Lihat [shift]; [own] baris/kolom asal sel rumus ini sebelum perubahan. */
    fun shiftFormula(formula: String, rowsAxis: Boolean, at: Int, delta: Int, own: Int): String {
        val removedEnd = if (delta < 0) at - delta - 1 else -1
        fun moved(x: Int): Int? = when {
            delta > 0 -> if (x >= at) x + delta else x
            x < at -> x
            x > removedEnd -> x + delta
            else -> null
        }
        fun idx(r: RefText) = if (rowsAxis) r.row else r.col
        fun build(r: RefText, x: Int): String {
            if (rowsAxis) return r.d1 + r.letters + r.d2 + (x + 1)
            val name = colName(x).let { if (r.letters.all { it.isLowerCase() }) it.lowercase() else it }
            return r.d1 + name + r.d2 + (r.row + 1)
        }
        val out = StringBuilder()
        val s = formula
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            val prev = if (i > 0) s[i - 1] else ' '
            val afterTimes = (prev == 'x' || prev == 'X') && i >= 2 && (s[i - 2].isDigit() || s[i - 2] == ')')
            val prevOk = !(prev.isLetterOrDigit() || prev == '_' || prev == '$') || afterTimes
            if ((ch.isLetter() || ch == '$') && prevOk) {
                val a = readRef(s, i)
                if (a != null) {
                    // Rentang "A1:B3" (spasi boleh di sekitar titik dua).
                    var j = a.end
                    while (j < s.length && s[j] == ' ') j++
                    var b: RefText? = null
                    var sep = ""
                    if (j < s.length && s[j] == ':') {
                        var k = j + 1
                        while (k < s.length && s[k] == ' ') k++
                        b = readRef(s, k)
                        if (b != null) sep = s.substring(a.end, k)
                    }
                    if (b == null) {
                        val x = moved(idx(a))
                        out.append(if (x == null) "#SEL" else build(a, x))
                        i = a.end
                        continue
                    }
                    val p = idx(a)
                    val q = idx(b)
                    val lo = minOf(p, q)
                    val hi = maxOf(p, q)
                    val nlo: Int
                    var nhi: Int
                    if (delta > 0) {
                        nlo = moved(lo)!!
                        nhi = moved(hi)!!
                        // Disisipkan tepat sesudah daftar yang dijumlahkan, sebelum sel jumlahnya: ikut masuk.
                        if (hi == at - 1 && own >= at) nhi = hi + delta
                    } else {
                        val keepLo = (lo..hi).firstOrNull { it < at || it > removedEnd }
                        if (keepLo == null) {
                            out.append("#SEL")
                            i = b.end
                            continue
                        }
                        val keepHi = (hi downTo lo).first { it < at || it > removedEnd }
                        nlo = moved(keepLo)!!
                        nhi = moved(keepHi)!!
                    }
                    val swap = p > q
                    out.append(build(a, if (swap) nhi else nlo)).append(sep).append(build(b, if (swap) nlo else nhi))
                    i = b.end
                    continue
                }
                // Nama fungsi atau kata lain: dilewati utuh.
                var j = i
                while (j < s.length && (s[j].isLetterOrDigit() || s[j] == '_' || s[j] == '$')) j++
                out.append(s, i, j)
                i = j
                continue
            }
            out.append(ch)
            i++
        }
        return out.toString()
    }
}
