package id.hananote.data

import java.io.File
import java.security.MessageDigest
import kotlin.random.Random

/** Uji DriveStore terhadap server Drive tiruan (palsu.py): unggah/unduh besar dengan gangguan, halaman daftar, token. */
fun main(args: Array<String>) {
    val base = args[0]
    val dir = File(args[1]).apply { mkdirs() }
    var refreshed = 0
    val d = DriveStore("lama", { refreshed++; "baru" }, base, "$base/tokeninfo")
    fun md5(f: File) = MessageDigest.getInstance("MD5").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
    fun ok(c: Boolean, m: String) {
        if (!c) throw AssertionError(m)
        println("OK  $m")
    }

    ok(d.list().isEmpty(), "daftar awal kosong (setelah 401 dan 429)")
    ok(refreshed == 1, "token lama diganti sekali")

    val a = d.putText("n-1.json", null, """{"judul":"satu"}""")
    ok(d.getText(a.id) == """{"judul":"satu"}""", "teks baru terunggah")
    val a2 = d.putText("n-1.json", a.id, """{"judul":"dua"}""")
    ok(a2.id == a.id && a2.md5 != a.md5 && d.getText(a.id).contains("dua"), "teks diganti di berkas yang sama")

    // Berkas 21 MB: tiga potongan 8 MB, satu potongan putus di tengah dan satu dijawab 503.
    val big = File(dir, "besar.zip")
    big.writeBytes(Random(7).nextBytes(21 * 1024 * 1024 + 12345))
    val t0 = System.currentTimeMillis()
    val b = d.putFile("c-1.zip", null, "application/zip", big)
    ok(b.md5 == md5(big) && b.size == big.length(), "berkas besar terunggah utuh (${(System.currentTimeMillis() - t0) / 1000} dtk)")

    val small = File(dir, "kecil.bin").apply { writeBytes(Random(3).nextBytes(5000)) }
    val c = d.putFile("s-sampul.png", null, "application/octet-stream", small)
    ok(c.md5 == md5(small), "berkas kecil terunggah")
    val small2 = File(dir, "kecil2.bin").apply { writeBytes(Random(4).nextBytes(7000)) }
    val c2 = d.putFile("s-sampul.png", c.id, "application/octet-stream", small2)
    ok(c2.id == c.id && c2.md5 == md5(small2), "berkas diganti lewat unggah resumable (PATCH)")
    val empty = File(dir, "kosong.bin").apply { writeBytes(ByteArray(0)) }
    val e = d.putFile("f-kosong", null, "application/octet-stream", empty)
    ok(e.size == 0L, "berkas kosong terunggah")

    for (i in 2..4) d.putText("n-$i.json", null, "{}")
    val all = d.list()
    ok(all.size == 7 && all.map { it.name }.toSet() == setOf("n-1.json", "n-2.json", "n-3.json", "n-4.json", "c-1.zip", "s-sampul.png", "f-kosong"), "daftar berhalaman lengkap (${all.size} berkas)")
    ok(all.first { it.name == "c-1.zip" }.modified > 0, "waktu ubah terbaca")

    val back = File(dir, "unduh.zip")
    d.getFile(b.id, back)
    ok(md5(back) == md5(big), "unduhan besar utuh walau sambungan putus di tengah")
    ok(!File(dir, "unduh.zip.tmp").exists(), "berkas sementara unduhan dibersihkan")

    d.delete(a.id)
    ok(d.list().none { it.id == a.id }, "berkas terhapus")
    ok(d.accountEmail() == "uji@contoh.id", "email akun terbaca")
    ok(d.projectNumber() == "123456789012", "nomor proyek terbaca dari token")

    val gone = runCatching { d.getText("tidak-ada") }.exceptionOrNull()
    ok(gone is SyncRemoteException, "berkas yang tidak ada: galat yang bisa dibaca (${gone?.message})")
    println("LULUS")
}
