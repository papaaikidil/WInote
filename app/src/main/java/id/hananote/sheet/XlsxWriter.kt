package id.hananote.sheet

import id.hananote.data.TableFormulas
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Penulis berkas Excel .xlsx: tiap [XSheet] jadi satu sheet. Angka cara Indonesia ("Rp150.000", "12,5%",
 * "07/12/2026") ditulis sebagai angka sungguhan dengan format yang sesuai, rumus WInote diterjemahkan ke rumus
 * Excel (hasil terakhirnya ikut disimpan), warna isi, huruf tebal, sel gabungan, lebar kolom, dan tinggi baris ikut.
 */
object XlsxWriter {
    fun write(book: XBook, out: OutputStream) {
        val styles = StyleTable()
        val sheetXml = book.sheets.map { sheet(it, styles) }
        val names = uniqueNames(book.sheets.map { it.name })
        ZipOutputStream(out).use { zip ->
            fun put(name: String, text: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                    """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
                    """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
                    """<Default Extension="xml" ContentType="application/xml"/>""" +
                    """<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""" +
                    """<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
                    book.sheets.indices.joinToString("") {
                        """<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
                    } +
                    """</Types>""",
            )
            put(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                    """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
                    """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
                    """</Relationships>""",
            )
            put(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                    """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""" +
                    """<bookViews><workbookView/></bookViews><sheets>""" +
                    names.withIndex().joinToString("") { (i, n) -> """<sheet name="${esc(n)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""" } +
                    """</sheets><calcPr calcId="191029" fullCalcOnLoad="1"/></workbook>""",
            )
            put(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                    """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
                    book.sheets.indices.joinToString("") {
                        """<Relationship Id="rId${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${it + 1}.xml"/>"""
                    } +
                    """<Relationship Id="rId${book.sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""" +
                    """</Relationships>""",
            )
            put("xl/styles.xml", styles.xml())
            sheetXml.forEachIndexed { i, x -> put("xl/worksheets/sheet${i + 1}.xml", x) }
        }
    }

    /** Nama sheet Excel: paling panjang 31 huruf, tanpa : \ / ? * [ ], tidak boleh kembar. */
    fun uniqueNames(raw: List<String>): List<String> {
        val used = HashSet<String>()
        return raw.mapIndexed { i, n ->
            val base = n.replace(Regex("""[:\\/?*\[\]]"""), " ").trim().trim('\'').take(31).ifBlank { "Sheet${i + 1}" }
            var name = base
            var k = 2
            while (!used.add(name.lowercase())) {
                val suffix = " ($k)"
                name = base.take(31 - suffix.length) + suffix
                k++
            }
            name
        }
    }

    // ---------------------------------------------------------------- sheet

    private fun sheet(s: XSheet, styles: StyleTable): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        sb.append("""<dimension ref="A1:${TableFormulas.cellName(s.rows - 1, s.cols - 1)}"/>""")
        sb.append("""<sheetFormatPr defaultRowHeight="15"/>""")
        if (s.colWidths.isNotEmpty()) {
            sb.append("<cols>")
            s.colWidths.forEachIndexed { c, w ->
                sb.append("""<col min="${c + 1}" max="${c + 1}" width="${"%.2f".format(java.util.Locale.US, SheetFiles.ptToChars(w))}" customWidth="1"/>""")
            }
            sb.append("</cols>")
        }
        sb.append("<sheetData>")
        val covered = BooleanArray(s.rows * s.cols)
        for (m in s.merges) for (r in m[0] until m[0] + m[2]) for (c in m[1] until m[1] + m[3]) {
            if (r == m[0] && c == m[1]) continue
            if (r < s.rows && c < s.cols) covered[r * s.cols + c] = true
        }
        for (r in 0 until s.rows) {
            val h = s.rowHeights.getOrNull(r) ?: 0f
            sb.append("""<row r="${r + 1}"""")
            if (h > 0f) sb.append(""" ht="${"%.2f".format(java.util.Locale.US, h)}" customHeight="1"""")
            sb.append(">")
            for (c in 0 until s.cols) {
                val k = r * s.cols + c
                val raw = if (covered[k]) "" else s.cells.getOrNull(k).orEmpty()
                val shown = if (covered[k]) "" else s.shown?.getOrNull(k) ?: raw
                val fill = s.fills.getOrNull(k) ?: 0
                val bold = s.bold.getOrNull(k) == true
                val ref = TableFormulas.cellName(r, c)
                if (TableFormulas.isFormula(raw)) {
                    val f = TableFormulas.toExcel(raw, r, c, s.rows, s.cols)
                    val num = TableFormulas.parseNumber(shown)
                    val st = styles.id(fill, bold, num?.let { formatOf(it, shown) } ?: 0)
                    if (f != null) {
                        sb.append("""<c r="$ref" s="$st"""")
                        if (num == null) sb.append(""" t="str"""")
                        sb.append("><f>").append(esc(f)).append("</f>")
                        sb.append("<v>").append(esc(if (num != null) plain(num.v) else shown)).append("</v></c>")
                    } else {
                        value(sb, ref, shown, fill, bold, styles)
                    }
                } else if (raw.isNotEmpty() || fill != 0 || bold) {
                    value(sb, ref, raw.trimStart(), fill, bold, styles)
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData>")
        if (s.merges.isNotEmpty()) {
            sb.append("""<mergeCells count="${s.merges.size}">""")
            for (m in s.merges) {
                sb.append("""<mergeCell ref="${TableFormulas.cellName(m[0], m[1])}:${TableFormulas.cellName(m[0] + m[2] - 1, m[1] + m[3] - 1)}"/>""")
            }
            sb.append("</mergeCells>")
        }
        sb.append("""<pageMargins left="0.7" right="0.7" top="0.75" bottom="0.75" header="0.3" footer="0.3"/>""")
        sb.append("</worksheet>")
        return sb.toString()
    }

    /** Sel bernilai: angka (dengan formatnya), benar/salah, atau teks. */
    private fun value(sb: StringBuilder, ref: String, text: String, fill: Int, bold: Boolean, styles: StyleTable) {
        if (text.isEmpty()) {
            sb.append("""<c r="$ref" s="${styles.id(fill, bold, 0)}"/>""")
            return
        }
        val num = TableFormulas.parseNumber(text)
        when {
            num != null -> sb.append("""<c r="$ref" s="${styles.id(fill, bold, formatOf(num, text))}"><v>${plain(num.v)}</v></c>""")
            text == TableFormulas.TRUE_TEXT || text == TableFormulas.FALSE_TEXT ->
                sb.append("""<c r="$ref" s="${styles.id(fill, bold, 0)}" t="b"><v>${if (text == TableFormulas.TRUE_TEXT) 1 else 0}</v></c>""")
            else -> sb.append("""<c r="$ref" s="${styles.id(fill, bold, 0)}" t="inlineStr"><is><t xml:space="preserve">${esc(text)}</t></is></c>""")
        }
    }

    /** Nomor format untuk angka [n] yang tertulis [text] (0 = General). */
    private fun formatOf(n: TableFormulas.Num, text: String): Int {
        if (n.date) return StyleTable.FMT_DATE
        val decimals = text.substringAfterLast(',', "").takeWhile { it.isDigit() }.length.takeIf { text.contains(',') } ?: 0
        val grouped = Regex("""\d\.\d{3}""").containsMatchIn(text)
        val code = buildString {
            if (n.pre.isNotEmpty()) append("\"").append(n.pre.replace("\"", "")).append("\"")
            append(if (grouped || n.pre.isNotEmpty()) "#,##0" else "0")
            if (decimals > 0) append('.').append("0".repeat(decimals.coerceAtMost(10)))
            if (n.pct) append('%')
            if (n.suf.isNotEmpty()) append("\"").append(n.suf.replace("\"", "")).append("\"")
        }
        return if (code == "0" && !n.pct) 0 else StyleTable.custom(code)
    }

    private fun plain(v: Double): String =
        if (v == kotlin.math.floor(v) && kotlin.math.abs(v) < 1e15) v.toLong().toString()
        else java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString()

    private fun esc(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when {
                ch == '&' -> sb.append("&amp;")
                ch == '<' -> sb.append("&lt;")
                ch == '>' -> sb.append("&gt;")
                ch == '"' -> sb.append("&quot;")
                ch < ' ' && ch != '\n' && ch != '\t' && ch != '\r' -> {}
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    // ---------------------------------------------------------------- gaya

    private class StyleTable {
        private val fills = ArrayList<Int>()
        private val xfs = LinkedHashMap<Triple<Int, Boolean, Int>, Int>()

        init { id(0, false, 0) }

        fun id(fill: Int, bold: Boolean, fmt: Int): Int {
            val key = Triple(fill, bold, fmt)
            xfs[key]?.let { return it }
            if (fill != 0 && fill !in fills) fills.add(fill)
            val n = xfs.size
            xfs[key] = n
            return n
        }

        fun xml(): String {
            val sb = StringBuilder()
            sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            val used = xfs.keys.map { it.third }.filter { it >= FIRST_CUSTOM }.distinct()
            if (used.isNotEmpty()) {
                sb.append("""<numFmts count="${used.size}">""")
                for (id in used) sb.append("""<numFmt numFmtId="$id" formatCode="${esc(customCodes[id - FIRST_CUSTOM])}"/>""")
                sb.append("</numFmts>")
            }
            sb.append("""<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>""")
            sb.append("""<fills count="${fills.size + 2}"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>""")
            for (f in fills) {
                val hex = "%08X".format(f.toLong() and 0xFFFFFFFFL)
                sb.append("""<fill><patternFill patternType="solid"><fgColor rgb="$hex"/><bgColor indexed="64"/></patternFill></fill>""")
            }
            sb.append("</fills>")
            sb.append("""<borders count="2"><border><left/><right/><top/><bottom/><diagonal/></border>""")
            sb.append("""<border><left style="thin"><color rgb="FFBFBFBF"/></left><right style="thin"><color rgb="FFBFBFBF"/></right>""")
            sb.append("""<top style="thin"><color rgb="FFBFBFBF"/></top><bottom style="thin"><color rgb="FFBFBFBF"/></bottom><diagonal/></border></borders>""")
            sb.append("""<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""")
            sb.append("""<cellXfs count="${xfs.size}">""")
            for ((k, _) in xfs) {
                val fillId = if (k.first == 0) 0 else fills.indexOf(k.first) + 2
                val font = if (k.second) 1 else 0
                sb.append("""<xf numFmtId="${k.third}" fontId="$font" fillId="$fillId" borderId="1" xfId="0" applyBorder="1"""")
                if (k.third != 0) sb.append(""" applyNumberFormat="1"""")
                if (fillId != 0) sb.append(""" applyFill="1"""")
                if (k.second) sb.append(""" applyFont="1"""")
                sb.append(""" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>""")
            }
            sb.append("</cellXfs>")
            sb.append("""<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>""")
            sb.append("</styleSheet>")
            return sb.toString()
        }

        companion object {
            const val FIRST_CUSTOM = 164
            const val FMT_DATE = 164
            private val customCodes = arrayListOf("dd/mm/yyyy")

            /** Nomor format untuk kode [code] (dibuat bila belum ada). */
            fun custom(code: String): Int = synchronized(customCodes) {
                val i = customCodes.indexOf(code)
                if (i >= 0) FIRST_CUSTOM + i else { customCodes.add(code); FIRST_CUSTOM + customCodes.size - 1 }
            }
        }
    }
}
