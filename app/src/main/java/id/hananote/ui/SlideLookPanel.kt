package id.hananote.ui

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.hananote.data.Scene
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Contoh tampilan satu adegan di layar presentasi, dengan sorotan yang sedang diatur. */
@Composable
internal fun SlideLookSample(image: ImageBitmap?, pageWidth: Float, pageHeight: Float, scene: Scene, look: SlideLook, modifier: Modifier) {
    val spot = remember { Spotlight() }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val config = LocalConfiguration.current
    val screenWidth = max(1, config.screenWidthDp).toFloat()
    val aspect = screenWidth / max(1, config.screenHeightDp)
    BoxWithConstraints(modifier.padding(12.dp), contentAlignment = Alignment.Center) {
        val w = if (maxWidth / maxHeight > aspect) maxHeight * aspect else maxWidth
        val h = w / aspect
        val density = LocalDensity.current.density
        Box(Modifier.size(w, h)) {
            androidx.compose.foundation.Canvas(
                Modifier.size(w, h).semantics { contentDescription = "Contoh sorotan" },
            ) {
                drawIntoCanvas { canvas ->
                    val c = canvas.nativeCanvas
                    val source = image?.asAndroidBitmap() ?: return@drawIntoCanvas
                    val vw = size.width
                    val vh = size.height
                    // Sama dengan kamera presentasi: adegan diberi ruang tepi 1,22.
                    val s = min(vw / ((scene.r - scene.l) * 1.22f), vh / ((scene.b - scene.t) * 1.22f))
                    val left = vw / 2f - (scene.l + scene.r) / 2f * s
                    val top = vh / 2f - (scene.t + scene.b) / 2f * s
                    val at = RectF(left, top, left + pageWidth * s, top + pageHeight * s)
                    val box = RectF(left + scene.l * s, top + scene.t * s, left + scene.r * s, top + scene.b * s)
                    val save = c.save()
                    c.clipRect(0f, 0f, vw, vh)
                    c.drawColor(android.graphics.Color.BLACK)
                    c.drawBitmap(source, null, at, paint)
                    spot.draw(
                        c, vw.roundToInt(), vh.roundToInt(), box, 1f, look, "contoh:${source.generationId}",
                        source, at, at.width(), density * w.value / screenWidth,
                    )
                    c.restoreToCount(save)
                }
            }
        }
    }
}

/** Semua pengaturan sorotan dan gerak kamera. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SlideLookControls(look: SlideLook, onChange: (SlideLook) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((name, preset) in SlideLook.PRESETS) {
                val on = look.dim == preset.dim && look.soft == preset.soft && look.blur == preset.blur && look.distance == preset.distance
                FilterChip(
                    selected = on,
                    onClick = { onChange(preset.copy(arc = look.arc, depth = look.depth, inward = look.inward, speed = look.speed)) },
                    label = { Text(name) },
                )
            }
        }
        LookSlider("Kepekatan", look.dim) { onChange(look.copy(dim = it)) }
        LookSlider("Kelembutan", look.soft) { onChange(look.copy(soft = it)) }
        LookSlider("Masuk ke dalam frame", look.inward) { onChange(look.copy(inward = it)) }
        LookSlider("Tingkat blur", look.blur) { onChange(look.copy(blur = it)) }
        LookSlider("Jarak blur", look.distance) { onChange(look.copy(distance = it)) }
        Text("Gerak kamera", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = look.arc, onClick = { onChange(look.copy(arc = true)) }, label = { Text("Zoom out lalu masuk") })
            FilterChip(selected = !look.arc, onClick = { onChange(look.copy(arc = false)) }, label = { Text("Geser halus") })
        }
        LookSlider("Kecepatan kamera", look.speed, String.format(Locale("id"), "%.1f×", 1f / look.slowness)) { onChange(look.copy(speed = it)) }
        if (look.arc) LookSlider("Jauhnya zoom out", look.depth) { onChange(look.copy(depth = it)) }
    }
}

@Composable
private fun LookSlider(label: String, value: Float, shown: String = "${(value * 100).roundToInt()}%", onChange: (Float) -> Unit) {
    Text("$label  $shown", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
    Slider(value = value, onValueChange = onChange, modifier = Modifier.height(32.dp))
}
