package id.hananote.ocr

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pindai lewat Google (Gemini): gambar dikirim ke server Google, jadi butuh internet. Cocok untuk tulisan Arab
 * (cetak maupun tulisan tangan), halaman campuran Arab + Latin, dan tulisan lain yang sulit bagi pembaca di HP.
 * Kunci API milik pengguna sendiri (dari aistudio.google.com/apikey), disimpan hanya di HP ini; tidak ada kunci
 * di kode atau di APK.
 */
object CloudOcr {
    /** Pesan siap tampil untuk pengguna. */
    class Error(message: String) : Exception(message)

    private const val PREFS = "ocr_awan"
    private const val KEY = "kunci_gemini"
    private const val BASE = "https://generativelanguage.googleapis.com/v1beta/models/"

    /** Dicoba berurutan; berikutnya dipakai bila model tidak ditemukan. */
    private val MODELS = listOf("gemini-3.8-flash", "gemini-3.6-flash", "gemini-2.5-flash")

    private const val PROMPT =
        "Salin SEMUA teks yang tampak pada gambar ini persis seperti tertulis, tanpa menerjemahkan, merangkum, " +
            "atau menambah komentar. Pertahankan huruf aslinya: teks Arab tetap huruf Arab lengkap dengan harakat " +
            "bila ada, teks Latin tetap Latin. Pertahankan urutan baca dan pemisahan baris. Bila ada beberapa " +
            "bagian (misalnya teks Arab lalu terjemahannya), pisahkan dengan satu baris kosong. Jangan memberi " +
            "judul, nomor, atau tanda kutip tambahan. Bila tidak ada teks sama sekali, balas dengan kosong."

    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(90, TimeUnit.SECONDS).build()
    }

    /** Uji: jawaban Google tiruan (JSON); bila diisi, tidak ada permintaan ke internet. */
    @Volatile var uji: String? = null

    fun key(ctx: Context): String = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()

    fun saveKey(ctx: Context, key: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, key.trim()).apply()
    }

    fun hasKey(ctx: Context) = key(ctx).isNotBlank()

    /** Diperkecil (sisi terpanjang ≤ 2400) dan dijadikan JPEG supaya unggahan ringan. */
    private fun jpeg(bmp: Bitmap): ByteArray {
        val s = 2400f / max(bmp.width, bmp.height)
        val small = if (s < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * s).roundToInt(), (bmp.height * s).roundToInt(), true) else bmp
        val out = ByteArrayOutputStream()
        small.compress(Bitmap.CompressFormat.JPEG, 88, out)
        if (small !== bmp) small.recycle()
        return out.toByteArray()
    }

    suspend fun recognize(ctx: Context, bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val key = key(ctx)
        if (key.isBlank()) throw Error("Kunci Google belum diisi.")
        uji?.let { return@withContext parse(it) }
        val body = JSONObject().put(
            "contents",
            JSONArray().put(
                JSONObject().put(
                    "parts",
                    JSONArray()
                        .put(JSONObject().put("text", PROMPT))
                        .put(
                            JSONObject().put(
                                "inline_data",
                                JSONObject().put("mime_type", "image/jpeg").put("data", Base64.encodeToString(jpeg(bitmap), Base64.NO_WRAP)),
                            ),
                        ),
                ),
            ),
        ).put("generationConfig", JSONObject().put("temperature", 0))
        val payload = body.toString().toRequestBody("application/json".toMediaType())
        var last: Error? = null
        for (model in MODELS) {
            val req = Request.Builder()
                .url("$BASE$model:generateContent")
                .header("x-goog-api-key", key)
                .post(payload)
                .build()
            val (code, text) = try {
                http.newCall(req).execute().use { it.code to it.body?.string().orEmpty() }
            } catch (e: java.io.IOException) {
                throw Error("Tidak bisa terhubung ke Google. Periksa internet, lalu coba lagi.")
            }
            when {
                code == 200 -> return@withContext parse(text)
                code == 404 -> { last = Error("Model $model tidak tersedia."); continue }
                code == 400 && text.contains("API key", true) -> throw Error("Kunci Google tidak valid. Periksa kunci di pengaturan pindai.")
                code == 401 || code == 403 -> throw Error("Kunci Google ditolak (kode $code). Periksa kuncinya atau izin API-nya.")
                code == 429 -> throw Error("Jatah pemakaian Google sedang habis. Tunggu sebentar, lalu coba lagi.")
                else -> throw Error("Google menjawab kode $code: ${message(text)}")
            }
        }
        throw last ?: Error("Tidak ada model Google yang bisa dipakai.")
    }

    private fun message(raw: String) = runCatching { JSONObject(raw).getJSONObject("error").getString("message") }.getOrDefault("").take(160)

    private fun parse(raw: String): String {
        val j = JSONObject(raw)
        val cands = j.optJSONArray("candidates")
        if (cands == null || cands.length() == 0) {
            val why = j.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            if (why.isNotEmpty()) throw Error("Google menolak membaca gambar ini ($why).")
            return ""
        }
        val parts = cands.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
        return sb.toString().trim()
            .removePrefix("```").removeSuffix("```").trim()
    }
}
