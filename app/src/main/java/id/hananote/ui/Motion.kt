package id.hananote.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import id.hananote.ui.theme.LocalMotionRoot
import id.hananote.ui.theme.MotionRoot
import id.hananote.ui.theme.motionRoot
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput

/*
 * Gerak perpindahan layar WInote: dibuat pelan dan lembut (tidak terlalu cepat).
 * - Buka buku / buka catatan: membesar (zoom) dari tempat yang diketuk.
 * - Tutup catatan: mengecil kembali ke tempat asalnya.
 * - Kembali dari daftar catatan ke beranda: daftar catatan bergeser keluar ke kanan, beranda masuk dengan pegas
 *   seperti karet (sedikit melar lalu kembali).
 * - Menu tambah dan jendela tambah catatan/buku: menyembul halus.
 */

/**
 * Lengkung zoom: mulai pelan, paling cepat di sepertiga awal, lalu berhenti sangat halus. Geraknya tersebar di
 * sepanjang waktunya (tidak habis di awal), jadi bila ada bingkai yang telat di awal tidak terlihat melompat.
 */
internal val EaseZoom = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
private val EaseSlide = CubicBezierEasing(0.45f, 0f, 0.2f, 1f)

/** Lengkung karet: melewati tujuan sedikit, memantul pelan, lalu diam (pantulan makin kecil). */
private val EaseRubber = androidx.compose.animation.core.Easing { t ->
    if (t >= 1f) 1f else 1f - kotlin.math.exp(-5.5f * t) * kotlin.math.cos(9.5f * t)
}

/**
 * Jeda kecil sebelum gerak mulai: layar baru disusun dulu (bingkai pertamanya paling berat), jadi geraknya tidak
 * melompat di awal.
 */
private const val START_MS = 60

/** Lama zoom buka/tutup (ms). */
private const val ZOOM_MS = 520
/** Lama geser keluar daftar catatan saat kembali ke beranda (ms). */
private const val SLIDE_MS = 480

/**
 * Kapan gerak perpindahan layar diperkirakan selesai. Pekerjaan latar yang hasilnya mengubah tampilan (mis. latar
 * buram untuk kaca selesai dibuat) menunggu sampai gerak selesai, supaya layar tidak disusun dan digambar ulang di
 * tengah gerak (penyebab gerak tersendat).
 */
internal object MotionClock {
    @Volatile private var until = 0L

    fun busyFor(ms: Int) {
        val t = SystemClock.uptimeMillis() + ms
        if (t > until) until = t
    }

    suspend fun awaitIdle() {
        while (true) {
            val left = until - SystemClock.uptimeMillis()
            if (left <= 0) return
            kotlinx.coroutines.delay(left)
        }
    }
}

/** Lama satu gerak zoom lengkap (dengan jeda awalnya), untuk [MotionClock]. */
internal const val ZOOM_TOTAL_MS = 100 + 520 + 80

/** Tempat terakhir layar disentuh (pecahan lebar dan tinggi layar), untuk titik asal zoom. */
internal object TouchSpot {
    @Volatile private var fx = 0.5f
    @Volatile private var fy = 0.5f
    @Volatile private var at = 0L

    fun mark(x: Float, y: Float) {
        fx = x.coerceIn(0f, 1f)
        fy = y.coerceIn(0f, 1f)
        at = SystemClock.uptimeMillis()
    }

    /** Titik asal zoom: tempat yang baru saja diketuk, atau tengah layar (misalnya dibuka dari widget). */
    fun origin(): TransformOrigin =
        if (SystemClock.uptimeMillis() - at < 1500) TransformOrigin(fx, fy) else TransformOrigin.Center
}

/** Catat tempat sentuhan di seluruh layar (tanpa mengganggu sentuhan itu sendiri). */
internal fun Modifier.trackTouch(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (e.type == PointerEventType.Press && size.width > 0 && size.height > 0) {
                val p = e.changes.firstOrNull()?.position ?: continue
                TouchSpot.mark(p.x / size.width, p.y / size.height)
            }
        }
    }
}

/** Buka (buku atau catatan): layar baru membesar dari titik [o], layar lama sedikit membesar sambil memudar. */
internal fun zoomOpen(o: TransformOrigin, from: Float = 0.45f, wait: Int = START_MS): ContentTransform =
    scaleIn(tween(ZOOM_MS, delayMillis = wait, easing = EaseZoom), initialScale = from, transformOrigin = o) togetherWith
        scaleOut(tween(ZOOM_MS, delayMillis = wait, easing = EaseZoom), targetScale = 1.08f, transformOrigin = o)

/**
 * Kembali dari daftar catatan: daftar bergeser keluar ke kanan (di atas), beranda di bawahnya ikut bergeser masuk
 * dengan pegas lembut; tarikan karetnya dibuat oleh [rubberStretch].
 */
internal fun slideBack(): ContentTransform =
    (slideInHorizontally(tween(SLIDE_MS + 220, delayMillis = START_MS, easing = EaseRubber)) { -it / 6 })
        .togetherWith(slideOutHorizontally(tween(SLIDE_MS, delayMillis = START_MS, easing = EaseSlide)) { it })
        .apply { targetContentZIndex = -1f }

/** Buka buku dari beranda: daftar catatan membesar dari buku yang diketuk (beranda memudar sendiri di bawahnya). */
internal fun bookOpen(o: TransformOrigin): ContentTransform =
    scaleIn(tween(ZOOM_MS, delayMillis = START_MS, easing = EaseZoom), initialScale = 0.5f, transformOrigin = o) togetherWith
        androidx.compose.animation.ExitTransition.None

/** Kembali ke beranda: daftar catatan bergeser keluar ke kanan (beranda masuk seperti karet di bawahnya). */
internal fun bookLeave(): ContentTransform =
    (androidx.compose.animation.EnterTransition.None togetherWith
        slideOutHorizontally(tween(SLIDE_MS, delayMillis = START_MS, easing = EaseSlide)) { it })
        .apply { targetContentZIndex = -1f }

/** Buka catatan: layar menulis membesar dari catatan yang diketuk (rak memudar sendiri di bawahnya). */
internal fun editorOpen(o: TransformOrigin): ContentTransform =
    scaleIn(tween(ZOOM_MS, delayMillis = EDITOR_WAIT_MS, easing = EaseZoom), initialScale = 0.45f, transformOrigin = o) togetherWith
        androidx.compose.animation.ExitTransition.None

/** Tutup catatan: layar menulis mengecil kembali ke catatannya (di atas rak yang muncul lagi). */
internal fun editorClose(o: TransformOrigin): ContentTransform =
    (androidx.compose.animation.EnterTransition.None togetherWith
        scaleOut(tween(ZOOM_MS, delayMillis = START_MS, easing = EaseZoom), targetScale = 0.45f, transformOrigin = o))
        .apply { targetContentZIndex = -1f }

/** Rak memudar sambil membesar saat catatan dibuka. */
internal fun libraryHideSpec() = tween<Float>(ZOOM_MS, delayMillis = EDITOR_WAIT_MS, easing = EaseZoom)

/** Rak muncul lagi (mengecil ke ukuran biasa) saat catatan ditutup. */
internal fun libraryShowSpec() = tween<Float>(ZOOM_MS, delayMillis = START_MS, easing = EaseZoom)

/** Jeda awal buka catatan: layar menulis paling berat disusun, jadi diberi waktu sedikit lebih lama. */
internal const val EDITOR_WAIT_MS = 100

/** Layar menulis mulai memudar sesudah sepertiga gerak tutupnya (terlihat mengecil dulu ke catatannya). */
internal const val START_FADE_OUT_MS = START_MS + ZOOM_MS * 30 / 100

/**
 * Pudar masuk/keluar satu layar di dalam gerak perpindahannya. Tembus pandangnya diterapkan langsung pada tiap
 * gambar (tanpa menggambar seluruh layar ke lapisan sementara dulu), jadi memudarkan layar yang berat (kaca, foto,
 * kertas) tetap ringan. [fadeIn]/[fadeOut]: layar ini memudar saat masuk/keluar (selain itu langsung tampak penuh).
 */
@OptIn(androidx.compose.animation.ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedContentScope.paneFade(fadeIn: Boolean, fadeOut: Boolean, inDelay: Int = START_MS, outDelay: Int = START_MS): Modifier {
    val a by transition.animateFloat(
        transitionSpec = {
            if (targetState == EnterExitState.PostExit) tween(ZOOM_MS * 45 / 100, delayMillis = outDelay)
            else tween(ZOOM_MS * 55 / 100, delayMillis = inDelay, easing = LinearOutSlowInEasing)
        },
        label = "pudar",
    ) { st ->
        when (st) {
            EnterExitState.Visible -> 1f
            EnterExitState.PreEnter -> if (fadeIn) 0f else 1f
            EnterExitState.PostExit -> if (fadeOut) 0f else 1f
        }
    }
    val tr = transition
    return Modifier.graphicsLayer {
        alpha = a
        val moving = tr.isRunning
        // Selama bergerak, isi layar digambar SEKALI ke satu gambar (lapisan perangkat keras) lalu gambar itu saja
        // yang diperbesar/digeser/dipudarkan di setiap bingkai. Tanpa ini seluruh layar (kaca, foto, kertas)
        // digambar ulang setiap bingkai sehingga geraknya patah-patah di HP. Diam: digambar langsung seperti biasa.
        compositingStrategy = if (moving) androidx.compose.ui.graphics.CompositingStrategy.Offscreen
            else androidx.compose.ui.graphics.CompositingStrategy.Auto
    }
}

/**
 * Isi [StateFlow] yang dibaca layar, kecuali selama [paused]: nilainya ditahan (dan layar tidak disusun ulang)
 * sampai tidak dijeda lagi.
 */
@Composable
internal fun <T> kotlinx.coroutines.flow.StateFlow<T>.collectUnlessPaused(paused: Boolean): T {
    val held = remember { arrayOfNulls<Any?>(1).also { it[0] = value } }
    if (paused) {
        @Suppress("UNCHECKED_CAST")
        return held[0] as T
    }
    val v by collectAsState()
    held[0] = v
    return v
}

/** Beranda memudar dan membesar saat buku dibuka. */
internal fun shelfOpenSpec() = tween<Float>(ZOOM_MS, delayMillis = START_MS, easing = EaseZoom)

/** Beranda masuk seperti karet saat kembali (dipakai untuk geser dan melarnya). */
internal fun shelfBackSpec() = tween<Float>(SLIDE_MS + 220, delayMillis = START_MS, easing = EaseRubber)

/** Satu layar penuh dengan akar geraknya sendiri (lihat [id.hananote.ui.theme.MotionRoot]). */
@Composable
internal fun MotionPane(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val root = remember { MotionRoot() }
    Box(modifier.fillMaxSize().motionRoot(root)) {
        CompositionLocalProvider(LocalMotionRoot provides root) { content() }
    }
}

/** Sentuhan berhenti di layar ini (tidak tembus ke layar di bawahnya); isinya tetap menerima sentuhan seperti biasa. */
internal fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Final) }
}

/** Tanpa gerak (misalnya pindah dari satu catatan ke catatan lain). */
internal fun noMotion(): ContentTransform =
    androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None

/**
 * Efek karet untuk layar yang masuk saat kembali ([on]): mula-mula melar ke samping, lalu memantul pelan ke bentuk
 * semula. Layar lain (atau saat tidak kembali) tidak berubah.
 */
@OptIn(androidx.compose.animation.ExperimentalAnimationApi::class)
@Composable
internal fun AnimatedContentScope.rubberStretch(on: Boolean): Modifier {
    val p by transition.animateFloat(
        transitionSpec = { if (on) tween(SLIDE_MS + 320, delayMillis = START_MS, easing = EaseRubber) else snap() },
        label = "karet",
    ) { st -> if (st == EnterExitState.PreEnter) 0f else 1f }
    if (!on) return Modifier
    return Modifier.graphicsLayer {
        val k = 1f - p
        scaleX = 1f + 0.07f * k
        scaleY = 1f - 0.025f * k
        transformOrigin = TransformOrigin(0f, 0.5f)
    }
}

/** Menyembul halus: membesar dengan pegas lembut (sedikit melewati ukuran akhir) sambil menebal. */
@Composable
internal fun rememberPop(show: Boolean = true): Animatable<Float, AnimationVector1D> {
    val p = remember { Animatable(0f) }
    LaunchedEffect(show) {
        if (show) {
            p.snapTo(0f)
            p.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow * 1.1f))
        }
    }
    return p
}

internal fun Modifier.popIn(p: Animatable<Float, AnimationVector1D>, origin: TransformOrigin, from: Float): Modifier = graphicsLayer {
    val v = p.value
    val s = from + (1f - from) * v
    scaleX = s
    scaleY = s
    alpha = (v * 1.8f).coerceIn(0f, 1f)
    transformOrigin = origin
}
