package id.hananote.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import id.hananote.data.MindMaps
import id.hananote.data.MindNode
import kotlin.math.roundToInt

private val ROW = 56.dp

/**
 * Mode "Atur Urutan": daftar bertingkat semua cabang. Urutan diubah dengan menggeser pegangan atau mengetik
 * nomor; yang berubah hanya nomor urut presentasi, bukan posisi atau hubungan cabang.
 */
@Composable
fun MindOrderDialog(start: List<MindNode>, onCancel: () -> Unit, onDone: (List<MindNode>) -> Unit) {
    var nodes by remember { mutableStateOf(start) }
    val history = remember { mutableStateListOf<List<MindNode>>() }
    var dragId by remember { mutableIntStateOf(-1) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    var editing by remember { mutableIntStateOf(-1) }
    var viewport by remember { mutableIntStateOf(0) }
    val scroll: ScrollState = rememberScrollState()
    val rowPx = with(LocalDensity.current) { ROW.toPx() }

    fun rows(): List<Pair<MindNode, Int>> {
        val out = ArrayList<Pair<MindNode, Int>>()
        fun walk(id: Int, depth: Int) {
            for (n in MindMaps.ordered(nodes, id)) {
                out.add(n to depth)
                walk(n.id, depth + 1)
            }
        }
        MindMaps.root(nodes)?.let { walk(it.id, 0) }
        return out
    }

    fun change(next: List<MindNode>) {
        history.add(nodes)
        nodes = next
    }

    /** Tukar dengan saudaranya begitu geseran melewati separuh tinggi kelompok saudara itu. */
    fun settle() {
        val n = nodes.firstOrNull { it.id == dragId } ?: return
        repeat(50) {
            val sibs = MindMaps.ordered(nodes, n.parent).map { it.id }.toMutableList()
            val i = sibs.indexOf(n.id)
            val step = if (dragDy > 0f) 1 else -1
            val other = sibs.getOrNull(i + step) ?: return
            val h = MindMaps.subtree(nodes, other).size * rowPx
            if (kotlin.math.abs(dragDy) <= h / 2f) return
            sibs[i] = other
            sibs[i + step] = n.id
            nodes = MindMaps.setOrder(nodes, sibs)
            dragDy -= step * h
        }
    }

    if (editing >= 0) {
        val n = nodes.firstOrNull { it.id == editing }
        if (n != null) {
            val sibs = MindMaps.ordered(nodes, n.parent).map { it.id }
            var value by remember(editing) { mutableStateOf("") }
            val target = value.toIntOrNull()
            fun apply() {
                if (target != null) {
                    val list = sibs.toMutableList()
                    list.remove(n.id)
                    list.add((target - 1).coerceIn(0, list.size), n.id)
                    if (list != sibs) change(MindMaps.setOrder(nodes, list))
                }
                editing = -1
            }
            AlertDialog(
                onDismissRequest = { editing = -1 },
                title = { Text("Nomor baru") },
                text = {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { v -> value = v.filter { it.isDigit() }.take(3) },
                        label = { Text("1 sampai ${sibs.size}") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                },
                confirmButton = { TextButton(enabled = target != null, onClick = { apply() }) { Text("Pindahkan") } },
                dismissButton = { TextButton(onClick = { editing = -1 }) { Text("Batal") } },
            )
        }
    }

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).widthIn(max = 560.dp).fillMaxHeight(0.86f),
            shape = RoundedCornerShape(24.dp),
            // Pekat: isi halaman di belakangnya tidak boleh tembus.
            color = MaterialTheme.colorScheme.surface.copy(alpha = 1f),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Atur Urutan", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Geser ≡ atau ketuk nomor. Letak cabang di mind map tidak berubah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val list = rows()
                val labels = MindMaps.labels(nodes)
                val moving = if (dragId >= 0) MindMaps.subtree(nodes, dragId) else emptySet()
                Column(Modifier.weight(1f).onSizeChanged { viewport = it.height }.verticalScroll(scroll)) {
                    list.forEach { (n, depth) ->
                        key(n.id) {
                            val lifted = n.id in moving
                            Row(
                                Modifier
                                    .zIndex(if (lifted) 1f else 0f)
                                    .offset { IntOffset(0, if (lifted) dragDy.roundToInt() else 0) }
                                    .fillMaxWidth()
                                    .height(ROW)
                                    .padding(start = (depth.coerceAtMost(4) * 22).dp, top = 3.dp, bottom = 3.dp)
                                    .background(
                                        if (lifted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(14.dp),
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val label = labels[n.id] ?: ""
                                Box(
                                    Modifier
                                        .padding(start = 6.dp)
                                        .size(width = 52.dp, height = 44.dp)
                                        .semantics { contentDescription = "Nomor $label" }
                                        .clickable { editing = n.id },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        Modifier.background(Color(n.color), RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 4.dp),
                                    ) {
                                        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    n.text.ifBlank { "(belum diisi)" },
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Box(
                                    Modifier
                                        .size(52.dp)
                                        .semantics { contentDescription = "Geser $label" }
                                        .pointerInput(n.id) {
                                            var before = nodes
                                            fun end() {
                                                if (nodes !== before) history.add(before)
                                                dragId = -1
                                                dragDy = 0f
                                            }
                                            detectDragGestures(
                                                onDragStart = {
                                                    before = nodes
                                                    dragId = n.id
                                                    dragDy = 0f
                                                },
                                                onDragEnd = { end() },
                                                onDragCancel = { end() },
                                            ) { change, amount ->
                                                change.consume()
                                                dragDy += amount.y
                                                settle()
                                                // Gulir sendiri bila baris yang digeser sampai di tepi daftar.
                                                val top = rows().indexOfFirst { it.first.id == n.id } * rowPx + dragDy - scroll.value
                                                val push = when {
                                                    amount.y < 0f && top < rowPx * 0.5f -> -rowPx * 0.25f
                                                    amount.y > 0f && top > viewport - rowPx * 1.5f -> rowPx * 0.25f
                                                    else -> 0f
                                                }
                                                if (push != 0f) {
                                                    dragDy += scroll.dispatchRawDelta(push)
                                                    settle()
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Filled.DragHandle, contentDescription = null)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    TextButton(enabled = history.isNotEmpty(), onClick = { nodes = history.removeAt(history.lastIndex) }) { Text("Urungkan") }
                    TextButton(enabled = nodes.any { it.order > 0 }, onClick = { change(MindMaps.resetOrder(nodes)) }) {
                        Text("Kembalikan urutan awal")
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text("Batal") }
                    Button(onClick = { onDone(nodes) }) { Text("Selesai") }
                }
            }
        }
    }
}
