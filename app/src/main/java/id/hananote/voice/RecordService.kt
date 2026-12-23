package id.hananote.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

/**
 * Berjalan selama merekam: tanpa layanan ini Android membungkam mikrofon begitu layar mati atau aplikasi ditinggalkan.
 */
class RecordService : Service() {
    private var lock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Rekaman suara", NotificationManager.IMPORTANCE_LOW))
        val open = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val note = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("WInote sedang merekam")
            .setContentText("Ketuk untuk kembali dan menyelesaikan rekaman.")
            .setContentIntent(open)
            .setOngoing(true)
            .setUsesChronometer(true)
            .build()
        runCatching {
            if (Build.VERSION.SDK_INT >= 30) startForeground(ID, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            else startForeground(ID, note)
        }.onFailure { stopSelf(); return START_NOT_STICKY }
        if (lock == null) {
            lock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "winote:rekam")
                .apply { acquire(6 * 60 * 60 * 1000L) }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        lock?.takeIf { it.isHeld }?.release()
        lock = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "rekaman"
        private const val ID = 4207

        fun start(c: Context) {
            runCatching { c.startForegroundService(Intent(c, RecordService::class.java)) }
        }

        fun stop(c: Context) {
            runCatching { c.stopService(Intent(c, RecordService::class.java)) }
        }
    }
}
