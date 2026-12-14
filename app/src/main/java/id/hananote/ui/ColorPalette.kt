package id.hananote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val Rainbow = listOf(
    Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFF00FFFF),
    Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000),
)

/**
 * Palet warna yang bisa disentuh dan digeser: kotak kepekatan/kecerahan di atas, pita corak warna di bawah.
 * Setiap gerakan jari langsung mengirim warna baru ke [onChange].
 */
@Composable
fun AccentPalette(color: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) } }
    var h by remember { mutableFloatStateOf(start[0]) }
    var s by remember { mutableFloatStateOf(start[1]) }
    var v by remember { mutableFloatStateOf(start[2]) }
    val send by rememberUpdatedState(onChange)
    fun emit() = send(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
    val hue = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, 1f, 1f)))
    val outline = MaterialTheme.colorScheme.outlineVariant
    val current = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Contoh warna: berubah langsung mengikuti jari.
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(current)
                .border(1.dp, outline, RoundedCornerShape(12.dp)),
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, outline, RoundedCornerShape(14.dp))
                .semantics { contentDescription = "Palet warna, sentuh atau geser untuk memilih" }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        fun at(p: Offset) {
                            s = (p.x / size.width).coerceIn(0f, 1f)
                            v = (1f - p.y / size.height).coerceIn(0f, 1f)
                        }
                        val down = awaitFirstDown()
                        down.consume()
                        at(down.position)
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull() ?: break
                            if (!ch.pressed) break
                            ch.consume()
                            at(ch.position)
                        }
                        // Warna dipasang ke aplikasi saat jari diangkat, supaya geseran tidak terputus.
                        emit()
                    }
                },
        ) {
            drawRect(Brush.horizontalGradient(listOf(Color.White, hue)))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            val p = Offset(s * size.width, (1f - v) * size.height)
            drawCircle(Color.Black.copy(alpha = 0.35f), radius = 13.dp.toPx(), center = p, style = Stroke(5.dp.toPx()))
            drawCircle(Color.White, radius = 13.dp.toPx(), center = p, style = Stroke(3.dp.toPx()))
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .semantics { contentDescription = "Pita corak warna, geser untuk memilih" }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        fun at(p: Offset) {
                            h = (p.x / size.width * 360f).coerceIn(0f, 359.9f)
                        }
                        val down = awaitFirstDown()
                        down.consume()
                        at(down.position)
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull() ?: break
                            if (!ch.pressed) break
                            ch.consume()
                            at(ch.position)
                        }
                        // Warna dipasang ke aplikasi saat jari diangkat, supaya geseran tidak terputus.
                        emit()
                    }
                },
        ) {
            drawRect(Brush.horizontalGradient(Rainbow))
            val x = h / 360f * size.width
            drawCircle(Color.White, radius = size.height / 2f - 2.dp.toPx(), center = Offset(x, size.height / 2f), style = Stroke(3.dp.toPx()))
            drawCircle(Color.Black.copy(alpha = 0.3f), radius = size.height / 2f - 0.5.dp.toPx(), center = Offset(x, size.height / 2f), style = Stroke(1.dp.toPx()))
        }
    }
}
