package id.hananote.sheet

/** CSV/TSV → satu sheet. Pemisah (koma, titik koma, tab) ditebak dari baris pertama. */
object CsvReader {
    fun read(bytes: ByteArray, name: String): XBook {
        var text = String(bytes, Charsets.UTF_8)
        if (text.startsWith("﻿")) text = text.substring(1)
        if (text.any { it == '\u0000' }) throw SheetException("Berkas ini bukan lembar kerja (.xlsx atau .csv).")
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: throw SheetException("Berkas CSV kosong.")
        val sep = listOf('\t', ';', ',').maxByOrNull { d -> countOutsideQuotes(firstLine, d) } ?: ','
        val rows = parse(text, if (countOutsideQuotes(firstLine, sep) == 0) ',' else sep)
            .dropLastWhile { r -> r.all { it.isBlank() } }
        if (rows.isEmpty()) throw SheetException("Berkas CSV kosong.")
        val nRows = minOf(rows.size, SheetFiles.MAX_ROWS)
        val nCols = minOf(rows.maxOf { it.size }.coerceAtLeast(1), SheetFiles.MAX_COLS)
        val clipped = rows.size > nRows || rows.any { it.size > nCols }
        val cells = ArrayList<String>(nRows * nCols)
        for (r in 0 until nRows) for (c in 0 until nCols) {
            // Isi CSV selalu nilai, bukan rumus: tanda "=" di depan diberi spasi supaya tidak dihitung.
            val v = rows[r].getOrNull(c)?.trim().orEmpty()
            cells.add(if (v.startsWith("=")) " $v" else v)
        }
        // Lebar kolom mengikuti isi terpanjang (perkiraan 6 poin per huruf).
        val widths = List(nCols) { c ->
            val longest = (0 until nRows).maxOf { r -> cells[r * nCols + c].length }
            (longest * 6f + 12f).coerceIn(48f, 240f)
        }
        val sheetName = name.substringBeforeLast('.').ifBlank { "CSV" }
        return XBook(
            listOf(
                XSheet(
                    sheetName, nRows, nCols, cells, List(nRows * nCols) { 0 }, List(nRows * nCols) { false },
                    emptyList(), widths, List(nRows) { 0f }, clipped = clipped,
                ),
            ),
        )
    }

    private fun countOutsideQuotes(line: String, d: Char): Int {
        var n = 0
        var q = false
        for (ch in line) {
            if (ch == '"') q = !q else if (ch == d && !q) n++
        }
        return n
    }

    fun parse(text: String, sep: Char): List<List<String>> {
        val out = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var q = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (q) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i += 2; continue }
                    q = false
                } else cell.append(ch)
                i++
                continue
            }
            when (ch) {
                '"' -> q = true
                sep -> { row.add(cell.toString()); cell.setLength(0) }
                '\r' -> {}
                '\n' -> {
                    row.add(cell.toString()); cell.setLength(0)
                    out.add(row)
                    row = ArrayList()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString())
            out.add(row)
        }
        return out
    }
}
