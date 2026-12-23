package id.hananote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp

/** Warna gradasi bawaan bar kemajuan membaca. */
internal const val READ_BAR_START = 0xFFC23B5E.toInt()
internal const val READ_BAR_END = 0xFFFFC62E.toInt()

/** Gradasi siap pakai: nama, warna awal, warna akhir. */
internal val READ_BAR_PRESETS = listOf(
    Triple("Senja", READ_BAR_START, READ_BAR_END),
    Triple("Laut", 0xFF1565C0.toInt(), 0xFF4DD0E1.toInt()),
    Triple("Daun", 0xFF2E7D32.toInt(), 0xFFC0CA33.toInt()),
    Triple("Anggur", 0xFF6E3A5E.toInt(), 0xFFF48FB1.toInt()),
)

/**
 * Bar kemajuan membaca gaya Liquid Glass: tabung kaca, isian gradasi berkilap, dan balon persen di ujung isian
 * (tanpa balon bila belum mulai dibaca). [clear] 0..100 = beningnya tabung kaca, [shine] 0..100 = kuatnya kilap.
 */
@Composable
internal fun ReadBar(frac: Float, started: Boolean, start: Color, end: Color, clear: Int, shine: Int, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val bubbleTop = lerp(start, end, 0.35f)
    val bubbleEnd = lerp(start, end, 0.85f)
    val onBubble = if (lerp(start, end, 0.6f).luminance() > 0.45f) Color(0xFF3A2200) else Color.White
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, color = onBubble)
    val text = measurer.measure("${(frac * 100).toInt()}%", style, maxLines = 1)
    val density = LocalDensity.current
    val bubbleH = with(density) { text.size.height.toDp() } + 4.dp
    val barH = 14.dp
    val tail = 5.dp
    val total = if (started) bubbleH + tail + barH else barH
    Canvas(modifier.fillMaxWidth().height(total)) {
        val h = barH.toPx()
        val top = size.height - h
        val r = CornerRadius(h / 2, h / 2)
        val solid = 1f - clear.coerceIn(0, 100) / 100f
        val gloss = shine.coerceIn(0, 100) / 100f
        val hair = 1.dp.toPx()
        // Bayangan lembut, badan tabung, lalu tepi kacanya.
        drawRoundRect(Color.Black.copy(alpha = 0.10f), Offset(0f, top + 1.5f * hair), Size(size.width, h), r)
        drawRoundRect(Color.White.copy(alpha = 0.22f + 0.70f * solid), Offset(0f, top), Size(size.width, h), r)
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.8f)), top, top + h),
            Offset(hair / 2, top + hair / 2), Size(size.width - hair, h - hair), CornerRadius((h - hair) / 2, (h - hair) / 2), style = Stroke(hair),
        )
        val pad = 2.dp.toPx()
        val ih = h - 2 * pad
        val full = size.width - 2 * pad
        val w = if (frac <= 0f) 0f else (full * frac).coerceIn(ih, full)
        if (w > 0f) {
            val ir = CornerRadius(ih / 2, ih / 2)
            drawRoundRect(Brush.horizontalGradient(listOf(start, lerp(start, end, 0.55f), end), pad, pad + w), Offset(pad, top + pad), Size(w, ih), ir)
            drawRoundRect(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f * gloss), Color.White.copy(alpha = 0.08f * gloss)), top + pad, top + pad + ih * 0.5f),
                Offset(pad + ih * 0.3f, top + pad + hair * 0.6f), Size((w - ih * 0.6f).coerceAtLeast(0f), ih * 0.4f), CornerRadius(ih * 0.2f, ih * 0.2f),
            )
        }
        if (!started) return@Canvas
        val bw = text.size.width + 14.dp.toPx()
        val bh = bubbleH.toPx()
        val tip = pad + w
        val left = (tip - bw / 2).coerceIn(0f, (size.width - bw).coerceAtLeast(0f))
        val half = tail.toPx()
        val cx = tip.coerceIn(left + half + 6.dp.toPx(), (left + bw - half - 6.dp.toPx()).coerceAtLeast(left + half + 6.dp.toPx()))
        val pill = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(left, 0f, left + bw, bh, CornerRadius(bh / 2, bh / 2)))
        }
        val arrow = Path().apply {
            moveTo(cx - half, bh - hair)
            lineTo(cx, bh + half)
            lineTo(cx + half, bh - hair)
            close()
        }
        val bubble = Path().apply { op(pill, arrow, androidx.compose.ui.graphics.PathOperation.Union) }
        drawPath(bubble, Brush.horizontalGradient(listOf(bubbleTop, bubbleEnd), left, left + bw))
        drawPath(bubble, Color.White.copy(alpha = 0.85f), style = Stroke(1.2f * hair))
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f * gloss), Color.Transparent), 0f, bh * 0.55f),
            Offset(left + bh * 0.25f, 1.5f * hair), Size(bw - bh * 0.5f, bh * 0.45f), CornerRadius(bh * 0.22f, bh * 0.22f),
        )
        drawText(text, topLeft = Offset(left + (bw - text.size.width) / 2, (bh - text.size.height) / 2))
    }
}
