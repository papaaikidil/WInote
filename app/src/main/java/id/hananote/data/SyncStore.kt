package id.hananote.data

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import okio.buffer
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** Satu berkas di penyimpanan awan. [md5] berubah setiap isinya berubah. */
data class RemoteFile(val id: String, val name: String, val md5: String, val size: Long, val modified: Long)

/** Penyimpanan awan untuk sinkronisasi: Google Drive (folder data aplikasi), atau folder lokal untuk uji. */
interface RemoteStore {
    fun list(): List<RemoteFile>
    /** Unggah berkas [src] sebagai [name]; [existing] = id berkas lama yang diganti, atau null untuk berkas baru. */
    fun putFile(name: String, existing: String?, mime: String, src: File): RemoteFile
    fun putText(name: String, existing: String?, text: String): RemoteFile
    fun getFile(id: String, dst: File)
    fun getText(id: String): String
    fun delete(id: String)
}

/** Izin Google tidak ada atau kedaluwarsa: perlu masuk lagi. */
class SyncAuthException(message: String) : Exception(message)

/** Galat dari Google Drive dengan penjelasan yang bisa dibaca. */
open class SyncRemoteException(message: String) : IOException(message)

/** 416: byte awal yang diminta sudah melewati ujung berkas (unduhan sebenarnya sudah lengkap). */
class SyncRangeException : SyncRemoteException("Rentang unduhan di luar berkas.")

private fun md5Of(f: File): String {
    val md = MessageDigest.getInstance("MD5")
    f.inputStream().use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

/**
 * Penyimpanan awan tiruan di folder lokal, untuk uji di emulator (tanpa akun Google): dua "perangkat" (folder data
 * yang berbeda) memakai folder yang sama sebagai awannya.
 */
class FolderStore(private val dir: File, private val failOn: String = "", private val slowMs: Long = 0) : RemoteStore {
    init {
        dir.mkdirs()
    }

    /** Uji: unggahan berkas yang namanya memuat [failOn] selalu gagal (seperti sambungan putus). */
    private fun check(name: String) {
        if (slowMs > 0) Thread.sleep(slowMs)
        if (failOn.isNotEmpty() && name.contains(failOn)) throw java.net.SocketTimeoutException("uji: unggahan $name gagal")
    }

    private fun info(f: File) = RemoteFile(f.name, f.name, md5Of(f), f.length(), f.lastModified())

    override fun list(): List<RemoteFile> =
        dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }?.map { info(it) } ?: emptyList()

    override fun putFile(name: String, existing: String?, mime: String, src: File): RemoteFile {
        check(name)
        val tmp = File(dir, "$name.tmp")
        src.copyTo(tmp, overwrite = true)
        val f = File(dir, name)
        f.delete()
        tmp.renameTo(f)
        return info(f)
    }

    override fun putText(name: String, existing: String?, text: String): RemoteFile {
        val tmp = File(dir, "$name.tmp")
        tmp.writeText(text)
        val f = File(dir, name)
        f.delete()
        tmp.renameTo(f)
        return info(f)
    }

    override fun getFile(id: String, dst: File) {
        if (slowMs > 0) Thread.sleep(slowMs)
        File(dir, id).copyTo(dst, overwrite = true)
    }

    override fun getText(id: String): String = File(dir, id).readText()

    override fun delete(id: String) {
        File(dir, id).delete()
    }
}

/**
 * Google Drive, folder data aplikasi (appDataFolder): folder tersembunyi yang hanya bisa dibuka WInote, tidak
 * tampil di Drive dan tidak bisa menyentuh berkas lain milik pemilik akun. [token] memberi token akses;
 * [refresh] membuang token lama yang ditolak lalu memberi yang baru.
 */
class DriveStore(
    token: String,
    private val refresh: (String) -> String,
    /** Alamat server (uji: server Drive tiruan di komputer sendiri). */
    private val base: String = "https://www.googleapis.com",
    private val tokenInfo: String = "https://oauth2.googleapis.com/tokeninfo",
) : RemoteStore {
    private var tok = token
    private val api = "$base/drive/v3"
    private val upload = "$base/upload/drive/v3"
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    /**
     * Kirim permintaan ke Drive. Token kedaluwarsa (401) diganti sekali; gangguan sesaat (sambungan putus, 429,
     * 5xx, batas kecepatan Drive) dicoba lagi dengan jeda yang makin panjang. [retry] = false: gangguan sesaat
     * langsung dilempar sebagai [IOException] biasa (potongan unggahan: dilanjutkan oleh pemanggil).
     */
    private fun call(retry: Boolean = true, build: (String) -> Request): Response {
        var attempt = 0
        var refreshed = false
        while (true) {
            val r = try {
                http.newCall(build(tok)).execute()
            } catch (e: IOException) {
                if (!retry || offline(e) || ++attempt >= TRIES) throw e
                backoff(attempt)
                continue
            }
            if (r.code == 401 && !refreshed) {
                r.close()
                tok = refresh(tok)
                refreshed = true
                continue
            }
            // 308 = potongan unggahan diterima, lanjutkan (lihat [putFile]).
            if (r.isSuccessful || r.code == 308) return r
            val body = runCatching { r.body?.string().orEmpty() }.getOrDefault("")
            val code = r.code
            r.close()
            if (transient(code, body)) {
                if (!retry) throw IOException("Google Drive sibuk ($code)")
                if (++attempt < TRIES) {
                    backoff(attempt)
                    continue
                }
            }
            throw failure(code, body)
        }
    }

    private fun transient(code: Int, body: String) = code == 429 || code in 500..599 ||
        (code == 403 && (body.contains("rateLimitExceeded") || body.contains("userRateLimitExceeded") || body.contains("backendError")))

    private fun failure(code: Int, body: String): Exception {
        val msg = Regex("\"message\":\\s*\"([^\"]*)\"").find(body)?.groupValues?.get(1).orEmpty()
        return when {
            code == 416 -> SyncRangeException()
            code == 401 -> SyncAuthException("Izin Google Drive kedaluwarsa. Masuk lagi ke akun Google.")
            body.contains("accessNotConfigured") || body.contains("SERVICE_DISABLED") ->
                SyncRemoteException("Google Drive API belum dinyalakan di Google Cloud (langkah 2 panduan).")
            code == 403 && (body.contains("storageQuotaExceeded") || body.contains("quotaExceeded")) ->
                SyncRemoteException("Ruang Google Drive penuh.")
            code == 403 && body.contains("insufficient", ignoreCase = true) ->
                SyncAuthException("Izin Google Drive kurang. Masuk lagi dan centang izin untuk WInote.")
            else -> SyncRemoteException("Google Drive menolak ($code). $msg".trim())
        }
    }

    private fun auth(b: Request.Builder, t: String) = b.header("Authorization", "Bearer $t")

    private fun fileFrom(o: JSONObject) = RemoteFile(
        o.getString("id"),
        o.optString("name"),
        o.optString("md5Checksum"),
        o.optString("size", "0").toLongOrNull() ?: 0L,
        parseTime(o.optString("modifiedTime")),
    )

    override fun list(): List<RemoteFile> {
        val out = ArrayList<RemoteFile>()
        var page: String? = null
        do {
            val url = "$api/files".toHttpUrl().newBuilder()
                .addQueryParameter("spaces", "appDataFolder")
                .addQueryParameter("pageSize", "1000")
                .addQueryParameter("fields", "nextPageToken,files($FIELDS)")
                .apply { page?.let { addQueryParameter("pageToken", it) } }
                .build()
            val o = call { t -> auth(Request.Builder().url(url), t).build() }.use { JSONObject(it.body!!.string()) }
            val a = o.optJSONArray("files") ?: JSONArray()
            for (i in 0 until a.length()) out.add(fileFrom(a.getJSONObject(i)))
            page = o.optString("nextPageToken").ifEmpty { null }
        } while (page != null)
        return out
    }

    private fun meta(name: String, existing: String?) = JSONObject().put("name", name)
        .apply { if (existing == null) put("parents", JSONArray().put("appDataFolder")) }

    override fun putText(name: String, existing: String?, text: String): RemoteFile {
        val json = "application/json; charset=UTF-8".toMediaType()
        val body = MultipartBody.Builder().setType("multipart/related".toMediaType())
            .addPart(meta(name, existing).toString().toRequestBody(json))
            .addPart(text.toRequestBody(json))
            .build()
        val url = if (existing == null) "$upload/files?uploadType=multipart&fields=$FIELDS"
        else "$upload/files/$existing?uploadType=multipart&fields=$FIELDS"
        return call { t -> auth(Request.Builder().url(url), t).method(if (existing == null) "POST" else "PATCH", body).build() }
            .use { fileFrom(JSONObject(it.body!!.string())) }
    }

    /**
     * Unggah berkas dengan cara "resumable", sepotong-sepotong (8 MB): tidak dibatasi 5 MB seperti unggah biasa,
     * dan bila sambungan putus di tengah jalan, unggahan dilanjutkan dari potongan terakhir yang sudah diterima
     * Drive, bukan diulang dari awal.
     */
    override fun putFile(name: String, existing: String?, mime: String, src: File): RemoteFile {
        val init = if (existing == null) "$upload/files?uploadType=resumable&fields=$FIELDS"
        else "$upload/files/$existing?uploadType=resumable&fields=$FIELDS"
        val total = src.length()
        val metaBody = meta(name, existing).toString().toRequestBody("application/json; charset=UTF-8".toMediaType())
        val location = call { t ->
            auth(Request.Builder().url(init), t)
                .header("X-Upload-Content-Type", mime)
                .header("X-Upload-Content-Length", total.toString())
                .method(if (existing == null) "POST" else "PATCH", metaBody)
                .build()
        }.use { it.header("Location") } ?: throw SyncRemoteException("Google Drive tidak memberi alamat unggah.")
        val type = mime.toMediaType()
        var offset = 0L
        var tries = 0
        while (true) {
            val end = minOf(offset + CHUNK, total)
            val range = if (total == 0L) "bytes */0" else "bytes $offset-${end - 1}/$total"
            val part = slice(src, offset, end - offset, type)
            val r = try {
                call(retry = false) { t -> auth(Request.Builder().url(location), t).header("Content-Range", range).put(part).build() }
            } catch (e: SyncRangeException) {
                if (have > 0) break // sambungan putus tepat di ujung: berkas sudah lengkap
                throw e
            } catch (e: SyncRemoteException) {
                throw e
            } catch (e: IOException) {
                if (offline(e) || ++tries >= TRIES) throw e
                backoff(tries)
                // Tanya Drive sudah sampai mana, lalu lanjutkan dari situ.
                when (val at = uploadedUpTo(location, total)) {
                    is RemoteFile -> return at
                    is Long -> offset = at
                }
                continue
            }
            r.use {
                if (it.code != 308) return fileFrom(JSONObject(it.body!!.string()))
                offset = rangeEnd(it.header("Range"))
                tries = 0
            }
        }
    }

    /** Status unggahan yang terputus: berkas jadi (sudah lengkap), atau jumlah byte yang sudah diterima Drive. */
    private fun uploadedUpTo(location: String, total: Long): Any {
        val empty = ByteArray(0).toRequestBody(null)
        return call { t -> auth(Request.Builder().url(location), t).header("Content-Range", "bytes */$total").put(empty).build() }
            .use { if (it.code == 308) rangeEnd(it.header("Range")) else fileFrom(JSONObject(it.body!!.string())) }
    }

    /** "bytes=0-1234" -> 1235 (byte berikutnya yang harus dikirim); tanpa Range -> 0. */
    private fun rangeEnd(h: String?): Long = h?.substringAfterLast('-')?.trim()?.toLongOrNull()?.plus(1) ?: 0L

    private fun slice(src: File, offset: Long, len: Long, type: okhttp3.MediaType) = object : RequestBody() {
        override fun contentType() = type
        override fun contentLength() = len
        override fun writeTo(sink: BufferedSink) {
            if (len == 0L) return
            src.source().buffer().use { s ->
                s.skip(offset)
                sink.write(s, len)
            }
        }
    }

    /** Unduh berkas; bila sambungan putus di tengah jalan, dilanjutkan dari byte terakhir yang sudah diterima. */
    override fun getFile(id: String, dst: File) {
        val tmp = File(dst.parentFile, dst.name + ".tmp")
        tmp.delete()
        var tries = 0
        while (true) {
            val have = tmp.length()
            try {
                call { t ->
                    auth(Request.Builder().url("$api/files/$id?alt=media"), t)
                        .apply { if (have > 0) header("Range", "bytes=$have-") }
                        .build()
                }.use { r ->
                    // Server tidak mendukung Range (200, bukan 206): mulai lagi dari awal.
                    val append = have > 0 && r.code == 206
                    r.body!!.byteStream().use { input ->
                        java.io.FileOutputStream(tmp, append).use { input.copyTo(it, 64 * 1024) }
                    }
                }
                break
            } catch (e: SyncRemoteException) {
                throw e
            } catch (e: IOException) {
                if (offline(e) || ++tries >= TRIES) throw e
                backoff(tries)
            }
        }
        dst.delete()
        if (!tmp.renameTo(dst)) throw IOException("berkas unduhan tidak bisa disimpan")
    }

    override fun getText(id: String): String =
        call { t -> auth(Request.Builder().url("$api/files/$id?alt=media"), t).build() }.use { it.body!!.string() }

    override fun delete(id: String) {
        runCatching { call { t -> auth(Request.Builder().url("$api/files/$id"), t).delete().build() }.close() }
    }

    /** Alamat email akun Google yang dipakai, atau null. */
    fun accountEmail(): String? = runCatching {
        call { t -> auth(Request.Builder().url("$api/about?fields=user(emailAddress,displayName)"), t).build() }
            .use { JSONObject(it.body!!.string()).optJSONObject("user")?.optString("emailAddress")?.ifBlank { null } }
    }.getOrNull()

    /**
     * Nomor proyek Google Cloud tempat WInote terdaftar (dibaca dari token). Folder data aplikasi di Drive terpisah
     * per proyek, jadi dua perangkat hanya saling melihat bila nomornya sama.
     */
    fun projectNumber(): String? = runCatching {
        val url = tokenInfo.toHttpUrl().newBuilder().addQueryParameter("access_token", tok).build()
        http.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) return@use null
            val o = JSONObject(r.body!!.string())
            o.optString("azp").ifBlank { o.optString("aud") }.substringBefore('-').substringBefore('.')
                .takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
        }
    }.getOrNull()

    companion object {
        private const val FIELDS = "id,name,md5Checksum,size,modifiedTime"
        private const val CHUNK = 8L * 1024 * 1024
        private const val TRIES = 5

        /** Tidak ada internet sama sekali: tidak ada gunanya mencoba lagi sekarang. */
        fun offline(e: Throwable) = e is UnknownHostException || e is ConnectException || e is NoRouteToHostException

        private fun backoff(attempt: Int) {
            Thread.sleep(minOf(30_000L, 1000L shl attempt) + (0..1000).random())
        }

        private fun parseTime(s: String): Long = runCatching {
            val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            f.parse(s)?.time ?: 0L
        }.getOrDefault(0L)
    }
}
