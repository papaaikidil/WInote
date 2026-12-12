package id.hananote.ink

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import id.hananote.data.PaperTemplate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Templat halaman berwarna penuh yang imut dan hangat: jurnal, belajar, rencana, menu makan, resep, dan kertas
 * bergaris bertema. Semuanya digambar dengan kode (bukan gambar), jadi tajam di semua ukuran kertas. Warna latarnya
 * menutupi seluruh halaman, jadi tidak bergantung pada warna kertas yang dipilih.
 */
object CutePages {

    val all = PaperTemplate.entries.filter { it.name.startsWith("CUTE_") }

    private class Theme(val bg: Int, val main: Int, val soft: Int, val ink: Int, val card: Int = 0xF2FFFFFF.toInt())

    private val PEACH = Theme(0xFFFFF1E6.toInt(), 0xFFFF9F7A.toInt(), 0xFFFFD9C4.toInt(), 0xFF7A4A3A.toInt())
    private val PINK = Theme(0xFFFFEEF3.toInt(), 0xFFFF86AA.toInt(), 0xFFFFD0DF.toInt(), 0xFF8C3B5A.toInt())
    private val MINT = Theme(0xFFE9F8F0.toInt(), 0xFF6CCBA4.toInt(), 0xFFC6EDDB.toInt(), 0xFF2F6B55.toInt())
    private val SKY = Theme(0xFFE8F3FF.toInt(), 0xFF6EB1EE.toInt(), 0xFFC9E2F9.toInt(), 0xFF2F5C8A.toInt())
    private val LILAC = Theme(0xFFF2EDFF.toInt(), 0xFFB095F0.toInt(), 0xFFDCD0FA.toInt(), 0xFF5A4399.toInt())
    private val BUTTER = Theme(0xFFFFF7D6.toInt(), 0xFFFFBE3D.toInt(), 0xFFFFE8A0.toInt(), 0xFF8A6417.toInt())
    private val COCOA = Theme(0xFFF6EADB.toInt(), 0xFFC38650.toInt(), 0xFFE7CDAF.toInt(), 0xFF6B4226.toInt())
    private val CORAL = Theme(0xFFFFF3E2.toInt(), 0xFFFF8F5E.toInt(), 0xFFFFD6B8.toInt(), 0xFF7A3E22.toInt())
    private val BERRY = Theme(0xFFFFF4EC.toInt(), 0xFFE8546C.toInt(), 0xFFFFD3D9.toInt(), 0xFF7E2438.toInt())
    private val NIGHT = Theme(0xFF3E3463.toInt(), 0xFFFFD166.toInt(), 0xFF5A4E88.toInt(), 0xFFFFF3D6.toInt(), 0xFF51467F.toInt())
    private val HONEY = Theme(0xFFFFF0C8.toInt(), 0xFFF2A93B.toInt(), 0xFFFFDC8A.toInt(), 0xFF7A4A12.toInt())

    private val DAY_COLORS = intArrayOf(
        0xFFFF9DB9.toInt(), 0xFFFFB38A.toInt(), 0xFFFFD25E.toInt(), 0xFF7FD6B0.toInt(), 0xFF7DBBF2.toInt(),
        0xFFB59AF0.toInt(), 0xFFFF8FA8.toInt(),
    )

    fun draw(c: Canvas, t: PaperTemplate, w: Float, h: Float, hair: Float) {
        val k = Pen(c, w, h, hair)
        when (t) {
            PaperTemplate.CUTE_DIARY -> k.diary()
            PaperTemplate.CUTE_GRATITUDE -> k.gratitude()
            PaperTemplate.CUTE_STUDY -> k.study()
            PaperTemplate.CUTE_PLANNER -> k.planner()
            PaperTemplate.CUTE_TODO -> k.todo()
            PaperTemplate.CUTE_MEAL -> k.meal()
            PaperTemplate.CUTE_RECIPE -> k.recipe()
            PaperTemplate.CUTE_HABIT -> k.habit()
            PaperTemplate.CUTE_COFFEE -> k.coffee()
            PaperTemplate.CUTE_FLORAL -> k.floral()
            PaperTemplate.CUTE_RAINBOW -> k.rainbow()
            PaperTemplate.CUTE_NIGHT -> k.night()
            PaperTemplate.CUTE_BUNNY -> k.bunny()
            PaperTemplate.CUTE_BEAR -> k.bear()
            PaperTemplate.CUTE_BUDGET -> k.budget()
            PaperTemplate.CUTE_TIMETABLE -> k.timetable()
            PaperTemplate.CUTE_PEACH -> k.notebook(PEACH, 0)
            PaperTemplate.CUTE_MINT -> k.notebook(MINT, 1)
            PaperTemplate.CUTE_SKY -> k.notebook(SKY, 2)
            PaperTemplate.CUTE_LILAC -> k.notebook(LILAC, 3)
            else -> Unit
        }
    }

    private fun alpha(color: Int, a: Int) = (color and 0x00FFFFFF) or (a shl 24)

    /** Kuas dan hiasan kecil; semua ukuran dalam satuan [u] (1 satuan = 1 poin di kertas 595 × 842). */
    private class Pen(val c: Canvas, val w: Float, val h: Float, val hair: Float) {
        val u = min(w / 595f, h / 842f)
        val m = w * 0.075f
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; strokeJoin = Paint.Join.ROUND }
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("casual", Typeface.BOLD) }
        private val path = Path()
        private val rect = RectF()

        private fun f(color: Int): Paint { fill.color = color; return fill }
        private fun s(color: Int, width: Float): Paint { stroke.color = color; stroke.strokeWidth = max(width * u, hair); return stroke }

        // ---------------- bentuk dasar ----------------

        fun bg(color: Int) { c.drawRect(0f, 0f, w, h, f(color)) }

        fun rrect(l: Float, t: Float, r: Float, b: Float, rad: Float, color: Int) {
            c.drawRoundRect(l, t, r, b, rad * u, rad * u, f(color))
        }

        fun rring(l: Float, t: Float, r: Float, b: Float, rad: Float, color: Int, width: Float = 1.6f) {
            c.drawRoundRect(l, t, r, b, rad * u, rad * u, s(color, width))
        }

        fun dot(x: Float, y: Float, r: Float, color: Int) { c.drawCircle(x, y, r * u, f(color)) }

        fun dashed(x0: Float, x1: Float, y: Float, color: Int, width: Float = 1.1f) {
            val p = s(color, width)
            p.pathEffect = DashPathEffect(floatArrayOf(4f * u, 4f * u), 0f)
            c.drawLine(x0, y, x1, y, p)
            p.pathEffect = null
        }

        fun polka(color: Int, step: Float, r: Float) {
            val st = step * u
            var row = 0
            var y = st / 2f
            while (y < h) {
                var x = if (row % 2 == 0) st / 2f else st
                while (x < w) { c.drawCircle(x, y, r * u, f(color)); x += st }
                y += st / 2f
                row++
            }
        }

        /** Tepi bergelombang (setengah lingkaran berderet) di keempat sisi halaman. */
        fun scallop(color: Int, r: Float) {
            val st = r * u * 1.8f
            val p = f(color)
            var x = 0f
            while (x <= w + st) { c.drawCircle(x, 0f, r * u, p); c.drawCircle(x, h, r * u, p); x += st }
            var y = 0f
            while (y <= h + st) { c.drawCircle(0f, y, r * u, p); c.drawCircle(w, y, r * u, p); y += st }
        }

        fun text(str: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.LEFT) {
            text.textSize = size * u
            text.color = color
            text.textAlign = align
            c.drawText(str, x, y, text)
        }

        fun textWidth(str: String, size: Float): Float { text.textSize = size * u; return text.measureText(str) }

        /** Pita judul berbentuk pil dengan teks di tengah. */
        fun banner(str: String, cx: Float, base: Float, size: Float, color: Int, ink: Int) {
            val tw = textWidth(str, size)
            rrect(cx - tw / 2f - 20f * u, base - size * u * 1.08f, cx + tw / 2f + 20f * u, base + size * u * 0.5f, size, color)
            text(str, cx, base, size, ink, Paint.Align.CENTER)
        }

        // ---------------- hiasan ----------------

        fun heart(cx: Float, cy: Float, sz: Float, color: Int) {
            val a = sz * u
            path.reset()
            path.moveTo(cx, cy + 0.9f * a)
            path.cubicTo(cx - 1.5f * a, cy - 0.1f * a, cx - 0.9f * a, cy - 1.1f * a, cx, cy - 0.4f * a)
            path.cubicTo(cx + 0.9f * a, cy - 1.1f * a, cx + 1.5f * a, cy - 0.1f * a, cx, cy + 0.9f * a)
            path.close()
            c.drawPath(path, f(color))
        }

        fun star(cx: Float, cy: Float, r: Float, color: Int) {
            val a = r * u
            path.reset()
            for (i in 0 until 10) {
                val ang = -PI / 2 + i * PI / 5
                val rad = if (i % 2 == 0) a else a * 0.5f
                val x = cx + (rad * cos(ang)).toFloat()
                val y = cy + (rad * sin(ang)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            val p = f(color)
            p.style = Paint.Style.FILL_AND_STROKE
            p.strokeWidth = a * 0.28f
            c.drawPath(path, p)
            p.style = Paint.Style.FILL
            p.strokeWidth = 0f
        }

        fun sparkle(cx: Float, cy: Float, r: Float, color: Int) {
            val a = r * u
            path.reset()
            path.moveTo(cx, cy - a)
            path.quadTo(cx, cy, cx + a, cy)
            path.quadTo(cx, cy, cx, cy + a)
            path.quadTo(cx, cy, cx - a, cy)
            path.quadTo(cx, cy, cx, cy - a)
            path.close()
            c.drawPath(path, f(color))
        }

        fun cloud(cx: Float, cy: Float, sz: Float, color: Int) {
            val a = sz * u
            val p = f(color)
            c.drawCircle(cx - 0.62f * a, cy, 0.5f * a, p)
            c.drawCircle(cx, cy - 0.28f * a, 0.68f * a, p)
            c.drawCircle(cx + 0.68f * a, cy, 0.5f * a, p)
            rect.set(cx - 1.1f * a, cy - 0.05f * a, cx + 1.18f * a, cy + 0.5f * a)
            c.drawRoundRect(rect, 0.27f * a, 0.27f * a, p)
        }

        fun flower(cx: Float, cy: Float, r: Float, petal: Int, center: Int) {
            val a = r * u
            val p = f(petal)
            for (i in 0 until 6) {
                val ang = i * PI / 3
                c.drawCircle(cx + (0.6f * a * cos(ang)).toFloat(), cy + (0.6f * a * sin(ang)).toFloat(), 0.42f * a, p)
            }
            c.drawCircle(cx, cy, 0.34f * a, f(center))
        }

        fun leaf(cx: Float, cy: Float, sz: Float, rot: Float, color: Int) {
            val a = sz * u
            c.save()
            c.translate(cx, cy)
            c.rotate(rot)
            path.reset()
            path.moveTo(0f, -a)
            path.quadTo(0.85f * a, -0.3f * a, 0f, a)
            path.quadTo(-0.85f * a, -0.3f * a, 0f, -a)
            path.close()
            c.drawPath(path, f(color))
            c.drawLine(0f, -0.7f * a, 0f, 0.8f * a, s(alpha(0xFFFFFFFF.toInt(), 0x90), 0.9f))
            c.restore()
        }

        fun sun(cx: Float, cy: Float, r: Float, color: Int) {
            val a = r * u
            val p = s(color, 2.4f)
            for (i in 0 until 10) {
                val ang = i * PI / 5
                c.drawLine(
                    cx + (1.3f * a * cos(ang)).toFloat(), cy + (1.3f * a * sin(ang)).toFloat(),
                    cx + (1.7f * a * cos(ang)).toFloat(), cy + (1.7f * a * sin(ang)).toFloat(), p,
                )
            }
            c.drawCircle(cx, cy, a, f(color))
            smileFace(cx, cy, r * 0.8f, 0xFF8A5A2B.toInt(), 0xFFFF9C9C.toInt(), 4)
        }

        fun moon(cx: Float, cy: Float, r: Float, color: Int) {
            val a = r * u
            val big = Path().apply { addCircle(cx, cy, a, Path.Direction.CW) }
            val cut = Path().apply { addCircle(cx + 0.55f * a, cy - 0.25f * a, 0.85f * a, Path.Direction.CW) }
            big.op(cut, Path.Op.DIFFERENCE)
            c.drawPath(big, f(color))
        }

        fun rainbow(cx: Float, cy: Float, r: Float, colors: IntArray) {
            val band = r * 0.16f * u
            colors.forEachIndexed { i, col ->
                val rad = r * u - i * band
                rect.set(cx - rad, cy - rad, cx + rad, cy + rad)
                val p = s(col, 1f)
                p.strokeWidth = band * 1.02f
                p.strokeCap = Paint.Cap.BUTT
                c.drawArc(rect, 180f, 180f, false, p)
                p.strokeCap = Paint.Cap.ROUND
            }
        }

        /** Wajah senyum kecil: [mood] 4 paling senang sampai 0 paling sedih. */
        fun smileFace(cx: Float, cy: Float, r: Float, ink: Int, cheek: Int, mood: Int) {
            val a = r * u
            dot(cx - 0.62f * a, cy + 0.22f * a, 0.17f * r, alpha(cheek, 0xA0))
            dot(cx + 0.62f * a, cy + 0.22f * a, 0.17f * r, alpha(cheek, 0xA0))
            dot(cx - 0.36f * a, cy - 0.15f * a, 0.1f * r, ink)
            dot(cx + 0.36f * a, cy - 0.15f * a, 0.1f * r, ink)
            val p = s(ink, 1.6f * r / 14f + 0.5f)
            when (mood) {
                4 -> { rect.set(cx - 0.4f * a, cy - 0.02f * a, cx + 0.4f * a, cy + 0.55f * a); c.drawArc(rect, 10f, 160f, false, p) }
                3 -> { rect.set(cx - 0.3f * a, cy + 0.05f * a, cx + 0.3f * a, cy + 0.42f * a); c.drawArc(rect, 15f, 150f, false, p) }
                2 -> c.drawLine(cx - 0.25f * a, cy + 0.38f * a, cx + 0.25f * a, cy + 0.38f * a, p)
                1 -> { rect.set(cx - 0.3f * a, cy + 0.32f * a, cx + 0.3f * a, cy + 0.7f * a); c.drawArc(rect, 195f, 150f, false, p) }
                else -> { rect.set(cx - 0.4f * a, cy + 0.3f * a, cx + 0.4f * a, cy + 0.85f * a); c.drawArc(rect, 200f, 140f, false, p) }
            }
        }

        fun face(cx: Float, cy: Float, r: Float, face: Int, ink: Int, cheek: Int, mood: Int) {
            dot(cx, cy, r, face)
            smileFace(cx, cy, r, ink, cheek, mood)
        }

        fun bear(cx: Float, cy: Float, r: Float, fur: Int, inner: Int, ink: Int) {
            val a = r * u
            dot(cx - 0.75f * a, cy - 0.72f * a, 0.36f * r, fur)
            dot(cx + 0.75f * a, cy - 0.72f * a, 0.36f * r, fur)
            dot(cx - 0.75f * a, cy - 0.72f * a, 0.2f * r, inner)
            dot(cx + 0.75f * a, cy - 0.72f * a, 0.2f * r, inner)
            dot(cx, cy, r, fur)
            rect.set(cx - 0.4f * a, cy + 0.02f * a, cx + 0.4f * a, cy + 0.62f * a)
            c.drawOval(rect, f(inner))
            dot(cx - 0.36f * a, cy - 0.2f * a, 0.09f * r, ink)
            dot(cx + 0.36f * a, cy - 0.2f * a, 0.09f * r, ink)
            rect.set(cx - 0.13f * a, cy + 0.08f * a, cx + 0.13f * a, cy + 0.26f * a)
            c.drawOval(rect, f(ink))
            dot(cx - 0.62f * a, cy + 0.2f * a, 0.15f * r, alpha(0xFFFF8FA8.toInt(), 0xA0))
            dot(cx + 0.62f * a, cy + 0.2f * a, 0.15f * r, alpha(0xFFFF8FA8.toInt(), 0xA0))
        }

        fun bunnyFace(cx: Float, cy: Float, r: Float, fur: Int, inner: Int, ink: Int) {
            val a = r * u
            for (sgn in intArrayOf(-1, 1)) {
                c.save()
                c.rotate(sgn * 12f, cx + sgn * 0.42f * a, cy - 0.6f * a)
                rect.set(cx + sgn * 0.42f * a - 0.24f * a, cy - 2.0f * a, cx + sgn * 0.42f * a + 0.24f * a, cy - 0.5f * a)
                c.drawOval(rect, f(fur))
                rect.set(cx + sgn * 0.42f * a - 0.12f * a, cy - 1.8f * a, cx + sgn * 0.42f * a + 0.12f * a, cy - 0.7f * a)
                c.drawOval(rect, f(inner))
                c.restore()
            }
            dot(cx, cy, r, fur)
            dot(cx - 0.36f * a, cy - 0.1f * a, 0.09f * r, ink)
            dot(cx + 0.36f * a, cy - 0.1f * a, 0.09f * r, ink)
            dot(cx, cy + 0.2f * a, 0.12f * r, 0xFFFF8FA8.toInt())
            dot(cx - 0.62f * a, cy + 0.25f * a, 0.15f * r, alpha(0xFFFF8FA8.toInt(), 0xA0))
            dot(cx + 0.62f * a, cy + 0.25f * a, 0.15f * r, alpha(0xFFFF8FA8.toInt(), 0xA0))
        }

        fun cup(cx: Float, cy: Float, sz: Float, color: Int, steam: Int) {
            val a = sz * u
            rect.set(cx - 0.62f * a, cy - 0.5f * a, cx + 0.62f * a, cy + 0.62f * a)
            c.drawRoundRect(rect, 0.3f * a, 0.3f * a, f(color))
            rect.set(cx + 0.38f * a, cy - 0.28f * a, cx + 1.0f * a, cy + 0.3f * a)
            val p = s(color, 5f * sz / 20f)
            c.drawArc(rect, -90f, 180f, false, p)
            dot(cx - 0.2f * a, cy + 0.05f * a, 0.07f * sz, 0xFF4A3020.toInt())
            dot(cx + 0.2f * a, cy + 0.05f * a, 0.07f * sz, 0xFF4A3020.toInt())
            val q = s(steam, 2f)
            for (i in -1..1 step 2) {
                path.reset()
                path.moveTo(cx + i * 0.25f * a, cy - 0.7f * a)
                path.quadTo(cx + i * 0.25f * a + 0.2f * a, cy - 0.95f * a, cx + i * 0.25f * a, cy - 1.2f * a)
                path.quadTo(cx + i * 0.25f * a - 0.2f * a, cy - 1.45f * a, cx + i * 0.25f * a, cy - 1.7f * a)
                c.drawPath(path, q)
            }
        }

        fun washi(cx: Float, cy: Float, wd: Float, ht: Float, rot: Float, color: Int) {
            c.save()
            c.rotate(rot, cx, cy)
            rect.set(cx - wd * u / 2f, cy - ht * u / 2f, cx + wd * u / 2f, cy + ht * u / 2f)
            c.drawRect(rect, f(alpha(color, 0xD0)))
            val p = s(alpha(0xFFFFFFFF.toInt(), 0x90), 1.4f)
            var x = rect.left + 5f * u
            while (x < rect.right) { c.drawLine(x, rect.top, x, rect.bottom, p); x += 8f * u }
            c.restore()
        }

        fun carrot(cx: Float, cy: Float, sz: Float) {
            val a = sz * u
            path.reset()
            path.moveTo(cx - 0.45f * a, cy - 0.6f * a)
            path.quadTo(cx, cy - 0.85f * a, cx + 0.45f * a, cy - 0.6f * a)
            path.lineTo(cx + 0.05f * a, cy + 1.0f * a)
            path.close()
            c.drawPath(path, f(0xFFFF9A4D.toInt()))
            leaf(cx - 0.18f * a, cy - 1.0f * a, sz * 0.5f, -20f, 0xFF6CCB7A.toInt())
            leaf(cx + 0.18f * a, cy - 1.0f * a, sz * 0.5f, 20f, 0xFF6CCB7A.toInt())
        }

        fun strawberry(cx: Float, cy: Float, sz: Float) {
            val a = sz * u
            heart(cx, cy, sz, 0xFFE8546C.toInt())
            leaf(cx - 0.35f * a, cy - 0.85f * a, sz * 0.4f, -60f, 0xFF59B96B.toInt())
            leaf(cx + 0.35f * a, cy - 0.85f * a, sz * 0.4f, 60f, 0xFF59B96B.toInt())
            leaf(cx, cy - 0.95f * a, sz * 0.4f, 0f, 0xFF59B96B.toInt())
            for ((dx, dy) in listOf(-0.4f to -0.1f, 0.4f to -0.1f, 0f to 0.15f, -0.2f to 0.45f, 0.2f to 0.45f)) {
                dot(cx + dx * a * 1.5f, cy + dy * a * 1.2f, 0.07f * sz, 0xFFFFF0B8.toInt())
            }
        }

        fun coin(cx: Float, cy: Float, r: Float) {
            dot(cx, cy, r, 0xFFFFC94D.toInt())
            dot(cx, cy, r * 0.72f, 0xFFFFE08A.toInt())
            text("Rp", cx, cy + r * 0.28f * u, r * 0.78f, 0xFF9A6A12.toInt(), Paint.Align.CENTER)
        }

        // ---------------- blok isi ----------------

        /** Kartu putih bertepi warna dengan pita nama di atas kiri dan garis putus-putus di dalamnya. */
        fun panel(title: String, l: Float, t: Float, r: Float, b: Float, th: Theme, accent: Int, bullet: Int = 0, step: Float = 24f) {
            rrect(l + 2f * u, t + 3f * u, r + 2f * u, b + 3f * u, 12f, 0x16000000)
            rrect(l, t, r, b, 12f, th.card)
            rring(l, t, r, b, 12f, accent)
            val tw = textWidth(title, 11.5f)
            rrect(l + 12f * u, t - 10f * u, l + 12f * u + tw + 22f * u, t + 11f * u, 11f, accent)
            text(title, l + 23f * u, t + 5f * u, 11.5f, 0xFFFFFFFF.toInt())
            var y = t + 36f * u
            var n = 1
            val line = alpha(accent, 0xA0)
            val x0 = if (bullet == 0) l + 14f * u else l + 36f * u
            while (y <= b - 6f * u) {
                dashed(x0, r - 14f * u, y, line)
                val by = y - 5f * u
                val bx = l + 22f * u
                when (bullet) {
                    1 -> heart(bx, by, 4.4f, accent)
                    2 -> rring(bx - 6f * u, by - 6f * u, bx + 6f * u, by + 6f * u, 3f, accent, 1.5f)
                    3 -> star(bx, by, 6f, accent)
                    4 -> { dot(bx, by, 7f, accent); text("$n", bx, by + 4f * u, 10f, 0xFFFFFFFF.toInt(), Paint.Align.CENTER) }
                    5 -> dot(bx, by, 3f, accent)
                }
                y += step * u
                n++
            }
        }

        /** Latar bergelombang dengan titik-titik lembut. */
        fun base(th: Theme, dots: Boolean = true) {
            bg(th.bg)
            if (dots) polka(alpha(th.main, 0x22), 26f, 2.2f)
            scallop(th.soft, 9f)
        }

        // ---------------- templat ----------------

        fun diary() {
            base(PEACH)
            sun(m + 34f * u, 78f * u, 20f, 0xFFFFC94D.toInt())
            cloud(w - m - 40f * u, 70f * u, 20f, 0xFFFFFFFF.toInt())
            banner("Jurnal Harian", w / 2f, 84f * u, 24f, PEACH.main, 0xFFFFFFFF.toInt())
            text("Tanggal:", m, 128f * u, 12f, PEACH.ink)
            dashed(m + textWidth("Tanggal:  ", 12f), w * 0.55f, 128f * u, PEACH.main)
            text("Cuaca:", w * 0.6f, 128f * u, 12f, PEACH.ink)
            dashed(w * 0.6f + textWidth("Cuaca:  ", 12f), w - m, 128f * u, PEACH.main)
            text("Mood hari ini", m, 160f * u, 12f, PEACH.ink)
            val moods = intArrayOf(4, 3, 2, 1, 0)
            val faceColors = intArrayOf(0xFFFFE08A.toInt(), 0xFFFFD6A5.toInt(), 0xFFFFF0B8.toInt(), 0xFFCDE6FF.toInt(), 0xFFD9CCFA.toInt())
            val gap = (w - 2 * m) / 5f
            moods.forEachIndexed { i, md ->
                face(m + gap * (i + 0.5f), 192f * u, 20f * u / u, faceColors[i], 0xFF7A4A3A.toInt(), 0xFFFF9C9C.toInt(), md)
            }
            val top = 232f * u
            val bottom = h - m
            val total = bottom - top
            val g = 22f * u
            panel("Hari ini aku...", m, top, w - m, top + total * 0.42f, PEACH, 0xFFFF9F7A.toInt(), 0, 24f)
            panel("Yang bikin senang", m, top + total * 0.42f + g, w - m, top + total * 0.72f, PEACH, 0xFFFF86AA.toInt(), 1, 24f)
            panel("Besok aku mau...", m, top + total * 0.72f + g, w - m, bottom, PEACH, 0xFF6CCBA4.toInt(), 2, 24f)
        }

        fun gratitude() {
            base(PINK)
            heart(m + 20f * u, 70f * u, 12f, PINK.soft)
            heart(w - m - 24f * u, 62f * u, 16f, PINK.soft)
            heart(w - m - 60f * u, 100f * u, 8f, alpha(PINK.main, 0x80))
            sparkle(m + 70f * u, 104f * u, 9f, 0xFFFFC94D.toInt())
            banner("Aku Bersyukur", w / 2f, 86f * u, 24f, PINK.main, 0xFFFFFFFF.toInt())
            text("Tanggal:", m, 134f * u, 12f, PINK.ink)
            dashed(m + textWidth("Tanggal:  ", 12f), w - m, 134f * u, PINK.main)
            val top = 160f * u
            val cardH = 82f * u
            val colors = intArrayOf(0xFFFF86AA.toInt(), 0xFFFFA06B.toInt(), 0xFFB095F0.toInt())
            for (i in 0 until 3) {
                val t = top + i * (cardH + 16f * u)
                panel("Syukur ${i + 1}", m, t, w - m, t + cardH, PINK, colors[i], 1, 24f)
            }
            val t3 = top + 3 * (cardH + 16f * u)
            panel("Hal baik yang terjadi hari ini", m, t3, w - m, h - m, PINK, 0xFFFF86AA.toInt(), 1, 24f)
        }

        fun study() {
            base(MINT)
            star(m + 18f * u, 66f * u, 11f, 0xFFFFC94D.toInt())
            star(w - m - 20f * u, 74f * u, 14f, 0xFFFFC94D.toInt())
            sparkle(w - m - 60f * u, 58f * u, 8f, 0xFFFF9DB9.toInt())
            banner("Catatan Belajar", w / 2f, 86f * u, 24f, MINT.main, 0xFFFFFFFF.toInt())
            text("Pelajaran:", m, 134f * u, 12f, MINT.ink)
            dashed(m + textWidth("Pelajaran:  ", 12f), w * 0.55f, 134f * u, MINT.main)
            text("Tanggal:", w * 0.58f, 134f * u, 12f, MINT.ink)
            dashed(w * 0.58f + textWidth("Tanggal:  ", 12f), w - m, 134f * u, MINT.main)
            val top = 166f * u
            val bottom = h - m
            val split = m + (w - 2 * m) * 0.64f
            val summaryTop = bottom - (bottom - top) * 0.26f
            panel("Poin penting", m, top, split, summaryTop - 18f * u, MINT, 0xFF6CCBA4.toInt(), 3, 25f)
            panel("Kata kunci", split + 14f * u, top, w - m, top + (summaryTop - top) * 0.5f, MINT, 0xFF7DBBF2.toInt(), 5, 24f)
            // Kertas tempel "Ingat!"
            val sl = split + 14f * u
            val st = top + (summaryTop - top) * 0.5f + 22f * u
            val sr = w - m
            val sb = summaryTop - 18f * u
            rrect(sl + 2f * u, st + 3f * u, sr + 2f * u, sb + 3f * u, 6f, 0x16000000)
            rrect(sl, st, sr, sb, 6f, 0xFFFFE590.toInt())
            washi((sl + sr) / 2f, st, 56f, 14f, -4f, 0xFFFF9DB9.toInt())
            text("Ingat!", (sl + sr) / 2f, st + 30f * u, 14f, 0xFF8A6417.toInt(), Paint.Align.CENTER)
            var y = st + 52f * u
            while (y < sb - 8f * u) { dashed(sl + 10f * u, sr - 10f * u, y, alpha(0xFF8A6417.toInt(), 0x80)); y += 22f * u }
            panel("Ringkasan", m, summaryTop, w - m, bottom, MINT, 0xFFFF9F7A.toInt(), 0, 24f)
        }

        fun planner() {
            base(LILAC)
            sparkle(m + 12f * u, 64f * u, 10f, 0xFFFFC94D.toInt())
            moon(w - m - 20f * u, 66f * u, 16f, 0xFFFFD166.toInt())
            banner("Rencana Minggu Ini", w / 2f, 86f * u, 24f, LILAC.main, 0xFFFFFFFF.toInt())
            val names = arrayOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu", "Fokus minggu ini")
            val top = 130f * u
            val bottom = h - m
            val gx = 14f * u
            val gy = 22f * u
            val cw = (w - 2 * m - gx) / 2f
            val ch = (bottom - top - 3 * gy) / 4f
            for (i in 0 until 8) {
                val col = i % 2
                val row = i / 2
                val l = m + col * (cw + gx)
                val t = top + row * (ch + gy) + 8f * u
                val accent = if (i < 7) DAY_COLORS[i] else 0xFFFF8FA8.toInt()
                panel(names[i], l, t, l + cw, t + ch - 8f * u, LILAC, accent, if (i == 7) 1 else 2, 22f)
            }
        }

        fun todo() {
            base(BUTTER)
            bear(w - m - 36f * u, 74f * u, 24f, 0xFFD9A066.toInt(), 0xFFF6D9B0.toInt(), 0xFF5A3A1E.toInt())
            star(m + 14f * u, 68f * u, 10f, 0xFFFF9DB9.toInt())
            banner("Daftar Tugas", w * 0.42f, 88f * u, 24f, BUTTER.main, 0xFF6B4A0A.toInt())
            text("Tanggal:", m, 138f * u, 12f, BUTTER.ink)
            dashed(m + textWidth("Tanggal:  ", 12f), w * 0.6f, 138f * u, BUTTER.main)
            val top = 166f * u
            val bottom = h - m
            val mid = top + (bottom - top) * 0.36f
            panel("Penting banget", m, top, w - m, mid - 16f * u, BUTTER, 0xFFFF7A59.toInt(), 3, 26f)
            panel("Kalau sempat", m, mid, w - m, bottom, BUTTER, 0xFFF2A93B.toInt(), 2, 26f)
        }

        fun meal() {
            base(CORAL)
            cloud(w - m - 36f * u, 66f * u, 17f, 0xFFFFFFFF.toInt())
            heart(m + 14f * u, 70f * u, 10f, 0xFFFF8F5E.toInt())
            banner("Menu Seminggu", w / 2f, 86f * u, 24f, CORAL.main, 0xFFFFFFFF.toInt())
            val days = arrayOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")
            val heads = arrayOf("Pagi", "Siang", "Malam")
            val top = 118f * u
            val dayW = 58f * u
            val cw = (w - 2 * m - dayW) / 3f
            val shopTop = h - m - 150f * u
            val rowH = (shopTop - 18f * u - top - 22f * u) / 7f
            for (j in 0 until 3) {
                val l = m + dayW + cw * j
                rrect(l + 3f * u, top, l + cw - 3f * u, top + 20f * u, 10f, intArrayOf(0xFFFFB347.toInt(), 0xFFFF8F5E.toInt(), 0xFFB095F0.toInt())[j])
                text(heads[j], l + cw / 2f, top + 14f * u, 11.5f, 0xFFFFFFFF.toInt(), Paint.Align.CENTER)
            }
            for (i in 0 until 7) {
                val t = top + 26f * u + i * rowH
                rrect(m, t, m + dayW - 4f * u, t + rowH - 5f * u, 9f, DAY_COLORS[i])
                text(days[i], m + (dayW - 4f * u) / 2f, t + rowH / 2f + 2f * u, 10.5f, 0xFFFFFFFF.toInt(), Paint.Align.CENTER)
                for (j in 0 until 3) {
                    val l = m + dayW + cw * j
                    rrect(l + 3f * u, t, l + cw - 3f * u, t + rowH - 5f * u, 9f, CORAL.card)
                    rring(l + 3f * u, t, l + cw - 3f * u, t + rowH - 5f * u, 9f, alpha(CORAL.main, 0x90), 1.2f)
                }
            }
            panel("Daftar belanja", m, shopTop, w - m, h - m, CORAL, 0xFF6CCBA4.toInt(), 2, 24f)
        }

        fun recipe() {
            base(BERRY)
            strawberry(m + 16f * u, 72f * u, 12f)
            strawberry(w - m - 16f * u, 72f * u, 12f)
            banner("Resep Favorit", w / 2f, 86f * u, 24f, BERRY.main, 0xFFFFFFFF.toInt())
            text("Nama masakan:", m, 134f * u, 12f, BERRY.ink)
            dashed(m + textWidth("Nama masakan:  ", 12f), w - m, 134f * u, BERRY.main)
            text("Porsi:", m, 160f * u, 12f, BERRY.ink)
            dashed(m + textWidth("Porsi:  ", 12f), w * 0.45f, 160f * u, BERRY.main)
            text("Waktu:", w * 0.5f, 160f * u, 12f, BERRY.ink)
            dashed(w * 0.5f + textWidth("Waktu:  ", 12f), w - m, 160f * u, BERRY.main)
            val top = 194f * u
            val bottom = h - m
            val split = m + (w - 2 * m) * 0.42f
            panel("Bahan-bahan", m, top, split, bottom, BERRY, 0xFFFF9F43.toInt(), 5, 25f)
            panel("Cara membuat", split + 14f * u, top, w - m, bottom, BERRY, 0xFFE8546C.toInt(), 4, 30f)
        }

        fun habit() {
            base(SKY)
            cloud(m + 30f * u, 68f * u, 17f, 0xFFFFFFFF.toInt())
            sparkle(w - m - 26f * u, 66f * u, 12f, 0xFFFFC94D.toInt())
            banner("Pelacak Kebiasaan", w / 2f, 90f * u, 24f, SKY.main, 0xFFFFFFFF.toInt())
            text("Minggu ke:", m, 138f * u, 12f, SKY.ink)
            dashed(m + textWidth("Minggu ke:  ", 12f), w * 0.5f, 138f * u, SKY.main)
            val days = arrayOf("S", "S", "R", "K", "J", "S", "M")
            val top = 160f * u
            val nameW = (w - 2 * m) * 0.38f
            val cw = (w - 2 * m - nameW) / 7f
            for (j in 0 until 7) {
                dot(m + nameW + cw * (j + 0.5f), top + 12f * u, 11f, DAY_COLORS[j])
                text(days[j], m + nameW + cw * (j + 0.5f), top + 16.5f * u, 12f, 0xFFFFFFFF.toInt(), Paint.Align.CENTER)
            }
            val rows = 9
            val rowTop = top + 32f * u
            val moodTop = h - m - 120f * u
            val rowH = (moodTop - 20f * u - rowTop) / rows
            for (i in 0 until rows) {
                val t = rowTop + i * rowH
                rrect(m, t, w - m, t + rowH - 4f * u, 10f, if (i % 2 == 0) SKY.card else alpha(SKY.card, 0xB0))
                dashed(m + 12f * u, m + nameW - 8f * u, t + rowH - 10f * u, alpha(SKY.main, 0xB0))
                for (j in 0 until 7) dot(m + nameW + cw * (j + 0.5f), t + (rowH - 4f * u) / 2f / u * u, 8.5f, SKY.soft)
            }
            panel("Mood minggu ini", m, moodTop, w - m, h - m, SKY, 0xFFFF9DB9.toInt(), 0, 24f)
            for (j in 0 until 7) {
                val cx = m + (w - 2 * m) * (j + 0.5f) / 7f
                dot(cx, moodTop + 52f * u, 15f, SKY.soft)
                rring(cx - 15f * u, moodTop + 52f * u - 15f * u, cx + 15f * u, moodTop + 52f * u + 15f * u, 15f, alpha(SKY.main, 0xA0), 1.2f)
                text(days[j], cx, moodTop + 90f * u, 11f, SKY.ink, Paint.Align.CENTER)
            }
        }

        fun coffee() {
            base(COCOA, dots = false)
            polka(alpha(COCOA.main, 0x20), 30f, 3f)
            washi(w * 0.2f, 26f * u, 90f, 18f, -5f, 0xFFFF9DB9.toInt())
            washi(w * 0.8f, 26f * u, 90f, 18f, 5f, 0xFFFFD25E.toInt())
            cup(w - m - 56f * u, 116f * u, 36f, 0xFFFFFFFF.toInt(), alpha(COCOA.main, 0xA0))
            banner("Catatan Kopi", m + 100f * u, 96f * u, 24f, COCOA.main, 0xFFFFFFFF.toInt())
            text("Tanggal:", m, 146f * u, 12f, COCOA.ink)
            dashed(m + textWidth("Tanggal:  ", 12f), w * 0.55f, 146f * u, COCOA.main)
            val top = 190f * u
            rrect(m + 2f * u, top + 3f * u, w - m + 2f * u, h - m + 3f * u, 14f, 0x18000000)
            rrect(m, top, w - m, h - m, 14f, 0xFFFFFAF2.toInt())
            rring(m, top, w - m, h - m, 14f, COCOA.main)
            var y = top + 34f * u
            while (y < h - m - 8f * u) { dashed(m + 18f * u, w - m - 18f * u, y, alpha(COCOA.main, 0xA0)); y += 26f * u }
            heart(w - m - 26f * u, h - m - 20f * u, 7f, alpha(0xFFE8546C.toInt(), 0xB0))
        }

        fun floral() {
            bg(0xFFFDF1EE.toInt())
            polka(alpha(0xFFE89BA8.toInt(), 0x22), 28f, 2.4f)
            val petals = intArrayOf(0xFFFF9DB9.toInt(), 0xFFFFB38A.toInt(), 0xFFFFD25E.toInt(), 0xFFB59AF0.toInt(), 0xFF7DBBF2.toInt())
            var x = m
            var i = 0
            while (x < w - m + 10f * u) {
                leaf(x + 14f * u, 34f * u, 12f, 70f, 0xFF8FD3A0.toInt())
                flower(x, 30f * u, 14f, petals[i % 5], 0xFFFFF3B0.toInt())
                leaf(x + 14f * u, h - 34f * u, 12f, 110f, 0xFF8FD3A0.toInt())
                flower(x, h - 30f * u, 14f, petals[(i + 2) % 5], 0xFFFFF3B0.toInt())
                x += 52f * u
                i++
            }
            banner("Catatan Bunga", w / 2f, 100f * u, 24f, 0xFFFF86AA.toInt(), 0xFFFFFFFF.toInt())
            flower(m + 6f * u, 92f * u, 12f, 0xFFFFD25E.toInt(), 0xFFFFFFFF.toInt())
            flower(w - m - 6f * u, 92f * u, 12f, 0xFFB59AF0.toInt(), 0xFFFFFFFF.toInt())
            val top = 140f * u
            val bottom = h - 74f * u
            rrect(m + 2f * u, top + 3f * u, w - m + 2f * u, bottom + 3f * u, 16f, 0x16000000)
            rrect(m, top, w - m, bottom, 16f, 0xF2FFFFFF.toInt())
            rring(m, top, w - m, bottom, 16f, 0xFFFF9DB9.toInt())
            var y = top + 34f * u
            while (y < bottom - 8f * u) { dashed(m + 18f * u, w - m - 18f * u, y, alpha(0xFFFF9DB9.toInt(), 0xB0)); y += 26f * u }
        }

        fun rainbow() {
            bg(0xFFF1F8FF.toInt())
            polka(alpha(0xFF7DBBF2.toInt(), 0x1E), 28f, 2.4f)
            scallop(0xFFCBE3FA.toInt(), 9f)
            rainbow(w / 2f, 190f * u, 130f, intArrayOf(0xFFFF8FA8.toInt(), 0xFFFFB38A.toInt(), 0xFFFFE066.toInt(), 0xFF8FD9A8.toInt(), 0xFF7DBBF2.toInt(), 0xFFB59AF0.toInt()))
            cloud(w / 2f - 124f * u, 196f * u, 26f, 0xFFFFFFFF.toInt())
            cloud(w / 2f + 124f * u, 196f * u, 26f, 0xFFFFFFFF.toInt())
            star(m + 12f * u, 70f * u, 11f, 0xFFFFC94D.toInt())
            star(w - m - 12f * u, 90f * u, 9f, 0xFFFF9DB9.toInt())
            sparkle(m + 50f * u, 120f * u, 8f, 0xFF7DBBF2.toInt())
            banner("Catatan Pelangi", w / 2f, 244f * u, 22f, 0xFF7DBBF2.toInt(), 0xFFFFFFFF.toInt())
            val top = 274f * u
            rrect(m + 2f * u, top + 3f * u, w - m + 2f * u, h - m + 3f * u, 16f, 0x16000000)
            rrect(m, top, w - m, h - m, 16f, 0xF5FFFFFF.toInt())
            rring(m, top, w - m, h - m, 16f, 0xFF7DBBF2.toInt())
            var y = top + 34f * u
            val cols = intArrayOf(0xFFFF8FA8.toInt(), 0xFFFFB38A.toInt(), 0xFF8FD9A8.toInt(), 0xFF7DBBF2.toInt(), 0xFFB59AF0.toInt())
            var i = 0
            while (y < h - m - 8f * u) { dashed(m + 18f * u, w - m - 18f * u, y, alpha(cols[i % 5], 0xC0)); y += 28f * u; i++ }
        }

        fun night() {
            bg(NIGHT.bg)
            polka(alpha(0xFFFFFFFF.toInt(), 0x10), 30f, 1.6f)
            scallop(0xFF54487E.toInt(), 9f)
            moon(w - m - 30f * u, 72f * u, 22f, 0xFFFFD166.toInt())
            val sx = floatArrayOf(0.12f, 0.3f, 0.5f, 0.66f, 0.2f, 0.8f)
            val sy = floatArrayOf(60f, 48f, 100f, 58f, 120f, 118f)
            for (i in sx.indices) sparkle(w * sx[i], sy[i] * u, if (i % 2 == 0) 8f else 5.5f, alpha(0xFFFFE08A.toInt(), 0xE0))
            banner("Refleksi Malam", w * 0.4f, 96f * u, 24f, 0xFFFFD166.toInt(), 0xFF4A3B1E.toInt())
            text("Tanggal:", m, 142f * u, 12f, NIGHT.ink)
            dashed(m + textWidth("Tanggal:  ", 12f), w * 0.55f, 142f * u, alpha(0xFFFFFFFF.toInt(), 0x90))
            val top = 176f * u
            val bottom = h - m
            val total = bottom - top
            val g = 20f * u
            panel("Hari ini aku belajar", m, top, w - m, top + total * 0.36f, NIGHT, 0xFF9B8CE8.toInt(), 3, 25f)
            panel("Aku bangga karena", m, top + total * 0.36f + g, w - m, top + total * 0.68f, NIGHT, 0xFFFF9DB9.toInt(), 1, 25f)
            panel("Doa dan harapan besok", m, top + total * 0.68f + g, w - m, bottom, NIGHT, 0xFFFFD166.toInt(), 0, 25f)
        }

        private fun linedBook(top: Float, th: Theme, accent: Int) {
            rrect(m + 2f * u, top + 3f * u, w - m + 2f * u, h - m + 3f * u, 16f, 0x16000000)
            rrect(m, top, w - m, h - m, 16f, th.card)
            rring(m, top, w - m, h - m, 16f, accent)
            var y = top + 32f * u
            while (y < h - m - 8f * u) { dashed(m + 18f * u, w - m - 18f * u, y, alpha(accent, 0xA0)); y += 26f * u }
        }

        fun bunny() {
            val th = Theme(0xFFFFF6EC.toInt(), 0xFFFF9DB9.toInt(), 0xFFFFD6E2.toInt(), 0xFF8C3B5A.toInt())
            base(th)
            bunnyFace(w - m - 40f * u, 112f * u, 26f, 0xFFFFFFFF.toInt(), 0xFFFFC2D4.toInt(), 0xFF5A3A3A.toInt())
            carrot(m + 14f * u, 76f * u, 13f)
            carrot(m + 46f * u, 90f * u, 10f)
            banner("Catatan Kelinci", w * 0.42f, 104f * u, 22f, th.main, 0xFFFFFFFF.toInt())
            text("Tanggal:", m, 158f * u, 12f, th.ink)
            dashed(m + textWidth("Tanggal:  ", 12f), w * 0.6f, 158f * u, th.main)
            linedBook(186f * u, th, 0xFFFF9DB9.toInt())
        }

        fun bear() {
            base(HONEY)
            bear(m + 42f * u, 104f * u, 28f, 0xFFD9A066.toInt(), 0xFFF6D9B0.toInt(), 0xFF5A3A1E.toInt())
            // Tetes madu
            heart(w - m - 20f * u, 70f * u, 9f, 0xFFF2A93B.toInt())
            heart(w - m - 56f * u, 96f * u, 6f, 0xFFFFC94D.toInt())
            banner("Beruang Madu", w * 0.56f, 104f * u, 22f, HONEY.main, 0xFFFFFFFF.toInt())
            text("Tanggal:", m + 90f * u, 158f * u, 12f, HONEY.ink)
            dashed(m + 90f * u + textWidth("Tanggal:  ", 12f), w * 0.72f, 158f * u, HONEY.main)
            linedBook(186f * u, HONEY, 0xFFF2A93B.toInt())
        }

        fun budget() {
            base(MINT)
            coin(m + 16f * u, 72f * u, 14f)
            coin(w - m - 16f * u, 72f * u, 14f)
            banner("Uang Harian", w / 2f, 88f * u, 24f, MINT.main, 0xFFFFFFFF.toInt())
            text("Tanggal:", m, 136f * u, 12f, MINT.ink)
            dashed(m + textWidth("Tanggal:  ", 12f), w * 0.55f, 136f * u, MINT.main)
            val titles = arrayOf("Pemasukan", "Pengeluaran", "Sisa")
            val cols = intArrayOf(0xFF6CCBA4.toInt(), 0xFFFF8FA8.toInt(), 0xFFFFC94D.toInt())
            val g = 12f * u
            val cw = (w - 2 * m - 2 * g) / 3f
            for (i in 0 until 3) {
                val l = m + i * (cw + g)
                panel(titles[i], l, 168f * u, l + cw, 222f * u, MINT, cols[i], 0, 22f)
            }
            val top = 250f * u
            val colW = (w - 2 * m) * 0.22f
            val descW = (w - 2 * m) - 2 * colW
            val heads = arrayOf("Keterangan", "Masuk", "Keluar")
            val hx = floatArrayOf(m, m + descW, m + descW + colW)
            val hw = floatArrayOf(descW, colW, colW)
            for (i in 0 until 3) {
                rrect(hx[i] + 2f * u, top, hx[i] + hw[i] - 2f * u, top + 22f * u, 11f, cols[i])
                text(heads[i], hx[i] + hw[i] / 2f, top + 15f * u, 11.5f, 0xFFFFFFFF.toInt(), Paint.Align.CENTER)
            }
            val rows = ((h - m - top - 30f * u) / (26f * u)).toInt()
            for (r in 0 until rows) {
                val t = top + 28f * u + r * 26f * u
                for (i in 0 until 3) {
                    rrect(hx[i] + 2f * u, t, hx[i] + hw[i] - 2f * u, t + 22f * u, 8f, if (r % 2 == 0) MINT.card else alpha(MINT.card, 0xB0))
                }
            }
        }

        fun timetable() {
            base(SKY)
            star(m + 14f * u, 68f * u, 10f, 0xFFFFC94D.toInt())
            cloud(w - m - 36f * u, 66f * u, 16f, 0xFFFFFFFF.toInt())
            banner("Jadwal Pelajaran", w / 2f, 88f * u, 24f, SKY.main, 0xFFFFFFFF.toInt())
            val days = arrayOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
            val top = 124f * u
            val timeW = 44f * u
            val cw = (w - 2 * m - timeW) / 6f
            for (j in 0 until 6) {
                val l = m + timeW + cw * j
                rrect(l + 2f * u, top, l + cw - 2f * u, top + 24f * u, 12f, DAY_COLORS[j])
                text(days[j], l + cw / 2f, top + 16.5f * u, 12f, 0xFFFFFFFF.toInt(), Paint.Align.CENTER)
            }
            rrect(m, top, m + timeW - 2f * u, top + 24f * u, 12f, 0xFF9AA8C0.toInt())
            text("Jam", m + (timeW - 2f * u) / 2f, top + 16.5f * u, 12f, 0xFFFFFFFF.toInt(), Paint.Align.CENTER)
            val rows = 9
            val rowH = (h - m - top - 32f * u) / rows
            for (i in 0 until rows) {
                val t = top + 30f * u + i * rowH
                rrect(m, t, m + timeW - 2f * u, t + rowH - 4f * u, 9f, SKY.soft)
                text("${i + 1}", m + (timeW - 2f * u) / 2f, t + rowH / 2f + 2f * u, 12f, SKY.ink, Paint.Align.CENTER)
                for (j in 0 until 6) {
                    val l = m + timeW + cw * j
                    rrect(l + 2f * u, t, l + cw - 2f * u, t + rowH - 4f * u, 9f, if ((i + j) % 2 == 0) SKY.card else alpha(DAY_COLORS[j], 0x26))
                }
            }
        }

        /** Kertas bergaris bertema: tepi bergelombang, hiasan di pojok, dan kolom judul. */
        fun notebook(th: Theme, doodle: Int) {
            base(th)
            when (doodle) {
                0 -> { sun(m + 24f * u, 66f * u, 14f, 0xFFFFC94D.toInt()); cloud(w - m - 30f * u, 62f * u, 16f, 0xFFFFFFFF.toInt()) }
                1 -> { leaf(m + 16f * u, 66f * u, 18f, 30f, 0xFF59B96B.toInt()); leaf(m + 42f * u, 74f * u, 13f, -20f, 0xFF8FD3A0.toInt()); flower(w - m - 24f * u, 66f * u, 13f, 0xFFFF9DB9.toInt(), 0xFFFFF3B0.toInt()) }
                2 -> { cloud(m + 30f * u, 66f * u, 17f, 0xFFFFFFFF.toInt()); star(w - m - 20f * u, 66f * u, 13f, 0xFFFFC94D.toInt()); sparkle(w - m - 60f * u, 80f * u, 7f, 0xFFFF9DB9.toInt()) }
                else -> { moon(m + 22f * u, 66f * u, 16f, 0xFFFFD166.toInt()); sparkle(w - m - 24f * u, 64f * u, 12f, 0xFFB095F0.toInt()); heart(w - m - 64f * u, 84f * u, 6f, 0xFFFF9DB9.toInt()) }
            }
            text("Judul:", m, 118f * u, 14f, th.ink)
            dashed(m + textWidth("Judul:  ", 14f), w - m, 118f * u, th.main, 1.4f)
            text("Tanggal:", m, 146f * u, 12f, th.ink)
            dashed(m + textWidth("Tanggal:  ", 12f), w * 0.5f, 146f * u, th.main)
            linedBook(168f * u, th, th.main)
        }
    }
}
