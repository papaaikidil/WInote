package id.hananote.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import id.hananote.data.LineEnd
import id.hananote.data.ShapeFill
import id.hananote.data.ShapeItem
import id.hananote.ink.ShapeArt

/** Warna isi bentuk (seperti palet PowerPoint/DeckCraft): biru, jingga, ungu, hijau, merah, kuning, abu, gelap, putih. */
internal val ShapeFillColors: List<Int> = listOf(
    0xFF2F6FD8.toInt(), 0xFFF26B1D.toInt(), 0xFF8E5BD6.toInt(), 0xFF2E9E6B.toInt(), 0xFFD64541.toInt(),
    0xFFF2B33D.toInt(), 0xFF8A8F98.toInt(), 0xFF1F2430.toInt(), 0xFFFFFFFF.toInt(), 0xFFDEEAF6.toInt(),
    0xFFE2EFD9.toInt(), 0xFFFFF2CC.toInt(),
)

/** Gambar kecil sebuah bentuk preset. */
@Composable
private fun ShapeIcon(name: String, size: Int = 40) {
    val item = remember(name) {
        val w = if (name == "line") 30f else 40f
        val h = if (name == "line") 30f else 28f
        ShapeItem(
            0f, 0f, w, h, 0f, ShapeArt.preset(name, w, h),
            if (name == "line") ShapeFill.EMPTY else ShapeFill.solid(0xFF5B8DEF.toInt()),
            0xFF2B3A55.toInt(), 1.2f, tail = if (name == "line") LineEnd.TRIANGLE else LineEnd.NONE,
        )
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    Canvas(Modifier.size(size.dp)) {
        drawIntoCanvas { cv ->
            val k = this.size.width / 44f
            val nc = cv.nativeCanvas
            nc.save()
            nc.scale(k, k)
            nc.translate((44f - item.w) / 2f, (44f - item.h) / 2f)
            ShapeArt.draw(nc, item, paint)
            nc.restore()
        }
    }
}

/** Sisipkan → Bentuk: pilih salah satu bentuk ala PowerPoint. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShapePickerDialog(onDismiss: () -> Unit, onCustom: (FloatArray, Boolean) -> Unit, onPick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bentuk") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(
                    "Bentuk berwarna seperti di PowerPoint. Sesudah dipilih, ubah warna lewat Isi dan Garis, atau ketuk " +
                        "“Teks” untuk menulis di dalamnya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                MyShapesSection(asFrame = false, onUse = onCustom)
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ShapeArt.PICKER.forEach { n ->
                        Box(
                            Modifier.size(50.dp).clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .clickable { onPick(n) }
                                .padding(5.dp),
                        ) { ShapeIcon(n) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

/** Tombol Isi, Garis, dan Teks di bilah pilihan saat bentuk dipilih. */
@Composable
internal fun ShapeStyleButtons(
    fill: Int,
    line: Int,
    lineWidth: Float,
    isLine: Boolean,
    onFill: (Int) -> Unit,
    onLine: (Int) -> Unit,
    onWidth: (Float) -> Unit,
    onEnds: (Int, Int) -> Unit,
    onText: (() -> Unit)?,
) {
    if (!isLine) {
        Box {
            var open by remember { mutableStateOf(false) }
            TextButton(onClick = { open = true }) {
                Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(if (fill == 0) Color.Transparent else Color(fill)).border(1.dp, Color(0x55000000), RoundedCornerShape(3.dp)))
                Text("  Isi")
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                Palette(ShapeFillColors, fill) { open = false; onFill(it) }
                DropdownMenuItem(text = { Text("Tanpa isi") }, onClick = { open = false; onFill(0) })
            }
        }
    }
    Box {
        var open by remember { mutableStateOf(false) }
        TextButton(onClick = { open = true }) {
            Box(Modifier.size(width = 14.dp, height = 4.dp).background(if (line == 0) Color(0x33000000) else Color(line)))
            Text("  Garis")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Palette(listOf(0xFF1F2430.toInt()) + ShapeFillColors.dropLast(3), line) { open = false; onLine(it) }
            Row(Modifier.padding(horizontal = 8.dp)) {
                listOf(0.75f to "Tipis", 1.5f to "Sedang", 3f to "Tebal", 6f to "Sangat tebal").forEach { (w, label) ->
                    TextButton(onClick = { open = false; onWidth(w) }) {
                        Text(label, color = if (line != 0 && kotlin.math.abs(lineWidth - w) < 0.01f) MaterialTheme.colorScheme.primary else Color.Unspecified)
                    }
                }
            }
            if (isLine) {
                DropdownMenuItem(text = { Text("Garis tanpa panah") }, onClick = { open = false; onEnds(LineEnd.NONE, LineEnd.NONE) })
                DropdownMenuItem(text = { Text("Panah di ujung →") }, onClick = { open = false; onEnds(LineEnd.NONE, LineEnd.TRIANGLE) })
                DropdownMenuItem(text = { Text("Panah dua arah ↔") }, onClick = { open = false; onEnds(LineEnd.TRIANGLE, LineEnd.TRIANGLE) })
            } else {
                DropdownMenuItem(text = { Text("Tanpa garis") }, onClick = { open = false; onLine(0) })
            }
        }
    }
    if (onText != null) TextButton(onClick = onText) { Text("Teks") }
}

@Composable
private fun Palette(colors: List<Int>, current: Int, onPick: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 8.dp)) {
        colors.chunked(6).forEach { row ->
            Row {
                row.forEach { col -> ColorDot(Color(col), col == current, { onPick(col) }, size = 26.dp) }
            }
        }
    }
}
