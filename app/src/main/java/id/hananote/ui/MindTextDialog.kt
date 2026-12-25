package id.hananote.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.hananote.data.FontRegistry
import id.hananote.data.MindNode

/** Pilihan font untuk tulisan mind map dan kartu; id kosong = bawaan. Font dari berkas bisa ditambahkan. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MindFontPicker(c: EditorController, selected: String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val fonts by c.fonts.collectAsState()
    val add = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) c.importFont(context, uri) { entry -> if (entry != null) onPick(entry.id) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onClick = { onPick("") }) { Text(if (selected.isEmpty()) "✓ Bawaan" else "Bawaan") }
        (FontRegistry.builtIn + fonts.filter { it.imported }).forEach { f -> FontChip(f, selected == f.id) { onPick(f.id) } }
        AddFontChip { add.launch(arrayOf("*/*")) }
    }
}

/** Warna dan font tulisan sebuah ide di mind map. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MindTextDialog(c: EditorController, node: MindNode) {
    var ink by remember(node.id) { mutableStateOf(node.ink) }
    var font by remember(node.id) { mutableStateOf(node.font) }
    var all by remember(node.id) { mutableStateOf(false) }
    var palette by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = { c.mapTextEdit = null },
        containerColor = scheme.surface.copy(alpha = 1f),
        title = { Text("Teks ide") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text("Warna teks", style = MaterialTheme.typography.titleSmall, color = scheme.primary)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val presets = listOf(0, 0xFFFFFFFF, 0xFF1F232B, 0xFFD32F2F, 0xFFE65100, 0xFFFFD54F, 0xFF2E7D32, 0xFF1565C0, 0xFF7B1FA2).map { it.toInt() }
                    (if (ink != 0 && ink !in presets) presets + ink else presets).forEach { col ->
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (col == 0) scheme.surfaceVariant else Color(col))
                                .border(if (ink == col) 3.dp else 1.dp, if (ink == col) scheme.primary else scheme.outlineVariant, CircleShape)
                                .clickable { ink = col }
                                .semantics { contentDescription = if (col == 0) "Warna ide otomatis" else "Warna ide" },
                            contentAlignment = Alignment.Center,
                        ) { if (col == 0) Text("A", style = MaterialTheme.typography.titleMedium) }
                    }
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                            .border(1.dp, scheme.outline, CircleShape)
                            .clickable { palette = true }
                            .semantics { contentDescription = "Palet warna ide" },
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text("Font", style = MaterialTheme.typography.titleSmall, color = scheme.primary)
                Spacer(Modifier.height(6.dp))
                MindFontPicker(c, font) { font = it }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Terapkan ke semua ide", Modifier.weight(1f))
                    Switch(checked = all, onCheckedChange = { all = it })
                }
            }
        },
        confirmButton = { TextButton(onClick = { c.setMapText(ink, font, all); c.mapTextEdit = null }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = { c.mapTextEdit = null }) { Text("Batal") } },
    )
    if (palette) {
        ColorPickerDialog(if (ink != 0) ink else 0xFF1565C0.toInt(), onDismiss = { palette = false }, title = "Warna teks ide") { col ->
            palette = false
            ink = col
        }
    }
}
