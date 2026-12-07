package id.hananote.slide

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import id.hananote.data.Align
import id.hananote.data.AnimEffect
import id.hananote.data.CellSpan
import id.hananote.data.Crop
import id.hananote.data.FontRegistry
import id.hananote.data.ImageItem
import id.hananote.data.PageBackground
import id.hananote.data.PageContent
import id.hananote.data.PageItem
import id.hananote.data.PageMeta
import id.hananote.data.PaperTemplate
import id.hananote.data.ShapeFill
import id.hananote.data.ShapeGeom
import id.hananote.data.ShapeItem
import id.hananote.data.SlideAnim
import id.hananote.data.TableItem
import id.hananote.data.TableStyle
import id.hananote.data.TextItem
import id.hananote.data.TextRuns
import id.hananote.ink.InkRenderer
import id.hananote.word.WordLayout
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Presentasi yang sudah dibaca ([PDeck]) → halaman WInote seukuran slide: bentuk jadi [ShapeItem], teks jadi kotak
 * teks yang bisa diedit (paragraf bergaya sama disatukan), gambar jadi [ImageItem], tabel jadi tabel WInote, grafik
 * digambar jadi gambar, hiasan master dikunci di lapisan bawah, transisi dan animasi masuk ikut ke Putar slide.
 */
object PptxLayout {
    class Result(val pages: List<WordLayout.Page>, val notes: List<String>)

    /** [saveImage] menyimpan gambar ke folder catatan (null bila gagal dibuka). */
    fun layout(deck: PDeck, saveImage: (ByteArray, String) -> WordLayout.Saved?): Result {
        val pages = ArrayList<WordLayout.Page>()
        val notes = ArrayList<String>()
        for (s in deck.slides) {
            pages.add(slide(deck, s, saveImage))
            notes.add(s.notes)
        }
        return Result(pages, notes)
    }

    private class Builder(val content: PageContent) {
        var z = 0L
        val groups = HashMap<Int, Long>()
        /** Benda dan teks hasil tiap bentuk (spid), beserta paragraf yang dicakup teksnya. */
        val bySpid = HashMap<String, MutableList<Pair<Any, IntRange?>>>()

        fun nextZ() = ++z
        fun group(g: Int): Long = if (g == 0) 0L else groups.getOrPut(g) { PageItem.newId() }
        fun note(spid: String, o: Any, paras: IntRange?) { if (spid.isNotEmpty()) bySpid.getOrPut(spid) { ArrayList() }.add(o to paras) }
    }

    private fun slide(deck: PDeck, s: PSlide, saveImage: (ByteArray, String) -> WordLayout.Saved?): WordLayout.Page {
        val content = PageContent()
        val b = Builder(content)
        var bgName = PageBackground.PLAIN
        var paper = s.background or 0xFF000000.toInt()
        s.backgroundImage?.let { im -> saveImage(im.bytes, im.ext)?.let { bgName = PageBackground.image(it.file) } }
        if (bgName == PageBackground.PLAIN) s.backgroundFill?.let { f ->
            renderFill(f, deck.width, deck.height)?.let { png -> saveImage(png, "png")?.let { bgName = PageBackground.image(it.file) } }
        }
        if (bgName != PageBackground.PLAIN) paper = 0xFFFFFFFF.toInt()
        for (e in s.elements) {
            when (e) {
                is PShape -> shape(b, e, saveImage)
                is PPic -> picture(b, e, saveImage)
                is PTable -> table(b, e)
                is PChart -> chart(b, e, saveImage)
                is PPlaceholder -> placeholder(b, e)
            }
        }
        applyAnims(b, s.anims)
        val meta = PageMeta(UUID.randomUUID().toString(), deck.width, deck.height, PaperTemplate.BLANK, paper, bgName, s.transition)
        return WordLayout.Page(meta, content)
    }

    // ---------------------------------------------------------------- bentuk dan gambar

    private fun shape(b: Builder, e: PShape, saveImage: (ByteArray, String) -> WordLayout.Saved?) {
        var g = b.group(e.group)
        val hasText = e.text != null && !e.text.isBlank
        val visible = !e.fill.isNone || e.line != 0 || e.image != null
        if (hasText && visible && g == 0L) g = PageItem.newId()
        if (e.image != null) {
            saveImage(e.image.bytes, e.image.ext)?.let { saved ->
                val it = ImageItem(e.x, e.y, max(e.w, 1f), max(e.h, 1f), saved.file, e.rot, e.flipH, e.flipV)
                add(b, it, g, e)
            }
        } else if (visible && e.geom.paths.isNotEmpty()) {
            val it = ShapeItem(
                e.x, e.y, e.w, e.h, e.rot, e.geom, e.fill, e.line, e.lineWidth, e.dash, e.head, e.tail, e.flipH, e.flipV, e.shadow,
            )
            add(b, it, g, e)
        }
        if (hasText) {
            val tr = e.geom.textRect
            val tx = e.x + tr[0] * e.w
            val ty = e.y + tr[1] * e.h
            val tw = (tr[2] - tr[0]) * e.w
            val th = (tr[3] - tr[1]) * e.h
            text(b, e.text!!, tx, ty, tw, th, g, e)
        }
    }

    private fun add(b: Builder, it: PageItem, g: Long, e: PEl) {
        it.group = g
        it.z = b.nextZ()
        it.locked = e.fromMaster
        b.content.items.add(it)
        b.note(e.spid, it, null)
    }

    private fun picture(b: Builder, e: PPic, saveImage: (ByteArray, String) -> WordLayout.Saved?) {
        val saved = saveImage(e.image.bytes, e.image.ext) ?: return
        val c = e.crop
        val it = ImageItem(e.x, e.y, max(e.w, 1f), max(e.h, 1f), saved.file, e.rot, e.flipH, e.flipV, Crop(c[0], c[1], c[2], c[3]))
        add(b, it, b.group(e.group), e)
    }

    private fun placeholder(b: Builder, e: PPlaceholder) {
        val it = ShapeItem(e.x, e.y, max(e.w, 10f), max(e.h, 10f), 0f, ShapeGeom.RECT, ShapeFill.solid(0xFFF1F3F6.toInt()), 0xFFB8BEC8.toInt(), 0.75f, dash = 1)
        val g = PageItem.newId()
        add(b, it, g, e)
        val size = min(18f, max(9f, e.h * 0.12f))
        val t = TextItem(e.x + 8f, e.y + e.h / 2f - size * 0.7f, max(e.w - 16f, 20f), e.label, size, 0xFF6B7280.toInt(), FontRegistry.DEFAULT, Align.CENTER)
        t.group = g
        t.z = b.nextZ()
        b.content.texts.add(t)
    }

    // ---------------------------------------------------------------- teks

    private fun fontId(name: String): String = WordLayout.fontId(name)

    private fun alignOf(a: Int) = when (a) {
        PAlign.CENTER -> Align.CENTER
        PAlign.RIGHT -> Align.RIGHT
        PAlign.JUSTIFY -> Align.JUSTIFY
        else -> Align.LEFT
    }

    private class Block(val x: Float, val size: Float, val color: Int, val font: String, val align: Int, val pitch: Float) {
        val sb = StringBuilder()
        val flags = ArrayList<Int>()
        var first = -1
        var last = -1
        var before = 0f
        var after = 0f

        fun same(o: Block) = abs(x - o.x) < 0.5f && abs(size - o.size) < 0.26f && color == o.color && font == o.font && align == o.align && abs(pitch - o.pitch) < 0.1f
    }

    /** Teks kotak/bentuk: paragraf bergaya sama jadi satu kotak teks, ditumpuk dari atas sesuai jangkar teksnya. */
    private fun text(b: Builder, t: PText, bx: Float, by: Float, bw: Float, bh: Float, g: Long, e: PEl) {
        val innerX = bx + t.insL
        val innerW = max(bw - t.insL - t.insR, 12f)
        val blocks = ArrayList<Block>()
        for ((i, p) in t.paras.withIndex()) {
            val firstX = (p.marL + p.indent).coerceAtLeast(0f)
            val x = innerX + firstX
            val pitch = when {
                p.linePts > 0f -> p.linePts
                p.lineSpacing > 0f && abs(p.lineSpacing - 1f) > 0.02f -> p.size * 1.2f * p.lineSpacing
                else -> 0f
            }
            val col = if ((p.color ushr 24) == 0) p.color or 0xFF000000.toInt() else p.color
            val blk = Block(x, p.size, col, fontId(p.font), p.align, pitch)
            val cur = blocks.lastOrNull()?.takeIf { it.same(blk) && p.spaceBefore < 0.5f && it.after < 0.5f }
            val target = cur ?: blk.also { it.before = p.spaceBefore; blocks.add(it) }
            if (target.first < 0) target.first = i
            target.last = i
            if (target.sb.isNotEmpty()) { target.sb.append('\n'); target.flags.add(0) }
            if (p.bullet.isNotEmpty()) {
                val pre = p.bullet + " "
                target.sb.append(pre)
                repeat(pre.length) { target.flags.add(0) }
            }
            for (r in p.runs) {
                val f = (if (r.bold) TextRuns.BOLD else 0) or (if (r.italic) TextRuns.ITALIC else 0) or
                    (if (r.underline) TextRuns.UNDERLINE else 0) or (if (r.strike) TextRuns.STRIKE else 0)
                target.sb.append(r.text)
                repeat(r.text.length) { target.flags.add(f) }
            }
            target.after = p.spaceAfter
        }
        // Kotak teks kosong di awal/akhir (paragraf kosong) tidak dibuat, tapi tetap memberi jarak.
        val items = ArrayList<Pair<Block, TextItem?>>()
        for (blk in blocks) {
            val text = blk.sb.toString()
            if (text.isBlank()) { items.add(blk to null); continue }
            val runs = TextRuns.fromPerChar(blk.flags.toIntArray())
            var width = innerW - (blk.x - innerX)
            var x = blk.x
            if (!t.wrap) {
                val probe = TextItem(x, 0f, 20000f, text, blk.size, blk.color, blk.font, alignOf(PAlign.LEFT), runs, blk.pitch)
                val l = InkRenderer.layoutFor(probe)
                var mw = 0f
                for (k in 0 until l.lineCount) mw = max(mw, l.getLineWidth(k))
                if (mw + 4f > width) {
                    width = mw + 4f
                    x = when (blk.align) {
                        PAlign.CENTER -> bx + (bw - width) / 2f
                        PAlign.RIGHT -> bx + bw - t.insR - width
                        else -> x
                    }
                }
            }
            items.add(blk to TextItem(x, 0f, max(width, blk.size * 1.5f), text, blk.size, blk.color, blk.font, alignOf(blk.align), runs, blk.pitch))
        }
        val heights = items.map { (blk, ti) -> if (ti == null) blk.size * 1.2f * max(1, blk.sb.count { it == '\n' } + 1) else InkRenderer.layoutFor(ti).height.toFloat() }
        var total = 0f
        for ((k, pair) in items.withIndex()) {
            if (k > 0) total += pair.first.before + items[k - 1].first.after
            total += heights[k]
        }
        val innerH = bh - t.insT - t.insB
        var y = when (t.anchor) {
            PAnchor.MIDDLE -> by + t.insT + (innerH - total) / 2f
            PAnchor.BOTTOM -> by + bh - t.insB - total
            else -> by + t.insT
        }
        for ((k, pair) in items.withIndex()) {
            val (blk, ti) = pair
            if (k > 0) y += blk.before + items[k - 1].first.after
            if (ti != null) {
                val placed = ti.at(ti.x, y)
                placed.group = g
                placed.z = b.nextZ()
                placed.locked = e.fromMaster
                b.content.texts.add(placed)
                b.note(e.spid, placed, blk.first..blk.last)
            }
            y += heights[k]
        }
    }

    // ---------------------------------------------------------------- tabel

    private fun table(b: Builder, e: PTable) {
        val rows = e.rows
        val cols = e.cols
        val texts = e.cells.map { c ->
            c?.text?.paras?.joinToString("\n") { p -> (if (p.bullet.isNotEmpty()) p.bullet + " " else "") + p.text }.orEmpty()
        }
        val sizes = e.cells.flatMap { c -> c?.text?.paras.orEmpty().filter { it.text.isNotBlank() }.map { it.size } }
        val size = sizes.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 14f
        val font = e.cells.firstNotNullOfOrNull { c -> c?.text?.paras?.firstOrNull { it.text.isNotBlank() }?.font }?.let { fontId(it) } ?: FontRegistry.DEFAULT
        val align = e.cells.firstNotNullOfOrNull { c -> c?.text?.paras?.firstOrNull { it.text.isNotBlank() }?.align }?.let { alignOf(it) } ?: Align.LEFT
        val fills = e.cells.map { it?.fill ?: 0 }
        val merges = e.merges.map { CellSpan(it[0], it[1], it[2], it[3]) }
        val style = TableStyle(lineWidth = e.borderWidth.coerceIn(0.25f, 6f))
        fun make(rowSizes: FloatArray, h: Float) = TableItem(
            e.x, e.y, e.w, h, rows, cols, e.border, e.colW, rowSizes, e.header, texts, size, font, align, style, fills, merges,
        )
        val rowH = FloatArray(rows) { max(e.rowH[it], size * 1.6f) }
        // Baris dipertinggi bila isinya tidak muat (huruf di HP/tablet sedikit beda lebar dengan PowerPoint).
        val probe = make(rowH, rowH.sum())
        val pad = InkRenderer.cellPad(probe)
        for (sp in probe.spans()) {
            if (sp.rs != 1 || probe.shownCell(sp.r, sp.c).isEmpty()) continue
            rowH[sp.r] = max(rowH[sp.r], InkRenderer.cellLayout(probe, sp.r, sp.c).height + pad * 2f)
        }
        val it = make(rowH, rowH.sum())
        add(b, it, b.group(e.group), e)
    }

    // ---------------------------------------------------------------- grafik

    private fun chart(b: Builder, e: PChart, saveImage: (ByteArray, String) -> WordLayout.Saved?) {
        val png = runCatching { ChartArt.render(e) }.getOrNull() ?: return placeholder(b, PPlaceholder(e.x, e.y, e.w, e.h, "Grafik").also { it.spid = e.spid })
        val saved = saveImage(png, "png") ?: return
        add(b, ImageItem(e.x, e.y, max(e.w, 1f), max(e.h, 1f), saved.file), b.group(e.group), e)
    }

    // ---------------------------------------------------------------- latar gradasi

    private fun renderFill(f: ShapeFill, w: Float, h: Float): ByteArray? = runCatching {
        val k = 1280f / max(w, h)
        val bw = (w * k).toInt().coerceAtLeast(2)
        val bh = (h * k).toInt().coerceAtLeast(2)
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cols = f.colors.map { it or 0xFF000000.toInt() }.toIntArray()
        val stops = if (f.stops.size == cols.size) f.stops else null
        p.shader = if (f.kind == ShapeFill.RADIAL) RadialGradient(bw / 2f, bh / 2f, max(bw, bh) * 0.75f, cols, stops, Shader.TileMode.CLAMP)
        else {
            val a = Math.toRadians(f.angle.toDouble())
            val dx = cos(a).toFloat()
            val dy = sin(a).toFloat()
            val half = (abs(bw * dx) + abs(bh * dy)) / 2f
            LinearGradient(bw / 2f - dx * half, bh / 2f - dy * half, bw / 2f + dx * half, bh / 2f + dy * half, cols, stops, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, bw.toFloat(), bh.toFloat(), p)
        val out = java.io.ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        out.toByteArray()
    }.getOrNull()

    // ---------------------------------------------------------------- animasi

    private fun applyAnims(b: Builder, anims: List<PAnim>) {
        for (a in anims) {
            val effect = runCatching { AnimEffect.valueOf(a.effect) }.getOrDefault(AnimEffect.FADE)
            val targets = b.bySpid[a.spid] ?: continue
            for ((o, paras) in targets) {
                if (a.paraFrom >= 0 && paras != null && (paras.last < a.paraFrom || paras.first > a.paraTo)) continue
                // Sebuah bentuk dengan animasi per paragraf: bentuknya muncul bersama paragraf pertamanya.
                val cur = when (o) {
                    is PageItem -> o.anim
                    is TextItem -> o.anim
                    else -> null
                }
                if (cur != null && cur.order <= a.step) continue
                val anim = SlideAnim(a.step, effect)
                when (o) {
                    is PageItem -> o.anim = anim
                    is TextItem -> o.anim = anim
                }
            }
        }
    }
}

/** Menggambar grafik PowerPoint (kolom, batang, garis, area, pai, donat) jadi gambar PNG. */
object ChartArt {
    private const val SCALE = 2.5f

    fun render(ch: PChart): ByteArray {
        val w = max(40f, ch.w)
        val h = max(30f, ch.h)
        val bmp = Bitmap.createBitmap((w * SCALE).toInt(), (h * SCALE).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(SCALE, SCALE)
        draw(c, ch, w, h)
        val out = java.io.ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }

    private fun draw(c: Canvas, ch: PChart, w: Float, h: Float) {
        val ts = ch.textSize.coerceIn(6f, 24f)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = ts; color = 0xFF404650.toInt() }
        var top = 6f
        if (ch.title.isNotBlank()) {
            val tt = TextPaint(tp).apply { textSize = ts * 1.4f; typeface = Typeface.DEFAULT_BOLD; color = 0xFF2B2F36.toInt(); textAlign = Paint.Align.CENTER }
            c.drawText(ch.title, w / 2f, top + tt.textSize, tt)
            top += tt.textSize * 1.6f
        }
        val pie = ch.kind == "pie" || ch.kind == "doughnut"
        val legendItems: List<Pair<String, Int>> = if (pie) ch.categories.mapIndexed { i, s -> s to (ch.series.first().pointColors.getOrNull(i) ?: 0xFF4472C4.toInt()) }
        else ch.series.map { it.name to it.color }
        var bottom = h - 6f
        if (ch.legend || pie || ch.series.size > 1) {
            bottom -= ts * 1.8f
            var lx = 8f
            val total = legendItems.sumOf { (tp.measureText(it.first) + ts * 2.2f).toDouble() }.toFloat()
            lx = max(8f, (w - total) / 2f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            for ((name, col) in legendItems) {
                p.color = col
                c.drawRect(lx, bottom + ts * 0.5f, lx + ts * 0.8f, bottom + ts * 1.3f, p)
                c.drawText(name, lx + ts * 1.1f, bottom + ts * 1.3f, tp)
                lx += tp.measureText(name) + ts * 2.2f
            }
        }
        if (pie) drawPie(c, ch, RectF(8f, top, w - 8f, bottom), tp) else drawAxes(c, ch, RectF(4f, top, w - 8f, bottom), tp)
    }

    private fun drawPie(c: Canvas, ch: PChart, area: RectF, tp: TextPaint) {
        val s = ch.series.first()
        val vals = s.values.map { max(0.0, it ?: 0.0) }
        val sum = vals.sum().takeIf { it > 0 } ?: return
        val r = min(area.width(), area.height()) / 2f - 4f
        val cx = area.centerX()
        val cy = area.centerY()
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        var ang = -90f
        val lp = TextPaint(tp).apply { color = 0xFFFFFFFF.toInt(); textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
        for ((i, v) in vals.withIndex()) {
            val sweep = (v / sum * 360.0).toFloat()
            p.color = s.pointColors.getOrNull(i) ?: 0xFF4472C4.toInt()
            c.drawArc(oval, ang, sweep, true, p)
            if (sweep > 18f) {
                val mid = Math.toRadians((ang + sweep / 2f).toDouble())
                val rr = if (ch.kind == "doughnut") r * 0.75f else r * 0.62f
                c.drawText("${Math.round(v / sum * 100)}%", cx + rr * cos(mid).toFloat(), cy + rr * sin(mid).toFloat() + lp.textSize * 0.35f, lp)
            }
            ang += sweep
        }
        if (ch.kind == "doughnut") {
            p.color = 0xFFFFFFFF.toInt()
            c.drawCircle(cx, cy, r * 0.5f, p)
        }
    }

    private fun nice(v: Double): Double {
        if (v <= 0) return 1.0
        val e = 10.0.pow(floor(log10(v)))
        val f = v / e
        return e * when {
            f <= 1 -> 1.0
            f <= 2 -> 2.0
            f <= 2.5 -> 2.5
            f <= 5 -> 5.0
            else -> 10.0
        }
    }

    private fun label(v: Double): String {
        val a = abs(v)
        return when {
            a >= 1e9 -> trim(v / 1e9) + " M"
            a >= 1e6 -> trim(v / 1e6) + " jt"
            a >= 1e4 -> trim(v / 1e3) + " rb"
            else -> trim(v)
        }
    }

    private fun trim(v: Double): String = if (abs(v - Math.round(v)) < 1e-9) Math.round(v).toString() else String.format(java.util.Locale.forLanguageTag("id-ID"), "%.1f", v)

    private fun drawAxes(c: Canvas, ch: PChart, area: RectF, tp: TextPaint) {
        val n = ch.categories.size.coerceAtLeast(ch.series.maxOf { it.values.size })
        if (n == 0) return
        val stacked = ch.stacked && (ch.kind == "col" || ch.kind == "hbar" || ch.kind == "area")
        var hi = 0.0
        var lo = 0.0
        for (i in 0 until n) {
            if (stacked) {
                var pos = 0.0; var neg = 0.0
                for (s in ch.series) { val v = s.values.getOrNull(i) ?: 0.0; if (v >= 0) pos += v else neg += v }
                hi = max(hi, pos); lo = min(lo, neg)
            } else for (s in ch.series) { val v = s.values.getOrNull(i) ?: continue; hi = max(hi, v); lo = min(lo, v) }
        }
        val step = nice((hi - lo) / 5.0)
        val top = ceil(hi / step) * step
        val bot = floor(lo / step) * step
        val horizontal = ch.kind == "hbar"
        val labelW = (bot.toLong()..top.toLong() step max(1L, step.toLong())).maxOfOrNull { tp.measureText(label(it.toDouble())) } ?: 20f
        val catW = if (horizontal) ch.categories.maxOfOrNull { tp.measureText(it) }?.coerceAtMost(area.width() * 0.3f) ?: 20f else 0f
        val plot = RectF(
            area.left + (if (horizontal) catW else labelW) + 6f,
            area.top + 4f,
            area.right,
            area.bottom - tp.textSize * 1.6f,
        )
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD9DCE1.toInt(); strokeWidth = 0.6f }
        val axis = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8A9099.toInt(); strokeWidth = 0.8f }
        fun vy(v: Double) = (plot.bottom - (v - bot) / (top - bot) * plot.height()).toFloat()
        fun vx(v: Double) = (plot.left + (v - bot) / (top - bot) * plot.width()).toFloat()
        var t = bot
        while (t <= top + step / 2) {
            if (horizontal) {
                val x = vx(t)
                c.drawLine(x, plot.top, x, plot.bottom, grid)
                tp.textAlign = Paint.Align.CENTER
                c.drawText(label(t), x, plot.bottom + tp.textSize * 1.2f, tp)
            } else {
                val y = vy(t)
                c.drawLine(plot.left, y, plot.right, y, grid)
                tp.textAlign = Paint.Align.RIGHT
                c.drawText(label(t), plot.left - 4f, y + tp.textSize * 0.35f, tp)
            }
            t += step
        }
        val slot = (if (horizontal) plot.height() else plot.width()) / n
        tp.textAlign = if (horizontal) Paint.Align.RIGHT else Paint.Align.CENTER
        for (i in 0 until n) {
            val name = ch.categories.getOrNull(i).orEmpty()
            if (horizontal) c.drawText(name, plot.left - 4f, plot.top + slot * (i + 0.5f) + tp.textSize * 0.35f, tp)
            else c.drawText(name, plot.left + slot * (i + 0.5f), plot.bottom + tp.textSize * 1.2f, tp)
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (ch.kind) {
            "col", "hbar" -> {
                val k = ch.series.size
                val gap = slot * 0.25f
                val bw = if (stacked) slot - gap * 2 else (slot - gap * 2) / k
                for (i in 0 until n) {
                    var pos = 0.0
                    var neg = 0.0
                    for ((si, s) in ch.series.withIndex()) {
                        val v = s.values.getOrNull(i) ?: continue
                        p.color = s.color
                        val (a, z) = if (stacked) { if (v >= 0) { val a0 = pos; pos += v; a0 to pos } else { val a0 = neg; neg += v; a0 to neg } } else 0.0 to v
                        val s0 = slot * i + gap + (if (stacked) 0f else bw * si)
                        if (horizontal) c.drawRect(vx(min(a, z)), plot.top + s0, vx(max(a, z)), plot.top + s0 + bw, p)
                        else c.drawRect(plot.left + s0, vy(max(a, z)), plot.left + s0 + bw, vy(min(a, z)), p)
                    }
                }
            }
            "line", "area" -> {
                val acc = DoubleArray(n)
                for (s in ch.series) {
                    val path = android.graphics.Path()
                    var started = false
                    for (i in 0 until n) {
                        val v0 = s.values.getOrNull(i) ?: continue
                        val v = if (stacked) acc[i] + v0 else v0
                        if (stacked) acc[i] = v
                        val x = plot.left + slot * (i + 0.5f)
                        val y = vy(v)
                        if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
                    }
                    if (ch.kind == "area") {
                        val fill = android.graphics.Path(path)
                        fill.lineTo(plot.left + slot * (n - 0.5f), vy(max(bot, 0.0)))
                        fill.lineTo(plot.left + slot * 0.5f, vy(max(bot, 0.0)))
                        fill.close()
                        p.style = Paint.Style.FILL
                        p.color = (s.color and 0x00FFFFFF) or 0xB0000000.toInt()
                        c.drawPath(fill, p)
                    }
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = 2f
                    p.strokeJoin = Paint.Join.ROUND
                    p.color = s.color
                    c.drawPath(path, p)
                    if (ch.kind == "line") {
                        p.style = Paint.Style.FILL
                        for (i in 0 until n) {
                            val v = s.values.getOrNull(i) ?: continue
                            c.drawCircle(plot.left + slot * (i + 0.5f), vy(v), 2.2f, p)
                        }
                    }
                }
            }
        }
        if (horizontal) c.drawLine(vx(0.0.coerceIn(bot, top)), plot.top, vx(0.0.coerceIn(bot, top)), plot.bottom, axis)
        else c.drawLine(plot.left, vy(0.0.coerceIn(bot, top)), plot.right, vy(0.0.coerceIn(bot, top)), axis)
        tp.textAlign = Paint.Align.LEFT
    }
}
