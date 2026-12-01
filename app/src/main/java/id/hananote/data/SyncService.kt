package id.hananote.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import id.hananote.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Menjaga WInote tetap hidup selama sinkron berjalan, juga saat aplikasi ditinggalkan (tanpa ini, sistem seperti
 * HyperOS membekukan aplikasi di latar dan unggahan berhenti di tengah jalan). Menampilkan notifikasi kemajuan,
 * lalu berhenti sendiri begitu sinkron selesai.
 */
class SyncService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watch: Job? = null
    private var foreground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!foreground) {
            foreground = runCatching {
                ServiceCompat.startForeground(
                    this, ID, build(Sync.state.value),
                    if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
                )
                true
            }.getOrElse {
                // Tidak diizinkan sistem (misalnya sudah lama di latar): sinkron tetap jalan, hanya tanpa penjaga.
                Log.w("WInoteSync", "layanan latar tidak diizinkan: ${it.message}")
                false
            }
        }
        if (watch == null) watch = scope.launch {
            Sync.state.collectLatest { st ->
                if (st.busy) {
                    if (foreground) runCatching { NotificationManagerCompat.from(this@SyncService).notify(ID, build(st)) }
                } else {
                    // Sinkron berikutnya sering langsung menyusul: tunggu sebentar sebelum berhenti.
                    delay(2_000)
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun build(st: Sync.State): android.app.Notification {
        channel(this)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = when {
            st.total > 0 -> "${minOf(st.done + 1, st.total)} dari ${st.total} · ${st.step}"
            st.step.isNotEmpty() -> st.step
            else -> "Menyamakan catatan dengan Google Drive…"
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Sinkron WInote")
            .setContentText(text)
            .setProgress(st.total, st.done, st.total == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    /** Android 15: batas waktu layanan sinkron di latar habis. Berhenti; sisanya dilanjutkan saat aplikasi dibuka. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        if (foreground) runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    companion object {
        private const val ID = 4107
        private const val CHANNEL = "sinkron"

        private fun channel(ctx: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL) != null) return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Sinkron Google Drive", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Kemajuan saat catatan dikirim ke atau diterima dari Google Drive"
                    setShowBadge(false)
                },
            )
        }

        /** Mulai penjaga (dipanggil saat sinkron dimulai). Bila sistem tidak mengizinkan, sinkron jalan tanpa penjaga. */
        fun start(ctx: Context) {
            runCatching { ctx.startService(Intent(ctx, SyncService::class.java)) }
                .onFailure { Log.w("WInoteSync", "layanan tidak bisa dimulai: ${it.message}") }
        }
    }
}
