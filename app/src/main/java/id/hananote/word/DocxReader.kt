package id.hananote.word

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pembaca dokumen Word baru (.docx, Office Open XML): paragraf beserta gaya hurufnya, gaya paragraf, daftar
 * berpoin/bernomor, tabel (lebar kolom, sel gabungan, warna sel, garis), gambar, kotak teks, dan ukuran kertas.
 * Header/footer, catatan kaki, dan komentar tidak dibaca.
 */
object DocxReader {
    private const val W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val W_STRICT = "http://purl.oclc.org/ooxml/wordprocessingml/main"
    private const val R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val R_STRICT = "http://purl.oclc.org/ooxml/officeDocument/relationships"
    private const val MAX_ENTRY = 200L * 1024 * 1024
    private const val MAX_TOTAL = 400L * 1024 * 1024

    fun read(bytes: ByteArray): WDoc {
        val parts = unzip(bytes)
        val mainPath = mainPart(parts) ?: "word/document.xml"
        val main = parts[mainPath] ?: throw WordException("Isi dokumen Word tidak ditemukan di berkas ini.")
        val dir = mainPath.substringBeforeLast('/', "")
        val rels = relations(parts, mainPath)
        val doc = runCatching { parse(main) }.getOrElse { throw WordException("Dokumen Word rusak dan tidak bisa dibaca.") }
        val ctx = Ctx(parts, rels, dir)
        ctx.loadTheme(parts["$dir/theme/theme1.xml"] ?: rels.values.firstOrNull { it.endsWith("theme1.xml") }?.let { parts[it] })
        parts[rels.values.firstOrNull { it.endsWith("/styles.xml") } ?: "$dir/styles.xml"]?.let { ctx.loadStyles(it) }
        parts[rels.values.firstOrNull { it.endsWith("/numbering.xml") } ?: "$dir/numbering.xml"]?.let { ctx.loadNumbering(it) }
        val body = doc.w("body") ?: throw WordException("Dokumen Word ini kosong.")
        val blocks = ArrayList<Any>()
        ctx.body(body, blocks)
        val sect = body.w("sectPr")
        val pg = sect?.w("pgSz")
        val mar = sect?.w("pgMar")
        fun tw(e: Element?, a: String, def: Float) = e?.attr(a)?.toFloatOrNull()?.div(20f)?.takeIf { it > 0f } ?: def
        var pw = tw(pg, "w", 612f)
        var ph = tw(pg, "h", 792f)
        if (pg?.attr("orient") == "landscape" && pw < ph) pw = ph.also { ph = pw }
        fun margin(a: String) = (mar?.attr(a)?.toFloatOrNull()?.div(20f) ?: 72f).let { kotlin.math.abs(it) }.coerceIn(0f, minOf(pw, ph) / 3f)
        val base = ctx.paraBase(ctx.defaultPara)
        return WDoc(
            pw.coerceIn(72f, 5000f), ph.coerceIn(72f, 5000f),
            margin("left"), margin("top"), margin("right"), margin("bottom"),
            blocks, base.second.font ?: ctx.minorFont, base.second.size ?: 10f,
        )
    }

    // ---------------- paket zip ----------------

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val out = HashMap<String, ByteArray>()
        var total = 0L
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zin ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val e = zin.nextEntry ?: break
                    if (e.isDirectory) continue
                    val bos = ByteArrayOutputStream()
                    var n: Int
                    var size = 0L
                    while (zin.read(buf).also { n = it } > 0) {
                        size += n
                        total += n
                        if (size > MAX_ENTRY || total > MAX_TOTAL) throw WordException("Dokumen Word terlalu besar.")
                        bos.write(buf, 0, n)
                    }
                    out[e.name.removePrefix("/")] = bos.toByteArray()
                }
            }
        } catch (e: WordException) {
            throw e
        } catch (e: Exception) {
            if (out.isEmpty()) throw WordException("Dokumen Word rusak atau terkunci kata sandi.")
        }
        if (out.containsKey("EncryptedPackage")) throw WordException("Dokumen Word ini dikunci kata sandi.")
        return out
    }

    private fun mainPart(parts: Map<String, ByteArray>): String? {
        val rels = parts["_rels/.rels"] ?: return null
        val root = runCatching { parse(rels) }.getOrNull() ?: return null
        for (k in root.kids()) {
            if (k.localName != "Relationship") continue
            if (k.getAttribute("Type").endsWith("/officeDocument")) return resolve("", k.getAttribute("Target"))
        }
        return null
    }

    /** Hubungan bagian [part]: id → jalur bagian di dalam zip. */
    private fun relations(parts: Map<String, ByteArray>, part: String): Map<String, String> {
        val dir = part.substringBeforeLast('/', "")
        val name = "${if (dir.isEmpty()) "" else "$dir/"}_rels/${part.substringAfterLast('/')}.rels"
        val root = parts[name]?.let { runCatching { parse(it) }.getOrNull() } ?: return emptyMap()
        val out = HashMap<String, String>()
        for (k in root.kids()) {
            if (k.localName != "Relationship" || k.getAttribute("TargetMode") == "External") continue
            out[k.getAttribute("Id")] = resolve(dir, k.getAttribute("Target"))
        }
        return out
    }

    private fun resolve(dir: String, target: String): String {
        val raw = if (target.startsWith("/")) target.removePrefix("/") else if (dir.isEmpty()) target else "$dir/$target"
        val out = ArrayList<String>()
        for (s in raw.split('/')) {
            when (s) {
                "", "." -> Unit
                ".." -> if (out.isNotEmpty()) out.removeAt(out.size - 1)
                else -> out.add(s)
            }
        }
        return out.joinToString("/")
    }

    private fun parse(b: ByteArray): Element {
        val f = DocumentBuilderFactory.newInstance()
        f.isNamespaceAware = true
        runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { f.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { f.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { f.isExpandEntityReferences = false }
        return f.newDocumentBuilder().parse(ByteArrayInputStream(b)).documentElement
    }

    // ---------------- bantuan DOM ----------------

    private fun Node.isW() = this is Element && (namespaceURI == W || namespaceURI == W_STRICT)

    private fun Element.kids(): List<Element> {
        val out = ArrayList<Element>()
        val nl = childNodes
        for (i in 0 until nl.length) (nl.item(i) as? Element)?.let { out.add(it) }
        return out
    }

    private fun Element.w(name: String): Element? = kids().firstOrNull { it.isW() && it.localName == name }

    private fun Element.ws(name: String): List<Element> = kids().filter { it.isW() && it.localName == name }

    /** Atribut w:[name] ("" bila tidak ada). */
    private fun Element.attr(name: String): String =
        (getAttributeNS(W, name) ?: "").ifEmpty { getAttributeNS(W_STRICT, name) ?: "" }.ifEmpty { getAttribute("w:$name") ?: "" }

    private fun Element.rid(name: String): String =
        (getAttributeNS(R, name) ?: "").ifEmpty { getAttributeNS(R_STRICT, name) ?: "" }.ifEmpty { getAttribute("r:$name") ?: "" }

    /** Semua turunan bernama lokal [name] (tanpa memandang namespace). */
    private fun Element.descendants(name: String): List<Element> {
        val out = ArrayList<Element>()
        fun walk(e: Element) {
            for (k in e.kids()) {
                if (k.localName == name) out.add(k)
                walk(k)
            }
        }
        walk(this)
        return out
    }

    /** Sakelar Word (b, i, …): ada tanpa nilai = nyala; "0"/"false"/"off" = mati; null bila tidak ada. */
    private fun onOff(e: Element?): Boolean? {
        e ?: return null
        val v = e.attr("val")
        return !(v == "0" || v == "false" || v == "off")
    }

    private fun color(hex: String): Int? {
        if (hex.isEmpty() || hex == "auto") return null
        val v = hex.toLongOrNull(16) ?: return null
        return (0xFF000000L or (v and 0xFFFFFF)).toInt()
    }

    // ---------------- gaya ----------------

    /** Sifat huruf; null = tidak diatur di tingkat ini. */
    private class RP(
        var b: Boolean? = null,
        var i: Boolean? = null,
        var u: Boolean? = null,
        var s: Boolean? = null,
        var size: Float? = null,
        var color: Int? = null,
        var font: String? = null,
        var hidden: Boolean? = null,
        var caps: Boolean? = null,
    ) {
        fun copy() = RP(b, i, u, s, size, color, font, hidden, caps)
        fun add(o: RP): RP {
            o.b?.let { b = it }; o.i?.let { i = it }; o.u?.let { u = it }; o.s?.let { s = it }
            o.size?.let { size = it }; o.color?.let { color = it }; o.font?.let { font = it }
            o.hidden?.let { hidden = it }; o.caps?.let { caps = it }
            return this
        }
    }

    /** Sifat paragraf; null = tidak diatur di tingkat ini. */
    private class PP(
        var align: Int? = null,
        var left: Float? = null,
        var right: Float? = null,
        var first: Float? = null,
        var before: Float? = null,
        var after: Float? = null,
        var line: Float? = null,
        var lineExact: Float? = null,
        var pageBreak: Boolean? = null,
        var numId: String? = null,
        var ilvl: Int? = null,
        var contextual: Boolean? = null,
    ) {
        fun copy() = PP(align, left, right, first, before, after, line, lineExact, pageBreak, numId, ilvl, contextual)
        fun add(o: PP): PP {
            o.align?.let { align = it }; o.left?.let { left = it }; o.right?.let { right = it }; o.first?.let { first = it }
            o.before?.let { before = it }; o.after?.let { after = it }
            if (o.line != null || o.lineExact != null) { line = o.line; lineExact = o.lineExact }
            o.pageBreak?.let { pageBreak = it }; o.numId?.let { numId = it }; o.ilvl?.let { ilvl = it }
            o.contextual?.let { contextual = it }
            return this
        }
    }

    private class Style(val type: String, val basedOn: String, val pp: PP, val rp: RP, val tblBorders: Element?, val tblPP: PP?, val tblRP: RP?)

    private class Lvl(val start: Int, val fmt: String, val text: String, val pp: PP)

    private class Ctx(val parts: Map<String, ByteArray>, val rels: Map<String, String>, val dir: String) {
        var minorFont = ""
        var majorFont = ""
        val styles = HashMap<String, Style>()
        var defaultPara = ""
        var defaultChar = ""
        val defPP = PP()
        val defRP = RP()
        val abstracts = HashMap<String, HashMap<Int, Lvl>>()
        val nums = HashMap<String, Pair<String, Map<Int, Int>>>()
        val counters = HashMap<String, IntArray>()
        /** Gaya tabel yang sedang dibaca (berlaku untuk paragraf di dalam selnya). */
        var tableStyle: String? = null

        fun loadTheme(b: ByteArray?) {
            val root = b?.let { runCatching { parse(it) }.getOrNull() } ?: return
            for (e in root.descendants("minorFont")) e.kids().firstOrNull { it.localName == "latin" }?.let { minorFont = it.getAttribute("typeface") }
            for (e in root.descendants("majorFont")) e.kids().firstOrNull { it.localName == "latin" }?.let { majorFont = it.getAttribute("typeface") }
        }

        fun loadStyles(b: ByteArray) {
            val root = runCatching { parse(b) }.getOrNull() ?: return
            root.w("docDefaults")?.let { d ->
                d.w("rPrDefault")?.w("rPr")?.let { defRP.add(readRP(it)) }
                d.w("pPrDefault")?.w("pPr")?.let { defPP.add(readPP(it)) }
            }
            for (s in root.ws("style")) {
                val id = s.attr("styleId")
                val type = s.attr("type").ifEmpty { "paragraph" }
                val st = Style(
                    type, s.w("basedOn")?.attr("val").orEmpty(), readPP(s.w("pPr")), readRP(s.w("rPr")),
                    s.w("tblPr")?.w("tblBorders"),
                    if (type == "table") readPP(s.w("pPr")) else null,
                    if (type == "table") readRP(s.w("rPr")) else null,
                )
                styles[id] = st
                if (s.attr("default") == "1" || s.attr("default") == "true") {
                    if (type == "paragraph") defaultPara = id
                    if (type == "character") defaultChar = id
                }
            }
        }

        fun loadNumbering(b: ByteArray) {
            val root = runCatching { parse(b) }.getOrNull() ?: return
            for (a in root.ws("abstractNum")) {
                val lv = HashMap<Int, Lvl>()
                for (l in a.ws("lvl")) {
                    val i = l.attr("ilvl").toIntOrNull() ?: continue
                    lv[i] = Lvl(
                        l.w("start")?.attr("val")?.toIntOrNull() ?: 1,
                        l.w("numFmt")?.attr("val").orEmpty().ifEmpty { "decimal" },
                        l.w("lvlText")?.attr("val").orEmpty(),
                        readPP(l.w("pPr")),
                    )
                }
                abstracts[a.attr("abstractNumId")] = lv
            }
            for (n in root.ws("num")) {
                val over = HashMap<Int, Int>()
                for (o in n.ws("lvlOverride")) {
                    val i = o.attr("ilvl").toIntOrNull() ?: continue
                    o.w("startOverride")?.attr("val")?.toIntOrNull()?.let { over[i] = it }
                }
                nums[n.attr("numId")] = n.w("abstractNumId")?.attr("val").orEmpty() to over
            }
        }

        fun readRP(e: Element?): RP {
            val r = RP()
            e ?: return r
            for (k in e.kids()) {
                if (!k.isW()) continue
                when (k.localName) {
                    "b" -> r.b = onOff(k)
                    "i" -> r.i = onOff(k)
                    "strike", "dstrike" -> r.s = onOff(k)
                    "u" -> r.u = k.attr("val").let { it != "none" && it != "0" && it != "false" }
                    "sz" -> r.size = k.attr("val").toFloatOrNull()?.div(2f)?.takeIf { it > 0f }
                    "color" -> r.color = color(k.attr("val")) ?: if (k.attr("val") == "auto") BLACK else null
                    "rFonts" -> {
                        val f = k.attr("ascii").ifEmpty { k.attr("hAnsi") }.ifEmpty {
                            val th = k.attr("asciiTheme").ifEmpty { k.attr("hAnsiTheme") }
                            when {
                                th.startsWith("major") -> majorFont
                                th.startsWith("minor") -> minorFont
                                else -> ""
                            }
                        }
                        if (f.isNotEmpty()) r.font = f
                    }
                    "vanish", "specVanish", "webHidden" -> r.hidden = onOff(k)
                    "caps", "smallCaps" -> r.caps = onOff(k)
                }
            }
            return r
        }

        fun readPP(e: Element?): PP {
            val p = PP()
            e ?: return p
            for (k in e.kids()) {
                if (!k.isW()) continue
                when (k.localName) {
                    "jc" -> p.align = when (k.attr("val")) {
                        "center" -> WAlign.CENTER
                        "right", "end" -> WAlign.RIGHT
                        "both", "distribute", "lowKashida", "mediumKashida", "highKashida", "thaiDistribute" -> WAlign.JUSTIFY
                        else -> WAlign.LEFT
                    }
                    "ind" -> {
                        (k.attr("left").ifEmpty { k.attr("start") }).toFloatOrNull()?.let { p.left = it / 20f }
                        (k.attr("right").ifEmpty { k.attr("end") }).toFloatOrNull()?.let { p.right = it / 20f }
                        k.attr("firstLine").toFloatOrNull()?.let { p.first = it / 20f }
                        k.attr("hanging").toFloatOrNull()?.let { p.first = -it / 20f }
                    }
                    "spacing" -> {
                        k.attr("before").toFloatOrNull()?.let { p.before = it / 20f }
                        k.attr("after").toFloatOrNull()?.let { p.after = it / 20f }
                        if (k.attr("beforeAutospacing").let { it == "1" || it == "true" }) p.before = 14f
                        if (k.attr("afterAutospacing").let { it == "1" || it == "true" }) p.after = 14f
                        val line = k.attr("line").toFloatOrNull()
                        if (line != null && line > 0f) {
                            when (k.attr("lineRule")) {
                                "exact", "atLeast" -> { p.lineExact = line / 20f; p.line = null }
                                else -> { p.line = line / 240f; p.lineExact = null }
                            }
                        }
                    }
                    "pageBreakBefore" -> p.pageBreak = onOff(k)
                    "contextualSpacing" -> p.contextual = onOff(k)
                    "numPr" -> {
                        k.w("numId")?.attr("val")?.let { p.numId = it }
                        k.w("ilvl")?.attr("val")?.toIntOrNull()?.let { p.ilvl = it }
                    }
                }
            }
            return p
        }

        private fun chain(id: String): List<Style> {
            val out = ArrayList<Style>()
            var cur = id
            val seen = HashSet<String>()
            while (cur.isNotEmpty() && seen.add(cur)) {
                val s = styles[cur] ?: break
                out.add(0, s)
                cur = s.basedOn
            }
            return out
        }

        /** Sifat paragraf dan huruf dari bawaan dokumen, gaya tabel (bila di dalam tabel), lalu gaya paragraf [id]. */
        fun paraBase(id: String): Pair<PP, RP> {
            val pp = defPP.copy()
            val rp = defRP.copy()
            tableStyle?.let { ts -> for (s in chain(ts)) { s.tblPP?.let { pp.add(it) }; s.tblRP?.let { rp.add(it) } } }
            for (s in chain(id.ifEmpty { defaultPara })) { pp.add(s.pp); rp.add(s.rp) }
            return pp to rp
        }

        fun charStyle(id: String): RP {
            val rp = RP()
            for (s in chain(id)) rp.add(s.rp)
            return rp
        }

        fun tableBorders(id: String): Element? = chain(id).lastOrNull { it.tblBorders != null }?.tblBorders

        /** Penanda daftar untuk paragraf bernomor, dan indentasi tingkat daftarnya. */
        fun marker(numId: String, ilvl: Int): Pair<String, PP>? {
            if (numId.isEmpty() || numId == "0") return null
            val (abs, over) = nums[numId] ?: return null
            val lvls = abstracts[abs] ?: return null
            val lvl = lvls[ilvl] ?: return null
            val c = counters.getOrPut(numId) { IntArray(9) { -1 } }
            val lv = ilvl.coerceIn(0, 8)
            c[lv] = if (c[lv] < 0) (over[lv] ?: lvl.start) else c[lv] + 1
            for (k in lv + 1 until 9) c[k] = -1
            val text = when (lvl.fmt) {
                "bullet" -> "• "
                "none" -> ""
                else -> {
                    var t = lvl.text
                    for (k in 0..lv) {
                        val l = lvls[k] ?: continue
                        val n = if (c[k] < 0) (over[k] ?: l.start) else c[k]
                        t = t.replace("%${k + 1}", WordFiles.formatNumber(n, if (k == lv) l.fmt else if (l.fmt == "bullet") "decimal" else l.fmt))
                    }
                    if (t.isBlank()) "" else "$t "
                }
            }
            return text to lvl.pp
        }

        // ---------------- isi dokumen ----------------

        fun body(e: Element, out: MutableList<Any>) {
            for (k in e.kids()) {
                if (!k.isW()) continue
                when (k.localName) {
                    "p" -> paragraph(k, out)
                    "tbl" -> table(k)?.let { out.add(it) }
                    "sdt" -> k.w("sdtContent")?.let { body(it, out) }
                    "customXml", "ins", "smartTag", "moveTo" -> body(k, out)
                }
            }
        }

        /** Satu paragraf; pemisah halaman di tengahnya memecahnya menjadi dua paragraf dengan [WBreak] di antaranya. */
        fun paragraph(p: Element, out: MutableList<Any>) {
            val pPr = p.w("pPr")
            val styleId = pPr?.w("pStyle")?.attr("val").orEmpty().ifEmpty { defaultPara }
            val (pp, paraRP) = paraBase(styleId)
            val direct = readPP(pPr)
            val numId = direct.numId ?: pp.numId
            val ilvl = direct.ilvl ?: pp.ilvl ?: 0
            val list = numId?.let { marker(it, ilvl) }
            list?.second?.let { pp.add(it) }
            pp.add(direct)
            val markRP = paraRP.copy().add(readRP(pPr?.w("rPr")))
            val st = Collector(paraRP)
            inline(p, st)
            val extra = st.extra
            var first = true
            fun emit(runs: List<WRun>, images: List<WImage>) {
                val rs = if (runs.isEmpty()) listOf(run("", markRP)) else runs
                out.add(
                    WPara(
                        rs, pp.align ?: WAlign.LEFT, pp.left ?: 0f, pp.right ?: 0f, pp.first ?: 0f,
                        pp.before ?: 0f, pp.after ?: 0f, pp.line ?: 1f, pp.lineExact ?: 0f,
                        if (first) list?.first?.ifEmpty { null } else null,
                        first && pp.pageBreak == true, images, styleId, pp.contextual == true,
                    ),
                )
                first = false
            }
            // Paragraf yang tanda paragrafnya disembunyikan dan tanpa isi tampak: dilewati.
            val hiddenMark = markRP.hidden == true
            for ((idx, seg) in st.segments.withIndex()) {
                if (seg === BREAK) {
                    out.add(WBreak)
                    continue
                }
                @Suppress("UNCHECKED_CAST")
                val pair = seg as Pair<List<WRun>, List<WImage>>
                val (runs, images) = pair
                val blank = runs.all { it.text.isEmpty() } && images.isEmpty()
                if (hiddenMark && blank) continue
                // Pemisah halaman di akhir paragraf: sisa kosong sesudahnya bukan paragraf baru.
                if (blank && idx > 0 && idx == st.segments.size - 1 && st.segments[idx - 1] === BREAK) continue
                emit(merge(runs), images)
            }
            out.addAll(extra)
            // Batas bagian (section) yang bukan "bersambung": bagian berikutnya mulai di halaman baru.
            pPr?.w("sectPr")?.let { s -> if (s.w("type")?.attr("val") != "continuous") out.add(WBreak) }
        }

        /** Pengumpul isi satu paragraf: potongan teks, gambar, pemisah halaman, dan kotak teks. */
        inner class Collector(val paraRP: RP) {
            val segments = ArrayList<Any>()
            var runs = ArrayList<WRun>()
            var images = ArrayList<WImage>()
            val extra = ArrayList<Any>()
            /** Kode bidang (field): true = sedang di bagian hasil (ditampilkan). */
            val fields = ArrayList<Boolean>()

            init {
                segments.add(runs to images)
            }

            fun visible() = fields.all { it }

            fun pageBreak() {
                segments.add(BREAK)
                runs = ArrayList()
                images = ArrayList()
                segments.add(runs to images)
            }
        }

        fun inline(e: Element, c: Collector) {
            for (k in e.kids()) {
                if (k.isW()) {
                    when (k.localName) {
                        "r" -> run(k, c)
                        "hyperlink", "smartTag", "customXml", "ins", "fldSimple", "bdo", "dir", "moveTo" -> inline(k, c)
                        "sdt" -> k.w("sdtContent")?.let { inline(it, c) }
                    }
                } else if (k.localName == "AlternateContent") {
                    alternate(k, c, c.paraRP)
                } else if (k.localName == "oMath" || k.localName == "oMathPara") {
                    val t = k.descendants("t").joinToString("") { it.textContent ?: "" }
                    if (t.isNotEmpty() && c.visible()) c.runs.add(run(t, c.paraRP))
                }
            }
        }

        fun run(r: Element, c: Collector) {
            val rPr = r.w("rPr")
            val rp = c.paraRP.copy()
            val cs = rPr?.w("rStyle")?.attr("val").orEmpty().ifEmpty { defaultChar }
            if (cs.isNotEmpty()) rp.add(charStyle(cs))
            rp.add(readRP(rPr))
            val hidden = rp.hidden == true
            val sb = StringBuilder()
            fun flush() {
                if (sb.isNotEmpty()) {
                    if (!hidden && c.visible()) c.runs.add(run(if (rp.caps == true) sb.toString().uppercase() else sb.toString(), rp))
                    sb.setLength(0)
                }
            }
            for (k in r.kids()) {
                if (!k.isW()) {
                    if (k.localName == "AlternateContent") { flush(); if (!hidden && c.visible()) alternate(k, c, rp) }
                    continue
                }
                when (k.localName) {
                    "t" -> sb.append(k.textContent ?: "")
                    "tab", "ptab" -> sb.append('\t')
                    "br" -> when (k.attr("type")) {
                        "page" -> { flush(); if (c.visible()) c.pageBreak() }
                        else -> sb.append('\n')
                    }
                    "cr" -> sb.append('\n')
                    "noBreakHyphen" -> sb.append('-')
                    "sym" -> {
                        val code = k.attr("char").toIntOrNull(16) ?: 0
                        sb.append(if (code >= 0xF000 || code == 0) "•" else code.toChar().toString())
                    }
                    "fldChar" -> {
                        flush()
                        when (k.attr("fldCharType")) {
                            "begin" -> c.fields.add(false)
                            "separate" -> if (c.fields.isNotEmpty()) c.fields[c.fields.size - 1] = true
                            "end" -> if (c.fields.isNotEmpty()) c.fields.removeAt(c.fields.size - 1)
                        }
                    }
                    "drawing" -> { flush(); if (!hidden && c.visible()) drawing(k, c) }
                    "pict", "object" -> { flush(); if (!hidden && c.visible()) vml(k, c) }
                }
            }
            flush()
        }

        /** mc:AlternateContent: pakai pilihan pertama; bila tidak menghasilkan apa-apa, pakai cadangannya. */
        fun alternate(ac: Element, c: Collector, rp: RP) {
            val before = c.images.size + c.extra.size
            val choice = ac.kids().firstOrNull { it.localName == "Choice" }
            choice?.let { inlineObjects(it, c) }
            if (c.images.size + c.extra.size == before) ac.kids().firstOrNull { it.localName == "Fallback" }?.let { inlineObjects(it, c) }
        }

        private fun inlineObjects(e: Element, c: Collector) {
            for (k in e.kids()) {
                when (k.localName) {
                    "drawing" -> drawing(k, c)
                    "pict", "object" -> vml(k, c)
                    "r" -> run(k, c)
                    else -> inlineObjects(k, c)
                }
            }
        }

        /** Kotak teks: paragrafnya ikut sebagai paragraf biasa sesudah paragraf ini. */
        private fun textBoxes(e: Element, c: Collector): Boolean {
            val boxes = e.descendants("txbxContent")
            for (b in boxes) body(b, c.extra)
            return boxes.isNotEmpty()
        }

        fun drawing(d: Element, c: Collector) {
            val ext = d.descendants("extent").firstOrNull()
            val w = ext?.getAttribute("cx")?.toFloatOrNull()?.div(12700f) ?: 0f
            val h = ext?.getAttribute("cy")?.toFloatOrNull()?.div(12700f) ?: 0f
            val blip = d.descendants("blip").firstOrNull()
            if (blip != null) {
                image(blip.rid("embed"), w, h)?.let { c.images.add(it); return }
            }
            textBoxes(d, c)
        }

        fun vml(e: Element, c: Collector) {
            val data = e.descendants("imagedata").firstOrNull()
            if (data != null) {
                val shape = data.parentNode as? Element
                val style = shape?.getAttribute("style").orEmpty()
                val (w, h) = vmlSize(style)
                image(data.rid("id").ifEmpty { data.rid("pict") }, w, h)?.let { c.images.add(it); return }
            }
            textBoxes(e, c)
        }

        private fun vmlSize(style: String): Pair<Float, Float> {
            var w = 0f
            var h = 0f
            for (part in style.split(';')) {
                val kv = part.split(':', limit = 2)
                if (kv.size != 2) continue
                val v = length(kv[1].trim())
                when (kv[0].trim().lowercase()) {
                    "width" -> w = v
                    "height" -> h = v
                }
            }
            return w to h
        }

        private fun length(s: String): Float {
            val num = s.takeWhile { it.isDigit() || it == '.' || it == '-' }.toFloatOrNull() ?: return 0f
            return when (s.dropWhile { it.isDigit() || it == '.' || it == '-' }.trim()) {
                "in" -> num * 72f
                "cm" -> num * 72f / 2.54f
                "mm" -> num * 72f / 25.4f
                "px" -> num * 0.75f
                "emu" -> num / 12700f
                else -> num
            }
        }

        private fun image(rid: String, w: Float, h: Float): WImage? {
            if (rid.isEmpty()) return null
            val path = rels[rid] ?: return null
            val bytes = parts[path] ?: return null
            val ext = WordFiles.imageExt(bytes, path.substringAfterLast('.', "")) ?: return null
            return WImage(bytes, ext, w, h)
        }

        // ---------------- tabel ----------------

        fun table(t: Element): WTable? {
            val tblPr = t.w("tblPr")
            val ts = tblPr?.w("tblStyle")?.attr("val").orEmpty()
            val grid = t.w("tblGrid")?.ws("gridCol")?.map { (it.attr("w").toFloatOrNull() ?: 0f) / 20f }.orEmpty()
            val indent = tblPr?.w("tblInd")?.let { if (it.attr("type") == "dxa" || it.attr("type").isEmpty()) it.attr("w").toFloatOrNull()?.div(20f) else null } ?: 0f
            val align = when (tblPr?.w("jc")?.attr("val")) {
                "center" -> WAlign.CENTER
                "right", "end" -> WAlign.RIGHT
                else -> WAlign.LEFT
            }
            val saved = tableStyle
            tableStyle = ts.ifEmpty { null }
            val rows = ArrayList<WRow>()
            var cellBorders = false
            try {
                for (tr in rowsOf(t)) {
                    val trPr = tr.w("trPr")
                    val height = trPr?.w("trHeight")?.attr("val")?.toFloatOrNull()?.div(20f) ?: 0f
                    val skip = trPr?.w("gridBefore")?.attr("val")?.toIntOrNull() ?: 0
                    val cells = ArrayList<WCell>()
                    for (tc in cellsOf(tr)) {
                        val tcPr = tc.w("tcPr")
                        val span = tcPr?.w("gridSpan")?.attr("val")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        val vm = tcPr?.w("vMerge")?.let { if (it.attr("val") == "restart") 1 else 2 } ?: 0
                        val fill = tcPr?.w("shd")?.let { color(it.attr("fill")) } ?: 0
                        if (tcPr?.w("tcBorders")?.kids()?.any { b -> b.attr("val").let { it.isNotEmpty() && it != "none" && it != "nil" } } == true) {
                            cellBorders = true
                        }
                        val paras = ArrayList<Any>()
                        for (k in tc.kids()) {
                            if (!k.isW()) continue
                            when (k.localName) {
                                "p" -> paragraph(k, paras)
                                "tbl" -> table(k)?.let { paras.addAll(flatten(it)) }
                                "sdt" -> k.w("sdtContent")?.let { body(it, paras) }
                            }
                        }
                        val ps = paras.filterIsInstance<WPara>()
                        // Gabung mendatar gaya lama (hMerge): sel lanjutan menambah lebar sel sebelumnya.
                        if (tcPr?.w("hMerge")?.attr("val").let { it != null && it != "restart" } && cells.isNotEmpty()) {
                            val prev = cells.removeAt(cells.size - 1)
                            cells.add(WCell(prev.paras, prev.span + span, prev.vMerge, prev.fill, prev.formula))
                            continue
                        }
                        cells.add(WCell(ps, span, vm, fill, fieldFormula(tc)))
                    }
                    if (cells.isNotEmpty()) rows.add(WRow(cells, height, skip))
                }
            } finally {
                tableStyle = saved
            }
            if (rows.isEmpty()) return null
            val bordersEl = tblPr?.w("tblBorders") ?: tableBorders(ts)
            val borders = if (bordersEl != null) {
                bordersEl.kids().any { b -> b.attr("val").let { it.isNotEmpty() && it != "none" && it != "nil" } }
            } else cellBorders
            return WTable(grid, rows, borders || cellBorders, indent, align)
        }

        /** Rumus kolom isian di sel ({ =SUM(ABOVE) }), sederhana (fldSimple) atau lengkap (fldChar + instrText). */
        private fun fieldFormula(tc: Element): String {
            val instrs = ArrayList<String>()
            for (f in tc.descendants("fldSimple")) instrs.add(f.attr("instr"))
            var cur: StringBuilder? = null
            for (r in tc.descendants("r")) {
                for (k in r.kids()) {
                    when (k.localName) {
                        "fldChar" -> when (k.attr("fldCharType")) {
                            "begin" -> cur = StringBuilder()
                            else -> { cur?.let { instrs.add(it.toString()) }; cur = null }
                        }
                        "instrText" -> cur?.append(k.textContent ?: "")
                    }
                }
            }
            return instrs.map { it.trim() }.firstOrNull { it.startsWith("=") }.orEmpty()
        }

        private fun rowsOf(t: Element): List<Element> {
            val out = ArrayList<Element>()
            for (k in t.kids()) {
                if (!k.isW()) continue
                when (k.localName) {
                    "tr" -> out.add(k)
                    "sdt" -> k.w("sdtContent")?.let { out.addAll(rowsOf(it)) }
                    "customXml", "ins" -> out.addAll(rowsOf(k))
                }
            }
            return out
        }

        private fun cellsOf(tr: Element): List<Element> {
            val out = ArrayList<Element>()
            for (k in tr.kids()) {
                if (!k.isW()) continue
                when (k.localName) {
                    "tc" -> out.add(k)
                    "sdt" -> k.w("sdtContent")?.let { out.addAll(cellsOf(it)) }
                    "customXml", "ins" -> out.addAll(cellsOf(k))
                }
            }
            return out
        }

        /** Tabel di dalam sel: tiap barisnya jadi satu paragraf ("isi | isi | isi"). */
        private fun flatten(t: WTable): List<WPara> = t.rows.map { row ->
            val texts = row.cells.map { cell -> cell.paras.joinToString(" ") { it.text } }
            val base = row.cells.firstOrNull()?.paras?.firstOrNull()?.runs?.firstOrNull()
            WPara(listOf(WRun(texts.joinToString(" | "), size = base?.size ?: 10f, font = base?.font.orEmpty())))
        }

        fun run(text: String, rp: RP) = WRun(
            text, rp.b == true, rp.i == true, rp.u == true, rp.s == true, rp.size ?: 10f, rp.color ?: BLACK, rp.font.orEmpty(),
        )
    }

    private val BREAK = Any()

    /** Potongan berurutan dengan gaya yang sama disatukan. */
    private fun merge(runs: List<WRun>): List<WRun> {
        val out = ArrayList<WRun>()
        for (r in runs) {
            val last = out.lastOrNull()
            if (last != null && last.bold == r.bold && last.italic == r.italic && last.underline == r.underline &&
                last.strike == r.strike && last.size == r.size && last.color == r.color && last.font == r.font
            ) {
                out[out.size - 1] = WRun(last.text + r.text, r.bold, r.italic, r.underline, r.strike, r.size, r.color, r.font)
            } else {
                out.add(r)
            }
        }
        return out
    }
}
