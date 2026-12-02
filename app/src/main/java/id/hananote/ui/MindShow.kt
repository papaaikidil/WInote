@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package id.hananote.ui

import android.app.Presentation
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Choreographer
import android.view.Display
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import id.hananote.data.CrashLog
import id.hananote.data.MindMapItem
import id.hananote.data.MindMaps
import id.hananote.data.MindNode
import id.hananote.data.Repository
import id.hananote.ink.ImageCache
import id.hananote.ink.LaserTrail
import id.hananote.ink.MindMapRenderer
import id.hananote.ink.SlideMotion
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Presentasi mind map ala Prezi: kamera terbang dan zoom dari ide ke ide, cabang tumbuh, kartu penjelasan. */
object MindShow {
    const val EXTRA_NOTE = "note_id"
    const val EXTRA_PAGE = "page_id"
    const val EXTRA_ITEM = "item_id"

    fun start(context: Context, noteId: String, pageId: String, itemId: Long) {
        context.startActivity(
            Intent(context, MindShowActivity::class.java)
                .putExtra(EXTRA_NOTE, noteId)
                .putExtra(EXTRA_PAGE, pageId)
                .putExtra(EXTRA_ITEM, itemId),
        )
    }
}

/** Kartu penjelasan sebuah ide: judul, gambar, dan teks penjelasan, dalam satuan peta. */
class MindCard(val node: MindNode, imageDir: File) {
    val width = 330f
    private val pad = 18f
    private val inner = width - pad * 2f - 6f
    val title: StaticLayout
    val body: StaticLayout?
    val image: Bitmap?
    private val imageH: Float
    val height: Float

    init {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            color = 0xFF1F232B.toInt()
        }
        val t = node.text.ifBlank { "Ide" }
        title = StaticLayout.Builder.obtain(t, 0, t.length, tp, inner.toInt())
            .setIncludePad(false).setLineSpacing(0f, 1.05f).build()
        val bp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 14.5f
            color = 0xFF3A404C.toInt()
        }
        val n = node.note.trim()
        body = if (n.isEmpty()) null else StaticLayout.Builder.obtain(n, 0, n.length, bp, inner.toInt())
            .setIncludePad(false).setLineSpacing(2f, 1.12f).build()
        image = if (node.image.isNotEmpty()) runCatching { ImageCache.getNow(File(imageDir, node.image), 1024) }.getOrNull() else null
        imageH = image?.let { b -> min(inner * b.height / b.width.coerceAtLeast(1), 230f) } ?: 0f
        var h = pad + title.height
        if (image != null) h += 12f + imageH
        if (body != null) h += 10f + body.height
        height = h + pad
    }

    /** Letak kartu di samping idenya: di kanan untuk cabang kanan (dan ide utama), di kiri untuk cabang kiri. */
    fun place(box: RectF, right: Boolean, out: RectF): RectF {
        val gap = 34f
        val l = if (right) box.right + gap else box.left - gap - width
        out.set(l, box.centerY() - height / 2f, l + width, box.centerY() + height / 2f)
        return out
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun draw(c: Canvas, r: RectF, alpha: Float, scale: Float) {
        if (alpha <= 0f) return
        val save = c.saveLayerAlpha(r.left - 30f, r.top - 30f, r.right + 30f, r.bottom + 30f, (alpha * 255f).roundToInt().coerceIn(0, 255))
        if (scale != 1f) c.scale(scale, scale, r.centerX(), r.centerY())
        paint.style = Paint.Style.FILL
        paint.color = 0x22000000
        c.drawRoundRect(r.left + 2f, r.top + 6f, r.right + 2f, r.bottom + 6f, 18f, 18f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        c.drawRoundRect(r, 18f, 18f, paint)
        paint.color = node.color
        c.drawRoundRect(r.left, r.top, r.left + 7f, r.bottom, 4f, 4f, paint)
        var y = r.top + pad
        val x = r.left + pad + 6f
        c.save(); c.translate(x, y); title.draw(c); c.restore()
        y += title.height
        image?.let { b ->
            if (!b.isRecycled) {
                y += 12f
                val w = imageH * b.width / b.height.coerceAtLeast(1)
                val l = x + (inner - w) / 2f
                c.drawBitmap(b, null, RectF(l, y, l + w, y + imageH), paint)
                y += imageH
            }
        }
        body?.let {
            y += 10f
            c.save(); c.translate(x, y); it.draw(c); c.restore()
        }
        c.restoreToCount(save)
    }
}

/**
 * Urutan presentasi sebuah mind map. Dimulai dari ide utama; tiap ide yang berpenjelasan didekati kamera dan
 * kartunya muncul; ide yang punya cabang lalu "dibuka": kamera mundur dan cabang-cabangnya tumbuh satu per satu.
 * Cabang ide utama dibaca searah jarum jam (kanan atas ke bawah, lalu kiri bawah ke atas). Terakhir seluruh peta.
 */
class MindPlan(val nodes: List<MindNode>, imageDir: File) {
    enum class Kind { START, FOCUS, EXPAND, FINALE }

    class Step(val kind: Kind, val node: Int, val shown: Set<Int>, val growing: List<Int>, val card: Int, val cam: RectF)

    val depths: Map<Int, Int> = MindMaps.depths(nodes)
    val byId: Map<Int, MindNode> = nodes.associateBy { it.id }
    private val boxes = HashMap<Int, RectF>()
    val cards = HashMap<Int, MindCard>()
    private val cardRects = HashMap<Int, RectF>()
    val steps = ArrayList<Step>()
    val root: MindNode? = MindMaps.root(nodes)

    fun box(id: Int): RectF = boxes.getOrPut(id) { MindMapRenderer.box(byId.getValue(id), depths[id] ?: 0, RectF()) }

    fun cardRect(id: Int): RectF? = cardRects[id]

    private fun right(n: MindNode): Boolean = n.parent < 0 || MindMaps.side(nodes, n.id) >= 0

    private fun kids(n: MindNode): List<MindNode> {
        val ks = nodes.filter { it.parent == n.id }
        if (n.parent >= 0) return ks.sortedBy { it.y }
        val r = ks.filter { it.x >= n.x }.sortedBy { it.y }
        val l = ks.filter { it.x < n.x }.sortedByDescending { it.y }
        return r + l
    }

    /** Kotak kamera dengan ukuran paling kecil [mw] x [mh] (satuan peta), supaya ide kecil tidak terlalu besar. */
    private fun cam(r: RectF, pad: Float, mw: Float, mh: Float): RectF {
        val out = RectF(r)
        out.inset(-pad, -pad)
        if (out.width() < mw) out.inset(-(mw - out.width()) / 2f, 0f)
        if (out.height() < mh) out.inset(0f, -(mh - out.height()) / 2f)
        return out
    }

    init {
        val rt = root
        if (rt != null) {
            for (n in nodes) if (n.hasNote) {
                val card = MindCard(n, imageDir)
                cards[n.id] = card
                cardRects[n.id] = card.place(box(n.id), right(n), RectF())
            }
            val shown = LinkedHashSet<Int>()
            shown.add(rt.id)
            steps.add(Step(Kind.START, rt.id, shown.toSet(), listOf(rt.id), -1, cam(box(rt.id), 60f, 760f, 470f)))
            fun visit(n: MindNode) {
                val b = box(n.id)
                if (n.hasNote) {
                    val u = RectF(b)
                    cardRects[n.id]?.let { u.union(it) }
                    steps.add(Step(Kind.FOCUS, n.id, shown.toSet(), emptyList(), n.id, cam(u, 36f, 520f, 320f)))
                }
                val ks = kids(n)
                if (ks.isNotEmpty()) {
                    val u = RectF(b)
                    for (k in ks) u.union(box(k.id))
                    ks.forEach { shown.add(it.id) }
                    steps.add(Step(Kind.EXPAND, n.id, shown.toSet(), ks.map { it.id }, -1, cam(u, 48f, 560f, 340f)))
                } else if (!n.hasNote && n.parent >= 0) {
                    steps.add(Step(Kind.FOCUS, n.id, shown.toSet(), emptyList(), -1, cam(b, 40f, 520f, 320f)))
                }
                for (k in ks) visit(k)
            }
            visit(rt)
            val all = RectF(box(rt.id))
            for (n in nodes) all.union(box(n.id))
            steps.add(Step(Kind.FINALE, rt.id, nodes.map { it.id }.toSet(), emptyList(), -1, cam(all, 50f, 0f, 0f)))
        }
    }

    /** Langkah pertama yang membahas ide [id] (didekati atau dibuka). */
    fun firstStepOf(id: Int): Int = steps.indexOfFirst { (it.kind == Kind.FOCUS || it.kind == Kind.EXPAND) && it.node == id }
}

/** Keadaan presentasi mind map yang dibagi semua layar. */
class MindShowController(val plan: MindPlan) {
    var step = 0
        private set
    /** Langkah asal animasi yang sedang berjalan (sama dengan [step] bila diam). */
    var from = 0
        private set
    var start = 0L
        private set
    var duration = 0L
        private set
    /** Maju satu langkah: cabang baru tumbuh beranimasi. Loncat dan mundur: langsung tampil. */
    var forward = true
        private set
    var ended = false
        private set

    private val views = ArrayList<MindShowView>()
    var onChanged: (() -> Unit)? = null
    var onExit: (() -> Unit)? = null

    fun attach(v: MindShowView) { views.add(v) }
    fun detach(v: MindShowView) { views.remove(v) }

    val count: Int get() = plan.steps.size

    fun elapsed(now: Long = SystemClock.uptimeMillis()): Long = now - start

    val animating: Boolean get() = SystemClock.uptimeMillis() - start < duration

    /** Mulai: ide utama muncul. */
    fun begin() = go(0, fwd = true, from = 0)

    fun next() {
        if (ended) { onExit?.invoke(); return }
        if (step >= count - 1) {
            ended = true
            changed()
            return
        }
        go(step + 1, fwd = true)
    }

    fun prev() {
        if (ended) { ended = false; changed(); return }
        if (step > 0) go(step - 1, fwd = false)
    }

    /** Loncat ke langkah [i] (ketuk dua kali sebuah ide); bila sudah di sana, tidak ada yang berubah. */
    fun jump(i: Int) {
        if (i !in 0 until count) return
        ended = false
        if (i == step) { changed(); return }
        go(i, fwd = false)
    }

    private fun go(to: Int, fwd: Boolean, from: Int = step) {
        this.from = from
        step = to
        forward = fwd && to == from + 1 || (to == 0 && from == 0)
        val s = plan.steps[to]
        val growTotal = if (forward && s.growing.isNotEmpty()) GROW_DELAY + (s.growing.size - 1) * GROW_STAGGER + GROW_MS + 150L else 0L
        duration = max(CAMERA_MS, growTotal)
        start = SystemClock.uptimeMillis()
        changed()
        Choreographer.getInstance().postFrameCallback(frame)
    }

    private fun changed() {
        for (v in views) v.invalidate()
        onChanged?.invoke()
    }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            for (v in views) v.invalidate()
            if (animating) Choreographer.getInstance().postFrameCallback(this)
        }
    }

    companion object {
        const val CAMERA_MS = 1100L
        const val GROW_DELAY = 250L
        const val GROW_STAGGER = 140L
        const val GROW_MS = 650L
    }
}

/** Layar presentasi mind map. */
class MindShowView(
    context: Context,
    private val ctl: MindShowController,
    private val laser: LaserTrail,
    private val interactive: Boolean,
) : View(context) {
    var onMenu: (() -> Unit)? = null
    var fingerLaser = false

    private val bg = 0xFFF6F3EC.toInt()
    private val veil = Paint()
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF6B7080.toInt()
        textAlign = Paint.Align.CENTER
    }
    private val onLaser: () -> Unit = { postInvalidateOnAnimation() }

    private var cx = 0f
    private var cy = 0f
    private var cs = 1f

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ctl.attach(this)
        laser.addListener(onLaser)
    }

    override fun onDetachedFromWindow() {
        ctl.detach(this)
        laser.removeListener(onLaser)
        super.onDetachedFromWindow()
    }

    private fun fitScale(r: RectF): Float = min(width / r.width().coerceAtLeast(1f), height / r.height().coerceAtLeast(1f)) * 0.92f

    /** Kamera saat ini: titik tengah peta dan skalanya, berpindah melengkung (mundur dulu bila jauh). */
    private fun camera() {
        val steps = ctl.plan.steps
        val a = steps[ctl.from].cam
        val b = steps[ctl.step].cam
        val t = (ctl.elapsed().toFloat() / MindShowController.CAMERA_MS).coerceIn(0f, 1f)
        val e = SlideMotion.easeInOut(t)
        val s0 = fitScale(a)
        val s1 = fitScale(b)
        cx = a.centerX() + (b.centerX() - a.centerX()) * e
        cy = a.centerY() + (b.centerY() - a.centerY()) * e
        val dist = hypot(b.centerX() - a.centerX(), b.centerY() - a.centerY()) * min(s0, s1)
        val dip = (dist / max(width, height).coerceAtLeast(1) * 0.45f).coerceIn(0f, 0.55f)
        cs = exp(ln(s0) + (ln(s1) - ln(s0)) * e) * (1f - dip * sin(PI.toFloat() * e))
    }

    private fun grow(id: Int): Float {
        val s = ctl.plan.steps[ctl.step]
        if (id !in s.shown) return 0f
        if (!ctl.forward) return 1f
        val k = s.growing.indexOf(id)
        if (k < 0) return 1f
        val t = ctl.elapsed() - MindShowController.GROW_DELAY - k * MindShowController.GROW_STAGGER
        return (t.toFloat() / MindShowController.GROW_MS).coerceIn(0f, 1f)
    }

    private val cardRect = RectF()

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(bg)
        if (width == 0 || height == 0 || ctl.plan.steps.isEmpty()) return
        if (ctl.ended) {
            if (interactive) {
                textPaint.textSize = 18f * resources.displayMetrics.density
                canvas.drawText("Akhir presentasi · ketuk untuk keluar", width / 2f, height / 2f, textPaint)
            }
            return
        }
        camera()
        val plan = ctl.plan
        val cur = plan.steps[ctl.step]
        val prev = plan.steps[ctl.from]
        val el = ctl.elapsed()
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(cs, cs)
        canvas.translate(-cx, -cy)
        MindMapRenderer.draw(canvas, plan.nodes, grow = ::grow)
        // Kartu langkah sebelumnya memudar keluar.
        if (prev.card >= 0 && prev.card != cur.card && el < 320L) {
            drawCard(canvas, prev.card, 1f - el / 320f, 1f, veilToo = true)
        }
        if (cur.card >= 0) {
            val cp = ((el - 380L) / 480f).coerceIn(0f, 1f)
            drawCard(canvas, cur.card, SlideMotion.easeOut(cp), 0.9f + 0.1f * SlideMotion.easeOutBack(cp), veilToo = true)
        }
        val px = 1f / cs * (resources.displayMetrics.density / 2f).coerceAtLeast(1f)
        laser.draw(canvas, px)
        canvas.restore()
        if (laser.visible()) postInvalidateOnAnimation()
    }

    /** Sorot: peta di belakang diredupkan, ide yang dibahas digambar ulang di atasnya, lalu kartunya. */
    private fun drawCard(c: Canvas, id: Int, alpha: Float, scale: Float, veilToo: Boolean) {
        val plan = ctl.plan
        val card = plan.cards[id] ?: return
        val r = plan.cardRect(id) ?: return
        if (veilToo) {
            veil.color = bg
            veil.alpha = (alpha * 150f).roundToInt().coerceIn(0, 255)
            val hw = width / 2f / cs
            val hh = height / 2f / cs
            c.drawRect(cx - hw, cy - hh, cx + hw, cy + hh, veil)
            MindMapRenderer.draw(c, plan.nodes, grow = { if (it == id) 1f else 0f })
        }
        cardRect.set(r)
        card.draw(c, cardRect, alpha, scale)
    }

    // ---------------- sentuhan ----------------

    private fun toMap(x: Float, y: Float, out: FloatArray) {
        camera()
        out[0] = (x - width / 2f) / cs + cx
        out[1] = (y - height / 2f) / cs + cy
    }

    private val pt = FloatArray(2)
    private var tapNode = -1

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            if (e.y < height * 0.12f) { onMenu?.invoke(); return true }
            // Ide di bawah jari dicatat dulu: ketuk dua kali di ide itu meloncat ke sana. Ketuk sekali tetap
            // lanjut/kembali, supaya ketukan biasa di atas ide tidak membuat presentasi melompat tanpa sengaja.
            tapNode = -1
            if (!ctl.ended) {
                toMap(e.x, e.y, pt)
                val hit = MindMapRenderer.hit(ctl.plan.nodes, pt[0], pt[1], 10f / cs)
                if (hit >= 0 && hit in ctl.plan.steps[ctl.step].shown) tapNode = hit
            }
            if (e.x < width * 0.3f) ctl.prev() else ctl.next()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            val n = tapNode
            tapNode = -1
            if (n < 0) return false
            val i = ctl.plan.firstStepOf(n)
            if (i >= 0) ctl.jump(i)
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (abs(vx) < abs(vy) * 1.2f || abs(vx) < 600f) return false
            if (vx < 0) ctl.next() else ctl.prev()
            return true
        }
    })

    private var lasering = false

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!interactive) return false
        val stylus = e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS || e.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER
        if (stylus || fingerLaser || lasering) {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { toMap(e.x, e.y, pt); lasering = true; laser.start(pt[0], pt[1]) }
                MotionEvent.ACTION_MOVE -> if (lasering) {
                    for (h in 0 until e.historySize) { toMap(e.getHistoricalX(h), e.getHistoricalY(h), pt); laser.add(pt[0], pt[1]) }
                    toMap(e.x, e.y, pt)
                    laser.add(pt[0], pt[1])
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (lasering) { lasering = false; laser.end() }
            }
            invalidate()
            return true
        }
        return gestures.onTouchEvent(e)
    }
}

/** Layar proyektor/monitor yang ikut menampilkan presentasi mind map. */
class MindShowPresentation(context: Context, display: Display, ctl: MindShowController, laser: LaserTrail) : Presentation(context, display) {
    private val stage = MindShowView(context, ctl, laser, interactive = false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(stage)
    }
}

/** Layar penuh presentasi mind map. */
class MindShowActivity : ComponentActivity() {
    private var ctl: MindShowController? = null
    private var stage: MindShowView? = null
    private var presentation: MindShowPresentation? = null
    private var displays: DisplayManager? = null
    private val laser = LaserTrail()

    private var menu by mutableStateOf(true)
    private var hint by mutableStateOf(true)
    private var counter by mutableStateOf("")
    private var fingerLaser by mutableStateOf(false)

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
        window.decorView.setBackgroundColor(0xFFF6F3EC.toInt())
        val noteId = intent.getStringExtra(MindShow.EXTRA_NOTE)
        val pageId = intent.getStringExtra(MindShow.EXTRA_PAGE)
        val itemId = intent.getLongExtra(MindShow.EXTRA_ITEM, 0L)
        if (noteId == null || pageId == null) { finish(); return }
        CrashLog.note("presentasi mind map")
        val repo = Repository.get(applicationContext)
        lifecycleScope.launch {
            val content = withContext(repo.writeDispatcher) { runCatching { repo.loadContent(noteId, pageId) }.getOrNull() }
            val map = content?.items?.firstOrNull { it.id == itemId } as? MindMapItem
            if (map == null || map.nodes.isEmpty()) { finish(); return@launch }
            val dir = repo.noteDir(noteId)
            val plan = withContext(kotlinx.coroutines.Dispatchers.Default) { MindPlan(map.nodes, dir) }
            if (plan.steps.isEmpty()) { finish(); return@launch }
            val c = MindShowController(plan)
            ctl = c
            c.onChanged = { updateCounter() }
            c.onExit = { finish() }
            build(c)
            c.begin()
        }
        Handler(Looper.getMainLooper()).postDelayed({ hint = false; menu = false }, 3500L)
    }

    private fun build(c: MindShowController) {
        val v = MindShowView(this, c, laser, interactive = true)
        v.onMenu = { menu = !menu }
        stage = v
        val overlay = ComposeView(this).apply { setContent { Overlay() } }
        val root = FrameLayout(this)
        root.addView(v, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setContentView(root)
        displays = getSystemService(DisplayManager::class.java)
        displays?.registerDisplayListener(displayWatch, Handler(Looper.getMainLooper()))
        showOnScreen()
        updateCounter()
    }

    private fun showOnScreen() {
        val c = ctl ?: return
        val d = displays?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)?.firstOrNull() ?: return
        val p = runCatching { MindShowPresentation(this, d, c, laser).also { it.show() } }.getOrNull() ?: return
        p.setOnDismissListener { if (presentation === p) presentation = null }
        presentation = p
    }

    private fun updateCounter() {
        val c = ctl ?: return
        counter = if (c.ended) "Selesai" else "Langkah ${c.step + 1} dari ${c.count}"
    }

    @Composable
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
                        Text(counter, color = ComposeColor.White, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.weight(1f))
                        FilterChip(
                            selected = fingerLaser,
                            onClick = {
                                fingerLaser = !fingerLaser
                                stage?.fingerLaser = fingerLaser
                            },
                            label = { Text("Laser jari") },
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = { ctl?.prev() }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Sebelumnya", tint = ComposeColor.White) }
                        IconButton(onClick = { ctl?.next() }) { Icon(Icons.Filled.ChevronRight, contentDescription = "Berikutnya", tint = ComposeColor.White) }
                    }
                }
                AnimatedVisibility(hint, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)) {
                    Row(
                        Modifier
                            .background(ComposeColor(0xCC16171A), RoundedCornerShape(50))
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            "Ketuk kanan: lanjut · kiri: kembali · ketuk dua kali ide: loncat ke sana · atas: menu",
                            color = ComposeColor.White,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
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

    override fun onDestroy() {
        displays?.unregisterDisplayListener(displayWatch)
        runCatching { presentation?.dismiss() }
        presentation = null
        super.onDestroy()
    }
}

/** Jendela kartu penjelasan untuk ide mind map yang dipilih. */
@Composable
internal fun MapNoteDialog(c: EditorController) {
    val ctx = LocalContext.current
    val init = remember { c.mapNote() ?: ("" to "") }
    var note by remember { mutableStateOf(init.first) }
    var image by remember { mutableStateOf(init.second) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) c.importBackground(ctx, uri) { image = it }
    }
    val preview = remember(image) {
        if (image.isEmpty()) null else runCatching { ImageCache.getNow(File(c.noteImageDir(), image), 512)?.asImageBitmap() }.getOrNull()
    }
    AlertDialog(
        onDismissRequest = { c.closeMapNote() },
        title = { Text("Kartu penjelasan") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(
                    "Muncul saat mind map dipresentasikan dan kamera masuk ke ide ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Penjelasan") },
                    minLines = 4,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                if (preview != null) {
                    Image(
                        preview,
                        contentDescription = "Gambar kartu",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).clip(RoundedCornerShape(10.dp)),
                    )
                }
                Row {
                    TextButton(onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (image.isEmpty()) "+ Gambar" else "Ganti gambar")
                    }
                    if (image.isNotEmpty()) TextButton(onClick = { image = "" }) { Text("Hapus gambar", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { c.setMapNote(note.trim(), image); c.closeMapNote() }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = { c.closeMapNote() }) { Text("Batal") } },
    )
}
