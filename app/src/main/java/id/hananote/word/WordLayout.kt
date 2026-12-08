package id.hananote.word

import android.graphics.Paint
import android.text.TextPaint
import id.hananote.data.Align
import id.hananote.data.CellSpan
import id.hananote.data.FontRegistry
import id.hananote.data.TableFormulas
import id.hananote.data.ImageItem
import id.hananote.data.PageContent
import id.hananote.data.PageMeta
import id.hananote.data.PaperTemplate
import id.hananote.data.TableBorders
import id.hananote.data.TableItem
import id.hananote.data.TableStyle
import id.hananote.data.TextItem
import id.hananote.data.TextRuns
import id.hananote.ink.InkRenderer
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Menyusun dokumen Word ([WDoc]) menjadi halaman WInote seukuran kertas aslinya: paragraf menjadi teks ketik yang
 * bisa diedit (paragraf berurutan dengan gaya sama disatukan dalam satu kotak teks supaya enak disunting), tabel
 * menjadi tabel WInote, gambar menjadi gambar. Isi yang tidak muat pindah ke halaman berikutnya, seperti di Word.
 */
object WordLayout {
    class Page(val meta: PageMeta, val content: PageContent)

    /** Gambar yang sudah disimpan ke folder catatan: nama berkas dan ukurannya (piksel). */
    class Saved(val file: String, val width: Int, val height: Int)

    fun layout(doc: WDoc, saveImage: (WImage) -> Saved?): List<Page> = Builder(doc, saveImage).run()

    /** Font WInote yang paling mirip dengan font Word. */
    fun fontId(name: String): String {
        val n = name.lowercase()
        return when {
            n.isEmpty() -> FontRegistry.DEFAULT
            SERIF.any { n.contains(it) } -> "sys:serif"
            MONO.any { n.contains(it) } -> "sys:monospace"
            else -> FontRegistry.DEFAULT
        }
    }

    private val SERIF = listOf(
        "times", "cambria", "georgia", "garamond", "antiqua", "palatino", "bookman", "century", "minion", "constantia",
        "serif", "baskerville", "didot", "bodoni", "liberation serif", "dejavu serif", "noto serif", "book",
    )
    private val MONO = listOf("courier", "consolas", "mono", "lucida console", "menlo")

    private class Box(
        val x: Float,
        val w: Float,
        val size: Float,
        val color: Int,
        val font: String,
        val align: Align,
        val pitch: Float,
        val gap: Float,
    ) {
        val text = StringBuilder()
        val flags = ArrayList<Int>()
        var after = 0f
        var style = ""
        var contextual = false

        fun append(s: String, f: List<Int>) {
            text.append(s)
            flags.addAll(f)
        }
    }

    private class Builder(val doc: WDoc, val saveImage: (WImage) -> Saved?) {
        val pages = ArrayList<Page>()
        var cur = PageContent()
        var y = 0f
        val left = doc.marginL
        val right = max(doc.pageW - doc.marginR, left + 72f)
        val top = doc.marginT
        val bottom = max(doc.pageH - doc.marginB, top + 72f)
        val width = right - left
        var open: Box? = null
        var prevAfter = 0f
        var prevStyle = ""
        var prevContextual = false
        val defaultFont = fontId(doc.font)

        fun run(): List<Page> {
            newPage()
            for (b in doc.blocks) {
                when (b) {
                    is WPara -> para(b)
                    is WTable -> table(b)
                    WBreak -> { flush(); newPage() }
                }
            }
            flush()
            // Halaman kosong di akhir (misalnya pemisah halaman terakhir) dibuang, kecuali satu-satunya.
            while (pages.size > 1 && pages.last().content.let { it.texts.isEmpty() && it.items.isEmpty() }) pages.removeAt(pages.size - 1)
            return pages
        }

        fun newPage() {
            cur = PageContent()
            pages.add(Page(PageMeta(UUID.randomUUID().toString(), doc.pageW, doc.pageH, PaperTemplate.BLANK, 0xFFFFFFFF.toInt()), cur))
            y = top
            prevAfter = 0f
        }

        fun pageEmpty() = cur.texts.isEmpty() && cur.items.isEmpty() && open == null

        /** Tinggi baris bawaan WInote untuk huruf ini (tanpa jarak baris tetap). */
        fun naturalLine(size: Float, font: String): Float {
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = FontRegistry.typeface(font) }
            val fm = p.fontMetrics
            return fm.descent - fm.ascent
        }

        /** Jarak baris tetap yang meniru Word; 0 bila jarak bawaan WInote (1,15) sudah cukup mirip. */
        fun pitchFor(p: WPara, size: Float, font: String): Float {
            val natural = naturalLine(size, font)
            val want = if (p.lineExact > 0f) max(p.lineExact, natural * 0.9f) else natural * p.line.coerceIn(0.5f, 4f)
            val winote = natural * 1.15f
            return if (kotlin.math.abs(want - winote) / winote < 0.04f) 0f else want
        }

        fun para(p: WPara) {
            val hasText = p.text.isNotEmpty() || p.images.isEmpty()
            if (p.pageBreakBefore && !pageEmpty()) {
                flush()
                newPage()
            }
            // Gaya kotak: ukuran, warna, dan font dari potongan teks terpanjang.
            val main = p.runs.maxByOrNull { it.text.length } ?: WRun("")
            val size = main.size.coerceIn(4f, 200f)
            val font = if (main.font.isEmpty()) defaultFont else fontId(main.font)
            val hanging = p.list != null || p.firstLine < 0f
            val x = (left + p.left + if (hanging) p.firstLine else 0f).coerceIn(0f, doc.pageW - 36f)
            val w = (right - p.right - x).coerceAtLeast(36f)
            val align = when (p.align) {
                WAlign.CENTER -> Align.CENTER
                WAlign.RIGHT -> Align.RIGHT
                WAlign.JUSTIFY -> Align.JUSTIFY
                else -> Align.LEFT
            }
            val pitch = pitchFor(p, size, font)
            val gap = if (p.contextual && prevContextual && p.style == prevStyle) 0f else prevAfter + p.before

            if (hasText) {
                val sb = StringBuilder()
                val fl = ArrayList<Int>()
                p.list?.let { sb.append(it); repeat(it.length) { fl.add(0) } }
                if (p.list == null && p.firstLine >= 6f) {
                    val n = (p.firstLine / size).roundToInt().coerceIn(1, 8)
                    sb.append(" ".repeat(n))
                    repeat(n) { fl.add(0) }
                }
                for (r in p.runs) {
                    val f = (if (r.bold) TextRuns.BOLD else 0) or (if (r.italic) TextRuns.ITALIC else 0) or
                        (if (r.underline) TextRuns.UNDERLINE else 0) or (if (r.strike) TextRuns.STRIKE else 0)
                    // Ganti baris lunak di dalam paragraf tetap jadi baris baru; karakter kendali lain dibuang.
                    val t = r.text.filter { it == '\n' || it == '\t' || it >= ' ' }
                    sb.append(t)
                    repeat(t.length) { fl.add(f) }
                }
                val o = open
                val same = o != null && o.x == x && o.w == w && o.size == size && o.color == main.color && o.font == font &&
                    o.align == align && o.pitch == pitch && gap <= 2f && p.images.isEmpty() && !p.pageBreakBefore
                if (same && o != null) {
                    o.append("\n", listOf(0))
                    o.append(sb.toString(), fl)
                    o.after = p.after
                } else {
                    flush()
                    val b = Box(x, w, size, main.color, font, align, pitch, gap)
                    b.append(sb.toString(), fl)
                    b.after = p.after
                    open = b
                }
                prevAfter = p.after
            } else {
                flush()
                if (y > top + 0.5f) y += gap
                prevAfter = 0f
            }
            prevStyle = p.style
            prevContextual = p.contextual
            if (p.images.isNotEmpty()) {
                flush()
                images(p, if (hasText) 2f else 0f)
                prevAfter = p.after
            }
        }

        /** Kotak teks yang sedang disusun ditaruh di halaman; bila tidak muat, sisanya pindah ke halaman berikutnya. */
        fun flush() {
            val b = open ?: return
            open = null
            if (y > top + 0.5f) y += b.gap
            val all = b.text.toString()
            val flags = b.flags.toIntArray()
            var from = 0
            var guard = 0
            while (from <= all.length && guard++ < 500) {
                val sub = all.substring(from)
                val runs = TextRuns.fromPerChar(flags.copyOfRange(from, flags.size.coerceAtLeast(from)))
                val t = TextItem(b.x, y, b.w, sub, b.size, b.color, b.font, b.align, runs, b.pitch)
                val l = InkRenderer.layoutFor(t)
                if (y + l.height <= bottom + 0.5f) {
                    cur.texts.add(t)
                    y += l.height
                    break
                }
                var last = -1
                for (i in 0 until l.lineCount) {
                    if (y + l.getLineBottom(i) <= bottom + 0.5f) last = i else break
                }
                if (last < 0 || l.getLineEnd(last) <= 0) {
                    if (y > top + 0.5f) {
                        newPage()
                        continue
                    }
                    // Satu baris pun tidak muat di halaman kosong: taruh saja (melewati tepi bawah).
                    cur.texts.add(t)
                    y += l.height
                    break
                }
                val cut = l.getLineEnd(last).coerceAtMost(sub.length)
                val head = sub.substring(0, cut).removeSuffix("\n")
                cur.texts.add(TextItem(b.x, y, b.w, head, b.size, b.color, b.font, b.align, runs.slice(0, head.length), b.pitch))
                from += cut
                newPage()
                if (from >= all.length) break
            }
            prevAfter = b.after
        }

        fun images(p: WPara, gapTop: Float) {
            for (im in p.images) {
                val saved = saveImage(im) ?: continue
                var w = im.w
                var h = im.h
                if (w <= 0f || h <= 0f) {
                    w = saved.width * 0.75f
                    h = saved.height * 0.75f
                }
                if (w <= 0f || h <= 0f) continue
                val k = min(1f, min(width / w, (bottom - top) / h))
                w *= k
                h *= k
                if (y > top + 0.5f) y += gapTop
                if (y + h > bottom + 0.5f && y > top + 0.5f) newPage()
                val x = when (p.align) {
                    WAlign.CENTER -> left + (width - w) / 2f
                    WAlign.RIGHT -> right - w
                    else -> left + p.left.coerceAtLeast(0f)
                }.coerceIn(0f, max(0f, doc.pageW - w))
                cur.items.add(ImageItem(x, y, w, h, saved.file))
                y += h
            }
        }

        // ---------------- tabel ----------------

        fun table(t: WTable) {
            flush()
            if (y > top + 0.5f) y += prevAfter
            prevAfter = 0f
            val cols = max(1, t.grid.size.takeIf { it > 0 } ?: t.rows.maxOf { r -> r.skip + r.cells.sumOf { it.span } })
            var grid = if (t.grid.size == cols && t.grid.all { it > 1f }) t.grid else List(cols) { width / cols }
            val avail = width - max(0f, t.indent)
            val total = grid.sum()
            if (total > avail) grid = grid.map { it * avail / total }
            val tw = grid.sum()
            val x = when (t.align) {
                WAlign.CENTER -> left + (width - tw) / 2f
                WAlign.RIGHT -> right - tw
                else -> left + t.indent
            }.coerceIn(0f, max(0f, doc.pageW - tw))
            val rows = t.rows.size
            val texts = Array(rows) { arrayOfNulls<String>(cols) }
            val fills = Array(rows) { IntArray(cols) }
            val merges = ArrayList<CellSpan>()
            val vOpen = arrayOfNulls<Int>(cols)
            val sizes = HashMap<Float, Int>()
            val fonts = HashMap<String, Int>()
            var centered = 0
            var paras = 0
            var headerBold = rows > 1
            var headerText = false
            for ((r, row) in t.rows.withIndex()) {
                var c = row.skip.coerceIn(0, cols)
                for (k in 0 until c) vOpen[k] = null
                for (cell in row.cells) {
                    if (c >= cols) break
                    val span = cell.span.coerceIn(1, cols - c)
                    if (cell.vMerge == 2) {
                        val idx = vOpen[c]
                        if (idx != null && merges[idx].cs == span) {
                            val m = merges[idx]
                            merges[idx] = CellSpan(m.r, m.c, m.rs + 1, m.cs)
                            c += span
                            continue
                        }
                    }
                    val sb = StringBuilder()
                    for ((i, p) in cell.paras.withIndex()) {
                        if (i > 0) sb.append('\n')
                        p.list?.let { sb.append(it) }
                        sb.append(p.text.filter { it == '\n' || it == '\t' || it >= ' ' })
                        paras++
                        if (p.align == WAlign.CENTER) centered++
                        for (run in p.runs) {
                            if (run.text.isBlank()) continue
                            sizes[run.size] = (sizes[run.size] ?: 0) + run.text.length
                            val f = if (run.font.isEmpty()) defaultFont else fontId(run.font)
                            fonts[f] = (fonts[f] ?: 0) + run.text.length
                            if (r == 0) {
                                headerText = true
                                if (!run.bold) headerBold = false
                            }
                        }
                    }
                    // Rumus tabel Word ({ =SUM(ABOVE) }) tetap jadi rumus yang dihitung WInote.
                    texts[r][c] = cell.formula.takeIf { it.isNotEmpty() }?.let { TableFormulas.fromWord(it) } ?: sb.toString().trimEnd('\n')
                    if (cell.fill != 0) for (k in c until c + span) fills[r][k] = cell.fill
                    if (span > 1 || cell.vMerge == 1) {
                        merges.add(CellSpan(r, c, 1, span))
                        for (k in c until c + span) vOpen[k] = null
                        if (cell.vMerge == 1) vOpen[c] = merges.size - 1
                    } else {
                        vOpen[c] = null
                    }
                    c += span
                }
            }
            val size = sizes.maxByOrNull { it.value }?.key?.coerceIn(5f, 72f) ?: doc.size.coerceIn(5f, 72f)
            val font = fonts.maxByOrNull { it.value }?.key ?: defaultFont
            val align = if (paras > 0 && centered * 2 > paras) Align.CENTER else Align.LEFT
            val header = headerBold && headerText
            val realMerges = merges.filter { it.merged }
            val style = TableStyle(borders = if (t.borders) TableBorders.ALL else TableBorders.NONE, lineWidth = 0.5f)
            val cellList = (0 until rows * cols).map { texts[it / cols][it % cols].orEmpty() }
            val fillList = (0 until rows * cols).map { fills[it / cols][it % cols] }

            // Tinggi tiap baris: setinggi isi sel tertinggi (atau tinggi minimum dari Word).
            val probe = TableItem(
                x, 0f, tw, rows * 20f, rows, cols, BLACK, grid.toFloatArray(), null, header, cellList, size, font, align,
                style, fillList, realMerges,
            )
            val pad = InkRenderer.cellPad(probe)
            val minRow = naturalLine(size, font) * 1.1f + pad * 2f
            val need = FloatArray(rows) { max(minRow, t.rows[it].height) }
            for (sp in probe.spans()) {
                val h = InkRenderer.cellLayout(probe, sp.r, sp.c).height + pad * 2f
                if (sp.rs == 1) need[sp.r] = max(need[sp.r], h)
            }
            for (sp in probe.spans()) {
                if (sp.rs <= 1) continue
                val h = InkRenderer.cellLayout(probe, sp.r, sp.c).height + pad * 2f
                val have = (sp.r until sp.r + sp.rs).sumOf { need[it].toDouble() }.toFloat()
                if (h > have) need[sp.r + sp.rs - 1] += h - have
            }

            // Baris-baris dibagi ke beberapa halaman bila tidak muat.
            var s = 0
            while (s < rows) {
                if (y + need[s] > bottom + 0.5f && y > top + 0.5f) newPage()
                var e = s
                var hsum = 0f
                while (e < rows && (e == s || y + hsum + need[e] <= bottom + 0.5f)) {
                    hsum += need[e]
                    e++
                }
                val n = e - s
                val subMerges = ArrayList<CellSpan>()
                for (m in realMerges) {
                    val a = max(m.r, s)
                    val z = min(m.r + m.rs, e)
                    if (a >= z) continue
                    val cm = CellSpan(a - s, m.c, z - a, m.cs)
                    if (cm.merged) subMerges.add(cm)
                }
                val subCells = (0 until n * cols).map { i ->
                    val rr = s + i / cols
                    val cc = i % cols
                    // Lanjutan sel gabungan dari halaman sebelumnya: kosong.
                    val anchorAbove = realMerges.any { it.r < s && it.r + it.rs > s && it.c == cc } && rr == s
                    if (anchorAbove) "" else cellList[rr * cols + cc]
                }
                val subFills = (0 until n * cols).map { fillList[(s + it / cols) * cols + it % cols] }
                cur.items.add(
                    TableItem(
                        x, y, tw, hsum, n, cols, BLACK, grid.toFloatArray(), need.copyOfRange(s, e), header && s == 0,
                        subCells, size, font, align, style, subFills, subMerges,
                    ),
                )
                y += hsum
                s = e
                if (s < rows) newPage()
            }
        }
    }
}
