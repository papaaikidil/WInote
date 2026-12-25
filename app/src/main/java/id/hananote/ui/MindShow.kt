@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package id.hananote.ui

import kotlin.math.pow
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
import android.view.ViewGroup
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
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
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

    /** Tampilkan potongan teks [part] di kartu ide [id], lalu atur ulang letaknya. */
    fun setPart(id: Int, part: Int) {
        val card = cards[id] ?: return
        val n = byId[id] ?: return
        card.part = part
        cardRects[id] = card.place(box(id), right(n), RectF())
    }

    private fun right(n: MindNode): Boolean = n.parent < 0 || MindMaps.side(nodes, n.id) >= 0

    /** Urutan cabang mengikuti "Atur Urutan". */
    private fun kids(n: MindNode): List<MindNode> = MindMaps.ordered(nodes, n.id)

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
                // Huruf penjelasan lebih besar supaya terbaca penonton.
                val card = MindCard(n, imageDir, 17f)
                cards[n.id] = card
                cardRects[n.id] = card.place(box(n.id), right(n), RectF())
            }
            val shown = LinkedHashSet<Int>()
            shown.add(rt.id)
            steps.add(Step(Kind.START, rt.id, shown.toSet(), listOf(rt.id), -1, cam(box(rt.id), 60f, 760f, 470f)))
            fun visit(n: MindNode) {
                // Kamera dihitung dari ukuran potongan pertama, supaya tidak bergeser saat teks dibuka.
                if (n.hasNote) setPart(n.id, 1.coerceAtMost(cards.getValue(n.id).parts))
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

    /** Cara penjelasan tampil: [TEXT_SHOWN], [TEXT_TAP] (muncul saat diketuk), atau [TEXT_HIDDEN]. */
    var textMode = TEXT_SHOWN
        set(value) {
            field = value
            applyPart(if (value == TEXT_SHOWN) 1 else 0)
            changed()
        }

    /** Seberapa gelap bagian di luar ide yang disorot (0 = tidak digelapkan). */
    var dim = DIM_DEFAULT

    /** Lama kamera berpindah antar ide (mengikuti pengaturan kecepatan). */
    var cameraMs = CAMERA_MS

    /** Potongan teks yang sedang tampil di kartu langkah ini (0 = belum ada). */
    var part = 0
        private set

    val parts: Int get() = cardNode()?.let { plan.cards[it.id]?.parts } ?: 0

    /** Saat potongan teks terakhir diganti dengan ketukan, dan kotak kartu sebelumnya (untuk animasi). */
    var textStart = 0L
        private set
    val textFrom = RectF()

    /** Ganti potongan teks dengan animasi: kartu memanjang pelan, tulisan memudar masuk. */
    private fun turn(p: Int) {
        val node = cardNode() ?: return
        textFrom.set(plan.cardRect(node.id) ?: return)
        applyPart(p)
        textStart = SystemClock.uptimeMillis()
        changed()
        Choreographer.getInstance().postFrameCallback(frame)
    }

    private fun applyPart(p: Int) {
        val node = cardNode()
        part = if (node == null) 0 else p.coerceIn(0, parts)
        if (node != null) plan.setPart(node.id, part)
    }

    private val views = ArrayList<MindShowView>()
    var onChanged: (() -> Unit)? = null
    var onExit: (() -> Unit)? = null

    /** Pemutar GIF, video, dan suara kartu yang sedang tampil (dibagi semua layar). */
    var media: MindMedia? = null

    /** Alas di belakang ide: warna, kelembutan gradasi tepi (0..1), dan kepekatan (0..1). */
    var alas = MindAlas()

    private val auras = HashMap<String, MindAura?>()

    /** Lapisan gradasi (disimpan supaya tidak dibuat ulang tiap bingkai; dipakai semua layar). */
    fun aura(key: String, make: () -> MindAura?): MindAura? {
        if (auras.size > 24) auras.clear()
        return auras.getOrPut(key, make)
    }

    /** Latar bergerak; null = polos. */
    var backdrop: MindBackdrop? = null

    /** Latar digambar terus-menerus hanya selama layar presentasi terlihat. */
    var live = true
        set(value) {
            field = value
            if (value) Choreographer.getInstance().postFrameCallback(frame) else Choreographer.getInstance().removeFrameCallback(frame)
        }

    /** Gambar ulang semua layar (misalnya ada bingkai video baru), tanpa mengubah langkah. */
    fun refresh() {
        for (v in views) v.invalidate()
    }

    /** Ide yang kartunya sedang tampil, atau null. */
    fun cardNode(): MindNode? {
        if (ended || plan.steps.isEmpty()) return null
        val id = plan.steps[step].card
        return if (id >= 0) plan.byId[id] else null
    }

    fun attach(v: MindShowView) { views.add(v) }
    fun detach(v: MindShowView) { views.remove(v) }

    val count: Int get() = plan.steps.size

    fun elapsed(now: Long = SystemClock.uptimeMillis()): Long = now - start

    val animating: Boolean get() = SystemClock.uptimeMillis() - start < duration

    /** Mulai: ide utama muncul. */
    fun begin() = go(0, fwd = true, from = 0)

    fun next() {
        if (ended) { onExit?.invoke(); return }
        if (textMode != TEXT_HIDDEN && part < parts) {
            turn(part + 1)
            return
        }
        if (step >= count - 1) {
            ended = true
            changed()
            return
        }
        go(step + 1, fwd = true)
    }

    fun prev() {
        if (ended) { ended = false; changed(); return }
        if (textMode != TEXT_HIDDEN && part > (if (textMode == TEXT_SHOWN) 1 else 0)) {
            turn(part - 1)
            return
        }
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
        applyPart(if (textMode == TEXT_SHOWN) 1 else 0)
        val s = plan.steps[to]
        val growTotal = if (forward && s.growing.isNotEmpty()) GROW_DELAY + (s.growing.size - 1) * GROW_STAGGER + GROW_MS + 150L else 0L
        duration = max(max(cameraMs, growTotal), ENTER_MS)
        textStart = 0L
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
            if (animating || SystemClock.uptimeMillis() - textStart < TEXT_MS || (live && backdrop != null)) {
                Choreographer.getInstance().removeFrameCallback(this)
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    companion object {
        /** Lama kartu masuk (foto, judul, teks menyusul) dan lama pergantian potongan teks. */
        const val ENTER_MS = 1150L
        const val TEXT_MS = 360L
        const val DIM_DEFAULT = 0.65f
        const val DIM_MS = 600L
        const val TEXT_SHOWN = 0
        const val TEXT_TAP = 1
        const val TEXT_HIDDEN = 2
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
        val t = (ctl.elapsed().toFloat() / ctl.cameraMs).coerceIn(0f, 1f)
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
        val back = ctl.backdrop
        if (ctl.ended) {
            back?.draw(canvas, width.toFloat(), height.toFloat(), cx, cy, cs)
            textPaint.color = if (back != null) Color.WHITE else 0xFF6B7080.toInt()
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
        back?.draw(canvas, width.toFloat(), height.toFloat(), cx, cy, cs)
        val onDark = if (ctl.alas.on) ctl.alas.lightText
        else ctl.dim >= 0.35f || (back != null && back.kind != MindBackdrop.CUSTOM)
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(cs, cs)
        canvas.translate(-cx, -cy)
        val alas = ctl.alas
        // Huruf terang untuk ide tanpa kotak: ikut warna lapisan; tanpa lapisan, ikut gelap latarnya.
        val litMap = back != null && (if (alas.on) alas.lightText else back.kind != MindBackdrop.CUSTOM)
        if (alas.on && back != null) mapAura(canvas, prev, cur, el)
        MindMapRenderer.draw(canvas, plan.nodes, grow = ::grow, lightText = litMap)
        // Sorot: selain ide yang dibahas menggelap pelan; antar kartu tetap gelap, di luar kartu terang lagi.
        val t = SlideMotion.easeInOut(((el - 120L).toFloat() / MindShowController.DIM_MS).coerceIn(0f, 1f))
        val was = if (prev.card >= 0 && ctl.from != ctl.step) 1f else 0f
        val level = was + ((if (cur.card >= 0) 1f else 0f) - was) * t
        val veiled = level > 0f && ctl.dim > 0f
        if (veiled) {
            veil.color = Color.argb((level * ctl.dim * 255f).roundToInt().coerceIn(0, 255), 14, 16, 22)
            val hw = width / 2f / cs
            val hh = height / 2f / cs
            canvas.drawRect(cx - hw, cy - hh, cx + hw, cy + hh, veil)
        }
        if (alas.on) focusAura(canvas, prev, cur, el)
        if (veiled) {
            if (prev.card >= 0 && prev.card != cur.card) spotlight(canvas, prev.card, 1f - t)
            if (cur.card >= 0) spotlight(canvas, cur.card, if (prev.card == cur.card) 1f else t)
        }
        // Kartu langkah sebelumnya memudar keluar.
        if (prev.card >= 0 && prev.card != cur.card && el < 320L) {
            plan.cards[prev.card]?.let { it.onDark = onDark; it.photoIn = 1f; it.titleIn = 1f; it.textIn = 1f }
            drawCard(canvas, prev.card, 1f - el / 320f, 1f)
        }
        if (cur.card >= 0) {
            val cp = ((el - 380L) / 480f).coerceIn(0f, 1f)
            fun stage(at: Long) = SlideMotion.easeOut(((el - at) / 340f).coerceIn(0f, 1f))
            val since = SystemClock.uptimeMillis() - ctl.textStart
            val turning = ctl.textStart > 0L && since < MindShowController.TEXT_MS
            plan.cards[cur.card]?.let {
                it.onDark = onDark
                it.photoIn = stage(520L)
                it.titleIn = stage(650L)
                it.textIn = if (turning) SlideMotion.easeOut(((since - 90f) / 270f).coerceIn(0f, 1f)) else stage(800L)
            }
            drawCard(canvas, cur.card, SlideMotion.easeOut(cp), 0.9f + 0.1f * SlideMotion.easeOutBack(cp),
                grow = if (turning) SlideMotion.easeInOut(since.toFloat() / MindShowController.TEXT_MS) else 1f)
        }
        val px = 1f / cs * (resources.displayMetrics.density / 2f).coerceAtLeast(1f)
        laser.draw(canvas, px)
        canvas.restore()
        if (laser.visible()) postInvalidateOnAnimation()
    }

    /** Lapisan gradasi mengikuti bentuk seluruh ide dan cabang yang sudah tampil. */
    private fun mapAura(c: Canvas, prev: MindPlan.Step, cur: MindPlan.Step, el: Long) {
        val alas = ctl.alas
        fun of(shown: Set<Int>) = ctl.aura("peta ${shown.sorted()}") {
            val bounds = RectF()
            for (id in shown) bounds.union(ctl.plan.box(id))
            MindAura.make(bounds, alas.soft) { MindMapRenderer.draw(it, ctl.plan.nodes, grow = { id -> if (id in shown) 1f else 0f }) }
        }
        val b = of(cur.shown)
        val a = if (ctl.from == ctl.step) b else of(prev.shown)
        val t = if (ctl.forward) SlideMotion.easeInOut(((el - 250L) / 700f).coerceIn(0f, 1f)) else 1f
        MindAura.blend(c, a, b, t, alas.color, alas.strength)
    }

    /** Lapisan gradasi yang menyelimuti ide yang disorot beserta kartu penjelasannya (tidak ikut digelapkan). */
    private fun focusAura(c: Canvas, prev: MindPlan.Step, cur: MindPlan.Step, el: Long) {
        val alas = ctl.alas
        fun of(id: Int, card: RectF?): MindAura? {
            if (id < 0) return null
            val r = card ?: ctl.plan.cardRect(id) ?: return null
            return ctl.aura("kartu $id ${if (card == null) ctl.part else 0} ${r.left.roundToInt()} ${r.top.roundToInt()} ${r.right.roundToInt()} ${r.bottom.roundToInt()}") {
                val rect = RectF(r)
                val bounds = RectF(ctl.plan.box(id))
                bounds.union(rect)
                // Sedikit ruang untuk ekor balon kata dan bingkai yang keluar dari kotak kartu.
                bounds.inset(-20f, -20f)
                MindAura.make(bounds, alas.soft) { c2 ->
                    MindMapRenderer.draw(c2, ctl.plan.nodes, grow = { if (it == id) 1f else 0f })
                    ctl.plan.cards[id]?.let { card ->
                        card.photoIn = 1f
                        card.titleIn = 1f
                        card.textIn = 1f
                        card.draw(c2, rect, 1f, 1f, live = null, muted = true, audioOn = false)
                    }
                }
            }
        }
        val since = SystemClock.uptimeMillis() - ctl.textStart
        val turning = ctl.textStart > 0L && since < MindShowController.TEXT_MS
        val b = of(cur.card, null)
        val a = when {
            turning -> of(cur.card, ctl.textFrom)
            ctl.from != ctl.step -> of(prev.card, null)
            else -> null
        }
        val t = if (turning) SlideMotion.easeInOut(since.toFloat() / MindShowController.TEXT_MS)
        else SlideMotion.easeInOut(((el - 300L) / 600f).coerceIn(0f, 1f))
        MindAura.blend(c, a, b, t, alas.color, alas.strength)
    }

    /** Ide [id] tetap terang di atas lapisan gelap. */
    private fun spotlight(c: Canvas, id: Int, alpha: Float) {
        if (alpha <= 0f || id !in ctl.plan.byId) return
        val hw = width / 2f / cs
        val hh = height / 2f / cs
        val save = if (alpha < 1f) c.saveLayerAlpha(cx - hw, cy - hh, cx + hw, cy + hh, (alpha * 255f).roundToInt()) else c.save()
        MindMapRenderer.draw(c, ctl.plan.nodes, grow = { if (it == id) 1f else 0f }, lightText = !ctl.alas.on || ctl.alas.lightText)
        c.restoreToCount(save)
    }

    private fun drawCard(c: Canvas, id: Int, alpha: Float, scale: Float, grow: Float = 1f) {
        val plan = ctl.plan
        val card = plan.cards[id] ?: return
        val r = plan.cardRect(id) ?: return
        cardRect.set(r)
        if (grow < 1f) ctl.textFrom.let { f ->
            fun mix(a: Float, b: Float) = a + (b - a) * grow
            cardRect.set(mix(f.left, r.left), mix(f.top, r.top), mix(f.right, r.right), mix(f.bottom, r.bottom))
        }
        val m = ctl.media
        card.draw(c, cardRect, alpha, scale, live = m?.frame(id), muted = m?.muted ?: true, audioOn = m != null && m.nodeId == id && m.audioOn)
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
            if (soundTap(e.x, e.y)) return true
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

    private val btn = RectF()

    /** Ketukan di tombol suara kartu: hidupkan/matikan suara video, atau putar ulang/hentikan suara kartu. */
    private fun soundTap(x: Float, y: Float): Boolean {
        val m = ctl.media ?: return false
        val node = ctl.cardNode() ?: return false
        val card = ctl.plan.cards[node.id] ?: return false
        val r = ctl.plan.cardRect(node.id) ?: return false
        toMap(x, y, pt)
        val slop = 12f / cs
        card.videoButton(r, btn)?.let { b ->
            b.inset(-slop, -slop)
            if (b.contains(pt[0], pt[1])) { m.toggleVideoSound(); return true }
        }
        card.audioButton(r, btn)?.let { b ->
            b.inset(-slop, -slop)
            if (b.contains(pt[0], pt[1])) { m.toggleAudio(); return true }
        }
        return false
    }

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
    private val recorder = ShowRecorder(this)
    private var noteTitle = "presentasi"

    private var menu by mutableStateOf(true)
    private var hint by mutableStateOf(true)
    private var counter by mutableStateOf("")
    private var fingerLaser by mutableStateOf(false)
    private var textMode by mutableStateOf(MindShowController.TEXT_SHOWN)
    private val showPrefs by lazy { getSharedPreferences("mind_show", Context.MODE_PRIVATE) }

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
        noteTitle = repo.notes.value.firstOrNull { it.id == noteId }?.title?.takeIf { it.isNotBlank() } ?: noteTitle
        lifecycleScope.launch {
            val content = withContext(repo.writeDispatcher) { runCatching { repo.loadContent(noteId, pageId) }.getOrNull() }
            val map = content?.items?.firstOrNull { it.id == itemId } as? MindMapItem
            if (map == null || map.nodes.isEmpty()) { finish(); return@launch }
            val dir = repo.noteDir(noteId)
            val plan = withContext(kotlinx.coroutines.Dispatchers.Default) { MindPlan(map.nodes, dir) }
            if (plan.steps.isEmpty()) { finish(); return@launch }
            val c = MindShowController(plan)
            c.alas = MindAlas.read(showPrefs)
            val kind = showPrefs.getInt("latar", MindBackdrop.NONE)
            if (kind != MindBackdrop.NONE) {
                val back = MindBackdrop(applicationContext, kind)
                withContext(kotlinx.coroutines.Dispatchers.IO) { back.load() }
                c.backdrop = back
            }
            textMode = showPrefs.getInt("keterangan", MindShowController.TEXT_SHOWN).coerceIn(0, 2)
            c.textMode = textMode
            c.dim = showPrefs.getFloat("gelap", MindShowController.DIM_DEFAULT).coerceIn(0f, 0.9f)
            // 0,5 = biasa; 0 = dua kali lebih lama; 1 = dua kali lebih cepat.
            c.cameraMs = (MindShowController.CAMERA_MS * 2f.pow(1f - 2f * showPrefs.getFloat("kecepatan", 0.5f))).toLong()
            ctl = c
            c.onChanged = {
                updateCounter()
                c.media?.show(c.cardNode())
            }
            c.onExit = { finish() }
            build(c, dir)
            c.begin()
        }
        Handler(Looper.getMainLooper()).postDelayed({ hint = false; menu = false }, 3500L)
    }

    private fun build(c: MindShowController, dir: File) {
        val v = MindShowView(this, c, laser, interactive = true)
        v.onMenu = { menu = !menu }
        stage = v
        val overlay = ComposeView(this).apply { setContent { Overlay() } }
        val root = FrameLayout(this)
        root.addView(v, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.addView(overlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setContentView(root)
        recorder.bind(root, noteTitle, { stage }) { MindShowView(this, c, laser, interactive = false) }
        c.media = MindMedia(this, dir, root) { c.refresh() }
        c.backdrop?.play(root) { c.refresh() }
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
        counter = if (c.ended) "Selesai" else "Langkah ${c.step + 1} dari ${c.count}" + if (c.parts > 1 && c.part > 0) " · teks ${c.part}/${c.parts}" else ""
    }

    @Composable
    private fun Overlay() {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Box(Modifier.fillMaxSize()) {
                val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
                val ctx = LocalContext.current
                AnimatedVisibility(menu, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(ComposeColor(0xCC16171A))
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                            .padding(horizontal = if (narrow) 2.dp else 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val cycleText = {
                            textMode = (textMode + 1) % 3
                            showPrefs.edit().putInt("keterangan", textMode).apply()
                            ctl?.textMode = textMode
                        }
                        val toggleLaser = {
                            fingerLaser = !fingerLaser
                            stage?.fingerLaser = fingerLaser
                        }
                        val textLabel = "Keterangan: " + listOf("tampil", "saat diketuk", "sembunyi")[textMode]
                        IconButton(onClick = { finish() }) { Icon(Icons.Filled.Close, contentDescription = "Keluar", tint = ComposeColor.White) }
                        Text(
                            if (narrow) counter.removePrefix("Langkah ").replace(" dari ", "/") else counter,
                            color = ComposeColor.White,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (narrow) {
                            // Ponsel: ikon saja, satu baris tipis; namanya muncul sebentar saat diketuk.
                            val say = { t: String -> android.widget.Toast.makeText(ctx, t, android.widget.Toast.LENGTH_SHORT).show() }
                            IconButton(onClick = {
                                cycleText()
                                say("Keterangan: " + listOf("tampil", "saat diketuk", "sembunyi")[textMode])
                            }) {
                                Icon(
                                    listOf(Icons.Filled.Subtitles, Icons.Filled.TouchApp, Icons.Filled.SubtitlesOff)[textMode],
                                    contentDescription = textLabel,
                                    tint = ComposeColor.White,
                                )
                            }
                            IconButton(onClick = {
                                toggleLaser()
                                say(if (fingerLaser) "Laser jari nyala" else "Laser jari mati")
                            }) {
                                Icon(
                                    Icons.Filled.Adjust,
                                    contentDescription = if (fingerLaser) "Laser jari: nyala" else "Laser jari: mati",
                                    tint = if (fingerLaser) ComposeColor(0xFFFF4D4F) else ComposeColor.White,
                                )
                            }
                        } else {
                            FilterChip(
                                selected = textMode != MindShowController.TEXT_HIDDEN,
                                onClick = { cycleText() },
                                label = { Text(textLabel) },
                            )
                            Spacer(Modifier.width(8.dp))
                            FilterChip(selected = fingerLaser, onClick = { toggleLaser() }, label = { Text("Laser jari") })
                            Spacer(Modifier.width(8.dp))
                        }
                        recorder.MenuButton { menu = false }
                        IconButton(onClick = { ctl?.prev() }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Sebelumnya", tint = ComposeColor.White) }
                        IconButton(onClick = { ctl?.next() }) { Icon(Icons.Filled.ChevronRight, contentDescription = "Berikutnya", tint = ComposeColor.White) }
                    }
                }
                recorder.Badge(Modifier.align(Alignment.BottomEnd).padding(16.dp))
                AnimatedVisibility(hint, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)) {
                    Row(
                        Modifier
                            .background(ComposeColor(0xCC16171A), RoundedCornerShape(50))
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            if (narrow) "Kanan: lanjut · kiri: kembali · atas: menu"
                            else "Ketuk kanan: lanjut · kiri: kembali · ketuk dua kali ide: loncat ke sana · ikon suara di kartu: suara hidup/mati · atas: menu",
                            color = ComposeColor.White,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ctl?.let { c ->
            c.media?.show(c.cardNode())
            (window.decorView.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as? ViewGroup)?.let { root -> c.backdrop?.play(root) { c.refresh() } }
            c.live = true
        }
    }

    override fun onStop() {
        ctl?.media?.stop()
        ctl?.backdrop?.stop()
        ctl?.live = false
        super.onStop()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val c = ctl
        if (c != null && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                // M: suara video kartu hidup/mati; S: putar ulang/hentikan suara kartu.
                KeyEvent.KEYCODE_M -> { c.media?.toggleVideoSound(); return true }
                KeyEvent.KEYCODE_S -> { c.media?.toggleAudio(); return true }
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
        ctl?.media?.stop()
        ctl?.media = null
        ctl?.backdrop?.stop()
        ctl?.live = false
        displays?.unregisterDisplayListener(displayWatch)
        runCatching { presentation?.dismiss() }
        presentation = null
        super.onDestroy()
    }
}
