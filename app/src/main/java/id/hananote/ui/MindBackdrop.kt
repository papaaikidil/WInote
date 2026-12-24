package id.hananote.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import id.hananote.R
import java.io.File
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Latar bergerak presentasi mind map. Semua lapisan bergeser berlawanan dengan kamera dengan kecepatan
 * berbeda (yang jauh lebih pelan), sehingga perpindahan sorotan terasa seperti terbang.
 */
class MindBackdrop(private val context: Context, val kind: Int) {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()
    private val dst = RectF()
    private val born = SystemClock.uptimeMillis()

    private var base: Bitmap? = null
    private var layer: Bitmap? = null
    private var mist: BitmapShader? = null
    private val mistPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    // Video sendiri
    private var videoFile: File? = null
    private var host: ViewGroup? = null
    private var player: MediaPlayer? = null
    private var texture: TextureView? = null
    private var surface: Surface? = null
    private var videoBmp: Bitmap? = null
    private var videoReady = false

    private class Star(val x: Float, val y: Float, val depth: Int, val size: Float, val phase: Float, val speed: Float, val color: Int)

    private val stars: List<Star> = if (kind != NIGHT) emptyList() else Random(11).let { r ->
        val colors = intArrayOf(0xFFFFFF, 0xCFE0FF, 0xFFF0CC)
        List(330) { i ->
            val depth = if (i < 200) 0 else if (i < 290) 1 else 2
            Star(r.nextFloat(), r.nextFloat(), depth, (0.6f + r.nextFloat() * 0.7f) * (1f + depth * 0.65f), r.nextFloat() * 6.28f, 1.2f + r.nextFloat() * 2.8f, colors[r.nextInt(3)])
        }
    }

    /** Baca gambar latar (boleh di luar utas utama). */
    fun load() {
        fun res(id: Int): Bitmap? = runCatching {
            BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })
        }.getOrNull()
        when (kind) {
            NIGHT -> base = res(R.drawable.latar_malam)
            SUNSET -> {
                base = res(R.drawable.latar_sore)
                layer = res(R.drawable.latar_awan)
            }
            FOREST -> {
                base = res(R.drawable.latar_hutan)
                res(R.drawable.latar_kabut)?.let { mist = BitmapShader(it, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
            }
            CUSTOM -> {
                val f = customFile(context)
                if (!f.exists()) return
                if (isVideo(f)) videoFile = f else base = photo(f)
            }
        }
    }

    private fun photo(f: File): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)) { dec, info, _ ->
                dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val big = max(info.size.width, info.size.height)
                if (big > 2560) {
                    val s = 2560f / big
                    dec.setTargetSize((info.size.width * s).roundToInt().coerceAtLeast(1), (info.size.height * s).roundToInt().coerceAtLeast(1))
                }
            }
        } else {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, o)
            var sample = 1
            while (max(o.outWidth, o.outHeight) / sample > 2560) sample *= 2
            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }.getOrNull()

    // ---------------- video ----------------

    /** Putar video latar (tanpa suara, berulang). [root] menampung TextureView kecil di belakang layar. */
    fun play(root: ViewGroup, onFrame: () -> Unit) {
        val file = videoFile ?: return
        if (texture != null) return
        host = root
        val size = CardFiles.videoSize(file) ?: (1280 to 720)
        val s = min(1f, 1280f / max(size.first, size.second))
        if (videoBmp == null) videoBmp = runCatching {
            Bitmap.createBitmap((size.first * s).roundToInt().coerceAtLeast(2), (size.second * s).roundToInt().coerceAtLeast(2), Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return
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
                }.onFailure { stop() }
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
        root.addView(tv, 0, FrameLayout.LayoutParams(16, 16))
    }

    /** Hentikan video (gambar terakhirnya tetap dipakai). */
    fun stop() {
        val p = player
        player = null
        if (p != null) {
            runCatching { p.stop() }
            runCatching { p.release() }
        }
        surface?.let { runCatching { it.release() } }
        surface = null
        texture?.let { tv -> runCatching { host?.removeView(tv) } }
        texture = null
    }

    // ---------------- gambar ----------------

    /** Gambar latar selebar [w] x [h] piksel untuk kamera di ([cx], [cy]) berskala [cs]. */
    fun draw(c: Canvas, w: Float, h: Float, cx: Float, cy: Float, cs: Float) {
        val t = (SystemClock.uptimeMillis() - born) / 1000f
        val unit = min(w, h) / 1000f
        val px = -cx * unit
        val py = -cy * unit
        val zoom = (ln(cs.coerceAtLeast(0.05f)) * 0.035f).coerceIn(-0.05f, 0.07f)
        c.drawColor(if (kind == FOREST) 0xFF102418.toInt() else 0xFF0A1024.toInt())
        paint.alpha = 255
        when (kind) {
            NIGHT -> night(c, w, h, px, py, zoom, t, unit)
            SUNSET -> sunset(c, w, h, px, py, zoom, t)
            FOREST -> forest(c, w, h, px, py, zoom, t, unit)
            CUSTOM -> {
                val b = if (videoReady) videoBmp else base ?: return
                if (b == null) return
                if (videoFile != null) cover(c, b, w, h, 1.12f + zoom, px * 0.14f, py * 0.14f)
                else cover(c, b, w, h, 1.18f + 0.06f * sin(t / 7f) + zoom, px * 0.18f + w * 0.03f * sin(t / 11f), py * 0.18f + h * 0.025f * sin(t / 13f))
            }
        }
    }

    /** Penuhi layar dengan [b] diperbesar [scale] kali; geseran dibatasi supaya tepinya tidak kelihatan. */
    private fun cover(c: Canvas, b: Bitmap, w: Float, h: Float, scale: Float, dx: Float, dy: Float) {
        val s = max(w / b.width, h / b.height) * scale.coerceAtLeast(1.01f)
        val bw = b.width * s
        val bh = b.height * s
        val mx = ((bw - w) / 2f).coerceAtLeast(0.5f)
        val my = ((bh - h) / 2f).coerceAtLeast(0.5f)
        val ox = (w - bw) / 2f + mx * tanh(dx / mx)
        val oy = (h - bh) / 2f + my * tanh(dy / my)
        matrix.setScale(s, s)
        matrix.postTranslate(ox, oy)
        c.drawBitmap(b, matrix, paint)
    }

    private fun wrap(v: Float, size: Float): Float = v - floor(v / size) * size

    private fun night(c: Canvas, w: Float, h: Float, px: Float, py: Float, zoom: Float, t: Float, unit: Float) {
        base?.let { cover(c, it, w, h, 1.16f + zoom, px * 0.07f + w * 0.02f * sin(t / 17f), py * 0.07f) }
        for (s in stars) {
            val f = DEPTH[s.depth]
            val x = wrap(s.x * w + px * f + t * (1.5f + s.depth * 2.5f), w)
            val y = wrap(s.y * h + py * f, h)
            val blink = 0.62f + 0.38f * sin(t * s.speed + s.phase)
            val r = s.size * max(unit, 0.8f)
            if (s.depth == 2) {
                paint.color = s.color or (((blink * 60).toInt()) shl 24)
                c.drawCircle(x, y, r * 2.6f, paint)
            }
            paint.color = s.color or (((blink * 255).toInt()) shl 24)
            c.drawCircle(x, y, r, paint)
        }
        // Bintang jatuh sesekali.
        val every = 6.5f
        val n = floor(t / every).toInt()
        val p = (t - n * every - 1.5f) / 0.9f
        if (p in 0f..1f) {
            val r = Random(n + 100)
            val len = w * 0.16f
            val x = w * (0.25f + r.nextFloat() * 0.7f) - p * w * 0.3f
            val y = h * (0.05f + r.nextFloat() * 0.35f) + p * w * 0.13f
            val a = (sin(p * PI.toFloat()) * 235).toInt().coerceIn(0, 255)
            paint.shader = LinearGradient(x, y, x + len * 0.92f, y - len * 0.4f, (a shl 24) or 0xFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
            paint.strokeWidth = 2.4f * max(unit, 0.8f)
            paint.strokeCap = Paint.Cap.ROUND
            c.drawLine(x, y, x + len * 0.92f, y - len * 0.4f, paint)
            paint.shader = null
        }
    }

    private fun sunset(c: Canvas, w: Float, h: Float, px: Float, py: Float, zoom: Float, t: Float) {
        base?.let { cover(c, it, w, h, 1.14f + zoom, px * 0.08f, py * 0.05f) }
        val cloud = layer ?: return
        // Dua lapis awan: yang jauh kecil dan pelan, yang dekat besar dan lebih cepat.
        fun row(width: Float, top: Float, speed: Float, f: Float, alpha: Int, shift: Float) {
            val height = width * cloud.height / cloud.width
            val y = top + (h * 0.12f) * tanh(py * f * 0.5f / h)
            var x = wrap(shift * width - t * speed * w + px * f, width) - width
            paint.color = -1
            paint.alpha = alpha
            while (x < w) {
                dst.set(x, y, x + width + 1f, y + height)
                c.drawBitmap(cloud, null, dst, paint)
                x += width
            }
        }
        row(max(w, h) * 1.25f, h * 0.20f, 0.006f, 0.16f, 185, 0.55f)
        row(max(w, h) * 2.1f, -h * 0.04f, 0.015f, 0.42f, 255, 0f)
        paint.alpha = 255
    }

    private fun forest(c: Canvas, w: Float, h: Float, px: Float, py: Float, zoom: Float, t: Float, unit: Float) {
        base?.let {
            cover(c, it, w, h, 1.2f + 0.07f * sin(t / 6f) + zoom * 1.6f, px * 0.22f + w * 0.05f * sin(t / 9f), py * 0.22f + h * 0.04f * sin(t / 12f))
        }
        val shader = mist ?: return
        fun fog(size: Float, vx: Float, vy: Float, f: Float, alpha: Int, shift: Float) {
            matrix.setScale(size, size)
            matrix.postTranslate((t * vx + shift) * unit + px * f, t * vy * unit + py * f)
            shader.setLocalMatrix(matrix)
            mistPaint.shader = shader
            mistPaint.alpha = alpha
            c.drawRect(0f, 0f, w, h, mistPaint)
        }
        val s = max(w, h) / 1024f
        fog(s * 1.3f, 38f, 7f, 0.38f, 135, 0f)
        fog(s * 2.2f, 78f, -12f, 0.72f, 105, 700f)
    }

    companion object {
        const val NONE = 0
        const val NIGHT = 1
        const val SUNSET = 2
        const val FOREST = 3
        const val CUSTOM = 4
        private val DEPTH = floatArrayOf(0.12f, 0.3f, 0.65f)

        /** Salinan foto/video latar pilihan pengguna. */
        fun customFile(context: Context) = File(context.filesDir, "latar_presentasi")

        private fun isVideo(f: File): Boolean = runCatching {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(f.path)
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes" &&
                    r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.startsWith("video") == true
            } finally {
                r.release()
            }
        }.getOrDefault(false)

        /** Salin foto/video [uri] jadi latar presentasi. */
        fun import(context: Context, uri: Uri): Boolean = runCatching {
            val tmp = File(context.filesDir, "latar_presentasi.tmp")
            context.contentResolver.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            customFile(context).delete()
            tmp.renameTo(customFile(context))
        }.getOrDefault(false)
    }
}
