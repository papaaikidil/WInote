package id.hananote.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.hananote.data.ShapeGeom
import id.hananote.data.ShapePath
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Bentuk yang digambar sendiri. Satu bentuk disimpan sebagai deretan angka: yang pertama perbandingan tinggi : lebar,
 * sisanya titik tepi (x, y berpasangan, 0..1 dari kotak bentuk). Tepinya sudah dirapikan dari goresan jari.
 */
internal object CustomShapes {
    private const val MAX_SAVED = 40

    /** Rapikan goresan [raw] (piksel layar) jadi bentuk tertutup; null bila terlalu kecil atau hanya garis. */
    fun fromStroke(raw: List<Offset>): FloatArray? {
        if (raw.size < 8) return null
        // Buang titik yang nyaris sama.
        val pts = ArrayList<Offset>()
        for (p in raw) if (pts.isEmpty() || hypot(p.x - pts.last().x, p.y - pts.last().y) >= 2f) pts.add(p)
        if (pts.size < 4) return null
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        for (p in pts) { l = min(l, p.x); t = min(t, p.y); r = max(r, p.x); b = max(b, p.y) }
        val bw = r - l
        val bh = b - t
        val big = max(bw, bh)
        if (big < 40f || min(bw, bh) < big * 0.06f) return null
        // Kurangi titik: tepi tetap mengikuti gambar, tanpa goyangan kecil jari.
        var simple = rdp(pts, big * 0.008f)
        if (simple.size < 3) return null
        // Satu putaran pemotongan sudut supaya lengkungan tidak bergerigi (sudut tajam tetap terasa).
        simple = chaikin(simple)
        if (simple.size > 600) simple = simple.filterIndexed { i, _ -> i % 2 == 0 }
        val out = FloatArray(1 + simple.size * 2)
        out[0] = (bh / bw).coerceIn(0.05f, 20f)
        for ((i, p) in simple.withIndex()) {
            out[1 + i * 2] = ((p.x - l) / bw).coerceIn(0f, 1f)
            out[2 + i * 2] = ((p.y - t) / bh).coerceIn(0f, 1f)
        }
        return out
    }

    private fun rdp(p: List<Offset>, eps: Float): List<Offset> {
        if (p.size < 3) return p
        val keep = BooleanArray(p.size)
        keep[0] = true; keep[p.size - 1] = true
        val stack = ArrayDeque<IntArray>()
        stack.add(intArrayOf(0, p.size - 1))
        while (stack.isNotEmpty()) {
            val (a, z) = stack.removeLast()
            var far = -1
            var dmax = eps
            for (i in a + 1 until z) {
                val d = distToSegment(p[i], p[a], p[z])
                if (d > dmax) { dmax = d; far = i }
            }
            if (far >= 0) {
                keep[far] = true
                stack.add(intArrayOf(a, far))
                stack.add(intArrayOf(far, z))
            }
        }
        return p.filterIndexed { i, _ -> keep[i] }
    }

    private fun distToSegment(p: Offset, a: Offset, b: Offset): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len2 = dx * dx + dy * dy
        if (len2 < 1e-6f) return hypot(p.x - a.x, p.y - a.y)
        val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / len2).coerceIn(0f, 1f)
        return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
    }

    private fun chaikin(p: List<Offset>): List<Offset> {
        val n = p.size
        val out = ArrayList<Offset>(n * 2)
        for (i in 0 until n) {
            val a = p[i]
            val b = p[(i + 1) % n]
            out.add(Offset(a.x * 0.75f + b.x * 0.25f, a.y * 0.75f + b.y * 0.25f))
            out.add(Offset(a.x * 0.25f + b.x * 0.75f, a.y * 0.25f + b.y * 0.75f))
        }
        return out
    }

    /** Titik tepi saja (tanpa perbandingan tinggi : lebar di depan). */
    fun points(data: FloatArray): FloatArray = data.copyOfRange(1, data.size)

    fun aspect(data: FloatArray): Float = data[0].coerceIn(0.2f, 5f)

    /** Bentuk berwarna biasa (bisa diisi dan diberi garis) dari titik tepi [pts]. */
    fun geom(pts: FloatArray): ShapeGeom {
        val n = pts.size / 2
        val ops = ByteArray(n + 1) { if (it == 0) ShapePath.M else if (it == n) ShapePath.Z else ShapePath.L }
        return ShapeGeom("", "", listOf(ShapePath(ops, pts.copyOf(n * 2))))
    }

    // ---------------- pustaka bentuk saya ----------------

    private fun prefs(c: Context) = c.getSharedPreferences("bentuk_saya", Context.MODE_PRIVATE)

    fun list(c: Context): List<FloatArray> {
        val raw = prefs(c).getString("daftar", "") ?: ""
        if (raw.isEmpty()) return emptyList()
        return raw.split('|').mapNotNull { s ->
            runCatching { s.split(',').map { it.toFloat() }.toFloatArray() }.getOrNull()?.takeIf { it.size >= 7 && it.all { v -> v.isFinite() } }
        }
    }

    private fun save(c: Context, all: List<FloatArray>) {
        val s = all.joinToString("|") { a -> a.joinToString(",") { v -> "%.4f".format(java.util.Locale.US, v) } }
        prefs(c).edit().putString("daftar", s).apply()
    }

    fun add(c: Context, data: FloatArray) {
        save(c, (listOf(data) + list(c)).take(MAX_SAVED))
    }

    fun remove(c: Context, index: Int) {
        val all = list(c).toMutableList()
        if (index in all.indices) { all.removeAt(index); save(c, all) }
    }
}

/** Gambar kecil sebuah bentuk buatan sendiri. */
@Composable
internal fun CustomShapeThumb(data: FloatArray, modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val a = CustomShapes.aspect(data)
        val pad = 6.dp.toPx()
        val bw = size.width - pad * 2f
        val bh = size.height - pad * 2f
        var w = bw
        var h = w * a
        if (h > bh) { h = bh; w = h / a }
        val ox = (size.width - w) / 2f
        val oy = (size.height - h) / 2f
        val path = Path()
        var i = 1
        while (i + 1 < data.size) {
            val x = ox + data[i] * w
            val y = oy + data[i + 1] * h
            if (i == 1) path.moveTo(x, y) else path.lineTo(x, y)
            i += 2
        }
        path.close()
        drawPath(path, line.copy(alpha = 0.35f))
        drawPath(path, line, style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round))
    }
}

/**
 * Kanvas untuk menggambar bentuk sendiri dengan jari: gambar garis tepinya (tak perlu menyambung, ujungnya ditutup
 * otomatis), lalu pakai sebagai bentuk berwarna atau sebagai bingkai foto. [onUse] menerima bentuk rapi dan apakah
 * dipakai sebagai bingkai.
 */
@Composable
internal fun DrawShapeDialog(onDismiss: () -> Unit, onUse: (FloatArray, Boolean) -> Unit) {
    val pts = remember { mutableStateListOf<Offset>() }
    var done by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val accent = MaterialTheme.colorScheme.primary
    val paper = MaterialTheme.colorScheme.surfaceContainerHighest

    fun use(frame: Boolean) {
        val shape = CustomShapes.fromStroke(pts.toList())
        if (shape == null) {
            error = "Gambarnya belum cukup. Gambar garis tepi bentuk yang lebih besar, lalu coba lagi."
        } else {
            onUse(shape, frame)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gambar bentuk sendiri") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "Gambar garis tepi bentuknya dengan jari atau pena, satu goresan saja. Ujungnya ditutup otomatis. " +
                        "Gambar lagi untuk mengulang.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(14.dp)).background(paper)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { o -> pts.clear(); pts.add(o); done = false; error = null },
                                onDragEnd = { done = true },
                                onDragCancel = { done = true },
                            ) { change, _ ->
                                change.consume()
                                pts.add(change.position)
                            }
                        },
                ) {
                    Canvas(Modifier.fillMaxWidth().height(280.dp)) {
                        if (pts.size >= 2) {
                            val path = Path()
                            path.moveTo(pts[0].x, pts[0].y)
                            for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
                            if (done) {
                                path.close()
                                drawPath(path, accent.copy(alpha = 0.28f))
                            }
                            drawPath(path, accent, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                    if (pts.isEmpty()) {
                        Text(
                            "Gambar di sini",
                            Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { use(false) }, enabled = pts.size > 7) { Text("Isi warna") }
                    Button(onClick = { use(true) }, enabled = pts.size > 7) { Text("Jadi bingkai") }
                    TextButton(onClick = { pts.clear(); done = false; error = null }) { Text("Ulangi") }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

/**
 * Bagian pemilih bentuk atau bingkai: tombol menggambar bentuk sendiri dan daftar bentuk yang sudah disimpan.
 * Mengetuk bentuk tersimpan memakainya sebagai [asFrame] (bingkai atau bentuk berwarna); tahan lama untuk menghapus.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun MyShapesSection(asFrame: Boolean, onUse: (FloatArray, Boolean) -> Unit) {
    val ctx = LocalContext.current
    var saved by remember { mutableStateOf(CustomShapes.list(ctx)) }
    var drawing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(-1) }

    OutlinedButton(onClick = { drawing = true }, modifier = Modifier.fillMaxWidth()) {
        Text("Gambar bentuk sendiri")
    }
    if (saved.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        Text("Bentuk saya · tahan lama untuk menghapus", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            saved.forEachIndexed { i, d ->
                Box(
                    Modifier.size(62.dp).clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFBF8F2))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                        .combinedClickable(onClick = { onUse(d, asFrame) }, onLongClick = { deleting = i }),
                ) { CustomShapeThumb(d, Modifier.size(62.dp)) }
            }
        }
    }
    if (drawing) {
        DrawShapeDialog(onDismiss = { drawing = false }) { shape, frame ->
            CustomShapes.add(ctx, shape)
            saved = CustomShapes.list(ctx)
            drawing = false
            onUse(shape, frame)
        }
    }
    if (deleting >= 0) {
        AlertDialog(
            onDismissRequest = { deleting = -1 },
            title = { Text("Hapus bentuk ini?") },
            text = { Text("Bentuk ini dihapus dari daftar “Bentuk saya”. Yang sudah dipakai di halaman tidak berubah.") },
            confirmButton = {
                TextButton(onClick = {
                    CustomShapes.remove(ctx, deleting)
                    saved = CustomShapes.list(ctx)
                    deleting = -1
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { deleting = -1 }) { Text("Batal") } },
        )
    }
}
