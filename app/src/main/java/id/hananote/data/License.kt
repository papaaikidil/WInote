package id.hananote.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.provider.Settings
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import id.hananote.R
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Lisensi per akun Google. Pembeli masuk dengan Google; server lisensi (skrip Google Sheet) memeriksa email,
 * mendaftarkan perangkat, dan menjawab dengan sewa lisensi bertanda tangan yang disimpan di perangkat. Selama sewa
 * belum habis aplikasi jalan tanpa internet. Bila server, ID klien web, atau kunci publik belum diisi di
 * res/values/lisensi.xml (atau APK debug), lisensi mati dan aplikasi terbuka seperti biasa.
 */
object License {

    enum class Reason { LOGIN, NOT_BOUGHT, REVOKED, FULL, EXPIRED, TRIAL_OVER, ERROR }

    sealed class State {
        object Off : State()
        data class Ok(val email: String, val daysLeft: Int) : State()
        data class Trial(val daysLeft: Int) : State()
        data class Locked(val reason: Reason, val message: String) : State()
    }

    private class Config(val url: String, val webClientId: String, val publicKey: String, val buyUrl: String, val trialDays: Int)

    private const val RENEW_WARN_DAYS = 14

    private val _state = MutableStateFlow<State>(State.Off)
    val state = _state.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    /** Pesan terakhir dari percobaan masuk (ditampilkan di bawah tombol). */
    private val _notice = MutableStateFlow("")
    val notice = _notice.asStateFlow()

    private var app: Context? = null
    private var cfg: Config? = null

    fun init(context: Context) {
        val a = context.applicationContext
        app = a
        val debuggable = (a.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val c = Config(
            a.getString(R.string.license_server_url).trim(),
            a.getString(R.string.license_web_client_id).trim(),
            a.getString(R.string.license_public_key).trim(),
            a.getString(R.string.license_buy_url).trim(),
            a.getString(R.string.license_trial_days).trim().toIntOrNull() ?: 0,
        )
        if (c.url.isEmpty() || c.webClientId.isEmpty() || c.publicKey.isEmpty() || debuggable) {
            cfg = null
            _state.value = State.Off
            return
        }
        cfg = c
        evaluate()
    }

    /** Dipanggil tiap aplikasi tampil: sewa yang habis terdeteksi. */
    fun recheck() { if (cfg != null) evaluate() }

    fun buyUrl(): String = cfg?.buyUrl.orEmpty()

    /** Kode perangkat pendek untuk bantuan penjual (stabil walau aplikasi dipasang ulang). */
    fun deviceId(): String {
        val a = app ?: return "x"
        val raw = Settings.Secure.getString(a.contentResolver, Settings.Secure.ANDROID_ID).orEmpty().ifEmpty { "tanpa-id" }
        val d = MessageDigest.getInstance("SHA-256").digest(("winote|" + raw).toByteArray())
        return d.take(8).joinToString("") { "%02x".format(it) }
    }

    private fun prefs() = app!!.getSharedPreferences("lisensi", Context.MODE_PRIVATE)

    private fun evaluate() {
        val c = cfg ?: return
        val now = System.currentTimeMillis()
        val p = prefs()
        val payload = p.getString("payload", null)
        val sig = p.getString("sig", null)
        var message = "Masuk dengan akun Google yang dipakai saat membeli."
        var reason = Reason.LOGIN
        if (payload != null && sig != null) {
            val (r, lease) = LicenseCore.check(payload, sig, c.publicKey, deviceId(), now, p.getLong("seen", 0L))
            when (r) {
                LicenseCore.Check.VALID -> {
                    p.edit().putLong("seen", maxOf(now, p.getLong("seen", 0L))).apply()
                    _state.value = State.Ok(lease!!.email, LicenseCore.daysLeft(lease, now))
                    return
                }
                LicenseCore.Check.EXPIRED -> {
                    reason = Reason.EXPIRED
                    message = "Lisensi perlu diperbarui. Sambungkan internet, lalu masuk dengan Google."
                }
                LicenseCore.Check.CLOCK -> {
                    reason = Reason.EXPIRED
                    message = "Jam perangkat tidak sesuai. Perbaiki jam, lalu masuk dengan Google untuk memeriksa lisensi."
                }
                LicenseCore.Check.OTHER_DEVICE -> {
                    message = "Lisensi tersimpan milik perangkat lain. Masuk dengan Google untuk mendaftarkan perangkat ini."
                }
                else -> Unit
            }
        } else if (c.trialDays > 0) {
            val start = p.getLong("trial", 0L).takeIf { it > 0 } ?: now.also { p.edit().putLong("trial", it).apply() }
            val left = (c.trialDays - (now - start) / DAY_MS).toInt() // hari penuh tersisa, dibulatkan ke bawah
            if (left > 0) { _state.value = State.Trial(left); return }
            reason = Reason.TRIAL_OVER
            message = "Masa coba selesai. Masuk dengan akun Google yang sudah membeli."
        }
        _state.value = State.Locked(reason, message)
    }

    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Buka pemilih akun Google; [launch] meluncurkan intent-nya (hasilnya ke [onSignInResult]). */
    fun begin(context: Context, launch: (Intent) -> Unit) {
        val c = cfg
        if (c == null) { _notice.value = "Lisensi belum dinyalakan di aplikasi ini."; return }
        _notice.value = ""
        val opts = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(c.webClientId).requestEmail().build()
        val client = GoogleSignIn.getClient(context, opts)
        // Keluar dulu supaya pemilih akun selalu tampil (pembeli bisa punya beberapa akun).
        client.signOut().addOnCompleteListener { launch(client.signInIntent) }
    }

    fun onSignInResult(data: Intent?) {
        val acc = try {
            GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException::class.java)
        } catch (e: ApiException) {
            _notice.value = GoogleAuth.explain(e)
            return
        } catch (e: Exception) {
            _notice.value = "Masuk dibatalkan."
            return
        }
        val token = acc.idToken
        if (token == null) { _notice.value = "Google tidak memberi bukti login. Coba lagi."; return }
        ask(token)
    }

    private fun ask(token: String) {
        val c = cfg ?: return
        _busy.value = true
        Thread {
            val text = runCatching {
                val form = "idToken=" + enc(token) + "&device=" + enc(deviceId()) + "&name=" + enc(Build.MANUFACTURER + " " + Build.MODEL)
                post(c.url, form)
            }
            _busy.value = false
            val body = text.getOrNull()
            if (body == null) {
                fail("Tidak bisa menghubungi server lisensi. Periksa internet, lalu coba lagi.", Reason.ERROR)
                return@Thread
            }
            val j = runCatching { JSONObject(body) }.getOrNull()
            if (j == null) { fail("Jawaban server lisensi tidak dikenal. Coba lagi nanti.", Reason.ERROR); return@Thread }
            if (j.optBoolean("ok")) {
                val payload = j.optString("payload")
                val sig = j.optString("sig")
                val (r, _) = LicenseCore.check(payload, sig, c.publicKey, deviceId(), System.currentTimeMillis(), 0L)
                if (r == LicenseCore.Check.VALID) {
                    prefs().edit().putString("payload", payload).putString("sig", sig).putLong("seen", System.currentTimeMillis()).apply()
                    _notice.value = ""
                    evaluate()
                } else {
                    fail("Jawaban server tidak lolos pemeriksaan keaslian.", Reason.ERROR)
                }
                return@Thread
            }
            val msg = j.optString("msg").ifEmpty { "Lisensi tidak ditemukan." }
            val reason = when (j.optString("status")) {
                "belum" -> Reason.NOT_BOUGHT
                "dicabut" -> Reason.REVOKED
                "penuh" -> Reason.FULL
                else -> Reason.ERROR
            }
            // Ditolak server: lisensi lama (bila ada) tidak dipakai lagi.
            if (reason != Reason.ERROR) prefs().edit().remove("payload").remove("sig").apply()
            fail(msg, reason)
        }.start()
    }

    private fun fail(message: String, reason: Reason) {
        _notice.value = message
        evaluate()
        val cur = _state.value
        if (cur is State.Locked) _state.value = State.Locked(if (reason == Reason.ERROR) cur.reason else reason, message)
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** POST form; Apps Script menjawab dengan pengalihan (302) ke alamat hasil, diikuti dengan GET. */
    private fun post(url: String, form: String): String {
        var u = url
        var method = "POST"
        var body: String? = form
        for (i in 0..6) {
            val c = URL(u).openConnection() as HttpURLConnection
            try {
                c.instanceFollowRedirects = false
                c.connectTimeout = 15_000
                c.readTimeout = 30_000
                c.requestMethod = method
                if (body != null) {
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    c.outputStream.use { it.write(body!!.toByteArray()) }
                }
                val code = c.responseCode
                if (code in 301..303 || code == 307 || code == 308) {
                    u = c.getHeaderField("Location") ?: throw java.io.IOException("pengalihan tanpa tujuan")
                    method = "GET"
                    body = null
                    continue
                }
                val stream = if (code in 200..299) c.inputStream else c.errorStream
                return stream.bufferedReader().use { it.readText() }
            } finally {
                c.disconnect()
            }
        }
        throw java.io.IOException("terlalu banyak pengalihan")
    }

    /** Peringatan perpanjang: sewa tinggal sedikit. */
    fun renewWarnDays() = RENEW_WARN_DAYS

    class Info(val email: String, val expires: Long, val plan: String, val daysLeft: Int)

    /** Isi sewa lisensi yang tersimpan (untuk jendela Lisensi); null bila tidak ada. */
    fun info(): Info? {
        if (cfg == null) return null
        val payload = prefs().getString("payload", null) ?: return null
        val lease = LicenseCore.parse(payload) ?: return null
        return Info(lease.email, lease.expires, lease.plan, LicenseCore.daysLeft(lease, System.currentTimeMillis()))
    }

    /**
     * Keluar dari lisensi: perangkat ini dilepas di server (memakai sewa bertanda tangan sebagai bukti, tanpa login
     * ulang) lalu lisensi lokal dihapus. Catatan tidak disentuh. Bila server tidak terjangkau, lisensi lokal tetap
     * dihapus dan pesan menjelaskan bahwa perangkat mungkin masih tercatat.
     */
    fun logout() {
        val c = cfg ?: return
        val p = prefs()
        val payload = p.getString("payload", null)
        val sig = p.getString("sig", null)
        _busy.value = true
        Thread {
            var msg = ""
            if (payload != null && sig != null) {
                msg = runCatching {
                    val j = JSONObject(post(c.url, "action=lepas&payload=" + enc(payload) + "&sig=" + enc(sig)))
                    if (j.optBoolean("ok")) "Perangkat ini sudah dilepas dari lisensi." else j.optString("msg").ifEmpty { "Server tidak melepas perangkat ini." }
                }.getOrElse { "Tidak bisa menghubungi server, perangkat ini mungkin masih tercatat. Hubungi penjual bila perlu." }
            }
            p.edit().remove("payload").remove("sig").remove("seen").apply()
            _busy.value = false
            _notice.value = msg
            evaluate()
        }.start()
    }

    // ---- uji (hanya APK debug, lewat MainActivity) ----
    fun debugSet(s: State) { _state.value = s }
}
