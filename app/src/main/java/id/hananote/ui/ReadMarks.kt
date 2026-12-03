package id.hananote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.hananote.data.ReadMark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MARK_COLOR_NAMES = listOf("Merah", "Oranye", "Kuning", "Hijau", "Biru", "Ungu")

/**
 * Jendela satu penanda bacaan: keterangan dan warna. Untuk penanda baru: Simpan / Batal. Untuk penanda yang sudah
 * ada (diketuk di halaman atau dari daftar): keterangannya bisa dibaca dan diubah, atau penandanya dihapus.
 */
@Composable
internal fun MarkDialog(c: EditorController, mark: ReadMark) {
    val saved = c.markDraftSaved
    var text by remember(mark.id) { mutableStateOf(mark.text) }
    var color by remember(mark.id) { mutableIntStateOf(mark.color) }
    var asking by remember(mark.id) { mutableStateOf(false) }
    val page = c.markPage(mark)
    val number = if (saved) c.markNumber(mark) else 0
    AlertDialog(
        onDismissRequest = { c.dismissMarkDraft() },
        title = {
            Text(
                when {
                    saved -> "Penanda $number · hal. $page"
                    mark.edge -> "Penanda baru · hal. $page"
                    else -> "Penanda di sini · hal. $page"
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Keterangan (boleh kosong)") },
                    placeholder = { Text("misalnya: Pasal 5, denda keterlambatan") },
                    minLines = 2,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Keterangan penanda" },
                )
                Text("Warna", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReadMark.COLORS.forEachIndexed { k, col ->
                        val on = col == color
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(if (on) 3.dp else 0.dp, if (on) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                                .clickable { color = col }
                                .semantics { contentDescription = "Warna ${MARK_COLOR_NAMES.getOrElse(k) { "" }}" },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (on) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (!saved) {
                    Text(
                        if (mark.edge) {
                            "Penanda menempel di tepi kanan halaman, setinggi bagian yang sedang dibaca. Tahan jari di halaman untuk menaruh penanda tepat di suatu tempat."
                        } else {
                            "Penanda menempel tepat di tempat yang ditahan."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (mark.created > 0L) {
                    Text(
                        "Dibuat ${SimpleDateFormat("d MMM yyyy, HH.mm", Locale("id", "ID")).format(Date(mark.created))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (asking) {
                    Text(
                        "Hapus penanda ini? Tidak bisa diurungkan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { c.saveMark(text, color) }) { Text("Simpan") }
        },
        dismissButton = {
            Row {
                if (saved) {
                    TextButton(onClick = { if (asking) c.deleteMark(mark.id) else asking = true }) {
                        Text(if (asking) "Ya, hapus" else "Hapus", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = { c.dismissMarkDraft() }) { Text(if (saved) "Tutup" else "Batal") }
            }
        },
    )
}

/** Daftar semua penanda catatan ini: ketuk untuk loncat ke sana, ubah, atau hapus satu per satu / semuanya. */
@Composable
internal fun MarksDialog(c: EditorController) {
    var askAll by remember { mutableStateOf(false) }
    val marks = c.readMarks.toList()
    AlertDialog(
        onDismissRequest = { c.closeMarks() },
        title = { Text(if (marks.isEmpty()) "Penanda" else "Penanda (${marks.size})") },
        text = {
            if (marks.isEmpty()) {
                Text(
                    "Belum ada penanda. Ketuk ikon penanda (+) di bilah Mode baca untuk menandai bagian yang sedang " +
                        "dibaca, atau tahan jari di halaman untuk menaruh penanda tepat di tempat itu. Tiap penanda bisa " +
                        "diberi keterangan dan warna.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(marks, key = { it.id }) { m ->
                        MarkRow(c, m)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { c.closeMarks() }) { Text("Tutup") } },
        dismissButton = {
            if (marks.isNotEmpty()) {
                TextButton(onClick = { if (askAll) { askAll = false; c.deleteAllMarks() } else askAll = true }) {
                    Text(if (askAll) "Yakin hapus semua?" else "Hapus semua", color = MaterialTheme.colorScheme.error)
                }
            }
        },
    )
}

@Composable
private fun MarkRow(c: EditorController, m: ReadMark) {
    val n = c.markNumber(m)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { c.goToMark(m.id) }
            .semantics { contentDescription = "Penanda $n" }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(Color(m.color)),
            contentAlignment = Alignment.Center,
        ) {
            Text(n.toString(), color = Color.White, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Halaman ${c.markPage(m)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            if (m.text.isBlank()) {
                Text("Tanpa keterangan", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(m.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = { c.openMark(m.id) }) { Icon(Icons.Filled.Edit, contentDescription = "Ubah penanda $n") }
        IconButton(onClick = { c.deleteMark(m.id) }) { Icon(Icons.Filled.Delete, contentDescription = "Hapus penanda $n", tint = MaterialTheme.colorScheme.error) }
    }
    Spacer(Modifier.height(0.dp))
}
