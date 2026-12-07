package id.hananote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import id.hananote.data.FormulaCatalog
import id.hananote.data.TableFormulas
import id.hananote.data.TableItem

/** Warna alamat di rumus dan kotak selnya di tabel (seperti WPS/Excel). */
internal val REF_COLORS = intArrayOf(
    0xFF1F6FEB.toInt(), 0xFFD9480F.toInt(), 0xFF7B3FD1.toInt(), 0xFF0F8A5F.toInt(), 0xFFC2185B.toInt(), 0xFF00838F.toInt(),
)

/** Tombol tanda yang repot dicari di keyboard layar: label → yang disisipkan (dan mundur kursor). */
private val FormulaSymbols = listOf(
    Triple("( )", "()", 1), Triple(";", ";", 0), Triple(":", ":", 0), Triple("+", "+", 0), Triple("−", "-", 0),
    Triple("×", "*", 0), Triple("÷", "/", 0), Triple("=", "=", 0), Triple("<", "<", 0), Triple(">", ">", 0),
    Triple("&", "&", 0), Triple("\" \"", "\"\"", 1), Triple("%", "%", 0), Triple("$", "$", 0),
)

/** Rumus dengan alamat-alamatnya diwarnai. */
private fun coloredFormula(text: String): AnnotatedString = buildAnnotatedString {
    val refs = TableFormulas.references(text)
    var at = 0
    refs.forEachIndexed { k, ref ->
        if (ref.start < at || ref.end > text.length) return@forEachIndexed
        append(text.substring(at, ref.start))
        withStyle(SpanStyle(color = Color(REF_COLORS[k % REF_COLORS.size]), fontWeight = FontWeight.SemiBold)) {
            append(text.substring(ref.start, ref.end))
        }
        at = ref.end
    }
    append(text.substring(at))
}

private fun errorHelp(code: String): String = when (code) {
    TableFormulas.ERR_SYNTAX -> "rumus belum lengkap"
    TableFormulas.ERR_DIV0 -> "dibagi nol"
    TableFormulas.ERR_REF -> "sel atau halaman tidak ada"
    TableFormulas.ERR_CYCLE -> "rumus memakai selnya sendiri"
    TableFormulas.ERR_VALUE -> "isian tidak cocok"
    TableFormulas.ERR_NA -> "tidak ditemukan"
    TableFormulas.ERR_NAME -> "nama fungsi tidak dikenal"
    else -> ""
}

/**
 * Bantuan mengetik rumus di sel tabel, ala WPS: baris rumus berwarna dengan hasilnya, saran nama fungsi atau
 * petunjuk isian, tombol tanda, daftar fungsi (fx), dan sel di halaman lain. Mengetuk sel di tabel saat kursor
 * sesudah "=", "(", ";" atau tanda hitung menyisipkan alamatnya; menyeret menyisipkan rentang.
 */
@Composable
fun FormulaAssist(c: EditorController, value: TextFieldValue) {
    val text = value.text
    val caret = value.selection.start
    val scheme = MaterialTheme.colorScheme
    val preview = remember(text, TableFormulas.bookVersion) { if (TableFormulas.isFormula(text)) c.formulaPreview(text) else "" }
    val word = remember(text, caret) { FormulaCatalog.wordAt(text, caret) }
    val suggestions = remember(text, caret) { word?.let { FormulaCatalog.suggest(text.substring(it.first, it.last + 1)) } ?: emptyList() }
    val call = remember(text, caret) { FormulaCatalog.callAt(text, caret) }
    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { c.openFormulaPanel(1) }) {
                Icon(Icons.Filled.Functions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("fx")
            }
            Text(
                coloredFormula(text),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).padding(end = 10.dp),
            )
            if (preview.isNotEmpty()) {
                val bad = preview.startsWith("#")
                Text(
                    "= " + preview + if (bad && errorHelp(preview).isNotEmpty()) " (${errorHelp(preview)})" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (bad) scheme.error else scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            if (suggestions.isNotEmpty()) {
                for (fn in suggestions) {
                    Column(
                        Modifier
                            .padding(horizontal = 3.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(scheme.secondaryContainer)
                            .clickable { c.formulaComplete(word, fn) }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(fn.name, style = MaterialTheme.typography.labelLarge, color = scheme.onSecondaryContainer)
                        Text(fn.desc, style = MaterialTheme.typography.labelSmall, maxLines = 1, color = scheme.onSecondaryContainer.copy(alpha = 0.75f))
                    }
                }
            } else {
                if (call != null) {
                    val (fn, arg) = call
                    Text(
                        buildAnnotatedString {
                            append(fn.name + "(")
                            val cur = when {
                                arg < fn.args.size && fn.args[arg] != "…" -> arg
                                fn.args.lastOrNull() == "…" -> fn.args.size - 2
                                else -> fn.args.lastIndex
                            }
                            fn.args.forEachIndexed { k, a ->
                                if (k > 0) append("; ")
                                if (k == cur) withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = scheme.primary)) { append(a) } else append(a)
                            }
                            append(")")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(scheme.surfaceVariant)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
                TextButton(onClick = { c.openFormulaPanel(2) }) {
                    Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sel di halaman lain")
                }
                for ((label, ins, back) in FormulaSymbols) {
                    TextButton(onClick = { c.formulaInsert(ins, back) }, modifier = Modifier.semantics { contentDescription = "Sisipkan $label" }) {
                        Text(label, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

/** Daftar semua fungsi rumus per golongan, dengan pencarian (tombol fx). */
@Composable
fun FunctionPickerDialog(c: EditorController) {
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf<String?>(null) }
    val list = remember(query, group) {
        val q = query.trim()
        FormulaCatalog.ALL.filter { fn ->
            (group == null || fn.group == group) &&
                (q.isEmpty() || fn.name.contains(q, ignoreCase = true) || fn.desc.contains(q, ignoreCase = true) ||
                    FormulaCatalog.find(q)?.name == fn.name)
        }
    }
    AlertDialog(
        onDismissRequest = { c.closeFormulaPanel() },
        title = { Text("Sisipkan fungsi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Cari: jumlah, cari, tanggal, JIKA…") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = group == null, onClick = { group = null }, label = { Text("Semua") })
                    for (g in FormulaCatalog.GROUPS) FilterChip(selected = group == g, onClick = { group = g }, label = { Text(g) })
                }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(list, key = { it.name }) { fn ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    c.closeFormulaPanel()
                                    c.formulaComplete(null, fn)
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            Text(fn.syntax, style = MaterialTheme.typography.titleSmall)
                            Text(fn.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { c.closeFormulaPanel() }) { Text("Tutup") } },
    )
}

/**
 * Pilih sel di tabel halaman lain (seperti pindah sheet di WPS saat mengetik rumus): daftar halaman bertabel, lalu
 * peta selnya. Ketuk sel = alamat satu sel; dengan Rentang menyala, ketuk sel awal lalu sel akhir; ketuk huruf
 * kolom = kolom utuh.
 */
@Composable
fun SheetPickerDialog(c: EditorController) {
    val picked = c.sheetTable
    AlertDialog(
        onDismissRequest = { c.closeFormulaPanel() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (picked != null) {
                    IconButton(onClick = { c.sheetTable = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke daftar halaman") }
                }
                Text(if (picked == null) "Sel di halaman lain" else picked.first.name)
            }
        },
        text = {
            if (picked == null) {
                val list = c.sheetChoices
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    when {
                        list == null -> Text("Mencari tabel…")
                        list.isEmpty() -> Text("Belum ada tabel di catatan ini.")
                        else -> for (ch in list) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { c.openSheet(ch) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                            ) {
                                Text(ch.name + if (ch.current) " (halaman ini)" else "", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Halaman ${ch.number} · dirujuk sebagai " + if (ch.current) "A1" else TableFormulas.sheetRef(ch.name) + "A1",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                SheetCells(c, picked.first, picked.second)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { c.closeFormulaPanel() }) { Text("Selesai") } },
    )
}

@Composable
private fun SheetCells(c: EditorController, ch: EditorController.SheetChoice, t: TableItem) {
    val scheme = MaterialTheme.colorScheme
    var range by remember { mutableStateOf(false) }
    var start by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var last by remember { mutableStateOf("") }
    LaunchedEffect(range) { start = null }
    val shown = remember(t) { t.shown }
    val rows = minOf(t.rows, 200)
    val cols = minOf(t.cols, 30)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = range, onCheckedChange = { range = it })
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    !range -> "Ketuk sel untuk menyisipkan alamatnya"
                    start == null -> "Rentang: ketuk sel awal"
                    else -> "Rentang: ketuk sel akhir"
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (last.isNotEmpty()) Text("Disisipkan: $last", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
        Column(
            Modifier
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Spacer(Modifier.width(28.dp))
                for (cc in 0 until cols) {
                    val col = TableFormulas.colName(cc)
                    Text(
                        col,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.primary,
                        modifier = Modifier
                            .width(78.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                val ref = "$col:$col"
                                c.insertSheetRef(ch, ref)
                                last = (if (ch.current) "" else TableFormulas.sheetRef(ch.name)) + ref
                            }
                            .semantics { contentDescription = "Kolom $col utuh" }
                            .padding(4.dp),
                    )
                }
            }
            for (r in 0 until rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${r + 1}", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, modifier = Modifier.width(28.dp))
                    for (cc in 0 until cols) {
                        val name = TableFormulas.cellName(r, cc)
                        val s = start
                        val marked = s != null && s.first == r && s.second == cc
                        val text = shown.getOrNull(r * t.cols + cc).orEmpty().replace('\n', ' ')
                        Text(
                            text.ifEmpty { "–" },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .width(78.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (marked) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.6f))
                                .clickable {
                                    val ref: String? = if (!range) name else if (s == null) {
                                        start = r to cc
                                        null
                                    } else {
                                        start = null
                                        TableFormulas.cellName(minOf(s.first, r), minOf(s.second, cc)) + ":" +
                                            TableFormulas.cellName(maxOf(s.first, r), maxOf(s.second, cc))
                                    }
                                    if (ref != null) {
                                        c.insertSheetRef(ch, ref)
                                        last = (if (ch.current) "" else TableFormulas.sheetRef(ch.name)) + ref
                                    }
                                }
                                .semantics { contentDescription = "Sel $name" }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
