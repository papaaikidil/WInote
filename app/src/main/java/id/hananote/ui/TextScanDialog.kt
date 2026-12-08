package id.hananote.ui

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import id.hananote.data.CrashLog
import id.hananote.data.Repository
import id.hananote.ocr.CloudOcr
import id.hananote.ocr.QuranMatch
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
    var script by remember {
        mutableStateOf(autoScript ?: runCatching { TextScan.Script.valueOf(prefs.getString("ocr_script", "LATIN")!!) }.getOrDefault(TextScan.Script.LATIN).let { if (it in TextScan.CHOICES) it else TextScan.Script.CLOUD })
    }
    var working by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var raw by remember { mutableStateOf<String?>(null) }
    // Pilihan gabung baris diingat (teks Arab berupa bait/ayat sering lebih baik tetap per baris).
    var join by remember { mutableStateOf(prefs.getBoolean("ocr_gabung", true)) }
    var text by remember { mutableStateOf("") }
    // Ayat Al-Qur'an: hasil bacaan dicocokkan dengan teks Tanzil; [useMushaf] = tampilkan teks mushaf (bukan bacaan).
    var cloudKey by remember { mutableStateOf(CloudOcr.key(ctx)) }
    var quran by remember { mutableStateOf<QuranMatch.Found?>(null) }
    var quranMiss by remember { mutableStateOf(false) }
    var useMushaf by remember { mutableStateOf(true) }
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current

    fun read(load: suspend () -> List<Bitmap>) {
        error = null
        if (script == TextScan.Script.CLOUD && !CloudOcr.hasKey(ctx)) { error = "Isi kunci API Google dulu."; return }
        prefs.edit().putString("ocr_script", script.name).apply()
        scope.launch {
            try {
                if (TextScan.missing(ctx, script).isNotEmpty()) {
                    working = "Mengunduh kamus huruf Arab (sekali saja, ±${TextScan.missingMb(ctx, script)} MB)…"
                    progress = 0f
                    TextScan.ensureData(ctx.applicationContext, script) { p -> progress = p }
                }
                working = "Membaca gambar…"
                progress = null
                val images = withContext(Dispatchers.IO) { load() }
                if (images.isEmpty()) { error = "Gambarnya tidak bisa dibuka."; return@launch }
                val parts = ArrayList<String>()
                images.forEachIndexed { i, bmp ->
                    val page = if (images.size > 1) "halaman ${i + 1} dari ${images.size}, " else ""
                    working = "Membaca teks…"
                    parts.add(TextScan.tidy(TextScan.recognize(ctx.applicationContext, bmp, script) { k, n ->
                        working = "Membaca ${page}baris $k dari $n…"
                    }))
                    bmp.recycle()
                }
                val all = parts.filter { it.isNotBlank() }.joinToString("\n\n")
                CrashLog.note("pindai teks ${script.name}: ${all.length} huruf")
                quran = null
                quranMiss = false
                if (script == TextScan.Script.QURAN && all.isNotBlank()) {
                    working = "Mencocokkan dengan teks Al-Qur'an…"
                    val found = withContext(Dispatchers.Default) {
                        runCatching { QuranMatch.find(ctx.applicationContext, parts.filter { it.isNotBlank() }) }
                            .onFailure { CrashLog.note("cocok Al-Qur'an gagal: ${it.message}") }
                            .getOrNull()
                    }
                    quran = found
                    quranMiss = found == null
                    useMushaf = true
                    CrashLog.note("pindai Al-Qur'an: ${found?.reference ?: "tidak dikenali"}")
                    if (autoImage != null) runCatching {
                        File(ctx.filesDir, "uji-quran.txt").writeText(found?.let { "${it.reference}\n${it.text}" } ?: "TIDAK DIKENALI")
                    }
                }
                if (all.isBlank()) {
                    error = "Tidak ada teks yang terbaca. Coba foto lebih dekat dan terang, atau pilih jenis huruf yang sesuai."
                } else {
                    raw = all
                    text = quran?.text ?: if (join) TextScan.joinLines(all) else all
                    if (autoImage != null) runCatching { File(ctx.filesDir, "uji-ocr.txt").writeText(all) }
                }
            } catch (e: Exception) {
                error = when (e) {
                    is CloudOcr.Error -> e.message ?: "Pindai lewat Google gagal."
                    is java.io.IOException -> "Kamus huruf Arab belum bisa diunduh. Periksa internet, lalu coba lagi."
                    else -> "Teks tidak bisa dibaca: ${e.message ?: e.javaClass.simpleName}"
                }
            } finally {
                working = null
                progress = null
            }
        }
    }

    fun fromUris(uris: List<Uri>) = read { uris.mapNotNull { TextScan.loadBitmap(ctx, it) } }
    fun fromFile(f: File) = read { listOfNotNull(TextScan.loadBitmap(ctx, Uri.fromFile(f))) }

    // Uji otomatis: langsung baca gambar yang diberikan (potongan baris disimpan di files/uji-pita).
    LaunchedEffect(autoImage) {
        TextScan.debugDir = autoImage?.let { File(ctx.filesDir, "uji-pita").apply { mkdirs() } }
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
                        TextScan.CHOICES.forEach { s ->
                            FilterChip(selected = script == s, onClick = { script = s }, label = { Text(s.label) }, enabled = working == null)
                        }
                    }
                    Text(
                        when (script) {
                            TextScan.Script.LATIN -> "Untuk tulisan Indonesia, Inggris, dan huruf Latin lain. Dibaca di HP, tanpa internet."
                            TextScan.Script.ARABIC, TextScan.Script.MIXED, TextScan.Script.CLOUD -> "Untuk teks Arab (cetak atau tulisan tangan), halaman campuran Arab + Latin, dan tulisan yang sulit dibaca di HP. Gambar dikirim ke Google (Gemini), jadi butuh internet."
                            TextScan.Script.QURAN -> "Untuk mushaf atau ayat Al-Qur'an. Hasil bacaan dicocokkan dengan teks Al-Qur'an (Tanzil), jadi yang disisipkan adalah ayat yang persis, lengkap dengan harakat, beserta nama surat dan nomor ayat. Bisa tanpa internet setelah kamus Arab terunduh."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (script == TextScan.Script.CLOUD) {
                        OutlinedTextField(
                            value = cloudKey,
                            onValueChange = { cloudKey = it; CloudOcr.saveKey(ctx, it) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Kunci API Google") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            enabled = working == null,
                        )
                        Text(
                            "Buat kunci gratis di aistudio.google.com/apikey (ketuk di sini). Kunci hanya disimpan di HP ini. Gambar yang dipindai dikirim ke Google; jangan dipakai untuk dokumen rahasia.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { runCatching { uriHandler.openUri("https://aistudio.google.com/apikey") } },
                        )
                    }
                    if (working == null) {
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
                    progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (result != null) {
                    val found = quran
                    if (found != null) {
                        Text("Ayat ditemukan: ${found.reference}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Pakai teks mushaf (lengkap dengan harakat)", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = useMushaf, onCheckedChange = {
                                useMushaf = it
                                text = if (it) found.text else if (join) TextScan.joinLines(result) else result
                            })
                        }
                    } else if (quranMiss) {
                        Text(
                            "Ayatnya belum dikenali, jadi yang tampil hasil bacaan apa adanya. Coba foto lebih dekat dan terang, atau ambil beberapa baris sekaligus.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (found == null || !useMushaf) Row(verticalAlignment = Alignment.CenterVertically) {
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
                    if (found != null && useMushaf) {
                        Text(
                            "Teks Al-Qur'an: Tanzil Project (tanzil.net). Cocokkan dulu dengan gambarnya.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { runCatching { uriHandler.openUri("https://tanzil.net") } },
                        )
                    } else Text(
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
                    TextButton(onClick = { raw = null; text = ""; quran = null; quranMiss = false }) { Text("Pindai lagi") }
                }
                TextButton(onClick = onDismiss, enabled = working == null) { Text("Tutup") }
            }
        },
    )
}

