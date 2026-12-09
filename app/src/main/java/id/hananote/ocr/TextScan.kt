package id.hananote.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

/**
 * Pindai teks huruf Latin dari foto atau pindaian kamera, di perangkat (ML Kit, tanpa internet).
 * Huruf lain (Arab, Mandarin, dll.) dipindai lewat Google Lens ([openLens]), hasilnya ditempel ke halaman.
 */
object TextScan {
    private const val TAG = "WInoteOcr"

    enum class Script(val label: String) { LATIN("Huruf Latin") }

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


    /** Teks huruf Latin dari gambar. */
    suspend fun recognize(bitmap: Bitmap): String = latin(bitmap)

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

    /** Rapikan hasil bacaan: spasi ganda, baris kosong berlebih. */
    fun tidy(text: String): String = text.replace(Regex("[ \\t]+"), " ").replace(Regex("\n{3,}"), "\n\n").trim()

    fun log(msg: String) = Log.i(TAG, msg)

    /** Hasil [openLens]: Lens mandiri terbuka, aplikasi Google terbuka (Lens di ikon kamera), atau tidak ada keduanya. */
    enum class LensResult { LENS, GOOGLE, NONE }

    /**
     * Buka Google Lens. Tidak ada alamat resmi untuk langsung membuka kamera Lens, jadi: Lens mandiri bila terpasang;
     * bila tidak, aplikasi Google (Lens = ikon kamera di kolom cari).
     */
    fun openLens(ctx: Context): LensResult {
        fun launch(pkg: String): Boolean {
            val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching { ctx.startActivity(i) }.isSuccess
        }
        if (launch("com.google.ar.lens")) return LensResult.LENS
        if (launch("com.google.android.googlequicksearchbox")) return LensResult.GOOGLE
        return LensResult.NONE
    }
}
