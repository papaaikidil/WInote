package id.hananote.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pindai teks dari foto atau pindaian kamera, di perangkat (tanpa mengirim gambar ke mana pun).
 * Huruf Latin dibaca ML Kit; huruf Arab dibaca Tesseract dengan kamus tessdata_best yang diunduh sekali dari GitHub
 * (tesseract-ocr/tessdata_best, Apache-2.0) ke folder aplikasi.
 */
object TextScan {
    private const val TAG = "WInoteOcr"

    enum class Script(val label: String, val langs: List<String>) {
        LATIN("Huruf Latin", emptyList()),
        ARABIC("Huruf Arab", listOf("ara")),
        MIXED("Arab + Latin", listOf("ara", "ind")),
    }

    /** Perkiraan ukuran kamus (MB) untuk keterangan sebelum mengunduh. */
    private val SIZES = mapOf("ara" to 12, "ind" to 6)

    private fun dataDir(ctx: Context) = File(ctx.filesDir, "ocr")
    private fun tessFile(ctx: Context, lang: String) = File(File(dataDir(ctx), "tessdata"), "$lang.traineddata")

    /** Kamus yang belum ada di perangkat (kosong = siap dipakai tanpa internet). */
    fun missing(ctx: Context, script: Script): List<String> = script.langs.filter { !tessFile(ctx, it).let { f -> f.exists() && f.length() > 100_000 } }

    fun missingMb(ctx: Context, script: Script): Int = missing(ctx, script).sumOf { SIZES[it] ?: 10 }

    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    }

    /** Unduh kamus yang belum ada. [progress] menerima 0..1. */
    suspend fun ensureData(ctx: Context, script: Script, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val need = missing(ctx, script)
        need.forEachIndexed { i, lang ->
            val out = tessFile(ctx, lang)
            out.parentFile?.mkdirs()
            val tmp = File(out.parentFile, "$lang.traineddata.tmp")
            val req = Request.Builder().url("https://github.com/tesseract-ocr/tessdata_best/raw/main/$lang.traineddata").build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw java.io.IOException("Kamus $lang tidak bisa diunduh (${resp.code}).")
                val body = resp.body ?: throw java.io.IOException("Kamus $lang kosong.")
                val total = body.contentLength().takeIf { it > 0 } ?: ((SIZES[lang] ?: 10) * 1_000_000L)
                var got = 0L
                body.byteStream().use { inp ->
                    tmp.outputStream().use { o ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = inp.read(buf)
                            if (n < 0) break
                            o.write(buf, 0, n)
                            got += n
                            progress(((i + (got.toFloat() / total).coerceAtMost(1f)) / need.size))
                        }
                    }
                }
            }
            if (tmp.length() < 100_000) { tmp.delete(); throw java.io.IOException("Kamus $lang rusak.") }
            out.delete()
            tmp.renameTo(out)
        }
        progress(1f)
    }

    /** Baca gambar dari berkas/URI, diperkecil bila terlalu besar (sisi terpanjang [maxSide]). */
    fun loadBitmap(ctx: Context, uri: Uri, maxSide: Int = 3000): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (max(opts.outWidth, opts.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val bmp = ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        rotateByExif(ctx, uri, bmp)
    }.getOrNull()

    private fun rotateByExif(ctx: Context, uri: Uri, bmp: Bitmap): Bitmap {
        val deg = runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { s ->
                when (android.media.ExifInterface(s).getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL,
                )) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
        if (deg == 0) return bmp
        val m = android.graphics.Matrix().apply { postRotate(deg.toFloat()) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also { if (it !== bmp) bmp.recycle() }
    }

    /** Teks dari gambar. Untuk huruf Arab kamusnya harus sudah ada ([ensureData]). */
    suspend fun recognize(ctx: Context, bitmap: Bitmap, script: Script): String = when (script) {
        Script.LATIN -> latin(bitmap)
        else -> withContext(Dispatchers.Default) { tesseract(ctx, bitmap, script) }
    }

    private suspend fun latin(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        client.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { r ->
                // Satu blok = satu paragraf; baris di dalamnya dipisah ganti baris (digabung nanti bila diminta).
                val text = r.textBlocks.joinToString("\n\n") { b -> b.lines.joinToString("\n") { it.text } }
                client.close()
                cont.resume(text)
            }
            .addOnFailureListener { e -> client.close(); cont.resumeWithException(e) }
    }

    private fun tesseract(ctx: Context, bitmap: Bitmap, script: Script): String {
        val api = TessBaseAPI()
        try {
            if (!api.init(dataDir(ctx).path, script.langs.joinToString("+"), TessBaseAPI.OEM_LSTM_ONLY)) {
                throw IllegalStateException("Kamus huruf Arab belum siap.")
            }
            api.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            val img = prepare(bitmap)
            api.setImage(img)
            val out = api.getUTF8Text().orEmpty()
            if (img !== bitmap) img.recycle()
            return out.trim()
        } finally {
            api.recycle()
        }
    }

    /**
     * Gambar untuk Tesseract: abu-abu dengan kontras dinaikkan, dan diperbesar bila hurufnya kemungkinan kecil
     * (lebar kurang dari 1600 piksel).
     */
    private fun prepare(src: Bitmap): Bitmap {
        val k = if (src.width < 1600) 1600f / src.width else 1f
        val w = (src.width * k).roundToInt()
        val h = (src.height * k).roundToInt()
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        val gray = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.4f
        val t = (-0.5f * contrast + 0.5f) * 255f
        gray.postConcat(ColorMatrix(floatArrayOf(contrast, 0f, 0f, 0f, t, 0f, contrast, 0f, 0f, t, 0f, 0f, contrast, 0f, t, 0f, 0f, 0f, 1f, 0f)))
        val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(gray) }
        c.drawBitmap(src, null, android.graphics.Rect(0, 0, w, h), p)
        return out
    }

    /**
     * Gabungkan baris di dalam satu paragraf jadi satu baris (paragraf dipisah baris kosong). Kata yang terpotong
     * tanda hubung di ujung baris disambung lagi.
     */
    fun joinLines(text: String): String = text.split(Regex("\n\\s*\n")).joinToString("\n\n") { para ->
        val sb = StringBuilder()
        for (raw in para.split('\n')) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (sb.isEmpty()) sb.append(line)
            else if (sb.endsWith("-") && sb.length > 1 && sb[sb.length - 2].isLetter()) { sb.setLength(sb.length - 1); sb.append(line) }
            else sb.append(' ').append(line)
        }
        sb.toString()
    }.trim()

    /** Rapikan hasil Tesseract: spasi ganda, baris kosong berlebih. */
    fun tidy(text: String): String = text.replace(Regex("[ \\t]+"), " ").replace(Regex("\n{3,}"), "\n\n").trim()

    fun log(msg: String) = Log.i(TAG, msg)
}
