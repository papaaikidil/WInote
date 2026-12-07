package id.hananote.ink

import android.graphics.RectF
import id.hananote.data.CalendarItem
import id.hananote.data.IndoDate
import id.hananote.data.LinkItem
import id.hananote.data.MindMapItem
import id.hananote.data.PageContent
import id.hananote.data.StickyItem
import id.hananote.data.TableItem
import id.hananote.data.TextFold
import id.hananote.data.TextItem

/** Satu kata yang ketemu saat mencari di dalam catatan: halaman ke-[pageIndex], kotaknya dalam satuan halaman. */
class NoteHit(val pageIndex: Int, val pageId: String, val rect: RectF, val snippet: String)

/**
 * Mencari kata di dalam satu halaman: teks ketik (tepat per kata), isi stiker/tabel/mind map/link (kotak bendanya),
 * tulisan tangan yang sudah terbaca (perkiraan letak di barisnya), dan teks asli PDF (tepat per huruf).
 */
object NoteSearch {

    /** Semua letak [q] di [text], tanpa membedakan huruf besar-kecil (dan harakat untuk tulisan Arab). */
    fun occurrences(text: String, q: String): List<TextFold.Match> = TextFold.find(text, q)

    /** Cuplikan teks di sekitar kata yang ketemu, untuk daftar hasil. */
    fun snippet(text: String, at: Int, len: Int): String {
        val from = (at - 30).coerceAtLeast(0)
        val to = (at + len + 40).coerceAtMost(text.length)
        var s = text.substring(from, to).replace('\n', ' ').trim()
        if (from > 0) s = "…$s"
        if (to < text.length) s = "$s…"
        return s
    }

    /** Teks ketik dan benda berisi teks di [content]. */
    fun inContent(content: PageContent, q: String, page: Int, pageId: String, out: MutableList<NoteHit>) {
        for (t in content.texts) inText(t, q, page, pageId, out)
        val box = RectF()
        for (item in content.items) {
            val text = when (item) {
                is StickyItem -> item.text
                is LinkItem -> item.label + " " + item.url
                is CalendarItem -> IndoDate.months[(item.month - 1).coerceIn(0, 11)] + " " + item.year
                is MindMapItem -> item.outline().joinToString("\n")
                is TableItem -> if (item.hasText) {
                    (0 until item.rows).joinToString("\n") { r -> (0 until item.cols).joinToString(" | ") { c -> item.shownCell(r, c) } }
                } else ""
                else -> ""
            }
            if (text.isBlank()) continue
            val found = occurrences(text, q)
            if (found.isEmpty()) continue
            InkRenderer.itemBounds(item, box)
            // Satu sorotan untuk bendanya, walau katanya muncul beberapa kali di dalamnya.
            out.add(NoteHit(page, pageId, RectF(box), snippet(text, found[0].start, found[0].length)))
        }
    }

    /** Kata di teks ketik: kotak tepat per baris dari tata letak teksnya. */
    private fun inText(t: TextItem, q: String, page: Int, pageId: String, out: MutableList<NoteHit>) {
        if (t.text.isBlank()) return
        val layout = InkRenderer.layoutFor(t)
        // Cari di teks yang benar-benar digambar (poin dan penomoran bisa menambah tanda di awal baris).
        val shown = layout.text.toString()
        for (m in occurrences(shown, q)) {
            val at = m.start
            val end = m.end
            val l0 = layout.getLineForOffset(at)
            val l1 = layout.getLineForOffset((end - 1).coerceAtLeast(at))
            for (ln in l0..l1) {
                val a = if (ln == l0) at else layout.getLineStart(ln)
                val z = if (ln == l1) end else layout.getLineEnd(ln)
                val x0 = layout.getPrimaryHorizontal(a)
                val x1 = if (z >= layout.getLineEnd(ln)) layout.getLineRight(ln) else layout.getPrimaryHorizontal(z)
                val r = RectF(
                    t.x + minOf(x0, x1), t.y + layout.getLineTop(ln),
                    t.x + maxOf(x0, x1), t.y + layout.getLineBottom(ln),
                )
                if (r.width() < 1f) r.right = r.left + t.size * 0.4f
                out.add(NoteHit(page, pageId, r, snippet(shown, at, m.length)))
            }
        }
    }

    /**
     * Tulisan tangan: [lines] berisi kotak tiap baris dan teks hasil bacanya. Letak kata diperkirakan sebanding
     * dengan urutan hurufnya di baris itu.
     */
    fun inHandwriting(lines: List<Pair<RectF, String>>, q: String, page: Int, pageId: String, out: MutableList<NoteHit>) {
        for ((box, text) in lines) {
            if (text.isEmpty()) continue
            // Tulisan Arab mengalir dari kanan: huruf pertamanya di ujung kanan kotak baris.
            val rtl = TextFold.startsRightToLeft(text)
            for (m in occurrences(text, q)) {
                val at = m.start
                val f0 = at.toFloat() / text.length
                val f1 = m.end.toFloat() / text.length
                val w = box.width()
                val r = if (rtl) RectF(box.right - w * f1, box.top, box.right - w * f0, box.bottom)
                else RectF(box.left + w * f0, box.top, box.left + w * f1, box.bottom)
                // Perkiraan: diberi sedikit kelonggaran supaya kata tulisan tangan tetap tercakup.
                val slack = w * 0.03f
                r.left = (r.left - slack).coerceAtLeast(box.left)
                r.right = (r.right + slack).coerceAtMost(box.right)
                out.add(NoteHit(page, pageId, r, snippet(text, at, m.length)))
            }
        }
    }

    /**
     * Teks asli halaman PDF: kotak tepat per baris. Huruf PDF tidak selalu punya spasi di antara baris, jadi
     * spasi ditambahkan di pergantian baris supaya kata di ujung baris dan cuplikannya tidak menempel.
     */
    fun inPdf(layer: PdfTextLayer, q: String, page: Int, pageId: String, out: MutableList<NoteHit>) {
        val src = layer.src
        val chars = src.chars
        val shown = StringBuilder(chars.length + 32)
        val orig = IntArray(chars.length * 2 + 1)
        for (i in chars.indices) {
            if (i > 0 && src.line.getOrNull(i) != src.line.getOrNull(i - 1) &&
                !chars[i].isWhitespace() && !chars[i - 1].isWhitespace()
            ) {
                orig[shown.length] = -1
                shown.append(' ')
            }
            orig[shown.length] = i
            shown.append(chars[i])
        }
        val text = shown.toString()
        for (m in occurrences(text, q)) {
            val at = m.start
            var a = at
            while (a < m.end && orig[a] < 0) a++
            var z = m.end - 1
            while (z > a && orig[z] < 0) z--
            if (orig[a] < 0 || orig[z] < 0) continue
            val rects = layer.rects(orig[a], orig[z])
            for (r in rects) out.add(NoteHit(page, pageId, RectF(r), snippet(text, at, m.length)))
        }
    }
}
