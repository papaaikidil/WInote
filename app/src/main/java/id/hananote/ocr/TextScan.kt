package id.hananote.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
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

    /** Teks dari gambar. Untuk huruf Arab kamusnya harus sudah ada ([ensureData]). [onLine] = baris ke-i dari n. */
    suspend fun recognize(ctx: Context, bitmap: Bitmap, script: Script, onLine: (Int, Int) -> Unit = { _, _ -> }): String = when (script) {
        Script.LATIN -> latin(bitmap)
        else -> withContext(Dispatchers.Default) { tesseract(ctx, bitmap, script, onLine) }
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

    /**
     * Huruf Arab: baris-baris dicari sendiri (proyeksi mendatar), lalu tiap baris dibaca Tesseract sebagai satu baris.
     * Pencari baris bawaan Tesseract kadang melewatkan baris Arab, dan pembacanya peka terhadap ukuran huruf, jadi
     * tiap baris dicoba di beberapa ukuran sampai terbaca yakin.
     */
    private fun tesseract(ctx: Context, bitmap: Bitmap, script: Script, onLine: (Int, Int) -> Unit): String {
        val api = TessBaseAPI()
        try {
            if (!api.init(dataDir(ctx).path, script.langs.joinToString("+"), TessBaseAPI.OEM_LSTM_ONLY)) {
                throw IllegalStateException("Kamus huruf Arab belum siap.")
            }
            val lines = findLines(bitmap)
            if (lines.isEmpty()) return ""
            log("${lines.size} baris")
            api.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_LINE
            val out = StringBuilder()
            val gaps = lines.zipWithNext { p, q -> q.top - p.bottom }.sorted()
            val medGap = gaps.getOrNull(gaps.size / 2) ?: 0
            lines.forEachIndexed { i, ln ->
                onLine(i + 1, lines.size)
                val text = readLine(api, bitmap, ln)
                if (text.isBlank()) return@forEachIndexed
                if (out.isNotEmpty()) {
                    val gap = ln.top - lines[i - 1].bottom
                    out.append(if (gaps.size >= 2 && gap > max(medGap * 1.8f, ln.height() * 0.9f)) "\n\n" else "\n")
                }
                out.append(text)
            }
            return out.toString().trim()
        } finally {
            api.recycle()
        }
    }

    /** Satu baris: dicoba dengan tinggi baris 40, 30, 54, lalu 24 piksel; yang pertama yakin (≥ 60) dipakai. */
    private fun readLine(api: TessBaseAPI, src: Bitmap, r: android.graphics.Rect): String {
        val h = r.height().coerceAtLeast(1)
        val padY = (h * 0.25f).roundToInt()
        val padX = (h * 0.6f).roundToInt()
        val crop = android.graphics.Rect(
            (r.left - padX).coerceAtLeast(0), (r.top - padY).coerceAtLeast(0),
            (r.right + padX).coerceAtMost(src.width), (r.bottom + padY).coerceAtMost(src.height),
        )
        if (crop.width() < 4 || crop.height() < 4) return ""
        var best = ""
        var bestConf = -1
        for (target in intArrayOf(40, 30, 54, 24)) {
            val k = (target.toFloat() / h).coerceIn(0.2f, 4f)
            val w = max(1, (crop.width() * k).roundToInt())
            val hh = max(1, (crop.height() * k).roundToInt())
            val img = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888)
            Canvas(img).apply {
                drawColor(Color.WHITE)
                drawBitmap(src, crop, android.graphics.Rect(0, 0, w, hh), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            api.setImage(img)
            val text = api.getUTF8Text().orEmpty().replace('\n', ' ').trim()
            val conf = if (text.isBlank()) 0 else api.meanConfidence()
            api.clear()
            img.recycle()
            if (conf > bestConf && text.isNotBlank()) { best = text; bestConf = conf }
            if (conf >= 60) break
        }
        return if (bestConf >= 30) best else ""
    }

    /**
     * Letak baris teks di gambar: piksel gelap (ambang Otsu) dihitung per baris piksel pada salinan kecil; pita
     * berturut-turut = baris. Pita tipis (titik, harakat) dan celah kecil digabung ke baris terdekat.
     */
    private fun findLines(src: Bitmap): List<android.graphics.Rect> {
        val k = minOf(1f, 1400f / src.width)
        val small = if (k < 1f) Bitmap.createScaledBitmap(src, max(1, (src.width * k).roundToInt()), max(1, (src.height * k).roundToInt()), true) else src
        val w = small.width
        val h = small.height
        val gray = IntArray(w * h)
        small.getPixels(gray, 0, w, 0, 0, w, h)
        if (small !== src) small.recycle()
        val hist = IntArray(256)
        for (i in gray.indices) {
            val c = gray[i]
            val l = (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
            gray[i] = l
            hist[l]++
        }
        val thr = otsu(hist, gray.size)
        val rowInk = IntArray(h)
        val rowMin = IntArray(h) { w }
        val rowMax = IntArray(h) { -1 }
        for (y in 0 until h) {
            var n = 0
            val o = y * w
            for (x in 0 until w) if (gray[o + x] < thr) {
                n++
                if (x < rowMin[y]) rowMin[y] = x
                if (x > rowMax[y]) rowMax[y] = x
            }
            rowInk[y] = n
        }
        val noise = max(1, (w * 0.001f).roundToInt())
        val bands = ArrayList<IntArray>()
        var start = -1
        for (y in 0..h) {
            val on = y < h && rowInk[y] > noise
            if (on && start < 0) start = y
            if (!on && start >= 0) { bands.add(intArrayOf(start, y)); start = -1 }
        }
        if (bands.isEmpty()) return emptyList()
        val heights = bands.map { it[1] - it[0] }.sorted()
        val med = heights[heights.size / 2].coerceAtLeast(2)
        // Gabung berulang sampai tidak ada lagi yang perlu digabung.
        var cur: List<IntArray> = bands
        while (true) {
            val merged = ArrayList<IntArray>()
            for (b in cur) {
                val last = merged.lastOrNull()
                if (last != null && (b[0] - last[1] < med * 0.25f || b[1] - b[0] < med * 0.45f || last[1] - last[0] < med * 0.45f)) {
                    last[1] = b[1]
                } else merged.add(intArrayOf(b[0], b[1]))
            }
            if (merged.size == cur.size) { cur = merged; break }
            cur = merged
        }
        return cur.filter { it[1] - it[0] >= max(3, med / 3) }.map { b ->
            var x0 = w
            var x1 = -1
            for (y in b[0] until b[1]) { if (rowMin[y] < x0) x0 = rowMin[y]; if (rowMax[y] > x1) x1 = rowMax[y] }
            android.graphics.Rect(
                (x0 / k).roundToInt(), (b[0] / k).roundToInt(),
                ((x1 + 1) / k).roundToInt().coerceAtMost(src.width), (b[1] / k).roundToInt().coerceAtMost(src.height),
            )
        }
    }

    private fun otsu(hist: IntArray, total: Int): Int {
        var sumAll = 0.0
        for (i in 0 until 256) sumAll += i * hist[i].toDouble()
        var sumB = 0.0
        var wB = 0.0
        var best = 0.0
        var thr = 128
        for (t in 0 until 256) {
            wB += hist[t]
            if (wB == 0.0) continue
            val wF = total - wB
            if (wF <= 0.0) break
            sumB += t * hist[t].toDouble()
            val mB = sumB / wB
            val mF = (sumAll - sumB) / wF
            val v = wB * wF * (mB - mF) * (mB - mF)
            if (v > best) { best = v; thr = t }
        }
        return thr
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
