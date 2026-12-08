package id.hananote.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import id.hananote.data.Book
import id.hananote.data.Note
import id.hananote.data.Repository

/**
 * Kunci catatan memakai kunci layar HP sendiri: sidik jari, wajah, atau PIN/pola/sandi. WInote tidak menyimpan
 * sandi apa pun. Catatan yang sudah dibuka kuncinya tetap terbuka selama dibuka; begitu ditutup, atau aplikasi
 * ditinggalkan lebih dari [GRACE_MS], catatan itu terkunci lagi.
 */
object NoteLock {
    const val GRACE_MS = 60_000L

    private val _open = MutableStateFlow<Set<String>>(emptySet())
    /** Catatan terkunci yang sedang boleh dilihat. */
    val open: StateFlow<Set<String>> = _open

    private var awayAt = 0L
    private var busy = false
    private var seq = 0

    fun isOpen(id: String) = id in _open.value

    fun markOpen(id: String) { if (id !in _open.value) _open.value = _open.value + id }

    /** Kunci buku di himpunan yang sama dengan catatan, diberi awalan supaya tidak tertukar. */
    fun bookKey(bookId: String) = "buku:$bookId"
    private fun isBookKey(k: String) = k.startsWith("buku:")

    fun markBooksOpen(ids: Collection<String>) {
        val add = ids.map { bookKey(it) }.filter { it !in _open.value }
        if (add.isNotEmpty()) _open.value = _open.value + add
    }

    /** Hanya catatan [id] (bila ada) yang tetap terbuka; catatan terkunci lain terkunci lagi (buku tidak diubah). */
    fun keepOnly(id: String?) {
        val now = _open.value
        val next = now.filterTo(HashSet()) { isBookKey(it) || it == id }
        if (next != now) _open.value = next
    }

    /** Hanya buku [ids] (buku yang sedang dibuka dan induknya) yang tetap terbuka; buku lain terkunci lagi. */
    fun keepBooks(ids: Collection<String>) {
        val keep = ids.mapTo(HashSet()) { bookKey(it) }
        val now = _open.value
        val next = now.filterTo(HashSet()) { !isBookKey(it) || it in keep }
        if (next != now) _open.value = next
    }

    /**
     * Catatan boleh dilihat: kuncinya sendiri dan kunci semua bukunya sudah dibuka. Di layar, berikan [open] dan
     * [books] dari state yang diamati (collectAsState), supaya layar ikut berganti begitu kunci dibuka.
     */
    fun canSee(repo: Repository, n: Note, open: Set<String> = _open.value, books: List<Book> = repo.books.value): Boolean =
        (!n.locked || n.id in open) && repo.lockedBooksFor(n.bookId, books).all { bookKey(it) in open }

    fun canSeeBook(repo: Repository, bookId: String, open: Set<String> = _open.value, books: List<Book> = repo.books.value): Boolean =
        repo.lockedBooksFor(bookId, books).all { bookKey(it) in open }

    fun lockAll() { if (_open.value.isNotEmpty()) _open.value = emptySet() }

    /** Aplikasi ditinggalkan (onStop). */
    fun away() { awayAt = SystemClock.elapsedRealtime() }

    /** Aplikasi tampil lagi (onStart): terlalu lama ditinggal = kunci lagi. */
    fun back() {
        if (awayAt != 0L && SystemClock.elapsedRealtime() - awayAt > GRACE_MS) lockAll()
        awayAt = 0L
    }

    /** HP punya kunci layar (PIN, pola, sandi; sidik jari dan wajah selalu disertai salah satunya). */
    fun deviceSecure(ctx: Context): Boolean =
        ctx.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    /**
     * Minta sidik jari/wajah atau PIN HP. [onResult] true bila berhasil. Bila HP tidak lagi memakai kunci layar,
     * tidak ada yang bisa diminta: catatan dibuka saja (mematikan kunci layar sendiri butuh PIN lamanya).
     */
    fun authenticate(ctx: Context, title: String, onResult: (Boolean) -> Unit) {
        val activity = ctx.findComponentActivity()
        if (activity == null) { onResult(false); return }
        if (!deviceSecure(activity)) {
            Toast.makeText(activity, "HP tidak memakai kunci layar, jadi catatan dibuka tanpa verifikasi.", Toast.LENGTH_LONG).show()
            onResult(true)
            return
        }
        if (busy) return
        busy = true
        val done: (Boolean) -> Unit = { ok -> busy = false; onResult(ok) }
        val subtitle = "Pakai sidik jari, wajah, atau PIN/pola HP"
        if (Build.VERSION.SDK_INT >= 29) {
            runCatching {
                val b = BiometricPrompt.Builder(activity).setTitle(title).setSubtitle(subtitle)
                if (Build.VERSION.SDK_INT >= 30) {
                    b.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                    )
                } else {
                    @Suppress("DEPRECATION")
                    b.setDeviceCredentialAllowed(true)
                }
                b.build().authenticate(
                    CancellationSignal(), activity.mainExecutor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = done(true)
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = done(false)
                    },
                )
            }.onFailure { e ->
                Toast.makeText(activity, "Sidik jari/PIN tidak bisa diminta: ${e.message ?: e.javaClass.simpleName}", Toast.LENGTH_LONG).show()
                done(false)
            }
            return
        }
        // Android 8–9: layar PIN/pola/sandi bawaan sistem.
        @Suppress("DEPRECATION")
        val intent = activity.getSystemService(KeyguardManager::class.java)
            ?.createConfirmDeviceCredentialIntent(title, subtitle)
        if (intent == null) { done(true); return }
        lateinit var launcher: ActivityResultLauncher<android.content.Intent>
        launcher = activity.activityResultRegistry.register("kunci-catatan-${seq++}", ActivityResultContracts.StartActivityForResult()) { r ->
            launcher.unregister()
            done(r.resultCode == Activity.RESULT_OK)
        }
        runCatching { launcher.launch(intent) }.onFailure { launcher.unregister(); done(false) }
    }

    /** Pratinjau di daftar aplikasi terbaru (Android 13 ke atas) disembunyikan selama catatan terkunci terbuka. */
    fun hideFromRecents(ctx: Context, hide: Boolean) {
        if (Build.VERSION.SDK_INT >= 33) ctx.findComponentActivity()?.setRecentsScreenshotEnabled(!hide)
    }
}

internal tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}
