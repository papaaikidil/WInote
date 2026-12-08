package id.hananote.ink

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import id.hananote.data.Align
import id.hananote.data.AnimEffect
import id.hananote.data.ImageItem
import id.hananote.data.LineEnd
import id.hananote.data.PageBackground
import id.hananote.data.PageContent
import id.hananote.data.PageItem
import id.hananote.data.PageMeta
import id.hananote.data.ShapeFill
import id.hananote.data.ShapeItem
import id.hananote.data.ShapePath
import id.hananote.data.SlideAnim
import id.hananote.data.SlideTransition
import id.hananote.data.TableItem
import id.hananote.data.TextItem
import id.hananote.data.TextRuns
import id.hananote.slide.PresetGeometry
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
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
 * Catatan → presentasi PowerPoint (.pptx) yang bisa diedit: satu slide per halaman. Teks ketik jadi kotak teks
 * (tebal/miring/garis bawah/coret, ukuran, warna, font, perataan), gambar jadi gambar (potongan, putaran, balik),
 * bentuk jadi bentuk PowerPoint yang sama (preset atau bentuk bebas, isi, garis, panah), tabel jadi tabel, latar
 * halaman jadi latar slide, transisi dan animasi masuk ikut. Tulisan tangan dan benda lain digambar jadi satu
 * gambar tembus pandang di atas slide.
 */
object PptxExport {
    private const val EMU = 12700.0
    private const val HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
    private const val NS =
        "xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" " +
            "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" " +
            "xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\""

    private class Media(val name: String, val bytes: ByteArray)

    fun write(title: String, pages: List<Pair<PageMeta, PageContent>>, imageDir: File, info: JSONObject?, file: File, onPage: (Int) -> Unit) {
        val first = pages.firstOrNull()?.first
        val sw = (info?.optDouble("w", 0.0)?.takeIf { it > 0 } ?: first?.width?.toDouble() ?: 960.0)
        val sh = (info?.optDouble("h", 0.0)?.takeIf { it > 0 } ?: first?.height?.toDouble() ?: 540.0)
        val cx = (sw * EMU).roundToLong().coerceIn(914400L, 51206400L)
        val cy = (sh * EMU).roundToLong().coerceIn(914400L, 51206400L)
        val media = ArrayList<Media>()
        val slides = ArrayList<Pair<String, String>>()
        pages.forEachIndexed { i, (meta, content) ->
            onPage(i)
            slides.add(slide(meta, content, imageDir, media, i + 1))
        }
        ZipOutputStream(file.outputStream().buffered()).use { zip ->
            writePackage(zip, title, slides, media, cx, cy)
        }
    }

    // ---------------------------------------------------------------- slide

    private fun emu(pt: Float): Long = (pt * EMU).roundToLong()

    private fun hex(c: Int) = "%06X".format(c and 0xFFFFFF)

    private fun color(c: Int): String {
        val a = c ushr 24
        return if (a in 1..254) "<a:srgbClr val=\"${hex(c)}\"><a:alpha val=\"${(a * 100000 / 255)}\"/></a:srgbClr>"
        else "<a:srgbClr val=\"${hex(c)}\"/>"
    }

    private fun esc(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\t' -> sb.append(' ')
                else -> if (ch.code < 0x20) sb.append(' ') else sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun fontName(id: String): String = when {
        id == "sys:serif" -> "Times New Roman"
        id == "sys:monospace" -> "Courier New"
        id == "sys:sans-serif-light" -> "Calibri Light"
        id == "sys:sans-serif-condensed" -> "Arial Narrow"
        id == "sys:sans-serif-black" -> "Arial Black"
        id == "sys:casual" -> "Comic Sans MS"
        id == "sys:cursive" -> "Segoe Script"
        id.startsWith("file:") -> id.removePrefix("file:").substringBeforeLast('.').ifBlank { "Calibri" }
        else -> "Calibri"
    }

    private class SlideCtx(val no: Int, val media: ArrayList<Media>) {
        val rels = StringBuilder()
        var nextRel = 2
        var nextId = 2
        val anims = ArrayList<Pair<Int, SlideAnim>>()
        val textShapes = HashSet<Int>()

        fun rel(type: String, target: String): String {
            val id = "rId${nextRel++}"
            rels.append("<Relationship Id=\"$id\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/$type\" Target=\"$target\"/>")
            return id
        }

        fun image(bytes: ByteArray, ext: String): String {
            val name = "image${media.size + 1}.$ext"
            media.add(Media(name, bytes))
            return rel("image", "../media/$name")
        }
    }

    private fun slide(meta: PageMeta, content: PageContent, imageDir: File, media: ArrayList<Media>, no: Int): Pair<String, String> {
        val c = SlideCtx(no, media)
        val tree = StringBuilder()
        // Urut lapisan: benda dan teks yang bisa diedit; sisanya (tulisan tangan, stiker, mind map, …) jadi gambar di atas.
        val objs = ArrayList<Any>()
        objs.addAll(content.items)
        objs.addAll(content.texts.filter { it.text.isNotBlank() })
        objs.sortBy { id.hananote.data.layerZ(it) }
        val overlay = ArrayList<PageItem>()
        for (o in objs) {
            when (o) {
                is TextItem -> tree.append(text(o, c))
                is ShapeItem -> tree.append(shape(o, c))
                is ImageItem -> picture(o, imageDir, c)?.let { tree.append(it) } ?: overlay.add(o)
                is TableItem -> tree.append(table(o, c))
                is PageItem -> overlay.add(o)
            }
        }
        if (content.strokes.isNotEmpty() || overlay.isNotEmpty()) {
            renderOverlay(meta, content, overlay, imageDir)?.let { png ->
                val rid = c.image(png, "png")
                val id = c.nextId++
                tree.append(
                    "<p:pic><p:nvPicPr><p:cNvPr id=\"$id\" name=\"Tulisan tangan $id\"/><p:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>" +
                        "<p:blipFill><a:blip r:embed=\"$rid\"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>" +
                        "<p:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"${emu(meta.width)}\" cy=\"${emu(meta.height)}\"/></a:xfrm><a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr></p:pic>",
                )
            }
        }
        val bg = background(meta, imageDir, c)
        val xml = StringBuilder(HEAD)
        xml.append("<p:sld $NS><p:cSld>").append(bg)
        xml.append("<p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>")
        xml.append("<p:grpSpPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/><a:chOff x=\"0\" y=\"0\"/><a:chExt cx=\"0\" cy=\"0\"/></a:xfrm></p:grpSpPr>")
        xml.append(tree).append("</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>")
        xml.append(transition(meta.slideTransition))
        xml.append(timing(c))
        xml.append("</p:sld>")
        val rels = HEAD + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout\" Target=\"../slideLayouts/slideLayout1.xml\"/>" +
            c.rels + "</Relationships>"
        return xml.toString() to rels
    }

    private fun background(meta: PageMeta, imageDir: File, c: SlideCtx): String {
        val img = PageBackground.imageOf(meta.background)?.let { File(imageDir, it) }?.takeIf { it.exists() }
        if (img != null) {
            val ext = img.extension.lowercase().let { if (it == "jpeg") "jpg" else it }
            if (ext in setOf("png", "jpg", "gif", "bmp")) {
                val rid = c.image(img.readBytes(), ext)
                return "<p:bg><p:bgPr><a:blipFill dpi=\"0\" rotWithShape=\"1\"><a:blip r:embed=\"$rid\"/><a:srcRect/><a:stretch><a:fillRect/></a:stretch></a:blipFill><a:effectLst/></p:bgPr></p:bg>"
            }
        }
        return "<p:bg><p:bgPr><a:solidFill>${color(meta.paperColor or 0xFF000000.toInt())}</a:solidFill><a:effectLst/></p:bgPr></p:bg>"
    }

    private fun xfrm(x: Float, y: Float, w: Float, h: Float, rot: Float = 0f, flipH: Boolean = false, flipV: Boolean = false): String {
        val r = PageItem.normalizeDeg(rot).let { if (it < 0) it + 360f else it }
        val attrs = (if (r != 0f) " rot=\"${(r * 60000).roundToLong()}\"" else "") +
            (if (flipH) " flipH=\"1\"" else "") + (if (flipV) " flipV=\"1\"" else "")
        return "<a:xfrm$attrs><a:off x=\"${emu(x)}\" y=\"${emu(y)}\"/><a:ext cx=\"${emu(max(w, 0f))}\" cy=\"${emu(max(h, 0f))}\"/></a:xfrm>"
    }

    private fun algn(a: Align) = when (a) {
        Align.CENTER -> "ctr"
        Align.RIGHT -> "r"
        Align.JUSTIFY -> "just"
        else -> "l"
    }

    /** Paragraf-paragraf teks (dipisah baris baru), dengan gaya huruf per potongan. */
    private fun paragraphs(text: String, runs: TextRuns, size: Float, color: Int, font: String, align: Align, pitch: Float): String {
        val sb = StringBuilder()
        val per = IntArray(text.length) { runs.flagsAt(it) }
        val face = esc(fontName(font))
        val sz = (size * 100f).roundToInt().coerceIn(100, 400000)
        val ln = if (pitch > 0f) "<a:lnSpc><a:spcPts val=\"${(pitch * 100f).roundToInt()}\"/></a:lnSpc>" else ""
        var start = 0
        while (start <= text.length) {
            var end = text.indexOf('\n', start)
            if (end < 0) end = text.length
            sb.append("<a:p><a:pPr algn=\"${algn(align)}\">").append(ln).append("<a:buNone/></a:pPr>")
            var k = start
            while (k < end) {
                val f = per[k]
                var e = k + 1
                while (e < end && per[e] == f) e++
                sb.append("<a:r><a:rPr lang=\"id-ID\" sz=\"$sz\"")
                if (f and TextRuns.BOLD != 0) sb.append(" b=\"1\"")
                if (f and TextRuns.ITALIC != 0) sb.append(" i=\"1\"")
                if (f and TextRuns.UNDERLINE != 0) sb.append(" u=\"sng\"")
                if (f and TextRuns.STRIKE != 0) sb.append(" strike=\"sngStrike\"")
                sb.append(" dirty=\"0\"><a:solidFill>${color(color)}</a:solidFill><a:latin typeface=\"$face\"/><a:cs typeface=\"$face\"/></a:rPr>")
                sb.append("<a:t>").append(esc(text.substring(k, e))).append("</a:t></a:r>")
                k = e
            }
            sb.append("<a:endParaRPr lang=\"id-ID\" sz=\"$sz\" dirty=\"0\"/></a:p>")
            if (end >= text.length) break
            start = end + 1
        }
        return sb.toString()
    }

    private fun text(t: TextItem, c: SlideCtx): String {
        val id = c.nextId++
        val h = runCatching { InkRenderer.layoutFor(t).height.toFloat() }.getOrDefault(t.size * 1.4f)
        t.anim?.let { c.anims.add(id to it); c.textShapes.add(id) }
        return "<p:sp><p:nvSpPr><p:cNvPr id=\"$id\" name=\"Teks $id\"/><p:cNvSpPr txBox=\"1\"/><p:nvPr/></p:nvSpPr>" +
            "<p:spPr>${xfrm(t.x, t.y, t.width, h)}<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom><a:noFill/></p:spPr>" +
            "<p:txBody><a:bodyPr wrap=\"square\" lIns=\"0\" tIns=\"0\" rIns=\"0\" bIns=\"0\" rtlCol=\"0\" anchor=\"t\"><a:spAutoFit/></a:bodyPr><a:lstStyle/>" +
            paragraphs(t.text, t.runs, t.size, t.color, t.font, t.align, t.linePitch) +
            "</p:txBody></p:sp>"
    }

    private fun fill(f: ShapeFill): String = when {
        f.isNone -> "<a:noFill/>"
        f.kind == ShapeFill.SOLID || f.colors.size == 1 -> "<a:solidFill>${color(f.colors[0])}</a:solidFill>"
        else -> {
            val gs = f.colors.indices.joinToString("") { i ->
                "<a:gs pos=\"${((f.stops.getOrElse(i) { i.toFloat() / (f.colors.size - 1) }) * 100000).roundToInt().coerceIn(0, 100000)}\">${color(f.colors[i])}</a:gs>"
            }
            val dir = if (f.kind == ShapeFill.RADIAL) "<a:path path=\"circle\"><a:fillToRect l=\"50000\" t=\"50000\" r=\"50000\" b=\"50000\"/></a:path>"
            else "<a:lin ang=\"${((f.angle % 360 + 360) % 360 * 60000).roundToLong()}\" scaled=\"0\"/>"
            "<a:gradFill rotWithShape=\"1\"><a:gsLst>$gs</a:gsLst>$dir</a:gradFill>"
        }
    }

    private fun geometry(s: ShapeItem): String {
        val g = s.geom
        if (g.preset.isNotEmpty() && PresetGeometry.has(g.preset)) {
            val av = g.adj.split(';').filter { it.contains('=') }.joinToString("") { kv ->
                "<a:gd name=\"${esc(kv.substringBefore('='))}\" fmla=\"val ${kv.substringAfter('=').toLongOrNull() ?: 0}\"/>"
            }
            return "<a:prstGeom prst=\"${esc(g.preset)}\"><a:avLst>$av</a:avLst></a:prstGeom>"
        }
        // Bentuk bebas: jalur dalam ruang 0..100000.
        val sb = StringBuilder("<a:custGeom><a:avLst/><a:gdLst/><a:ahLst/><a:cxnLst/><a:rect l=\"l\" t=\"t\" r=\"r\" b=\"b\"/><a:pathLst>")
        for (p in g.paths) {
            sb.append("<a:path w=\"100000\" h=\"100000\"")
            if (!p.fill) sb.append(" fill=\"none\"")
            if (!p.stroke) sb.append(" stroke=\"0\"")
            sb.append(">")
            var k = 0
            fun pt(): String { val s2 = "<a:pt x=\"${(p.pts[k] * 100000).roundToLong()}\" y=\"${(p.pts[k + 1] * 100000).roundToLong()}\"/>"; k += 2; return s2 }
            for (op in p.ops) {
                when (op) {
                    ShapePath.M -> sb.append("<a:moveTo>").append(pt()).append("</a:moveTo>")
                    ShapePath.L -> sb.append("<a:lnTo>").append(pt()).append("</a:lnTo>")
                    ShapePath.Q -> sb.append("<a:quadBezTo>").append(pt()).append(pt()).append("</a:quadBezTo>")
                    ShapePath.C -> sb.append("<a:cubicBezTo>").append(pt()).append(pt()).append(pt()).append("</a:cubicBezTo>")
                    else -> sb.append("<a:close/>")
                }
            }
            sb.append("</a:path>")
        }
        return sb.append("</a:pathLst></a:custGeom>").toString()
    }

    private fun shape(s: ShapeItem, c: SlideCtx): String {
        val id = c.nextId++
        s.anim?.let { c.anims.add(id to it) }
        val ln = if (s.line == 0 || s.lineWidth <= 0f) "<a:ln><a:noFill/></a:ln>" else {
            val dash = when (s.dash) { 1 -> "<a:prstDash val=\"dash\"/>"; 2 -> "<a:prstDash val=\"sysDot\"/>"; else -> "" }
            val ends = (if (s.head != LineEnd.NONE) "<a:headEnd type=\"${LineEnd.nameOf(s.head)}\"/>" else "") +
                (if (s.tail != LineEnd.NONE) "<a:tailEnd type=\"${LineEnd.nameOf(s.tail)}\"/>" else "")
            "<a:ln w=\"${emu(s.lineWidth)}\"><a:solidFill>${color(s.line)}</a:solidFill>$dash$ends</a:ln>"
        }
        val shadow = if (s.shadow) "<a:effectLst><a:outerShdw blurRad=\"50800\" dist=\"38100\" dir=\"5400000\" algn=\"t\" rotWithShape=\"0\"><a:prstClr val=\"black\"><a:alpha val=\"40000\"/></a:prstClr></a:outerShdw></a:effectLst>" else ""
        val tag = if (s.geom.isLine) "cxnSp" else "sp"
        val nv = if (tag == "cxnSp") "<p:nvCxnSpPr><p:cNvPr id=\"$id\" name=\"Garis $id\"/><p:cNvCxnSpPr/><p:nvPr/></p:nvCxnSpPr>"
        else "<p:nvSpPr><p:cNvPr id=\"$id\" name=\"Bentuk $id\"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>"
        val body = if (tag == "sp") "<p:txBody><a:bodyPr rtlCol=\"0\" anchor=\"ctr\"/><a:lstStyle/><a:p><a:endParaRPr lang=\"id-ID\" dirty=\"0\"/></a:p></p:txBody>" else ""
        return "<p:$tag>$nv<p:spPr>${xfrm(s.x, s.y, s.w, s.h, s.rotation, s.flipH, s.flipV)}${geometry(s)}${fill(s.fill)}$ln$shadow</p:spPr>$body</p:$tag>"
    }

    private fun picture(im: ImageItem, imageDir: File, c: SlideCtx): String? {
        val f = File(imageDir, im.file)
        if (!f.exists() || !im.masks.isNullOrEmpty()) return null
        val ext = f.extension.lowercase().let { if (it == "jpeg") "jpg" else it }
        if (ext !in setOf("png", "jpg", "gif", "bmp")) return null
        val rid = c.image(f.readBytes(), ext)
        val id = c.nextId++
        im.anim?.let { c.anims.add(id to it) }
        val cr = im.crop
        val src = if (cr.isFull) "" else "<a:srcRect l=\"${(cr.l * 100000).roundToInt()}\" t=\"${(cr.t * 100000).roundToInt()}\" r=\"${((1 - cr.r) * 100000).roundToInt()}\" b=\"${((1 - cr.b) * 100000).roundToInt()}\"/>"
        return "<p:pic><p:nvPicPr><p:cNvPr id=\"$id\" name=\"Gambar $id\"/><p:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>" +
            "<p:blipFill><a:blip r:embed=\"$rid\"/>$src<a:stretch><a:fillRect/></a:stretch></p:blipFill>" +
            "<p:spPr>${xfrm(im.x, im.y, im.w, im.h, im.rotation, im.flipH, im.flipV)}<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr></p:pic>"
    }

    private fun table(t: TableItem, c: SlideCtx): String {
        val id = c.nextId++
        t.anim?.let { c.anims.add(id to it) }
        val sb = StringBuilder()
        sb.append("<p:graphicFrame><p:nvGraphicFramePr><p:cNvPr id=\"$id\" name=\"Tabel $id\"/><p:cNvGraphicFramePr><a:graphicFrameLocks noGrp=\"1\"/></p:cNvGraphicFramePr><p:nvPr/></p:nvGraphicFramePr>")
        sb.append("<p:xfrm><a:off x=\"${emu(t.x)}\" y=\"${emu(t.y)}\"/><a:ext cx=\"${emu(t.w)}\" cy=\"${emu(t.h)}\"/></p:xfrm>")
        sb.append("<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/table\"><a:tbl>")
        sb.append("<a:tblPr${if (t.header) " firstRow=\"1\"" else ""}/><a:tblGrid>")
        for (f in t.colFrac) sb.append("<a:gridCol w=\"${emu(f * t.w)}\"/>")
        sb.append("</a:tblGrid>")
        // Sel yang tertutup sel gabungan: hMerge/vMerge.
        val owner = IntArray(t.rows * t.cols) { -1 }
        val spans = t.spans()
        for ((k, sp) in spans.withIndex()) for (r in sp.r until sp.r + sp.rs) for (cc in sp.c until sp.c + sp.cs) owner[r * t.cols + cc] = k
        val line = "<a:solidFill>${color(t.color or 0xFF000000.toInt())}</a:solidFill>"
        val lw = emu(t.style.lineWidth.coerceIn(0.25f, 6f))
        val border = "<a:lnL w=\"$lw\">$line</a:lnL><a:lnR w=\"$lw\">$line</a:lnR><a:lnT w=\"$lw\">$line</a:lnT><a:lnB w=\"$lw\">$line</a:lnB>"
        for (r in 0 until t.rows) {
            sb.append("<a:tr h=\"${emu(t.rowFrac[r] * t.h)}\">")
            for (cc in 0 until t.cols) {
                val k = owner[r * t.cols + cc]
                val sp = spans.getOrNull(k)
                val isOwner = sp != null && sp.r == r && sp.c == cc
                val attrs = when {
                    isOwner -> (if (sp!!.cs > 1) " gridSpan=\"${sp.cs}\"" else "") + (if (sp.rs > 1) " rowSpan=\"${sp.rs}\"" else "")
                    sp != null -> (if (cc > sp.c) " hMerge=\"1\"" else "") + (if (r > sp.r) " vMerge=\"1\"" else "")
                    else -> ""
                }
                val textCell = if (isOwner || sp == null) t.shownCell(r, cc) else ""
                val bold = t.header && r == 0
                val runs = if (bold && textCell.isNotEmpty()) TextRuns.of(intArrayOf(0, textCell.length, TextRuns.BOLD)) else TextRuns.EMPTY
                val fillC = t.cellFills.getOrNull(r * t.cols + cc) ?: 0
                sb.append("<a:tc$attrs><a:txBody><a:bodyPr/><a:lstStyle/>")
                // Huruf putih di sel berwarna gelap (mis. baris judul biru), hitam di sel terang.
                val dark = fillC != 0 && ((fillC shr 16 and 0xFF) * 299 + (fillC shr 8 and 0xFF) * 587 + (fillC and 0xFF) * 114) / 1000 < 140
                sb.append(paragraphs(textCell, runs, t.textSize, if (dark) 0xFFFFFFFF.toInt() else 0xFF1F2430.toInt(), t.font, t.align, 0f))
                sb.append("</a:txBody><a:tcPr marL=\"${emu(InkRenderer.cellPad(t))}\" marR=\"${emu(InkRenderer.cellPad(t))}\" marT=\"45720\" marB=\"45720\">")
                if (t.hasCellLines) {
                    // Garis sel yang diatur sendiri menggantikan garis tabel di sisi itu.
                    fun side(tag: String, e: id.hananote.data.CellEdge?, def: String): String = when {
                        e == null -> def
                        e.width <= 0f -> "<a:$tag w=\"0\"><a:noFill/></a:$tag>"
                        else -> "<a:$tag w=\"${emu(e.width)}\"><a:solidFill>${color(e.color or 0xFF000000.toInt())}</a:solidFill></a:$tag>"
                    }
                    val sp0 = t.spanAt(r, cc)
                    sb.append(side("lnL", t.edgeOverride(false, r, cc), "<a:lnL w=\"$lw\">$line</a:lnL>"))
                    sb.append(side("lnR", t.edgeOverride(false, r, sp0.lastCol + 1).takeIf { sp0.c == cc }, "<a:lnR w=\"$lw\">$line</a:lnR>"))
                    sb.append(side("lnT", t.edgeOverride(true, r, cc), "<a:lnT w=\"$lw\">$line</a:lnT>"))
                    sb.append(side("lnB", t.edgeOverride(true, sp0.lastRow + 1, cc).takeIf { sp0.r == r }, "<a:lnB w=\"$lw\">$line</a:lnB>"))
                } else sb.append(border)
                sb.append(if (fillC != 0) "<a:solidFill>${color(fillC or 0xFF000000.toInt())}</a:solidFill>" else "<a:noFill/>")
                sb.append("</a:tcPr></a:tc>")
            }
            sb.append("</a:tr>")
        }
        sb.append("</a:tbl></a:graphicData></a:graphic></p:graphicFrame>")
        return sb.toString()
    }

    private fun transition(t: SlideTransition): String = when (t) {
        SlideTransition.NONE -> ""
        SlideTransition.FADE -> "<p:transition spd=\"med\"><p:fade/></p:transition>"
        SlideTransition.PUSH -> "<p:transition spd=\"med\"><p:push dir=\"l\"/></p:transition>"
        SlideTransition.COVER -> "<p:transition spd=\"med\"><p:cover dir=\"l\"/></p:transition>"
        SlideTransition.ZOOM -> "<p:transition spd=\"med\"><p:zoom/></p:transition>"
        SlideTransition.FLIP -> "<p:transition spd=\"slow\"><p:split orient=\"vert\" dir=\"out\"/></p:transition>"
    }

    // ---------------------------------------------------------------- animasi masuk

    private fun timing(c: SlideCtx): String {
        if (c.anims.isEmpty()) return ""
        var tid = 3
        val steps = c.anims.groupBy { it.second.order }.toSortedMap()
        val sb = StringBuilder("<p:timing><p:tnLst><p:par><p:cTn id=\"1\" dur=\"indefinite\" restart=\"never\" nodeType=\"tmRoot\"><p:childTnLst>")
        sb.append("<p:seq concurrent=\"1\" nextAc=\"seek\"><p:cTn id=\"2\" dur=\"indefinite\" nodeType=\"mainSeq\"><p:childTnLst>")
        for ((_, list) in steps) {
            sb.append("<p:par><p:cTn id=\"${tid++}\" fill=\"hold\"><p:stCondLst><p:cond delay=\"indefinite\"/></p:stCondLst><p:childTnLst>")
            sb.append("<p:par><p:cTn id=\"${tid++}\" fill=\"hold\"><p:stCondLst><p:cond delay=\"0\"/></p:stCondLst><p:childTnLst>")
            list.forEachIndexed { i, (spid, anim) ->
                val node = if (i == 0) "clickEffect" else "withEffect"
                val (preset, sub) = when (anim.effect) {
                    AnimEffect.APPEAR -> 1 to 0
                    AnimEffect.FADE -> 10 to 0
                    AnimEffect.FLY_LEFT -> 2 to 8
                    AnimEffect.FLY_RIGHT -> 2 to 2
                    AnimEffect.FLY_BOTTOM -> 2 to 4
                    AnimEffect.FLY_TOP -> 2 to 1
                    AnimEffect.WIPE, AnimEffect.WRITE -> 22 to 8
                    AnimEffect.ZOOM, AnimEffect.POP -> 53 to 16
                    AnimEffect.SPIN -> 21 to 1
                }
                sb.append("<p:par><p:cTn id=\"${tid++}\" presetID=\"$preset\" presetClass=\"entr\" presetSubtype=\"$sub\" fill=\"hold\" grpId=\"0\" nodeType=\"$node\">")
                sb.append("<p:stCondLst><p:cond delay=\"0\"/></p:stCondLst><p:childTnLst>")
                sb.append(
                    "<p:set><p:cBhvr><p:cTn id=\"${tid++}\" dur=\"1\" fill=\"hold\"><p:stCondLst><p:cond delay=\"0\"/></p:stCondLst></p:cTn>" +
                        "<p:tgtEl><p:spTgt spid=\"$spid\"/></p:tgtEl><p:attrNameLst><p:attrName>style.visibility</p:attrName></p:attrNameLst></p:cBhvr>" +
                        "<p:to><p:strVal val=\"visible\"/></p:to></p:set>",
                )
                fun tgt() = "<p:tgtEl><p:spTgt spid=\"$spid\"/></p:tgtEl>"
                fun anim2(attr: String, from: String, to: String, dur: Int) =
                    "<p:anim calcmode=\"lin\" valueType=\"num\"><p:cBhvr additive=\"base\"><p:cTn id=\"${tid++}\" dur=\"$dur\" fill=\"hold\"/>${tgt()}" +
                        "<p:attrNameLst><p:attrName>$attr</p:attrName></p:attrNameLst></p:cBhvr><p:tavLst>" +
                        "<p:tav tm=\"0\"><p:val><p:strVal val=\"$from\"/></p:val></p:tav><p:tav tm=\"100000\"><p:val><p:strVal val=\"$to\"/></p:val></p:tav></p:tavLst></p:anim>"
                when (anim.effect) {
                    AnimEffect.APPEAR -> {}
                    AnimEffect.FADE -> sb.append("<p:animEffect transition=\"in\" filter=\"fade\"><p:cBhvr><p:cTn id=\"${tid++}\" dur=\"500\"/>${tgt()}</p:cBhvr></p:animEffect>")
                    AnimEffect.FLY_LEFT -> sb.append(anim2("ppt_x", "0-#ppt_w/2", "#ppt_x", 500)).append(anim2("ppt_y", "#ppt_y", "#ppt_y", 500))
                    AnimEffect.FLY_RIGHT -> sb.append(anim2("ppt_x", "1+#ppt_w/2", "#ppt_x", 500)).append(anim2("ppt_y", "#ppt_y", "#ppt_y", 500))
                    AnimEffect.FLY_BOTTOM -> sb.append(anim2("ppt_x", "#ppt_x", "#ppt_x", 500)).append(anim2("ppt_y", "1+#ppt_h/2", "#ppt_y", 500))
                    AnimEffect.FLY_TOP -> sb.append(anim2("ppt_x", "#ppt_x", "#ppt_x", 500)).append(anim2("ppt_y", "0-#ppt_h/2", "#ppt_y", 500))
                    AnimEffect.WIPE, AnimEffect.WRITE -> sb.append("<p:animEffect transition=\"in\" filter=\"wipe(left)\"><p:cBhvr><p:cTn id=\"${tid++}\" dur=\"500\"/>${tgt()}</p:cBhvr></p:animEffect>")
                    AnimEffect.ZOOM, AnimEffect.POP -> sb.append(anim2("ppt_w", "0", "#ppt_w", 500)).append(anim2("ppt_h", "0", "#ppt_h", 500))
                        .append("<p:animEffect transition=\"in\" filter=\"fade\"><p:cBhvr><p:cTn id=\"${tid++}\" dur=\"500\"/>${tgt()}</p:cBhvr></p:animEffect>")
                    AnimEffect.SPIN -> sb.append("<p:animEffect transition=\"in\" filter=\"wheel(1)\"><p:cBhvr><p:cTn id=\"${tid++}\" dur=\"500\"/>${tgt()}</p:cBhvr></p:animEffect>")
                }
                sb.append("</p:childTnLst></p:cTn></p:par>")
            }
            sb.append("</p:childTnLst></p:cTn></p:par></p:childTnLst></p:cTn></p:par>")
        }
        sb.append("</p:childTnLst></p:cTn><p:prevCondLst><p:cond evt=\"onPrev\" delay=\"0\"><p:tgtEl><p:sldTgt/></p:tgtEl></p:cond></p:prevCondLst>")
        sb.append("<p:nextCondLst><p:cond evt=\"onNext\" delay=\"0\"><p:tgtEl><p:sldTgt/></p:tgtEl></p:cond></p:nextCondLst></p:seq>")
        sb.append("</p:childTnLst></p:cTn></p:par></p:tnLst>")
        val bld = c.anims.map { it.first }.distinct().filter { it in c.textShapes }
        if (bld.isNotEmpty()) sb.append("<p:bldLst>").append(bld.joinToString("") { "<p:bldP spid=\"$it\" grpId=\"0\"/>" }).append("</p:bldLst>")
        sb.append("</p:timing>")
        return sb.toString()
    }

    // ---------------------------------------------------------------- lapisan gambar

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

    // ---------------------------------------------------------------- paket

    private fun writePackage(zip: ZipOutputStream, title: String, slides: List<Pair<String, String>>, media: List<Media>, cx: Long, cy: Long) {
        fun put(name: String, text: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(text.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        val ct = StringBuilder(HEAD + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
        ct.append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
        ct.append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
        ct.append("<Default Extension=\"png\" ContentType=\"image/png\"/><Default Extension=\"jpg\" ContentType=\"image/jpeg\"/>")
        ct.append("<Default Extension=\"gif\" ContentType=\"image/gif\"/><Default Extension=\"bmp\" ContentType=\"image/bmp\"/>")
        ct.append("<Override PartName=\"/ppt/presentation.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml\"/>")
        ct.append("<Override PartName=\"/ppt/slideMasters/slideMaster1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml\"/>")
        ct.append("<Override PartName=\"/ppt/slideLayouts/slideLayout1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml\"/>")
        for (i in slides.indices) ct.append("<Override PartName=\"/ppt/slides/slide${i + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>")
        ct.append("<Override PartName=\"/ppt/theme/theme1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.theme+xml\"/>")
        ct.append("<Override PartName=\"/ppt/presProps.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.presProps+xml\"/>")
        ct.append("<Override PartName=\"/ppt/viewProps.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.viewProps+xml\"/>")
        ct.append("<Override PartName=\"/ppt/tableStyles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.tableStyles+xml\"/>")
        ct.append("<Override PartName=\"/docProps/core.xml\" ContentType=\"application/vnd.openxmlformats-package.core-properties+xml\"/>")
        ct.append("<Override PartName=\"/docProps/app.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.extended-properties+xml\"/>")
        ct.append("</Types>")
        put("[Content_Types].xml", ct.toString())
        val rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        put(
            "_rels/.rels",
            HEAD + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"$rel/officeDocument\" Target=\"ppt/presentation.xml\"/>" +
                "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties\" Target=\"docProps/core.xml\"/>" +
                "<Relationship Id=\"rId3\" Type=\"$rel/extended-properties\" Target=\"docProps/app.xml\"/>" +
                "</Relationships>",
        )
        val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
        put(
            "docProps/core.xml",
            HEAD + "<cp:coreProperties xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\" " +
                "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:dcterms=\"http://purl.org/dc/terms/\" " +
                "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">" +
                "<dc:title>${esc(title)}</dc:title><dc:creator>WInote</dc:creator>" +
                "<dcterms:created xsi:type=\"dcterms:W3CDTF\">$now</dcterms:created>" +
                "<dcterms:modified xsi:type=\"dcterms:W3CDTF\">$now</dcterms:modified></cp:coreProperties>",
        )
        put(
            "docProps/app.xml",
            HEAD + "<Properties xmlns=\"http://schemas.openxmlformats.org/officeDocument/2006/extended-properties\" " +
                "xmlns:vt=\"http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes\"><Application>WInote</Application>" +
                "<Slides>${slides.size}</Slides></Properties>",
        )
        val pres = StringBuilder(HEAD + "<p:presentation $NS saveSubsetFonts=\"1\">")
        pres.append("<p:sldMasterIdLst><p:sldMasterId id=\"2147483648\" r:id=\"rId1\"/></p:sldMasterIdLst><p:sldIdLst>")
        for (i in slides.indices) pres.append("<p:sldId id=\"${256 + i}\" r:id=\"rId${i + 10}\"/>")
        pres.append("</p:sldIdLst><p:sldSz cx=\"$cx\" cy=\"$cy\"/><p:notesSz cx=\"6858000\" cy=\"9144000\"/>")
        pres.append("<p:defaultTextStyle><a:defPPr><a:defRPr lang=\"id-ID\"/></a:defPPr></p:defaultTextStyle></p:presentation>")
        put("ppt/presentation.xml", pres.toString())
        val prels = StringBuilder(HEAD + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
        prels.append("<Relationship Id=\"rId1\" Type=\"$rel/slideMaster\" Target=\"slideMasters/slideMaster1.xml\"/>")
        prels.append("<Relationship Id=\"rId2\" Type=\"$rel/theme\" Target=\"theme/theme1.xml\"/>")
        prels.append("<Relationship Id=\"rId3\" Type=\"$rel/presProps\" Target=\"presProps.xml\"/>")
        prels.append("<Relationship Id=\"rId4\" Type=\"$rel/viewProps\" Target=\"viewProps.xml\"/>")
        prels.append("<Relationship Id=\"rId5\" Type=\"$rel/tableStyles\" Target=\"tableStyles.xml\"/>")
        for (i in slides.indices) prels.append("<Relationship Id=\"rId${i + 10}\" Type=\"$rel/slide\" Target=\"slides/slide${i + 1}.xml\"/>")
        prels.append("</Relationships>")
        put("ppt/_rels/presentation.xml.rels", prels.toString())
        put("ppt/presProps.xml", HEAD + "<p:presentationPr $NS/>")
        put("ppt/viewProps.xml", HEAD + "<p:viewPr $NS><p:normalViewPr><p:restoredLeft sz=\"15620\"/><p:restoredTop sz=\"94660\"/></p:normalViewPr><p:gridSpacing cx=\"76200\" cy=\"76200\"/></p:viewPr>")
        put("ppt/tableStyles.xml", HEAD + "<a:tblStyleLst xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" def=\"{5C22544A-7EE6-4342-B048-85BDC9FD1C3A}\"/>")
        put("ppt/theme/theme1.xml", THEME)
        put("ppt/slideMasters/slideMaster1.xml", MASTER)
        put(
            "ppt/slideMasters/_rels/slideMaster1.xml.rels",
            HEAD + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"$rel/slideLayout\" Target=\"../slideLayouts/slideLayout1.xml\"/>" +
                "<Relationship Id=\"rId2\" Type=\"$rel/theme\" Target=\"../theme/theme1.xml\"/></Relationships>",
        )
        put("ppt/slideLayouts/slideLayout1.xml", LAYOUT)
        put(
            "ppt/slideLayouts/_rels/slideLayout1.xml.rels",
            HEAD + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"$rel/slideMaster\" Target=\"../slideMasters/slideMaster1.xml\"/></Relationships>",
        )
        slides.forEachIndexed { i, (xml, rels) ->
            put("ppt/slides/slide${i + 1}.xml", xml)
            put("ppt/slides/_rels/slide${i + 1}.xml.rels", rels)
        }
        for (m in media) {
            zip.putNextEntry(ZipEntry("ppt/media/${m.name}"))
            zip.write(m.bytes)
            zip.closeEntry()
        }
    }

    private val EMPTY_TREE =
        "<p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>" +
            "<p:grpSpPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/><a:chOff x=\"0\" y=\"0\"/><a:chExt cx=\"0\" cy=\"0\"/></a:xfrm></p:grpSpPr></p:spTree>"

    private val LVL = "<a:lvl1pPr marL=\"0\" algn=\"l\" defTabSz=\"914400\" rtl=\"0\" eaLnBrk=\"1\" latinLnBrk=\"0\" hangingPunct=\"1\">" +
        "<a:defRPr sz=\"1800\" kern=\"1200\"><a:solidFill><a:schemeClr val=\"tx1\"/></a:solidFill><a:latin typeface=\"+mn-lt\"/><a:ea typeface=\"+mn-ea\"/><a:cs typeface=\"+mn-cs\"/></a:defRPr></a:lvl1pPr>"

    private val MASTER = HEAD + "<p:sldMaster $NS><p:cSld><p:bg><p:bgRef idx=\"1001\"><a:schemeClr val=\"bg1\"/></p:bgRef></p:bg>$EMPTY_TREE</p:cSld>" +
        "<p:clrMap bg1=\"lt1\" tx1=\"dk1\" bg2=\"lt2\" tx2=\"dk2\" accent1=\"accent1\" accent2=\"accent2\" accent3=\"accent3\" accent4=\"accent4\" accent5=\"accent5\" accent6=\"accent6\" hlink=\"hlink\" folHlink=\"folHlink\"/>" +
        "<p:sldLayoutIdLst><p:sldLayoutId id=\"2147483649\" r:id=\"rId1\"/></p:sldLayoutIdLst>" +
        "<p:txStyles><p:titleStyle>$LVL</p:titleStyle><p:bodyStyle>$LVL</p:bodyStyle><p:otherStyle>$LVL</p:otherStyle></p:txStyles></p:sldMaster>"

    private val LAYOUT = HEAD + "<p:sldLayout $NS type=\"blank\" preserve=\"1\"><p:cSld name=\"Kosong\">$EMPTY_TREE</p:cSld>" +
        "<p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sldLayout>"

    private val THEME = HEAD + "<a:theme xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" name=\"WInote\"><a:themeElements>" +
        "<a:clrScheme name=\"Office\"><a:dk1><a:sysClr val=\"windowText\" lastClr=\"000000\"/></a:dk1><a:lt1><a:sysClr val=\"window\" lastClr=\"FFFFFF\"/></a:lt1>" +
        "<a:dk2><a:srgbClr val=\"44546A\"/></a:dk2><a:lt2><a:srgbClr val=\"E7E6E6\"/></a:lt2><a:accent1><a:srgbClr val=\"4472C4\"/></a:accent1>" +
        "<a:accent2><a:srgbClr val=\"ED7D31\"/></a:accent2><a:accent3><a:srgbClr val=\"A5A5A5\"/></a:accent3><a:accent4><a:srgbClr val=\"FFC000\"/></a:accent4>" +
        "<a:accent5><a:srgbClr val=\"5B9BD5\"/></a:accent5><a:accent6><a:srgbClr val=\"70AD47\"/></a:accent6><a:hlink><a:srgbClr val=\"0563C1\"/></a:hlink>" +
        "<a:folHlink><a:srgbClr val=\"954F72\"/></a:folHlink></a:clrScheme>" +
        "<a:fontScheme name=\"Office\"><a:majorFont><a:latin typeface=\"Calibri Light\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:majorFont>" +
        "<a:minorFont><a:latin typeface=\"Calibri\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:minorFont></a:fontScheme>" +
        "<a:fmtScheme name=\"Office\"><a:fillStyleLst><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
        "<a:solidFill><a:schemeClr val=\"phClr\"><a:tint val=\"50000\"/></a:schemeClr></a:solidFill>" +
        "<a:solidFill><a:schemeClr val=\"phClr\"><a:shade val=\"80000\"/></a:schemeClr></a:solidFill></a:fillStyleLst>" +
        "<a:lnStyleLst><a:ln w=\"6350\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:ln><a:ln w=\"12700\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:ln>" +
        "<a:ln w=\"19050\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:ln></a:lnStyleLst>" +
        "<a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst>" +
        "<a:bgFillStyleLst><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
        "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme></a:themeElements><a:objectDefaults/><a:extraClrSchemeLst/></a:theme>"
}
