package id.hananote.ink

import id.hananote.data.AnimEffect
import kotlin.math.min
import kotlin.math.pow

/**
 * Gerak animasi slide: posisi, ukuran, putaran, dan kepekatan objek pada kemajuan t (0..1). Dipakai pemutar slide
 * dan pratinjau di jendela Animasi supaya keduanya bergerak sama persis.
 */
object SlideMotion {
    class Pose {
        var alpha = 1f
        var scale = 1f
        var dx = 0f
        var dy = 0f
        var rotation = 0f
        /** Bagian yang sudah tampil dari kiri ke kanan (mengusap) atau bagian tulisan yang sudah tertulis. */
        var reveal = 1f

        fun reset() {
            alpha = 1f; scale = 1f; dx = 0f; dy = 0f; rotation = 0f; reveal = 1f
        }
    }

    fun easeOut(t: Float): Float = 1f - (1f - t).pow(3)
    fun easeInOut(t: Float): Float = if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f

    /** Melenting: sedikit melewati ukuran akhir lalu kembali. */
    fun easeOutBack(t: Float): Float {
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val u = t - 1f
        return 1f + c3 * u * u * u + c1 * u * u
    }

    /**
     * Pose efek [e] pada kemajuan [t]. [fromLeft]..[fromBottom]: jarak (dalam satuan yang sama dengan dx/dy) supaya
     * objek mulai dari luar layar di sisi itu.
     */
    fun pose(e: AnimEffect, t0: Float, out: Pose, fromLeft: Float, fromRight: Float, fromTop: Float, fromBottom: Float) {
        val t = t0.coerceIn(0f, 1f)
        out.reset()
        when (e) {
            AnimEffect.APPEAR -> out.alpha = if (t > 0f) 1f else 0f
            AnimEffect.FADE -> out.alpha = easeInOut(t)
            AnimEffect.ZOOM -> {
                out.scale = 0.25f + 0.75f * easeOut(t)
                out.alpha = min(1f, t * 2.5f)
            }
            AnimEffect.POP -> {
                out.scale = easeOutBack(t).coerceAtLeast(0.01f)
                out.alpha = min(1f, t * 4f)
            }
            AnimEffect.FLY_LEFT -> out.dx = -fromLeft * (1f - easeOut(t))
            AnimEffect.FLY_RIGHT -> out.dx = fromRight * (1f - easeOut(t))
            AnimEffect.FLY_TOP -> out.dy = -fromTop * (1f - easeOut(t))
            AnimEffect.FLY_BOTTOM -> out.dy = fromBottom * (1f - easeOut(t))
            AnimEffect.WIPE -> out.reveal = easeInOut(t)
            AnimEffect.SPIN -> {
                val k = easeOut(t)
                out.rotation = -270f * (1f - k)
                out.scale = 0.2f + 0.8f * k
                out.alpha = min(1f, t * 2f)
            }
            AnimEffect.WRITE -> {
                out.reveal = t
                out.alpha = min(1f, t * 3f)
            }
        }
    }
}
