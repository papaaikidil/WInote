package id.hananote.ui

import android.content.Context
import java.io.File

/** Koleksi stiker bawaan (assets/stiker/<paket>/NN.png), disalin sekali ke filesDir agar bisa dipakai seperti stiker biasa. */
object BundledStickers {
    val packs: List<Pair<String, String>> = listOf(
        "pita-label" to "Pita & label",
        "sekolah" to "Sekolah",
        "perencana" to "Perencana",
        "jurnal" to "Jurnal",
        "semangat" to "Kata semangat",
        "mood-cuaca" to "Mood & cuaca",
        "ramadan" to "Ramadan & Lebaran",
        "bunga-buku" to "Bunga & buku",
        "kopi" to "Kopi",
        "dapur" to "Dapur",
    )

    fun files(context: Context, pack: String): List<File> {
        val names = runCatching { context.assets.list("stiker/$pack")?.sorted() }.getOrNull().orEmpty()
        return names.mapNotNull { n -> file(context, pack, n) }
    }

    /** Satu stiker bawaan (disalin dari aset bila belum ada). */
    fun file(context: Context, pack: String, name: String): File? {
        if ('/' in pack || '/' in name || pack.startsWith(".") || name.startsWith(".")) return null
        val dir = File(context.filesDir, "stiker_bawaan/$pack").apply { mkdirs() }
        val out = File(dir, name)
        if (!out.exists() || out.length() == 0L) {
            runCatching {
                context.assets.open("stiker/$pack/$name").use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            }.onFailure { out.delete() }
        }
        return out.takeIf { it.exists() && it.length() > 0 }
    }

    /** Berkas untuk kunci riwayat stiker: "b:paket/berkas" (bawaan) atau "u:berkas" (di [userDir]). */
    fun resolve(context: Context, key: String, userDir: File): File? = when {
        key.startsWith("b:") -> key.removePrefix("b:").split('/').takeIf { it.size == 2 }?.let { (p, n) -> file(context, p, n) }
        key.startsWith("u:") -> File(userDir, key.removePrefix("u:")).takeIf { it.isFile && it.parentFile == userDir }
        else -> null
    }
}
