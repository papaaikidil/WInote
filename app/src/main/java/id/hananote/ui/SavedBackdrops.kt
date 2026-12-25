package id.hananote.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.hananote.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Gambar kecil latar tersimpan (beberapa puluh, kecil-kecil). */
private object SavedThumbs {
    private val cache = object : android.util.LruCache<String, ImageBitmap>(48) {}
    fun peek(name: String): ImageBitmap? = cache.get(name)
    fun load(name: String, file: java.io.File?): ImageBitmap? {
        cache.get(name)?.let { return it }
        if (file == null) return null
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, b)
        var sample = 1
        while (maxOf(b.outWidth, b.outHeight) / (sample * 2) >= 240) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        return bmp.asImageBitmap().also { cache.put(name, it) }
    }
    fun loadAsset(ctx: android.content.Context, path: String): ImageBitmap? {
        val o = BitmapFactory.Options().apply { inSampleSize = 6 }
        val bmp = ctx.assets.open(path).use { BitmapFactory.decodeStream(it, null, o) } ?: return null
        return bmp.asImageBitmap().also { cache.put(path, it) }
    }
}

private const val TEMPLATE_DIR = "templat_latar"

/**
 * Templat foto bawaan aplikasi untuk latar dan foto kepala. [onUse] menerima salinan sementara di cache (boleh dihapus
 * setelah diatur posisinya).
 */
@Composable
internal fun TemplateBackdropRow(busy: Boolean = false, onUse: (java.io.File) -> Unit) {
    val ctx = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val names = remember { runCatching { ctx.assets.list(TEMPLATE_DIR)?.sorted() }.getOrNull().orEmpty() }
    if (names.isEmpty()) return
    var copying by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Templat", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(names, key = { it }) { name ->
                SavedTile(
                    enabled = !busy && !copying,
                    onClick = {
                        copying = true
                        scope.launch {
                            val f = withContext(Dispatchers.IO) {
                                runCatching {
                                    java.io.File(ctx.cacheDir, "templat_$name").also { out ->
                                        ctx.assets.open("$TEMPLATE_DIR/$name").use { i -> out.outputStream().use { i.copyTo(it) } }
                                    }
                                }.getOrNull()
                            }
                            copying = false
                            if (f != null) onUse(f)
                        }
                    },
                ) {
                    val key = "$TEMPLATE_DIR/$name"
                    val img by produceState(SavedThumbs.peek(key), name) {
                        value = SavedThumbs.peek(key) ?: withContext(Dispatchers.IO) { runCatching { SavedThumbs.loadAsset(ctx, key) }.getOrNull() }
                    }
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
                        img?.let { Image(it, contentDescription = "Templat " + name.substringBefore('.'), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                    }
                }
            }
        }
    }
}

/**
 * Latar tersimpan: tombol + (tambah dari galeri HP) dan foto-foto yang pernah dipakai untuk latar atau foto kepala,
 * di beranda, di dalam buku, dan di layar menulis. Ketuk foto untuk memakainya lagi; "Hapus" untuk membuangnya dari
 * daftar (latar yang sedang dipakai tidak ikut berubah). [onUse] menerima nama berkas di latar tersimpan.
 */
@Composable
internal fun SavedBackdropRow(repo: Repository, busy: Boolean = false, onUse: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { repo.prepareSavedBackdrops() } } }
    val list by repo.savedBackdrops.collectAsState()
    var deleting by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            adding = true
            failed = false
            scope.launch {
                val name = withContext(Dispatchers.IO) { runCatching { repo.addSavedBackdrop(ctx.applicationContext, uri) }.getOrNull() }
                adding = false
                if (name != null) onUse(name) else failed = true
            }
        }
    }
    LaunchedEffect(list.isEmpty()) { if (list.isEmpty()) deleting = false }
    val working = busy || adding
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Latar tersimpan", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            if (working) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            if (list.isNotEmpty()) {
                TextButton(onClick = { deleting = !deleting }) {
                    Text(if (deleting) "Selesai" else "Hapus", fontWeight = if (deleting) FontWeight.SemiBold else null)
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!deleting) item("tambah") {
                SavedTile(enabled = !working, onClick = {
                    failed = false
                    runCatching { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                }) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, contentDescription = "Tambah dari galeri", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(list, key = { it }) { name ->
                SavedTile(
                    enabled = !working,
                    onClick = {
                        if (deleting) repo.deleteSavedBackdrop(name)
                        else { repo.touchSavedBackdrop(name); onUse(name) }
                    },
                ) {
                    val img by produceState(SavedThumbs.peek(name), name) {
                        value = SavedThumbs.peek(name) ?: withContext(Dispatchers.IO) {
                            runCatching { SavedThumbs.load(name, repo.savedBackdropFile(name)) }.getOrNull()
                        }
                    }
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
                        img?.let { Image(it, contentDescription = "Foto latar tersimpan", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                        if (deleting) {
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Hapus", tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }
        val hint = when {
            failed -> "Gambar itu tidak bisa dibuka. Coba gambar lain."
            deleting -> "Ketuk foto untuk menghapusnya dari daftar. Latar yang sedang dipakai tidak berubah."
            list.isEmpty() -> "Ketuk + untuk menambah foto dari galeri. Foto yang pernah dipakai tersimpan di sini."
            else -> "Ketuk foto untuk memakainya lagi, atau + untuk menambah foto dari galeri."
        }
        Text(
            hint,
            style = MaterialTheme.typography.bodySmall,
            color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SavedTile(enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.size(width = 72.dp, height = 52.dp).clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(enabled = enabled, onClick = onClick),
    ) { content() }
}

/**
 * Pilih foto kepala (beranda atau buku) dari latar tersimpan atau galeri HP. [onPicked] menerima salinan sementara
 * fotonya (boleh dihapus setelah diatur posisinya).
 */
@Composable
internal fun HeadPhotoPickerDialog(repo: Repository, title: String, onDismiss: () -> Unit, onPicked: (java.io.File) -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Pilih foto, lalu atur posisinya.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                TemplateBackdropRow(busy, onPicked)
                SavedBackdropRow(repo, busy) { name ->
                    busy = true
                    scope.launch {
                        val f = withContext(Dispatchers.IO) { repo.savedBackdropCopy(name) }
                        busy = false
                        if (f != null) onPicked(f)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
