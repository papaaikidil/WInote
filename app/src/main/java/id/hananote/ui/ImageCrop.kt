package id.hananote.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Atur posisi gambar sebelum dipakai: geser dengan jari, cubit (atau penggeser) untuk memperbesar. Bagian di dalam
 * bingkai (perbandingan [aspect] = lebar/tinggi) yang dipakai. [onDone] menerima kotak potongan dalam piksel gambar.
 */
@Composable
internal fun ImageCropDialog(
    bitmap: Bitmap,
    aspect: Float,
    title: String,
    hint: String,
    corner: Int = 12,
    onCancel: () -> Unit,
    onDone: (android.graphics.Rect) -> Unit,
) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    var zoom by remember { mutableFloatStateOf(1f) }
    var ox by remember { mutableFloatStateOf(0f) }
    var oy by remember { mutableFloatStateOf(0f) }
    var frame by remember { mutableStateOf(IntSize.Zero) }
    val iw = bitmap.width.toFloat()
    val ih = bitmap.height.toFloat()
    fun base(): Float = if (frame.width == 0) 1f else max(frame.width / iw, frame.height / ih)
    fun clamp() {
        val s = base() * zoom
        val mx = max(0f, (iw * s - frame.width) / 2f)
        val my = max(0f, (ih * s - frame.height) / 2f)
        ox = ox.coerceIn(-mx, mx)
        oy = oy.coerceIn(-my, my)
    }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Padat (bukan setengah bening seperti panel gaya kaca), supaya jendela di belakangnya tidak tembus.
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier.padding(16.dp).widthIn(max = 640.dp),
        ) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                BoxWithConstraints(Modifier.fillMaxWidth().heightIn(max = 460.dp), contentAlignment = Alignment.Center) {
                    val maxW = maxWidth
                    val maxH = if (maxHeight.value.isFinite()) maxHeight else 460.dp
                    val w = minOf(maxW, maxH * aspect)
                    val h = w / aspect
                    val shape = RoundedCornerShape(corner.dp)
                    Box(
                        Modifier.size(w, h).clip(shape)
                            .border(2.dp, MaterialTheme.colorScheme.primary, shape)
                            .onSizeChanged { frame = it; clamp() }
                            .pointerInput(bitmap) {
                                detectTransformGestures { _, pan, z, _ ->
                                    zoom = (zoom * z).coerceIn(1f, 5f)
                                    ox += pan.x
                                    oy += pan.y
                                    clamp()
                                }
                            },
                    ) {
                        Canvas(Modifier.size(w, h)) {
                            val s = base() * zoom
                            val dw = iw * s
                            val dh = ih * s
                            val left = size.width / 2f - dw / 2f + ox
                            val top = size.height / 2f - dh / 2f + oy
                            drawImage(
                                image,
                                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                dstSize = IntSize(dw.roundToInt(), dh.roundToInt()),
                                filterQuality = FilterQuality.Medium,
                            )
                            // Garis bantu sepertiga.
                            val line = Color.White.copy(alpha = 0.45f)
                            for (k in 1..2) {
                                drawLine(line, Offset(size.width * k / 3f, 0f), Offset(size.width * k / 3f, size.height), 1f)
                                drawLine(line, Offset(0f, size.height * k / 3f), Offset(size.width, size.height * k / 3f), 1f)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Perbesar", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = zoom,
                        onValueChange = { zoom = it; clamp() },
                        valueRange = 1f..5f,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { zoom = 1f; ox = 0f; oy = 0f }) { Text("Tengah") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onCancel) { Text("Batal") }
                    TextButton(onClick = {
                        if (frame.width == 0) return@TextButton
                        val s = base() * zoom
                        val left = frame.width / 2f - iw * s / 2f + ox
                        val top = frame.height / 2f - ih * s / 2f + oy
                        val x0 = (-left / s).coerceIn(0f, iw - 1f)
                        val y0 = (-top / s).coerceIn(0f, ih - 1f)
                        val cw = (frame.width / s).coerceIn(1f, iw - x0)
                        val ch = (frame.height / s).coerceIn(1f, ih - y0)
                        onDone(android.graphics.Rect(x0.roundToInt(), y0.roundToInt(), (x0 + cw).roundToInt(), (y0 + ch).roundToInt()))
                    }) { Text("Pakai") }
                }
            }
        }
    }
}

/** Potong [src] ke kotak [r], lalu perkecil supaya tidak lebih dari [maxW]×[maxH]. */
internal fun cropBitmap(src: Bitmap, r: android.graphics.Rect, maxW: Int, maxH: Int): Bitmap {
    val x = r.left.coerceIn(0, src.width - 1)
    val y = r.top.coerceIn(0, src.height - 1)
    val w = r.width().coerceIn(1, src.width - x)
    val h = r.height().coerceIn(1, src.height - y)
    val cut = Bitmap.createBitmap(src, x, y, w, h)
    val k = minOf(1f, maxW / w.toFloat(), maxH / h.toFloat())
    if (k >= 1f) return cut
    val out = Bitmap.createScaledBitmap(cut, max(1, (w * k).roundToInt()), max(1, (h * k).roundToInt()), true)
    if (out !== cut) cut.recycle()
    return out
}

/** Baca gambar yang sudah disalin ke folder sampul (untuk diatur posisinya). */
internal fun loadForCrop(file: java.io.File?): Bitmap? =
    file?.takeIf { it.exists() }?.let { runCatching { android.graphics.BitmapFactory.decodeFile(it.path) }.getOrNull() }

