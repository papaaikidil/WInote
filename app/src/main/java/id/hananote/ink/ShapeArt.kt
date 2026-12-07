package id.hananote.ink

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import id.hananote.data.LineEnd
import id.hananote.data.ShapeFill
import id.hananote.data.ShapeGeom
import id.hananote.data.ShapeItem
import id.hananote.data.ShapePath
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** Menggambar bentuk ala PowerPoint ([ShapeItem]): isi warna/gradasi, garis tepi, putus-putus, dan ujung panah. */
object ShapeArt {
    private val tmp = ThreadLocal.withInitial { Path() }

    /** Jalur [p] di kotak (l, t, w, h), dibalik bila perlu. */
    fun path(p: ShapePath, l: Float, t: Float, w: Float, h: Float, flipH: Boolean, flipV: Boolean, out: Path): Path {
        out.reset()
        var k = 0
        val pts = p.pts
        fun x(i: Int) = if (flipH) l + (1f - pts[i]) * w else l + pts[i] * w
        fun y(i: Int) = if (flipV) t + (1f - pts[i + 1]) * h else t + pts[i + 1] * h
        for (op in p.ops) {
            when (op) {
                ShapePath.M -> { out.moveTo(x(k), y(k)); k += 2 }
                ShapePath.L -> { out.lineTo(x(k), y(k)); k += 2 }
                ShapePath.Q -> { out.quadTo(x(k), y(k), x(k + 2), y(k + 2)); k += 4 }
                ShapePath.C -> { out.cubicTo(x(k), y(k), x(k + 2), y(k + 2), x(k + 4), y(k + 4)); k += 6 }
                else -> out.close()
            }
        }
        return out
    }

    fun draw(c: Canvas, item: ShapeItem, paint: Paint) {
        val l = item.x
        val t = item.y
        val w = item.w
        val h = item.h
        val path = tmp.get()!!
        if (item.shadow && !item.fill.isNone) {
            paint.reset()
            paint.isAntiAlias = true
            paint.style = Paint.Style.FILL
            paint.color = 0x2E000000
            for (p in item.geom.paths) if (p.fill) c.drawPath(path(p, l + 2.2f, t + 3f, w, h, item.flipH, item.flipV, path), paint)
        }
        for (p in item.geom.paths) {
            path(p, l, t, w, h, item.flipH, item.flipV, path)
            if (p.fill && !item.fill.isNone) {
                paint.reset()
                paint.isAntiAlias = true
                paint.style = Paint.Style.FILL
                applyFill(paint, item.fill, l, t, w, h, p.shade)
                c.drawPath(path, paint)
                paint.shader = null
            }
            if (p.stroke && item.line != 0 && item.lineWidth > 0f) {
                strokePaint(paint, item)
                c.drawPath(path, paint)
                paint.pathEffect = null
            }
        }
        if ((item.head != LineEnd.NONE || item.tail != LineEnd.NONE) && item.line != 0) drawEnds(c, item, paint)
    }

    private fun strokePaint(paint: Paint, item: ShapeItem) {
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.color = item.line
        paint.strokeWidth = item.lineWidth
        paint.strokeJoin = Paint.Join.ROUND
        val lw = max(item.lineWidth, 0.5f)
        when (item.dash) {
            1 -> paint.pathEffect = DashPathEffect(floatArrayOf(lw * 4f, lw * 3f), 0f)
            2 -> { paint.strokeCap = Paint.Cap.ROUND; paint.pathEffect = DashPathEffect(floatArrayOf(0.01f, lw * 2.2f), 0f) }
        }
    }

    private fun applyFill(paint: Paint, f: ShapeFill, l: Float, t: Float, w: Float, h: Float, shade: Int) {
        when (f.kind) {
            ShapeFill.SOLID -> paint.color = shaded(f.colors[0], shade)
            ShapeFill.LINEAR, ShapeFill.RADIAL -> {
                val cols = IntArray(f.colors.size) { shaded(f.colors[it], shade) }
                val stops = if (f.stops.size == cols.size) f.stops else null
                paint.shader = if (f.kind == ShapeFill.RADIAL) {
                    RadialGradient(l + w / 2f, t + h / 2f, max(1f, hypot(w, h) / 2f), cols, stops, Shader.TileMode.CLAMP)
                } else {
                    val a = Math.toRadians(f.angle.toDouble())
                    val dx = cos(a).toFloat()
                    val dy = sin(a).toFloat()
                    val half = (abs(w * dx) + abs(h * dy)) / 2f
                    val cx = l + w / 2f
                    val cy = t + h / 2f
                    LinearGradient(cx - dx * half, cy - dy * half, cx + dx * half, cy + dy * half, cols, stops, Shader.TileMode.CLAMP)
                }
                paint.color = 0xFF000000.toInt()
            }
        }
    }

    /** Sisi bentuk tiga dimensi: lebih terang atau lebih gelap dari warna isinya. */
    private fun shaded(c: Int, shade: Int): Int {
        val k = when (shade) {
            ShapePath.SHADE_LIGHTEN -> 1.4f
            ShapePath.SHADE_LIGHTEN_LESS -> 1.2f
            ShapePath.SHADE_DARKEN -> 0.6f
            ShapePath.SHADE_DARKEN_LESS -> 0.8f
            else -> return c
        }
        fun ch(v: Int): Int = if (k > 1f) (v + (255 - v) * (k - 1f)).toInt().coerceIn(0, 255) else (v * k).toInt().coerceIn(0, 255)
        return (c and 0xFF000000.toInt()) or (ch((c shr 16) and 0xFF) shl 16) or (ch((c shr 8) and 0xFF) shl 8) or ch(c and 0xFF)
    }

    /** Ujung panah di awal jalur bergaris pertama dan di akhir jalur bergaris terakhir. */
    private fun drawEnds(c: Canvas, item: ShapeItem, paint: Paint) {
        val stroked = item.geom.paths.filter { it.stroke && it.pts.size >= 4 }
        if (stroked.isEmpty()) return
        fun pt(p: ShapePath, i: Int): Pair<Float, Float> {
            val x = if (item.flipH) item.x + (1f - p.pts[i]) * item.w else item.x + p.pts[i] * item.w
            val y = if (item.flipV) item.y + (1f - p.pts[i + 1]) * item.h else item.y + p.pts[i + 1] * item.h
            return x to y
        }
        val size = max(item.lineWidth * 3.2f, 5f)
        if (item.head != LineEnd.NONE) {
            val p = stroked.first()
            val (x0, y0) = pt(p, 0)
            val (x1, y1) = pt(p, 2)
            end(c, paint, item, item.head, x0, y0, atan2(y0 - y1, x0 - x1), size)
        }
        if (item.tail != LineEnd.NONE) {
            val p = stroked.last()
            val n = p.pts.size
            val (x0, y0) = pt(p, n - 2)
            val (x1, y1) = pt(p, n - 4)
            end(c, paint, item, item.tail, x0, y0, atan2(y0 - y1, x0 - x1), size)
        }
    }

    private fun end(c: Canvas, paint: Paint, item: ShapeItem, type: Int, x: Float, y: Float, ang: Float, size: Float) {
        paint.reset()
        paint.isAntiAlias = true
        paint.color = item.line
        val cs = cos(ang)
        val sn = sin(ang)
        fun px(along: Float, side: Float) = x + along * cs - side * sn
        fun py(along: Float, side: Float) = y + along * sn + side * cs
        val p = tmp.get()!!
        p.reset()
        when (type) {
            LineEnd.OVAL -> { paint.style = Paint.Style.FILL; c.drawCircle(x, y, size * 0.45f, paint); return }
            LineEnd.DIAMOND -> {
                p.moveTo(px(size * 0.5f, 0f), py(size * 0.5f, 0f)); p.lineTo(px(0f, size * 0.4f), py(0f, size * 0.4f))
                p.lineTo(px(-size * 0.5f, 0f), py(-size * 0.5f, 0f)); p.lineTo(px(0f, -size * 0.4f), py(0f, -size * 0.4f)); p.close()
                paint.style = Paint.Style.FILL
            }
            LineEnd.ARROW -> {
                p.moveTo(px(-size, size * 0.55f), py(-size, size * 0.55f)); p.lineTo(x, y); p.lineTo(px(-size, -size * 0.55f), py(-size, -size * 0.55f))
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = item.lineWidth
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeJoin = Paint.Join.ROUND
            }
            LineEnd.STEALTH -> {
                p.moveTo(x, y); p.lineTo(px(-size, size * 0.55f), py(-size, size * 0.55f)); p.lineTo(px(-size * 0.65f, 0f), py(-size * 0.65f, 0f))
                p.lineTo(px(-size, -size * 0.55f), py(-size, -size * 0.55f)); p.close()
                paint.style = Paint.Style.FILL
            }
            else -> {
                p.moveTo(x, y); p.lineTo(px(-size, size * 0.55f), py(-size, size * 0.55f)); p.lineTo(px(-size, -size * 0.55f), py(-size, -size * 0.55f)); p.close()
                paint.style = Paint.Style.FILL
            }
        }
        c.drawPath(p, paint)
    }

    /** Bentuk-bentuk yang ditawarkan di Sisipkan → Bentuk, berurutan. */
    val PICKER = listOf(
        "rect", "roundRect", "ellipse", "triangle", "rtTriangle", "diamond", "parallelogram", "trapezoid",
        "pentagon", "hexagon", "octagon", "star5", "star8", "heart", "cloud", "lightningBolt",
        "rightArrow", "leftArrow", "upArrow", "downArrow", "leftRightArrow", "chevron", "homePlate", "bentArrow",
        "wedgeRectCallout", "wedgeRoundRectCallout", "wedgeEllipseCallout", "cloudCallout", "plus", "donut", "can", "cube",
        "flowChartProcess", "flowChartDecision", "flowChartTerminator", "flowChartDocument", "snip1Rect", "round2SameRect",
        "smileyFace", "sun", "moon", "wave", "ribbon2", "frame", "teardrop", "pie", "blockArc", "line",
    )

    /** Rupa bentuk preset untuk kotak w × h poin. */
    fun preset(name: String, w: Float, h: Float): ShapeGeom =
        id.hananote.slide.PresetGeometry.preset(name, w * 12700.0, h * 12700.0, emptyMap()) ?: ShapeGeom.RECT
}
