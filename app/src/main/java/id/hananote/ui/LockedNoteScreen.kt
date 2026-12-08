package id.hananote.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.hananote.data.Book
import id.hananote.data.Note

/** Layar penutup catatan terkunci: langsung meminta sidik jari/wajah atau PIN HP. */
@Composable
internal fun LockedNoteScreen(note: Note, onBack: () -> Unit, onUnlocked: () -> Unit) =
    LockedScreen(note.id, note.title, "Catatan ini dikunci.", onBack, onUnlocked)

/** Layar penutup buku terkunci (isi dan sub-bukunya ikut tertutup). */
@Composable
internal fun LockedBookScreen(book: Book, onBack: () -> Unit, onUnlocked: () -> Unit) =
    LockedScreen("buku:" + book.id, book.title, "Buku ini dikunci.", onBack, onUnlocked)

@Composable
private fun LockedScreen(key: String, title: String, what: String, onBack: () -> Unit, onUnlocked: () -> Unit) {
    val ctx = LocalContext.current
    val ask = { NoteLock.authenticate(ctx, "Buka “$title”") { ok -> if (ok) onUnlocked() } }
    LaunchedEffect(key) { ask() }
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize()) {
        IconButton(onClick = onBack, modifier = Modifier.statusBarsPadding().padding(4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
        }
        Column(
            Modifier.align(Alignment.Center).widthIn(max = 420.dp).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                "$what Buka dengan sidik jari, wajah, atau PIN/pola HP.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = ask) {
                Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Buka kunci")
            }
        }
    }
}
