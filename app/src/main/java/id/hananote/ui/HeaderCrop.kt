package id.hananote.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/** Membuka foto (lengkap dengan putarannya) dalam ukuran yang cukup untuk dipotong. */
private fun bukaFotoKepala(file: File): Bitmap? = runCatching {
    val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, b)
    var sample = 1
    while (max(b.outWidth, b.outHeight) / sample > 2400) sample *= 2
    val o = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw = BitmapFactory.decodeFile(file.path, o) ?: return@runCatching null
    val deg = when (
        android.media.ExifInterface(file.path)
            .getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)
    ) {
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (deg == 0f) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(deg) }, true)
}.getOrNull()

/**
 * Layar pas-foto untuk latar beranda: foto digeser dan dicubit di dalam bingkai yang bentuknya
 * sama dengan kepala beranda; yang tampak di bingkai itulah yang disimpan.
 */
@Composable
internal fun HeaderCropDialog(
    source: File,
    aspect: Float,
    onCancel: () -> Unit,
    /** Letak potongan sebelumnya (kiri, atas, kanan, bawah; 0..1 dari foto), untuk mengatur ulang posisi. */
    initial: FloatArray? = null,
    onDone: (Bitmap, FloatArray) -> Unit,
) {
    val bmp by produceState<Bitmap?>(null, source) { value = withContext(Dispatchers.IO) { bukaFotoKepala(source) } }
    var fw by remember { mutableFloatStateOf(0f) }
    var fh by remember { mutableFloatStateOf(0f) }
    var sc by remember { mutableFloatStateOf(1f) }
    var ox by remember { mutableFloatStateOf(0f) }
    var oy by remember { mutableFloatStateOf(0f) }
    val b = bmp
    val s0 = if (b != null && fw > 0f) max(fw / b.width, fh / b.height) else 1f
    LaunchedEffect(b, fw, fh) {
        if (b != null && fw > 0f) {
            val ini = initial?.takeIf { it.size == 4 && it[2] > it[0] && it[3] > it[1] }
            if (ini != null) {
                sc = (fw / ((ini[2] - ini[0]) * b.width)).coerceIn(s0, s0 * 6f)
                ox = (-ini[0] * b.width * sc).coerceIn(fw - b.width * sc, 0f)
                oy = (-ini[1] * b.height * sc).coerceIn(fh - b.height * sc, 0f)
            } else {
                sc = s0
                ox = (fw - b.width * sc) / 2f
                oy = (fh - b.height * sc) / 2f
            }
        }
    }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF14161A)).statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Atur foto latar", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Geser untuk menggeser foto, cubit untuk memperbesar. Bagian bawah akan memudar menyatu dengan latar beranda.",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspect.coerceIn(0.8f, 3.5f))
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .onSizeChanged { fw = it.width.toFloat(); fh = it.height.toFloat() }
                        .semantics { contentDescription = "Bingkai foto, geser dan cubit untuk mengatur" }
                        .pointerInput(b, s0, fw, fh) {
                            if (b == null || fw <= 0f) return@pointerInput
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val ns = (sc * zoom).coerceIn(s0, s0 * 6f)
                                val k = ns / sc
                                var nx = centroid.x - (centroid.x - ox) * k + pan.x
                                var ny = centroid.y - (centroid.y - oy) * k + pan.y
                                nx = nx.coerceIn(fw - b.width * ns, 0f)
                                ny = ny.coerceIn(fh - b.height * ns, 0f)
                                sc = ns; ox = nx; oy = ny
                            }
                        },
                ) {
                    if (b == null) {
                        Text("Membuka foto…", color = Color.White.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.Center))
                    } else {
                        val img = remember(b) { b.asImageBitmap() }
                        Canvas(Modifier.fillMaxSize()) {
                            translate(ox, oy) {
                                scale(sc, sc, pivot = Offset.Zero) { drawImage(img, filterQuality = FilterQuality.Medium) }
                            }
                        }
                        // Perkiraan bagian yang memudar di beranda.
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color(0xFF14161A).copy(alpha = 0.75f))
                            )
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onCancel) { Text("Batal", color = Color.White) }
                    Spacer(Modifier.height(0.dp).padding(start = 8.dp))
                    Button(
                        enabled = b != null && fw > 0f,
                        onClick = {
                            val src = b ?: return@Button
                            val x = (-ox / sc).toInt().coerceIn(0, src.width - 1)
                            val y = (-oy / sc).toInt().coerceIn(0, src.height - 1)
                            val w = (fw / sc).toInt().coerceIn(1, src.width - x)
                            val h = (fh / sc).toInt().coerceIn(1, src.height - y)
                            var out = Bitmap.createBitmap(src, x, y, w, h)
                            if (out.width > 1600) out = Bitmap.createScaledBitmap(out, 1600, (out.height * 1600f / out.width).toInt().coerceAtLeast(1), true)
                            val bw = src.width.toFloat()
                            val bh = src.height.toFloat()
                            onDone(out, floatArrayOf(x / bw, y / bh, (x + w) / bw, (y + h) / bh))
                        },
                    ) { Text("Terapkan") }
                }
            }
        }
    }
}
