package id.hananote.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.hananote.data.License
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Info lisensi aktif, periksa/perpanjang sekarang, dan keluar dari lisensi (melepas perangkat ini). */
@Composable
fun LicenseDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val state by License.state.collectAsState()
    val busy by License.busy.collectAsState()
    val notice by License.notice.collectAsState()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> License.onSignInResult(r.data) }
    var confirm by remember { mutableStateOf(false) }
    val info = License.info()
    val s = state
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
        title = { Text("Lisensi WInote") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (s) {
                    is License.State.Ok -> {
                        Text("Aktif untuk ${s.email}")
                        val until = info?.let { SimpleDateFormat("d MMMM yyyy", Locale("id")).format(Date(it.expires)) }
                        Text(
                            "Sewa lisensi ${if (until != null) "berlaku sampai $until " else ""}(${s.daysLeft} hari lagi). Diperpanjang lewat internet; sampai saat itu aplikasi jalan tanpa internet.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        info?.plan?.let { Text("Paket: $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    is License.State.Trial -> Text("Masa coba, ${s.daysLeft} hari lagi. Masuk dengan Google untuk mengaktifkan lisensi.")
                    else -> Text("Lisensi tidak aktif.")
                }
                Text("Kode perangkat: ${License.deviceId()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (notice.isNotEmpty()) Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onDismiss) { Text("Tutup") }
                TextButton(enabled = !busy, onClick = { License.begin(ctx) { launcher.launch(it) } }) { Text("Periksa lisensi") }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { confirm = true }) { Text("Keluar dari lisensi", color = MaterialTheme.colorScheme.error) }
        },
    )
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Keluar dari lisensi?") },
            text = { Text("Perangkat ini dilepas dari lisensi (perlu internet) supaya bisa dipakai di perangkat lain, dan WInote akan meminta masuk lagi. Catatan Anda tetap tersimpan di perangkat.") },
            confirmButton = { TextButton(onClick = { confirm = false; License.logout() }) { Text("Keluar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Batal") } },
        )
    }
}
