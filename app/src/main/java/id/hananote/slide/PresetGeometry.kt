package id.hananote.slide

import id.hananote.data.ShapeGeom
import id.hananote.data.ShapePath
import org.w3c.dom.Element
import java.io.InputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Rumus bentuk DrawingML (PowerPoint): 187 bentuk preset dari definisi standar ECMA-376 (berkas aset
 * geom/preset-shapes.xml) dan bentuk bebas (custGeom). Rumus panduan (gd) dihitung untuk ukuran bentuknya, lalu
 * jalurnya diubah ke koordinat 0..1 ([ShapeGeom]).
 */
object PresetGeometry {
    /** Sumber definisi preset; diisi aplikasi (aset) atau uji. */
    @Volatile var source: (() -> InputStream)? = null

    @Volatile private var defs: Map<String, Element>? = null

    private fun defs(): Map<String, Element> {
        defs?.let { return it }
        synchronized(this) {
            defs?.let { return it }
            val src = source ?: return emptyMap()
            val root = src().use { Xml.parse(it.readBytes()) }
            val m = HashMap<String, Element>()
            for (e in root.kids()) m[e.local()] = e
            defs = m
            return m
        }
    }

    fun has(name: String): Boolean = defs().containsKey(name)

    /** Bentuk preset [name] berukuran [w]×[h] (satuan apa saja, mis. EMU) dengan nilai penyesuai [adj]. */
    fun preset(name: String, w: Double, h: Double, adj: Map<String, Double>): ShapeGeom? {
        val def = defs()[name] ?: return null
        val adjText = adj.entries.sortedBy { it.key }.joinToString(";") { "${it.key}=${it.value.toLong()}" }
        return build(def, name, adjText, w, h, adj)
    }

    /** Bentuk bebas dari unsur custGeom. */
    fun custom(geom: Element, w: Double, h: Double): ShapeGeom = build(geom, "", "", w, h, emptyMap())

    /** Nilai penyesuai dari avLst sebuah prstGeom (mis. adj, adj1). */
    fun adjustments(prstGeom: Element): Map<String, Double> {
        val out = HashMap<String, Double>()
        val av = prstGeom.kid("avLst") ?: return out
        for (gd in av.kids("gd")) {
            val f = gd.getAttribute("fmla").trim().split(Regex("\\s+"))
            if (f.size == 2 && f[0] == "val") f[1].toDoubleOrNull()?.let { out[gd.getAttribute("name")] = it }
        }
        return out
    }

    // ---------------------------------------------------------------- hitung

    private class Ctx(val w: Double, val h: Double) {
        val v = HashMap<String, Double>()

        init {
            val ss = min(w, h)
            val ls = max(w, h)
            v["w"] = w; v["h"] = h; v["t"] = 0.0; v["l"] = 0.0; v["r"] = w; v["b"] = h
            v["hc"] = w / 2; v["vc"] = h / 2; v["ss"] = ss; v["ls"] = ls
            for (d in intArrayOf(2, 3, 4, 5, 6, 8, 10, 12, 32)) { v["wd$d"] = w / d; v["hd$d"] = h / d }
            for (d in intArrayOf(2, 4, 6, 8, 16, 32)) v["ssd$d"] = ss / d
            v["cd2"] = 10800000.0; v["cd4"] = 5400000.0; v["cd8"] = 2700000.0
            v["3cd4"] = 16200000.0; v["3cd8"] = 8100000.0; v["5cd8"] = 13500000.0; v["7cd8"] = 18900000.0
        }

        fun get(s: String): Double = v[s] ?: s.toDoubleOrNull() ?: 0.0

        fun eval(fmla: String): Double {
            val p = fmla.trim().split(Regex("\\s+"))
            if (p.isEmpty()) return 0.0
            fun a(i: Int) = if (i < p.size) get(p[i]) else 0.0
            val x = a(1); val y = a(2); val z = a(3)
            return when (p[0]) {
                "*/" -> if (z == 0.0) 0.0 else x * y / z
                "+-" -> x + y - z
                "+/" -> if (z == 0.0) 0.0 else (x + y) / z
                "?:" -> if (x > 0) y else z
                "abs" -> abs(x)
                "at2" -> deg(atan2(y, x))
                "cat2" -> x * cos(atan2(z, y))
                "cos" -> x * cos(rad(y))
                "max" -> max(x, y)
                "min" -> min(x, y)
                "mod" -> sqrt(x * x + y * y + z * z)
                "pin" -> if (y < x) x else if (y > z) z else y
                "sat2" -> x * sin(atan2(z, y))
                "sin" -> x * sin(rad(y))
                "sqrt" -> sqrt(max(0.0, x))
                "tan" -> x * tan(rad(y))
                "val" -> x
                else -> 0.0
            }
        }

        fun guides(list: Element?) {
            if (list == null) return
            for (gd in list.kids("gd")) v[gd.getAttribute("name")] = eval(gd.getAttribute("fmla"))
        }
    }

    /** Sudut DrawingML (1/60000 derajat) → radian. */
    private fun rad(a: Double) = a / 60000.0 * PI / 180.0
    private fun deg(r: Double) = r * 180.0 / PI * 60000.0

    private fun build(def: Element, preset: String, adjText: String, w0: Double, h0: Double, adj: Map<String, Double>): ShapeGeom {
        // Bentuk selebar/setinggi nol (garis lurus) tetap dihitung dengan ukuran kecil supaya tidak membagi nol.
        val w = if (w0 > 0) w0 else 1.0
        val h = if (h0 > 0) h0 else 1.0
        val c = Ctx(w, h)
        c.guides(def.kid("avLst"))
        for ((k, value) in adj) c.v[k] = value
        c.guides(def.kid("gdLst"))
        val paths = ArrayList<ShapePath>()
        def.kid("pathLst")?.kids("path")?.forEach { p -> path(p, c, w, h)?.let { paths.add(it) } }
        val r = def.kid("rect")
        val tr = if (r == null) floatArrayOf(0f, 0f, 1f, 1f) else floatArrayOf(
            (c.get(r.getAttribute("l")) / w).toFloat(), (c.get(r.getAttribute("t")) / h).toFloat(),
            (c.get(r.getAttribute("r")) / w).toFloat(), (c.get(r.getAttribute("b")) / h).toFloat(),
        )
        return ShapeGeom(preset, adjText, paths, tr)
    }

    private class PathOut(val sx: Double, val sy: Double) {
        val ops = ArrayList<Byte>()
        val pts = ArrayList<Float>()
        var cx = 0.0
        var cy = 0.0
        var startX = 0.0
        var startY = 0.0

        fun pt(x: Double, y: Double) { pts.add((x * sx).toFloat()); pts.add((y * sy).toFloat()) }
        fun move(x: Double, y: Double) { ops.add(ShapePath.M); pt(x, y); cx = x; cy = y; startX = x; startY = y }
        fun line(x: Double, y: Double) { ops.add(ShapePath.L); pt(x, y); cx = x; cy = y }
        fun quad(x1: Double, y1: Double, x: Double, y: Double) { ops.add(ShapePath.Q); pt(x1, y1); pt(x, y); cx = x; cy = y }
        fun cubic(x1: Double, y1: Double, x2: Double, y2: Double, x: Double, y: Double) {
            ops.add(ShapePath.C); pt(x1, y1); pt(x2, y2); pt(x, y); cx = x; cy = y
        }
        fun close() { ops.add(ShapePath.Z); cx = startX; cy = startY }
    }

    private fun path(p: Element, c: Ctx, w: Double, h: Double): ShapePath? {
        // Jalur bisa punya ruang koordinatnya sendiri (w, h); titiknya diskalakan ke kotak bentuk.
        val pw = p.getAttribute("w").toDoubleOrNull()?.takeIf { it > 0 }
        val ph = p.getAttribute("h").toDoubleOrNull()?.takeIf { it > 0 }
        val out = PathOut(if (pw != null) 1.0 / pw else 1.0 / w, if (ph != null) 1.0 / ph else 1.0 / h)
        // Jari-jari busur dihitung di ruang jalur juga.
        for (cmd in p.kids()) {
            val pts = cmd.kids("pt").map { c.get(it.getAttribute("x")) to c.get(it.getAttribute("y")) }
            when (cmd.local()) {
                "moveTo" -> pts.firstOrNull()?.let { out.move(it.first, it.second) }
                "lnTo" -> pts.firstOrNull()?.let { out.line(it.first, it.second) }
                "quadBezTo" -> if (pts.size >= 2) out.quad(pts[0].first, pts[0].second, pts[1].first, pts[1].second)
                "cubicBezTo" -> if (pts.size >= 3) out.cubic(pts[0].first, pts[0].second, pts[1].first, pts[1].second, pts[2].first, pts[2].second)
                "arcTo" -> arc(
                    out, c.get(cmd.getAttribute("wR")), c.get(cmd.getAttribute("hR")),
                    c.get(cmd.getAttribute("stAng")), c.get(cmd.getAttribute("swAng")),
                )
                "close" -> out.close()
            }
        }
        if (out.ops.isEmpty()) return null
        val fillAttr = p.getAttribute("fill")
        val shade = when (fillAttr) {
            "lighten" -> ShapePath.SHADE_LIGHTEN
            "lightenLess" -> ShapePath.SHADE_LIGHTEN_LESS
            "darken" -> ShapePath.SHADE_DARKEN
            "darkenLess" -> ShapePath.SHADE_DARKEN_LESS
            else -> ShapePath.SHADE_NONE
        }
        val stroke = p.getAttribute("stroke").let { it != "0" && it != "false" }
        return ShapePath(out.ops.toByteArray(), out.pts.toFloatArray(), fillAttr != "none", stroke, shade)
    }

    /**
     * arcTo: titik sekarang ada di elips berjari-jari [rx]×[ry] pada sudut tampak [st]; busur berjalan sejauh [sw]
     * (sudut 1/60000 derajat, searah jarum jam). Busur dipecah jadi kurva kubik per seperempat lingkaran.
     */
    private fun arc(out: PathOut, rx: Double, ry: Double, st: Double, sw: Double) {
        if (rx <= 0 || ry <= 0) { return }
        val a0 = rad(st)
        val a1 = rad(st + sw)
        val t0 = param(a0, rx, ry)
        val t1 = param(a1, rx, ry)
        val sweep = t1 - t0
        val cx = out.cx - rx * cos(t0)
        val cy = out.cy - ry * sin(t0)
        val n = max(1, ceil(abs(sweep) / (PI / 2) - 1e-9).toInt())
        val step = sweep / n
        val k = 4.0 / 3.0 * tan(step / 4)
        var t = t0
        for (i in 0 until n) {
            val tn = t + step
            val x1 = cx + rx * (cos(t) - k * sin(t))
            val y1 = cy + ry * (sin(t) + k * cos(t))
            val x2 = cx + rx * (cos(tn) + k * sin(tn))
            val y2 = cy + ry * (sin(tn) - k * cos(tn))
            out.cubic(x1, y1, x2, y2, cx + rx * cos(tn), cy + ry * sin(tn))
            t = tn
        }
    }

    /** Sudut tampak → sudut parameter elips, diluruskan supaya dekat dengan sudut tampaknya (bisa lebih dari 360°). */
    private fun param(a: Double, rx: Double, ry: Double): Double {
        val t = atan2(rx * sin(a), ry * cos(a))
        return t + 2 * PI * round((a - t) / (2 * PI))
    }
}

/** Alat bantu XML DOM tanpa namespace: nama unsur dibandingkan tanpa awalan. */
internal object Xml {
    fun parse(b: ByteArray): Element {
        val f = javax.xml.parsers.DocumentBuilderFactory.newInstance()
        f.isNamespaceAware = false
        runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { f.isExpandEntityReferences = false }
        return f.newDocumentBuilder().parse(java.io.ByteArrayInputStream(b)).documentElement
    }
}

internal fun Element.local(): String = tagName.substringAfter(':')

internal fun Element.kids(): List<Element> {
    val out = ArrayList<Element>()
    var n: org.w3c.dom.Node? = firstChild
    while (n != null) {
        if (n is Element) out.add(n)
        n = n.nextSibling
    }
    return out
}

internal fun Element.kids(name: String): List<Element> = kids().filter { it.local() == name }

internal fun Element.kid(name: String): Element? {
    var n: org.w3c.dom.Node? = firstChild
    while (n != null) {
        if (n is Element && n.local() == name) return n
        n = n.nextSibling
    }
    return null
}

/** Turunan menurut jalur nama, mis. path("spPr", "xfrm", "off"). */
internal fun Element.path(vararg names: String): Element? {
    var e: Element = this
    for (n in names) e = e.kid(n) ?: return null
    return e
}

/** Semua turunan bernama [name] di kedalaman berapa pun, urut dokumen. */
internal fun Element.all(name: String): List<Element> {
    val out = ArrayList<Element>()
    fun walk(e: Element) {
        for (k in e.kids()) {
            if (k.local() == name) out.add(k)
            walk(k)
        }
    }
    walk(this)
    return out
}

/** Atribut sebagai angka; null bila tidak ada. */
internal fun Element.num(name: String): Double? = getAttribute(name).takeIf { it.isNotEmpty() }?.toDoubleOrNull()

/** Atribut dengan nama berawalan namespace apa pun (mis. r:embed, r:id). */
internal fun Element.anyNs(name: String): String {
    val a = attributes
    for (i in 0 until a.length) if (a.item(i).nodeName.endsWith(":$name")) return a.item(i).nodeValue
    for (i in 0 until a.length) if (a.item(i).nodeName == name) return a.item(i).nodeValue
    return ""
}
