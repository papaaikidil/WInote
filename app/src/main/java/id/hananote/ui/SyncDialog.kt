package id.hananote.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.hananote.data.GoogleAuth
import id.hananote.data.Sync
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Tombol awan di rak: menunjukkan keadaan sinkron (mati, sedang, selesai, bermasalah) dan membuka [SyncDialog]. */
@Composable
fun SyncButton(onClick: () -> Unit) {
    val st by Sync.state.collectAsState()
    val (icon, desc) = when {
        !st.on -> Icons.Filled.CloudOff to "Sinkron Google Drive (mati)"
        st.busy -> Icons.Filled.CloudSync to "Sedang sinkron"
        st.error != null -> Icons.Filled.SyncProblem to "Sinkron bermasalah"
        else -> Icons.Filled.CloudDone to "Sinkron Google Drive"
    }
    IconButton(onClick = onClick) {
        Icon(
            icon,
            contentDescription = desc,
            tint = if (st.on && st.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Nyalakan/matikan sinkron Google Drive, lihat keadaannya, dan sinkron sekarang. */
@Composable
fun SyncDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val st by Sync.state.collectAsState()
    var confirmOff by remember { mutableStateOf(false) }
    var showLicense by remember { mutableStateOf(false) }
    val lic by id.hananote.data.License.state.collectAsState()
    var starting by remember { mutableStateOf(false) }
    // Android 13 ke atas: izin notifikasi, supaya kemajuan sinkron di latar terlihat (ditanya sekali saja).
    val notifAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(st.on) {
        if (!st.on || android.os.Build.VERSION.SDK_INT < 33) return@LaunchedEffect
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val prefs = id.hananote.data.Repository.get(context).prefs
        if (!granted && !prefs.getBoolean("sync_notif_asked", false)) {
            prefs.edit().putBoolean("sync_notif_asked", true).apply()
            notifAsk.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        starting = false
        val token = if (res.resultCode == Activity.RESULT_OK) GoogleAuth.fromResult(context, res.data) else null
        if (token != null) Sync.signedIn(token) else Sync.signInFailed("Masuk dibatalkan atau izin tidak diberikan.")
    }
    val signIn = {
        val activity = context.findActivity()
        if (activity != null) {
            starting = true
            Sync.clearError()
            GoogleAuth.begin(
                activity,
                onScreen = { pi -> consent.launch(IntentSenderRequest.Builder(pi.intentSender).build()) },
                onToken = { t -> starting = false; Sync.signedIn(t) },
                onError = { m -> starting = false; Sync.signInFailed(m) },
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Cloud, contentDescription = null) },
        title = { Text("Sinkron Google Drive") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!st.on) {
                    Text(
                        "Catatan otomatis tersimpan di Google Drive dan muncul di HP atau tablet lain yang memakai " +
                            "WInote dengan akun Google yang sama. Buku, sampul, font, dan gambar dari ruang gambar ikut.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "WInote hanya memakai folder tersembunyi khusus WInote di Drive; berkas Drive yang lain tidak " +
                            "bisa dibuka.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (st.account.isNotBlank()) "Akun: ${st.account}" else "Akun Google tersambung",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (st.busy) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (st.total == 0) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                if (st.total > 0) "${minOf(st.done + 1, st.total)} dari ${st.total} · ${st.step}" else st.step.ifEmpty { "Sedang sinkron…" },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                            )
                        }
                        if (st.total > 0) {
                            LinearProgressIndicator(
                                progress = { st.done.toFloat() / st.total },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Text(
                            if (st.last > 0) "Terakhir: ${stampOf(st.last)} · ${st.summary}" else "Belum pernah sinkron",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (st.local >= 0 && st.remote >= 0) {
                        Text(
                            "Catatan dan gambar di perangkat ini: ${st.local} · di Google Drive: ${st.remote}" +
                                if (st.pending > 0) "\nBelum sama: ${st.pending} (disamakan otomatis)" else "",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text(
                        "Sinkron jalan sendiri: saat aplikasi dibuka, beberapa detik setelah berhenti menulis, saat " +
                            "catatan ditutup, dan saat aplikasi ditinggalkan; kemajuannya tampil di notifikasi. Bila satu " +
                            "catatan diubah di dua perangkat sebelum sempat sinkron, keduanya disimpan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (st.project.isNotEmpty()) {
                        Text(
                            "Proyek Google Cloud: ${st.project}. Jumlah di Google Drive harus sama di semua perangkat; " +
                                "bila berbeda, pastikan akun dan nomor proyek ini sama di perangkat lain.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                st.error?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                if (!st.on || st.needsSignIn) {
                    Button(onClick = signIn, enabled = !starting, modifier = Modifier.fillMaxWidth()) {
                        Text(if (st.needsSignIn) "Masuk lagi ke Google" else "Masuk dengan Google")
                    }
                } else {
                    OutlinedButton(onClick = { Sync.request(0, force = true) }, enabled = !st.busy, modifier = Modifier.fillMaxWidth()) {
                        Text("Sinkronkan sekarang")
                    }
                    TextButton(onClick = { confirmOff = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Matikan sinkron di perangkat ini")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
        dismissButton = {
            if (lic is id.hananote.data.License.State.Ok || lic is id.hananote.data.License.State.Trial) {
                TextButton(onClick = { showLicense = true }) { Text("Lisensi") }
            }
        },
    )

    if (showLicense) LicenseDialog { showLicense = false }
    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text("Matikan sinkron?") },
            text = {
                Text(
                    "Catatan di perangkat ini dan di Google Drive tetap ada. Perubahan berikutnya tidak lagi dikirim " +
                        "atau diterima sampai sinkron dinyalakan lagi.",
                )
            },
            confirmButton = { TextButton(onClick = { confirmOff = false; Sync.turnOff() }) { Text("Matikan") } },
            dismissButton = { TextButton(onClick = { confirmOff = false }) { Text("Batal") } },
        )
    }
}

private tailrec fun android.content.Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun stampOf(ms: Long): String = SimpleDateFormat("d MMM, HH.mm", Locale("id", "ID")).format(Date(ms))
