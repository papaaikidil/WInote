package id.hananote.ui

import android.content.Context
import java.io.File

/** Koleksi stiker bawaan (assets/stiker/<paket>/NN.png), disalin sekali ke filesDir agar bisa dipakai seperti stiker biasa. */
object BundledStickers {
    val packs: List<Pair<String, String>> = listOf(
        "dapur" to "Dapur",
        "jurnal" to "Jurnal",
        "perencana" to "Perencana",
        "bunga-buku" to "Bunga & buku",
        "kopi" to "Kopi",
    )

    fun files(context: Context, pack: String): List<File> {
        val dir = File(context.filesDir, "stiker_bawaan/$pack").apply { mkdirs() }
        val names = runCatching { context.assets.list("stiker/$pack")?.sorted() }.getOrNull().orEmpty()
        return names.mapNotNull { n ->
            val out = File(dir, n)
            if (!out.exists() || out.length() == 0L) {
                runCatching {
                    context.assets.open("stiker/$pack/$n").use { i -> out.outputStream().use { o -> i.copyTo(o) } }
                }
            }
            out.takeIf { it.exists() && it.length() > 0 }
        }
    }
}
