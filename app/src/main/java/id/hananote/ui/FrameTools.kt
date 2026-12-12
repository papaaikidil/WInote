package id.hananote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.hananote.data.FrameItem
import id.hananote.data.FrameShape
import id.hananote.ink.Frames

/** Bingkai siap pakai yang tepinya memudar sampai bening, supaya foto tampak menyatu dengan latar. */
internal val FEATHER_PRESETS = listOf(
    Triple("Pudar kotak", FrameShape.RECT, 0.22f),
    Triple("Pudar oval", FrameShape.OVAL, 0.32f),
    Triple("Pudar lingkaran", FrameShape.CIRCLE, 0.34f),
    Triple("Pudar hati", FrameShape.HEART, 0.24f),
    Triple("Pudar awan", FrameShape.CLOUD, 0.24f),
    Triple("Pudar organik", FrameShape.BLOB, 0.26f),
)

/** Pilihan lebar tepi pudar untuk bingkai terpilih. */
internal val FEATHER_LEVELS = listOf("Tegas" to 0f, "Sedikit" to 0.1f, "Sedang" to 0.22f, "Banyak" to 0.36f)

/** Kertas di balik pratinjau bingkai, supaya tepi pudarnya terlihat menyatu. */
private val PREVIEW_PAPER = Color(0xFFFBF8F2)

/** Pratinjau bentuk bingkai berisi foto contoh. */
@Composable
internal fun FramePreview(shape: FrameShape, feather: Float, modifier: Modifier) {
    val paint = remember { android.graphics.Paint() }
    Canvas(modifier) {
        val a = Frames.aspect(shape)
        val pad = 5.dp.toPx()
        val bw = size.width - pad * 2f
        val bh = size.height - pad * 2f
        var w = bw
        var h = w * a
        if (h > bh) {
            h = bh
            w = h / a
        }
        val item = FrameItem((size.width - w) / 2f, (size.height - h) / 2f, w, h, shape, feather = feather)
        drawIntoCanvas { Frames.drawWith(it.nativeCanvas, item, Frames.sampleImage(), paint) }
    }
}

@Composable
internal fun FrameTile(label: String, shape: FrameShape, feather: Float, selected: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(width = 78.dp, height = 66.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(PREVIEW_PAPER)
                .then(
                    if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                    else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                ),
        ) {
            FramePreview(shape, feather, Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 2, textAlign = TextAlign.Center)
    }
}

/** Pemilih bingkai: bingkai bertepi pudar di atas, lalu semua bentuk. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FramePickerDialog(onDismiss: () -> Unit, onCustom: (FloatArray, Boolean) -> Unit, onPick: (FrameShape, Float) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bingkai foto") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(
                    "Seret gambar ke dalam bingkai, atau pilih bingkainya lalu ketuk “Isi gambar”.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                MyShapesSection(asFrame = true, onUse = onCustom)
                Spacer(Modifier.height(12.dp))
                Text("Tepi pudar · menyatu dengan latar", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FEATHER_PRESETS.forEach { (label, shape, f) -> FrameTile(label, shape, f) { onPick(shape, f) } }
                }
                Spacer(Modifier.height(14.dp))
                Text("Bentuk", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FrameShape.entries.filter { it != FrameShape.CUSTOM }.forEach { s -> FrameTile(s.label, s, 0f) { onPick(s, 0f) } }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

/** Ganti bentuk bingkai terpilih. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FrameShapeDialog(current: FrameShape, feather: Float, onDismiss: () -> Unit, onPick: (FrameShape) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bentuk bingkai") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FrameShape.entries.filter { it != FrameShape.CUSTOM }.forEach { s ->
                        FrameTile(s.label, s, if (s.decorated) 0f else feather, selected = s == current) { onPick(s) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
    )
}

/** Lebar tepi pudar yang terdekat dengan [f], untuk menandai pilihan yang sedang dipakai. */
internal fun featherLevelOf(f: Float): Int = FEATHER_LEVELS.indices.minByOrNull { kotlin.math.abs(FEATHER_LEVELS[it].second - f) } ?: 0
