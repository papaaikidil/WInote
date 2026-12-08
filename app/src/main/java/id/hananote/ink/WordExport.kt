package id.hananote.ink

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.text.TextPaint
import id.hananote.data.Align
import id.hananote.data.Crop
import id.hananote.data.FontRegistry
import id.hananote.data.ImageItem
import id.hananote.data.PageContent
import id.hananote.data.PageItem
import id.hananote.data.PageMeta
import id.hananote.data.TableBorders
import id.hananote.data.TableFormulas
import id.hananote.data.TableItem
import id.hananote.data.TextItem
import id.hananote.data.TextLists
import id.hananote.data.TextRuns
import id.hananote.word.WordFiles
import id.hananote.word.WordLayout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Dokumen Word yang tetap bisa diedit, disusun seperti halaman WInote: teks ketik menjadi paragraf dengan gayanya
 * (tebal, miring, ukuran, warna, perataan, posisi), tabel menjadi tabel Word (lebar kolom, sel gabungan, warna, garis),
 * gambar menjadi gambar. Coretan pena, stiker, bentuk, dan benda lain digambar menjadi satu gambar tembus pandang yang
 * melayang di atas halaman, di tempat yang sama seperti di WInote.
 */
object WordExport {
    private const val EMU = 12700L

    private class Media(val name: String, val bytes: ByteArray)

    /**
     * [info] keterangan dokumen Word asal (batas kertas, font) bila catatan ini dibuka dari Word; null untuk catatan
     * biasa (batas diperkirakan dari isinya).
     */
    fun write(title: String, pages: List<Pair<PageMeta, PageContent>>, imageDir: File, info: JSONObject?, file: File, onPage: (Int) -> Unit) {
        val first = pages.firstOrNull()?.first
        val pw = first?.width ?: 595f
        val ph = first?.height ?: 842f
        val ml = margin(info, "ml", pages) { c -> c.minLeft() }
        val mr = margin(info, "mr", pages) { c -> c.maxRight(pw)?.let { pw - it } }
        val mt = margin(info, "mt", pages) { c -> c.minTop() }
        val mb = margin(info, "mb", pages) { _ -> 36f }
        val baseFont = info?.optString("font").orEmpty()
        val media = ArrayList<Media>()
        val body = StringBuilder()
        var drawingId = 1

        fun fontName(id: String): String {
            val mapped = WordLayout.fontId(baseFont)
            return when (id) {
                "sys:serif" -> if (mapped == "sys:serif" && baseFont.isNotEmpty()) baseFont else "Times New Roman"
                "sys:monospace" -> if (mapped == "sys:monospace" && baseFont.isNotEmpty()) baseFont else "Courier New"
                else -> if (mapped == FontRegistry.DEFAULT && baseFont.isNotEmpty()) baseFont else "Calibri"
            }
        }

        fun addMedia(bytes: ByteArray, ext: String): String {
            val name = "gambar${media.size + 1}.$ext"
            media.add(Media(name, bytes))
            return "rIdM${media.size}"
        }

        pages.forEachIndexed { pageNo, (meta, content) ->
            onPage(pageNo)
            // Benda yang mengalir bersama teks: teks ketik, tabel, dan gambar biasa (tidak diputar/dipotong).
            val flow = ArrayList<Any>()
            val overlayItems = ArrayList<PageItem>()
            for (t in content.texts) if (t.text.isNotEmpty() || content.texts.size == 1) flow.add(t)
            for (it in content.items) {
                when {
                    it is TableItem -> flow.add(it)
                    it is ImageItem && it.rotation == 0f && !it.flipH && !it.flipV && it.crop == Crop.FULL && it.shadow == null &&
                        it.masks.isNullOrEmpty() && File(imageDir, it.file).exists() -> flow.add(it)
                    else -> overlayItems.add(it)
                }
            }
            flow.sortWith(compareBy({ top(it) }, { left(it) }))
            val overlay = if (content.strokes.isNotEmpty() || overlayItems.isNotEmpty()) {
                renderOverlay(meta, content, overlayItems, imageDir)?.let { png -> addMedia(png, "png") }
            } else null
            var cursor = mt
            var pageBreak = pageNo > 0
            var overlayDone = overlay == null
            fun anchor(): String {
                if (overlayDone || overlay == null) return ""
                overlayDone = true
                return anchored(overlay, meta.width, meta.height, drawingId++)
            }
            for (el in flow) {
                val gap = max(0f, top(el) - cursor)
                when (el) {
                    is TextItem -> body.append(textParas(el, gap, pageBreak, ml, mr, pw, ::fontName, anchor()))
                    is TableItem -> {
                        // Tabel tidak punya jarak sebelum: diberi paragraf pengisi setinggi jaraknya.
                        if (gap >= 2f || pageBreak || !overlayDone) body.append(spacer(gap, pageBreak, anchor()))
                        body.append(table(el, ml, ::fontName))
                        body.append(spacer(1f, false, ""))
                    }
                    is ImageItem -> {
                        val f = File(imageDir, el.file)
                        val bytes = runCatching { f.readBytes() }.getOrNull()
                        val ext = bytes?.let { WordFiles.imageExt(it, f.extension) }
                        val rid = when {
                            bytes == null -> null
                            ext == "png" || ext == "jpg" || ext == "gif" || ext == "bmp" -> addMedia(bytes, if (ext == "jpg") "jpeg" else ext)
                            else -> runCatching {
                                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                val bos = ByteArrayOutputStream()
                                bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
                                bmp.recycle()
                                addMedia(bos.toByteArray(), "png")
                            }.getOrNull()
                        }
                        if (rid != null) body.append(imagePara(el, rid, gap, pageBreak, ml, mr, pw, drawingId++, anchor()))
                    }
                }
                pageBreak = false
                cursor = max(cursor, bottom(el))
            }
            if (flow.isEmpty() || !overlayDone) body.append(spacer(0f, pageBreak, anchor()))
        }
        body.append(
            "<w:sectPr><w:pgSz w:w=\"${tw(pw)}\" w:h=\"${tw(ph)}\"${if (pw > ph) " w:orient=\"landscape\"" else ""}/>" +
                "<w:pgMar w:top=\"${tw(mt)}\" w:right=\"${tw(mr)}\" w:bottom=\"${tw(mb)}\" w:left=\"${tw(ml)}\" w:header=\"0\" w:footer=\"0\" w:gutter=\"0\"/></w:sectPr>",
        )
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            writePackage(zip, title, body.toString(), media, fontName(FontRegistry.DEFAULT), info?.optDouble("size", 11.0)?.toFloat() ?: 11f)
        }
    }

    // ---------------- ukuran dan posisi ----------------

    private fun tw(pt: Float): Int = (pt * 20f).roundToInt()

    private fun top(o: Any): Float = when (o) {
        is TextItem -> o.y
        is PageItem -> o.y
        else -> 0f
    }

    private fun left(o: Any): Float = when (o) {
        is TextItem -> o.x
        is PageItem -> o.x
        else -> 0f
    }

    private fun bottom(o: Any): Float = when (o) {
        is TextItem -> o.y + InkRenderer.layoutFor(o).height
        is PageItem -> o.y + o.h
        else -> 0f
    }

    private fun PageContent.minLeft(): Float? =
        (texts.map { it.x } + items.filter { it is TableItem || it is ImageItem }.map { it.x }).minOrNull()

    private fun PageContent.maxRight(pw: Float): Float? =
        (texts.map { it.x + it.width } + items.filter { it is TableItem || it is ImageItem }.map { it.x + it.w }).maxOrNull()?.coerceAtMost(pw)

    private fun PageContent.minTop(): Float? =
        (texts.map { it.y } + items.filter { it is TableItem || it is ImageItem }.map { it.y }).minOrNull()

    /** Batas kertas: dari dokumen Word asal, atau diperkirakan dari isi halaman (antara 0,5 dan 1,5 inci). */
    private fun margin(info: JSONObject?, key: String, pages: List<Pair<PageMeta, PageContent>>, from: (PageContent) -> Float?): Float {
        if (info != null && info.has(key)) return info.optDouble(key, 72.0).toFloat().coerceIn(0f, 300f)
        val v = pages.mapNotNull { from(it.second) }.minOrNull() ?: 72f
        return v.coerceIn(36f, 108f)
    }

    // ---------------- paragraf ----------------

    /** Angka polos yang pasti dibaca sama oleh Word, LibreOffice, dan WPS (tanpa satuan, Rp, atau titik ribuan). */
    private val PLAIN_NUMBER = Regex("""^-?\d+(\.\d+)?$""")

    /**
     * Rumus hanya dikirim sebagai rumus bila sel yang dirujuknya berisi angka polos. Sel seperti "50 kg" atau
     * "Rp3.000" dihitung 0 oleh Word/LibreOffice saat diperbarui, jadi rumusnya dikirim sebagai hasilnya saja.
     */
    private fun wordCanCompute(t: TableItem, formula: String, r: Int, c: Int): Boolean {
        fun shown(rr: Int, cc: Int): String {
            val sp = t.spanAt(rr, cc)
            return t.shown.getOrElse(sp.r * t.cols + sp.c) { "" }.trim()
        }
        fun plain(v: String) = v.isEmpty() || PLAIN_NUMBER.matches(v)
        for (ref in TableFormulas.references(formula)) {
            if (ref.sheet != null) return false
            for (rr in ref.r0..minOf(ref.r1, t.rows - 1)) for (cc in ref.c0..minOf(ref.c1, t.cols - 1)) {
                if (rr == r && cc == c) continue
                if (!plain(shown(rr, cc))) return false
            }
        }
        // ABOVE/BELOW/LEFT/RIGHT: Word berhenti di sel teks pertama; sesudahnya tidak boleh ada angka lagi.
        for ((word, d) in listOf("ABOVE" to (-1 to 0), "BELOW" to (1 to 0), "LEFT" to (0 to -1), "RIGHT" to (0 to 1))) {
            if (!Regex("""\b$word\b""").containsMatchIn(formula)) continue
            var rr = r + d.first
            var cc = c + d.second
            var stopped = false
            while (rr in 0 until t.rows && cc in 0 until t.cols) {
                val v = shown(rr, cc)
                if (stopped) {
                    if (v.isNotEmpty() && TableFormulas.parseNumber(v) != null) return false
                } else if (!plain(v)) {
                    stopped = true
                }
                rr += d.first
                cc += d.second
            }
        }
        return true
    }

    private fun hex(c: Int) = "%06X".format(c and 0xFFFFFF)

    private fun esc(s: String): String {
        val sb = StringBuilder(s.length + 16)
        for (ch in s) {
            when {
                ch == '&' -> sb.append("&amp;")
                ch == '<' -> sb.append("&lt;")
                ch == '>' -> sb.append("&gt;")
                ch == '"' -> sb.append("&quot;")
                ch.code < 0x20 -> Unit
                ch == '​' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun jc(a: Align) = when (a) {
        Align.CENTER -> "center"
        Align.RIGHT -> "right"
        Align.JUSTIFY -> "both"
        else -> "left"
    }

    private fun runXml(text: String, flags: Int, size: Float, color: Int, font: String): String {
        if (text.isEmpty()) return ""
        val sb = StringBuilder("<w:r><w:rPr>")
        sb.append("<w:rFonts w:ascii=\"${esc(font)}\" w:hAnsi=\"${esc(font)}\" w:cs=\"${esc(font)}\"/>")
        if (flags and TextRuns.BOLD != 0) sb.append("<w:b/>")
        if (flags and TextRuns.ITALIC != 0) sb.append("<w:i/>")
        if (flags and TextRuns.STRIKE != 0) sb.append("<w:strike/>")
        if (color and 0xFFFFFF != 0) sb.append("<w:color w:val=\"${hex(color)}\"/>")
        val hp = (size * 2f).roundToInt().coerceIn(2, 3276)
        sb.append("<w:sz w:val=\"$hp\"/><w:szCs w:val=\"$hp\"/>")
        if (flags and TextRuns.UNDERLINE != 0) sb.append("<w:u w:val=\"single\"/>")
        sb.append("</w:rPr>")
        val parts = text.split('\t')
        parts.forEachIndexed { i, p ->
            if (i > 0) sb.append("<w:tab/>")
            if (p.isNotEmpty()) sb.append("<w:t xml:space=\"preserve\">").append(esc(p)).append("</w:t>")
        }
        sb.append("</w:r>")
        return sb.toString()
    }

    private fun pPr(
        align: Align, left: Float, right: Float, hanging: Float, before: Float, line: Float, pageBreak: Boolean,
    ): String {
        val sb = StringBuilder("<w:pPr>")
        if (pageBreak) sb.append("<w:pageBreakBefore/>")
        sb.append("<w:spacing w:before=\"${tw(before)}\" w:after=\"0\"")
        if (line > 0f) sb.append(" w:line=\"${tw(line)}\" w:lineRule=\"exact\"")
        sb.append("/>")
        sb.append("<w:ind w:left=\"${tw(left + hanging)}\" w:right=\"${tw(max(0f, right))}\"")
        if (hanging > 0f) sb.append(" w:hanging=\"${tw(hanging)}\"")
        sb.append("/><w:jc w:val=\"${jc(align)}\"/></w:pPr>")
        return sb.toString()
    }

    /** Kotak teks ketik: satu paragraf Word per baris teksnya, di posisi dan jarak baris yang sama. */
    private fun textParas(
        t: TextItem, gap: Float, pageBreak: Boolean, ml: Float, mr: Float, pw: Float, fontName: (String) -> String, extra: String,
    ): String {
        val l = InkRenderer.layoutFor(t)
        val line = if (l.lineCount > 0) l.height.toFloat() / l.lineCount else t.size * 1.35f
        val font = fontName(t.font)
        val flags = IntArray(t.text.length).also { per ->
            for (i in 0 until t.runs.count) for (k in t.runs.start(i) until minOf(t.runs.end(i), per.size)) per[k] = t.runs.flags(i)
        }
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = t.size; typeface = FontRegistry.typeface(t.font) }
        val sb = StringBuilder()
        var start = 0
        var firstPara = true
        val lines = t.text.split('\n')
        for (s in lines) {
            val prefix = TextLists.prefixOf(s)
            val hanging = if (prefix != null) paint.measureText(prefix) else 0f
            sb.append("<w:p>")
            sb.append(pPr(t.align, t.x - ml, pw - mr - (t.x + t.width), hanging, if (firstPara) gap else 0f, line, firstPara && pageBreak))
            if (firstPara) sb.append(extra)
            var k = 0
            while (k < s.length) {
                val f = flags.getOrElse(start + k) { 0 }
                var e = k + 1
                while (e < s.length && flags.getOrElse(start + e) { 0 } == f) e++
                sb.append(runXml(s.substring(k, e), f, t.size, t.color, font))
                k = e
            }
            sb.append("</w:p>")
            start += s.length + 1
            firstPara = false
        }
        return sb.toString()
    }

    /** Paragraf kosong setinggi [h] poin (pengisi jarak, atau pembawa gambar melayang/pemisah halaman). */
    private fun spacer(h: Float, pageBreak: Boolean, extra: String): String {
        val line = max(1f, h)
        return "<w:p><w:pPr>${if (pageBreak) "<w:pageBreakBefore/>" else ""}<w:spacing w:before=\"0\" w:after=\"0\" " +
            "w:line=\"${tw(line)}\" w:lineRule=\"exact\"/><w:rPr><w:sz w:val=\"2\"/></w:rPr></w:pPr>$extra</w:p>"
    }

    // ---------------- tabel ----------------

    private fun blend(c: Int, k: Float): Int {
        val r = ((c shr 16) and 0xFF)
        val g = ((c shr 8) and 0xFF)
        val b = (c and 0xFF)
        fun mix(v: Int) = (255 - (255 - v) * k).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (mix(r) shl 16) or (mix(g) shl 8) or mix(b)
    }

    private fun table(t: TableItem, ml: Float, fontName: (String) -> String): String {
        val st = t.style
        val font = fontName(t.font)
        val pad = InkRenderer.cellPad(t)
        val sb = StringBuilder("<w:tbl><w:tblPr>")
        sb.append("<w:tblW w:w=\"${tw(t.w)}\" w:type=\"dxa\"/><w:tblInd w:w=\"${tw(t.x - ml)}\" w:type=\"dxa\"/>")
        sb.append("<w:tblBorders>")
        val col = hex(t.color)
        for ((name, edge, outer) in listOf(
            Triple("top", TableBorders.TOP, true), Triple("left", TableBorders.LEFT, true),
            Triple("bottom", TableBorders.BOTTOM, true), Triple("right", TableBorders.RIGHT, true),
            Triple("insideH", TableBorders.INSIDE_H, false), Triple("insideV", TableBorders.INSIDE_V, false),
        )) {
            if (st.has(edge)) {
                val w = if (outer) st.outerWidth else st.innerWidth
                sb.append("<w:$name w:val=\"single\" w:sz=\"${(w * 8f).roundToInt().coerceIn(2, 96)}\" w:space=\"0\" w:color=\"$col\"/>")
            } else {
                sb.append("<w:$name w:val=\"nil\"/>")
            }
        }
        sb.append("</w:tblBorders><w:tblLayout w:type=\"fixed\"/>")
        sb.append("<w:tblCellMar><w:top w:w=\"0\" w:type=\"dxa\"/><w:left w:w=\"${tw(pad)}\" w:type=\"dxa\"/>")
        sb.append("<w:bottom w:w=\"0\" w:type=\"dxa\"/><w:right w:w=\"${tw(pad)}\" w:type=\"dxa\"/></w:tblCellMar>")
        sb.append("<w:tblLook w:val=\"0000\" w:firstRow=\"0\" w:lastRow=\"0\" w:firstColumn=\"0\" w:lastColumn=\"0\" w:noHBand=\"1\" w:noVBand=\"1\"/></w:tblPr>")
        sb.append("<w:tblGrid>")
        for (c in 0 until t.cols) sb.append("<w:gridCol w:w=\"${tw(t.colFrac[c] * t.w)}\"/>")
        sb.append("</w:tblGrid>")
        for (r in 0 until t.rows) {
            sb.append("<w:tr><w:trPr><w:trHeight w:val=\"${tw(t.rowFrac[r] * t.h)}\" w:hRule=\"atLeast\"/></w:trPr>")
            var c = 0
            while (c < t.cols) {
                val sp = t.spanAt(r, c)
                if (sp.c != c) { c++; continue }
                val w = (sp.c until sp.c + sp.cs).sumOf { (t.colFrac[it] * t.w).toDouble() }.toFloat()
                sb.append("<w:tc><w:tcPr><w:tcW w:w=\"${tw(w)}\" w:type=\"dxa\"/>")
                if (sp.cs > 1) sb.append("<w:gridSpan w:val=\"${sp.cs}\"/>")
                val continuing = sp.r != r
                if (sp.rs > 1) sb.append(if (continuing) "<w:vMerge/>" else "<w:vMerge w:val=\"restart\"/>")
                if (t.hasCellLines) {
                    // Garis sel yang diatur sendiri.
                    val sides = listOf(
                        "top" to t.edgeOverride(true, sp.r, sp.c), "left" to t.edgeOverride(false, sp.r, sp.c),
                        "bottom" to t.edgeOverride(true, sp.lastRow + 1, sp.c), "right" to t.edgeOverride(false, sp.r, sp.lastCol + 1),
                    ).filter { it.second != null }
                    if (sides.isNotEmpty()) {
                        sb.append("<w:tcBorders>")
                        for ((name, e) in sides) {
                            if (e!!.width <= 0f) sb.append("<w:$name w:val=\"nil\"/>")
                            else sb.append("<w:$name w:val=\"single\" w:sz=\"${(e.width * 8f).roundToInt().coerceIn(2, 96)}\" w:space=\"0\" w:color=\"${hex(e.color)}\"/>")
                        }
                        sb.append("</w:tcBorders>")
                    }
                }
                val fill = t.cellFills.getOrElse(sp.r * t.cols + sp.c) { 0 }.takeIf { it != 0 }
                    ?: if (t.header && sp.r == 0) (if (st.headerFill != 0) st.headerFill else blend(t.color, 0.12f)) else null
                    ?: st.fill.takeIf { it != 0 }
                    ?: if (st.banded && sp.r > 0 && sp.r % 2 == 0) blend(t.color, 0.05f) else null
                if (fill != null) sb.append("<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"${hex(fill)}\"/>")
                sb.append("<w:vAlign w:val=\"center\"/></w:tcPr>")
                val text = if (continuing) "" else t.shown.getOrElse(sp.r * t.cols + sp.c) { "" }
                val bold = if (t.header && sp.r == 0) TextRuns.BOLD else 0
                // Rumus yang dikenal Word ikut sebagai rumus (kolom isian { =SUM(ABOVE) }) dengan hasilnya sekarang.
                val raw = if (continuing) "" else t.cell(sp.r, sp.c)
                val wordFormula = if (raw.trimStart().startsWith("=") && !text.contains('\n')) {
                    TableFormulas.toWord(raw, sp.r, sp.c, t.rows, t.cols)?.takeIf { wordCanCompute(t, it, sp.r, sp.c) }
                } else null
                if (wordFormula != null) {
                    sb.append("<w:p><w:pPr><w:spacing w:before=\"0\" w:after=\"0\"/><w:jc w:val=\"${jc(t.align)}\"/></w:pPr>")
                    sb.append("<w:fldSimple w:instr=\" =${esc(wordFormula)} \">")
                    sb.append(runXml(text.ifEmpty { "0" }, bold, t.textSize, 0xFF23242B.toInt(), font))
                    sb.append("</w:fldSimple></w:p>")
                } else for (line in text.split('\n')) {
                    sb.append("<w:p><w:pPr><w:spacing w:before=\"0\" w:after=\"0\"/><w:jc w:val=\"${jc(t.align)}\"/></w:pPr>")
                    sb.append(runXml(line, bold, t.textSize, 0xFF23242B.toInt(), font))
                    sb.append("</w:p>")
                }
                sb.append("</w:tc>")
                c += sp.cs
            }
            sb.append("</w:tr>")
        }
        sb.append("</w:tbl>")
        return sb.toString()
    }

    // ---------------- gambar ----------------

    private fun graphic(rid: String, id: Int, cx: Long, cy: Long) =
        "<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">" +
            "<pic:pic><pic:nvPicPr><pic:cNvPr id=\"$id\" name=\"gambar$id\"/><pic:cNvPicPr/></pic:nvPicPr>" +
            "<pic:blipFill><a:blip r:embed=\"$rid\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>" +
            "<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"$cx\" cy=\"$cy\"/></a:xfrm>" +
            "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic>"

    private fun imagePara(
        im: ImageItem, rid: String, gap: Float, pageBreak: Boolean, ml: Float, mr: Float, pw: Float, id: Int, extra: String,
    ): String {
        val cx = (im.w * EMU).roundToLong()
        val cy = (im.h * EMU).roundToLong()
        val contentW = pw - ml - mr
        val centered = kotlin.math.abs((im.x + im.w / 2f) - (ml + contentW / 2f)) < 6f
        val align = if (centered) Align.CENTER else Align.LEFT
        val sb = StringBuilder("<w:p>")
        sb.append(pPr(align, if (centered) 0f else im.x - ml, 0f, 0f, gap, 0f, pageBreak))
        sb.append(extra)
        sb.append("<w:r><w:drawing><wp:inline distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\">")
        sb.append("<wp:extent cx=\"$cx\" cy=\"$cy\"/><wp:docPr id=\"$id\" name=\"Gambar $id\"/>")
        sb.append("<wp:cNvGraphicFramePr><a:graphicFrameLocks noChangeAspect=\"1\"/></wp:cNvGraphicFramePr>")
        sb.append(graphic(rid, id, cx, cy))
        sb.append("</wp:inline></w:drawing></w:r></w:p>")
        return sb.toString()
    }

    /** Gambar tembus pandang seukuran halaman, melayang di depan teks (coretan pena dan benda lain). */
    private fun anchored(rid: String, w: Float, h: Float, id: Int): String {
        val cx = (w * EMU).roundToLong()
        val cy = (h * EMU).roundToLong()
        return "<w:r><w:drawing><wp:anchor distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\" simplePos=\"0\" relativeHeight=\"251659264\" " +
            "behindDoc=\"0\" locked=\"0\" layoutInCell=\"1\" allowOverlap=\"1\">" +
            "<wp:simplePos x=\"0\" y=\"0\"/>" +
            "<wp:positionH relativeFrom=\"page\"><wp:posOffset>0</wp:posOffset></wp:positionH>" +
            "<wp:positionV relativeFrom=\"page\"><wp:posOffset>0</wp:posOffset></wp:positionV>" +
            "<wp:extent cx=\"$cx\" cy=\"$cy\"/><wp:effectExtent l=\"0\" t=\"0\" r=\"0\" b=\"0\"/><wp:wrapNone/>" +
            "<wp:docPr id=\"$id\" name=\"Coretan $id\"/><wp:cNvGraphicFramePr/>" +
            graphic(rid, id, cx, cy) +
            "</wp:anchor></w:drawing></w:r>"
    }

    /** Coretan pena dan benda lain di halaman, digambar di atas latar tembus pandang (PNG). */
    private fun renderOverlay(meta: PageMeta, content: PageContent, items: List<PageItem>, imageDir: File): ByteArray? {
        val scale = (2400f / max(meta.width, meta.height)).coerceIn(1f, 3f)
        val bmp = Bitmap.createBitmap((meta.width * scale).roundToInt().coerceAtLeast(1), (meta.height * scale).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        return try {
            val c = Canvas(bmp)
            c.scale(scale, scale)
            InkRenderer.drawLayers(c, content.strokes, emptyList(), items, imageDir, scale, null, Paint(), Paint(), Path(), null)
            val bos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
            bos.toByteArray()
        } catch (e: OutOfMemoryError) {
            null
        } finally {
            bmp.recycle()
        }
    }

    // ---------------- paket ----------------

    private fun writePackage(zip: ZipOutputStream, title: String, body: String, media: List<Media>, font: String, size: Float) {
        fun put(name: String, text: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(text.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        val head = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
        put(
            "[Content_Types].xml",
            head + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Default Extension=\"png\" ContentType=\"image/png\"/>" +
                "<Default Extension=\"jpeg\" ContentType=\"image/jpeg\"/>" +
                "<Default Extension=\"gif\" ContentType=\"image/gif\"/>" +
                "<Default Extension=\"bmp\" ContentType=\"image/bmp\"/>" +
                "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>" +
                "<Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>" +
                "<Override PartName=\"/docProps/core.xml\" ContentType=\"application/vnd.openxmlformats-package.core-properties+xml\"/>" +
                "</Types>",
        )
        put(
            "_rels/.rels",
            head + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>" +
                "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties\" Target=\"docProps/core.xml\"/>" +
                "</Relationships>",
        )
        val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
        put(
            "docProps/core.xml",
            head + "<cp:coreProperties xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\" " +
                "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:dcterms=\"http://purl.org/dc/terms/\" " +
                "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">" +
                "<dc:title>${esc(title)}</dc:title><dc:creator>WInote</dc:creator>" +
                "<dcterms:created xsi:type=\"dcterms:W3CDTF\">$now</dcterms:created>" +
                "<dcterms:modified xsi:type=\"dcterms:W3CDTF\">$now</dcterms:modified>" +
                "</cp:coreProperties>",
        )
        val hp = (size * 2f).roundToInt().coerceIn(2, 3276)
        put(
            "word/styles.xml",
            head + "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">" +
                "<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii=\"${esc(font)}\" w:hAnsi=\"${esc(font)}\" w:cs=\"${esc(font)}\"/>" +
                "<w:sz w:val=\"$hp\"/><w:szCs w:val=\"$hp\"/><w:lang w:val=\"id-ID\"/></w:rPr></w:rPrDefault>" +
                "<w:pPrDefault><w:pPr><w:spacing w:after=\"0\" w:line=\"240\" w:lineRule=\"auto\"/></w:pPr></w:pPrDefault></w:docDefaults>" +
                "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/><w:qFormat/></w:style>" +
                "<w:style w:type=\"table\" w:default=\"1\" w:styleId=\"TableNormal\"><w:name w:val=\"Normal Table\"/>" +
                "<w:tblPr><w:tblInd w:w=\"0\" w:type=\"dxa\"/><w:tblCellMar><w:top w:w=\"0\" w:type=\"dxa\"/>" +
                "<w:left w:w=\"108\" w:type=\"dxa\"/><w:bottom w:w=\"0\" w:type=\"dxa\"/><w:right w:w=\"108\" w:type=\"dxa\"/></w:tblCellMar></w:tblPr></w:style>" +
                "</w:styles>",
        )
        val rels = StringBuilder()
        rels.append("<Relationship Id=\"rIdStyles\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>")
        media.forEachIndexed { i, m ->
            rels.append("<Relationship Id=\"rIdM${i + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"media/${m.name}\"/>")
        }
        put(
            "word/_rels/document.xml.rels",
            head + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">$rels</Relationships>",
        )
        put(
            "word/document.xml",
            head + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" " +
                "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" " +
                "xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\" " +
                "xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" " +
                "xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">" +
                "<w:body>$body</w:body></w:document>",
        )
        for (m in media) {
            zip.putNextEntry(ZipEntry("word/media/${m.name}"))
            zip.write(m.bytes)
            zip.closeEntry()
        }
    }
}
