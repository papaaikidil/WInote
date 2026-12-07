package id.hananote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.hananote.data.TableFormulas

/**
 * Sel tabel yang sedang diberi rumus: nomor tabel, sel (kiri atas bila gabungan), isi sekarang, namanya ("B5"),
 * ukuran tabel, dan isi tampil tiap sel (untuk peta sel di jendela Rumus).
 */
class FormulaPick(
    val tableId: Long,
    val r: Int,
    val c: Int,
    val current: String,
    val name: String,
    val rows: Int,
    val cols: Int,
    val shown: List<String>,
)

/** Rumus siap pakai: label dan rumusnya. */
private val QuickFormulas = listOf(
    "Jumlah di atas" to "=SUM(ATAS)",
    "Jumlah di kiri" to "=SUM(KIRI)",
    "Rata-rata di atas" to "=AVERAGE(ATAS)",
    "Terbesar di atas" to "=MAX(ATAS)",
    "Terkecil di atas" to "=MIN(ATAS)",
    "Banyak angka di atas" to "=COUNT(ATAS)",
    "Kalikan sel di kiri" to "=PRODUCT(KIRI)",
)

/** Tombol sisip untuk tanda yang repot dicari di keyboard layar. */
private val FormulaKeys = listOf("+", "−", "×", "÷", "%", "(", ")", ";", ":")

/**
 * Jendela Rumus untuk satu sel tabel, seperti Rumus di Word: rumus cepat (jumlah di atas, rata-rata, ...), kolom
 * rumus dengan hasil langsung, peta sel untuk menyisipkan nama sel, dan penjelasan singkat.
 * [preview] menghitung hasil rumus di sel itu; [onApply] dengan teks kosong menghapus rumusnya.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormulaDialog(pick: FormulaPick, preview: (String) -> String, onDismiss: () -> Unit, onApply: (String) -> Unit) {
    val start = if (TableFormulas.isFormula(pick.current)) pick.current.trim() else "="
    var value by remember { mutableStateOf(TextFieldValue(start, TextRange(start.length))) }
    val scheme = MaterialTheme.colorScheme
    val formula = value.text.trim()
    val ready = formula.trimStart('=').isNotBlank()
    val result = if (ready) preview(formula) else ""
    fun insert(s: String) {
        val t = value.text
        val a = value.selection.min.coerceIn(0, t.length)
        val b = value.selection.max.coerceIn(0, t.length)
        val next = t.substring(0, a) + s + t.substring(b)
        value = TextFieldValue(next, TextRange(a + s.length))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rumus sel ${pick.name}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pilih cepat", style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuickFormulas.forEach { (label, f) ->
                        val on = formula.equals(f, ignoreCase = true)
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (on) scheme.primaryContainer else Color.Transparent)
                                .border(1.dp, if (on) scheme.primary else scheme.outlineVariant, RoundedCornerShape(10.dp))
                                .clickable { value = TextFieldValue(f, TextRange(f.length)) }
                                .semantics { contentDescription = label }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) scheme.onPrimaryContainer else scheme.onSurfaceVariant)
                        }
                    }
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Rumus") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done,
                    ),
                    // Tombol Pasang bisa tertutup keyboard: tombol selesai di keyboard juga memasang rumusnya.
                    keyboardActions = KeyboardActions(onDone = { if (ready) onApply(formula) }),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Kolom rumus" },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FormulaKeys.forEach { k ->
                        Box(
                            Modifier
                                .size(width = 40.dp, height = 36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(scheme.surfaceVariant)
                                .clickable { insert(when (k) { "−" -> "-"; "×" -> "*"; "÷" -> "/"; else -> k }) }
                                .semantics { contentDescription = "Sisipkan $k" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(k, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                if (ready) {
                    val bad = result.startsWith("#")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Hasil: ", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (bad) "$result — ${errorText(result)}" else result.ifEmpty { "0" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (bad) scheme.error else scheme.primary,
                        )
                    }
                }
                Text(
                    "Ketuk sel untuk memasukkan namanya (sel ini ${pick.name}):",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                )
                CellMap(pick, onPick = { insert(it) })
                Text(
                    "Nama sel = huruf kolom + nomor baris (A1 = kolom pertama, baris pertama). " +
                        "Contoh: =B2*C2 · =SUM(B2:B6) · =B7*10% · =IF(D2>100;\"Banyak\";\"Sedikit\") · " +
                        "=SUMIF(B:B;\"Atsiri\";C:C) · =VLOOKUP(\"Daun\";A2:D9;3;FALSE).\n" +
                        "ATAS, BAWAH, KIRI, KANAN = semua angka di arah itu. Isi fungsi dipisah titik koma (;); teks di dalam \"…\". " +
                        "Fungsi seperti Excel: jumlah dan statistik (SUM, AVERAGE, MIN, MAX, COUNT, COUNTA, MEDIAN, SUMPRODUCT), " +
                        "bersyarat (SUMIF, COUNTIF, AVERAGEIF, SUMIFS, COUNTIFS, MAXIFS), logika (IF, IFS, IFERROR, AND, OR, NOT), " +
                        "pencarian (VLOOKUP, HLOOKUP, XLOOKUP, INDEX, MATCH, CHOOSE), angka (ROUND, ROUNDUP, ROUNDDOWN, INT, MOD, " +
                        "ABS, POWER, SQRT), teks (CONCAT, &, LEFT, RIGHT, MID, LEN, UPPER, LOWER, TRIM, TEXT, VALUE), tanggal " +
                        "(TODAY, DATE, YEAR, MONTH, DAY, DAYS, DATEDIF, EDATE, EOMONTH, NETWORKDAYS). Pembanding: = <> < <= > >=.\n" +
                        "Bila angka di tabel diubah, hasilnya ikut berubah. Angka boleh ber-Rp, ber-satuan (kg), atau persen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(formula) }, enabled = ready) { Text("Pasang") }
        },
        dismissButton = {
            Row {
                if (TableFormulas.isFormula(pick.current)) TextButton(onClick = { onApply("") }) { Text("Hapus rumus") }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        },
    )
}

private fun errorText(code: String): String = when (code) {
    TableFormulas.ERR_DIV0 -> "dibagi nol"
    TableFormulas.ERR_REF -> "nama sel di luar tabel"
    TableFormulas.ERR_CYCLE -> "rumus saling menunjuk"
    else -> "rumus belum benar"
}

/** Peta kecil tabel: tiap sel dengan namanya dan isinya; ketuk untuk menyisipkan namanya ke rumus. */
@Composable
private fun CellMap(pick: FormulaPick, onPick: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val rows = minOf(pick.rows, 30)
    val cols = minOf(pick.cols, 12)
    Column(
        Modifier
            .heightIn(max = 220.dp)
            .verticalScroll(rememberScrollState())
            .horizontalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (r in 0 until rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (c in 0 until cols) {
                    val name = TableFormulas.cellName(r, c)
                    val self = r == pick.r && c == pick.c
                    val text = pick.shown.getOrNull(r * pick.cols + c).orEmpty().replace('\n', ' ')
                    Column(
                        Modifier
                            .width(78.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (self) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.6f))
                            .clickable(enabled = !self) { onPick(name) }
                            .semantics { contentDescription = "Sel $name" }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Text(name, style = MaterialTheme.typography.labelMedium, color = if (self) scheme.onPrimaryContainer else scheme.primary)
                        Text(
                            if (self) "(sel ini)" else text.ifEmpty { "–" },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
