package id.hananote.data

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.util.concurrent.TimeUnit

/**
 * Izin Google Drive untuk sinkronisasi, lewat Google Play Services (tanpa kata sandi di aplikasi). Hanya meminta
 * folder data aplikasi (drive.appdata): folder tersembunyi khusus WInote. WInote dikenali Google dari nama paket
 * dan sidik jari APK yang didaftarkan di Google Cloud, jadi tidak ada kunci rahasia di aplikasi.
 */
object GoogleAuth {
    private const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"

    private fun request() = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

    /**
     * Mulai masuk dari layar: bila perlu memilih akun atau menyetujui izin, [onScreen] menerima layar Google yang
     * harus dibuka; bila izin sudah ada, [onToken] langsung menerima token.
     */
    fun begin(activity: Activity, onScreen: (PendingIntent) -> Unit, onToken: (String) -> Unit, onError: (String) -> Unit) {
        Identity.getAuthorizationClient(activity).authorize(request())
            .addOnSuccessListener { r ->
                val pi = r.pendingIntent
                val token = r.accessToken
                when {
                    r.hasResolution() && pi != null -> onScreen(pi)
                    token != null -> onToken(token)
                    else -> onError("Google tidak memberi izin.")
                }
            }
            .addOnFailureListener { onError(explain(it)) }
    }

    /** Hasil layar Google setelah memilih akun dan menyetujui izin: token, atau null. */
    fun fromResult(context: Context, data: Intent?): String? = runCatching {
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data).accessToken
    }.getOrNull()

    /** Token tanpa membuka layar (di latar). Null bila perlu masuk lagi lewat layar. Jangan dipanggil di utas utama. */
    fun silentToken(context: Context): String? {
        val r = runCatching { Tasks.await(Identity.getAuthorizationClient(context).authorize(request()), 30, TimeUnit.SECONDS) }
            .getOrElse { throw SyncRemoteException(explain(it)) }
        return if (r.hasResolution()) null else r.accessToken
    }

    /** Token lama ditolak Google: buang dari simpanan, lalu minta yang baru. */
    fun refresh(context: Context, old: String): String {
        runCatching { GoogleAuthUtil.clearToken(context, old) }
        return silentToken(context) ?: throw SyncAuthException("Izin Google Drive kedaluwarsa. Masuk lagi ke akun Google.")
    }

    fun explain(e: Throwable): String {
        val api = (e as? ApiException) ?: (e.cause as? ApiException)
        return when (api?.statusCode) {
            CommonStatusCodes.DEVELOPER_ERROR ->
                "WInote belum terdaftar di Google Cloud, atau nama paket/SHA-1 di langkah 6 panduan berbeda."
            CommonStatusCodes.NETWORK_ERROR -> "Tidak ada internet."
            CommonStatusCodes.CANCELED -> "Masuk dibatalkan."
            CommonStatusCodes.SIGN_IN_REQUIRED -> "Perlu masuk ke akun Google."
            null -> e.message ?: "Gagal masuk ke Google."
            else -> "Gagal masuk ke Google (kode ${api.statusCode})."
        }
    }
}
