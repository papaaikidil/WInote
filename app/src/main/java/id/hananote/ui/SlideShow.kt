@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package id.hananote.ui

import kotlin.math.sqrt
import kotlin.math.sin
import kotlin.math.ln
import kotlin.math.exp
import kotlin.math.PI
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material3.Slider
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import android.app.Presentation
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.view.Display
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import id.hananote.data.AnimEffect
import id.hananote.data.CrashLog
import id.hananote.data.PageContent
import id.hananote.data.PageItem
import id.hananote.data.PageMeta
import id.hananote.data.Repository
import id.hananote.data.Scene
import id.hananote.data.SlideTransition
import id.hananote.data.Stroke
import id.hananote.data.TextItem
import id.hananote.ink.ImageCache
import id.hananote.ink.InkRenderer
import id.hananote.ink.LaserTrail
import id.hananote.ink.SlideMotion
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Memutar catatan sebagai slide: animasi masuk tiap objek dan transisi antarhalaman. */
object SlideShow {
    const val EXTRA_NOTE = "note_id"
    const val EXTRA_PAGE = "page"

    fun start(context: Context, noteId: String, page: Int) {
        context.startActivity(
            Intent(context, SlideShowActivity::class.java)
                .putExtra(EXTRA_NOTE, noteId)
                .putExtra(EXTRA_PAGE, page),
        )
    }

    /** Langkah animasi halaman ini: nomor urut yang dipakai, dari kecil ke besar. */
    fun orders(c: PageContent): IntArray {
        val set = java.util.TreeSet<Int>()
        for (s in c.strokes) s.anim?.let { set.add(it.order) }
        for (t in c.texts) t.anim?.let { set.add(it.order) }
        for (i in c.items) i.anim?.let { set.add(it.order) }
        return set.toIntArray()
    }

    /** Langkah pindah kamera disimpan sebagai bilangan sangat negatif: CAMERA + nomor titik kunjung. */
    const val CAMERA = Int.MIN_VALUE
    private const val OVERVIEW = 100_000

    fun isCamera(beat: Int) = beat <= CAMERA + OVERVIEW

    fun sceneOf(beat: Int) = beat - CAMERA

    /**
     * Langkah-langkah satu halaman. Halaman biasa: nomor animasinya. Halaman kanvas: terbang ke tiap titik kunjung,
     * diikuti animasi benda yang pusatnya ada di dalamnya, lalu di akhir kamera mundur melihat seluruh halaman.
     */
    fun beats(page: PageMeta, c: PageContent): IntArray {
        val all = orders(c)
        if (page.scenes.isEmpty()) return all
        val owner = HashMap<Int, Int>()
        fun claim(order: Int, x: Float, y: Float) {
            val i = page.scenes.indexOfFirst { x >= it.l && x <= it.r && y >= it.t && y <= it.b }
            if (i >= 0) owner[order] = min(i, owner[order] ?: i)
        }
        val r = RectF()
        for (s in c.strokes) s.anim?.let { claim(it.order, s.bounds.centerX(), s.bounds.centerY()) }
        for (t in c.texts) t.anim?.let { InkRenderer.textBounds(t, r); claim(it.order, r.centerX(), r.centerY()) }
        for (i in c.items) i.anim?.let { InkRenderer.itemBounds(i, r); claim(it.order, r.centerX(), r.centerY()) }
        val out = ArrayList<Int>()
        for (k in page.scenes.indices) {
            out.add(CAMERA + k)
            all.filter { owner[it] == k }.forEach { out.add(it) }
        }
        out.add(CAMERA + OVERVIEW)
        all.filter { it !in owner }.forEach { out.add(it) }
        return out.toIntArray()
    }

    /** Panjang semua goresan (satuan halaman), untuk lama animasi "Tertulis". */
    fun inkLength(ss: List<Stroke>): Float {
        var len = 0f
        for (s in ss) for (i in 1 until s.size) len += hypot(s.xs[i] - s.xs[i - 1], s.ys[i] - s.ys[i - 1])
        return len
    }

    /** Lama animasi "Tertulis" untuk tulisan sepanjang [len]: kira-kira kecepatan menulis biasa, 0,6–6 detik. */
    fun writeDuration(len: Float): Long = (len / 750f * 1000f).toLong().coerceIn(600L, 6000L)
}

/**
 * Keadaan pemutaran yang dibagi semua layar (perangkat ini dan proyektor): halaman, langkah animasi yang sudah
 * tampil, dan animasi yang sedang berjalan. Hanya diubah di utas utama.
 */
class SlideController(val pages: List<PageMeta>, val dir: File, startPage: Int) {
    enum class Kind { STEP, PAGE }

    class Anim(
        val kind: Kind,
        val start: Long,
        val duration: Long,
        val fromPage: Int,
        val fromStep: Int,
        val toPage: Int,
        val toStep: Int,
        val back: Boolean,
        val transition: SlideTransition,
    )

    private val contents = arrayOfNulls<PageContent>(pages.size)
    private val orderCache = arrayOfNulls<IntArray>(pages.size)

    var page = startPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        private set
    var step = 0
        private set
    var ended = false
        private set
    var anim: Anim? = null
        private set

    private val views = ArrayList<SlideView>()

    /** Sorotan frame dan gerak kamera; sama di semua layar. */
    var look = SlideLook()
        set(value) {
            field = value
            for (v in views) v.invalidate()
        }
    /** Halaman atau langkah berubah (untuk tulisan "Slide 3 dari 12" di layar). */
    var onChanged: (() -> Unit)? = null
    /** Lewat slide terakhir: pemutaran selesai. */
    var onExit: (() -> Unit)? = null

    fun attach(v: SlideView) { views.add(v) }
    fun detach(v: SlideView) { views.remove(v) }

    fun content(p: Int): PageContent? = contents.getOrNull(p)

    fun setContent(p: Int, c: PageContent) {
        contents[p] = c
        orderCache[p] = SlideShow.beats(pages[p], c)
        for (v in views) v.onContentLoaded(p)
        onChanged?.invoke()
    }

    /** Langkah-langkah halaman [p] (kosong bila belum dimuat atau tanpa animasi). */
    fun orders(p: Int): IntArray = orderCache.getOrNull(p) ?: IntArray(0)

    fun steps(p: Int): Int = orders(p).size

    /** Titik kunjung yang dilihat kamera sesudah [k] langkah; null = seluruh halaman. */
    fun sceneAt(p: Int, k: Int): Scene? {
        val os = orders(p)
        for (i in min(k, os.size) - 1 downTo 0) if (SlideShow.isCamera(os[i])) return pages[p].scenes.getOrNull(SlideShow.sceneOf(os[i]))
        return null
    }

    /** Langkah ke-[k] (1..) halaman [p] memindahkan kamera, bukan memunculkan benda. */
    fun isCameraStep(p: Int, k: Int): Boolean = orders(p).getOrNull(k - 1)?.let { SlideShow.isCamera(it) } == true

    /** Isi halaman [p] yang tampil setelah [k] langkah. */
    fun visibleContent(p: Int, k: Int): PageContent? {
        val c = contents.getOrNull(p) ?: return null
        val os = orders(p)
        if (os.isEmpty()) return c
        val seen = HashSet<Int>()
        for (i in 0 until min(k, os.size)) seen.add(os[i])
        return PageContent(
            c.strokes.filterTo(ArrayList()) { it.anim == null || it.anim!!.order in seen },
            c.texts.filterTo(ArrayList()) { it.anim == null || it.anim!!.order in seen },
            c.items.filterTo(ArrayList()) { it.anim == null || it.anim!!.order in seen },
        )
    }

    /** Objek yang muncul pada langkah ke-[k] (1..) halaman [p]. */
    fun stepContent(p: Int, k: Int): PageContent? {
        val c = contents.getOrNull(p) ?: return null
        val o = orders(p).getOrNull(k - 1) ?: return null
        return PageContent(
            c.strokes.filterTo(ArrayList()) { it.anim?.order == o },
            c.texts.filterTo(ArrayList()) { it.anim?.order == o },
            c.items.filterTo(ArrayList()) { it.anim?.order == o },
        )
    }

    /** Lama animasi langkah ke-[k]: efek terlama di antara objeknya. */
    fun stepDuration(p: Int, k: Int): Long {
        val g = stepContent(p, k) ?: return 0L
        var d = 0L
        val effects = HashSet<AnimEffect>()
        g.strokes.forEach { s -> s.anim?.let { effects.add(it.effect) } }
        g.texts.forEach { t -> t.anim?.let { effects.add(it.effect) } }
        g.items.forEach { i -> i.anim?.let { effects.add(it.effect) } }
        for (e in effects) {
            d = max(d, if (e == AnimEffect.WRITE) writeDuration(g) else e.durationMs)
        }
        return d
    }

    private fun writeDuration(g: PageContent): Long {
        val ink = g.strokes.filter { it.anim?.effect == AnimEffect.WRITE }
        return if (ink.isEmpty()) AnimEffect.FADE.durationMs else SlideShow.writeDuration(SlideShow.inkLength(ink))
    }

    /** Kemajuan animasi yang berjalan, 0..1. */
    fun progress(now: Long = SystemClock.uptimeMillis()): Float {
        val a = anim ?: return 1f
        if (a.duration <= 0L) return 1f
        return ((now - a.start).toFloat() / a.duration).coerceIn(0f, 1f)
    }

    fun next() {
        if (anim != null) { settle(); return }
        if (ended) { onExit?.invoke(); return }
        val n = steps(page)
        if (step < n) {
            val k = step + 1
            val dur = if (isCameraStep(page, k)) flight(page) else stepDuration(page, k)
            begin(Anim(Kind.STEP, SystemClock.uptimeMillis(), dur, page, step, page, k, false, SlideTransition.NONE))
        } else if (page < pages.size - 1) {
            val to = page + 1
            val tr = pages[to].slideTransition
            begin(Anim(Kind.PAGE, SystemClock.uptimeMillis(), tr.durationMs, page, step, to, 0, false, tr))
        } else {
            ended = true
            changed()
        }
    }

    fun prev() {
        if (anim != null) settle()
        if (ended) { ended = false; changed(); return }
        if (step > 0) {
            if (isCameraStep(page, step)) {
                begin(Anim(Kind.STEP, SystemClock.uptimeMillis(), flight(page), page, step, page, step - 1, true, SlideTransition.NONE))
            } else {
                step--
                changed()
            }
        } else if (page > 0) {
            val to = page - 1
            val tr = pages[page].slideTransition
            begin(Anim(Kind.PAGE, SystemClock.uptimeMillis(), tr.durationMs, page, 0, to, steps(to), true, tr))
        }
    }

    /** Loncat ke halaman [p] (tanpa transisi), semua animasinya belum tampil. */
    fun jump(p: Int) {
        if (p !in pages.indices) return
        anim = null
        ended = false
        page = p
        step = 0
        changed()
    }

    private fun flight(p: Int): Long = if (pages[p].cut) 0L else if (look.arc) 1600L else 1100L

    private fun begin(a: Anim) {
        anim = a
        if (a.duration <= 0L) { settle(); return }
        onChanged?.invoke()
        for (v in views) v.invalidate()
        Choreographer.getInstance().postFrameCallback(frame)
    }

    /** Selesaikan animasi yang berjalan: langsung ke keadaan akhirnya. */
    fun settle() {
        val a = anim ?: return
        anim = null
        page = a.toPage
        step = a.toStep
        changed()
    }

    private fun changed() {
        for (v in views) v.onStateChanged()
        onChanged?.invoke()
    }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val a = anim ?: return
            if (SystemClock.uptimeMillis() - a.start >= a.duration) {
                settle()
                return
            }
            for (v in views) v.invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }
}

/**
 * Satu layar pemutar slide. Tiap layar menggambar sendiri pada ukurannya: keadaan halaman digambar sekali ke bitmap
 * (disimpan beberapa), objek yang sedang beranimasi digambar ke lapisannya sendiri lalu digerakkan tiap bingkai.
 */
class SlideView(
    context: Context,
    private val ctl: SlideController,
    private val laser: LaserTrail,
    private val interactive: Boolean,
) : View(context) {
    /** Ketuk bagian atas layar: tampilkan atau sembunyikan menu. */
    var onMenu: (() -> Unit)? = null
    /** Jari dipakai sebagai laser (bukan untuk pindah slide). */
    var fingerLaser = false

    private class Layer(
        val effect: AnimEffect,
        val bmp: Bitmap?,
        /** Kotak lapisan di halaman (satuan halaman). */
        val box: RectF,
        /** Untuk "Tertulis": goresan yang digambar sedikit demi sedikit. */
        val ink: List<Stroke>,
        val inkPoints: Int,
    )

    private val frames = object : LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            if (size > 8) {
                eldest?.value?.recycle()
                return true
            }
            return false
        }
    }
    private val layers = object : LinkedHashMap<String, List<Layer>>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Layer>>?): Boolean {
            if (size > 3) {
                eldest?.value?.forEach { it.bmp?.recycle() }
                return true
            }
            return false
        }
    }
    private val worker = Executors.newSingleThreadExecutor()
    private val pending = HashSet<String>()
    private var gone = false
    private val main = Handler(Looper.getMainLooper())

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val inkPath = Path()
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFB8BCC6.toInt()
        textAlign = Paint.Align.CENTER
    }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }
    private val pose = SlideMotion.Pose()
    private val spot = Spotlight()

    /** Ruang di sekeliling frame, supaya gradasi gelap dan buramnya kelihatan. */
    private val FRAME_MARGIN = 1.22f
    private val cam = Camera()
    private val mx = Matrix()
    private val rect = RectF()
    private val rect2 = RectF()
    private val dst = RectF()
    private val onLaser: () -> Unit = { postInvalidateOnAnimation() }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ctl.attach(this)
        laser.addListener(onLaser)
    }

    override fun onDetachedFromWindow() {
        gone = true
        ctl.detach(this)
        laser.removeListener(onLaser)
        worker.shutdownNow()
        frames.values.forEach { it.recycle() }
        frames.clear()
        layers.values.forEach { l -> l.forEach { it.bmp?.recycle() } }
        layers.clear()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        frames.values.forEach { it.recycle() }
        frames.clear()
        layers.values.forEach { l -> l.forEach { it.bmp?.recycle() } }
        layers.clear()
        spot.clear()
        pending.clear()
        onStateChanged()
    }

    fun onContentLoaded(p: Int) {
        spot.clear()
        frames.keys.filter { it.startsWith("$p:") }.forEach { k -> frames.remove(k)?.recycle() }
        if (p == ctl.page || p == ctl.page + 1) invalidate()
        if (p == ctl.page) prefetch()
    }

    fun onStateChanged() {
        invalidate()
        prefetch()
    }

    // ---------------- ukuran dan bitmap ----------------

    /** Kotak halaman [p] di layar ini (pas selayar, di tengah). */
    private fun fit(p: Int, out: RectF): RectF {
        val pg = ctl.pages[p]
        val s = min(width / pg.width, height / pg.height)
        val w = pg.width * s
        val h = pg.height * s
        val l = (width - w) / 2f
        val t = (height - h) / 2f
        out.set(l, t, l + w, t + h)
        return out
    }

    private fun scaleOf(p: Int, k: Int = ctl.step): Float = place(p, k, RectF()).width() / ctl.pages[p].width

    private fun canvasPage(p: Int) = ctl.pages[p].scenes.isNotEmpty()

    /** Kamera: titik tengah (satuan halaman) dan skala layar per satuan halaman. */
    private fun camera(p: Int, k: Int): FloatArray {
        val pg = ctl.pages[p]
        val sc = ctl.sceneAt(p, k)
        return if (sc == null) floatArrayOf(pg.width / 2f, pg.height / 2f, min(width / pg.width, height / pg.height))
        else floatArrayOf((sc.l + sc.r) / 2f, (sc.t + sc.b) / 2f, min(width / ((sc.r - sc.l) * FRAME_MARGIN), height / ((sc.b - sc.t) * FRAME_MARGIN)))
    }

    private fun lens(p: Int, cam: FloatArray, out: RectF): RectF {
        val pg = ctl.pages[p]
        val l = width / 2f - cam[0] * cam[2]
        val t = height / 2f - cam[1] * cam[2]
        out.set(l, t, l + pg.width * cam[2], t + pg.height * cam[2])
        return out
    }

    /** Letak halaman [p] di layar sesudah [k] langkah (halaman kanvas mengikuti kameranya). */
    private fun place(p: Int, k: Int, out: RectF): RectF = if (canvasPage(p)) lens(p, camera(p, k), out) else fit(p, out)

    /** Daerah layar yang dipakai gambar jadi halaman [p]. */
    private fun frameRect(p: Int, out: RectF): RectF {
        if (!canvasPage(p)) return fit(p, out)
        out.set(0f, 0f, width.toFloat(), height.toFloat())
        return out
    }

    private fun sceneBox(sc: Scene, page: RectF, s: Float, out: RectF): RectF {
        out.set(page.left + sc.l * s, page.top + sc.t * s, page.left + sc.r * s, page.top + sc.b * s)
        return out
    }

    private fun frameKey(p: Int, k: Int) = "$p:$k"
    private fun layerKey(p: Int, k: Int) = "$p:L$k"

    /** Di utas utama gambar sisipan dibuka saat itu juga, supaya tidak ada slide yang tersimpan tanpa gambarnya. */
    private inline fun <T> blocking(block: () -> T): T {
        val main = Looper.myLooper() == Looper.getMainLooper()
        val was = ImageCache.blockingOnMain
        if (main) ImageCache.blockingOnMain = true
        try {
            return block()
        } finally {
            if (main) ImageCache.blockingOnMain = was
        }
    }

    private fun renderFrame(p: Int, k: Int, w: Int): Bitmap? {
        val c = ctl.visibleContent(p, k) ?: return null
        return blocking { runCatching { InkRenderer.renderThumbnail(ctl.pages[p], c, w.coerceAtLeast(1), ctl.dir) }.getOrNull() }
    }

    private fun bounds(o: Any, out: RectF) {
        when (o) {
            is Stroke -> out.set(o.bounds.left - o.width, o.bounds.top - o.width, o.bounds.right + o.width, o.bounds.bottom + o.width)
            is TextItem -> InkRenderer.textBounds(o, out)
            is PageItem -> {
                InkRenderer.itemBounds(o, out)
                out.inset(-6f, -6f)
            }
        }
    }

    private fun renderLayers(p: Int, k: Int, s: Float): List<Layer>? {
        val g = ctl.stepContent(p, k) ?: return null
        val effects = LinkedHashSet<AnimEffect>()
        g.items.forEach { i -> i.anim?.let { effects.add(it.effect) } }
        g.texts.forEach { t -> t.anim?.let { effects.add(it.effect) } }
        g.strokes.forEach { st -> st.anim?.let { effects.add(it.effect) } }
        val out = ArrayList<Layer>()
        val r = RectF()
        for (e in effects) {
            val ink = if (e == AnimEffect.WRITE) g.strokes.filter { it.anim?.effect == e } else emptyList()
            val ss = if (e == AnimEffect.WRITE) emptyList() else g.strokes.filter { it.anim?.effect == e }
            val ts = g.texts.filter { it.anim?.effect == e }
            val its = g.items.filter { it.anim?.effect == e }
            val box = RectF()
            var first = true
            for (o in ss.asSequence<Any>() + ts.asSequence() + its.asSequence() + ink.asSequence()) {
                bounds(o, r)
                if (first) { box.set(r); first = false } else box.union(r)
            }
            if (first) continue
            box.inset(-4f, -4f)
            val bmp = if (ss.isEmpty() && ts.isEmpty() && its.isEmpty()) null else runCatching {
                val bw = (box.width() * s).roundToInt().coerceIn(1, 4096)
                val bh = (box.height() * s).roundToInt().coerceIn(1, 4096)
                val b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                val c = Canvas(b)
                c.scale(bw / box.width(), bh / box.height())
                c.translate(-box.left, -box.top)
                blocking { InkRenderer.drawLayers(c, ss, ts, its, ctl.dir, s, null, Paint(), Paint(), Path(), null) }
                b
            }.getOrNull()
            out.add(Layer(e, bmp, box, ink, ink.sumOf { it.size }))
        }
        return out
    }

    /** Gambar jadi setajam layar untuk halaman kanvas: hanya bagian yang dilihat kamera. */
    private fun renderView(p: Int, k: Int, vw: Int, vh: Int): Bitmap? {
        val c = ctl.visibleContent(p, k) ?: return null
        val pg = ctl.pages[p]
        val cam = camera(p, k)
        val at = lens(p, cam, RectF())
        return blocking {
            runCatching {
                val b = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888)
                val cv = Canvas(b)
                cv.save()
                cv.translate(at.left, at.top)
                cv.scale(cam[2], cam[2])
                InkRenderer.drawPage(cv, pg, c, ctl.dir, cam[2])
                cv.restore()
                b
            }.getOrNull()
        }
    }

    /** Seluruh halaman kanvas beresolusi cukup tinggi, dipakai selama kamera terbang. */
    private fun wide(p: Int, k: Int): Bitmap? {
        val key = "$p:W$k"
        frames[key]?.let { if (!it.isRecycled) return it }
        val w = wideWidth(p)
        val b = renderFrame(p, k, w) ?: return null
        frames[key] = b
        return b
    }

    private fun drawFlight(c: Canvas, a: SlideController.Anim, t: Float) {
        val p = a.toPage
        val b = wide(p, min(a.fromStep, a.toStep)) ?: return
        val e = SlideMotion.easeInOut(t)
        val from = camera(p, a.fromStep)
        val to = camera(p, a.toStep)
        val s0 = ctl.sceneAt(p, a.fromStep)
        val s1 = ctl.sceneAt(p, a.toStep)
        val pg = ctl.pages[p]
        val look = ctl.look
        // Antara dua frame: menjauh dulu, makin jauh jaraknya makin lebar, lalu mendekat di frame tujuan.
        var dip = 0f
        if (look.arc && s0 != null && s1 != null) {
            val whole = min(width / pg.width, height / pg.height)
            val both = min(width / (max(s0.r, s1.r) - min(s0.l, s1.l)), height / (max(s0.b, s1.b) - min(s0.t, s1.t)))
            val middle = sqrt(from[2] * to[2])
            val need = ln(middle / max(both, whole)).coerceAtLeast(0f)
            dip = max(0.15f + 0.45f * look.depth, need * (0.4f + 1.1f * look.depth))
            dip = min(dip, ln(middle / whole).coerceAtLeast(0.15f))
        }
        // Saat menjauh, geserannya dipusatkan di tengah perjalanan.
        val move = if (dip > 0f) SlideMotion.easeInOut(e) * 0.5f + e * 0.5f else e
        val scale = from[2] * (to[2] / from[2]).toDouble().pow(e.toDouble()).toFloat() * exp(-dip * sin(PI.toFloat() * e))
        val cam = floatArrayOf(
            from[0] + (to[0] - from[0]) * move,
            from[1] + (to[1] - from[1]) * move,
            scale,
        )
        val at = lens(p, cam, RectF())
        c.drawBitmap(b, null, at, paint)
        // Kotak sorotan ikut bergeser dari titik asal ke tujuan.
        val whole = Scene(0f, 0f, pg.width, pg.height)
        val x = s0 ?: whole
        val y = s1 ?: whole
        val now = Scene(x.l + (y.l - x.l) * move, x.t + (y.t - x.t) * move, x.r + (y.r - x.r) * move, x.b + (y.b - x.b) * move)
        // Selagi menjauh sorotannya menipis, supaya frame asal dan tujuan tetap terlihat.
        val thin = if (dip > 0f) 1f - 0.7f * sin(PI.toFloat() * e) else 1f
        val strength = ((if (s0 != null) 1f - e else 0f) + (if (s1 != null) e else 0f)) * thin
        val settled = pg.width * (if (s1 != null) to[2] else from[2])
        spot.draw(c, width, height, sceneBox(now, at, cam[2], RectF()), strength, look, "F$p:${min(a.fromStep, a.toStep)}", b, at, settled, resources.displayMetrics.density)
    }

    private fun frame(p: Int, k: Int): Bitmap? {
        if (width == 0 || height == 0 || p !in ctl.pages.indices) return null
        val key = frameKey(p, k)
        frames[key]?.let { if (!it.isRecycled) return it }
        val b = (if (canvasPage(p)) renderView(p, k, width, height) else renderFrame(p, k, fit(p, rect2).width().roundToInt())) ?: return null
        frames[key] = b
        return b
    }

    private fun stepLayers(p: Int, k: Int): List<Layer>? {
        val key = layerKey(p, k)
        layers[key]?.let { l -> if (l.none { it.bmp?.isRecycled == true }) return l }
        val l = renderLayers(p, k, scaleOf(p, k)) ?: return null
        layers[key] = l
        return l
    }

    /** Siapkan di latar apa yang akan dibutuhkan berikutnya, supaya ketukan berikutnya langsung jalan. */
    private fun prefetch() {
        if (width == 0 || height == 0) return
        val p = ctl.page
        val k = ctl.step
        if (k < ctl.steps(p)) {
            queueLayers(p, k + 1)
            queueFrame(p, k + 1)
        } else if (p + 1 < ctl.pages.size) {
            queueFrame(p + 1, 0)
        }
        queueFrame(p, k)
        if (k < ctl.steps(p) && ctl.isCameraStep(p, k + 1)) queueWide(p, k)
    }

    private fun queueWide(p: Int, k: Int) {
        val key = "$p:W$k"
        if (p !in ctl.pages.indices || ctl.content(p) == null || frames.containsKey(key) || key in pending) return
        pending.add(key)
        val w = wideWidth(p)
        val vw = width
        val vh = height
        worker.execute {
            val b = renderFrame(p, k, w)
            main.post {
                pending.remove(key)
                if (b == null) return@post
                if (gone || vw != width || vh != height || frames.containsKey(key)) { b.recycle(); return@post }
                frames[key] = b
            }
        }
    }

    private fun wideWidth(p: Int): Int = min(3072f, min(width * 2f, 3072f * ctl.pages[p].width / ctl.pages[p].height)).roundToInt()

    private fun queueFrame(p: Int, k: Int) {
        val key = frameKey(p, k)
        if (p !in ctl.pages.indices || ctl.content(p) == null || frames.containsKey(key) || key in pending) return
        pending.add(key)
        val w = fit(p, RectF()).width().roundToInt()
        val vw = width
        val vh = height
        val zoomed = canvasPage(p)
        worker.execute {
            val b = if (zoomed) renderView(p, k, vw, vh) else renderFrame(p, k, w)
            main.post {
                pending.remove(key)
                if (b == null) return@post
                if (gone || vw != width || vh != height || frames.containsKey(key)) { b.recycle(); return@post }
                frames[key] = b
                invalidate()
            }
        }
    }

    private fun queueLayers(p: Int, k: Int) {
        val key = layerKey(p, k)
        if (p !in ctl.pages.indices || ctl.content(p) == null || layers.containsKey(key) || key in pending) return
        pending.add(key)
        val s = scaleOf(p, k)
        val vw = width
        val vh = height
        worker.execute {
            val l = renderLayers(p, k, s)
            main.post {
                pending.remove(key)
                if (l == null) return@post
                if (gone || vw != width || vh != height || layers.containsKey(key)) { l.forEach { it.bmp?.recycle() }; return@post }
                layers[key] = l
            }
        }
    }

    // ---------------- menggambar ----------------

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0xFF000000.toInt())
        if (width == 0 || height == 0 || ctl.pages.isEmpty()) return
        val a = ctl.anim
        val t = ctl.progress()
        when {
            ctl.ended && a == null -> drawEnd(canvas)
            a != null && a.kind == SlideController.Kind.PAGE -> drawTransition(canvas, a, t)
            a != null && a.kind == SlideController.Kind.STEP -> drawStep(canvas, a, t)
            else -> drawSettled(canvas, ctl.page, ctl.step)
        }
        if (!ctl.ended || a != null) drawLaser(canvas, if (a != null && a.kind == SlideController.Kind.PAGE) a.toPage else ctl.page)
    }

    private fun drawSettled(c: Canvas, p: Int, k: Int) {
        val b = frame(p, k)
        if (b == null) {
            textPaint.textSize = 18f * resources.displayMetrics.density
            c.drawText("Memuat…", width / 2f, height / 2f, textPaint)
            return
        }
        c.drawBitmap(b, null, frameRect(p, rect), paint)
        if (!canvasPage(p)) return
        val sc = ctl.sceneAt(p, k) ?: return
        val cam = camera(p, k)
        val box = sceneBox(sc, lens(p, cam, RectF()), cam[2], RectF())
        spot.draw(c, width, height, box, 1f, ctl.look, "S$p:$k", b, rect, rect.width(), resources.displayMetrics.density)
    }

    private fun drawStep(c: Canvas, a: SlideController.Anim, t: Float) {
        val p = a.toPage
        if (ctl.isCameraStep(p, if (a.back) a.fromStep else a.toStep)) {
            drawFlight(c, a, t)
            return
        }
        drawSettled(c, p, a.fromStep)
        val ls = stepLayers(p, a.toStep) ?: return
        val f = place(p, a.toStep, rect)
        val s = f.width() / ctl.pages[p].width
        val dur = a.duration.coerceAtLeast(1L)
        for (l in ls) {
            // Efek yang lebih singkat dari langkahnya selesai lebih dulu.
            val own = when (l.effect) {
                AnimEffect.WRITE -> dur
                else -> l.effect.durationMs.coerceAtLeast(1L)
            }
            val lt = ((t * dur) / own).coerceIn(0f, 1f)
            dst.set(f.left + l.box.left * s, f.top + l.box.top * s, f.left + l.box.right * s, f.top + l.box.bottom * s)
            SlideMotion.pose(l.effect, lt, pose, dst.right, width - dst.left, dst.bottom, height - dst.top)
            l.bmp?.let { bmp -> if (!bmp.isRecycled) drawPosed(c, bmp, dst, pose) }
            if (l.ink.isNotEmpty()) drawInk(c, p, a.toStep, l, lt)
        }
    }

    private fun drawPosed(c: Canvas, bmp: Bitmap, d: RectF, ps: SlideMotion.Pose) {
        if (ps.alpha <= 0f) return
        val save = c.save()
        c.translate(ps.dx, ps.dy)
        if (ps.rotation != 0f) c.rotate(ps.rotation, d.centerX(), d.centerY())
        if (ps.scale != 1f) c.scale(ps.scale, ps.scale, d.centerX(), d.centerY())
        if (ps.reveal < 1f) c.clipRect(d.left, d.top, d.left + d.width() * ps.reveal, d.bottom)
        paint.alpha = (ps.alpha * 255f).roundToInt().coerceIn(0, 255)
        c.drawBitmap(bmp, null, d, paint)
        paint.alpha = 255
        c.restoreToCount(save)
    }

    /** "Tertulis": goresan digambar titik demi titik menurut urutan menulisnya. */
    private fun drawInk(c: Canvas, p: Int, k: Int, l: Layer, t: Float) {
        val f = place(p, k, rect)
        val s = f.width() / ctl.pages[p].width
        var budget = (l.inkPoints * t).roundToInt()
        if (budget <= 0) return
        val save = c.save()
        c.translate(f.left, f.top)
        c.scale(s, s)
        c.clipRect(0f, 0f, ctl.pages[p].width, ctl.pages[p].height)
        for (st in l.ink) {
            if (budget <= 0) break
            val n = min(budget, st.size)
            InkRenderer.drawPoints(c, st.tool, st.color, st.width, st.xs, st.ys, st.ps, n, inkPaint, inkPath, st.fill, st.edge)
            budget -= st.size
        }
        c.restoreToCount(save)
    }

    private fun drawTransition(c: Canvas, a: SlideController.Anim, t: Float) {
        val from = frame(a.fromPage, a.fromStep)
        val to = frame(a.toPage, a.toStep)
        val fr = frameRect(a.fromPage, RectF())
        val tr = frameRect(a.toPage, RectF())
        val e = SlideMotion.easeInOut(t)
        val w = width.toFloat()
        fun draw(b: Bitmap?, r: RectF, dx: Float = 0f, alpha: Float = 1f, scale: Float = 1f) {
            if (b == null || b.isRecycled || alpha <= 0f) return
            val save = c.save()
            c.translate(dx, 0f)
            if (scale != 1f) c.scale(scale, scale, width / 2f, height / 2f)
            paint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
            c.drawBitmap(b, null, r, paint)
            paint.alpha = 255
            c.restoreToCount(save)
        }
        val back = a.back
        when (a.transition) {
            SlideTransition.NONE -> draw(to, tr)
            SlideTransition.FADE -> {
                draw(from, fr, alpha = 1f - e)
                draw(to, tr, alpha = e)
            }
            SlideTransition.PUSH -> {
                val dir = if (back) 1f else -1f
                draw(from, fr, dx = dir * w * e)
                draw(to, tr, dx = -dir * w * (1f - e))
            }
            SlideTransition.COVER -> {
                if (!back) {
                    draw(from, fr)
                    val dx = w * (1f - e)
                    c.drawRect(tr.left + dx - 18f, tr.top, tr.left + dx, tr.bottom, shadow)
                    draw(to, tr, dx = dx)
                } else {
                    draw(to, tr)
                    val dx = w * e
                    c.drawRect(fr.left + dx - 18f, fr.top, fr.left + dx, fr.bottom, shadow)
                    draw(from, fr, dx = dx)
                }
            }
            SlideTransition.ZOOM -> {
                val outScale = if (back) 1f - 0.2f * e else 1f + 0.25f * e
                val inScale = if (back) 1.25f - 0.25f * e else 0.8f + 0.2f * e
                draw(from, fr, alpha = 1f - e, scale = outScale)
                draw(to, tr, alpha = e, scale = inScale)
            }
            SlideTransition.FLIP -> {
                val sign = if (back) -1f else 1f
                if (t < 0.5f) flip(c, from, fr, sign * 180f * t) else flip(c, to, tr, sign * (180f * t - 180f))
            }
        }
    }

    private fun flip(c: Canvas, b: Bitmap?, r: RectF, deg: Float) {
        if (b == null || b.isRecycled) return
        cam.save()
        cam.setLocation(0f, 0f, -max(width, height) / 72f * 1.6f)
        cam.rotateY(deg)
        cam.getMatrix(mx)
        cam.restore()
        mx.preTranslate(-width / 2f, -height / 2f)
        mx.postTranslate(width / 2f, height / 2f)
        val save = c.save()
        c.concat(mx)
        c.drawBitmap(b, null, r, paint)
        c.restoreToCount(save)
    }

    private fun drawEnd(c: Canvas) {
        if (!interactive) return
        textPaint.textSize = 18f * resources.displayMetrics.density
        c.drawText("Akhir presentasi · ketuk untuk keluar", width / 2f, height / 2f, textPaint)
    }

    private fun drawLaser(c: Canvas, p: Int) {
        if (p !in ctl.pages.indices) return
        val f = place(p, ctl.step, rect)
        val s = f.width() / ctl.pages[p].width
        val save = c.save()
        c.translate(f.left, f.top)
        c.scale(s, s)
        c.clipRect(0f, 0f, ctl.pages[p].width, ctl.pages[p].height)
        laser.draw(c, 1f / s * (resources.displayMetrics.density / 2f).coerceAtLeast(1f))
        c.restoreToCount(save)
        if (laser.visible()) postInvalidateOnAnimation()
    }

    // ---------------- sentuhan ----------------

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            when {
                e.y < height * 0.12f -> onMenu?.invoke()
                e.x < width * 0.3f -> ctl.prev()
                else -> ctl.next()
            }
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (abs(vx) < abs(vy) * 1.2f || abs(vx) < 600f) return false
            if (vx < 0) ctl.next() else ctl.prev()
            return true
        }
    })

    private var lasering = false

    private fun toPage(x: Float, y: Float, out: FloatArray): Boolean {
        val p = ctl.page
        if (p !in ctl.pages.indices) return false
        val f = place(p, ctl.step, rect)
        val s = f.width() / ctl.pages[p].width
        out[0] = (x - f.left) / s
        out[1] = (y - f.top) / s
        return true
    }

    private val pt = FloatArray(2)

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!interactive) return false
        val stylus = e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS || e.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER
        if (stylus || fingerLaser || lasering) {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> if (toPage(e.x, e.y, pt)) { lasering = true; laser.start(pt[0], pt[1]) }
                MotionEvent.ACTION_MOVE -> if (lasering && toPage(e.x, e.y, pt)) {
                    for (h in 0 until e.historySize) {
                        if (toPage(e.getHistoricalX(h), e.getHistoricalY(h), pt)) laser.add(pt[0], pt[1])
                    }
                    if (toPage(e.x, e.y, pt)) laser.add(pt[0], pt[1])
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (lasering) { lasering = false; laser.end() }
            }
            invalidate()
            return true
        }
        return gestures.onTouchEvent(e)
    }
}

/** Layar presentasi (proyektor atau monitor) yang ikut memutar slide yang sama. */
class SlidePresentation(context: Context, display: Display, ctl: SlideController, laser: LaserTrail) : Presentation(context, display) {
    private val stage = SlideView(context, ctl, laser, interactive = false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(stage)
    }
}

/** Layar pemutar slide: layar penuh, ketuk/geser/tombol untuk lanjut, pena untuk laser. */
class SlideShowActivity : ComponentActivity() {
    private var ctl: SlideController? = null
    private var stage: SlideView? = null
    private var presentation: SlidePresentation? = null
    private var displays: DisplayManager? = null
    private val laser = LaserTrail()
    private val recorder = ShowRecorder(this)
    private var noteTitle = "presentasi"

    private var menu by mutableStateOf(true)
    private var lookPanel by mutableStateOf(false)
    private var look by mutableStateOf(SlideLook())
    private var canvasNote by mutableStateOf(false)
    private var counter by mutableStateOf("")
    private var fingerLaser by mutableStateOf(false)
    private var hint by mutableStateOf(true)

    private val displayWatch = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) { if (presentation == null) showOnScreen() }
        override fun onDisplayRemoved(displayId: Int) {
            if (presentation?.display?.displayId == displayId) presentation = null
        }
        override fun onDisplayChanged(displayId: Int) = Unit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.decorView.setBackgroundColor(Color.BLACK)
        val noteId = intent.getStringExtra(SlideShow.EXTRA_NOTE)
        if (noteId == null) { finish(); return }
        val start = intent.getIntExtra(SlideShow.EXTRA_PAGE, 0)
        CrashLog.note("putar slide dari halaman ${start + 1}")
        val repo = Repository.get(applicationContext)
        noteTitle = repo.notes.value.firstOrNull { it.id == noteId }?.title?.takeIf { it.isNotBlank() } ?: noteTitle
        lifecycleScope.launch {
            val every = withContext(repo.writeDispatcher) { repo.loadPages(noteId) }
            val pages = every.filter { !it.skip }
            if (pages.isEmpty()) {
                if (every.isNotEmpty()) android.widget.Toast.makeText(applicationContext, "Semua halaman ditandai tidak ikut presentasi.", android.widget.Toast.LENGTH_LONG).show()
                finish()
                return@launch
            }
            // Halaman awal digeser sebanyak halaman yang dilewati di depannya.
            val c = SlideController(pages, repo.noteDir(noteId), every.take(start).count { !it.skip })
            ctl = c
            canvasNote = pages.any { it.scenes.isNotEmpty() }
            look = SlideLook.load(applicationContext)
            c.look = look
            c.onChanged = { updateCounter() }
            c.onExit = { finish() }
            build(c)
            // Halaman yang diputar dimuat lebih dulu, lalu sesudahnya, lalu sebelumnya.
            val order = (c.page until pages.size) + (0 until c.page).reversed()
            for (i in order) {
                val content = withContext(repo.writeDispatcher) { runCatching { repo.loadContent(noteId, pages[i].id) }.getOrNull() }
                if (content != null) c.setContent(i, content)
            }
        }
        Handler(Looper.getMainLooper()).postDelayed({ hint = false; menu = false }, 3500L)
    }

    private fun build(c: SlideController) {
        val v = SlideView(this, c, laser, interactive = true)
        v.onMenu = { menu = !menu }
        stage = v
        val overlay = ComposeView(this).apply { setContent { Overlay() } }
        val root = FrameLayout(this)
        root.addView(v, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setContentView(root)
        recorder.bind(root, noteTitle, { stage }) { SlideView(this, c, laser, interactive = false) }
        // Tombol menu tidak boleh menutupi ketukan di slide: lapisan Compose hanya menangkap sentuhan di tombolnya.
        overlay.isClickable = false
        displays = getSystemService(DisplayManager::class.java)
        displays?.registerDisplayListener(displayWatch, Handler(Looper.getMainLooper()))
        showOnScreen()
        updateCounter()
    }

    private fun showOnScreen() {
        val c = ctl ?: return
        val d = displays?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)?.firstOrNull() ?: return
        val p = runCatching { SlidePresentation(this, d, c, laser).also { it.show() } }.getOrNull() ?: return
        p.setOnDismissListener { if (presentation === p) presentation = null }
        presentation = p
    }

    private fun updateCounter() {
        val c = ctl ?: return
        val n = c.steps(c.page)
        counter = if (c.ended) "Selesai" else buildString {
            append("Slide ${c.page + 1} dari ${c.pages.size}")
            if (n > 0) append(if (c.pages[c.page].scenes.isEmpty()) " · animasi ${c.step}/$n" else " · langkah ${c.step}/$n")
        }
    }

    @androidx.compose.runtime.Composable
    private fun Overlay() {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Box(Modifier.fillMaxSize()) {
                AnimatedVisibility(menu, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(ComposeColor(0xCC16171A))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { finish() }) { Icon(Icons.Filled.Close, contentDescription = "Keluar", tint = ComposeColor.White) }
                        // Ponsel: ikon saja dan hitungan pendek, supaya semua tombol muat satu baris.
                        val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
                        Text(
                            if (narrow) counter.removePrefix("Slide ").replace(" dari ", "/").replace("langkah ", "").replace("animasi ", "") else counter,
                            color = ComposeColor.White,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        val toggleLaser = {
                            fingerLaser = !fingerLaser
                            stage?.fingerLaser = fingerLaser
                        }
                        if (narrow) {
                            IconButton(onClick = { toggleLaser() }) {
                                Icon(
                                    Icons.Filled.Adjust,
                                    contentDescription = if (fingerLaser) "Laser jari: nyala" else "Laser jari: mati",
                                    tint = if (fingerLaser) ComposeColor(0xFFFF4D4F) else ComposeColor.White,
                                )
                            }
                        } else {
                            FilterChip(selected = fingerLaser, onClick = { toggleLaser() }, label = { Text("Laser jari") })
                            Spacer(Modifier.width(8.dp))
                        }
                        if (canvasNote) {
                            IconButton(onClick = { lookPanel = !lookPanel; menu = false }) {
                                Icon(Icons.Filled.Tune, contentDescription = "Sorotan dan gerak", tint = ComposeColor.White)
                            }
                        }
                        recorder.MenuButton { menu = false }
                        IconButton(onClick = { ctl?.prev() }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Sebelumnya", tint = ComposeColor.White) }
                        IconButton(onClick = { ctl?.next() }) { Icon(Icons.Filled.ChevronRight, contentDescription = "Berikutnya", tint = ComposeColor.White) }
                    }
                }
                if (lookPanel) LookPanel(Modifier.align(Alignment.BottomEnd).padding(12.dp))
                recorder.Badge(Modifier.align(Alignment.BottomEnd).padding(16.dp))
                AnimatedVisibility(hint, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)) {
                    Row(
                        Modifier
                            .background(ComposeColor(0xCC16171A), RoundedCornerShape(50))
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            "Ketuk kanan: lanjut · kiri: kembali · atas: menu · pena: laser",
                            color = ComposeColor.White,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }

    private fun changeLook(value: SlideLook) {
        look = value
        ctl?.look = value
        value.save(applicationContext)
    }

    /** Panel pengaturan sorotan frame; perubahannya langsung terlihat di layar. */
    @androidx.compose.runtime.Composable
    private fun LookPanel(modifier: Modifier) {
        Column(
            modifier
                .widthIn(max = 320.dp)
                .heightIn(max = 420.dp)
                .background(ComposeColor(0xE616171A), RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sorotan dan gerak", color = ComposeColor.White, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { lookPanel = false }) { Icon(Icons.Filled.Close, contentDescription = "Tutup pengaturan sorotan", tint = ComposeColor.White) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((name, preset) in SlideLook.PRESETS) {
                    val on = look.dim == preset.dim && look.soft == preset.soft && look.blur == preset.blur && look.distance == preset.distance
                    FilterChip(selected = on, onClick = { changeLook(preset.copy(arc = look.arc, depth = look.depth)) }, label = { Text(name) })
                }
            }
            LookSlider("Kepekatan", look.dim) { changeLook(look.copy(dim = it)) }
            LookSlider("Kelembutan", look.soft) { changeLook(look.copy(soft = it)) }
            LookSlider("Tingkat blur", look.blur) { changeLook(look.copy(blur = it)) }
            LookSlider("Jarak blur", look.distance) { changeLook(look.copy(distance = it)) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = look.arc, onClick = { changeLook(look.copy(arc = true)) }, label = { Text("Zoom out lalu masuk") })
                FilterChip(selected = !look.arc, onClick = { changeLook(look.copy(arc = false)) }, label = { Text("Geser halus") })
            }
            if (look.arc) LookSlider("Jauhnya zoom out", look.depth) { changeLook(look.copy(depth = it)) }
        }
    }

    @androidx.compose.runtime.Composable
    private fun LookSlider(label: String, value: Float, onChange: (Float) -> Unit) {
        Text("$label  ${(value * 100).roundToInt()}%", color = ComposeColor.White, style = MaterialTheme.typography.labelMedium)
        Slider(value = value, onValueChange = onChange, modifier = Modifier.height(32.dp))
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val c = ctl
        if (c != null && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_SPACE,
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_N, KeyEvent.KEYCODE_MEDIA_NEXT,
                -> { c.next(); return true }
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_DEL,
                KeyEvent.KEYCODE_P, KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                -> { c.prev(); return true }
                KeyEvent.KEYCODE_ESCAPE -> { finish(); return true }
                KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_MOVE_HOME -> { c.jump(0); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        recorder.pause()
        super.onPause()
    }

    override fun onDestroy() {
        recorder.stop()
        displays?.unregisterDisplayListener(displayWatch)
        runCatching { presentation?.dismiss() }
        presentation = null
        super.onDestroy()
    }
}
