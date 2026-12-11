package id.hananote.sheet

import id.hananote.data.TableFormulas
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs
import kotlin.math.floor

/**
 * Pembaca berkas Excel .xlsx (juga hasil "Kirim salinan → Excel" dari Google Sheets): tiap sheet jadi tabel
 * dengan isi sel, rumus (bila bisa dihitung WInote), warna isi, huruf tebal, sel gabungan, lebar kolom, dan
 * tinggi baris. Angka ditulis cara Indonesia mengikuti format selnya (Rp, %, desimal, tanggal).
 */
object XlsxReader {
    private const val MAX_PART = 40L * 1024 * 1024
    private const val MAX_TOTAL = 200L * 1024 * 1024

    fun read(bytes: ByteArray): XBook {
        val parts = unzip(bytes)
        val wb = parts["xl/workbook.xml"]?.let { parse(it) } ?: throw SheetException("Berkas ini bukan lembar kerja Excel (.xlsx).")
        val rels = parts["xl/_rels/workbook.xml.rels"]?.let { parse(it) }
        val target = HashMap<String, String>()
        rels?.let { r ->
            for (e in r.all("Relationship")) {
                val t = e.getAttribute("Target")
                target[e.getAttribute("Id")] = if (t.startsWith("/")) t.removePrefix("/") else "xl/" + t.removePrefix("./")
            }
        }
        val date1904 = wb.all("workbookPr").firstOrNull()?.getAttribute("date1904")?.let { it == "1" || it == "true" } == true
        val strings = parts["xl/sharedStrings.xml"]?.let { sharedStrings(parse(it)) } ?: emptyList()
        val theme = parts["xl/theme/theme1.xml"]?.let { themeColors(parse(it)) } ?: DEFAULT_THEME
        val styles = parts["xl/styles.xml"]?.let { Styles.read(parse(it), theme) } ?: Styles.EMPTY
        val sheets = ArrayList<XSheet>()
        for (s in wb.all("sheet")) {
            if (s.getAttribute("state") == "hidden" || s.getAttribute("state") == "veryHidden") continue
            val rid = s.attributes.let { a ->
                (0 until a.length).map { a.item(it) }.firstOrNull { it.nodeName.endsWith(":id") }?.nodeValue
            } ?: continue
            val path = target[rid] ?: continue
            val xml = parts[path] ?: continue
            sheets.add(readSheet(s.getAttribute("name"), parse(xml), strings, styles, date1904))
        }
        if (sheets.isEmpty()) throw SheetException("Tidak ada sheet yang bisa dibuka di berkas ini.")
        return XBook(sheets)
    }

    // ---------------------------------------------------------------- sheet

    private class Raw(val r: Int, val c: Int, val text: String, val style: Int)

    private fun readSheet(name: String, root: Element, strings: List<String>, st: Styles, date1904: Boolean): XSheet {
        val fmtPr = root.all("sheetFormatPr").firstOrNull()
        val defRow = fmtPr?.getAttribute("defaultRowHeight")?.toFloatOrNull() ?: 15f
        val defColChars = fmtPr?.getAttribute("defaultColWidth")?.toDoubleOrNull()
            ?: fmtPr?.getAttribute("baseColWidth")?.toDoubleOrNull()?.let { it + 0.71 } ?: 8.43
        val colWidth = HashMap<Int, Float>()
        for (col in root.all("col")) {
            val lo = (col.getAttribute("min").toIntOrNull() ?: continue) - 1
            val hi = (col.getAttribute("max").toIntOrNull() ?: continue) - 1
            val hidden = col.getAttribute("hidden") == "1"
            val w = if (hidden) 6f else col.getAttribute("width").toDoubleOrNull()?.let { SheetFiles.charsToPt(it) } ?: continue
            for (c in lo..minOf(hi, SheetFiles.MAX_COLS + 1)) colWidth[c] = w
        }
        val rowHeight = HashMap<Int, Float>()
        val raws = ArrayList<Raw>()
        val shared = HashMap<String, Triple<Int, Int, String>>()
        var frozen = 0
        var maxR = -1
        var maxC = -1
        var clipped = false
        var rowNo = 0
        for (row in root.all("row")) {
            val r = (row.getAttribute("r").toIntOrNull() ?: (rowNo + 1)) - 1
            rowNo = r + 1
            if (r >= SheetFiles.MAX_ROWS) { if (row.childElements().any { it.local() == "c" }) clipped = true; continue }
            row.getAttribute("ht").toFloatOrNull()?.let { rowHeight[r] = it }
            if (row.getAttribute("hidden") == "1") rowHeight[r] = 4f
            var colNo = 0
            for (c in row.childElements()) {
                if (c.local() != "c") continue
                val ref = c.getAttribute("r")
                val cc = if (ref.isNotEmpty()) colOf(ref) else colNo
                colNo = cc + 1
                if (cc >= SheetFiles.MAX_COLS) { clipped = true; continue }
                val style = c.getAttribute("s").toIntOrNull() ?: 0
                val type = c.getAttribute("t")
                val f = c.child("f")
                val v = c.child("v")?.textContent
                val fmt = st.numFmt(style)
                val value: String = when (type) {
                    "s" -> v?.trim()?.toIntOrNull()?.let { strings.getOrNull(it) } ?: ""
                    "inlineStr" -> c.child("is")?.let { richText(it) } ?: ""
                    "str" -> v ?: ""
                    "b" -> if (v?.trim() == "1") TableFormulas.TRUE_TEXT else TableFormulas.FALSE_TEXT
                    "e" -> v ?: ""
                    "d" -> v?.let { isoDate(it) } ?: ""
                    else -> v?.trim()?.toDoubleOrNull()?.let { display(it, fmt, date1904) } ?: (v ?: "")
                }
                var text = value
                if (f != null) {
                    var formula = f.textContent.orEmpty()
                    val si = f.getAttribute("si")
                    if (f.getAttribute("t") == "shared" && si.isNotEmpty()) {
                        if (formula.isNotBlank()) shared[si] = Triple(r, cc, formula)
                        else shared[si]?.let { (r0, c0, base) -> formula = TableFormulas.shiftRelative(base, r - r0, cc - c0) }
                    }
                    if (formula.isNotBlank()) {
                        val wn = TableFormulas.fromExcel(formula)
                        if (wn != null) text = wn else frozen++
                    }
                }
                // Teks yang kebetulan diawali "=" bukan rumus.
                if (f == null && text.startsWith("=")) text = " $text"
                if (text.isEmpty() && st.fill(style) == 0) continue
                raws.add(Raw(r, cc, text, style))
                if (text.isNotEmpty() || st.fill(style) != 0) {
                    maxR = maxOf(maxR, r)
                    maxC = maxOf(maxC, cc)
                }
            }
        }
        val merges = ArrayList<IntArray>()
        for (m in root.all("mergeCell")) {
            val ref = m.getAttribute("ref")
            val a = ref.substringBefore(':')
            val b = ref.substringAfter(':', a)
            val r0 = rowOf(a)
            val c0 = colOf(a)
            val r1 = minOf(rowOf(b), SheetFiles.MAX_ROWS - 1)
            val c1 = minOf(colOf(b), SheetFiles.MAX_COLS - 1)
            if (r0 < 0 || c0 < 0 || r0 >= SheetFiles.MAX_ROWS || c0 >= SheetFiles.MAX_COLS || (r1 == r0 && c1 == c0)) continue
            merges.add(intArrayOf(r0, c0, r1 - r0 + 1, c1 - c0 + 1))
            maxR = maxOf(maxR, r1)
            maxC = maxOf(maxC, c1)
        }
        val rows = (maxR + 1).coerceAtLeast(1)
        val cols = (maxC + 1).coerceAtLeast(1)
        val cells = MutableList(rows * cols) { "" }
        val fills = MutableList(rows * cols) { 0 }
        val bold = MutableList(rows * cols) { false }
        for (x in raws) {
            if (x.r >= rows || x.c >= cols) continue
            val k = x.r * cols + x.c
            cells[k] = x.text
            fills[k] = st.fill(x.style)
            bold[k] = st.bold(x.style)
        }
        val defW = SheetFiles.charsToPt(defColChars)
        return XSheet(
            name.ifBlank { "Sheet" }, rows, cols, cells, fills, bold, merges.filter { it[0] + it[2] <= rows && it[1] + it[3] <= cols },
            List(cols) { colWidth[it] ?: defW }, List(rows) { rowHeight[it] ?: defRow }, clipped = clipped, frozen = frozen,
        )
    }

    // ---------------------------------------------------------------- angka dan format

    /** Nilai angka [v] ditulis cara Indonesia menurut kode format Excel [fmt] ("" = General). */
    fun display(v: Double, fmt: String, date1904: Boolean = false): String {
        val code = firstSection(fmt)
        val plain = stripLiterals(code)
        if (code.isEmpty() || code.equals("General", ignoreCase = true) || code == "@") return general(v)
        val lower = plain.lowercase()
        val isDate = lower.contains('d') || lower.contains('y') || (lower.contains('m') && !lower.contains('0') && !lower.contains('#'))
        val isTime = lower.contains('h') || lower.contains('s')
        if (isDate || isTime) {
            val serial = if (date1904) v + 1462 else v
            if (!isDate) {
                val secs = Math.round((serial - floor(serial)) * 86400.0).toInt()
                return "%02d:%02d".format(secs / 3600 % 24, secs / 60 % 60)
            }
            return TableFormulas.formatDate(serial)
        }
        val pct = plain.contains('%')
        val decPoint = plain.indexOf('.')
        val numEnd = plain.indexOfLast { it == '0' || it == '#' || it == '?' }
        val decimals = if (decPoint >= 0) plain.substring(decPoint + 1, maxOf(decPoint + 1, numEnd + 1)).count { it == '0' || it == '#' || it == '?' } else 0
        val grouped = plain.substring(0, if (decPoint >= 0) decPoint else plain.length).contains(',')
        val scaled = if (pct) v * 100.0 else v
        val group = grouped || (!pct && abs(v) >= 1000 && currency(code).isNotEmpty())
        // Format yang membulatkan tidak boleh menghilangkan nilai: tambah angka desimal sampai tepat.
        var dec = decimals
        while (dec < 10 && abs(java.math.BigDecimal.valueOf(scaled).setScale(dec, java.math.RoundingMode.HALF_UP).toDouble() - scaled) > 1e-9 * maxOf(1.0, abs(scaled))) dec++
        val body = TableFormulas.fixed(scaled, dec, group)
        val cur = currency(code)
        val neg = body.startsWith("-")
        return (if (neg) "-" else "") + cur + body.removePrefix("-") + if (pct) "%" else ""
    }

    /** General: tanpa titik ribuan, sampai 10 angka desimal. */
    fun general(v: Double): String {
        if (v == floor(v) && abs(v) < 1e15) return v.toLong().toString()
        val bd = java.math.BigDecimal.valueOf(v).round(java.math.MathContext(12)).stripTrailingZeros()
        return bd.toPlainString().replace('.', ',')
    }

    private fun firstSection(fmt: String): String {
        var q = false
        for ((i, ch) in fmt.withIndex()) {
            if (ch == '"') q = !q
            if (ch == ';' && !q) return fmt.substring(0, i)
        }
        return fmt
    }

    /** Kode format tanpa teks berkutip, [..] dan tanda \ . */
    private fun stripLiterals(code: String): String {
        val sb = StringBuilder()
        var q = false
        var br = false
        var i = 0
        while (i < code.length) {
            val ch = code[i]
            when {
                q -> if (ch == '"') q = false
                br -> if (ch == ']') br = false
                ch == '"' -> q = true
                ch == '[' -> br = true
                ch == '\\' || ch == '_' || ch == '*' -> i++
                else -> sb.append(ch)
            }
            i++
        }
        return sb.toString()
    }

    /** Awalan mata uang di kode format: [$Rp-421], "Rp", $ … */
    private fun currency(code: String): String {
        Regex("""\[\$([^\]-]+)(-[0-9A-Fa-f]+)?]""").find(code)?.let { return it.groupValues[1].trim().let { c -> if (c.equals("Rp", true)) "Rp" else c } }
        Regex("\"([^\"]*)\"").findAll(code).map { it.groupValues[1].trim() }.firstOrNull { it.equals("Rp", true) || it.equals("Rp.", true) || it == "$" || it == "€" }?.let { return if (it.startsWith("Rp", true)) "Rp" else it }
        if (code.contains("Rp", ignoreCase = true)) return "Rp"
        if (code.trimStart().startsWith("$") || code.contains("\\$")) return "$"
        return ""
    }

    private fun isoDate(s: String): String = runCatching {
        TableFormulas.formatDate(TableFormulas.serial(java.time.LocalDate.parse(s.take(10))).toDouble())
    }.getOrDefault(s)

    // ---------------------------------------------------------------- gaya

    private class Styles(
        private val xfFmt: IntArray, private val xfFill: IntArray, private val xfFont: IntArray,
        private val fmts: Map<Int, String>, private val fills: IntArray, private val bolds: BooleanArray,
    ) {
        fun numFmt(s: Int): String {
            val id = xfFmt.getOrNull(s) ?: 0
            return fmts[id] ?: BUILTIN[id] ?: ""
        }
        fun fill(s: Int): Int = xfFill.getOrNull(s)?.let { fills.getOrNull(it) } ?: 0
        fun bold(s: Int): Boolean = xfFont.getOrNull(s)?.let { bolds.getOrNull(it) } == true

        companion object {
            val EMPTY = Styles(IntArray(0), IntArray(0), IntArray(0), emptyMap(), IntArray(0), BooleanArray(0))

            fun read(root: Element, theme: IntArray): Styles {
                val fmts = HashMap<Int, String>()
                for (f in root.all("numFmt")) {
                    val id = f.getAttribute("numFmtId").toIntOrNull() ?: continue
                    fmts[id] = f.getAttribute("formatCode")
                }
                val fills = root.child("fills")?.childElements()?.filter { it.local() == "fill" }?.map { fill ->
                    val p = fill.child("patternFill")
                    if (p == null || p.getAttribute("patternType").let { it.isEmpty() || it == "none" || it == "gray125" }) 0
                    else color(p.child("fgColor"), theme).let { if (it == WHITE) 0 else it }
                }?.toIntArray() ?: IntArray(0)
                val bolds = root.child("fonts")?.childElements()?.filter { it.local() == "font" }?.map { font ->
                    font.child("b")?.getAttribute("val")?.let { it != "0" && it != "false" } ?: false
                }?.toBooleanArray() ?: BooleanArray(0)
                val xfs = root.child("cellXfs")?.childElements()?.filter { it.local() == "xf" } ?: emptyList()
                return Styles(
                    xfs.map { it.getAttribute("numFmtId").toIntOrNull() ?: 0 }.toIntArray(),
                    xfs.map { it.getAttribute("fillId").toIntOrNull() ?: 0 }.toIntArray(),
                    xfs.map { it.getAttribute("fontId").toIntOrNull() ?: 0 }.toIntArray(),
                    fmts, fills, bolds,
                )
            }
        }
    }

    private const val WHITE = 0xFFFFFFFF.toInt()

    /** Format bawaan Excel menurut nomornya. */
    private val BUILTIN = mapOf(
        1 to "0", 2 to "0.00", 3 to "#,##0", 4 to "#,##0.00", 9 to "0%", 10 to "0.00%", 11 to "0.00E+00",
        14 to "dd/mm/yyyy", 15 to "d-mmm-yy", 16 to "d-mmm", 17 to "mmm-yy", 18 to "h:mm AM/PM", 19 to "h:mm:ss AM/PM",
        20 to "h:mm", 21 to "h:mm:ss", 22 to "dd/mm/yyyy h:mm", 37 to "#,##0", 38 to "#,##0", 39 to "#,##0.00",
        40 to "#,##0.00", 45 to "mm:ss", 46 to "[h]:mm:ss", 47 to "mm:ss.0", 49 to "@",
    )

    /** Warna tema Office bawaan (urutan nomor tema Excel: lt1, dk1, lt2, dk2, aksen 1–6). */
    private val DEFAULT_THEME = intArrayOf(
        0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFE7E6E6.toInt(), 0xFF44546A.toInt(), 0xFF4472C4.toInt(),
        0xFFED7D31.toInt(), 0xFFA5A5A5.toInt(), 0xFFFFC000.toInt(), 0xFF5B9BD5.toInt(), 0xFF70AD47.toInt(),
    )

    /** Palet warna lama Excel (indexed 0–63). */
    private val INDEXED = intArrayOf(
        0x000000, 0xFFFFFF, 0xFF0000, 0x00FF00, 0x0000FF, 0xFFFF00, 0xFF00FF, 0x00FFFF,
        0x000000, 0xFFFFFF, 0xFF0000, 0x00FF00, 0x0000FF, 0xFFFF00, 0xFF00FF, 0x00FFFF,
        0x800000, 0x008000, 0x000080, 0x808000, 0x800080, 0x008080, 0xC0C0C0, 0x808080,
        0x9999FF, 0x993366, 0xFFFFCC, 0xCCFFFF, 0x660066, 0xFF8080, 0x0066CC, 0xCCCCFF,
        0x000080, 0xFF00FF, 0xFFFF00, 0x00FFFF, 0x800080, 0x800000, 0x008080, 0x0000FF,
        0x00CCFF, 0xCCFFFF, 0xCCFFCC, 0xFFFF99, 0x99CCFF, 0xFF99CC, 0xCC99FF, 0xFFCC99,
        0x3366FF, 0x33CCCC, 0x99CC00, 0xFFCC00, 0xFF9900, 0xFF6600, 0x666699, 0x969696,
        0x003366, 0x339966, 0x003300, 0x333300, 0x993300, 0x993366, 0x333399, 0x333333,
    )

    private fun color(e: Element?, theme: IntArray): Int {
        if (e == null) return 0
        val base = when {
            e.getAttribute("rgb").isNotEmpty() -> e.getAttribute("rgb").let { s ->
                (if (s.length == 6) "FF$s" else s).toLongOrNull(16)?.toInt()?.let { if (it ushr 24 == 0) it or (0xFF shl 24) else it }
            }
            e.getAttribute("theme").isNotEmpty() -> e.getAttribute("theme").toIntOrNull()?.let { theme.getOrNull(it) }
            e.getAttribute("indexed").isNotEmpty() -> e.getAttribute("indexed").toIntOrNull()?.let { i ->
                INDEXED.getOrNull(i)?.let { it or (0xFF shl 24) }
            }
            else -> null
        } ?: return 0
        val tint = e.getAttribute("tint").toDoubleOrNull() ?: 0.0
        return if (tint == 0.0) base else tinted(base, tint)
    }

    private fun tinted(c: Int, tint: Double): Int {
        fun ch(x: Int): Int {
            val v = if (tint < 0) x * (1 + tint) else x + (255 - x) * tint
            return v.toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (ch(c shr 16 and 0xFF) shl 16) or (ch(c shr 8 and 0xFF) shl 8) or ch(c and 0xFF)
    }

    /** Warna tema dari theme1.xml, diurutkan menurut nomor tema Excel (lt1, dk1, lt2, dk2, aksen…). */
    private fun themeColors(root: Element): IntArray {
        val scheme = root.all("clrScheme").firstOrNull() ?: return DEFAULT_THEME
        val byName = HashMap<String, Int>()
        for (k in scheme.childElements()) {
            val v = k.childElements().firstOrNull() ?: continue
            val hex = v.getAttribute("val").ifEmpty { v.getAttribute("lastClr") }
            hex.toLongOrNull(16)?.let { byName[k.local()] = (0xFF000000L or it).toInt() }
        }
        val order = listOf("lt1", "dk1", "lt2", "dk2", "accent1", "accent2", "accent3", "accent4", "accent5", "accent6")
        return IntArray(order.size) { byName[order[it]] ?: DEFAULT_THEME[it] }
    }

    // ---------------------------------------------------------------- teks

    private fun sharedStrings(root: Element): List<String> =
        root.childElements().filter { it.local() == "si" }.map { richText(it) }

    /** Teks sel: <t> langsung atau gabungan <r><t>, tanpa teks bantu (rPh). */
    private fun richText(e: Element): String {
        val sb = StringBuilder()
        for (k in e.childElements()) {
            when (k.local()) {
                "t" -> sb.append(k.textContent)
                "r" -> k.child("t")?.let { sb.append(it.textContent) }
            }
        }
        return sb.toString()
    }

    // ---------------------------------------------------------------- alamat

    fun colOf(ref: String): Int {
        var n = 0
        var any = false
        for (ch in ref) {
            if (ch == '$') continue
            if (!ch.isLetter()) break
            n = n * 26 + (ch.uppercaseChar() - 'A' + 1)
            any = true
        }
        return if (any) n - 1 else -1
    }

    fun rowOf(ref: String): Int = ref.filter { it.isDigit() }.toIntOrNull()?.minus(1) ?: -1

    // ---------------------------------------------------------------- zip & xml

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val out = HashMap<String, ByteArray>()
        var all = 0L
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    val n = e.name.removePrefix("/")
                    if (e.isDirectory || !(n.endsWith(".xml") || n.endsWith(".rels"))) continue
                    val bos = ByteArrayOutputStream()
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val k = zip.read(buf)
                        if (k < 0) break
                        total += k
                        all += k
                        if (total > MAX_PART || all > MAX_TOTAL) throw SheetException("Lembar kerja ini terlalu besar untuk dibuka.")
                        bos.write(buf, 0, k)
                    }
                    out[n] = bos.toByteArray()
                }
            }
        } catch (e: SheetException) {
            throw e
        } catch (e: Exception) {
            throw SheetException("Berkas Excel rusak atau tidak bisa dibaca.")
        }
        return out
    }

    private fun parse(b: ByteArray): Element {
        val f = DocumentBuilderFactory.newInstance()
        f.isNamespaceAware = false
        runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { f.isExpandEntityReferences = false }
        return f.newDocumentBuilder().parse(ByteArrayInputStream(b)).documentElement
    }

    private fun Element.local(): String = tagName.substringAfter(':')

    private fun Element.childElements(): List<Element> {
        val out = ArrayList<Element>()
        var n: Node? = firstChild
        while (n != null) {
            if (n is Element) out.add(n)
            n = n.nextSibling
        }
        return out
    }

    private fun Element.child(name: String): Element? = childElements().firstOrNull { it.local() == name }

    /** Semua turunan bernama [name] (tanpa awalan namespace), urut dokumen. */
    private fun Element.all(name: String): List<Element> {
        val out = ArrayList<Element>()
        fun walk(e: Element) {
            for (k in e.childElements()) {
                if (k.local() == name) out.add(k)
                walk(k)
            }
        }
        walk(this)
        return out
    }
}
