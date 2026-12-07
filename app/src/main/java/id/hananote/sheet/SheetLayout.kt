package id.hananote.sheet

import id.hananote.data.Align
import id.hananote.data.CellSpan
import id.hananote.data.FontRegistry
import id.hananote.data.PageContent
import id.hananote.data.PageMeta
import id.hananote.data.PaperTemplate
import id.hananote.data.TableBorders
import id.hananote.data.TableItem
import id.hananote.data.TableStyle
import id.hananote.data.TextItem
import id.hananote.ink.InkRenderer
import id.hananote.word.WordLayout
import java.util.UUID
import kotlin.math.max

/**
 * Lembar kerja → halaman WInote: satu halaman per sheet, berisi nama sheet dan satu tabel utuh (tidak dipecah,
 * supaya alamat sel di rumus tetap sama seperti di Excel). Kertas dibuat selebar dan setinggi tabelnya.
 */
object SheetLayout {
    private const val MARGIN = 36f
    private const val TEXT = 10f
    private const val TITLE = 15f
    private const val LINE = 0xFFA6ADB8.toInt()
    private const val HEADER_FILL = 0xFFE8EDF6.toInt()

    fun layout(book: XBook): List<WordLayout.Page> = book.sheets.map { page(it) }

    /**
     * Tabel-tabel di halaman [parts] → buku Excel, satu sheet per tabel (urut halaman, lalu dari atas). Nama sheet
     * dari [info] (catatan yang dibuka dari lembar kerja), atau "Hal n".
     */
    fun export(parts: List<Pair<PageMeta, PageContent>>, pageNumber: (PageMeta) -> Int, info: org.json.JSONObject?): XBook {
        val names = HashMap<String, String>()
        info?.optJSONArray("sheets")?.let { a ->
            for (k in 0 until a.length()) a.optJSONObject(k)?.let { names[it.optString("page")] = it.optString("name") }
        }
        val sheets = ArrayList<XSheet>()
        for ((meta, content) in parts) {
            val tables = content.items.filterIsInstance<TableItem>().sortedWith(compareBy({ it.y }, { it.x }))
            val base = names[meta.id]?.takeIf { it.isNotBlank() } ?: "Hal ${pageNumber(meta)}"
            tables.forEachIndexed { k, t -> sheets.add(sheetOf(t, if (tables.size > 1) "$base (${k + 1})" else base)) }
        }
        return XBook(sheets)
    }

    /** Satu tabel catatan → satu sheet Excel (ukuran dalam poin, kebalikan dari [page]). */
    fun sheetOf(t: TableItem, name: String): XSheet {
        val rows = t.rows
        val cols = t.cols
        val bold = List(rows * cols) { k -> t.header && k < cols }
        val fills = t.cellFills.mapIndexed { k, f ->
            when {
                f == 0 -> 0
                t.header && k < cols && f == HEADER_FILL -> HEADER_FILL
                else -> f or (0xFF shl 24)
            }
        }
        val merges = t.merges.map { intArrayOf(it.r, it.c, it.rs, it.cs) }
        val widths = List(cols) { t.colFrac[it] * t.w / 1.12f }
        val heights = List(rows) { t.rowFrac[it] * t.h / 1.05f }
        return XSheet(name, rows, cols, t.cells, fills, bold, merges, widths, heights, shown = t.shown)
    }

    private fun page(s: XSheet): WordLayout.Page {
        val content = PageContent()
        val title = TextItem(MARGIN, MARGIN, max(200f, s.colWidths.sum()), s.name, TITLE, 0xFF1A1C21.toInt(), FontRegistry.DEFAULT, Align.LEFT)
        content.texts.add(title)
        val top = MARGIN + TITLE * 2.2f
        // Huruf 10 poin sedikit lebih lebar dari Calibri 11 di Excel: kolom dilebarkan supaya isinya tetap muat.
        val widths = s.colWidths.map { (it * 1.12f).coerceAtLeast(14f) }
        val tw = widths.sum()
        val merges = s.merges.map { CellSpan(it[0], it[1], it[2], it[3]) }
        // Baris pertama tebal semua = baris judul.
        val firstRow = (0 until s.cols).filter { s.cells[it].isNotBlank() }
        val header = s.rows > 1 && firstRow.isNotEmpty() && firstRow.all { s.bold[it] }
        val fills = s.fills.mapIndexed { k, f -> if (f == 0 && header && k < s.cols) HEADER_FILL else f }
        val style = TableStyle(borders = TableBorders.ALL, lineWidth = 0.5f)
        val probe = TableItem(
            MARGIN, top, tw, s.rows * 20f, s.rows, s.cols, LINE, widths.toFloatArray(), null, header, s.cells,
            TEXT, FontRegistry.DEFAULT, Align.LEFT, style, fills, merges,
        )
        val pad = InkRenderer.cellPad(probe)
        val minRow = TEXT * 1.35f + pad * 2f
        val need = FloatArray(s.rows) { max(minRow, (s.rowHeights.getOrNull(it) ?: 0f) * 1.05f) }
        for (sp in probe.spans()) {
            if (sp.rs != 1) continue
            if (probe.shownCell(sp.r, sp.c).isEmpty()) continue
            val h = InkRenderer.cellLayout(probe, sp.r, sp.c).height + pad * 2f
            need[sp.r] = max(need[sp.r], h)
        }
        val th = need.sum()
        val table = TableItem(
            MARGIN, top, tw, th, s.rows, s.cols, LINE, widths.toFloatArray(), need, header, s.cells,
            TEXT, FontRegistry.DEFAULT, Align.LEFT, style, fills, merges,
        )
        content.items.add(table)
        val w = max(595f, tw + MARGIN * 2f)
        val h = max(842f, top + th + MARGIN)
        return WordLayout.Page(PageMeta(UUID.randomUUID().toString(), w, h, PaperTemplate.BLANK, 0xFFFFFFFF.toInt()), content)
    }
}
