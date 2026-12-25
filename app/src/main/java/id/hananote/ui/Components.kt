package id.hananote.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.translate
import id.hananote.data.ShapeKind
import id.hananote.data.TapeItem
import id.hananote.data.TapeShape
import id.hananote.ink.Tapes
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.hananote.data.PaperTemplate
import id.hananote.data.Tool
import id.hananote.ink.InkRenderer
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// ---------------- sampul buku ----------------

@Composable
fun BookCover(
    title: String,
    subtitle: String,
    color: Int,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    /** Gambar sampul pilihan pengguna; null untuk sampul warna. */
    image: ImageBitmap? = null,
    /** Tampilkan label judul di sampul (di rak, judul ada di bawah sampul). */
    label: Boolean = true,
    /** Gambar sampulnya ada tetapi belum selesai dibuka: tampil bening, bukan sampul warna. */
    pending: Boolean = false,
) {
    val lq = id.hananote.ui.theme.LocalGlass.current.liquid
    val shape = if (lq) RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp)
        else RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp)
    Box(
        modifier
            .aspectRatio(0.78f)
            .shadow(if (selected) 14.dp else if (lq) 9.dp else 5.dp, shape, ambientColor = if (lq) Color(0xFF14321A) else Color.Black, spotColor = if (lq) Color(0xFF14321A) else Color.Black)
            .clip(shape)
            .background(if (pending && image == null) Color.White.copy(alpha = 0.28f) else Color(color))
    ) {
        if (pending && image == null) {
            // Menunggu gambar.
        } else if (image != null) {
            Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        } else {
            // Sampul warna: cahaya lembut dari atas supaya tidak datar.
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color.Black.copy(alpha = 0.12f)))
                )
            )
            // Tali karet
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
                    .fillMaxHeight()
                    .width(5.dp)
                    .background(Color.Black.copy(alpha = 0.22f))
            )
        }
        // Punggung buku: bayangan lembut di tepi kiri.
        Box(
            Modifier.fillMaxHeight().width(16.dp).background(
                Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.06f), Color.Transparent))
            )
        )
        Box(Modifier.fillMaxHeight().padding(start = 12.dp).width(1.5.dp).background(Color.White.copy(alpha = 0.18f)))
        // Liquid Glass: sampul mengilap seperti dilapis kaca (kilau di atas, tepi terang).
        if (lq) {
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.34f), 0.42f to Color.White.copy(alpha = 0.06f),
                        0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.10f),
                    )
                )
            )
            Box(Modifier.matchParentSize().border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.08f))), shape))
        }
        if (label) {
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(start = 24.dp, end = 28.dp, top = 24.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFFFFBF7))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
                    color = Color(0xFF26262C),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B6B75), maxLines = 1)
            }
        }
    }
}

// ---------------- baki alat tulis ----------------

@Composable
fun ToolGlyph(tool: Tool, ink: Color, selected: Boolean, modifier: Modifier = Modifier) {
    val lift by animateFloatAsState(if (selected) 0f else 10f, label = "lift")
    Canvas(modifier.size(width = 30.dp, height = 46.dp).clipToBounds()) {
        translate(top = lift.dp.toPx()) { drawTool(tool, ink) }
    }
}

private fun DrawScope.drawTool(tool: Tool, ink: Color) {
    val h = size.height
    val cx = size.width / 2f
    fun d(v: Float) = v.dp.toPx()
    when (tool) {
        Tool.PEN -> {
            val bw = d(11f)
            drawRoundRect(Color(0xFF34373F), Offset(cx - bw / 2, d(17f)), Size(bw, h), CornerRadius(d(3f)))
            drawRect(ink, Offset(cx - bw / 2, d(22f)), Size(bw, d(4f)))
            drawPath(Path().apply {
                moveTo(cx - bw / 2, d(17f)); lineTo(cx + bw / 2, d(17f)); lineTo(cx + d(1.6f), d(6f)); lineTo(cx - d(1.6f), d(6f)); close()
            }, Color(0xFFCFD1D8))
            drawPath(Path().apply {
                moveTo(cx - d(1.6f), d(6f)); lineTo(cx + d(1.6f), d(6f)); lineTo(cx, d(1.5f)); close()
            }, ink)
        }
        Tool.PENCIL -> {
            val bw = d(11f)
            drawRect(Color(0xFFF2B93B), Offset(cx - bw / 2, d(17f)), Size(bw, h))
            drawRect(Color(0xFFD99A1E), Offset(cx - d(1f), d(17f)), Size(d(2f), h))
            drawPath(Path().apply {
                moveTo(cx - bw / 2, d(17f)); lineTo(cx + bw / 2, d(17f)); lineTo(cx + d(1.8f), d(6f)); lineTo(cx - d(1.8f), d(6f)); close()
            }, Color(0xFFF3D9B1))
            drawPath(Path().apply {
                moveTo(cx - d(1.8f), d(6f)); lineTo(cx + d(1.8f), d(6f)); lineTo(cx, d(1.5f)); close()
            }, ink)
        }
        Tool.BRUSH -> {
            drawRoundRect(Color(0xFF9A6B45), Offset(cx - d(3.5f), d(22f)), Size(d(7f), h), CornerRadius(d(3f)))
            drawRect(Color(0xFFC4C7CE), Offset(cx - d(4.5f), d(15f)), Size(d(9f), d(8f)))
            drawPath(Path().apply {
                moveTo(cx - d(4.5f), d(15f))
                lineTo(cx - d(4.8f), d(9f))
                lineTo(cx - d(2.2f), d(4f))
                lineTo(cx, d(1.5f))
                lineTo(cx + d(2.2f), d(4f))
                lineTo(cx + d(4.8f), d(9f))
                lineTo(cx + d(4.5f), d(15f))
                close()
            }, ink)
        }
        Tool.MARKER -> {
            val bw = d(15f)
            drawRoundRect(Color(0xFF2E3138), Offset(cx - bw / 2, d(19f)), Size(bw, h), CornerRadius(d(4f)))
            drawRect(ink, Offset(cx - bw / 2, d(24f)), Size(bw, d(6f)))
            drawPath(Path().apply {
                moveTo(cx - d(3.5f), d(19f)); lineTo(cx + d(3.5f), d(19f)); lineTo(cx + d(3.5f), d(4f)); lineTo(cx - d(3.5f), d(7f)); close()
            }, ink)
        }
        Tool.HIGHLIGHTER -> {
            val bw = d(17f)
            drawRoundRect(ink, Offset(cx - bw / 2, d(19f)), Size(bw, h), CornerRadius(d(4f)))
            drawRect(Color.White.copy(alpha = 0.28f), Offset(cx - bw / 2 + d(3f), d(21f)), Size(d(3f), h))
            drawPath(Path().apply {
                moveTo(cx - d(6f), d(19f)); lineTo(cx + d(6f), d(19f)); lineTo(cx + d(4.5f), d(6f)); lineTo(cx - d(4.5f), d(9f)); close()
            }, ink.copy(alpha = 0.85f))
        }
        Tool.ERASER -> {
            val bw = d(18f)
            drawRoundRect(Color(0xFFF4A9B8), Offset(cx - bw / 2, d(8f)), Size(bw, h), CornerRadius(d(4f)))
            drawRect(Color(0xFF5A6CC9), Offset(cx - bw / 2, d(24f)), Size(bw, h))
        }
        Tool.WATERCOLOR -> {
            // Bercak cat di belakang, lalu kuas bulat bergagang biru.
            drawCircle(ink.copy(alpha = 0.28f), radius = d(6f), center = Offset(cx + d(7f), d(33f)))
            drawCircle(ink.copy(alpha = 0.22f), radius = d(4f), center = Offset(cx - d(8f), d(38f)))
            drawRoundRect(Color(0xFF3F6B8C), Offset(cx - d(3f), d(23f)), Size(d(6f), h), CornerRadius(d(3f)))
            drawRect(Color(0xFFC4C7CE), Offset(cx - d(4f), d(16f)), Size(d(8f), d(8f)))
            drawPath(Path().apply {
                moveTo(cx - d(4f), d(16f))
                cubicTo(cx - d(6.5f), d(10f), cx - d(2f), d(4f), cx, d(1.5f))
                cubicTo(cx + d(2f), d(4f), cx + d(6.5f), d(10f), cx + d(4f), d(16f))
                close()
            }, ink.copy(alpha = 0.85f))
        }
        Tool.QALAM -> {
            // Qalam bambu: batang cokelat muda, ujung dipotong miring dengan tinta di ujungnya.
            val bw = d(8f)
            drawRoundRect(Color(0xFFC9A46A), Offset(cx - bw / 2, d(14f)), Size(bw, h), CornerRadius(d(2.5f)))
            drawRect(Color(0xFFA9844C), Offset(cx - d(1f), d(18f)), Size(d(1.6f), h))
            drawRect(Color(0xFF8C6A3A), Offset(cx - bw / 2, d(30f)), Size(bw, d(1.6f)))
            drawPath(Path().apply {
                moveTo(cx - bw / 2, d(14f)); lineTo(cx + bw / 2, d(14f)); lineTo(cx + bw / 2, d(7f)); lineTo(cx - bw / 2, d(2f)); close()
            }, Color(0xFFE2C898))
            drawPath(Path().apply {
                moveTo(cx - bw / 2, d(2f)); lineTo(cx + bw / 2, d(7f)); lineTo(cx + bw / 2, d(9.5f)); lineTo(cx - bw / 2, d(4.5f)); close()
            }, ink)
        }
        Tool.BUBBLE -> {
            // Pena gelembung: badan bulat putih bergaris luar, ujungnya bergaris luar tebal.
            val bw = d(9f)
            drawRoundRect(ink, Offset(cx - bw / 2, d(13f)), Size(bw, h), CornerRadius(d(4f)))
            drawRoundRect(Color.White, Offset(cx - bw / 2 + d(1.8f), d(15f)), Size(bw - d(3.6f), h), CornerRadius(d(2.4f)))
            drawCircle(ink, radius = d(5.5f), center = Offset(cx, d(7.5f)))
            drawCircle(Color.White, radius = d(3.1f), center = Offset(cx, d(7.5f)))
        }
        Tool.LINE -> Unit // bentuk punya ikon sendiri (ShapeGlyph)
        Tool.TAPE -> Unit // selotip punya ikon sendiri (TapeGlyph)
    }
}

/** Penggaris segitiga untuk alat Bentuk. */
@Composable
fun ShapeGlyph(ink: Color, selected: Boolean, modifier: Modifier = Modifier) {
    val lift by animateFloatAsState(if (selected) 0f else 10f, label = "lift")
    Canvas(modifier.size(width = 30.dp, height = 46.dp).clipToBounds()) {
        translate(top = lift.dp.toPx()) {
            val cx = size.width / 2f
            fun d(v: Float) = v.dp.toPx()
            drawPath(Path().apply {
                moveTo(cx - d(11f), d(48f)); lineTo(cx - d(11f), d(6f)); lineTo(cx + d(12f), d(48f)); close()
            }, Color(0xFF9CC3E0))
            drawPath(Path().apply {
                moveTo(cx - d(6.5f), d(40f)); lineTo(cx - d(6.5f), d(22f)); lineTo(cx + d(3.5f), d(40f)); close()
            }, Color.White.copy(alpha = 0.75f))
            drawCircle(ink, radius = d(3.4f), center = Offset(cx + d(6f), d(15f)))
        }
    }
}

/** Gulungan selotip dengan pita yang ditarik keluar, untuk alat Selotip. */
@Composable
fun TapeGlyph(ink: Color, selected: Boolean, modifier: Modifier = Modifier) {
    val lift by animateFloatAsState(if (selected) 0f else 10f, label = "lift")
    Canvas(modifier.size(width = 30.dp, height = 46.dp).clipToBounds()) {
        translate(top = lift.dp.toPx()) {
            val cx = size.width / 2f
            fun d(v: Float) = v.dp.toPx()
            // Pita yang ditarik ke atas, ujungnya bergerigi seperti disobek.
            drawPath(Path().apply {
                moveTo(cx - d(5f), d(40f))
                lineTo(cx - d(5f), d(10f))
                lineTo(cx - d(3f), d(7.5f)); lineTo(cx - d(1f), d(10f)); lineTo(cx + d(1f), d(7.5f))
                lineTo(cx + d(3f), d(10f)); lineTo(cx + d(5f), d(7.5f))
                lineTo(cx + d(5f), d(40f))
                close()
            }, ink)
            drawRect(Color.White.copy(alpha = 0.3f), Offset(cx - d(3.5f), d(12f)), Size(d(2f), d(26f)))
            // Gulungan di bawah.
            drawCircle(Color(0xFFB9BDC6), radius = d(10f), center = Offset(cx, d(44f)))
            drawCircle(ink.copy(alpha = 0.85f), radius = d(8.5f), center = Offset(cx, d(44f)))
            drawCircle(Color(0xFFF2F2F4), radius = d(4f), center = Offset(cx, d(44f)))
        }
    }
}

/** Ikon kecil bentuk selotip (diisi penuh, kecuali pita lurus dan bebas). */
@Composable
fun TapeShapeIcon(kind: TapeShape, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val p = 2.5.dp.toPx()
        when (kind) {
            TapeShape.STRAIGHT -> drawRect(color, Offset(p, h / 2f - 3.dp.toPx()), Size(w - 2 * p, 6.dp.toPx()))
            TapeShape.FREE -> drawPath(Path().apply {
                moveTo(p, h * 0.65f)
                cubicTo(w * 0.3f, h * 0.15f, w * 0.55f, h * 0.95f, w - p, h * 0.35f)
            }, color, style = DrawStroke(width = 5.dp.toPx(), cap = StrokeCap.Round))
            else -> {
                val ap = android.graphics.Path()
                Tapes.outline(TapeItem(p, p, w - 2 * p, h - 2 * p, kind, 0), ap)
                drawPath(ap.asComposePath(), color)
            }
        }
    }
}

/** Panah penunjuk untuk alat Pilih. */
@Composable
fun SelectGlyph(ink: Color, selected: Boolean, modifier: Modifier = Modifier) {
    val lift by animateFloatAsState(if (selected) 0f else 10f, label = "lift")
    Canvas(modifier.size(width = 30.dp, height = 46.dp).clipToBounds()) {
        translate(top = lift.dp.toPx()) {
            val cx = size.width / 2f
            fun d(v: Float) = v.dp.toPx()
            drawPath(Path().apply {
                moveTo(cx - d(6f), d(6f))
                lineTo(cx - d(6f), d(31f))
                lineTo(cx - d(0.5f), d(25.5f))
                lineTo(cx + d(3.5f), d(34f))
                lineTo(cx + d(7f), d(32.5f))
                lineTo(cx + d(3f), d(24f))
                lineTo(cx + d(10f), d(24f))
                close()
            }, ink)
        }
    }
}

/** Ikon kecil jenis bentuk. */
@Composable
fun ShapeKindIcon(kind: ShapeKind, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val sw = 2.dp.toPx()
        val line = DrawStroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        val p = 3.dp.toPx()
        when (kind) {
            ShapeKind.LINE -> drawLine(color, Offset(p, h - p), Offset(w - p, p), strokeWidth = sw, cap = StrokeCap.Round)
            ShapeKind.ARROW -> {
                drawLine(color, Offset(p, h - p), Offset(w - p, p), strokeWidth = sw, cap = StrokeCap.Round)
                drawPath(Path().apply {
                    moveTo(w - p - 7.dp.toPx(), p); lineTo(w - p, p); lineTo(w - p, p + 7.dp.toPx())
                }, color, style = line)
            }
            ShapeKind.RECT -> drawRect(color, Offset(p, p), Size(w - 2 * p, h - 2 * p), style = line)
            ShapeKind.ELLIPSE -> drawOval(color, Offset(p, p), Size(w - 2 * p, h - 2 * p), style = line)
            ShapeKind.TRIANGLE -> drawPath(Path().apply {
                moveTo(w / 2f, p); lineTo(w - p, h - p); lineTo(p, h - p); close()
            }, color, style = line)
            ShapeKind.ROUNDED -> drawRoundRect(
                color, Offset(p, p), Size(w - 2 * p, h - 2 * p),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()), style = line,
            )
            ShapeKind.DIAMOND, ShapeKind.HEXAGON, ShapeKind.STAR, ShapeKind.HEART -> {
                val unit = id.hananote.ink.Tapes.polygon(
                    when (kind) {
                        ShapeKind.DIAMOND -> id.hananote.data.TapeShape.DIAMOND
                        ShapeKind.HEXAGON -> id.hananote.data.TapeShape.HEXAGON
                        ShapeKind.STAR -> id.hananote.data.TapeShape.STAR
                        else -> id.hananote.data.TapeShape.HEART
                    }
                )
                if (unit != null) {
                    drawPath(Path().apply {
                        moveTo(p + unit[0] * (w - 2 * p), p + unit[1] * (h - 2 * p))
                        for (i in 2 until unit.size step 2) lineTo(p + unit[i] * (w - 2 * p), p + unit[i + 1] * (h - 2 * p))
                        close()
                    }, color, style = line)
                }
            }
        }
    }
}

// ---------------- warna ----------------

@Composable
fun ColorDot(color: Color, selected: Boolean, onClick: () -> Unit, size: Dp = 26.dp, description: String = "Warna") {
    val ring = MaterialTheme.colorScheme.onSurface
    val outline = MaterialTheme.colorScheme.outline
    Box(
        Modifier
            .size(size + 14.dp)
            .clip(CircleShape)
            .toolClick(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(size + 10.dp).border(2.dp, ring, CircleShape))
        Box(Modifier.size(size).clip(CircleShape).background(color).border(1.dp, outline.copy(alpha = 0.5f), CircleShape))
    }
}

/** Pilihan "tanpa warna": lingkaran putih dicoret miring. */
@Composable
fun NoFillDot(onClick: () -> Unit, selected: Boolean = false, size: Dp = 24.dp, description: String = "Tanpa warna") {
    val ring = MaterialTheme.colorScheme.onSurface
    val outline = MaterialTheme.colorScheme.outline
    Box(
        Modifier
            .size(size + 14.dp)
            .clip(CircleShape)
            .toolClick(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(size + 10.dp).border(2.dp, ring, CircleShape))
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, outline.copy(alpha = 0.6f), CircleShape)
                .drawBehind {
                    drawLine(
                        Color(0xFFD32F2F),
                        androidx.compose.ui.geometry.Offset(this.size.width * 0.18f, this.size.height * 0.82f),
                        androidx.compose.ui.geometry.Offset(this.size.width * 0.82f, this.size.height * 0.18f),
                        strokeWidth = 2.dp.toPx(),
                    )
                },
        )
    }
}

@Composable
fun CustomColorDot(onClick: () -> Unit, size: Dp = 26.dp) {
    val rainbow = Brush.sweepGradient(
        listOf(Color(0xFFE53935), Color(0xFFFDD835), Color(0xFF43A047), Color(0xFF00ACC1), Color(0xFF3949AB), Color(0xFFD81B60), Color(0xFFE53935))
    )
    Box(
        Modifier
            .size(size + 14.dp)
            .clip(CircleShape)
            .toolClick(onClick = onClick)
            .semantics { contentDescription = "Pilih warna sendiri" },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(size).clip(CircleShape).background(rainbow))
        Box(Modifier.size(size * 0.42f).clip(CircleShape).background(MaterialTheme.colorScheme.surface.copy(alpha = 1f)))
    }
}

@Composable
fun ColorPickerDialog(
    initial: Int,
    onDismiss: () -> Unit,
    title: String = "Warna sendiri",
    note: String? = null,
    adjust: (Int) -> Int = { it },
    onPick: (Int) -> Unit,
) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var h by remember { mutableFloatStateOf(hsv[0]) }
    var s by remember { mutableFloatStateOf(hsv[1]) }
    var v by remember { mutableFloatStateOf(hsv[2]) }
    val c = adjust(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ColorSpectrum(h, s, v, onChange = { nh, ns, nv -> h = nh; s = ns; v = nv })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(width = 64.dp, height = 36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(c))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "#" + Integer.toHexString(c and 0xFFFFFF).padStart(6, '0').uppercase(),
                        style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace,
                    )
                }
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { onPick(c) }) { Text("Pakai warna ini") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

/**
 * Palet warna yang disentuh atau digeser: kotak kepekatan (kiri-kanan) dan kecerahan (atas-bawah), lalu pita warna
 * pelangi di bawahnya.
 */
@Composable
fun ColorSpectrum(h: Float, s: Float, v: Float, onChange: (Float, Float, Float) -> Unit, modifier: Modifier = Modifier) {
    val now by androidx.compose.runtime.rememberUpdatedState(Triple(h, s, v))
    val cb by androidx.compose.runtime.rememberUpdatedState(onChange)
    val hue = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, 1f, 1f)))
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(14.dp))
                .pointerInput(Unit) {
                    fun at(p: Offset) {
                        val ns = (p.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val nv = 1f - (p.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        cb(now.first, ns, nv)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        at(down.position); down.consume()
                        drag(down.id) { ch -> at(ch.position); ch.consume() }
                    }
                }
                .semantics { contentDescription = "Kotak warna: geser kiri-kanan untuk kepekatan, atas-bawah untuk kecerahan" },
        ) {
            drawRect(Brush.horizontalGradient(listOf(Color.White, hue)))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            val p = Offset(s * size.width, (1f - v) * size.height)
            drawCircle(Color.Black.copy(alpha = 0.35f), 13.dp.toPx(), p, style = DrawStroke(1.5.dp.toPx()))
            drawCircle(Color.White, 11.dp.toPx(), p, style = DrawStroke(3.dp.toPx()))
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .pointerInput(Unit) {
                    fun at(p: Offset) { cb((p.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) * 359.9f, now.second, now.third) }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        at(down.position); down.consume()
                        drag(down.id) { ch -> at(ch.position); ch.consume() }
                    }
                }
                .semantics { contentDescription = "Pita warna: sentuh atau geser untuk memilih warna" },
        ) {
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFF00FFFF), Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000))
                )
            )
            val r = size.height / 2f
            if (size.width > r * 2f && r > 4.dp.toPx()) {
                val cx = ((h / 360f) * size.width).coerceIn(r, size.width - r)
                drawCircle(hue, r - 4.dp.toPx(), Offset(cx, r))
                drawCircle(Color.White, r - 3.dp.toPx(), Offset(cx, r), style = DrawStroke(3.dp.toPx()))
            }
        }
    }
}

// ---------------- kertas ----------------

@Composable
fun PaperPreview(template: PaperTemplate, paperColor: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(Color(paperColor))
        val dark = InkRenderer.isDark(paperColor)
        val line = if (dark) Color.White.copy(alpha = 0.25f) else Color(0xFF33415C).copy(alpha = 0.25f)
        val gap = size.width / 9f
        when (template) {
            PaperTemplate.BLANK -> Unit
            PaperTemplate.LINED -> {
                var y = gap * 2f
                while (y < size.height) {
                    drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f); y += gap
                }
                drawLine(Color(0x88D9534F), Offset(gap * 1.4f, 0f), Offset(gap * 1.4f, size.height), strokeWidth = 1f)
            }
            PaperTemplate.GRID -> {
                val g = gap * 0.7f
                var x = g
                while (x < size.width) { drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f); x += g }
                var y = g
                while (y < size.height) { drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f); y += g }
            }
            PaperTemplate.DOTS -> {
                val g = gap * 0.7f
                var y = g
                while (y < size.height) {
                    var x = g
                    while (x < size.width) { drawCircle(line.copy(alpha = 0.6f), radius = 1.3f, center = Offset(x, y)); x += g }
                    y += g
                }
            }
            else -> {
                // Templat siap pakai digambar seperti di halaman A4, diperkecil.
                val nc = drawContext.canvas.nativeCanvas
                val k = size.width / 595f
                nc.save()
                nc.scale(k, size.height / 842f)
                id.hananote.ink.PageTemplates.draw(nc, template, 595f, 842f, dark, hair = 1f / k)
                nc.restore()
            }
        }
    }
}

// ---------------- dialog umum ----------------

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    label: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            LaunchedEffect(Unit) {
                delay(120)
                runCatching { focus.requestFocus() }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.text.trim()) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirm, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

// ---------------- tanggal ----------------

private val indo: Locale = Locale.forLanguageTag("id-ID")

fun formatWhen(ts: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = ts }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    return when {
        sameDay -> "Hari ini, " + SimpleDateFormat("HH.mm", indo).format(ts)
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) -> SimpleDateFormat("d MMM", indo).format(ts)
        else -> SimpleDateFormat("d MMM yyyy", indo).format(ts)
    }
}

fun formatLongDate(ts: Long): String = SimpleDateFormat("EEEE, d MMMM yyyy", indo).format(ts)

/** Warna kontras untuk teks di atas warna tertentu. */
fun Color.onColor(): Color = if (InkRenderer.isDark(toArgb())) Color.White else Color(0xFF1A1C21)
