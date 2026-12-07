package id.hananote.slide

import id.hananote.data.LineEnd
import id.hananote.data.ShapeFill
import id.hananote.data.ShapeGeom
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Pembaca presentasi PowerPoint .pptx (juga hasil "Download → PowerPoint" dari Google Slides dan simpanan WPS,
 * Keynote, LibreOffice, DeckCraft). Slide dibaca lengkap dengan pewarisan dari tata letak dan master: posisi
 * placeholder, gaya teks per tingkat, warna tema, latar, dan hiasan master. Hasilnya [PDeck] dalam poin.
 */
object PptxReader {
    private const val EMU = 12700.0
    private const val MAX_TOTAL = 300L * 1024 * 1024

    fun read(bytes: ByteArray): PDeck {
        val pkg = Pkg(bytes)
        val pres = pkg.xml("ppt/presentation.xml") ?: throw SlideException("Berkas ini bukan presentasi PowerPoint (.pptx).")
        val rels = pkg.rels("ppt/presentation.xml")
        val sz = pres.kid("sldSz")
        val cx = sz?.num("cx") ?: 9144000.0
        val cy = sz?.num("cy") ?: 6858000.0
        val r = Reader(pkg, pres)
        val slides = ArrayList<PSlide>()
        pres.kid("sldIdLst")?.kids("sldId")?.forEach { s ->
            val target = rels[s.anyNs("id")]?.target ?: return@forEach
            r.slide(target)?.let { slides.add(it) }
        }
        if (slides.isEmpty()) throw SlideException("Presentasi ini tidak berisi slide.")
        return PDeck((cx / EMU).toFloat(), (cy / EMU).toFloat(), slides).also { it.skipped.putAll(r.skipped) }
    }

    // ================================================================ paket zip

    internal class Rel(val target: String, val type: String, val external: Boolean)

    internal class Pkg(bytes: ByteArray) {
        val parts = HashMap<String, ByteArray>()
        private val xmlCache = HashMap<String, Element?>()
        private val relCache = HashMap<String, Map<String, Rel>>()

        init {
            var total = 0L
            try {
                ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                    while (true) {
                        val e = zip.nextEntry ?: break
                        if (e.isDirectory) continue
                        val bos = ByteArrayOutputStream()
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val k = zip.read(buf)
                            if (k < 0) break
                            total += k
                            if (total > MAX_TOTAL) throw SlideException("Presentasi terlalu besar (isi lebih dari 300 MB).")
                            bos.write(buf, 0, k)
                        }
                        parts[e.name.removePrefix("/")] = bos.toByteArray()
                    }
                }
            } catch (e: SlideException) {
                throw e
            } catch (e: Exception) {
                throw SlideException("Berkas presentasi rusak atau bukan .pptx.")
            }
            if (parts.isEmpty()) throw SlideException("Berkas presentasi rusak atau bukan .pptx.")
        }

        fun xml(path: String): Element? = xmlCache.getOrPut(path) {
            parts[path]?.let { runCatching { Xml.parse(it) }.getOrNull() }
        }

        /** Hubungan bagian [part]: nomor → jalur bagian tujuan (sudah diuraikan dari folder [part]). */
        fun rels(part: String): Map<String, Rel> = relCache.getOrPut(part) {
            val dir = part.substringBeforeLast('/', "")
            val name = part.substringAfterLast('/')
            val root = xml(if (dir.isEmpty()) "_rels/$name.rels" else "$dir/_rels/$name.rels") ?: return@getOrPut emptyMap()
            val m = HashMap<String, Rel>()
            for (r in root.kids("Relationship")) {
                val ext = r.getAttribute("TargetMode") == "External"
                val t = r.getAttribute("Target")
                m[r.getAttribute("Id")] = Rel(if (ext) t else resolve(dir, t), r.getAttribute("Type"), ext)
            }
            m
        }

        private fun resolve(dir: String, target: String): String {
            if (target.startsWith("/")) return target.removePrefix("/")
            val out = ArrayList<String>()
            if (dir.isNotEmpty()) out.addAll(dir.split('/'))
            for (seg in target.split('/')) {
                when (seg) {
                    "", "." -> {}
                    ".." -> if (out.isNotEmpty()) out.removeAt(out.size - 1)
                    else -> out.add(seg)
                }
            }
            return out.joinToString("/")
        }
    }

    // ================================================================ tema dan warna

    internal class Theme(
        val colors: Map<String, Int>,
        val major: String,
        val minor: String,
        val fills: List<Element>,
        val lines: List<Element>,
        val bgFills: List<Element>,
    )

    private val DEFAULT_SCHEME = mapOf(
        "dk1" to 0xFF000000.toInt(), "lt1" to 0xFFFFFFFF.toInt(), "dk2" to 0xFF44546A.toInt(), "lt2" to 0xFFE7E6E6.toInt(),
        "accent1" to 0xFF4472C4.toInt(), "accent2" to 0xFFED7D31.toInt(), "accent3" to 0xFFA5A5A5.toInt(),
        "accent4" to 0xFFFFC000.toInt(), "accent5" to 0xFF5B9BD5.toInt(), "accent6" to 0xFF70AD47.toInt(),
        "hlink" to 0xFF0563C1.toInt(), "folHlink" to 0xFF954F72.toInt(),
    )

    private fun theme(root: Element?): Theme {
        val el = root?.kid("themeElements")
        val colors = HashMap(DEFAULT_SCHEME)
        el?.kid("clrScheme")?.kids()?.forEach { c ->
            val k = c.kids().firstOrNull() ?: return@forEach
            val v = when (k.local()) {
                "srgbClr" -> hex(k.getAttribute("val"))
                "sysClr" -> hex(k.getAttribute("lastClr").ifEmpty { if (k.getAttribute("val") == "window") "FFFFFF" else "000000" })
                else -> null
            }
            if (v != null) colors[c.local()] = v
        }
        val fs = el?.kid("fontScheme")
        val major = fs?.path("majorFont", "latin")?.getAttribute("typeface").orEmpty().ifEmpty { "Calibri Light" }
        val minor = fs?.path("minorFont", "latin")?.getAttribute("typeface").orEmpty().ifEmpty { "Calibri" }
        val fmt = el?.kid("fmtScheme")
        return Theme(
            colors, major, minor,
            fmt?.kid("fillStyleLst")?.kids().orEmpty(),
            fmt?.kid("lnStyleLst")?.kids().orEmpty(),
            fmt?.kid("bgFillStyleLst")?.kids().orEmpty(),
        )
    }

    private fun hex(s: String): Int? = s.takeIf { it.length == 6 }?.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }

    private val PRESET_COLORS = mapOf(
        "black" to 0x000000, "white" to 0xFFFFFF, "red" to 0xFF0000, "green" to 0x008000, "blue" to 0x0000FF,
        "yellow" to 0xFFFF00, "orange" to 0xFFA500, "purple" to 0x800080, "gray" to 0x808080, "grey" to 0x808080,
        "darkGray" to 0xA9A9A9, "lightGray" to 0xD3D3D3, "navy" to 0x000080, "maroon" to 0x800000, "teal" to 0x008080,
        "silver" to 0xC0C0C0, "lime" to 0x00FF00, "cyan" to 0x00FFFF, "magenta" to 0xFF00FF, "brown" to 0xA52A2A,
        "gold" to 0xFFD700, "pink" to 0xFFC0CB, "darkBlue" to 0x00008B, "darkRed" to 0x8B0000, "darkGreen" to 0x006400,
        "lightBlue" to 0xADD8E6, "olive" to 0x808000, "indigo" to 0x4B0082, "violet" to 0xEE82EE,
    )

    /** Warna dengan tema dan peta warna (bg1 → lt1 dan seterusnya) tertentu. */
    internal class Colors(val theme: Theme, val map: Map<String, String>) {
        fun scheme(name: String): Int {
            val key = when (name) {
                "bg1", "tx1", "bg2", "tx2" -> map[name] ?: DEFAULT_MAP[name]!!
                else -> name
            }
            return theme.colors[key] ?: DEFAULT_SCHEME[key] ?: 0xFF000000.toInt()
        }

        /** Unsur warna (srgbClr, schemeClr, …) beserta pengubahnya; [ph] untuk schemeClr phClr. */
        fun color(c: Element, ph: Int? = null): Int? {
            var v = when (c.local()) {
                "srgbClr" -> hex(c.getAttribute("val"))
                "schemeClr" -> if (c.getAttribute("val") == "phClr") ph else scheme(c.getAttribute("val"))
                "sysClr" -> hex(c.getAttribute("lastClr")) ?: if (c.getAttribute("val") == "window") 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
                "prstClr" -> PRESET_COLORS[c.getAttribute("val")]?.let { it or 0xFF000000.toInt() }
                "scrgbClr" -> {
                    fun ch(a: String) = (gammaOut((c.num(a) ?: 0.0) / 100000.0) * 255).toInt().coerceIn(0, 255)
                    (0xFF shl 24) or (ch("r") shl 16) or (ch("g") shl 8) or ch("b")
                }
                "hslClr" -> hsl((c.num("hue") ?: 0.0) / 60000.0, (c.num("sat") ?: 0.0) / 100000.0, (c.num("lum") ?: 0.0) / 100000.0)
                else -> null
            } ?: return null
            for (m in c.kids()) v = modify(v, m)
            return v
        }

        /** Warna pertama di dalam [parent] (mis. solidFill, fontRef). */
        fun inside(parent: Element?, ph: Int? = null): Int? {
            parent ?: return null
            for (k in parent.kids()) color(k, ph)?.let { return it }
            return null
        }
    }

    private val DEFAULT_MAP = mapOf("bg1" to "lt1", "tx1" to "dk1", "bg2" to "lt2", "tx2" to "dk2")

    private fun clrMap(e: Element?): Map<String, String> {
        e ?: return DEFAULT_MAP
        val m = HashMap(DEFAULT_MAP)
        for (k in DEFAULT_MAP.keys) e.getAttribute(k).takeIf { it.isNotEmpty() }?.let { m[k] = it }
        return m
    }

    private fun gammaIn(c: Double) = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    private fun gammaOut(c: Double) = (if (c <= 0.0031308) c * 12.92 else 1.055 * c.pow(1 / 2.4) - 0.055).coerceIn(0.0, 1.0)

    private fun modify(c: Int, m: Element): Int {
        val v = (m.num("val") ?: 0.0) / 100000.0
        val a = c ushr 24
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        fun linear(f: (Double) -> Double): Int {
            fun ch(x: Int) = (gammaOut(f(gammaIn(x / 255.0))) * 255 + 0.5).toInt().coerceIn(0, 255)
            return (a shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
        }
        return when (m.local()) {
            "alpha" -> ((v * 255).toInt().coerceIn(0, 255) shl 24) or (c and 0xFFFFFF)
            "alphaMod" -> (((a * v).toInt().coerceIn(0, 255)) shl 24) or (c and 0xFFFFFF)
            "alphaOff" -> (((a + v * 255).toInt().coerceIn(0, 255)) shl 24) or (c and 0xFFFFFF)
            "tint" -> linear { it * v + (1 - v) }
            "shade" -> linear { it * v }
            "lumMod", "lumOff", "satMod", "satOff", "hueMod", "hueOff" -> {
                val (h, s, l) = toHsl(r, g, b)
                val res = when (m.local()) {
                    "lumMod" -> hsl(h, s, (l * v).coerceIn(0.0, 1.0))
                    "lumOff" -> hsl(h, s, (l + v).coerceIn(0.0, 1.0))
                    "satMod" -> hsl(h, (s * v).coerceIn(0.0, 1.0), l)
                    "satOff" -> hsl(h, (s + v).coerceIn(0.0, 1.0), l)
                    "hueMod" -> hsl((h * v) % 360.0, s, l)
                    else -> hsl((h + (m.num("val") ?: 0.0) / 60000.0) % 360.0, s, l)
                }
                (a shl 24) or (res and 0xFFFFFF)
            }
            "inv" -> (a shl 24) or (0xFFFFFF - (c and 0xFFFFFF))
            "gray" -> {
                val y = (0.299 * r + 0.587 * g + 0.114 * b).toInt().coerceIn(0, 255)
                (a shl 24) or (y shl 16) or (y shl 8) or y
            }
            "comp" -> {
                val (h, s, l) = toHsl(r, g, b)
                (a shl 24) or (hsl((h + 180) % 360, s, l) and 0xFFFFFF)
            }
            else -> c
        }
    }

    private fun toHsl(r: Int, g: Int, b: Int): Triple<Double, Double, Double> {
        val rf = r / 255.0; val gf = g / 255.0; val bf = b / 255.0
        val mx = max(rf, max(gf, bf)); val mn = min(rf, min(gf, bf))
        val l = (mx + mn) / 2
        if (mx == mn) return Triple(0.0, 0.0, l)
        val d = mx - mn
        val s = if (l > 0.5) d / (2 - mx - mn) else d / (mx + mn)
        val h = when (mx) {
            rf -> ((gf - bf) / d + (if (gf < bf) 6 else 0)) * 60
            gf -> ((bf - rf) / d + 2) * 60
            else -> ((rf - gf) / d + 4) * 60
        }
        return Triple(h, s, l)
    }

    private fun hsl(h: Double, s: Double, l: Double): Int {
        fun f(n: Int): Int {
            val k = (n + h / 30) % 12
            val a = s * min(l, 1 - l)
            val v = l - a * max(-1.0, min(k - 3, min(9 - k, 1.0)))
            return (v * 255 + 0.5).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (f(0) shl 16) or (f(8) shl 8) or f(4)
    }

    // ================================================================ gaya teks per tingkat

    private class Lvl {
        var algn: Int? = null
        var marL: Float? = null
        var indent: Float? = null
        var lnPct: Float? = null
        var lnPts: Float? = null
        var befPts: Float? = null
        var befPct: Float? = null
        var aftPts: Float? = null
        var aftPct: Float? = null
        var bu: Int? = null
        var buChar: String? = null
        var buFont: String? = null
        var buScheme: String? = null
        var buStart: Int? = null
        var sz: Float? = null
        var b: Boolean? = null
        var i: Boolean? = null
        var u: Boolean? = null
        var strike: Boolean? = null
        var color: Int? = null
        var font: String? = null

        fun copy(): Lvl = Lvl().also { o ->
            o.algn = algn; o.marL = marL; o.indent = indent; o.lnPct = lnPct; o.lnPts = lnPts
            o.befPts = befPts; o.befPct = befPct; o.aftPts = aftPts; o.aftPct = aftPct
            o.bu = bu; o.buChar = buChar; o.buFont = buFont; o.buScheme = buScheme; o.buStart = buStart
            o.sz = sz; o.b = b; o.i = i; o.u = u; o.strike = strike; o.color = color; o.font = font
        }

        fun para(p: Element?, cs: Colors, th: Theme) {
            p ?: return
            when (p.getAttribute("algn")) {
                "l" -> algn = PAlign.LEFT
                "ctr" -> algn = PAlign.CENTER
                "r" -> algn = PAlign.RIGHT
                "just", "dist", "justLow", "thaiDist" -> algn = PAlign.JUSTIFY
            }
            p.num("marL")?.let { marL = (it / EMU).toFloat() }
            p.num("indent")?.let { indent = (it / EMU).toFloat() }
            for (k in p.kids()) {
                when (k.local()) {
                    "lnSpc" -> {
                        k.kid("spcPct")?.num("val")?.let { lnPct = (it / 100000.0).toFloat(); lnPts = null }
                        k.kid("spcPts")?.num("val")?.let { lnPts = (it / 100.0).toFloat(); lnPct = null }
                    }
                    "spcBef" -> {
                        k.kid("spcPts")?.num("val")?.let { befPts = (it / 100.0).toFloat(); befPct = null }
                        k.kid("spcPct")?.num("val")?.let { befPct = (it / 100000.0).toFloat(); befPts = null }
                    }
                    "spcAft" -> {
                        k.kid("spcPts")?.num("val")?.let { aftPts = (it / 100.0).toFloat(); aftPct = null }
                        k.kid("spcPct")?.num("val")?.let { aftPct = (it / 100000.0).toFloat(); aftPts = null }
                    }
                    "buNone" -> bu = 0
                    "buChar" -> { bu = 1; buChar = k.getAttribute("char") }
                    "buAutoNum" -> { bu = 2; buScheme = k.getAttribute("type"); buStart = k.num("startAt")?.toInt() }
                    "buFont" -> buFont = k.getAttribute("typeface")
                    "defRPr" -> run(k, cs, th)
                }
            }
        }

        fun run(r: Element?, cs: Colors, th: Theme) {
            r ?: return
            r.num("sz")?.let { sz = (it / 100.0).toFloat() }
            r.getAttribute("b").takeIf { it.isNotEmpty() }?.let { b = it == "1" || it == "true" }
            r.getAttribute("i").takeIf { it.isNotEmpty() }?.let { i = it == "1" || it == "true" }
            r.getAttribute("u").takeIf { it.isNotEmpty() }?.let { u = it != "none" }
            r.getAttribute("strike").takeIf { it.isNotEmpty() }?.let { strike = it != "noStrike" }
            for (k in r.kids()) {
                when (k.local()) {
                    "solidFill" -> cs.inside(k)?.let { color = it }
                    "gradFill" -> k.kid("gsLst")?.kids("gs")?.firstOrNull()?.let { gs -> cs.inside(gs)?.let { color = it } }
                    "latin" -> k.getAttribute("typeface").takeIf { it.isNotEmpty() }?.let { font = themeFont(it, th) }
                }
            }
        }
    }

    private fun themeFont(name: String, th: Theme): String = when {
        name.startsWith("+mj") -> th.major
        name.startsWith("+mn") -> th.minor
        else -> name
    }

    /** Gaya sembilan tingkat dari sumber-sumber lstStyle (urut dari yang paling umum). */
    private fun levels(base: Lvl, sources: List<Element?>, cs: Colors, th: Theme): Array<Lvl> {
        val out = Array(9) { base.copy() }
        for (src in sources) {
            src ?: continue
            src.kid("defPPr")?.let { d -> for (l in out) l.para(d, cs, th) }
            for (n in 1..9) src.kid("lvl${n}pPr")?.let { out[n - 1].para(it, cs, th) }
        }
        return out
    }

    private class Body {
        var l = 91440.0 / EMU
        var t = 45720.0 / EMU
        var r = 91440.0 / EMU
        var b = 45720.0 / EMU
        var anchor = PAnchor.TOP
        var wrap = true
        var scale = 1.0
        var lnReduce = 0.0
        var vertical = false

        fun apply(bp: Element?) {
            bp ?: return
            bp.num("lIns")?.let { l = it / EMU }
            bp.num("tIns")?.let { t = it / EMU }
            bp.num("rIns")?.let { r = it / EMU }
            bp.num("bIns")?.let { b = it / EMU }
            when (bp.getAttribute("anchor")) {
                "t" -> anchor = PAnchor.TOP
                "ctr" -> anchor = PAnchor.MIDDLE
                "b" -> anchor = PAnchor.BOTTOM
            }
            when (bp.getAttribute("wrap")) {
                "none" -> wrap = false
                "square" -> wrap = true
            }
            when (bp.getAttribute("vert")) {
                "vert", "vert270", "eaVert", "wordArtVert", "mongolianVert", "wordArtVertRtl" -> vertical = true
                "horz" -> vertical = false
            }
            bp.kid("normAutofit")?.let { na ->
                scale = (na.num("fontScale") ?: 100000.0) / 100000.0
                lnReduce = (na.num("lnSpcReduction") ?: 0.0) / 100000.0
            }
            if (bp.kid("noAutofit") != null || bp.kid("spAutoFit") != null) { scale = 1.0; lnReduce = 0.0 }
        }
    }

    // ================================================================ pembaca slide

    private class Placeholder(val type: String, val idx: String)

    private class Master(
        val path: String,
        val root: Element,
        val theme: Theme,
        val map: Map<String, String>,
    ) {
        val tree: Element? = root.path("cSld", "spTree")
        val phs: List<Element> = tree?.let { placeholders(it) }.orEmpty()
    }

    private class Layout(val path: String, val root: Element, val master: Master) {
        val tree: Element? = root.path("cSld", "spTree")
        val phs: List<Element> = tree?.let { placeholders(it) }.orEmpty()
        val showMaster: Boolean = root.getAttribute("showMasterSp").let { it != "0" && it != "false" }
    }

    private fun placeholders(tree: Element): List<Element> =
        tree.kids().filter { it.local() == "sp" && ph(it) != null } + tree.kids().filter { it.local() == "pic" && ph(it) != null }

    private fun nv(e: Element): Element? = e.kids().firstOrNull { it.local().startsWith("nv") }

    private fun ph(e: Element): Placeholder? {
        val p = nv(e)?.path("nvPr", "ph") ?: return null
        return Placeholder(p.getAttribute("type").ifEmpty { "obj" }, p.getAttribute("idx"))
    }

    /** Nama jenis placeholder di master: judul, isi, atau jenis yang sama. */
    private fun masterType(t: String) = when (t) {
        "ctrTitle", "title" -> "title"
        "obj", "body", "subTitle", "tbl", "chart", "dgm", "media", "clipArt", "pic", "orgChart" -> "body"
        else -> t
    }

    private fun findPh(list: List<Element>, p: Placeholder, byIdx: Boolean): Element? {
        if (byIdx && p.idx.isNotEmpty()) list.firstOrNull { ph(it)?.idx == p.idx }?.let { return it }
        list.firstOrNull { ph(it)?.type == p.type }?.let { return it }
        val mt = masterType(p.type)
        return list.firstOrNull { masterType(ph(it)!!.type) == mt }
    }

    private class Frame(val x: Double, val y: Double, val w: Double, val h: Double, val rot: Double, val flipH: Boolean, val flipV: Boolean)

    private fun xfrm(x: Element?): Frame? {
        x ?: return null
        val off = x.kid("off") ?: return null
        val ext = x.kid("ext") ?: return null
        return Frame(
            off.num("x") ?: 0.0, off.num("y") ?: 0.0, ext.num("cx") ?: 0.0, ext.num("cy") ?: 0.0,
            (x.num("rot") ?: 0.0) / 60000.0, x.getAttribute("flipH") == "1", x.getAttribute("flipV") == "1",
        )
    }

    /** Pemetaan koordinat anak kelompok (grpSp) ke koordinat induknya. */
    private class GroupMap(val off: Frame, val chX: Double, val chY: Double, val chW: Double, val chH: Double) {
        fun map(f: Frame): Frame {
            val sx = if (chW > 0) off.w / chW else 1.0
            val sy = if (chH > 0) off.h / chH else 1.0
            var x = off.x + (f.x - chX) * sx
            var y = off.y + (f.y - chY) * sy
            val w = f.w * sx
            val h = f.h * sy
            var rot = f.rot
            var fh = f.flipH
            var fv = f.flipV
            var cx = x + w / 2
            var cy = y + h / 2
            val gx = off.x + off.w / 2
            val gy = off.y + off.h / 2
            if (off.flipH) { cx = 2 * gx - cx; fh = !fh; rot = -rot }
            if (off.flipV) { cy = 2 * gy - cy; fv = !fv; rot = -rot }
            if (off.rot != 0.0) {
                val a = Math.toRadians(off.rot)
                val dx = cx - gx
                val dy = cy - gy
                cx = gx + dx * cos(a) - dy * sin(a)
                cy = gy + dx * sin(a) + dy * cos(a)
                rot += off.rot
            }
            x = cx - w / 2
            y = cy - h / 2
            return Frame(x, y, w, h, ((rot % 360) + 360) % 360, fh, fv)
        }
    }

    private class Ctx(
        val part: String,
        val rels: Map<String, Rel>,
        val cs: Colors,
        val layout: Layout?,
        val master: Master,
        /** Bagian yang dibaca: 0 slide, 1 tata letak, 2 master. */
        val level: Int,
    )

    private class Reader(val pkg: Pkg, val pres: Element) {
        val skipped = LinkedHashMap<String, Int>()
        private val masters = HashMap<String, Master>()
        private val layouts = HashMap<String, Layout>()
        private val tableStyles: Element? = pkg.xml("ppt/tableStyles.xml")
        private var groupCounter = 0

        fun skip(what: String) { skipped[what] = (skipped[what] ?: 0) + 1 }

        private fun master(path: String): Master = masters.getOrPut(path) {
            val root = pkg.xml(path) ?: throw SlideException("Master slide rusak.")
            val themePath = pkg.rels(path).values.firstOrNull { it.type.endsWith("/theme") }?.target
            Master(path, root, theme(themePath?.let { pkg.xml(it) }), clrMap(root.kid("clrMap")))
        }

        private fun layout(path: String): Layout? = layouts[path] ?: run {
            val root = pkg.xml(path) ?: return null
            val mp = pkg.rels(path).values.firstOrNull { it.type.endsWith("/slideMaster") }?.target ?: return null
            Layout(path, root, master(mp)).also { layouts[path] = it }
        }

        fun slide(path: String): PSlide? {
            val root = pkg.xml(path) ?: return null
            val rels = pkg.rels(path)
            val lay = rels.values.firstOrNull { it.type.endsWith("/slideLayout") }?.target?.let { layout(it) }
            val mas = lay?.master ?: masters.values.firstOrNull() ?: run {
                val mp = pkg.rels("ppt/presentation.xml").values.firstOrNull { it.type.endsWith("/slideMaster") }?.target ?: return null
                master(mp)
            }
            val ovr = root.path("clrMapOvr", "overrideClrMapping") ?: lay?.root?.path("clrMapOvr", "overrideClrMapping")
            val cs = Colors(mas.theme, if (ovr != null) clrMap(ovr) else mas.map)
            val els = ArrayList<PEl>()
            // Hiasan master dan tata letak (bukan placeholder) tampil di bawah isi slide.
            val showMaster = root.getAttribute("showMasterSp").let { it != "0" && it != "false" }
            if (showMaster) {
                if (lay == null || lay.showMaster) {
                    mas.tree?.let { tree(it, Ctx(mas.path, pkg.rels(mas.path), cs, null, mas, 2), emptyList(), els, 0, decoOnly = true) }
                }
                lay?.tree?.let { tree(it, Ctx(lay.path, pkg.rels(lay.path), cs, null, mas, 1), emptyList(), els, 0, decoOnly = true) }
                for (e in els) e.fromMaster = true
            }
            val ctx = Ctx(path, rels, cs, lay, mas, 0)
            root.path("cSld", "spTree")?.let { tree(it, ctx, emptyList(), els, 0, decoOnly = false) }
            val bg = background(root, path, lay, mas, cs)
            return PSlide(
                bg.first, bg.second, bg.third, els, transition(root), anims(root), notes(rels),
                root.getAttribute("show") == "0",
            )
        }

        // ------------------------------------------------------------ latar

        private fun background(root: Element, path: String, lay: Layout?, mas: Master, cs: Colors): Triple<Int, ShapeFill?, PImage?> {
            val sources = listOf(root to path, lay?.root to lay?.path, mas.root to mas.path)
            for ((el, part) in sources) {
                val bg = el?.path("cSld", "bg") ?: continue
                val rels = pkg.rels(part ?: path)
                bg.kid("bgPr")?.let { bp ->
                    val f = fill(bp, cs, null, rels) ?: return@let
                    return result(f)
                }
                bg.kid("bgRef")?.let { br ->
                    val idx = br.num("idx")?.toInt() ?: 0
                    val ph = cs.inside(br)
                    val src = when {
                        idx >= 1001 -> cs.theme.bgFills.getOrNull(idx - 1001)
                        idx >= 1 -> cs.theme.fills.getOrNull(idx - 1)
                        else -> null
                    }
                    if (src != null) {
                        val holder = src.ownerDocument.createElement("x")
                        holder.appendChild(src.cloneNode(true))
                        fill(holder, cs, ph, rels)?.let { return result(it) }
                    }
                    if (ph != null) return Triple(ph, null, null)
                }
            }
            return Triple(cs.scheme("bg1"), null, null)
        }

        private fun result(f: FillR): Triple<Int, ShapeFill?, PImage?> = when {
            f.image != null -> Triple(0xFFFFFFFF.toInt(), null, f.image)
            f.fill.kind == ShapeFill.SOLID -> Triple(f.fill.colors[0], null, null)
            f.fill.isNone -> Triple(0xFFFFFFFF.toInt(), null, null)
            else -> Triple(f.fill.mainColor, f.fill, null)
        }

        // ------------------------------------------------------------ pohon bentuk

        fun tree(tree: Element, c: Ctx, maps: List<GroupMap>, out: MutableList<PEl>, group: Int, decoOnly: Boolean) {
            for (e in tree.kids()) {
                when (e.local()) {
                    "sp", "cxnSp" -> {
                        if (decoOnly && ph(e) != null) continue
                        shape(e, c, maps, group)?.let { out.add(it) }
                    }
                    "pic" -> {
                        if (decoOnly && ph(e) != null) continue
                        picture(e, c, maps)?.let { it.group = group; out.add(it) }
                    }
                    "graphicFrame" -> {
                        if (decoOnly && ph(e) != null) continue
                        frame(e, c, maps, out, group)
                    }
                    "grpSp" -> {
                        val gp = e.kid("grpSpPr")?.kid("xfrm")
                        val f = xfrm(gp)
                        val ch = gp?.kid("chOff")
                        val ce = gp?.kid("chExt")
                        val m = if (f == null) null else GroupMap(f, ch?.num("x") ?: f.x, ch?.num("y") ?: f.y, ce?.num("cx") ?: f.w, ce?.num("cy") ?: f.h)
                        val g = ++groupCounter
                        tree(e, c, if (m == null) maps else listOf(m) + maps, out, if (group != 0) group else g, decoOnly)
                    }
                    "AlternateContent" -> {
                        val pick = e.kid("Fallback")?.takeIf { it.kids().isNotEmpty() } ?: e.kid("Choice")
                        if (pick != null) tree(pick, c, maps, out, group, decoOnly)
                    }
                    "contentPart" -> skip("tulisan tinta")
                }
            }
        }

        private fun place(f: Frame, maps: List<GroupMap>): Frame = maps.fold(f) { acc, m -> m.map(acc) }

        /** Bentuk yang sepadan di tata letak dan master (untuk placeholder), urut dari slide ke master. */
        private fun chain(e: Element, c: Ctx): List<Element> {
            val p = ph(e) ?: return listOf(e)
            val out = arrayListOf(e)
            if (c.level == 0) c.layout?.let { l -> findPh(l.phs, p, true)?.let { out.add(it) } }
            if (c.level <= 1) {
                val lp = out.getOrNull(1)?.let { ph(it) } ?: p
                findPh(c.master.phs, Placeholder(masterType(lp.type), ""), false)?.let { out.add(it) }
            }
            return out
        }

        private fun category(p: Placeholder?): String = when (p?.type) {
            null -> "other"
            "title", "ctrTitle" -> "titleStyle"
            "dt", "ftr", "sldNum", "hdr" -> "otherStyle"
            else -> "bodyStyle"
        }

        fun shape(e: Element, c: Ctx, maps: List<GroupMap>, group: Int): PShape? {
            val chain = chain(e, c)
            val p = ph(e)
            val f0 = chain.firstNotNullOfOrNull { xfrm(it.kid("spPr")?.kid("xfrm")) } ?: return null
            val f = place(f0, maps)
            val spPr = e.kid("spPr")
            val style = e.kid("style")
            val geomSrc = chain.firstNotNullOfOrNull { s -> s.kid("spPr")?.let { it.kid("prstGeom") ?: it.kid("custGeom") } }
            val geom = geometry(geomSrc, f0.w, f0.h)
            // Isi dan garis: dari bentuknya, placeholder induknya, atau gaya bentuk (style) dengan warna temanya.
            var fr: FillR? = null
            for (s in chain) { fr = fill(s.kid("spPr"), c.cs, null, c.rels); if (fr != null) break }
            if (fr == null) fr = styleFill(style, c.cs)
            val ln = chain.firstNotNullOfOrNull { it.kid("spPr")?.kid("ln") }
            val lr = line(ln, style, c.cs)
            val text = textOf(e, chain, p, style, c, f0)
            val fill = fr?.fill ?: ShapeFill.EMPTY
            val visibleFill = !fill.isNone || fr?.image != null
            if (!visibleFill && lr.color == 0 && (text == null || text.isBlank)) return null
            if (geom.paths.isEmpty() && (text == null || text.isBlank)) return null
            val shadow = spPr?.kid("effectLst")?.kid("outerShdw") != null
            return PShape(
                f.x.pt(), f.y.pt(), f.w.pt(), f.h.pt(), f.rot.toFloat(), f.flipH, f.flipV,
                geom, fill, lr.color, lr.width, lr.dash, lr.head, lr.tail, text, fr?.image, shadow,
            ).also {
                it.spid = nv(e)?.kid("cNvPr")?.getAttribute("id").orEmpty()
                it.group = group
            }
        }

        private fun geometry(src: Element?, w: Double, h: Double): ShapeGeom {
            src ?: return ShapeGeom.RECT
            return when (src.local()) {
                "prstGeom" -> {
                    val name = src.getAttribute("prst").ifEmpty { "rect" }
                    PresetGeometry.preset(name, w, h, PresetGeometry.adjustments(src))
                        ?: if (name == "rect") ShapeGeom.RECT else ShapeGeom(name, "", ShapeGeom.RECT.paths)
                }
                else -> PresetGeometry.custom(src, w, h).takeIf { it.paths.isNotEmpty() } ?: ShapeGeom.RECT
            }
        }

        // ------------------------------------------------------------ isi dan garis

        class FillR(val fill: ShapeFill, val image: PImage?)

        /** Isi di dalam [parent] (spPr, bgPr, tcPr, …); null bila tidak disebut (ikut gaya atau induknya). */
        fun fill(parent: Element?, cs: Colors, ph: Int?, rels: Map<String, Rel>): FillR? {
            parent ?: return null
            for (k in parent.kids()) {
                when (k.local()) {
                    "noFill" -> return FillR(ShapeFill.EMPTY, null)
                    "solidFill" -> return FillR(cs.inside(k, ph)?.let { ShapeFill.solid(it) } ?: ShapeFill.EMPTY, null)
                    "gradFill" -> return FillR(gradient(k, cs, ph), null)
                    "pattFill" -> return FillR(cs.inside(k.kid("fgClr"), ph)?.let { ShapeFill.solid(it) } ?: ShapeFill.EMPTY, null)
                    "blipFill" -> {
                        val img = image(k, rels)
                        return FillR(ShapeFill.EMPTY, img)
                    }
                    "grpFill" -> return null
                }
            }
            return null
        }

        private fun gradient(g: Element, cs: Colors, ph: Int?): ShapeFill {
            val stops = g.kid("gsLst")?.kids("gs").orEmpty().mapNotNull { gs ->
                val col = cs.inside(gs, ph) ?: return@mapNotNull null
                ((gs.num("pos") ?: 0.0) / 100000.0).toFloat() to col
            }.sortedBy { it.first }
            if (stops.isEmpty()) return ShapeFill.EMPTY
            if (stops.size == 1) return ShapeFill.solid(stops[0].second)
            val radial = g.kid("path") != null
            val ang = ((g.kid("lin")?.num("ang") ?: 0.0) / 60000.0).toFloat()
            return ShapeFill(
                if (radial) ShapeFill.RADIAL else ShapeFill.LINEAR,
                stops.map { it.second }.toIntArray(), stops.map { it.first }.toFloatArray(), ang,
            )
        }

        private fun styleFill(style: Element?, cs: Colors): FillR? {
            val ref = style?.kid("fillRef") ?: return null
            val idx = ref.num("idx")?.toInt() ?: 0
            if (idx <= 0) return FillR(ShapeFill.EMPTY, null)
            val ph = cs.inside(ref)
            val src = (if (idx >= 1001) cs.theme.bgFills.getOrNull(idx - 1001) else cs.theme.fills.getOrNull(idx - 1))
                ?: return ph?.let { FillR(ShapeFill.solid(it), null) }
            val holder = src.ownerDocument.createElement("x")
            holder.appendChild(src.cloneNode(true))
            return fill(holder, cs, ph, emptyMap()) ?: ph?.let { FillR(ShapeFill.solid(it), null) }
        }

        class LineR(val color: Int, val width: Float, val dash: Int, val head: Int, val tail: Int)

        private fun line(ln: Element?, style: Element?, cs: Colors): LineR {
            val ref = style?.kid("lnRef")
            val refIdx = ref?.num("idx")?.toInt() ?: 0
            val refColor = ref?.let { cs.inside(it) }
            val themeLn = if (refIdx > 0) cs.theme.lines.getOrNull(refIdx - 1) else null
            var color = 0
            var width = 0f
            var dash = 0
            fun read(l: Element, ph: Int?): Boolean {
                var found = false
                l.num("w")?.let { width = (it / EMU).toFloat() }
                for (k in l.kids()) {
                    when (k.local()) {
                        "noFill" -> { color = 0; found = true }
                        "solidFill" -> { color = cs.inside(k, ph) ?: 0; found = true }
                        "gradFill" -> { color = k.kid("gsLst")?.kids("gs")?.firstOrNull()?.let { cs.inside(it, ph) } ?: 0; found = true }
                        "prstDash" -> dash = when (k.getAttribute("val")) {
                            "solid", "" -> 0
                            "dot", "sysDot" -> 2
                            else -> 1
                        }
                    }
                }
                return found
            }
            if (themeLn != null) {
                if (!read(themeLn, refColor)) color = refColor ?: 0
                if (width == 0f) width = 0.75f
            }
            if (ln != null) {
                val had = read(ln, refColor)
                if (!had && themeLn == null && ln.kids().none { it.local().endsWith("Fill") }) {
                    // Garis disebut tanpa warna dan tanpa gaya: tidak tampil.
                }
            }
            if (color != 0 && width <= 0f) width = 0.75f
            val head = LineEnd.of(ln?.kid("headEnd")?.getAttribute("type").orEmpty())
            val tail = LineEnd.of(ln?.kid("tailEnd")?.getAttribute("type").orEmpty())
            return LineR(color, width, dash, head, tail)
        }

        // ------------------------------------------------------------ teks

        private fun textOf(e: Element, chain: List<Element>, p: Placeholder?, style: Element?, c: Ctx, f: Frame): PText? {
            val body = e.kid("txBody") ?: return null
            val th = c.cs.theme
            val base = Lvl().apply {
                sz = 18f; color = c.cs.scheme("tx1"); font = th.minor; b = false; i = false; u = false; strike = false
                algn = PAlign.LEFT; marL = 0f; indent = 0f; bu = 0
            }
            val sources = ArrayList<Element?>()
            if (p != null) {
                c.master.root.path("txStyles", category(p))?.let { sources.add(it) }
                for (s in chain.asReversed()) if (s !== e) sources.add(s.kid("txBody")?.kid("lstStyle"))
            } else {
                sources.add(pres.kid("defaultTextStyle"))
            }
            val lv = levels(base, sources, c.cs, th)
            // Warna dan font dari gaya bentuk (fontRef) mengalahkan gaya teks umum, tapi kalah dari gaya bentuk itu sendiri.
            style?.kid("fontRef")?.let { fr ->
                val col = c.cs.inside(fr)
                for (l in lv) {
                    if (col != null) l.color = col
                    l.font = if (fr.getAttribute("idx") == "major") th.major else th.minor
                }
            }
            body.kid("lstStyle")?.let { ls ->
                ls.kid("defPPr")?.let { d -> for (l in lv) l.para(d, c.cs, th) }
                for (n in 1..9) ls.kid("lvl${n}pPr")?.let { lv[n - 1].para(it, c.cs, th) }
            }
            val bp = Body()
            for (s in chain.asReversed()) bp.apply(s.kid("txBody")?.kid("bodyPr"))
            return paragraphs(body, lv, bp, c.cs, th)
        }

        private fun paragraphs(body: Element, lv: Array<Lvl>, bp: Body, cs: Colors, th: Theme): PText {
            val paras = ArrayList<PPara>()
            val counters = IntArray(9)
            var lastLevel = -1
            for (p in body.kids("p")) {
                val pPr = p.kid("pPr")
                val level = (pPr?.num("lvl")?.toInt() ?: 0).coerceIn(0, 8)
                val st = lv[level].copy()
                st.para(pPr, cs, th)
                val runs = ArrayList<PRun>()
                var end: Lvl? = null
                for (k in p.kids()) {
                    when (k.local()) {
                        "r", "fld" -> {
                            val rs = st.copy().apply { run(k.kid("rPr"), cs, th) }
                            val t = k.kid("t")?.textContent.orEmpty()
                            if (t.isNotEmpty()) runs.add(runOf(t, rs, bp))
                        }
                        "br" -> runs.add(runOf("\n", st.copy().apply { run(k.kid("rPr"), cs, th) }, bp))
                        "endParaRPr" -> end = st.copy().apply { run(k, cs, th) }
                    }
                }
                val hasText = runs.any { it.text.isNotBlank() }
                // Penomoran: dihitung per tingkat, mulai ulang bila tingkat yang lebih rendah muncul lagi.
                if (level < lastLevel) for (k in level + 1 until 9) counters[k] = 0
                lastLevel = level
                val bullet = if (!hasText) "" else when (st.bu) {
                    1 -> bulletChar(st.buChar.orEmpty(), st.buFont.orEmpty())
                    2 -> {
                        if (counters[level] == 0) counters[level] = (st.buStart ?: 1) - 1
                        counters[level]++
                        number(counters[level], st.buScheme.orEmpty())
                    }
                    else -> { counters[level] = 0; "" }
                }
                val dom = runs.filter { it.text.isNotBlank() }.maxByOrNull { it.text.length }
                val ps = end ?: st
                val size = dom?.size ?: ((ps.sz ?: 18f) * bp.scale.toFloat())
                val lnPct = st.lnPct?.let { (it * (1 - bp.lnReduce)).toFloat() } ?: if (bp.lnReduce > 0) (1 - bp.lnReduce).toFloat() else 0f
                paras.add(
                    PPara(
                        runs, st.algn ?: PAlign.LEFT, level, st.marL ?: 0f, st.indent ?: 0f, bullet,
                        st.befPts ?: st.befPct?.let { it * size * 1.2f } ?: 0f,
                        st.aftPts ?: st.aftPct?.let { it * size * 1.2f } ?: 0f,
                        lnPct, st.lnPts ?: 0f, size,
                        dom?.color ?: (ps.color ?: 0xFF000000.toInt()),
                        dom?.font ?: (ps.font ?: th.minor),
                    ),
                )
            }
            return PText(paras, bp.l.toFloat(), bp.t.toFloat(), bp.r.toFloat(), bp.b.toFloat(), bp.anchor, bp.wrap, bp.vertical)
        }

        private fun runOf(t: String, s: Lvl, bp: Body) = PRun(
            t, (s.sz ?: 18f) * bp.scale.toFloat(), s.color ?: 0xFF000000.toInt(), s.b == true, s.i == true, s.u == true,
            s.strike == true, s.font.orEmpty(),
        )

        /** Tanda butir dari font simbol (Wingdings, Symbol) diganti tanda Unicode yang mirip. */
        private fun bulletChar(ch: String, font: String): String {
            val f = font.lowercase()
            if (f.contains("wingdings")) return when (ch) {
                "§" -> "▪"; "Ø" -> "➢"; "ü" -> "✓"; "v" -> "❖"; "q" -> "❑"; "n" -> "■"; "l" -> "●"; "Ÿ" -> "•"
                "o" -> "□"; "w" -> "◆"; "à" -> "→"; "è" -> "➔"
                else -> "•"
            }
            if (f.contains("symbol")) return when (ch) {
                "·" -> "•"; "-" -> "–"
                else -> "•"
            }
            return ch.ifEmpty { "•" }
        }

        private fun number(n: Int, scheme: String): String {
            val core = when {
                scheme.startsWith("alphaLc") -> alpha(n).lowercase()
                scheme.startsWith("alphaUc") -> alpha(n)
                scheme.startsWith("romanLc") -> roman(n).lowercase()
                scheme.startsWith("romanUc") -> roman(n)
                else -> n.toString()
            }
            return when {
                scheme.endsWith("ParenBoth") -> "($core)"
                scheme.endsWith("ParenR") -> "$core)"
                scheme.endsWith("Plain") -> core
                scheme.endsWith("Minus") -> "- $core -"
                else -> "$core."
            }
        }

        private fun alpha(n: Int): String {
            var k = n
            val sb = StringBuilder()
            while (k > 0) { k--; sb.insert(0, ('A' + k % 26)); k /= 26 }
            return sb.toString()
        }

        private fun roman(n: Int): String {
            val v = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
            val s = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
            var k = n.coerceIn(1, 3999)
            val sb = StringBuilder()
            for (i in v.indices) while (k >= v[i]) { sb.append(s[i]); k -= v[i] }
            return sb.toString()
        }

        // ------------------------------------------------------------ gambar

        private fun image(blipFill: Element?, rels: Map<String, Rel>): PImage? {
            val blip = blipFill?.kid("blip") ?: return null
            val rid = blip.anyNs("embed").ifEmpty { return null }
            val target = rels[rid]?.takeIf { !it.external }?.target ?: return null
            val bytes = pkg.parts[target] ?: return null
            val ext = target.substringAfterLast('.', "").lowercase()
            if (ext !in setOf("png", "jpg", "jpeg", "gif", "bmp", "webp")) {
                skip(if (ext == "emf" || ext == "wmf") "gambar EMF/WMF" else "gambar .$ext")
                return null
            }
            return PImage(bytes, ext)
        }

        fun picture(e: Element, c: Ctx, maps: List<GroupMap>): PEl? {
            val chain = chain(e, c)
            val f0 = chain.firstNotNullOfOrNull { xfrm(it.kid("spPr")?.kid("xfrm")) } ?: return null
            val f = place(f0, maps)
            val bf = e.kid("blipFill")
            val img = image(bf, c.rels) ?: return null
            val sr = bf?.kid("srcRect")
            fun pc(a: String) = ((sr?.num(a) ?: 0.0) / 100000.0).toFloat()
            val crop = floatArrayOf(pc("l").coerceIn(0f, 0.99f), pc("t").coerceIn(0f, 0.99f), (1f - pc("r")).coerceIn(0.01f, 1f), (1f - pc("b")).coerceIn(0.01f, 1f))
            if (nv(e)?.path("nvPr")?.kids()?.any { it.local() == "videoFile" || it.local() == "audioFile" } == true) skip("video/suara (gambar sampulnya dipakai)")
            return PPic(f.x.pt(), f.y.pt(), f.w.pt(), f.h.pt(), f.rot.toFloat(), f.flipH, f.flipV, img, crop).also {
                it.spid = nv(e)?.kid("cNvPr")?.getAttribute("id").orEmpty()
            }
        }

        // ------------------------------------------------------------ tabel, grafik, SmartArt

        fun frame(e: Element, c: Ctx, maps: List<GroupMap>, out: MutableList<PEl>, group: Int) {
            val f0 = xfrm(e.kid("xfrm")) ?: chain(e, c).drop(1).firstNotNullOfOrNull { xfrm(it.kid("spPr")?.kid("xfrm")) } ?: return
            val f = place(f0, maps)
            val data = e.path("graphic", "graphicData") ?: return
            val uri = data.getAttribute("uri")
            val spid = nv(e)?.kid("cNvPr")?.getAttribute("id").orEmpty()
            when {
                data.kid("tbl") != null -> table(data.kid("tbl")!!, f, c)?.let { it.spid = spid; it.group = group; out.add(it) }
                uri.endsWith("/chart") || uri.contains("chart") -> {
                    val ch = data.kids().firstOrNull { it.local() == "chart" }?.anyNs("id")?.let { c.rels[it]?.target }?.let { chart(it, f, c) }
                    if (ch != null) out.add(ch.also { it.spid = spid; it.group = group })
                    else {
                        skip("grafik")
                        out.add(PPlaceholder(f.x.pt(), f.y.pt(), f.w.pt(), f.h.pt(), "Grafik").also { it.spid = spid; it.group = group })
                    }
                }
                uri.endsWith("/diagram") -> {
                    if (!diagram(data, f, c, out, group, spid)) {
                        skip("SmartArt")
                        out.add(PPlaceholder(f.x.pt(), f.y.pt(), f.w.pt(), f.h.pt(), "SmartArt").also { it.spid = spid })
                    }
                }
                else -> {
                    // Objek sisipan (OLE): pakai gambar penggantinya bila ada.
                    val pic = data.all("pic").firstOrNull()
                    val img = pic?.let { image(it.kid("blipFill"), c.rels) }
                    if (img != null) out.add(PPic(f.x.pt(), f.y.pt(), f.w.pt(), f.h.pt(), 0f, false, false, img, floatArrayOf(0f, 0f, 1f, 1f)).also { it.spid = spid; it.group = group })
                    else skip("objek sisipan")
                }
            }
        }

        /** Grafik dari bagian chart: jenis, judul, kategori, dan angka tiap deret (dari salinan angka di dalamnya). */
        private fun chart(path: String, f: Frame, c: Ctx): PChart? {
            val root = pkg.xml(path) ?: return null
            val ch = root.kid("chart") ?: return null
            val plot = ch.kid("plotArea") ?: return null
            val types = mapOf(
                "barChart" to "bar", "bar3DChart" to "bar", "lineChart" to "line", "line3DChart" to "line",
                "pieChart" to "pie", "pie3DChart" to "pie", "doughnutChart" to "doughnut", "areaChart" to "area",
                "area3DChart" to "area", "scatterChart" to "line", "radarChart" to "line",
            )
            val group = plot.kids().firstOrNull { it.local() in types } ?: return null
            var kind = types[group.local()]!!
            if (kind == "bar") kind = if (group.kid("barDir")?.getAttribute("val") == "bar") "hbar" else "col"
            val grouping = group.kid("grouping")?.getAttribute("val").orEmpty()
            val stacked = grouping == "stacked" || grouping == "percentStacked"
            fun texts(e: Element?): List<String> {
                val cache = e?.all("strCache")?.firstOrNull() ?: e?.all("numCache")?.firstOrNull() ?: return emptyList()
                val n = cache.kid("ptCount")?.num("val")?.toInt() ?: 0
                val out = MutableList(n) { "" }
                for (pt in cache.kids("pt")) {
                    val i = pt.num("idx")?.toInt() ?: continue
                    while (out.size <= i) out.add("")
                    out[i] = pt.kid("v")?.textContent.orEmpty()
                }
                return out
            }
            val accents = (1..6).map { c.cs.scheme("accent$it") }
            val series = ArrayList<PSeries>()
            val sers = plot.kids().filter { it.local() in types }.flatMap { it.kids("ser") }
            for ((i, ser) in sers.withIndex()) {
                val vals = texts(ser.kid("val") ?: ser.kid("yVal")).map { it.toDoubleOrNull() }
                val col = ser.path("spPr", "solidFill")?.let { c.cs.inside(it) }
                    ?: ser.path("spPr", "ln", "solidFill")?.let { c.cs.inside(it) }
                    ?: accents[i % 6]
                val pts = ArrayList<Int>()
                val dpt = ser.kids("dPt").associate { (it.kid("idx")?.num("val")?.toInt() ?: -1) to it.path("spPr", "solidFill")?.let { s -> c.cs.inside(s) } }
                for (k in vals.indices) pts.add(dpt[k] ?: accents[k % 6])
                series.add(PSeries(texts(ser.kid("tx")).firstOrNull() ?: ser.path("tx", "v")?.textContent.orEmpty(), vals, col, pts))
            }
            if (series.isEmpty()) return null
            val cats = texts(sers.first().kid("cat") ?: sers.first().kid("xVal")).ifEmpty { series.first().values.indices.map { "${it + 1}" } }
            // Judul tertulis; tanpa judul tertulis, grafik satu deret memakai nama deretnya (seperti PowerPoint).
            val written = ch.kid("title")?.all("t")?.joinToString("") { it.textContent }.orEmpty()
            val title = written.ifEmpty {
                if (ch.kid("autoTitleDeleted")?.getAttribute("val") != "1" && series.size == 1) series[0].name else ""
            }
            val sz = root.path("txPr")?.all("defRPr")?.firstOrNull()?.num("sz")?.let { (it / 100).toFloat() } ?: 10f
            return PChart(f.x.pt(), f.y.pt(), f.w.pt(), f.h.pt(), kind, stacked, title, cats, series, ch.kid("legend") != null, sz)
        }

        private fun diagram(data: Element, f: Frame, c: Ctx, out: MutableList<PEl>, group: Int, spid: String): Boolean {
            val ids = data.kid("relIds") ?: return false
            val dm = c.rels[ids.anyNs("dm")]?.target ?: return false
            val dmRoot = pkg.xml(dm) ?: return false
            val relId = dmRoot.all("dataModelExt").firstOrNull()?.getAttribute("relId").orEmpty()
            val drawingPath = c.rels[relId]?.target
                ?: c.rels.values.firstOrNull { it.type.endsWith("/diagramDrawing") }?.target
                ?: return false
            val root = pkg.xml(drawingPath) ?: return false
            val tree = root.kid("spTree") ?: return false
            val m = GroupMap(f, 0.0, 0.0, f.w, f.h)
            val g = if (group != 0) group else ++groupCounter
            val dc = Ctx(drawingPath, pkg.rels(drawingPath), c.cs, null, c.master, 3)
            val before = out.size
            tree(tree, dc, listOf(m), out, g, decoOnly = false)
            for (k in before until out.size) if (out[k].spid.isEmpty()) out[k].spid = spid
            // Animasi SmartArt menyasar bingkainya: semua bagian ikut bingkai.
            for (k in before until out.size) out[k].spid = spid
            return out.size > before
        }

        private fun table(tbl: Element, f: Frame, c: Ctx): PTable? {
            val grid = tbl.kid("tblGrid")?.kids("gridCol")?.map { ((it.num("w") ?: 0.0) / EMU).toFloat() }.orEmpty()
            val trs = tbl.kids("tr")
            if (grid.isEmpty() || trs.isEmpty()) return null
            val cols = grid.size
            val rows = trs.size
            val tp = tbl.kid("tblPr")
            val firstRow = tp?.getAttribute("firstRow") == "1"
            val bandRow = tp?.getAttribute("bandRow") == "1"
            val ts = TableLook(tp?.kid("tableStyleId")?.textContent?.trim().orEmpty(), c.cs)
            val cells = MutableList<PCell?>(rows * cols) { null }
            val merges = ArrayList<IntArray>()
            var border = 0
            var borderW = 0f
            val th = c.cs.theme
            for ((r, tr) in trs.withIndex()) {
                var col = 0
                for (tc in tr.kids("tc")) {
                    if (col >= cols) break
                    val gs = tc.num("gridSpan")?.toInt() ?: 1
                    val rs = tc.num("rowSpan")?.toInt() ?: 1
                    val cont = tc.getAttribute("hMerge") == "1" || tc.getAttribute("vMerge") == "1"
                    if (!cont) {
                        val region = when {
                            firstRow && r == 0 -> "firstRow"
                            bandRow && (r - (if (firstRow) 1 else 0)) % 2 == 0 -> "band1H"
                            else -> "wholeTbl"
                        }
                        val base = Lvl().apply {
                            sz = 18f; color = ts.textColor(region) ?: c.cs.scheme("tx1"); font = th.minor
                            b = ts.bold(region); i = false; u = false; strike = false; algn = PAlign.LEFT; marL = 0f; indent = 0f; bu = 0
                        }
                        val lv = levels(base, listOf(tc.kid("txBody")?.kid("lstStyle")), c.cs, th)
                        val bp = Body()
                        val tcPr = tc.kid("tcPr")
                        val text = tc.kid("txBody")?.let { paragraphs(it, lv, bp, c.cs, th) } ?: PText(emptyList(), 0f, 0f, 0f, 0f, 0, true)
                        val fr = fill(tcPr, c.cs, null, c.rels)
                        val fillColor = when {
                            fr != null -> if (fr.fill.isNone) 0 else fr.fill.mainColor
                            else -> ts.fill(region)
                        }
                        cells[r * cols + col] = PCell(text, fillColor)
                        if (gs > 1 || rs > 1) merges.add(intArrayOf(r, col, rs.coerceAtMost(rows - r), gs.coerceAtMost(cols - col)))
                        if (border == 0) tcPr?.let { p ->
                            for (side in listOf("lnL", "lnT", "lnR", "lnB")) {
                                val l = p.kid(side) ?: continue
                                val col2 = l.kid("solidFill")?.let { c.cs.inside(it) } ?: continue
                                border = col2
                                borderW = ((l.num("w") ?: 12700.0) / EMU).toFloat()
                                break
                            }
                        }
                    }
                    col += if (cont) 1 else gs
                }
            }
            if (border == 0) { border = ts.border(); borderW = 1f }
            val rowH = FloatArray(rows) { ((trs[it].num("h") ?: 0.0) / EMU).toFloat() }
            return PTable(f.x.pt(), f.y.pt(), f.w.pt(), f.h.pt(), grid.toFloatArray(), rowH, cells, merges, border, borderW, firstRow)
        }

        /** Warna gaya tabel (tableStyles.xml), atau gaya bawaan PowerPoint "Medium Style 2 – Accent 1". */
        private inner class TableLook(val id: String, val cs: Colors) {
            private val st: Element? = tableStyles?.kids("tblStyle")?.firstOrNull { it.getAttribute("styleId") == id }

            fun fill(region: String): Int {
                val tc = st?.kid(region)?.kid("tcStyle") ?: st?.kid("wholeTbl")?.kid("tcStyle")
                if (tc != null) {
                    tc.kid("fill")?.let { fill(it, cs, null, emptyMap()) }?.let { return if (it.fill.isNone) 0 else it.fill.mainColor }
                    tc.kid("fillRef")?.let { r -> cs.inside(r)?.let { return it } }
                    if (st?.kid(region) != null) return fill("wholeTbl").takeIf { region != "wholeTbl" } ?: 0
                }
                if (st != null) return 0
                val acc = cs.scheme("accent1")
                return when (region) {
                    "firstRow" -> acc
                    "band1H" -> tint(acc, 0.4)
                    else -> tint(acc, 0.2)
                }
            }

            fun textColor(region: String): Int? {
                val tx = st?.kid(region)?.kid("tcTxStyle")
                if (tx != null) return cs.inside(tx) ?: tx.kid("fontRef")?.let { cs.inside(it) }
                if (st == null && region == "firstRow") return cs.scheme("lt1")
                return null
            }

            fun bold(region: String): Boolean {
                val tx = st?.kid(region)?.kid("tcTxStyle")
                if (tx != null) return tx.getAttribute("b") == "on"
                return st == null && region == "firstRow"
            }

            fun border(): Int {
                val b = st?.kid("wholeTbl")?.path("tcStyle", "tcBdr")
                b?.let { bd ->
                    for (k in bd.kids()) k.path("ln", "solidFill")?.let { s -> cs.inside(s)?.let { return it } }
                }
                return if (st == null) 0xFFFFFFFF.toInt() else 0xFF9AA0A6.toInt()
            }
        }

        private fun tint(c: Int, keep: Double): Int {
            fun ch(x: Int) = (gammaOut(gammaIn(x / 255.0) * keep + (1 - keep)) * 255 + 0.5).toInt().coerceIn(0, 255)
            return (0xFF shl 24) or (ch((c shr 16) and 0xFF) shl 16) or (ch((c shr 8) and 0xFF) shl 8) or ch(c and 0xFF)
        }

        // ------------------------------------------------------------ transisi, animasi, catatan

        private fun transition(root: Element): String {
            fun map(t: Element?): String? {
                t ?: return null
                val k = t.kids().firstOrNull { it.local() != "sndAc" && it.local() != "extLst" } ?: return ""
                return when (k.local()) {
                    "fade", "dissolve", "morph", "prism", "reveal", "shred", "fracture", "crush", "honeycomb", "glitter", "vortex", "ripple", "random", "randomBar", "strips", "checker", "blinds", "circle", "diamond", "plus", "wedge", "wheel", "split", "newsflash" -> if (k.local() == "newsflash") "ZOOM" else "FADE"
                    "push", "wipe", "pan", "conveyor", "ferris" -> "PUSH"
                    "cover", "pull", "doors", "window" -> "COVER"
                    "zoom", "warp", "flythrough" -> "ZOOM"
                    "flip", "gallery", "cube", "box", "orbit", "switch", "flash", "curtains", "wind", "airplane", "origami", "pageCurlDouble", "pageCurlSingle", "peelOff" -> "FLIP"
                    "cut" -> "NONE"
                    else -> "FADE"
                }
            }
            root.kid("transition")?.let { return map(it) ?: "" }
            root.kids("AlternateContent").forEach { ac ->
                val ch = ac.kid("Choice")?.kid("transition")
                val fb = ac.kid("Fallback")?.kid("transition")
                if (ch != null || fb != null) return map(ch) ?: map(fb) ?: ""
            }
            return ""
        }

        private fun anims(root: Element): List<PAnim> {
            val out = ArrayList<PAnim>()
            val timing = root.kid("timing") ?: return out
            val seq = timing.all("cTn").firstOrNull { it.getAttribute("nodeType") == "mainSeq" } ?: return out
            val clicks = seq.kid("childTnLst")?.kids("par").orEmpty()
            for ((i, par) in clicks.withIndex()) {
                for (ctn in par.all("cTn")) {
                    if (ctn.getAttribute("presetClass") != "entr") continue
                    val tgt = ctn.all("spTgt").firstOrNull() ?: continue
                    val pr = tgt.kid("txEl")?.kid("pRg")
                    out.add(
                        PAnim(
                            tgt.getAttribute("spid"), pr?.num("st")?.toInt() ?: -1, pr?.num("end")?.toInt() ?: -1, i + 1,
                            effect(ctn.num("presetID")?.toInt() ?: 10, ctn.num("presetSubtype")?.toInt() ?: 0),
                        ),
                    )
                }
            }
            return out
        }

        private fun effect(id: Int, sub: Int): String = when (id) {
            1 -> "APPEAR"
            2, 12, 42, 47, 7 -> when (sub) {
                1 -> "FLY_TOP"
                2 -> "FLY_RIGHT"
                8 -> "FLY_LEFT"
                else -> "FLY_BOTTOM"
            }
            22, 16, 18, 3, 14 -> "WIPE"
            23, 53, 17, 55 -> "ZOOM"
            25, 26, 37, 52 -> "POP"
            19, 21, 31, 49, 15, 45 -> "SPIN"
            else -> "FADE"
        }

        private fun notes(rels: Map<String, Rel>): String {
            val path = rels.values.firstOrNull { it.type.endsWith("/notesSlide") }?.target ?: return ""
            val root = pkg.xml(path) ?: return ""
            val sp = root.path("cSld", "spTree")?.kids("sp")?.firstOrNull { ph(it)?.type == "body" } ?: return ""
            return sp.kid("txBody")?.kids("p").orEmpty().joinToString("\n") { p -> p.all("t").joinToString("") { it.textContent } }.trim()
        }
    }

    private fun Double.pt(): Float = (this / EMU).toFloat()
}
