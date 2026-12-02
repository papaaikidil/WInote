package id.hananote.ui

import android.graphics.Paint
import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import id.hananote.data.AnimEffect
import id.hananote.data.SlideAnim
import id.hananote.data.SlideTransition
import id.hananote.ink.SlideMotion
import kotlin.math.roundToInt

private val PREVIEW_PAPER = Color(0xFFFBF8F2)

/** Contoh gerak animasi: kartu "Aa" dan coretan, diputar berulang. */
@Composable
internal fun AnimPreview(effect: AnimEffect, accent: Color, modifier: Modifier) {
    key(effect) {
        val dur = when (effect) {
            AnimEffect.WRITE -> 1600
            AnimEffect.APPEAR -> 250
            else -> effect.durationMs.toInt()
        }
        val pause = 900
        val tr = rememberInfiniteTransition(label = "contoh animasi")
        val clock by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(dur + pause, easing = LinearEasing)), label = "waktu")
        val pose = remember { SlideMotion.Pose() }
        val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
        val ink = remember { android.graphics.Path() }
        val part = remember { android.graphics.Path() }
        Canvas(modifier) {
            val t = (clock * (dur + pause) / dur).coerceAtMost(1f)
            val w = size.width
            val h = size.height
            val card = RectF(w * 0.3f, h * 0.2f, w * 0.7f, h * 0.56f)
            ink.reset()
            ink.moveTo(w * 0.28f, h * 0.74f)
            ink.cubicTo(w * 0.36f, h * 0.62f, w * 0.42f, h * 0.88f, w * 0.5f, h * 0.74f)
            ink.cubicTo(w * 0.58f, h * 0.6f, w * 0.64f, h * 0.88f, w * 0.72f, h * 0.72f)
            val obj = RectF(w * 0.26f, h * 0.18f, w * 0.74f, h * 0.86f)
            SlideMotion.pose(effect, t, pose, obj.right, w - obj.left, obj.bottom, h - obj.top)
            drawIntoCanvas { cv ->
                val c = cv.nativeCanvas
                val save = c.save()
                c.clipRect(0f, 0f, w, h)
                if (effect != AnimEffect.WRITE) {
                    c.translate(pose.dx, pose.dy)
                    if (pose.rotation != 0f) c.rotate(pose.rotation, obj.centerX(), obj.centerY())
                    if (pose.scale != 1f) c.scale(pose.scale, pose.scale, obj.centerX(), obj.centerY())
                    if (pose.reveal < 1f) c.clipRect(obj.left, obj.top, obj.left + obj.width() * pose.reveal, obj.bottom)
                }
                val a = (pose.alpha * 255f).roundToInt().coerceIn(0, 255)
                val cardAlpha = if (effect == AnimEffect.WRITE) (t * 255f).roundToInt().coerceIn(0, 255) else a
                paint.style = Paint.Style.FILL
                paint.color = accent.toArgb()
                paint.alpha = cardAlpha
                c.drawRoundRect(card, h * 0.06f, h * 0.06f, paint)
                paint.color = android.graphics.Color.WHITE
                paint.alpha = cardAlpha
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = h * 0.2f
                paint.isFakeBoldText = true
                c.drawText("Aa", card.centerX(), card.centerY() + h * 0.07f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = h * 0.035f
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = 0xFF1F2A44.toInt()
                paint.alpha = if (effect == AnimEffect.WRITE) 255 else a
                if (effect == AnimEffect.WRITE) {
                    val pm = PathMeasure(ink, false)
                    part.reset()
                    pm.getSegment(0f, pm.length * t, part, true)
                    c.drawPath(part, paint)
                } else {
                    c.drawPath(ink, paint)
                }
                c.restoreToCount(save)
            }
        }
    }
}

/** Jendela animasi masuk untuk objek yang dipilih. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnimDialog(
    current: SlideAnim?,
    hasAnim: Boolean,
    used: List<Int>,
    accent: Color,
    onDismiss: () -> Unit,
    onApply: (SlideAnim) -> Unit,
    onRemove: () -> Unit,
) {
    val fresh = (used.maxOrNull() ?: 0) + 1
    var effect by remember { mutableStateOf(current?.effect ?: AnimEffect.FADE) }
    var order by remember { mutableIntStateOf(current?.order ?: fresh) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Animasi masuk") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PREVIEW_PAPER),
                ) {
                    AnimPreview(effect, accent, Modifier.fillMaxWidth().height(120.dp))
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AnimEffect.entries.forEach { e ->
                        FilterChip(selected = e == effect, onClick = { effect = e }, label = { Text(e.label) })
                    }
                }
                if (effect == AnimEffect.WRITE) {
                    Text(
                        "Tulisan tangan muncul seperti sedang ditulis; teks dan benda lain memudar masuk.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Muncul pada langkah", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    OutlinedIconButton(onClick = { if (order > 1) order-- }) { Icon(Icons.Filled.Remove, contentDescription = "Langkah lebih awal") }
                    Text(
                        order.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.width(44.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    OutlinedIconButton(onClick = { if (order < fresh + 1) order++ }) { Icon(Icons.Filled.Add, contentDescription = "Langkah lebih akhir") }
                }
                Text(
                    buildString {
                        append("Objek dengan langkah yang sama muncul bersamaan, tiap ketukan memunculkan satu langkah. ")
                        append(if (used.isEmpty()) "Halaman ini belum punya animasi." else "Langkah yang sudah dipakai: ${used.joinToString(", ")}.")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onApply(SlideAnim(order, effect)) }) { Text("Terapkan") } },
        dismissButton = {
            Row {
                if (hasAnim) TextButton(onClick = onRemove) { Text("Hapus animasi", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        },
    )
}

/** Contoh transisi: slide "1" berganti ke slide "2", diputar berulang. */
@Composable
internal fun TransitionPreview(tr: SlideTransition, modifier: Modifier) {
    key(tr) {
        val dur = tr.durationMs.toInt().coerceAtLeast(300)
        val pause = 800
        val anim = rememberInfiniteTransition(label = "contoh transisi")
        val clock by anim.animateFloat(0f, 1f, infiniteRepeatable(tween(dur + pause, easing = LinearEasing)), label = "waktu")
        val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
        val cam = remember { android.graphics.Camera() }
        val mx = remember { android.graphics.Matrix() }
        Canvas(modifier) {
            val t = (clock * (dur + pause) / dur).coerceAtMost(1f)
            val e = SlideMotion.easeInOut(t)
            val w = size.width
            val h = size.height
            val slide = RectF(w * 0.18f, h * 0.12f, w * 0.82f, h * 0.88f)
            drawIntoCanvas { cv ->
                val c = cv.nativeCanvas
                c.save()
                c.clipRect(0f, 0f, w, h)
                c.drawColor(0xFF15161A.toInt())
                fun one(label: String, color: Int, dx: Float = 0f, alpha: Float = 1f, scale: Float = 1f, rotY: Float = 0f) {
                    if (alpha <= 0f) return
                    val s = c.save()
                    c.translate(dx, 0f)
                    if (rotY != 0f) {
                        cam.save(); cam.rotateY(rotY); cam.getMatrix(mx); cam.restore()
                        mx.preTranslate(-w / 2f, -h / 2f); mx.postTranslate(w / 2f, h / 2f)
                        c.concat(mx)
                    }
                    if (scale != 1f) c.scale(scale, scale, w / 2f, h / 2f)
                    paint.style = Paint.Style.FILL
                    paint.color = color
                    paint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
                    c.drawRect(slide, paint)
                    paint.color = 0xFF2B2F3A.toInt()
                    paint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
                    paint.textAlign = Paint.Align.CENTER
                    paint.textSize = h * 0.36f
                    paint.isFakeBoldText = true
                    c.drawText(label, slide.centerX(), slide.centerY() + h * 0.12f, paint)
                    c.restoreToCount(s)
                }
                val a = 0xFFDCE8FF.toInt()
                val b = 0xFFFFE3CC.toInt()
                when (tr) {
                    SlideTransition.NONE -> if (t < 0.5f) one("1", a) else one("2", b)
                    SlideTransition.FADE -> { one("1", a, alpha = 1f - e); one("2", b, alpha = e) }
                    SlideTransition.PUSH -> { one("1", a, dx = -w * e); one("2", b, dx = w * (1f - e)) }
                    SlideTransition.COVER -> { one("1", a); one("2", b, dx = w * (1f - e)) }
                    SlideTransition.ZOOM -> { one("1", a, alpha = 1f - e, scale = 1f + 0.25f * e); one("2", b, alpha = e, scale = 0.8f + 0.2f * e) }
                    SlideTransition.FLIP -> if (t < 0.5f) one("1", a, rotY = 180f * t) else one("2", b, rotY = 180f * t - 180f)
                }
                c.restore()
            }
        }
    }
}

/** Pilih transisi saat halaman ini masuk ketika diputar sebagai slide. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TransitionDialog(current: SlideTransition, onDismiss: () -> Unit, onApply: (SlideTransition, Boolean) -> Unit) {
    var tr by remember { mutableStateOf(current.takeIf { it != SlideTransition.NONE } ?: SlideTransition.FADE) }
    var all by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transisi halaman") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp))) {
                    TransitionPreview(tr, Modifier.fillMaxWidth().height(120.dp))
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SlideTransition.entries.forEach { t ->
                        FilterChip(selected = t == tr, onClick = { tr = t }, label = { Text(t.label) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = all, onCheckedChange = { all = it })
                    Text("Pakai untuk semua halaman")
                }
                Text(
                    "Transisi dipakai saat halaman ini masuk ketika catatan diputar sebagai slide.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onApply(tr, all) }) { Text("Terapkan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
