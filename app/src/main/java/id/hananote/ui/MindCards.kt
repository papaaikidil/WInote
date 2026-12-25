package id.hananote.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import id.hananote.data.FontRegistry
import id.hananote.data.CardLayout
import id.hananote.data.CardLook
import id.hananote.data.CardShape
import id.hananote.data.FrameItem
import id.hananote.data.FrameShape
import id.hananote.data.MindNode
import id.hananote.ink.Frames
import id.hananote.ink.ImageCache
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Jenis berkas media kartu penjelasan. */
object CardFiles {
    fun isGif(name: String) = name.endsWith(".gif", ignoreCase = true)

    private val videoExt = setOf("mp4", "m4v", "3gp", "webm", "mkv", "mov")
    fun isVideo(name: String) = name.substringAfterLast('.', "").lowercase() in videoExt

    /** Ukuran tampil video (lebar, tinggi; sudah memperhitungkan putaran), atau null bila tidak terbaca. */
    fun videoSize(file: File): Pair<Int, Int>? = runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(file.path)
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return@runCatching null
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return@runCatching null
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) h to w else w to h
        } finally {
            runCatching { r.release() }
        }
    }.getOrNull()

    /** Lama video/suara (ms), atau 0. */
    fun durationMs(file: File): Long = runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(file.path)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            runCatching { r.release() }
        }
    }.getOrDefault(0L)

    /** Gambar pertama video (diperkecil sampai sisi terpanjang [max]). */
    fun videoPoster(file: File, max: Int): Bitmap? = runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(file.path)
            val b = r.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return@runCatching null
            scaleDown(b, max)
        } finally {
            runCatching { r.release() }
        }
    }.getOrNull()

    /** Gambar pertama GIF. */
    fun gifPoster(file: File, max: Int): Bitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, o)
        var sample = 1
        while (max(o.outWidth, o.outHeight) / (sample * 2) >= max) sample *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.let { scaleDown(it, max) }
    }.getOrNull()

    private fun scaleDown(b: Bitmap, max: Int): Bitmap {
        val big = max(b.width, b.height)
        if (big <= max) return b
        val s = max.toFloat() / big
        val out = Bitmap.createScaledBitmap(b, (b.width * s).roundToInt().coerceAtLeast(1), (b.height * s).roundToInt().coerceAtLeast(1), true)
        if (out !== b) b.recycle()
        return out
    }
}

/**
 * Kartu penjelasan sebuah ide: judul, media (gambar, GIF, atau video, boleh berbingkai), dan teks penjelasan,
 * dalam satuan peta. Bentuk, warna, dan gambar latarnya mengikuti [MindNode.look].
 */
class MindCard(val node: MindNode, imageDir: File, private val bodySize: Float = 14.5f) {
    private val dir = imageDir
    enum class Kind { NONE, IMAGE, GIF, VIDEO }

    val look: CardLook = node.look
    val shape: CardShape = look.cardShape
    val width = if (look.wide > 0f) look.wide.coerceIn(240f, 460f) else 330f
    private val pad = 18f
    private val inner = width - pad * 2f - 6f
    val kind: Kind
    /** Gambar diam media: gambar itu sendiri, bingkai pertama GIF, atau gambar pertama video. */
    val poster: Bitmap?
    private val bg: Bitmap?
    val title: StaticLayout
    /** Seluruh teks penjelasan selebar kartu, atau null. */
    private val body: StaticLayout?
    private val bodyPaint: TextPaint
    /** Model kartu foto; tanpa foto/video selalu [CardLayout.PLAIN]. */
    val layout: CardLayout
    /** Teks yang sedang tampil: di samping foto (model foto samping) dan selebar kartu. */
    private var beside: StaticLayout? = null
    private var below: StaticLayout? = null
    private val chunks: List<String>
    /** Banyaknya potongan teks (tiap potongan paling banyak [CHUNK_LINES] baris). */
    val parts: Int get() = chunks.size
    /** Potongan yang ditampilkan: -1 seluruh teks, 0 tanpa teks, 1.. potongan ke sekian. */
    var part = -1
        set(value) {
            field = value
            relayout()
        }
    val hasAudio = look.audio.isNotEmpty()
    /** Kotak media relatif terhadap pojok kiri atas kartu (kosong bila tanpa media). */
    private val media = RectF()
    private val frame: FrameShape? = look.frameShape
    val fill: Int
    val dark: Boolean
    /** Judul di samping foto (model foto samping): lebih sempit. */
    private val titleBeside: StaticLayout by lazy {
        StaticLayout.Builder.obtain(title.text, 0, title.text.length, title.paint, (width - 118f - 40f - if (hasAudio) 36f else 0f).toInt())
            .setIncludePad(false).setLineSpacing(0f, 1.05f).rata().build()
    }

    /** Judul rata tengah (polaroid, foto bulat, foto penuh). */
    private val titleMid: StaticLayout by lazy { centered(title) }

    var height: Float = 0f
        private set
    /** Tinggi potongan teks paling tinggi: kartu tidak berubah ukuran saat potongan berganti. */
    private var tallest = 0f

    /** Seberapa sudah tampil (0..1) foto, judul, dan penjelasan; dipakai animasi presentasi. */
    var photoIn = 1f
    var titleIn = 1f
    var textIn = 1f

    /** Gambar [draw] dengan muncul memudar sambil naik sedikit; dipotong di kotak kartu [r]. */
    private inline fun reveal(c: Canvas, r: RectF, a: Float, draw: () -> Unit) {
        if (a >= 1f) { draw(); return }
        if (a <= 0f) return
        val save = c.saveLayerAlpha(r.left, r.top, r.right, r.bottom, (a * 255f).roundToInt())
        c.translate(0f, (1f - a) * 10f)
        draw()
        c.restoreToCount(save)
    }

    init {
        val video = look.video
        kind = when {
            video.isNotEmpty() -> Kind.VIDEO
            node.image.isNotEmpty() && CardFiles.isGif(node.image) -> Kind.GIF
            node.image.isNotEmpty() -> Kind.IMAGE
            else -> Kind.NONE
        }
        poster = when (kind) {
            Kind.VIDEO -> CardFiles.videoPoster(File(imageDir, video), 720)
            Kind.GIF -> CardFiles.gifPoster(File(imageDir, node.image), 720)
            Kind.IMAGE -> runCatching { ImageCache.getNow(File(imageDir, node.image), 1024) }.getOrNull()
            Kind.NONE -> null
        }
        bg = if (look.bg.isNotEmpty()) runCatching { ImageCache.getNow(File(imageDir, look.bg), 1024) }.getOrNull() else null
        fill = when {
            look.color != 0 -> look.color
            shape == CardShape.STICKY -> 0xFFFFF1A8.toInt()
            else -> Color.WHITE
        }
        dark = luminance(fill) < 0.45f
        val shadow = bg != null && look.bgFade < 0.5f
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 19f
            typeface = if (look.titleFont.isEmpty()) Typeface.DEFAULT_BOLD else Typeface.create(FontRegistry.typeface(look.titleFont), Typeface.BOLD)
            color = if (look.textColor != 0) look.textColor else if (dark) 0xFFFFFFFF.toInt() else 0xFF1F232B.toInt()
            if (shadow) setShadowLayer(3f, 0f, 1f, if (dark) 0xAA000000.toInt() else 0xCCFFFFFF.toInt())
        }
        val t = node.text.ifBlank { "Ide" }
        title = StaticLayout.Builder.obtain(t, 0, t.length, tp, inner.toInt())
            .setIncludePad(false).setLineSpacing(0f, 1.05f).rata().build()
        bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = bodySize
            if (look.bodyFont.isNotEmpty()) typeface = FontRegistry.typeface(look.bodyFont)
            color = if (look.textColor != 0) look.textColor else if (dark) 0xFFE8EAF0.toInt() else 0xFF3A404C.toInt()
            if (shadow) setShadowLayer(3f, 0f, 1f, if (dark) 0xAA000000.toInt() else 0xCCFFFFFF.toInt())
        }
        layout = if (kind == Kind.NONE) CardLayout.PLAIN else look.cardLayout
        val n = node.note.trim()
        body = if (n.isEmpty()) null else text(n, inner.toInt())
        chunks = body?.let { b ->
            val starts = (0 until b.lineCount step CHUNK_LINES).toMutableList()
            // Satu baris sisa digabung ke potongan sebelumnya, supaya tidak muncul sendirian.
            if (starts.size > 1 && b.lineCount - starts.last() == 1) starts.removeAt(starts.lastIndex)
            starts.mapIndexed { i, k ->
                val akhir = if (i + 1 < starts.size) starts[i + 1] else b.lineCount
                n.substring(b.getLineStart(k), b.getLineEnd(akhir - 1)).trim()
            }.filter { it.isNotEmpty() }
        }.orEmpty()
        var most = 0f
        for (k in 1..chunks.size) { part = k; most = max(most, height) }
        tallest = most
        part = -1
    }

    private fun text(s: String, w: Int): StaticLayout = StaticLayout.Builder.obtain(s, 0, s.length, bodyPaint, w.coerceAtLeast(40))
        .setIncludePad(false).setLineSpacing(2f, 1.12f).rata().build()

    private fun centered(s: StaticLayout): StaticLayout =
        StaticLayout.Builder.obtain(s.text, 0, s.text.length, s.paint, s.width)
            .setIncludePad(false).setLineSpacing(s.spacingAdd, s.spacingMultiplier)
            .rata(Layout.Alignment.ALIGN_CENTER).build()

    /** Perataan pilihan pemakai; bila otomatis, memakai [natural]. */
    private fun StaticLayout.Builder.rata(natural: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout.Builder {
        setAlignment(
            when (look.align) {
                "LEFT", "JUSTIFY" -> Layout.Alignment.ALIGN_NORMAL
                "CENTER" -> Layout.Alignment.ALIGN_CENTER
                "RIGHT" -> Layout.Alignment.ALIGN_OPPOSITE
                else -> natural
            },
        )
        if (look.align == "JUSTIFY") setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
        return this
    }

    private fun mediaAspect(): Float {
        val src = poster?.let { it.height.toFloat() / it.width.coerceAtLeast(1) }
            ?: if (kind == Kind.VIDEO) CardFiles.videoSize(File(dir, look.video))?.let { (w, h) -> h.toFloat() / w.coerceAtLeast(1) } ?: 0.5625f
            else 0.75f
        return when (val f = frame) {
            null, FrameShape.RECT, FrameShape.ROUNDED -> src
            else -> Frames.aspect(f)
        }
    }

    /** Hitung ulang letak foto, teks, dan tinggi kartu untuk potongan yang sedang tampil. */
    private fun relayout() {
        measure()
        if (part > 0) height = max(height, tallest)
        if (part > 0 && tallest > 0f && chunks.size > 1) height += DOTS
    }

    /** Tanpa kartu: hanya gambar dan penjelasan. */
    val bare: Boolean get() = shape == CardShape.NONE

    /** Tulisan tanpa kartu di atas latar gelap: putih berbayang. */
    var onDark = false
        set(value) {
            field = value
            if (!bare) return
            bodyPaint.color = if (look.textColor != 0) look.textColor else if (value) Color.WHITE else 0xFF2A2F3A.toInt()
            bodyPaint.setShadowLayer(if (value) 4f else 0f, 0f, 1f, 0xCC000000.toInt())
        }

    /** Letak tanpa kartu: gambar di atas penjelasan (foto samping: gambar di kiri). */
    private fun measureBare(shownText: String) {
        media.setEmpty()
        below = null
        val side = if (kind != Kind.NONE && layout == CardLayout.SIDE) 150f else 0f
        if (side > 0f) {
            media.set(0f, 0f, side, side)
            below = if (shownText.isEmpty()) null else text(shownText, (width - side - 14f).toInt())
            height = max(side, below?.height?.toFloat() ?: 0f)
            return
        }
        var h = 0f
        if (kind != Kind.NONE) {
            var bw = if (layout == CardLayout.CIRCLE) min(190f, width - 80f) else width
            var bh = if (layout == CardLayout.CIRCLE) bw else bw * mediaAspect()
            val most = if (layout == CardLayout.PLAIN) 230f else width
            if (bh > most) { bw *= most / bh; bh = most }
            media.set((width - bw) / 2f, 0f, (width + bw) / 2f, bh)
            h = bh
        }
        if (shownText.isNotEmpty()) {
            var t = text(shownText, width.toInt())
            if (layout == CardLayout.CIRCLE || layout == CardLayout.POLAROID) t = centered(t)
            below = t
            h += (if (h > 0f) 12f else 0f) + t.height
        }
        height = max(h, 40f)
    }

    private fun drawBare(c: Canvas, r: RectF, bmp: Bitmap?, muted: Boolean) {
        if (kind != Kind.NONE) {
            val m = mediaRect(r, mrect)
            val clip = Path()
            if (layout == CardLayout.CIRCLE) clip.addOval(m, Path.Direction.CW) else clip.addRoundRect(m, 14f, 14f, Path.Direction.CW)
            reveal(c, r, photoIn) { drawPicture(c, m, bmp, clip) }
            if (kind == Kind.VIDEO) videoButton(r, btn)?.let { drawSoundButton(c, it, on = !muted, waves = !muted) }
        }
        below?.let { t ->
            val beside = kind != Kind.NONE && layout == CardLayout.SIDE
            val x = if (beside) r.left + media.right + 14f else r.left
            val y = if (beside || kind == Kind.NONE) r.top else r.top + media.bottom + 12f
            reveal(c, r, textIn) { drawAt(c, t, x, y) }
        }
    }

    private fun measure() {
        val shownText = when {
            part < 0 -> node.note.trim()
            part == 0 -> ""
            else -> chunks.getOrNull(part - 1).orEmpty()
        }
        beside = null
        if (bare) { measureBare(shownText); return }
        below = if (shownText.isEmpty()) null else text(shownText, inner.toInt())
        when (layout) {
            CardLayout.PLAIN -> {
                var h = pad + title.height
                if (kind != Kind.NONE) {
                    val aspect = mediaAspect()
                    var bw = inner
                    var bh = inner * aspect
                    if (bh > 230f) { bh = 230f; bw = bh / aspect }
                    val l = pad + 6f + (inner - bw) / 2f
                    media.set(l, h + 12f, l + bw, h + 12f + bh)
                    h += 12f + bh
                }
                below?.let { h += 10f + it.height }
                height = h + pad + if (hasAudio && body == null && kind == Kind.NONE) 26f else 0f
            }
            CardLayout.POLAROID -> {
                val w = width - 24f
                media.set(12f, 12f, 12f + w, 12f + (w * mediaAspect()).coerceIn(w * 0.6f, w * 0.9f))
                below = below?.let { centered(text(shownText, inner.toInt())) }
                var h = media.bottom + 12f + title.height
                below?.let { h += 8f + it.height }
                height = h + pad
            }
            CardLayout.FULL -> {
                media.set(0f, 0f, width, (width * mediaAspect()).coerceIn(width * 0.65f, width))
                height = media.bottom + (below?.let { it.height + pad * 2f } ?: 0f)
            }
            CardLayout.CIRCLE -> {
                val d = min(190f, width - 80f)
                media.set((width - d) / 2f, pad, (width + d) / 2f, pad + d)
                below = below?.let { centered(it) }
                var h = media.bottom + 14f + title.height + 12f
                below?.let { h += 8f + it.height }
                height = h + pad
            }
            CardLayout.SIDE -> {
                val side = 118f
                media.set(14f, 14f, 14f + side, 14f + side)
                var rest = shownText
                if (rest.isNotEmpty()) {
                    val narrow = text(rest, (width - side - 40f).toInt())
                    val room = side - titleBeside.height - 6f
                    var lines = 0
                    while (lines < narrow.lineCount && narrow.getLineBottom(lines) <= room) lines++
                    if (lines > 0) {
                        val end = narrow.getLineEnd(lines - 1)
                        beside = text(rest.substring(0, end).trimEnd(), (width - side - 40f).toInt())
                        rest = rest.substring(end).trim()
                    }
                }
                below = if (rest.isEmpty()) null else text(rest, (width - 28f).toInt())
                val top = max(media.bottom, 14f + titleBeside.height + (beside?.let { 6f + it.height } ?: 0f))
                height = top + (below?.let { 8f + it.height } ?: 0f) + 14f
            }
        }
    }

    /** Foto mengisi kotak [m] tanpa gepeng; bagian yang terlihat mengikuti [CardLook.focusX]/[CardLook.focusY]. */
    private fun drawPhoto(c: Canvas, m: RectF, bmp: Bitmap?, clip: Path) {
        val usable = bmp?.takeIf { !it.isRecycled }
        c.save()
        c.clipPath(clip)
        if (usable == null) {
            paint.color = if (kind == Kind.VIDEO) 0xFF2A2D34.toInt() else 0xFFE3E7EF.toInt()
            c.drawRect(m, paint)
        } else {
            val k = max(m.width() / usable.width, m.height() / usable.height)
            val w = usable.width * k
            val h = usable.height * k
            val l = m.left - (w - m.width()) * look.focusX.coerceIn(0f, 1f)
            val t = m.top - (h - m.height()) * look.focusY.coerceIn(0f, 1f)
            tmp.set(l, t, l + w, t + h)
            c.drawBitmap(usable, null, tmp, paint)
        }
        c.restore()
    }

    /** Titik halaman di bawah kartu bila penjelasannya lebih dari satu potongan. */
    private fun drawDots(c: Canvas, r: RectF) {
        if (part <= 0 || chunks.size < 2) return
        val gap = 13f
        var x = r.centerX() - (chunks.size - 1) * gap / 2f
        paint.style = Paint.Style.FILL
        for (k in 1..chunks.size) {
            paint.color = if (k == part) node.color else 0x55808890
            c.drawCircle(x, r.bottom - 10f, if (k == part) 4f else 3f, paint)
            x += gap
        }
    }

    private fun drawAt(c: Canvas, lay: StaticLayout, x: Float, y: Float) {
        c.save()
        c.translate(x, y)
        lay.draw(c)
        c.restore()
    }

    /** Isi kartu model foto di kotak [r]; [path] sudah berisi bentuk kartu. */
    private fun drawPhotoLayout(c: Canvas, r: RectF, bmp: Bitmap?, muted: Boolean) {
        val m = mediaRect(r, mrect)
        val clip = Path()
        val x = r.left + pad + 6f
        val plates = bg?.isRecycled == false && look.bgFade < 0.5f
        fun words(lay: StaticLayout, lx: Float, ly: Float) = reveal(c, r, if (lay.paint === bodyPaint) textIn else titleIn) {
            if (plates) plate(c, lx, ly, lay)
            drawAt(c, lay, lx, ly)
        }
        when (layout) {
            CardLayout.FULL -> {
                clip.addRect(m, Path.Direction.CW)
                clip.op(path, Path.Op.INTERSECT)
                reveal(c, r, photoIn) { drawPicture(c, m, bmp, clip) }
                // Label kaca berisi judul di bagian bawah foto.
                reveal(c, r, titleIn) {
                    val lh = titleMid.height + 18f
                    tmp.set(r.left + 12f, m.bottom - lh - 12f, r.right - 12f, m.bottom - 12f)
                    paint.color = fill
                    paint.alpha = 200
                    c.drawRoundRect(tmp, 16f, 16f, paint)
                    paint.alpha = 255
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 1.5f
                    paint.color = 0xCCFFFFFF.toInt()
                    c.drawRoundRect(tmp, 16f, 16f, paint)
                    paint.style = Paint.Style.FILL
                    drawAt(c, titleMid, r.centerX() - titleMid.width / 2f, tmp.top + 9f)
                }
                below?.let { words(it, x, m.bottom + pad) }
            }
            CardLayout.POLAROID -> {
                clip.addRoundRect(m, 4f, 4f, Path.Direction.CW)
                reveal(c, r, photoIn) { drawPicture(c, m, bmp, clip) }
                words(titleMid, r.centerX() - titleMid.width / 2f, m.bottom + 12f)
                below?.let { words(it, r.centerX() - it.width / 2f, m.bottom + 20f + title.height) }
            }
            CardLayout.CIRCLE -> {
                clip.addOval(m, Path.Direction.CW)
                reveal(c, r, photoIn) {
                    drawPicture(c, m, bmp, clip)
                    if (!framed) {
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = 5f
                        paint.color = node.color
                        c.drawOval(m, paint)
                        paint.style = Paint.Style.FILL
                    }
                }
                var wide = 0f
                for (i in 0 until titleMid.lineCount) wide = max(wide, titleMid.getLineWidth(i))
                val ty = m.bottom + 14f
                reveal(c, r, titleIn) {
                    tmp.set(r.centerX() - wide / 2f - 16f, ty - 6f, r.centerX() + wide / 2f + 16f, ty + title.height + 6f)
                    paint.color = node.color
                    paint.alpha = 40
                    c.drawRoundRect(tmp, 18f, 18f, paint)
                    paint.alpha = 255
                    if (plates) plate(c, r.centerX() - titleMid.width / 2f, ty, titleMid)
                    drawAt(c, titleMid, r.centerX() - titleMid.width / 2f, ty)
                }
                below?.let { words(it, r.centerX() - it.width / 2f, ty + title.height + 20f) }
            }
            CardLayout.SIDE -> {
                clip.addRoundRect(m, 12f, 12f, Path.Direction.CW)
                reveal(c, r, photoIn) { drawPicture(c, m, bmp, clip) }
                val tx = m.right + 12f
                words(titleBeside, tx, r.top + 14f)
                beside?.let { words(it, tx, r.top + 14f + titleBeside.height + 6f) }
                val top = max(m.bottom, r.top + 14f + titleBeside.height + (beside?.let { 6f + it.height } ?: 0f))
                below?.let { words(it, r.left + 14f, top + 8f) }
            }
            CardLayout.PLAIN -> Unit
        }
        if (kind == Kind.VIDEO) videoButton(r, btn)?.let { drawSoundButton(c, it, on = !muted, waves = !muted) }
    }

    /** Letak kartu di samping idenya: di kanan untuk cabang kanan (dan ide utama), di kiri untuk cabang kiri. */
    fun place(box: RectF, right: Boolean, out: RectF): RectF {
        val gap = if (shape == CardShape.BUBBLE) 40f else 34f
        val l = if (right) box.right + gap else box.left - gap - width
        out.set(l, box.centerY() - height / 2f, l + width, box.centerY() + height / 2f)
        tailLeft = right
        return out
    }

    /** Ekor balon kata di sisi kiri (kartu di kanan idenya). */
    private var tailLeft = true

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val tmp = RectF()

    /** Jalur bentuk kartu di kotak [r]. */
    fun shapePath(r: RectF, out: Path): Path {
        out.reset()
        when (shape) {
            CardShape.NONE -> out.addRect(r, Path.Direction.CW)
            CardShape.ROUNDED -> out.addRoundRect(r, 18f, 18f, Path.Direction.CW)
            CardShape.RECT -> out.addRoundRect(r, 3f, 3f, Path.Direction.CW)
            CardShape.ROUND -> {
                val k = min(38f, r.height() / 2f)
                out.addRoundRect(r, k, k, Path.Direction.CW)
            }
            CardShape.BUBBLE -> {
                out.addRoundRect(r, 18f, 18f, Path.Direction.CW)
                val tail = Path()
                val cy = r.centerY()
                if (tailLeft) {
                    tail.moveTo(r.left + 2f, cy - 15f); tail.lineTo(r.left - 26f, cy + 4f); tail.lineTo(r.left + 2f, cy + 15f)
                } else {
                    tail.moveTo(r.right - 2f, cy - 15f); tail.lineTo(r.right + 26f, cy + 4f); tail.lineTo(r.right - 2f, cy + 15f)
                }
                tail.close()
                out.op(tail, Path.Op.UNION)
            }
            CardShape.STICKY -> {
                val c = 26f
                out.moveTo(r.left, r.top)
                out.lineTo(r.right, r.top)
                out.lineTo(r.right, r.bottom - c)
                out.lineTo(r.right - c, r.bottom)
                out.lineTo(r.left, r.bottom)
                out.close()
            }
            CardShape.TICKET -> {
                out.addRoundRect(r, 12f, 12f, Path.Direction.CW)
                val holes = Path()
                holes.addCircle(r.left, r.centerY(), 13f, Path.Direction.CW)
                holes.addCircle(r.right, r.centerY(), 13f, Path.Direction.CW)
                out.op(holes, Path.Op.DIFFERENCE)
            }
        }
        return out
    }

    /** Kotak media di kartu yang terletak di [r]. */
    fun mediaRect(r: RectF, out: RectF): RectF {
        out.set(media)
        out.offset(r.left, r.top)
        return out
    }

    /** Tombol suara video (pojok kanan bawah video) di kartu yang terletak di [r], atau null. */
    fun videoButton(r: RectF, out: RectF): RectF? {
        if (kind != Kind.VIDEO) return null
        mediaRect(r, out)
        val s = 34f
        // Model foto penuh: label judul ada di bawah foto, jadi tombolnya di pojok kiri atas.
        if (layout == CardLayout.FULL) out.set(out.left + 8f, out.top + 8f, out.left + 8f + s, out.top + 8f + s)
        else out.set(out.right - s - 8f, out.bottom - s - 8f, out.right - 8f, out.bottom - 8f)
        return out
    }

    /** Tombol putar suara kartu (pojok kanan atas kartu) di kartu yang terletak di [r], atau null. */
    fun audioButton(r: RectF, out: RectF): RectF? {
        if (!hasAudio) return null
        val s = 34f
        out.set(r.right - s - 10f, r.top + 10f, r.right - 10f, r.top + 10f + s)
        return out
    }

    /**
     * Gambar kartu di [r]. [live]: bingkai GIF/video yang sedang diputar (null: gambar diamnya). [muted]: video
     * tanpa suara; [audioOn]: suara kartu sedang diputar.
     */
    fun draw(c: Canvas, r: RectF, alpha: Float, scale: Float, live: Bitmap? = null, muted: Boolean = true, audioOn: Boolean = false) {
        if (alpha <= 0f) return
        val save = c.saveLayerAlpha(r.left - 40f, r.top - 40f, r.right + 40f, r.bottom + 40f, (alpha * 255f).roundToInt().coerceIn(0, 255))
        if (scale != 1f) c.scale(scale, scale, r.centerX(), r.centerY())
        if (shape == CardShape.STICKY) c.rotate(-1.5f, r.centerX(), r.centerY())
        paint.reset()
        paint.isAntiAlias = true
        paint.isFilterBitmap = true
        paint.style = Paint.Style.FILL
        if (bare) {
            shapePath(r, path)
            drawBare(c, r, live ?: poster, muted)
            if (hasAudio) audioButton(r, btn)?.let { drawSoundButton(c, it, on = audioOn, waves = audioOn) }
            drawDots(c, r)
            c.restoreToCount(save)
            return
        }
        // Bayangan.
        tmp.set(r)
        tmp.offset(2f, 6f)
        shapePath(tmp, path)
        paint.color = if (shape == CardShape.STICKY) 0x30000000 else 0x22000000
        c.drawPath(path, paint)
        shapePath(r, path)
        paint.color = fill
        c.drawPath(path, paint)
        val b = bg
        if (b != null && !b.isRecycled) {
            c.save()
            c.clipPath(path)
            drawCover(c, b, r)
            paint.color = fill
            paint.alpha = (look.bgFade.coerceIn(0f, 1f) * 255f).roundToInt()
            c.drawRect(r, paint)
            paint.alpha = 255
            c.restore()
        }
        if (layout == CardLayout.PLAIN && (shape == CardShape.ROUNDED || shape == CardShape.RECT || shape == CardShape.ROUND)) {
            c.save()
            c.clipPath(path)
            paint.color = node.color
            c.drawRect(r.left, r.top, r.left + 7f, r.bottom, paint)
            c.restore()
        }
        if (shape == CardShape.STICKY) {
            val k = 26f
            val flap = Path()
            flap.moveTo(r.right, r.bottom - k)
            flap.lineTo(r.right - k, r.bottom)
            flap.lineTo(r.right - k, r.bottom - k)
            flap.close()
            paint.color = shade(fill, 0.82f)
            c.drawPath(flap, paint)
        }
        if (layout != CardLayout.PLAIN) {
            drawPhotoLayout(c, r, live ?: poster, muted)
            drawDots(c, r)
            if (hasAudio) audioButton(r, btn)?.let { drawSoundButton(c, it, on = audioOn, waves = audioOn) }
            c.restoreToCount(save)
            return
        }
        val x = r.left + pad + 6f
        // Gambar latar yang jelas: tulisan diberi alas tembus pandang supaya tetap terbaca.
        val plates = b != null && !b.isRecycled && look.bgFade < 0.5f
        reveal(c, r, titleIn) {
            if (plates) plate(c, x, r.top + pad, title)
            c.save(); c.translate(x, r.top + pad); title.draw(c); c.restore()
        }
        if (kind != Kind.NONE) reveal(c, r, photoIn) { drawMedia(c, r, live ?: poster, muted) }
        below?.let {
            val y = if (kind != Kind.NONE) mediaRect(r, mrect).bottom + 10f else r.top + pad + title.height + 10f
            reveal(c, r, textIn) {
                if (plates) plate(c, x, y, it)
                c.save(); c.translate(x, y); it.draw(c); c.restore()
            }
        }
        if (hasAudio) audioButton(r, btn)?.let { drawSoundButton(c, it, on = audioOn, waves = audioOn) }
        drawDots(c, r)
        c.restoreToCount(save)
    }

    private val mrect = RectF()
    private val btn = RectF()

    /** Alas tembus pandang berwarna kartu di belakang tulisan [lay] yang mulai di ([x], [y]). */
    private fun plate(c: Canvas, x: Float, y: Float, lay: StaticLayout) {
        var left = Float.MAX_VALUE
        var right = x
        for (i in 0 until lay.lineCount) {
            left = min(left, x + lay.getLineLeft(i))
            right = max(right, x + lay.getLineRight(i))
        }
        // Rata kanan-kiri: baris penuh selebar kotaknya.
        if (look.align == "JUSTIFY" && lay.lineCount > 1) { left = x; right = x + lay.width }
        if (right <= x) right = x + inner
        if (left >= right) left = x
        paint.style = Paint.Style.FILL
        paint.color = fill
        paint.alpha = 215
        c.drawRoundRect(left - 8f, y - 5f, right + 8f, y + lay.height + 5f, 8f, 8f, paint)
        paint.alpha = 255
    }

    /** Bingkai atau tepi pudar dipilih sendiri: menggantikan bentuk foto bawaan model. */
    private val framed: Boolean get() = frame != null || look.feather > 0.001f

    /**
     * Foto/video di kotak [m], sama untuk semua model: bingkai dan tepi pudar pilihan, kalau tidak ada bentuk bawaan
     * model ([clip]); posisi foto mengikuti geseran.
     */
    private fun drawPicture(c: Canvas, m: RectF, bmp: Bitmap?, clip: Path) {
        val usable = bmp?.takeIf { !it.isRecycled }
        if (usable == null || !framed) {
            drawPhoto(c, m, usable, clip)
            return
        }
        val f = frame ?: FrameShape.RECT
        val item = FrameItem(
            m.left, m.top, m.width(), m.height(), f, file = "kartu",
            panX = 1f - 2f * look.focusX.coerceIn(0f, 1f), panY = 1f - 2f * look.focusY.coerceIn(0f, 1f),
            feather = if (f.decorated) 0f else look.feather,
        )
        c.save()
        c.clipPath(path)
        Frames.drawWith(c, item, usable, paint)
        c.restore()
        paint.reset()
        paint.isAntiAlias = true
        paint.isFilterBitmap = true
    }

    private fun drawMedia(c: Canvas, r: RectF, bmp: Bitmap?, muted: Boolean) {
        val m = mediaRect(r, mrect)
        drawPicture(c, m, bmp, Path().apply { addRect(m, Path.Direction.CW) })
        if (kind == Kind.VIDEO) videoButton(r, btn)?.let { drawSoundButton(c, it, on = !muted, waves = !muted) }
    }

    /** Tombol bulat bergambar pengeras suara: [on] bersuara (bergelombang), selain itu dicoret. */
    private fun drawSoundButton(c: Canvas, r: RectF, on: Boolean, waves: Boolean) {
        paint.style = Paint.Style.FILL
        paint.color = 0xB3000000.toInt()
        c.drawOval(r, paint)
        val u = r.width() / 34f
        val cx = r.left + 13f * u
        val cy = r.centerY()
        val sp = Path()
        sp.moveTo(cx - 6f * u, cy - 4f * u)
        sp.lineTo(cx - 2f * u, cy - 4f * u)
        sp.lineTo(cx + 3f * u, cy - 9f * u)
        sp.lineTo(cx + 3f * u, cy + 9f * u)
        sp.lineTo(cx - 2f * u, cy + 4f * u)
        sp.lineTo(cx - 6f * u, cy + 4f * u)
        sp.close()
        paint.color = Color.WHITE
        c.drawPath(sp, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * u
        paint.strokeCap = Paint.Cap.ROUND
        if (on) {
            val pulse = if (waves) (sin(SystemClock.uptimeMillis() / 160.0) * 0.5 + 0.5).toFloat() else 1f
            paint.alpha = (150 + 105 * pulse).roundToInt()
            c.drawArc(cx + 1f * u, cy - 6f * u, cx + 11f * u, cy + 6f * u, -50f, 100f, false, paint)
            paint.alpha = (90 + 165 * (1f - pulse)).roundToInt()
            c.drawArc(cx - 1f * u, cy - 10f * u, cx + 17f * u, cy + 10f * u, -50f, 100f, false, paint)
            paint.alpha = 255
        } else {
            c.drawLine(cx + 7f * u, cy - 4f * u, cx + 14f * u, cy + 4f * u, paint)
            c.drawLine(cx + 14f * u, cy - 4f * u, cx + 7f * u, cy + 4f * u, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawCover(c: Canvas, b: Bitmap, r: RectF) {
        val s = max(r.width() / b.width, r.height() / b.height)
        val w = b.width * s
        val h = b.height * s
        tmp.set(r.centerX() - w / 2f, r.centerY() - h / 2f, r.centerX() + w / 2f, r.centerY() + h / 2f)
        c.drawBitmap(b, null, tmp, paint)
    }

    /** Gambar kartu ini ke gambar baru (untuk pratinjau di jendela kartu penjelasan). */
    fun render(k: Float): Bitmap {
        val extra = 36f
        val w = ((width + extra * 2) * k).roundToInt()
        val h = ((height + extra * 2) * k).roundToInt()
        val out = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.scale(k, k)
        val r = RectF(extra, extra, extra + width, extra + height)
        tailLeft = true
        draw(c, r, 1f, 1f)
        return out
    }

    companion object {
        /** Baris teks paling banyak untuk satu potongan saat presentasi. */
        const val CHUNK_LINES = 4
        /** Ruang titik halaman di bawah kartu. */
        const val DOTS = 16f

        fun luminance(color: Int): Float =
            (0.2126f * Color.red(color) + 0.7152f * Color.green(color) + 0.0722f * Color.blue(color)) / 255f

        fun shade(color: Int, k: Float): Int = Color.argb(
            Color.alpha(color),
            (Color.red(color) * k).roundToInt(),
            (Color.green(color) * k).roundToInt(),
            (Color.blue(color) * k).roundToInt(),
        )
    }
}

/**
 * Pemutar media kartu yang sedang tampil saat presentasi: GIF bergerak, video (awalnya tanpa suara, berulang),
 * dan suara kartu (sekali, sesudah kartu muncul). Bingkai terbaru GIF/video disalin ke gambar biasa supaya bisa
 * digambar dengan bingkai, kamera, dan di layar proyektor sekaligus. [host] menampung TextureView kecil untuk
 * video di belakang layar presentasi; [onFrame] dipanggil tiap ada bingkai baru.
 */
class MindMedia(private val context: Context, private val dir: File, private val host: ViewGroup, private val onFrame: () -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    var nodeId = -1
        private set

    // GIF
    private var gif: Drawable? = null
    private var gifBmp: Bitmap? = null
    private var gifCanvas: Canvas? = null

    // Video
    private var player: MediaPlayer? = null
    private var texture: TextureView? = null
    private var surface: Surface? = null
    private var videoBmp: Bitmap? = null
    private var videoReady = false
    var muted = true
        private set

    // Suara kartu
    private var audio: MediaPlayer? = null
    var audioOn = false
        private set
    private val audioStart = Runnable { startAudio() }
    private var audioFile: File? = null

    /** Bingkai yang sedang diputar untuk kartu ide [id], atau null (pakai gambar diamnya). */
    fun frame(id: Int): Bitmap? {
        if (id != nodeId) return null
        if (videoReady) videoBmp?.let { return it }
        return gifBmp
    }

    /** Kartu ide [node] tampil (null: tidak ada kartu). Media kartu lain dihentikan. */
    fun show(node: MindNode?) {
        val id = node?.id ?: -1
        if (id == nodeId) return
        stop()
        nodeId = id
        if (node == null) return
        val look = node.look
        when {
            look.video.isNotEmpty() -> startVideo(File(dir, look.video))
            node.image.isNotEmpty() && CardFiles.isGif(node.image) -> startGif(File(dir, node.image))
        }
        if (look.audio.isNotEmpty()) {
            audioFile = File(dir, look.audio)
            main.postDelayed(audioStart, AUDIO_DELAY_MS)
        }
    }

    /** Hidupkan/matikan suara video. */
    fun toggleVideoSound() {
        val p = player ?: return
        muted = !muted
        val v = if (muted) 0f else 1f
        runCatching { p.setVolume(v, v) }
        onFrame()
    }

    /** Putar ulang atau hentikan suara kartu. */
    fun toggleAudio() {
        if (audioOn) stopAudio() else startAudio()
        onFrame()
    }

    /** Hentikan semua media (misalnya saat aplikasi ditinggalkan). */
    fun stop() {
        main.removeCallbacks(audioStart)
        stopAudio()
        stopGif()
        stopVideo()
        nodeId = -1
    }

    // ---------------- GIF ----------------

    private fun startGif(file: File) {
        if (Build.VERSION.SDK_INT < 28 || !file.exists()) return
        val d = runCatching {
            ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { dec, info, _ ->
                val big = max(info.size.width, info.size.height)
                if (big > 720) {
                    val s = 720f / big
                    dec.setTargetSize((info.size.width * s).roundToInt().coerceAtLeast(1), (info.size.height * s).roundToInt().coerceAtLeast(1))
                }
            }
        }.getOrNull() as? AnimatedImageDrawable ?: return
        val w = d.intrinsicWidth.coerceAtLeast(1)
        val h = d.intrinsicHeight.coerceAtLeast(1)
        val bmp = runCatching { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return
        gifBmp = bmp
        gifCanvas = Canvas(bmp)
        d.setBounds(0, 0, w, h)
        d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        d.callback = object : Drawable.Callback {
            override fun invalidateDrawable(who: Drawable) {
                if (gif !== who) return
                drawGif()
            }

            override fun scheduleDrawable(who: Drawable, what: Runnable, `when`: Long) {
                main.postAtTime(what, `when`)
            }

            override fun unscheduleDrawable(who: Drawable, what: Runnable) {
                main.removeCallbacks(what)
            }
        }
        gif = d
        d.start()
        drawGif()
    }

    private fun drawGif() {
        val d = gif ?: return
        val b = gifBmp ?: return
        val c = gifCanvas ?: return
        b.eraseColor(Color.TRANSPARENT)
        runCatching { d.draw(c) }
        onFrame()
    }

    private fun stopGif() {
        val d = gif
        gif = null
        if (Build.VERSION.SDK_INT >= 28 && d is AnimatedImageDrawable) runCatching { d.stop() }
        d?.callback = null
        gifBmp = null
        gifCanvas = null
    }

    // ---------------- video ----------------

    private fun startVideo(file: File) {
        if (!file.exists()) return
        val size = CardFiles.videoSize(file) ?: (640 to 360)
        val s = min(1f, 720f / max(size.first, size.second))
        videoBmp = runCatching {
            Bitmap.createBitmap((size.first * s).roundToInt().coerceAtLeast(2), (size.second * s).roundToInt().coerceAtLeast(2), Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return
        muted = true
        val tv = TextureView(context)
        tv.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                if (texture !== tv) return
                val sf = Surface(st)
                surface = sf
                val mp = MediaPlayer()
                player = mp
                runCatching {
                    mp.setDataSource(file.path)
                    mp.setSurface(sf)
                    mp.isLooping = true
                    mp.setVolume(0f, 0f)
                    mp.setOnPreparedListener { if (player === it) it.start() }
                    mp.setOnErrorListener { _, _, _ -> true }
                    mp.prepareAsync()
                }.onFailure { stopVideo() }
            }

            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = Unit

            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true

            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                if (texture !== tv) return
                val b = videoBmp ?: return
                runCatching { tv.getBitmap(b) }.onSuccess {
                    videoReady = true
                    onFrame()
                }
            }
        }
        texture = tv
        // Kecil dan tertutup layar presentasi: hanya dipakai untuk mengambil bingkai video.
        host.addView(tv, 0, FrameLayout.LayoutParams(16, 16))
    }

    private fun stopVideo() {
        val p = player
        player = null
        if (p != null) runCatching { p.stop() }
        p?.let { runCatching { it.release() } }
        surface?.let { runCatching { it.release() } }
        surface = null
        texture?.let { tv -> runCatching { host.removeView(tv) } }
        texture = null
        videoReady = false
        videoBmp = null
        muted = true
    }

    // ---------------- suara ----------------

    private fun startAudio() {
        val f = audioFile ?: return
        if (!f.exists()) return
        stopAudio()
        val mp = MediaPlayer()
        audio = mp
        runCatching {
            mp.setDataSource(f.path)
            mp.setOnPreparedListener {
                if (audio !== it) return@setOnPreparedListener
                it.start()
                audioOn = true
                pulse()
                onFrame()
            }
            mp.setOnCompletionListener {
                if (audio === it) {
                    audioOn = false
                    onFrame()
                }
            }
            mp.setOnErrorListener { _, _, _ -> audioOn = false; onFrame(); true }
            mp.prepareAsync()
        }.onFailure { stopAudio() }
    }

    /** Gelombang tombol suara bergerak selama suara diputar. */
    private val pulseTick = object : Runnable {
        override fun run() {
            if (!audioOn) return
            onFrame()
            main.postDelayed(this, 80L)
        }
    }

    private fun pulse() {
        main.removeCallbacks(pulseTick)
        main.post(pulseTick)
    }

    private fun stopAudio() {
        main.removeCallbacks(pulseTick)
        val a = audio
        audio = null
        audioOn = false
        if (a != null) {
            runCatching { a.stop() }
            runCatching { a.release() }
        }
    }

    companion object {
        /** Suara kartu mulai sesudah kartunya muncul. */
        const val AUDIO_DELAY_MS = 700L
    }
}
