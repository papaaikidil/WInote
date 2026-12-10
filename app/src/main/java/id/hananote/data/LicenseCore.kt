package id.hananote.data

import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Inti lisensi tanpa Android (jadi bisa diuji di komputer). Server lisensi (skrip Google Sheet) menjawab dengan
 * "sewa lisensi" bertanda tangan RSA: teks `v1|email|perangkat|terbit|berakhir|paket` + tanda tangannya (SHA256withRSA).
 * Aplikasi hanya membawa kunci publik, jadi jawaban tidak bisa dipalsukan tanpa kunci rahasia di skrip.
 */
object LicenseCore {
    const val VERSION = "v1"
    private const val DAY = 24L * 60 * 60 * 1000

    data class Lease(val email: String, val device: String, val issued: Long, val expires: Long, val plan: String)

    enum class Check { VALID, EXPIRED, OTHER_DEVICE, BAD, CLOCK }

    fun parse(payload: String): Lease? {
        val p = payload.split("|")
        if (p.size != 6 || p[0] != VERSION) return null
        val issued = p[3].toLongOrNull() ?: return null
        val expires = p[4].toLongOrNull() ?: return null
        if (p[1].isBlank() || p[2].isBlank()) return null
        return Lease(p[1], p[2], issued, expires, p[5])
    }

    fun verifySignature(payload: String, sigB64: String, publicKeyB64: String): Boolean = runCatching {
        val dec = Base64.getMimeDecoder()
        val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(dec.decode(publicKeyB64.trim())))
        val sig = Signature.getInstance("SHA256withRSA")
        sig.initVerify(key)
        sig.update(payload.toByteArray(Charsets.UTF_8))
        sig.verify(dec.decode(sigB64.trim()))
    }.getOrDefault(false)

    /**
     * Periksa lisensi yang tersimpan. [lastSeen] = waktu terakhir aplikasi melihat lisensi sah; jam yang diputar
     * mundur lebih dari sehari dari itu dianggap curang (harus memperbarui lewat internet).
     */
    fun check(payload: String, sig: String, publicKey: String, deviceId: String, now: Long, lastSeen: Long): Pair<Check, Lease?> {
        if (!verifySignature(payload, sig, publicKey)) return Check.BAD to null
        val lease = parse(payload) ?: return Check.BAD to null
        if (lease.device != deviceId) return Check.OTHER_DEVICE to lease
        if (now < lastSeen - DAY || lease.issued > now + DAY) return Check.CLOCK to lease
        if (now >= lease.expires) return Check.EXPIRED to lease
        return Check.VALID to lease
    }

    /** Sisa hari (dibulatkan ke atas). */
    fun daysLeft(lease: Lease, now: Long): Int = (((lease.expires - now) + DAY - 1) / DAY).toInt().coerceAtLeast(0)
}
