package id.hananote.ui

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Choreographer
import android.view.Surface
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import id.hananote.data.CrashLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Merekam presentasi yang sedang diputar menjadi video MP4, dengan suara mikrofon bila diizinkan.
 *
 * Yang direkam hanya isi presentasi: panggung kedua yang tidak terlihat (dibuat [makeStage], ikut pengendali yang
 * sama dengan layar) digambar ke permukaan perekam ±30 kali per detik. Menu, tombol, petunjuk, dan notifikasi tidak
 * ikut, dan perpindahan slide/langkah mengikuti presenter persis saat itu juga. Tanpa izin rekam layar.
 * Hasil disimpan di Galeri › Movies/WInote.
 */
class ShowRecorder(private val activity: ComponentActivity) {
    enum class State { IDLE, RECORDING, PAUSED, SAVING }

    var state by mutableStateOf(State.IDLE)
        private set
    var seconds by mutableIntStateOf(0)
        private set
    var withSound by mutableStateOf(false)
        private set
    /** Pesan sesudah menyimpan (ditampilkan beberapa detik) dan video terakhir untuk dibagikan. */
    var saved by mutableStateOf<String?>(null)
        private set
    private var savedUri: Uri? = null

    private var root: FrameLayout? = null
    private var title = "presentasi"
    private var makeStage: (() -> View)? = null
    private var sizeOf: (() -> View?)? = null

    private var rec: MediaRecorder? = null
    private var surface: Surface? = null
    private var stage: View? = null
    private var file: File? = null
    private var frames = 0
    private var lastFrame = 0L
    private var lastTick = 0L
    private var activeNanos = 0L
    private var hardware = true
    @Volatile private var screenChanged = true
    private val onScreenDraw = android.view.ViewTreeObserver.OnDrawListener { screenChanged = true }
    private val main = Handler(Looper.getMainLooper())

    private val askMic = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        begin(ok)
        if (!ok) Toast.makeText(activity, "Merekam tanpa suara (izin mikrofon tidak diberikan).", Toast.LENGTH_LONG).show()
    }

    private val tick = object : Choreographer.FrameCallback {
        override fun doFrame(t: Long) {
            when (state) {
                State.RECORDING -> {
                    if (lastTick != 0L) activeNanos += min(t - lastTick, 250_000_000L)
                    lastTick = t
                    seconds = (activeNanos / 1_000_000_000L).toInt()
                    // Gambar ulang hanya bila layar presentasi berubah (animasi, laser, ganti langkah, video kartu),
                    // paling jarang sekali per detik. Saat diam perekam hampir tidak bekerja, jadi tetap ringan.
                    val due = t - lastFrame >= FRAME_NS - 4_000_000L
                    if (lastFrame == 0L || (due && (screenChanged || t - lastFrame >= IDLE_NS))) {
                        screenChanged = false
                        lastFrame = t
                        drawFrame()
                    }
                }
                State.PAUSED -> { lastFrame = 0L; lastTick = 0L }
                else -> return
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** Dipanggil sekali sesudah layar presentasi dibuat. [sizeOf] = panggung di layar (ukuran video mengikutinya). */
    fun bind(root: FrameLayout, title: String, sizeOf: () -> View?, makeStage: () -> View) {
        this.root = root
        this.title = title
        this.sizeOf = sizeOf
        this.makeStage = makeStage
    }

    /** Tombol Rekam: minta izin mikrofon bila belum, lalu mulai. */
    fun request() {
        if (state != State.IDLE) return
        val granted = ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) begin(true) else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun begin(mic: Boolean) {
        if (state != State.IDLE) return
        val host = root ?: return
        val make = makeStage ?: return
        val ref = sizeOf?.invoke()
        val sw = ref?.width?.takeIf { it > 0 } ?: host.width
        val sh = ref?.height?.takeIf { it > 0 } ?: host.height
        val dir = File(activity.cacheDir, "rekaman").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "presentasi-${System.currentTimeMillis()}.mp4")
        // Coba resolusi setinggi 1080p dulu; bila perekam menolak, turun ke 720p, lalu tanpa suara.
        var r: MediaRecorder? = null
        var size = 0 to 0
        var sound = mic
        for ((pixels, useMic) in listOf(1920 * 1080 to mic, 1280 * 720 to mic, 1280 * 720 to false).distinct()) {
            size = videoSize(sw, sh, pixels)
            r = prepare(f, size.first, size.second, useMic)
            if (r != null) { sound = useMic; break }
        }
        if (r == null) {
            f.delete()
            Toast.makeText(activity, "Perekam video tidak tersedia di perangkat ini.", Toast.LENGTH_LONG).show()
            return
        }
        val s = r.surface
        val v = make()
        v.visibility = View.INVISIBLE
        host.addView(v, 0, FrameLayout.LayoutParams(size.first, size.second))
        screenChanged = true
        runCatching { host.viewTreeObserver.addOnDrawListener(onScreenDraw) }
        rec = r
        surface = s
        stage = v
        file = f
        frames = 0
        seconds = 0
        activeNanos = 0L
        lastFrame = 0L
        lastTick = 0L
        hardware = true
        withSound = sound
        saved = null
        state = State.RECORDING
        CrashLog.note("rekam presentasi ${size.first}x${size.second}${if (sound) " + suara" else ""}")
        Choreographer.getInstance().postFrameCallback(tick)
    }

    private fun prepare(f: File, w: Int, h: Int, mic: Boolean): MediaRecorder? {
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(activity) else MediaRecorder()
        return runCatching {
            if (mic) r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setOutputFile(f.absolutePath)
            r.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            r.setVideoSize(w, h)
            r.setVideoFrameRate(FPS)
            r.setVideoEncodingBitRate((w.toLong() * h * FPS / 8).toInt().coerceIn(2_000_000, 8_000_000))
            if (mic) {
                r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                r.setAudioChannels(1)
                r.setAudioSamplingRate(44_100)
                r.setAudioEncodingBitRate(96_000)
            }
            r.prepare()
            r.start()
            r
        }.getOrElse {
            runCatching { r.reset() }
            runCatching { r.release() }
            null
        }
    }

    private fun drawFrame() {
        val s = surface ?: return
        val v = stage ?: return
        if (v.width == 0 || v.height == 0) return
        val c = runCatching { if (hardware) s.lockHardwareCanvas() else s.lockCanvas(null) }.getOrElse {
            if (hardware) hardware = false
            return
        }
        try {
            c.drawColor(Color.BLACK)
            v.draw(c)
        } catch (_: Exception) {
        } finally {
            runCatching { s.unlockCanvasAndPost(c) }
        }
        frames++
    }

    fun pause() {
        if (state != State.RECORDING) return
        runCatching { rec?.pause() }
        state = State.PAUSED
    }

    fun resume() {
        if (state != State.PAUSED) return
        runCatching { rec?.resume() }
        lastFrame = 0L
        state = State.RECORDING
    }

    /** Berhenti dan simpan ke Galeri. Aman dipanggil saat layar presentasi ditutup. */
    fun stop() {
        if (state != State.RECORDING && state != State.PAUSED) return
        val wasPaused = state == State.PAUSED
        state = State.SAVING
        Choreographer.getInstance().removeFrameCallback(tick)
        runCatching { root?.viewTreeObserver?.removeOnDrawListener(onScreenDraw) }
        if (!wasPaused) drawFrame() // bingkai terakhir supaya video sampai ke akhir
        val r = rec
        val f = file
        val hadFrames = frames > 0
        rec = null
        surface = null
        file = null
        stage?.let { root?.removeView(it) }
        stage = null
        val stopped = runCatching {
            if (wasPaused) r?.resume()
            r?.stop()
        }.isSuccess
        runCatching { r?.release() }
        if (!stopped || !hadFrames || f == null || !f.exists()) {
            f?.delete()
            state = State.IDLE
            Toast.makeText(activity, "Rekaman terlalu pendek atau gagal disimpan.", Toast.LENGTH_LONG).show()
            return
        }
        val name = "${safeName(title)}-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}.mp4"
        Thread {
            val (msg, uri) = runCatching { store(f, name) }.getOrElse { "Video gagal disimpan\n${it.message.orEmpty()}" to null }
            f.delete()
            main.post {
                state = State.IDLE
                savedUri = uri
                saved = msg
                main.postDelayed({ if (saved == msg) saved = null }, 8000L)
            }
        }.start()
    }

    private fun store(f: File, name: String): Pair<String, Uri?> {
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = activity.applicationContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/WInote")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: error("Galeri menolak")
            resolver.openOutputStream(uri)?.use { out -> f.inputStream().use { it.copyTo(out) } } ?: error("Galeri menolak")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return "Video tersimpan\nGaleri › Movies/WInote" to uri
        }
        val dir = activity.applicationContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: error("Penyimpanan tidak tersedia")
        val out = File(dir, name)
        f.copyTo(out, overwrite = true)
        return "Video tersimpan\n${out.absolutePath}" to null
    }

    fun share() {
        val uri = savedUri ?: return
        val send = Intent(Intent.ACTION_SEND)
            .setType("video/mp4")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { activity.startActivity(Intent.createChooser(send, "Bagikan video")) }
        saved = null
    }

    fun dismissSaved() { saved = null }

    /** Tanda rekam di layar (tidak ikut ke video): titik merah, waktu, jeda/lanjut, berhenti; lalu pesan tersimpan. */
    @Composable
    fun Badge(modifier: Modifier = Modifier) {
        Box(modifier) {
            val st = state
            AnimatedVisibility(st == State.RECORDING || st == State.PAUSED || st == State.SAVING, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    Modifier.background(ComposeColor(0xE616171A), RoundedCornerShape(50)).padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).background(if (st == State.RECORDING) ComposeColor(0xFFFF4D4F) else ComposeColor(0xFF9AA0AE), CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when (st) {
                            State.SAVING -> "Menyimpan…"
                            State.PAUSED -> "Jeda ${clock(seconds)}"
                            else -> "Merekam ${clock(seconds)}"
                        } + if (withSound || st == State.SAVING) "" else " · tanpa suara",
                        color = ComposeColor.White,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    if (st != State.SAVING) {
                        if (st == State.PAUSED) {
                            IconButton(onClick = { resume() }) { Icon(Icons.Filled.PlayArrow, contentDescription = "Lanjut merekam", tint = ComposeColor.White) }
                        } else {
                            IconButton(onClick = { pause() }) { Icon(Icons.Filled.Pause, contentDescription = "Jeda rekaman", tint = ComposeColor.White) }
                        }
                        IconButton(onClick = { stop() }) { Icon(Icons.Filled.Stop, contentDescription = "Berhenti dan simpan video", tint = ComposeColor(0xFFFF6B6B)) }
                    } else {
                        Spacer(Modifier.width(12.dp))
                    }
                }
            }
            val msg = saved
            AnimatedVisibility(st == State.IDLE && msg != null, enter = fadeIn(), exit = fadeOut()) {
                // Ringkas untuk layar HP: ikon, dua baris pendek (judul + tempat simpan), Bagikan, tutup. Teks yang
                // terlalu panjang dipotong, tombolnya tidak pernah terjepit.
                val lines = (msg ?: "").split('\n', limit = 2)
                val ok = savedUri != null || lines[0].startsWith("Video tersimpan")
                Row(
                    Modifier.widthIn(max = 380.dp)
                        .background(ComposeColor(0xE616171A), RoundedCornerShape(18.dp))
                        .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline, contentDescription = null,
                        tint = if (ok) ComposeColor(0xFF5BD08A) else ComposeColor(0xFFFF6B6B), modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f, fill = false).padding(vertical = 4.dp)) {
                        Text(lines[0], color = ComposeColor.White, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (lines.size > 1 && lines[1].isNotBlank()) {
                            Text(lines[1], color = ComposeColor(0xFFB8BCC6), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (savedUri != null) {
                        TextButton(onClick = { share() }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                            Icon(Icons.Filled.Share, contentDescription = null, tint = ComposeColor(0xFF9CC2FF), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Bagikan", color = ComposeColor(0xFF9CC2FF), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                        }
                    }
                    IconButton(onClick = { dismissSaved() }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup pesan", tint = ComposeColor(0xFFDADCE2), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    /** Tombol untuk bilah menu presentasi. */
    @Composable
    fun MenuButton(onClick: () -> Unit = {}) {
        if (state == State.IDLE) {
            IconButton(onClick = { request(); onClick() }) {
                Icon(Icons.Filled.FiberManualRecord, contentDescription = "Rekam video presentasi", tint = ComposeColor(0xFFFF4D4F))
            }
        }
    }

    companion object {
        private const val FPS = 30
        private const val FRAME_NS = 1_000_000_000L / FPS
        private const val IDLE_NS = 1_000_000_000L

        /** Ukuran video mengikuti bentuk layar, paling banyak [pixels] titik, kelipatan 16. */
        fun videoSize(sw: Int, sh: Int, pixels: Int): Pair<Int, Int> {
            val w0 = max(sw, 16).toFloat()
            val h0 = max(sh, 16).toFloat()
            val k = min(1f, min(1920f / max(w0, h0), sqrt(pixels / (w0 * h0))))
            val w = ((w0 * k).toInt() / 16 * 16).coerceAtLeast(320)
            val h = ((h0 * k).toInt() / 16 * 16).coerceAtLeast(240)
            return w to h
        }

        fun clock(s: Int): String = "%d:%02d".format(s / 60, s % 60)

        private fun safeName(t: String): String =
            t.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().replace(Regex("\\s+"), "-").take(40).ifEmpty { "presentasi" }
    }
}
