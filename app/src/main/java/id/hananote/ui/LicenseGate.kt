package id.hananote.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.hananote.data.License

/**
 * Gerbang lisensi di atas seluruh aplikasi: tanpa lisensi sah (atau masa coba) hanya layar aktivasi yang tampil;
 * bila lisensi mati (belum dinyalakan) atau sah, aplikasi tampil seperti biasa, dengan pengingat kecil di bawah bila
 * masa coba atau sewa lisensi hampir habis.
 */
@Composable
fun LicenseGate(content: @Composable () -> Unit) {
    val state by License.state.collectAsState()
    val s = state
    if (s is License.State.Locked) {
        LicenseLockScreen(s)
        return
    }
    Box(Modifier.fillMaxSize()) {
        content()
        val warn = when (s) {
            is License.State.Trial -> "Masa coba: ${s.daysLeft} hari lagi"
            is License.State.Ok -> if (s.daysLeft <= License.renewWarnDays()) "Lisensi perlu diperpanjang dalam ${s.daysLeft} hari" else null
            else -> null
        }
        var hidden by rememberSaveable { mutableStateOf(false) }
        if (warn != null && !hidden) {
            val ctx = LocalContext.current
            val busy by License.busy.collectAsState()
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> License.onSignInResult(r.data) }
            Surface(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
                shape = RoundedCornerShape(50), tonalElevation = 6.dp, shadowElevation = 6.dp,
            ) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(warn, style = MaterialTheme.typography.labelLarge)
                    if (s is License.State.Trial) {
                        val buy = License.buyUrl()
                        if (buy.isNotEmpty()) TextButton(onClick = { openUrl(ctx, buy) }) { Text("Beli") }
                    }
                    TextButton(enabled = !busy, onClick = { License.begin(ctx) { launcher.launch(it) } }) { Text(if (s is License.State.Trial) "Aktifkan" else "Perpanjang") }
                    IconButton(onClick = { hidden = true }) { Icon(Icons.Filled.Close, contentDescription = "Tutup pengingat") }
                }
            }
        }
    }
}

@Composable
private fun LicenseLockScreen(s: License.State.Locked) {
    val ctx = LocalContext.current
    val busy by License.busy.collectAsState()
    val notice by License.notice.collectAsState()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> License.onSignInResult(r.data) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Aktifkan WInote", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(s.message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                if (notice.isNotEmpty() && notice != s.message) {
                    Text(notice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(4.dp))
                Button(enabled = !busy, onClick = { License.begin(ctx) { launcher.launch(it) } }, modifier = Modifier.fillMaxWidth()) {
                    if (busy) CircularProgressIndicator(Modifier.height(18.dp), strokeWidth = 2.dp) else Text("Masuk dengan Google")
                }
                val buy = License.buyUrl()
                if (buy.isNotEmpty()) {
                    OutlinedButton(onClick = { openUrl(ctx, buy) }, modifier = Modifier.fillMaxWidth()) { Text("Beli lisensi") }
                }
                Text(
                    "Catatan Anda tetap tersimpan di perangkat dan terbuka lagi setelah lisensi aktif.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "Kode perangkat: ${License.deviceId()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun openUrl(ctx: android.content.Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
