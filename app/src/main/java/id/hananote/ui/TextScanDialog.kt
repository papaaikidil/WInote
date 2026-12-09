package id.hananote.ui

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import id.hananote.data.CrashLog
import id.hananote.data.Repository
import id.hananote.ocr.TextScan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Pindai teks: dari kamera (pemindai dokumen), foto galeri, atau gambar yang dipilih di halaman. Hasilnya bisa
 * diperbaiki, disalin, atau disisipkan ke halaman sebagai teks ketik. [autoImage] (uji) langsung dibaca.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TextScanDialog(
    selectedImage: File?,
    onDismiss: () -> Unit,
    onInsert: (String) -> Unit,
    autoImage: File? = null,
    autoScript: TextScan.Script? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { Repository.get(ctx).prefs }
    var info by remember { mutableStateOf<String?>(null) }
    var lens by remember { mutableStateOf(false) }
    val script = TextScan.Script.LATIN
    var working by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var raw by remember { mutableStateOf<String?>(null) }
    // Pilihan gabung baris diingat (teks Arab berupa bait/ayat sering lebih baik tetap per baris).
    var join by remember { mutableStateOf(prefs.getBoolean("ocr_gabung", true)) }
    var text by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    fun read(load: suspend () -> List<Bitmap>) {
        error = null
        scope.launch {
            try {
                working = "Membaca gambar…"
                val images = withContext(Dispatchers.IO) { load() }
                if (images.isEmpty()) { error = "Gambarnya tidak bisa dibuka."; return@launch }
                val parts = ArrayList<String>()
                images.forEachIndexed { i, bmp ->
                    working = if (images.size > 1) "Membaca halaman ${i + 1} dari ${images.size}…" else "Membaca teks…"
                    parts.add(TextScan.tidy(TextScan.recognize(bmp)))
                    bmp.recycle()
                }
                val all = parts.filter { it.isNotBlank() }.joinToString("\n\n")
                CrashLog.note("pindai teks: ${all.length} huruf")
                if (all.isBlank()) {
                    error = "Tidak ada teks yang terbaca. Coba foto lebih dekat dan terang. Untuk huruf Arab atau lainnya, pilih Huruf lain (Google Lens)."
                } else {
                    raw = all
                    text = if (join) TextScan.joinLines(all) else all
                    if (autoImage != null) runCatching { File(ctx.filesDir, "uji-ocr.txt").writeText(all) }
                }
            } catch (e: Exception) {
                error = "Teks tidak bisa dibaca: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                working = null
            }
        }
    }

    fun fromUris(uris: List<Uri>) = read { uris.mapNotNull { TextScan.loadBitmap(ctx, it) } }
    fun fromFile(f: File) = read { listOfNotNull(TextScan.loadBitmap(ctx, Uri.fromFile(f))) }

    // Uji otomatis: langsung baca gambar yang diberikan (potongan baris disimpan di files/uji-pita).
    LaunchedEffect(autoImage) {
        autoImage?.let { fromFile(it) }
    }

    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val pages = GmsDocumentScanningResult.fromActivityResultIntent(r.data)?.pages.orEmpty().map { it.imageUri }
        if (pages.isEmpty()) error = "Hasil pindaian tidak terbaca." else fromUris(pages)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) fromUris(uris)
    }
    fun openScanner() {
        val activity = ctx.findComponentActivity() ?: return
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(20)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options).getStartScanIntent(activity)
            .addOnSuccessListener { sender -> scanner.launch(IntentSenderRequest.Builder(sender).build()) }
            .addOnFailureListener {
                error = "Pemindai kamera belum siap. Pastikan Layanan Google Play aktif, atau pilih foto dari galeri."
            }
    }

    val result = raw
    AlertDialog(
        onDismissRequest = { if (working == null) onDismiss() },
        title = { Text(if (result == null) "Pindai teks" else "Teks hasil pindaian") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (result == null) {
                    Text("Jenis huruf", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !lens, onClick = { lens = false }, label = { Text("Huruf Latin") }, enabled = working == null)
                        FilterChip(selected = lens, onClick = { lens = true }, label = { Text("Huruf lain (Google Lens)") }, enabled = working == null)
                    }
                    Text(
                        if (lens) "Untuk huruf Arab, Mandarin, Jepang, Hindi, dan lainnya. Google Lens dibuka; pindai di sana, ketuk \"Salin teks\", lalu kembali ke WInote dan Tempel (tahan di halaman → Tempel)."
                        else "Untuk tulisan Indonesia, Inggris, dan huruf Latin lain. Dibaca di HP, tanpa internet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (lens) {
                        Button(onClick = {
                            when (TextScan.openLens(ctx)) {
                                TextScan.LensResult.LENS -> onDismiss()
                                TextScan.LensResult.GOOGLE -> { info = "Aplikasi Google dibuka. Ketuk ikon kamera (Lens) di kolom cari, pindai, ketuk \"Salin teks\", lalu kembali ke WInote dan Tempel."; }
                                TextScan.LensResult.NONE -> error = "Aplikasi Google/Lens tidak ditemukan di HP ini. Pasang aplikasi Google dari Play Store."
                            }
                        }) { Text("Buka Google Lens") }
                    }
                    if (working == null && !lens) {
                        Text("Ambil gambar", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { openScanner() }) {
                                Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("  Kamera")
                            }
                            OutlinedButton(onClick = { runCatching { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("  Foto dari galeri")
                            }
                            if (selectedImage != null) {
                                OutlinedButton(onClick = { fromFile(selectedImage) }) {
                                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("  Gambar terpilih")
                                }
                            }
                        }
                    }
                }
                working?.let { msg ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(msg, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                info?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (result != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Gabung baris jadi paragraf", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = join, onCheckedChange = {
                            join = it
                            prefs.edit().putBoolean("ocr_gabung", it).apply()
                            text = if (it) TextScan.joinLines(result) else result
                        })
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 420.dp),
                        textStyle = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        "Periksa dan perbaiki dulu bila ada huruf yang salah baca.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            if (result != null) {
                TextButton(onClick = { onInsert(text) }, enabled = text.isNotBlank()) { Text("Sisipkan ke halaman") }
            }
        },
        dismissButton = {
            Row {
                if (result != null) {
                    TextButton(onClick = { clipboard.setText(AnnotatedString(text)) }) { Text("Salin") }
                    TextButton(onClick = { raw = null; text = "" }) { Text("Pindai lagi") }
                }
                TextButton(onClick = onDismiss, enabled = working == null) { Text("Tutup") }
            }
        },
    )
}

