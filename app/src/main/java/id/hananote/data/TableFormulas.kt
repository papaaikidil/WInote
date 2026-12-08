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
 * - Fungsi (nama Excel, sebagian juga nama Indonesia): lihat [FUNCTIONS] — jumlah dan statistik, bersyarat
 *   (SUMIF, COUNTIFS, ...), logika (IF, IFERROR, AND, ...), pencarian (VLOOKUP, XLOOKUP, INDEX, MATCH), angka,
 *   teks, dan tanggal. Kolom utuh "A:A" juga boleh.
 * - Hitungan: + - * / ^, juga x × untuk kali, : ÷ untuk bagi, dan % (10% = 0,1); pembanding = <> < <= > >=;
 *   & menggabung teks; "teks" dalam tanda kutip. Isi fungsi dipisah ";".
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
    const val ERR_VALUE = "#NILAI?"
    const val ERR_NA = "#TIDAK ADA"
    const val ERR_NAME = "#NAMA?"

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
    class Num(
        val v: Double, val pre: String = "", val suf: String = "", val pct: Boolean = false, val date: Boolean = false,
        /** Tampil tanpa titik ribuan (misalnya tahun). */
        val bare: Boolean = false,
    ) {
        val neutral: Boolean get() = pre.isEmpty() && suf.isEmpty() && !pct && !date
        val key: String get() = pre.trim().uppercase().replace(".", "") + "|" + suf.trim().lowercase() + "|" + pct + "|" + date
        fun with(v: Double) = Num(v, pre, suf, pct, date, bare)
        fun unitOf(o: Num) = Num(v, o.pre, o.suf, o.pct, o.date)
        fun plain() = Num(v)
    }

    private val CURRENCY = listOf("US$", "USD", "IDR", "Rp.", "Rp", "$", "€", "£", "¥")
    private val UNIT = Regex("[\\p{L}µ°][\\p{L}µ°²³/. ]{0,15}")

    /** Angka di isi sel ("Rp150.000", "50 kg", "2,5", "10%"), atau null bila bukan angka. */
    fun parseNumber(text: String): Num? {
        var s = text.trim()
        if (s.isEmpty()) return null
        if (s[0].isDigit() && (s.contains('/') || s.count { it == '-' } == 2)) parseDate(s)?.let { return Num(it.toDouble(), date = true) }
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
        if (n.date) return formatDate(n.v)
        if (n.bare && n.v == kotlin.math.floor(n.v) && abs(n.v) < 1e15) return n.v.toLong().toString()
        val body = formatPlain(if (n.pct) n.v * 100.0 else n.v)
        val neg = body.startsWith("-")
        return (if (neg) "-" else "") + n.pre + body.removePrefix("-") + if (n.pct) "%" else n.suf
    }

    // ---------------------------------------------------------------- nilai

    private sealed class V
    private class N(val n: Num) : V()
    /** Teks. */
    private class S(val s: String) : V()
    /** Benar/salah. */
    private class B(val b: Boolean) : V()
    private class E(val code: String) : V()
    /** Sel kosong. */
    private data object Z : V()

    /** Isian fungsi: satu nilai, rentang sel, atau daftar sel searah (ATAS/KIRI/...). */
    private sealed class Arg
    private class One(val v: V) : Arg()
    private class Area(val e: Engine, val r0: Int, val c0: Int, val r1: Int, val c1: Int) : Arg() {
        val h: Int get() = r1 - r0 + 1
        val w: Int get() = c1 - c0 + 1
    }
    private class Many(val vs: List<V>) : Arg()

    private class Fail(val code: String) : Exception(code, null, false, false)

    /** Tabel lain dalam satu catatan, untuk rumus seperti 'Stok'!B5 atau Hal2!A1:A9. */
    interface Book {
        /** Tabel bernama [name] (nama sheet/halaman, huruf besar/kecil sama saja), atau null. */
        fun table(name: String): BookTable?
    }

    class BookTable(val rows: Int, val cols: Int, val cells: List<String>, val span: (Int, Int) -> IntArray)

    /** Catatan yang sedang dibuka; null = rumus hanya bisa memakai sel di tabelnya sendiri. */
    @Volatile var book: Book? = null

    /** Naik setiap ada tabel di catatan yang berubah, supaya hasil rumus antarhalaman dihitung ulang. */
    @Volatile var bookVersion: Int = 0

    /** Mesin hitung tabel-tabel lain yang dipakai dalam satu kali hitung. */
    private class Ctx(val book: Book?) {
        private val engines = HashMap<String, Engine?>()
        fun engine(name: String): Engine? {
            val key = name.trim().lowercase()
            if (engines.containsKey(key)) return engines[key]
            val t = runCatching { book?.table(name.trim()) }.getOrNull()
            val e = t?.let { Engine(it.rows, it.cols, it.cells, it.span, this) }
            engines[key] = e
            return e
        }
    }

    const val TRUE_TEXT = "BENAR"
    const val FALSE_TEXT = "SALAH"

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
        val e = Engine(rows, cols, cells, span, Ctx(book))
        return List(rows * cols) { k ->
            if (!isFormula(cells[k])) cells[k] else when (val v = e.valueAt(k)) {
                is N -> format(v.n)
                is S -> v.s
                is B -> if (v.b) TRUE_TEXT else FALSE_TEXT
                is E -> if (rawOnSyntax && v.code == ERR_SYNTAX) cells[k] else v.code
                Z -> "0"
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

    private class Engine(val rows: Int, val cols: Int, val cells: List<String>, val span: (Int, Int) -> IntArray, val ctx: Ctx) {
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
                val v: V = if (raw.isBlank()) Z else parseNumber(raw)?.let { N(it) } ?: S(raw.trim())
                memo[k] = v
                return v
            }
            if (state[k] == 1) return E(ERR_CYCLE)
            state[k] = 1
            val v = try {
                val p = Parser(raw.trimStart().substring(1), this, k / cols, k % cols, k)
                p.parseAll()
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

        fun parseAll(): V {
            val v = compare()
            ws()
            if (i < src.length) throw Fail(ERR_SYNTAX)
            if (v is N && (v.n.v.isNaN() || v.n.v.isInfinite())) throw Fail(ERR_DIV0)
            return v
        }

        fun ws() {
            while (i < src.length && (src[i].isWhitespace() || src[i] == '$')) i++
        }

        fun peek(): Char {
            ws()
            return if (i < src.length) src[i] else '\u0000'
        }

        private fun take(op: String): Boolean {
            ws()
            if (!src.startsWith(op, i)) return false
            i += op.length
            return true
        }

        // ---- ungkapan: pembanding < gabung teks (&) < tambah/kurang < kali/bagi < pangkat < persen

        fun compare(): V {
            val a = concat()
            val op = when {
                take("<>") || take("≠") || take("!=") -> "<>"
                take("<=") || take("≤") -> "<="
                take(">=") || take("≥") -> ">="
                take("=") -> "="
                take("<") -> "<"
                take(">") -> ">"
                else -> return a
            }
            val b = concat()
            val c = order(a, b)
            return B(
                when (op) {
                    "=" -> c == 0
                    "<>" -> c != 0
                    "<" -> c < 0
                    "<=" -> c <= 0
                    ">" -> c > 0
                    else -> c >= 0
                },
            )
        }

        fun concat(): V {
            var a = additive()
            while (peek() == '&') {
                i++
                a = S(text(a) + text(additive()))
            }
            return a
        }

        fun additive(): V {
            var a = term()
            while (true) {
                when (peek()) {
                    '+' -> { i++; a = N(add(num(a), num(term()), 1.0)) }
                    '-', '−' -> { i++; a = N(add(num(a), num(term()), -1.0)) }
                    else -> return a
                }
            }
        }

        fun term(): V {
            var a = unary()
            while (true) {
                when (peek()) {
                    '*', 'x', 'X', '×', '·' -> { i++; a = N(mul(num(a), num(unary()))) }
                    '/', ':', '÷' -> { i++; a = N(div(num(a), num(unary()))) }
                    else -> return a
                }
            }
        }

        fun unary(): V = when (peek()) {
            '-', '−' -> { i++; num(unary()).let { N(it.with(-it.v)) } }
            '+' -> { i++; unary() }
            else -> power()
        }

        fun power(): V {
            val a = postfix()
            if (peek() == '^') {
                i++
                val b = unary()
                return N(Num(num(a).v.pow(num(b).v)))
            }
            return a
        }

        fun postfix(): V {
            var a = primary()
            while (peek() == '%') {
                i++
                val n = num(a)
                a = N(if (n.neutral) Num(n.v / 100.0, pct = true) else n.with(n.v / 100.0))
            }
            return a
        }

        fun primary(): V {
            val ch = peek()
            when {
                ch == '(' -> {
                    i++
                    val v = compare()
                    expect(')')
                    return v
                }
                ch == '"' || ch == '“' || ch == '”' -> return S(string())
                ch.isDigit() || ch == '.' || ch == ',' -> return N(number())
                ch == '#' -> throw Fail(ERR_REF)
                ch == '\'' || ch.isLetter() || ch == '_' -> {
                    val save = i
                    sheet()?.let { ext ->
                        val (r, c) = ref() ?: throw Fail(ERR_REF)
                        if (r !in 0 until ext.rows || c !in 0 until ext.cols) throw Fail(ERR_REF)
                        val v = ext.valueAt(ext.anchor(r, c))
                        if (v is E) throw Fail(v.code)
                        return v
                    }
                    i = save
                    ref()?.let { (r, c) -> return cellScalar(r, c) }
                    i = save
                    val name = name()
                    if (peek() != '(') {
                        return when (name) {
                            "TRUE", "BENAR" -> B(true)
                            "FALSE", "SALAH" -> B(false)
                            else -> throw Fail(ERR_SYNTAX)
                        }
                    }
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

        fun string(): String {
            ws()
            i++ // tanda kutip pembuka
            val sb = StringBuilder()
            while (i < src.length) {
                val ch = src[i]
                if (ch == '"' || ch == '”' || ch == '“') {
                    if (ch == '"' && i + 1 < src.length && src[i + 1] == '"') { sb.append('"'); i += 2; continue }
                    i++
                    return sb.toString()
                }
                sb.append(ch)
                i++
            }
            throw Fail(ERR_SYNTAX)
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

        /**
         * Awalan tabel lain: Nama! atau 'Nama dengan spasi'! → mesin hitung tabel itu (galat #SEL? bila tidak ada);
         * null tanpa memajukan posisi bila tidak ada awalan.
         */
        fun sheet(): Engine? {
            ws()
            val end = sheetPrefixEnd(src, i) ?: return null
            val name = sheetName(src.substring(i, end - 1))
            i = end
            return eng.ctx.engine(name) ?: throw Fail(ERR_REF)
        }

        /** Kolom utuh "A:A" atau "B:D" (semua baris tabel), atau null tanpa memajukan posisi. */
        fun colRange(e: Engine = eng): Area? {
            ws()
            var j = i
            fun letters(): String? {
                if (j < src.length && src[j] == '$') j++
                val s = j
                while (j < src.length && src[j].isLetter() && src[j].code < 128) j++
                return src.substring(s, j).takeIf { it.isNotEmpty() && it.length <= 3 }
            }
            val a = letters() ?: return null
            if (j >= src.length || src[j] != ':') return null
            j++
            val b = letters() ?: return null
            if (j < src.length && (src[j].isLetterOrDigit() || src[j] == '(')) return null
            val ca = colIndex(a)
            val cb = colIndex(b)
            if (maxOf(ca, cb) >= e.cols) throw Fail(ERR_REF)
            i = j
            return Area(e, 0, minOf(ca, cb), e.rows - 1, maxOf(ca, cb))
        }

        fun name(): String {
            ws()
            val s = i
            while (i < src.length && (src[i].isLetterOrDigit() && (i > s || src[i].isLetter()) || src[i] == '_' ||
                    ((src[i] == '-' || src[i] == '.') && i + 1 < src.length && src[i + 1].isLetter() && i > s))) i++
            return canonical(src.substring(s, i))
        }

        fun cellValue(r: Int, c: Int): V {
            if (r !in 0 until eng.rows || c !in 0 until eng.cols) throw Fail(ERR_REF)
            val k = eng.anchor(r, c)
            if (k == self) throw Fail(ERR_CYCLE)
            return eng.valueAt(k)
        }

        fun cellScalar(r: Int, c: Int): V {
            val v = cellValue(r, c)
            if (v is E) throw Fail(v.code)
            return v
        }

        // ---- isian fungsi

        /** Satu isian fungsi: arah, rentang, kolom utuh, atau ungkapan biasa (galatnya disimpan, tidak dilempar). */
        fun arg(): Arg {
            ws()
            val save = i
            if (peek().let { it == '\'' || it.isLetter() || it == '_' }) {
                val ext = try {
                    sheet()
                } catch (f: Fail) {
                    skipArg()
                    return One(E(f.code))
                }
                if (ext != null) {
                    val afterSheet = i
                    colRange(ext)?.let { return it }
                    i = afterSheet
                    val a = ref()
                    if (a != null && peek() == ':') {
                        i++
                        val b = ref()
                        if (b != null && peek().let { it == ')' || it == ';' || it == ',' }) return area(a, b, ext)
                    }
                }
                i = save
            }
            if (peek().isLetter() || peek() == '$') {
                val n = name()
                val dir = when (n) {
                    "ABOVE", "ATAS" -> 0
                    "BELOW", "BAWAH" -> 1
                    "LEFT", "KIRI" -> 2
                    "RIGHT", "KANAN" -> 3
                    else -> -1
                }
                if (dir >= 0 && peek().let { it == ')' || it == ';' || it == ',' }) return Many(direction(dir))
                i = save
                colRange()?.let { return it }
                i = save
                val a = ref()
                if (a != null && peek() == ':') {
                    i++
                    val b = ref()
                    if (b != null) {
                        if (peek().let { it != ')' && it != ';' && it != ',' }) throw Fail(ERR_SYNTAX)
                        return area(a, b)
                    }
                }
                i = save
            }
            return One(
                try {
                    compare()
                } catch (f: Fail) {
                    // Lewati sisa isian ini supaya fungsi seperti IFERROR tetap bisa memakai galatnya.
                    skipArg()
                    E(f.code)
                },
            )
        }

        private fun skipArg() {
            var depth = 0
            var quote = false
            while (i < src.length) {
                val ch = src[i]
                if (quote) { if (ch == '"') quote = false; i++; continue }
                when (ch) {
                    '"' -> quote = true
                    '(' -> depth++
                    ')' -> { if (depth == 0) return; depth-- }
                    ';', ',' -> if (depth == 0) {
                        // Koma di antara dua angka bagian dari angka (cara Indonesia).
                        val numComma = ch == ',' && i > 0 && src[i - 1].isDigit() && i + 1 < src.length && src[i + 1].isDigit()
                        if (!numComma) return
                    }
                }
                i++
            }
        }

        fun area(a: Pair<Int, Int>, b: Pair<Int, Int>, e: Engine = eng): Area {
            val r0 = minOf(a.first, b.first)
            val r1 = maxOf(a.first, b.first)
            val c0 = minOf(a.second, b.second)
            val c1 = maxOf(a.second, b.second)
            if (r0 < 0 || c0 < 0 || r1 >= e.rows || c1 >= e.cols) throw Fail(ERR_REF)
            return Area(e, r0, c0, r1, c1)
        }

        fun direction(dir: Int): List<V> {
            val sp = eng.span(row, col)
            val seen = HashSet<Int>()
            val out = ArrayList<V>()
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
            return out
        }

        /** Semua nilai isian (rentang: tiap sel sekali, sel gabungan sekali, sel rumus ini sendiri dilewati). */
        fun values(a: Arg): List<V> = when (a) {
            is One -> listOf(a.v)
            is Many -> a.vs
            is Area -> {
                val e = a.e
                val seen = HashSet<Int>()
                val out = ArrayList<V>()
                for (r in a.r0..a.r1) for (c in a.c0..a.c1) {
                    val k = e.anchor(r, c)
                    if ((e === eng && k == self) || !seen.add(k)) continue
                    out.add(e.valueAt(k))
                }
                out
            }
        }

        /** Nilai sel ke-[dr],[dc] di dalam rentang menurut letaknya (sel tertutup gabungan = kosong). */
        fun at(a: Area, dr: Int, dc: Int): V {
            val e = a.e
            val r = a.r0 + dr
            val c = a.c0 + dc
            val k = r * e.cols + c
            if ((e === eng && k == self) || e.anchor(r, c) != k) return Z
            return e.valueAt(k)
        }

        /** Nilai-nilai menurut letak, baris demi baris (untuk fungsi bersyarat dan pencarian). */
        fun grid(a: Arg): List<V> = when (a) {
            is Area -> List(a.h * a.w) { at(a, it / a.w, it % a.w) }
            else -> values(a)
        }

        fun scalar(a: Arg): V = when (a) {
            is One -> a.v
            is Area -> if (a.h == 1 && a.w == 1) at(a, 0, 0) else throw Fail(ERR_VALUE)
            is Many -> a.vs.singleOrNull() ?: throw Fail(ERR_VALUE)
        }

        fun sv(a: Arg): V = scalar(a).also { if (it is E) throw Fail(it.code) }
        fun n(a: Arg): Num = num(sv(a))
        fun t(a: Arg): String = text(sv(a))
        fun bool(a: Arg): Boolean = truth(sv(a))
        fun int(a: Arg): Int = n(a).v.let { if (it.isNaN()) throw Fail(ERR_VALUE) else kotlin.math.floor(it + 1e-9).toInt() }

        /** Angka dari isian (rentang: hanya sel berangka; isian langsung: angka, benar/salah, atau teks berangka). */
        fun nums(args: List<Arg>): List<Num> {
            val out = ArrayList<Num>()
            for (a in args) {
                for (v in values(a)) {
                    when (v) {
                        is E -> throw Fail(v.code)
                        is N -> out.add(v.n)
                        is B -> if (a is One) out.add(Num(if (v.b) 1.0 else 0.0))
                        is S -> if (a is One) parseNumber(v.s)?.let { out.add(it) }
                        Z -> {}
                    }
                }
            }
            return out
        }

        fun call(name: String): V {
            val args = ArrayList<Arg>()
            if (peek() != ')') {
                while (true) {
                    args.add(arg())
                    when (peek()) {
                        ';', ',' -> i++
                        ')' -> break
                        else -> throw Fail(ERR_SYNTAX)
                    }
                }
            }
            expect(')')
            return fn(name, args)
        }

        fun need(a: List<Arg>, lo: Int, hi: Int = lo) {
            if (a.size < lo || a.size > hi) throw Fail(ERR_SYNTAX)
        }

        @Suppress("CyclomaticComplexMethod")
        fun fn(name: String, a: List<Arg>): V = when (name) {
            // ---- jumlah dan statistik
            "SUM" -> nums(a).let { ns -> N(ns.fold(Num(0.0)) { x, y -> add(x, y, 1.0) }.let { same(ns, it.v) }) }
            "AVERAGE" -> nums(a).let { ns -> if (ns.isEmpty()) throw Fail(ERR_DIV0) else N(same(ns, ns.sumOf { it.v } / ns.size)) }
            "MIN" -> nums(a).let { ns -> N(if (ns.isEmpty()) Num(0.0) else same(ns, ns.minOf { it.v })) }
            "MAX" -> nums(a).let { ns -> N(if (ns.isEmpty()) Num(0.0) else same(ns, ns.maxOf { it.v })) }
            "COUNT" -> N(Num(a.sumOf { x -> values(x).count { it is N || (x is One && it is S && parseNumber(it.s) != null) } }.toDouble()))
            "COUNTA" -> N(Num(a.sumOf { x -> values(x).count { it !is Z && !(it is S && it.s.isEmpty()) } }.toDouble()))
            "COUNTBLANK" -> N(Num(a.sumOf { x -> grid(x).count { it is Z || (it is S && it.s.isEmpty()) } }.toDouble()))
            "PRODUCT" -> nums(a).let { ns -> N(if (ns.isEmpty()) Num(0.0) else ns.drop(1).fold(ns[0]) { x, y -> mul(x, y) }) }
            "MEDIAN" -> nums(a).let { ns ->
                if (ns.isEmpty()) throw Fail(ERR_VALUE)
                val s = ns.map { it.v }.sorted()
                val m = if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2.0
                N(same(ns, m))
            }
            "SUMPRODUCT" -> {
                if (a.isEmpty()) throw Fail(ERR_SYNTAX)
                val gs = a.map { grid(it) }
                if (gs.any { it.size != gs[0].size }) throw Fail(ERR_VALUE)
                var total = 0.0
                for (k in gs[0].indices) {
                    var p = 1.0
                    for (g in gs) p *= (g[k] as? N)?.n?.v ?: 0.0
                    total += p
                }
                N(Num(total))
            }
            // ---- bersyarat
            "SUMIF", "AVERAGEIF" -> {
                need(a, 2, 3)
                val test = grid(a[0])
                val pick = if (a.size == 3) grid(a[2]) else test
                val ok = criterion(sv(a[1]))
                val ns = test.indices.filter { ok(test[it]) }.mapNotNull { (pick.getOrNull(it) as? N)?.n }
                if (name == "SUMIF") N(ns.fold(Num(0.0)) { x, y -> add(x, y, 1.0) }.let { same(ns, it.v) })
                else if (ns.isEmpty()) throw Fail(ERR_DIV0) else N(same(ns, ns.sumOf { it.v } / ns.size))
            }
            "COUNTIF" -> {
                need(a, 2)
                val ok = criterion(sv(a[1]))
                N(Num(grid(a[0]).count { ok(it) }.toDouble()))
            }
            "SUMIFS", "AVERAGEIFS", "MAXIFS", "MINIFS", "COUNTIFS" -> {
                val first = if (name == "COUNTIFS") 0 else 1
                if (a.size < first + 2 || (a.size - first) % 2 != 0) throw Fail(ERR_SYNTAX)
                val target = if (first == 1) grid(a[0]) else grid(a[0])
                val pass = BooleanArray(target.size) { true }
                var k = first
                while (k < a.size) {
                    val g = grid(a[k])
                    if (g.size != target.size) throw Fail(ERR_VALUE)
                    val ok = criterion(sv(a[k + 1]))
                    for (x in g.indices) if (!ok(g[x])) pass[x] = false
                    k += 2
                }
                if (name == "COUNTIFS") N(Num(pass.count { it }.toDouble())) else {
                    val ns = target.indices.filter { pass[it] }.mapNotNull { (target[it] as? N)?.n }
                    when (name) {
                        "SUMIFS" -> N(ns.fold(Num(0.0)) { x, y -> add(x, y, 1.0) }.let { same(ns, it.v) })
                        "AVERAGEIFS" -> if (ns.isEmpty()) throw Fail(ERR_DIV0) else N(same(ns, ns.sumOf { it.v } / ns.size))
                        "MAXIFS" -> N(if (ns.isEmpty()) Num(0.0) else same(ns, ns.maxOf { it.v }))
                        else -> N(if (ns.isEmpty()) Num(0.0) else same(ns, ns.minOf { it.v }))
                    }
                }
            }
            // ---- logika
            "IF" -> {
                need(a, 2, 3)
                if (bool(a[0])) scalar(a[1]) else if (a.size == 3) scalar(a[2]) else B(false)
            }
            "IFS" -> {
                if (a.isEmpty() || a.size % 2 != 0) throw Fail(ERR_SYNTAX)
                var res: V? = null
                var k = 0
                while (k < a.size) {
                    if (bool(a[k])) { res = scalar(a[k + 1]); break }
                    k += 2
                }
                res ?: throw Fail(ERR_NA)
            }
            "IFERROR" -> { need(a, 2); val v = scalar(a[0]); if (v is E) scalar(a[1]) else v }
            "IFNA" -> { need(a, 2); val v = scalar(a[0]); if (v is E && v.code == ERR_NA) scalar(a[1]) else v }
            "ISERROR" -> { need(a, 1); B(scalar(a[0]) is E) }
            "ISBLANK" -> { need(a, 1); val v = scalar(a[0]); B(v is Z) }
            "ISNUMBER" -> { need(a, 1); B(scalar(a[0]) is N) }
            "ISTEXT" -> { need(a, 1); B(scalar(a[0]) is S) }
            "AND", "OR" -> {
                if (a.isEmpty()) throw Fail(ERR_SYNTAX)
                val bs = ArrayList<Boolean>()
                for (x in a) for (v in values(x)) when (v) {
                    is E -> throw Fail(v.code)
                    is B -> bs.add(v.b)
                    is N -> bs.add(v.n.v != 0.0)
                    is S -> if (x is One) bs.add(truth(v))
                    Z -> {}
                }
                if (bs.isEmpty()) throw Fail(ERR_VALUE)
                B(if (name == "AND") bs.all { it } else bs.any { it })
            }
            "NOT" -> { need(a, 1); B(!bool(a[0])) }
            "TRUE" -> B(true)
            "FALSE" -> B(false)
            // ---- pencarian
            "VLOOKUP", "HLOOKUP" -> {
                need(a, 3, 4)
                val area = a[1] as? Area ?: throw Fail(ERR_VALUE)
                val key = sv(a[0])
                val idx = int(a[2]) - 1
                val approx = a.size < 4 || bool(a[3])
                val vertical = name == "VLOOKUP"
                val len = if (vertical) area.h else area.w
                if (idx < 0 || idx >= (if (vertical) area.w else area.h)) throw Fail(ERR_REF)
                fun keyAt(p: Int) = if (vertical) at(area, p, 0) else at(area, 0, p)
                val hit = find(len, ::keyAt, key, if (approx) 1 else 0)
                if (hit < 0) throw Fail(ERR_NA)
                (if (vertical) at(area, hit, idx) else at(area, idx, hit)).also { if (it is E) throw Fail(it.code) }
            }
            "XLOOKUP" -> {
                need(a, 3, 5)
                val look = a[1] as? Area ?: throw Fail(ERR_VALUE)
                val back = a[2] as? Area ?: throw Fail(ERR_VALUE)
                val key = sv(a[0])
                val mode = if (a.size >= 5) int(a[4]) else 0
                val vertical = look.w == 1
                val len = if (vertical) look.h else look.w
                fun keyAt(p: Int) = if (vertical) at(look, p, 0) else at(look, 0, p)
                val hit = when (mode) {
                    -1 -> find(len, ::keyAt, key, 1)
                    1 -> find(len, ::keyAt, key, -1)
                    else -> find(len, ::keyAt, key, 0)
                }
                if (hit < 0) {
                    if (a.size >= 4) scalar(a[3]) else throw Fail(ERR_NA)
                } else if (vertical) {
                    if (hit >= back.h) throw Fail(ERR_REF)
                    at(back, hit, 0)
                } else {
                    if (hit >= back.w) throw Fail(ERR_REF)
                    at(back, 0, hit)
                }
            }
            "INDEX" -> {
                need(a, 2, 3)
                val area = a[0] as? Area ?: throw Fail(ERR_VALUE)
                var r = int(a[1]) - 1
                var c = if (a.size == 3) int(a[2]) - 1 else 0
                if (a.size == 2 && area.h == 1) { c = r; r = 0 }
                if (r < 0 || c < 0 || r >= area.h || c >= area.w) throw Fail(ERR_REF)
                at(area, r, c).also { if (it is E) throw Fail(it.code) }
            }
            "MATCH" -> {
                need(a, 2, 3)
                val area = a[1] as? Area ?: throw Fail(ERR_VALUE)
                val type = if (a.size == 3) int(a[2]) else 1
                val vertical = area.w == 1
                val len = if (vertical) area.h else area.w
                fun keyAt(p: Int) = if (vertical) at(area, p, 0) else at(area, 0, p)
                val hit = find(len, ::keyAt, sv(a[0]), type.coerceIn(-1, 1))
                if (hit < 0) throw Fail(ERR_NA)
                N(Num(hit + 1.0))
            }
            "CHOOSE" -> {
                if (a.size < 2) throw Fail(ERR_SYNTAX)
                val k = int(a[0])
                if (k < 1 || k >= a.size) throw Fail(ERR_VALUE)
                scalar(a[k])
            }
            // ---- angka
            "ROUND", "ROUNDUP", "ROUNDDOWN" -> {
                need(a, 1, 2)
                val x = n(a[0])
                val digits = if (a.size == 2) int(a[1]) else 0
                val mode = when (name) {
                    "ROUNDUP" -> RoundingMode.UP
                    "ROUNDDOWN" -> RoundingMode.DOWN
                    else -> RoundingMode.HALF_UP
                }
                N(x.with(BigDecimal.valueOf(x.v).setScale(digits, mode).toDouble()))
            }
            "INT" -> { need(a, 1); val x = n(a[0]); N(x.with(kotlin.math.floor(x.v))) }
            "TRUNC" -> {
                need(a, 1, 2)
                val x = n(a[0])
                val digits = if (a.size == 2) int(a[1]) else 0
                N(x.with(BigDecimal.valueOf(x.v).setScale(digits, RoundingMode.DOWN).toDouble()))
            }
            "MOD" -> {
                need(a, 2)
                val x = n(a[0])
                val y = n(a[1]).v
                if (y == 0.0) throw Fail(ERR_DIV0)
                N(x.with(x.v - y * kotlin.math.floor(x.v / y)))
            }
            "ABS" -> { need(a, 1); val x = n(a[0]); N(x.with(abs(x.v))) }
            "POWER" -> { need(a, 2); N(Num(n(a[0]).v.pow(n(a[1]).v))) }
            "SQRT" -> { need(a, 1); val x = n(a[0]).v; if (x < 0) throw Fail(ERR_VALUE) else N(Num(kotlin.math.sqrt(x))) }
            "CEILING", "FLOOR" -> {
                need(a, 1, 2)
                val x = n(a[0])
                val s = if (a.size == 2) abs(n(a[1]).v) else 1.0
                if (s == 0.0) N(x.with(0.0)) else {
                    val q = x.v / s
                    N(x.with((if (name == "CEILING") kotlin.math.ceil(q - 1e-12) else kotlin.math.floor(q + 1e-12)) * s))
                }
            }
            // ---- teks
            "CONCAT", "CONCATENATE" -> S(a.joinToString("") { x -> values(x).joinToString("") { text(it) } })
            "TEXTJOIN" -> {
                if (a.size < 3) throw Fail(ERR_SYNTAX)
                val sep = t(a[0])
                val skip = bool(a[1])
                S(a.drop(2).flatMap { x -> values(x).map { text(it) } }.filter { !skip || it.isNotEmpty() }.joinToString(sep))
            }
            "LEFT", "RIGHT" -> {
                need(a, 1, 2)
                val s = t(a[0])
                val k = (if (a.size == 2) int(a[1]) else 1).coerceAtLeast(0).coerceAtMost(s.length)
                S(if (name == "LEFT") s.take(k) else s.takeLast(k))
            }
            "MID" -> {
                need(a, 3)
                val s = t(a[0])
                val from = (int(a[1]) - 1).coerceAtLeast(0)
                val k = int(a[2]).coerceAtLeast(0)
                S(if (from >= s.length) "" else s.substring(from, minOf(s.length, from + k)))
            }
            "LEN" -> { need(a, 1); N(Num(t(a[0]).length.toDouble())) }
            "UPPER" -> { need(a, 1); S(t(a[0]).uppercase()) }
            "LOWER" -> { need(a, 1); S(t(a[0]).lowercase()) }
            "PROPER" -> { need(a, 1); S(t(a[0]).lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }) }
            "TRIM" -> { need(a, 1); S(t(a[0]).trim().replace(Regex(" +"), " ")) }
            "SUBSTITUTE" -> { need(a, 3, 4); S(t(a[0]).replace(t(a[1]), t(a[2]))) }
            "REPT" -> { need(a, 2); S(t(a[0]).repeat(int(a[1]).coerceIn(0, 1000))) }
            "VALUE" -> { need(a, 1); val v = sv(a[0]); if (v is N) v else N(parseNumber(text(v)) ?: throw Fail(ERR_VALUE)) }
            "TEXT" -> { need(a, 2); S(textFormat(n(a[0]), t(a[1]))) }
            // ---- tanggal
            "TODAY", "NOW" -> N(Num(serial(java.time.LocalDate.now()).toDouble(), date = true))
            "DATE" -> {
                need(a, 3)
                val d = java.time.LocalDate.of(int(a[0]), 1, 1).plusMonths(int(a[1]) - 1L).plusDays(int(a[2]) - 1L)
                N(Num(serial(d).toDouble(), date = true))
            }
            "YEAR" -> { need(a, 1); N(Num(dateOf(n(a[0])).year.toDouble(), bare = true)) }
            "MONTH" -> { need(a, 1); N(Num(dateOf(n(a[0])).monthValue.toDouble())) }
            "DAY" -> { need(a, 1); N(Num(dateOf(n(a[0])).dayOfMonth.toDouble())) }
            "WEEKDAY" -> { need(a, 1, 2); N(Num((dateOf(n(a[0])).dayOfWeek.value % 7 + 1).toDouble())) }
            "DAYS" -> { need(a, 2); N(Num(kotlin.math.floor(n(a[0]).v) - kotlin.math.floor(n(a[1]).v))) }
            "DATEDIF" -> {
                need(a, 3)
                val d0 = dateOf(n(a[0]))
                val d1 = dateOf(n(a[1]))
                if (d1.isBefore(d0)) throw Fail(ERR_VALUE)
                val p = java.time.Period.between(d0, d1)
                N(
                    Num(
                        when (t(a[2]).uppercase()) {
                            "Y" -> p.years.toDouble()
                            "M" -> p.toTotalMonths().toDouble()
                            "YM" -> p.months.toDouble()
                            "MD" -> p.days.toDouble()
                            else -> java.time.temporal.ChronoUnit.DAYS.between(d0, d1).toDouble()
                        },
                    ),
                )
            }
            "EDATE", "EOMONTH" -> {
                need(a, 2)
                val d = dateOf(n(a[0])).plusMonths(int(a[1]).toLong())
                val out = if (name == "EOMONTH") d.withDayOfMonth(d.lengthOfMonth()) else d
                N(Num(serial(out).toDouble(), date = true))
            }
            "NETWORKDAYS" -> {
                need(a, 2)
                var d0 = dateOf(n(a[0]))
                var d1 = dateOf(n(a[1]))
                val sign = if (d1.isBefore(d0)) { val tmp = d0; d0 = d1; d1 = tmp; -1 } else 1
                var count = 0
                var d = d0
                var guard = 0
                while (!d.isAfter(d1) && guard++ < 40000) {
                    if (d.dayOfWeek.value <= 5) count++
                    d = d.plusDays(1)
                }
                N(Num((sign * count).toDouble()))
            }
            else -> throw Fail(ERR_NAME)
        }

        /**
         * Letak [key] di daftar sepanjang [len]: [type] 0 = sama persis (huruf besar/kecil sama saja, * dan ? boleh),
         * 1 = terbesar yang ≤ key (daftar urut naik), -1 = terkecil yang ≥ key. -1 bila tidak ada.
         */
        fun find(len: Int, item: (Int) -> V, key: V, type: Int): Int {
            if (type == 0) {
                val ok = criterion(if (key is S) S("=" + key.s) else key)
                for (p in 0 until len) if (ok(item(p))) return p
                return -1
            }
            var best = -1
            for (p in 0 until len) {
                val v = item(p)
                if (v is Z || v is E) continue
                if ((v is N) != (key is N)) continue
                val c = order(v, key)
                if (type == 1) {
                    if (c <= 0) best = p else if (best >= 0) break
                } else if (c >= 0) {
                    if (best < 0 || order(v, item(best)) < 0) best = p
                }
            }
            return best
        }

        /** Syarat ala Excel: 5, ">100", "<>Lunas", "Ja*", "" (kosong). */
        fun criterion(c: V): (V) -> Boolean {
            if (c is N) return { v -> v is N && abs(v.n.v - c.n.v) < 1e-9 || v is S && parseNumber(v.s)?.let { abs(it.v - c.n.v) < 1e-9 } == true }
            if (c is B) return { v -> v is B && v.b == c.b }
            if (c is Z) return { v -> v is Z || (v is S && v.s.isEmpty()) }
            val s = text(c)
            val op = listOf("<>", "<=", ">=", "=", "<", ">").firstOrNull { s.startsWith(it) } ?: ""
            val rest = s.substring(op.length)
            val num = parseNumber(rest)
            if (rest.isEmpty()) {
                return when (op) {
                    "<>" -> { v -> !(v is Z || (v is S && v.s.isEmpty())) }
                    else -> { v -> v is Z || (v is S && v.s.isEmpty()) }
                }
            }
            if (num != null && op != "") {
                return { v ->
                    val x = (v as? N)?.n?.v ?: (v as? S)?.let { parseNumber(it.s)?.v }
                    if (x == null) op == "<>" else when (op) {
                        "=" -> abs(x - num.v) < 1e-9
                        "<>" -> abs(x - num.v) >= 1e-9
                        "<" -> x < num.v
                        "<=" -> x <= num.v + 1e-9
                        ">" -> x > num.v
                        else -> x >= num.v - 1e-9
                    }
                }
            }
            if (num != null) return { v -> (v as? N)?.n?.v?.let { abs(it - num.v) < 1e-9 } ?: (v is S && v.s.equals(rest, ignoreCase = true)) }
            val wild = rest.contains('*') || rest.contains('?')
            val rx = if (wild) Regex(
                rest.map { ch -> when (ch) { '*' -> ".*"; '?' -> "."; else -> Regex.escape(ch.toString()) } }.joinToString(""),
                RegexOption.IGNORE_CASE,
            ) else null
            return { v ->
                val tv = if (v is E) null else text(v)
                when {
                    tv == null -> false
                    op == "" || op == "=" -> if (rx != null) rx.matches(tv) else tv.equals(rest, ignoreCase = true)
                    op == "<>" -> !(if (rx != null) rx.matches(tv) else tv.equals(rest, ignoreCase = true))
                    v is N -> false
                    else -> {
                        val cmp = tv.compareTo(rest, ignoreCase = true)
                        when (op) { "<" -> cmp < 0; "<=" -> cmp <= 0; ">" -> cmp > 0; else -> cmp >= 0 }
                    }
                }
            }
        }

        /** Urutan dua nilai: angka dengan angka, teks dengan teks (tanpa beda huruf besar/kecil); teks > angka. */
        fun order(a: V, b: V): Int {
            if (a is E) throw Fail(a.code)
            if (b is E) throw Fail(b.code)
            val x = if (a is Z) (if (b is S) S("") else N(Num(0.0))) else a
            val y = if (b is Z) (if (x is S) S("") else N(Num(0.0))) else b
            return when {
                x is S && y is S -> x.s.compareTo(y.s, ignoreCase = true).coerceIn(-1, 1)
                x is S -> 1
                y is S -> -1
                else -> {
                    val p = num(x).v
                    val q = num(y).v
                    if (abs(p - q) < 1e-9) 0 else if (p < q) -1 else 1
                }
            }
        }

        /** Hasil [v] dengan tampilan bersama angka-angka [nums] bila semuanya sejenis. */
        fun same(nums: List<Num>, v: Double): Num {
            val marked = nums.filter { !it.neutral }
            if (marked.isEmpty()) return Num(v)
            val k = marked[0].key
            return if (marked.all { it.key == k }) marked[0].with(v) else Num(v)
        }

        fun add(a: Num, b: Num, sign: Double): Num {
            // Tanggal - tanggal = banyak hari; tanggal + angka = tanggal.
            if (a.date && b.date) return Num(a.v + sign * b.v)
            return same(listOf(a, b), a.v + sign * b.v)
        }

        fun mul(a: Num, b: Num): Num {
            val v = a.v * b.v
            return when {
                a.date || b.date -> Num(v)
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
                a.date || b.date -> Num(v)
                b.neutral || b.pct -> a.with(v)
                a.key == b.key -> Num(v)
                a.pre.isNotEmpty() && b.pre.isEmpty() -> Num(v, pre = a.pre)
                else -> Num(v)
            }
        }
    }

    /** Angka dari nilai apa pun; teks yang bukan angka dan sel kosong = 0, benar/salah = 1/0. */
    private fun num(v: V): Num = when (v) {
        is N -> v.n
        is B -> Num(if (v.b) 1.0 else 0.0)
        is S -> parseNumber(v.s) ?: Num(0.0)
        is E -> throw Fail(v.code)
        Z -> Num(0.0)
    }

    private fun text(v: V): String = when (v) {
        is N -> format(v.n)
        is S -> v.s
        is B -> if (v.b) TRUE_TEXT else FALSE_TEXT
        is E -> throw Fail(v.code)
        Z -> ""
    }

    private fun truth(v: V): Boolean = when (v) {
        is B -> v.b
        is N -> v.n.v != 0.0
        is S -> when (v.s.trim().uppercase()) {
            "TRUE", "BENAR", "YA" -> true
            "FALSE", "SALAH", "TIDAK", "" -> false
            else -> throw Fail(ERR_VALUE)
        }
        is E -> throw Fail(v.code)
        Z -> false
    }

    // ---------------------------------------------------------------- tanggal

    private val EPOCH: java.time.LocalDate = java.time.LocalDate.of(1899, 12, 30)

    /** Nomor hari ala Excel (1 = 1 Januari 1900). */
    fun serial(d: java.time.LocalDate): Long = java.time.temporal.ChronoUnit.DAYS.between(EPOCH, d)

    fun dateOfSerial(v: Double): java.time.LocalDate = EPOCH.plusDays(kotlin.math.floor(v + 1e-9).toLong())

    private fun dateOf(n: Num): java.time.LocalDate {
        if (n.v.isNaN() || n.v < 0 || n.v > 2_958_465) throw Fail(ERR_VALUE)
        return dateOfSerial(n.v)
    }

    private val DMY = Regex("""(\d{1,2})[/\-](\d{1,2})[/\-](\d{4})""")
    private val YMD = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""")

    /** "7/12/2026", "07-12-2026", "2026-12-07" → nomor hari; null bila bukan tanggal. */
    fun parseDate(s: String): Long? {
        val t = s.trim()
        val (d, m, y) = DMY.matchEntire(t)?.destructured?.let { (d, m, y) -> Triple(d, m, y) }
            ?: YMD.matchEntire(t)?.destructured?.let { (y, m, d) -> Triple(d, m, y) }
            ?: return null
        return runCatching { serial(java.time.LocalDate.of(y.toInt(), m.toInt(), d.toInt())) }.getOrNull()
    }

    fun formatDate(v: Double): String {
        val d = dateOfSerial(v)
        return "%02d/%02d/%04d".format(d.dayOfMonth, d.monthValue, d.year)
    }

    private val MONTHS = listOf("Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember")
    private val DAYS = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")

    /** Fungsi TEXT: format angka ("0", "#.##0", "0,00", "0%", "Rp#.##0") atau tanggal ("dd/mm/yyyy", "d mmmm yyyy"). */
    fun textFormat(n: Num, fmt: String): String {
        val f = fmt.trim()
        val lower = f.lowercase()
        if (lower.contains('d') || lower.contains('y') || (lower.contains('m') && !lower.any { it == '0' || it == '#' })) {
            val d = dateOfSerial(n.v)
            val out = StringBuilder()
            var k = 0
            while (k < f.length) {
                val ch = f[k].lowercaseChar()
                var run = 1
                while (k + run < f.length && f[k + run].lowercaseChar() == ch) run++
                when (ch) {
                    'd' -> out.append(
                        when {
                            run >= 4 -> DAYS[d.dayOfWeek.value - 1]
                            run == 3 -> DAYS[d.dayOfWeek.value - 1].take(3)
                            run == 2 -> "%02d".format(d.dayOfMonth)
                            else -> d.dayOfMonth.toString()
                        },
                    )
                    'm' -> out.append(
                        when {
                            run >= 4 -> MONTHS[d.monthValue - 1]
                            run == 3 -> MONTHS[d.monthValue - 1].take(3)
                            run == 2 -> "%02d".format(d.monthValue)
                            else -> d.monthValue.toString()
                        },
                    )
                    'y' -> out.append(if (run <= 2) "%02d".format(d.year % 100) else d.year.toString())
                    else -> out.append(f, k, k + run)
                }
                k += run
            }
            return out.toString()
        }
        val first = f.indexOfFirst { it == '0' || it == '#' }
        if (first < 0) return f
        val last = f.indexOfLast { it == '0' || it == '#' || it == '.' || it == ',' }
        val pre = f.substring(0, first).replace("\"", "")
        val body = f.substring(first, last + 1)
        val suf = f.substring(last + 1).replace("\"", "")
        val pct = suf.contains('%')
        val dec: Char? = when {
            body.contains('.') && body.contains(',') -> if (body.lastIndexOf(',') > body.lastIndexOf('.')) ',' else '.'
            body.contains(',') -> if (body.substringAfterLast(',').length == 3 && body.startsWith("#")) null else ','
            body.contains('.') -> if (body.substringAfterLast('.').length == 3 && body.startsWith("#")) null else '.'
            else -> null
        }
        val decimals = if (dec == null) 0 else body.substringAfterLast(dec).count { it == '0' || it == '#' }
        val grouped = body.substring(0, if (dec == null) body.length else body.lastIndexOf(dec)).let { it.contains('.') || it.contains(',') }
        val v = if (pct) n.v * 100.0 else n.v
        return pre + fixed(v, decimals, grouped) + suf
    }

    /** Angka cara Indonesia dengan tepat [decimals] angka desimal, bertitik ribuan bila [grouped]. */
    fun fixed(v: Double, decimals: Int, grouped: Boolean): String {
        val bd = BigDecimal.valueOf(v).setScale(decimals.coerceIn(0, 10), RoundingMode.HALF_UP)
        val neg = bd.signum() < 0
        val text = bd.abs().toPlainString()
        val intPart = text.substringBefore('.')
        val frac = if ('.' in text) text.substringAfter('.') else ""
        val sb = StringBuilder()
        for ((k, ch) in intPart.withIndex()) {
            if (grouped && k > 0 && (intPart.length - k) % 3 == 0) sb.append('.')
            sb.append(ch)
        }
        return (if (neg) "-" else "") + sb + if (frac.isNotEmpty()) ",$frac" else ""
    }

    // ---------------------------------------------------------------- nama fungsi

    /** Nama lain (Indonesia, singkatan) → nama baku Excel. */
    private val ALIASES = mapOf(
        "JUMLAH" to "SUM", "TOTAL" to "SUM",
        "AVG" to "AVERAGE", "RATA" to "AVERAGE", "RATARATA" to "AVERAGE", "RERATA" to "AVERAGE",
        "MINIMUM" to "MIN", "TERKECIL" to "MIN",
        "MAKS" to "MAX", "MAKSIMUM" to "MAX", "TERBESAR" to "MAX",
        "HITUNG" to "COUNT", "BANYAK" to "COUNT", "HITUNGA" to "COUNTA", "HITUNGKOSONG" to "COUNTBLANK",
        "KALI" to "PRODUCT", "PERKALIAN" to "PRODUCT",
        "BULAT" to "ROUND", "BULATKAN" to "ROUND", "BULATKEATAS" to "ROUNDUP", "BULATKEBAWAH" to "ROUNDDOWN",
        "MUTLAK" to "ABS", "PANGKAT" to "POWER", "AKAR" to "SQRT", "SISA" to "MOD",
        "JIKA" to "IF", "JIKAERROR" to "IFERROR", "JIKAGALAT" to "IFERROR", "DAN" to "AND", "ATAU" to "OR",
        "TIDAK" to "NOT", "BUKAN" to "NOT",
        "JUMLAHJIKA" to "SUMIF", "HITUNGJIKA" to "COUNTIF", "RATARATAJIKA" to "AVERAGEIF",
        "JUMLAHJIKAS" to "SUMIFS", "HITUNGJIKAS" to "COUNTIFS",
        "GABUNG" to "CONCAT", "PANJANG" to "LEN", "HURUFBESAR" to "UPPER", "HURUFKECIL" to "LOWER", "NILAI" to "VALUE",
        "TEKS" to "TEXT", "HARIINI" to "TODAY", "SEKARANG" to "NOW", "TANGGAL" to "DATE", "TAHUN" to "YEAR",
        "BULAN" to "MONTH", "HARI" to "DAY", "PILIH" to "CHOOSE",
    )

    /** Fungsi yang bisa dihitung WInote (nama baku Excel). */
    val FUNCTIONS: Set<String> = setOf(
        "SUM", "AVERAGE", "MIN", "MAX", "COUNT", "COUNTA", "COUNTBLANK", "PRODUCT", "MEDIAN", "SUMPRODUCT",
        "SUMIF", "AVERAGEIF", "COUNTIF", "SUMIFS", "AVERAGEIFS", "MAXIFS", "MINIFS", "COUNTIFS",
        "IF", "IFS", "IFERROR", "IFNA", "ISERROR", "ISBLANK", "ISNUMBER", "ISTEXT", "AND", "OR", "NOT", "TRUE", "FALSE",
        "VLOOKUP", "HLOOKUP", "XLOOKUP", "INDEX", "MATCH", "CHOOSE",
        "ROUND", "ROUNDUP", "ROUNDDOWN", "INT", "TRUNC", "MOD", "ABS", "POWER", "SQRT", "CEILING", "FLOOR",
        "CONCAT", "CONCATENATE", "TEXTJOIN", "LEFT", "RIGHT", "MID", "LEN", "UPPER", "LOWER", "PROPER", "TRIM",
        "SUBSTITUTE", "REPT", "VALUE", "TEXT",
        "TODAY", "NOW", "DATE", "YEAR", "MONTH", "DAY", "WEEKDAY", "DAYS", "DATEDIF", "EDATE", "EOMONTH", "NETWORKDAYS",
    )

    /** Fungsi Excel yang di berkas .xlsx harus berawalan "_xlfn.". */
    val XLFN: Set<String> = setOf("XLOOKUP", "IFS", "IFNA", "CONCAT", "TEXTJOIN", "MAXIFS", "MINIFS", "DAYS")

    /** Nama fungsi dalam bentuk baku: huruf besar, tanpa titik/strip/garis bawah, nama Indonesia → nama Excel. */
    fun canonical(raw: String): String {
        val n = raw.uppercase().removePrefix("_XLFN.").removePrefix("_XLWS.").replace("-", "").replace(".", "").replace("_", "")
        return ALIASES[n] ?: n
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
            if (ch == '"') {
                val e = endOfString(s, i) ?: s.length
                out.append(s, i, e)
                i = e
                continue
            }
            val prev = if (i > 0) s[i - 1] else ' '
            val afterTimes = (prev == 'x' || prev == 'X') && i >= 2 && (s[i - 2].isDigit() || s[i - 2] == ')')
            val prevOk = !(prev.isLetterOrDigit() || prev == '_' || prev == '$') || afterTimes
            // Alamat di tabel lain ('Stok'!B5) tidak ikut bergeser.
            val pre = if (prevOk) sheetPrefixEnd(s, i) else null
            if (pre != null) {
                var j: Int = pre
                readRef(s, j)?.let { a ->
                    j = a.end
                    if (j < s.length && s[j] == ':') readRef(s, j + 1)?.let { b -> j = b.end }
                }
                out.append(s, i, j)
                i = j
                continue
            }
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

    // ---------------------------------------------------------------- tukar dengan Excel

    /**
     * Akhir awalan tabel lain ("Nama!" atau "'Nama spasi'!") yang dimulai di [s][[i]] (sesudah tanda seru),
     * atau null bila bukan awalan.
     */
    fun sheetPrefixEnd(s: String, i: Int): Int? {
        if (i >= s.length) return null
        if (s[i] == '\'') {
            var j = i + 1
            while (j < s.length) {
                if (s[j] == '\'') {
                    if (j + 1 < s.length && s[j + 1] == '\'') { j += 2; continue }
                    break
                }
                j++
            }
            if (j + 1 >= s.length || s[j + 1] != '!' || j == i + 1) return null
            return j + 2
        }
        if (!(s[i].isLetter() || s[i] == '_')) return null
        var j = i
        while (j < s.length && (s[j].isLetterOrDigit() || s[j] == '_' || s[j] == '.')) j++
        if (j >= s.length || s[j] != '!' || (j + 1 < s.length && s[j + 1] == '=')) return null
        return j + 1
    }

    /** Nama tabel dari awalan tanpa tanda seru: tanda kutip tunggal dibuang. */
    private fun sheetName(prefix: String): String =
        if (prefix.startsWith("'") && prefix.endsWith("'") && prefix.length >= 2) prefix.substring(1, prefix.length - 1).replace("''", "'")
        else prefix

    /** Awalan untuk merujuk tabel bernama [name]: Juli! atau 'Stok Gudang'!. */
    fun sheetRef(name: String): String =
        if (name.isNotEmpty() && (name[0].isLetter() || name[0] == '_') && name.all { it.isLetterOrDigit() || it == '_' || it == '.' } &&
            !Regex("""[A-Za-z]{1,3}\d+""").matches(name)) "$name!"
        else "'" + name.replace("'", "''") + "'!"

    /** Alamat dalam rumus, untuk diwarnai: posisi teks, nama tabel lain (null = tabel ini), dan sel/rentangnya. */
    class RefSpan(val start: Int, val end: Int, val sheet: String?, val r0: Int, val c0: Int, val r1: Int, val c1: Int)

    /** Semua alamat sel/rentang di [formula] (dengan atau tanpa awalan tabel lain); teks dalam kutip dilewati. */
    fun references(formula: String): List<RefSpan> {
        val out = ArrayList<RefSpan>()
        val s = formula
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch == '"' || ch == '“') {
                i = endOfString(s, i) ?: s.length
                continue
            }
            val prev = if (i > 0) s[i - 1] else ' '
            val afterTimes = (prev == 'x' || prev == 'X') && i >= 2 && (s[i - 2].isDigit() || s[i - 2] == ')')
            if (!(ch.isLetter() || ch == '$' || ch == '\'' || ch == '_') || ((prev.isLetterOrDigit() || prev == '_' || prev == '.') && !afterTimes)) {
                i++
                continue
            }
            val start = i
            var sheet: String? = null
            var j = i
            sheetPrefixEnd(s, i)?.let { e ->
                sheet = sheetName(s.substring(i, e - 1))
                j = e
            }
            val a = readRef(s, j)
            if (a != null) {
                var k = a.end
                var b: RefText? = null
                if (k < s.length && s[k] == ':') b = readRef(s, k + 1)
                if (b != null) k = b.end
                val bb = b ?: a
                out.add(RefSpan(start, k, sheet, minOf(a.row, bb.row), minOf(a.col, bb.col), maxOf(a.row, bb.row), maxOf(a.col, bb.col)))
                i = k
                continue
            }
            // Kolom utuh "A:C".
            val cm = Regex("""\$?([A-Za-z]{1,3}):\$?([A-Za-z]{1,3})(?![A-Za-z0-9(])""").find(s.substring(j))
            if (cm != null && cm.range.first == 0) {
                val ca = colIndex(cm.groupValues[1])
                val cb = colIndex(cm.groupValues[2])
                out.add(RefSpan(start, j + cm.range.last + 1, sheet, 0, minOf(ca, cb), Int.MAX_VALUE, maxOf(ca, cb)))
                i = j + cm.range.last + 1
                continue
            }
            while (j < s.length && (s[j].isLetterOrDigit() || s[j] == '_' || s[j] == '.' || s[j] == '$')) j++
            i = maxOf(j, i + 1)
        }
        return out
    }

    private val REF_RX = Regex("""\$?[A-Za-z]{1,3}\$?\d+""")
    private val COL_RX = Regex("""\$?[A-Za-z]{1,3}""")

    private fun plainDecimal(v: Double): String = BigDecimal.valueOf(v).stripTrailingZeros().toPlainString()

    /** Akhir teks bertanda kutip yang dimulai di [s][[i]] (sesudah kutip penutup), atau null. */
    private fun endOfString(s: String, i: Int): Int? {
        var j = i + 1
        while (j < s.length) {
            val ch = s[j]
            if (ch == '"' || ch == '”' || ch == '“') {
                if (ch == '"' && j + 1 < s.length && s[j + 1] == '"') { j += 2; continue }
                return j + 1
            }
            j++
        }
        return null
    }

    /**
     * Rumus dari berkas Excel ("SUM(A1:A3)*1.5", isian dipisah koma, titik desimal) → rumus WInote
     * ("=SUM(A1:A3)*1,5", isian dipisah ;). Null bila memakai hal yang tidak bisa dihitung WInote (sheet lain,
     * nama rentang, fungsi lain), supaya yang dipakai hasil terakhirnya saja.
     */
    fun fromExcel(formula: String, allowDirections: Boolean = false): String? {
        val s = formula.trim().removePrefix("=")
        if (s.isEmpty()) return null
        val out = StringBuilder("=")
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            when {
                ch == '"' -> {
                    val j = endOfString(s, i) ?: return null
                    out.append(s, i, j)
                    i = j
                }
                ch == '\'' -> {
                    val e = sheetPrefixEnd(s, i) ?: return null
                    out.append(s, i, e)
                    i = e
                }
                ch == '!' || ch == '[' || ch == '{' || ch == '#' || ch == ';' -> return null
                ch == ',' -> { out.append(';'); i++ }
                ch.isDigit() || (ch == '.' && i + 1 < s.length && s[i + 1].isDigit()) -> {
                    var j = i
                    while (j < s.length && (s[j].isDigit() || s[j] == '.')) j++
                    if (j + 1 < s.length && (s[j] == 'E' || s[j] == 'e') && (s[j + 1].isDigit() || s[j + 1] == '+' || s[j + 1] == '-')) {
                        j += 2
                        while (j < s.length && s[j].isDigit()) j++
                    }
                    if (j < s.length && s[j] == ':') return null
                    val v = s.substring(i, j).toDoubleOrNull() ?: return null
                    out.append(plainDecimal(v).replace('.', ','))
                    i = j
                }
                (ch.isLetter() || ch == '_') && sheetPrefixEnd(s, i) != null -> {
                    val e = sheetPrefixEnd(s, i)!!
                    out.append(s, i, e)
                    i = e
                }
                ch.isLetter() || ch == '_' || ch == '$' -> {
                    var j = i
                    while (j < s.length && (s[j].isLetterOrDigit() || s[j] == '_' || s[j] == '.' || s[j] == '$')) j++
                    val word = s.substring(i, j)
                    var k = j
                    while (k < s.length && s[k] == ' ') k++
                    when {
                        k < s.length && s[k] == '(' -> {
                            val name = canonical(word)
                            if (name !in FUNCTIONS) return null
                            out.append(name)
                        }
                        REF_RX.matches(word) -> out.append(word.uppercase())
                        word.uppercase() == "TRUE" || word.uppercase() == "FALSE" -> out.append(word.uppercase())
                        COL_RX.matches(word) && ((k < s.length && s[k] == ':') || (i > 0 && s[i - 1] == ':')) -> out.append(word.uppercase())
                        allowDirections && word.uppercase() in setOf("ABOVE", "BELOW", "LEFT", "RIGHT") -> out.append(word.uppercase())
                        else -> return null
                    }
                    i = j
                }
                else -> { out.append(ch); i++ }
            }
        }
        return out.toString()
    }

    /**
     * Rumus WInote di sel ([row], [col]) tabel [rows] × [cols] → rumus Excel tanpa "=" (isian dipisah koma, titik
     * desimal, nama Indonesia dan ATAS/KIRI/... diganti). Null bila tidak bisa ditulis sebagai rumus Excel.
     */
    fun toExcel(formula: String, row: Int, col: Int, rows: Int, cols: Int): String? = convertOut(formula, row, col, rows, cols, forWord = false)

    /** Fungsi yang dikenal rumus tabel Word (kolom isian { = … }). */
    private val WORD_FUNCTIONS = setOf(
        "ABS", "AND", "AVERAGE", "COUNT", "DEFINED", "FALSE", "IF", "INT", "MAX", "MIN", "MOD", "NOT", "OR", "PRODUCT",
        "ROUND", "SIGN", "SUM", "TRUE",
    )

    /**
     * Rumus WInote → rumus tabel Word tanpa "=" (mis. "SUM(ABOVE)", "B2*C2", "ROUND(A1,2)"). Null bila memakai hal
     * yang tidak dikenal Word (fungsi lain, teks, halaman lain); sel itu lalu diekspor sebagai hasilnya saja.
     */
    fun toWord(formula: String, row: Int, col: Int, rows: Int, cols: Int): String? = convertOut(formula, row, col, rows, cols, forWord = true)

    /**
     * Rumus tabel Word dari kolom isian (=SUM(ABOVE) \# "#,##0") → rumus WInote ("=SUM(ABOVE)"). Pemisah ; (Word
     * berbahasa Indonesia) juga dikenali. Null bila tidak bisa dihitung WInote.
     */
    fun fromWord(instr: String): String? {
        var s = instr.trim()
        val sw = s.indexOf('\\')
        if (sw >= 0) s = s.substring(0, sw).trim()
        if (!s.startsWith("=")) return null
        s = s.removePrefix("=").trim()
        if (s.isEmpty()) return null
        if (s.contains(';')) s = s.replace(',', '.').replace(';', ',')
        return fromExcel(s, allowDirections = true)
    }

    private fun convertOut(formula: String, row: Int, col: Int, rows: Int, cols: Int, forWord: Boolean): String? {
        val s = formula.trimStart().removePrefix("=")
        val out = StringBuilder()
        var i = 0
        var lastValue = false
        var lastRef = false
        fun dirRange(d: Int): String? = when (d) {
            0 -> if (row == 0) null else "${colName(col)}1:${colName(col)}$row"
            1 -> if (row >= rows - 1) null else "${colName(col)}${row + 2}:${colName(col)}$rows"
            2 -> if (col == 0) null else "A${row + 1}:${colName(col - 1)}${row + 1}"
            else -> if (col >= cols - 1) null else "${colName(col + 1)}${row + 1}:${colName(cols - 1)}${row + 1}"
        }
        while (i < s.length) {
            val ch = s[i]
            val wasRef = lastRef
            lastRef = false
            when {
                ch == '"' || ch == '“' || ch == '”' -> {
                    if (forWord) return null
                    val j = endOfString(s, i) ?: return null
                    out.append('"').append(s.substring(i + 1, j - 1)).append('"')
                    i = j
                    lastValue = true
                }
                ch.isWhitespace() -> { out.append(ch); i++; lastRef = wasRef }
                ch == ';' -> { out.append(','); i++; lastValue = false }
                ch.isDigit() || ((ch == '.' || ch == ',') && i + 1 < s.length && s[i + 1].isDigit() && !lastValue) -> {
                    var j = i
                    while (j < s.length && (s[j].isDigit() || ((s[j] == '.' || s[j] == ',') && j + 1 < s.length && s[j + 1].isDigit()))) j++
                    val v = parseCore(s.substring(i, j)) ?: return null
                    out.append(plainDecimal(v))
                    i = j
                    lastValue = true
                }
                ch == ',' -> { out.append(','); i++; lastValue = false }
                (ch == 'x' || ch == 'X') && lastValue -> { out.append('*'); i++; lastValue = false }
                ch == '×' || ch == '·' -> { out.append('*'); i++; lastValue = false }
                ch == '÷' -> { out.append('/'); i++; lastValue = false }
                ch == '−' -> { out.append('-'); i++; lastValue = false }
                ch == '≠' -> { out.append("<>"); i++; lastValue = false }
                ch == '≤' -> { out.append("<="); i++; lastValue = false }
                ch == '≥' -> { out.append(">="); i++; lastValue = false }
                ch == ':' -> {
                    var k = i + 1
                    while (k < s.length && s[k] == ' ') k++
                    val nextRef = readRef(s, k) != null || (k < s.length && (s[k].isLetter() || s[k] == '$'))
                    out.append(if (wasRef && nextRef) ':' else '/')
                    i++
                    lastValue = false
                }
                (ch == '\'' || ch.isLetter() || ch == '_') && sheetPrefixEnd(s, i) != null -> {
                    // Nama ditulis ulang cara Excel (berkutip bila perlu, mis. 'Hal1'! karena HAL1 juga alamat sel).
                    if (forWord) return null
                    val e = sheetPrefixEnd(s, i)!!
                    out.append(sheetRef(sheetName(s.substring(i, e - 1))))
                    i = e
                    lastValue = false
                    lastRef = false
                }
                ch.isLetter() || ch == '$' -> {
                    val r = readRef(s, i)
                    if (r != null) {
                        out.append(r.d1).append(r.letters.uppercase()).append(r.d2).append(r.row + 1)
                        i = r.end
                        lastValue = true
                        lastRef = true
                        continue
                    }
                    var j = i
                    while (j < s.length && (s[j].isLetterOrDigit() || s[j] == '_' || s[j] == '$' ||
                            ((s[j] == '.' || s[j] == '-') && j + 1 < s.length && s[j + 1].isLetter()))) j++
                    val word = s.substring(i, j)
                    var k = j
                    while (k < s.length && s[k] == ' ') k++
                    val up = word.uppercase().replace("$", "")
                    when {
                        k < s.length && s[k] == '(' -> {
                            val name = canonical(word)
                            if (name !in FUNCTIONS) return null
                            if (forWord && name !in WORD_FUNCTIONS) return null
                            out.append(if (name in XLFN && !forWord) "_xlfn.$name" else name)
                            lastValue = false
                        }
                        up in setOf("ATAS", "ABOVE", "BAWAH", "BELOW", "KIRI", "LEFT", "KANAN", "RIGHT") -> {
                            val d = when (up) { "ATAS", "ABOVE" -> 0; "BAWAH", "BELOW" -> 1; "KIRI", "LEFT" -> 2; else -> 3 }
                            if (forWord) out.append(arrayOf("ABOVE", "BELOW", "LEFT", "RIGHT")[d])
                            else out.append(dirRange(d) ?: return null)
                            lastValue = true
                        }
                        up == "TRUE" || up == "BENAR" -> { out.append("TRUE"); lastValue = true }
                        up == "FALSE" || up == "SALAH" -> { out.append("FALSE"); lastValue = true }
                        COL_RX.matches(word) && ((k < s.length && s[k] == ':') || wasRef || (i > 0 && s[i - 1] == ':')) -> {
                            out.append(word.uppercase())
                            lastValue = true
                            lastRef = true
                        }
                        else -> return null
                    }
                    i = j
                }
                else -> {
                    out.append(ch)
                    i++
                    lastValue = ch == ')' || ch == '%'
                }
            }
        }
        return out.toString()
    }

    /**
     * Rumus bersama di Excel: rumus induk [formula] ditulis di sel induk, sel lain memakai rumus yang sama dengan
     * alamat relatif digeser [dr] baris dan [dc] kolom (alamat ber-$ tetap).
     */
    fun shiftRelative(formula: String, dr: Int, dc: Int): String {
        if (dr == 0 && dc == 0) return formula
        val out = StringBuilder()
        var i = 0
        val s = formula
        while (i < s.length) {
            val ch = s[i]
            if (ch == '"') {
                val j = endOfString(s, i) ?: s.length
                out.append(s, i, j)
                i = j
                continue
            }
            val prev = if (i > 0) s[i - 1] else ' '
            val pre = if (!(prev.isLetterOrDigit() || prev == '_' || prev == '.')) sheetPrefixEnd(s, i) else null
            if (pre != null) {
                out.append(s, i, pre)
                i = pre
                continue
            }
            if ((ch.isLetter() || ch == '$') && !(prev.isLetterOrDigit() || prev == '_' || prev == '.')) {
                val r = readRef(s, i)
                if (r != null) {
                    val c = if (r.d1.isEmpty()) colIndex(r.letters) + dc else colIndex(r.letters)
                    val rr = if (r.d2.isEmpty()) r.row + dr else r.row
                    out.append(r.d1).append(colName(c.coerceAtLeast(0))).append(r.d2).append(rr.coerceAtLeast(0) + 1)
                    i = r.end
                    continue
                }
                var j = i
                while (j < s.length && (s[j].isLetterOrDigit() || s[j] == '_' || s[j] == '.' || s[j] == '$')) j++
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
