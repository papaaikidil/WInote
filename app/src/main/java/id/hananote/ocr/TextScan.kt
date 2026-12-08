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

    /** Uji: potongan baris yang dibaca disimpan di sini. */
    @Volatile var debugDir: File? = null

    enum class Script(val label: String, val langs: List<String>) {
        LATIN("Huruf Latin", emptyList()),
        ARABIC("Huruf Arab", listOf("ara")),
        MIXED("Arab + Latin", listOf("ara")),
        QURAN("Ayat Al-Qur'an", listOf("ara")),
        CLOUD("Google (internet)", emptyList()),
    }

    /** Pilihan yang tampil di dialog. ARABIC dan MIXED (Tesseract) tidak ditawarkan lagi; diganti CLOUD. */
    val CHOICES = listOf(Script.LATIN, Script.CLOUD, Script.QURAN)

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
        Script.CLOUD -> CloudOcr.recognize(ctx, bitmap)
        else -> tesseract(ctx, bitmap, script, onLine)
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
     * Huruf Arab: baris-baris dicari sendiri (lihat [findLines]), lalu tiap baris dipotong dan diperbesar/diperkecil
     * sampai jarak antarbaris ±150 piksel. Gambar kecil (mis. tangkapan layar 750 piksel) jadi ikut diperbesar.
     * Potongan dibaca sebagai satu blok; baris harakat yang terbaca sebagai baris tersendiri (sedikit huruf, tidak
     * yakin) dibuang, baris teksnya dipakai.
     */
    private suspend fun tesseract(ctx: Context, bitmap: Bitmap, script: Script, onLine: (Int, Int) -> Unit): String {
        val api = TessBaseAPI()
        try {
            if (!withContext(Dispatchers.Default) { api.init(dataDir(ctx).path, script.langs.joinToString("+"), TessBaseAPI.OEM_LSTM_ONLY) }) {
                throw IllegalStateException("Kamus huruf Arab belum siap.")
            }
            val found = withContext(Dispatchers.Default) { findLines(bitmap) }
            val lines = found.lines
            if (lines.isEmpty()) return ""
            log("${lines.size} baris, jarak ${found.pitch}")
            val out = StringBuilder()
            val gaps = lines.zipWithNext { p, q -> q.ink.top - p.ink.bottom }.sorted()
            val medGap = gaps.getOrNull(gaps.size / 2) ?: 0
            var prev: Band? = null
            lines.forEachIndexed { i, ln ->
                onLine(i + 1, lines.size)
                // Halaman campuran: baris berhuruf Latin dibaca ML Kit (kamus Arab hanya menghasilkan sampah di sana).
                val text = (if (script != Script.QURAN) latinBand(bitmap, ln, found.pitch) else null)
                    ?: withContext(Dispatchers.Default) { readBand(api, bitmap, ln, found.pitch, i) }
                if (text.isBlank()) return@forEachIndexed
                val p = prev
                if (p != null && out.isNotEmpty()) {
                    val gap = ln.ink.top - p.ink.bottom
                    out.append(if (gaps.size >= 2 && gap > max(medGap * 1.8f, ln.ink.height() * 0.9f) && gap > found.pitch * 0.6f) "\n\n" else "\n")
                }
                out.append(text)
                prev = ln
            }
            return out.toString().trim()
        } finally {
            api.recycle()
        }
    }

    /**
     * Satu pita baris: diskalakan agar jarak antarbaris ±150 piksel. Dibaca sebagai blok (harakat yang terbaca
     * sebagai baris sendiri bisa dibuang); bila kurang yakin, dicoba sebagai satu baris lalu sebagai blok di ukuran
     * 110, dan bila masih kosong, sebagai satu baris di ukuran 80 dan 55. Dari baris-baris yang dikenali Tesseract, yang terbanyak hurufnya × keyakinannya dipakai, ditambah baris lain
     * yang sama panjang dan yakin (bila satu pita ternyata berisi dua baris).
     */
    private fun readBand(api: TessBaseAPI, src: Bitmap, b: Band, pitch: Int, index: Int): String {
        val padY = (pitch * 0.2f).roundToInt()
        val padX = (pitch * 0.5f).roundToInt()
        val crop = android.graphics.Rect(
            (b.ink.left - padX).coerceAtLeast(0), (b.cut.top - padY).coerceAtLeast(0),
            (b.ink.right + padX).coerceAtMost(src.width), (b.cut.bottom + padY).coerceAtMost(src.height),
        )
        if (crop.width() < 4 || crop.height() < 4) return ""
        var best = ""
        var bestScore = 0f
        var bestConf = 0f
        val block = TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK
        val line = TessBaseAPI.PageSegMode.PSM_SINGLE_LINE
        // Ukuran kecil hanya bila belum ada yang terbaca: Tesseract di Android kadang tidak membaca baris besar sama
        // sekali (gambar yang sama terbaca di ukuran kecil).
        for ((target, psm) in listOf(150 to block, 150 to line, 110 to block, 80 to line, 55 to line)) {
            if (target < 110 && best.isNotEmpty()) break
            api.pageSegMode = psm
            val k = minOf(target.toFloat() / pitch, 5000f / crop.width(), 4f).coerceAtLeast(0.25f)
            val w = max(1, (crop.width() * k).roundToInt())
            val hh = max(1, (crop.height() * k).roundToInt())
            val img = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888)
            Canvas(img).apply {
                drawColor(Color.WHITE)
                drawBitmap(src, crop, android.graphics.Rect(0, 0, w, hh), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            debugDir?.let { d ->
                runCatching { File(d, "pita-${index + 1}-$target-${if (psm == block) "blok" else "baris"}.png").outputStream().use { img.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            }
            api.setImage(img)
            val full = api.getUTF8Text().orEmpty().trim()
            val mean = api.meanConfidence()
            val lines = ArrayList<Triple<String, Float, Int>>()
            api.resultIterator?.let { ri ->
                try {
                    ri.begin()
                    do {
                        val t = ri.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)?.replace('\n', ' ')?.trim().orEmpty()
                        if (t.isNotEmpty()) lines.add(Triple(t, ri.confidence(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE), t.count { c -> c.isLetter() }))
                    } while (ri.next(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE))
                } finally {
                    ri.delete()
                }
            }
            // Bila penelusur baris tidak memberi apa-apa padahal ada teks, pakai teks utuhnya.
            if (lines.isEmpty() && full.isNotEmpty()) {
                full.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.forEach { t -> lines.add(Triple(t, mean.toFloat(), t.count { c -> c.isLetter() })) }
            }
            api.clear()
            img.recycle()
            val top = lines.maxByOrNull { it.second * it.third }
            log("baris ${index + 1} [${crop.left},${crop.top},${crop.right},${crop.bottom}] ×${"%.2f".format(k)} ${if (psm == block) "blok" else "baris"}: ${full.length} huruf utuh (yakin $mean), ${lines.size} baris, terbaik yakin ${top?.second?.roundToInt()}, ${top?.third} huruf")
            if (top == null) continue
            val keep = lines.filter { it === top || (it.third >= top.third * 0.5f && it.second >= 50f) }
            val score = keep.sumOf { (it.second * it.third).toDouble() }.toFloat()
            if (score > bestScore) {
                bestScore = score
                bestConf = top.second
                best = keep.joinToString(" ") { it.first }
                if (top.third < 3) best = ""
            }
            if (top.second >= 75f) break
        }
        return if (bestConf >= 25f) best else ""
    }

    /**
     * Baris yang berhuruf Latin: dibaca ML Kit; dianggap Latin bila hampir semua huruf hasilnya Latin dan cukup
     * panjang (baris Arab hanya menghasilkan sedikit huruf acak). Null = bukan baris Latin.
     */
    private suspend fun latinBand(src: Bitmap, b: Band, pitch: Int): String? {
        val padY = (pitch * 0.2f).roundToInt()
        val padX = (pitch * 0.5f).roundToInt()
        val r = android.graphics.Rect(
            (b.ink.left - padX).coerceAtLeast(0), (b.cut.top - padY).coerceAtLeast(0),
            (b.ink.right + padX).coerceAtMost(src.width), (b.cut.bottom + padY).coerceAtMost(src.height),
        )
        if (r.width() < 8 || r.height() < 8) return null
        val crop = Bitmap.createBitmap(src, r.left, r.top, r.width(), r.height())
        val text = try {
            latin(crop).replace('\n', ' ').trim()
        } catch (e: Exception) {
            ""
        } finally {
            crop.recycle()
        }
        val letters = text.count { it.isLetter() }
        val latinLetters = text.count { it in 'a'..'z' || it in 'A'..'Z' || it in '\u00C0'..'\u024F' }
        val ok = letters >= 8 && latinLetters >= 0.85f * letters
        log("baris Latin? $ok (${latinLetters}/$letters huruf): ${text.take(40)}")
        return if (ok) text else null
    }

    /** Satu baris: [cut] = batas potong (antara dua baris), [ink] = bagian yang bertinta. */
    private class Band(val cut: android.graphics.Rect, val ink: android.graphics.Rect)

    private class Lines(val lines: List<Band>, val pitch: Int)

    /**
     * Letak baris teks. Piksel gelap (ambang Otsu) dihitung per baris piksel pada salinan kecil. Jarak antarbaris
     * dicari dari autokorelasi profil itu, lalu tiap puncak tinta = satu baris, dipotong di titik tersepi di antara
     * dua puncak. Cara ini tahan terhadap harakat dan tanda waqaf yang mengisi celah antarbaris (mushaf).
     * Bila jaraknya tidak jelas (mis. hanya satu baris), dipakai cara lama: pita bertinta berturut-turut.
     */
    private fun findLines(src: Bitmap): Lines {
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
        for (y in 0 until h) {
            var n = 0
            val o = y * w
            for (x in 0 until w) if (gray[o + x] < thr) n++
            rowInk[y] = n
        }
        val noise = max(1, (w * 0.001f).roundToInt())
        fun toBand(t: Int, b: Int): Band? {
            // Bagian bertinta di dalam pita (untuk lebar potongan dan celah paragraf).
            var y0 = t
            while (y0 < b && rowInk[y0] <= noise) y0++
            var y1 = b - 1
            while (y1 > y0 && rowInk[y1] <= noise) y1--
            if (y0 >= b) return null
            var x0 = w
            var x1 = -1
            for (y in y0..y1) {
                val o = y * w
                for (x in 0 until w) if (gray[o + x] < thr) { if (x < x0) x0 = x; if (x > x1) x1 = x; }
            }
            if (x1 < 0) return null
            fun sx(v: Int) = (v / k).roundToInt().coerceIn(0, src.width)
            fun sy(v: Int) = (v / k).roundToInt().coerceIn(0, src.height)
            return Band(
                android.graphics.Rect(0, sy(t), src.width, sy(b)),
                android.graphics.Rect(sx(x0), sy(y0), sx(x1 + 1), sy(y1 + 1)),
            )
        }
        // Profil dihaluskan, lalu autokorelasi untuk jarak antarbaris.
        val r = 2
        val sm = FloatArray(h) { y ->
            var s = 0
            val a = max(0, y - r)
            val b = minOf(h, y + r + 1)
            for (j in a until b) s += rowInk[j]
            s.toFloat() / (b - a)
        }
        val mean = sm.average().toFloat()
        val dev = FloatArray(h) { sm[it] - mean }
        val maxLag = h / 2
        val ac = FloatArray(maxLag)
        for (lag in 0 until maxLag) {
            var s = 0.0
            for (y in 0 until h - lag) s += dev[y] * dev[y + lag]
            ac[lag] = (s / (h - lag)).toFloat()
        }
        var bestAc = 0f
        for (lag in 8 until maxLag) if (ac[lag] > bestAc) bestAc = ac[lag]
        var pitch = -1
        for (lag in 8 until maxLag - 1) {
            if (ac[lag] > ac[lag - 1] && ac[lag] >= ac[lag + 1] && ac[lag] > 0.5f * bestAc) { pitch = lag; break }
        }
        if (pitch > 0 && ac[0] > 0f && ac[pitch] >= 0.3f * ac[0]) {
            val mx = sm.maxOrNull() ?: 0f
            val win = max(2, (pitch * 0.35f).roundToInt())
            val peaks = ArrayList<Int>()
            for (y in 0 until h) {
                if (sm[y] < 0.12f * mx) continue
                var isMax = true
                for (j in max(0, y - win) until minOf(h, y + win + 1)) if (sm[j] > sm[y]) { isMax = false; break }
                if (!isMax) continue
                if (peaks.isNotEmpty() && y - peaks.last() < pitch * 0.6f) {
                    if (sm[y] > sm[peaks.last()]) peaks[peaks.size - 1] = y
                } else peaks.add(y)
            }
            if (peaks.size >= 2) {
                val cuts = peaks.zipWithNext { a, b ->
                    var m = Int.MAX_VALUE
                    for (y in a until b) if (rowInk[y] < m) m = rowInk[y]
                    val idx = (a until b).filter { rowInk[it] == m }
                    idx[idx.size / 2]
                }
                val bands = peaks.indices.mapNotNull { i ->
                    var t = if (i > 0) cuts[i - 1] else peaks[i]
                    if (i == 0) { val lim = max(0, (peaks[i] - pitch * 1.0f).roundToInt()); while (t > lim && rowInk[t - 1] > noise) t-- }
                    var b = if (i < cuts.size) cuts[i] else peaks[i]
                    if (i == peaks.size - 1) { val lim = minOf(h, (peaks[i] + pitch * 1.0f).roundToInt()); while (b < lim && rowInk[b] > noise) b++ }
                    if (i == 0) t = max(0, minOf(t, (peaks[i] - pitch * 0.5f).roundToInt()))
                    if (i == peaks.size - 1) b = minOf(h, max(b, (peaks[i] + pitch * 0.5f).roundToInt()))
                    toBand(t, b)
                }
                return Lines(bands, max(8, (pitch / k).roundToInt()))
            }
        }
        // Cara lama: pita bertinta berturut-turut, pita tipis (titik, harakat) dan celah kecil digabung.
        val runs = ArrayList<IntArray>()
        var start = -1
        for (y in 0..h) {
            val on = y < h && rowInk[y] > noise
            if (on && start < 0) start = y
            if (!on && start >= 0) { runs.add(intArrayOf(start, y)); start = -1 }
        }
        if (runs.isEmpty()) return Lines(emptyList(), 40)
        val heights = runs.map { it[1] - it[0] }.sorted()
        val med = heights[heights.size / 2].coerceAtLeast(2)
        var cur: List<IntArray> = runs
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
        val kept = cur.filter { it[1] - it[0] >= max(3, med / 3) }
        val hs = kept.map { it[1] - it[0] }.sorted()
        val lineH = hs.getOrNull(hs.size / 2) ?: med
        return Lines(kept.mapNotNull { toBand(it[0], it[1]) }, max(8, (lineH / k).roundToInt()))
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
