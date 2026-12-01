package id.hananote.data

import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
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
class SyncRemoteException(message: String) : IOException(message)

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
class FolderStore(private val dir: File) : RemoteStore {
    init {
        dir.mkdirs()
    }

    private fun info(f: File) = RemoteFile(f.name, f.name, md5Of(f), f.length(), f.lastModified())

    override fun list(): List<RemoteFile> =
        dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }?.map { info(it) } ?: emptyList()

    override fun putFile(name: String, existing: String?, mime: String, src: File): RemoteFile {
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
class DriveStore(token: String, private val refresh: (String) -> String) : RemoteStore {
    private var tok = token
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(600, TimeUnit.SECONDS)
        .build()

    private fun call(build: (String) -> Request): Response {
        var r = http.newCall(build(tok)).execute()
        if (r.code == 401) {
            r.close()
            tok = refresh(tok)
            r = http.newCall(build(tok)).execute()
        }
        if (r.isSuccessful) return r
        val body = runCatching { r.body?.string().orEmpty() }.getOrDefault("")
        val code = r.code
        r.close()
        throw when {
            code == 401 -> SyncAuthException("Izin Google Drive kedaluwarsa. Masuk lagi ke akun Google.")
            body.contains("accessNotConfigured") || body.contains("SERVICE_DISABLED") ->
                SyncRemoteException("Google Drive API belum dinyalakan di Google Cloud (langkah 2 panduan).")
            code == 403 && (body.contains("storageQuotaExceeded") || body.contains("quotaExceeded")) ->
                SyncRemoteException("Ruang Google Drive penuh.")
            code == 403 && body.contains("insufficient", ignoreCase = true) ->
                SyncAuthException("Izin Google Drive kurang. Masuk lagi dan centang izin untuk WInote.")
            else -> SyncRemoteException("Google Drive menolak ($code). ${Regex("\"message\":\\s*\"([^\"]*)\"").find(body)?.groupValues?.get(1).orEmpty()}".trim())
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
            val url = HttpUrl.Builder().scheme("https").host("www.googleapis.com").addPathSegments("drive/v3/files")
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
        val url = if (existing == null) "$UPLOAD/files?uploadType=multipart&fields=$FIELDS"
        else "$UPLOAD/files/$existing?uploadType=multipart&fields=$FIELDS"
        return call { t -> auth(Request.Builder().url(url), t).method(if (existing == null) "POST" else "PATCH", body).build() }
            .use { fileFrom(JSONObject(it.body!!.string())) }
    }

    /** Unggah berkas besar dengan cara "resumable": tidak dibatasi 5 MB seperti unggah biasa. */
    override fun putFile(name: String, existing: String?, mime: String, src: File): RemoteFile {
        val init = if (existing == null) "$UPLOAD/files?uploadType=resumable&fields=$FIELDS"
        else "$UPLOAD/files/$existing?uploadType=resumable&fields=$FIELDS"
        val metaBody = meta(name, existing).toString().toRequestBody("application/json; charset=UTF-8".toMediaType())
        val location = call { t ->
            auth(Request.Builder().url(init), t)
                .header("X-Upload-Content-Type", mime)
                .header("X-Upload-Content-Length", src.length().toString())
                .method(if (existing == null) "POST" else "PATCH", metaBody)
                .build()
        }.use { it.header("Location") } ?: throw SyncRemoteException("Google Drive tidak memberi alamat unggah.")
        return call { t -> auth(Request.Builder().url(location), t).put(src.asRequestBody(mime.toMediaType())).build() }
            .use { fileFrom(JSONObject(it.body!!.string())) }
    }

    override fun getFile(id: String, dst: File) {
        call { t -> auth(Request.Builder().url("$API/files/$id?alt=media"), t).build() }.use { r ->
            val tmp = File(dst.parentFile, dst.name + ".tmp")
            r.body!!.byteStream().use { input -> tmp.outputStream().use { input.copyTo(it, 64 * 1024) } }
            dst.delete()
            tmp.renameTo(dst)
        }
    }

    override fun getText(id: String): String =
        call { t -> auth(Request.Builder().url("$API/files/$id?alt=media"), t).build() }.use { it.body!!.string() }

    override fun delete(id: String) {
        runCatching { call { t -> auth(Request.Builder().url("$API/files/$id"), t).delete().build() }.close() }
    }

    /** Alamat email akun Google yang dipakai, atau null. */
    fun accountEmail(): String? = runCatching {
        call { t -> auth(Request.Builder().url("$API/about?fields=user(emailAddress,displayName)"), t).build() }
            .use { JSONObject(it.body!!.string()).optJSONObject("user")?.optString("emailAddress")?.ifBlank { null } }
    }.getOrNull()

    companion object {
        private const val API = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
        private const val FIELDS = "id,name,md5Checksum,size,modifiedTime"

        private fun parseTime(s: String): Long = runCatching {
            val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            f.parse(s)?.time ?: 0L
        }.getOrDefault(0L)
    }
}
