package id.hananote.data

/**
 * Latar rak dan latar di dalam buku. Disimpan sebagai teks pendek:
 * "" = bawaan tema, "c:AARRGGBB" = warna, "g:<nomor>" = gradasi siap pakai, "i:<berkas>|<redup>" = gambar dari galeri
 * (berkas di folder sampul, ikut sinkron) dengan lapisan peredup 0–80 % supaya tulisan tetap terbaca.
 */
data class Backdrop(val kind: Kind, val color: Int = 0, val gradient: Int = 0, val image: String = "", val dim: Int = DEFAULT_DIM) {
    /** FOREST ("h:") = hutan berbokeh Liquid Glass, khusus latar layar menulis. */
    enum class Kind { DEFAULT, COLOR, GRADIENT, IMAGE, FOREST }

    fun encode(): String = when (kind) {
        Kind.DEFAULT -> ""
        Kind.COLOR -> "c:" + Integer.toHexString(color).padStart(8, '0').uppercase()
        Kind.GRADIENT -> "g:$gradient"
        Kind.IMAGE -> "i:$image|${dim.coerceIn(0, MAX_DIM)}"
        Kind.FOREST -> "h:"
    }

    companion object {
        const val DEFAULT_DIM = 35
        const val MAX_DIM = 80
        val NONE = Backdrop(Kind.DEFAULT)

        fun parse(s: String?): Backdrop {
            val t = s?.trim().orEmpty()
            return when {
                t.startsWith("h:") -> Backdrop(Kind.FOREST)
                t.startsWith("c:") -> t.substring(2).toLongOrNull(16)?.let { Backdrop(Kind.COLOR, color = it.toInt()) } ?: NONE
                t.startsWith("g:") -> t.substring(2).toIntOrNull()?.takeIf { it in GRADIENTS.indices }?.let { Backdrop(Kind.GRADIENT, gradient = it) } ?: NONE
                t.startsWith("i:") -> {
                    val body = t.substring(2)
                    val name = body.substringBefore('|')
                    val dim = body.substringAfter('|', "").toIntOrNull() ?: DEFAULT_DIM
                    if (name.isBlank()) NONE else Backdrop(Kind.IMAGE, image = name, dim = dim.coerceIn(0, MAX_DIM))
                }
                else -> NONE
            }
        }

        /** Nama berkas gambar latar di teks latar, atau kosong. */
        fun imageOf(s: String?): String = parse(s).takeIf { it.kind == Kind.IMAGE }?.image.orEmpty()

        /** Warna polos pilihan (lembut supaya tulisan tetap terbaca). */
        val COLORS: List<Int> = listOf(
            0xFFF6F1EA, 0xFFFDF3E1, 0xFFFBE4E4, 0xFFF3E5F5, 0xFFE3ECFB, 0xFFE0F2F1, 0xFFE8F5E9, 0xFFF1F3F5,
            0xFFD9E7D3, 0xFFFFE8CC,
        ).map { it.toInt() }

        /** Gradasi siap pakai: nama dan warna dari atas-kiri ke bawah-kanan. */
        val GRADIENTS: List<Pair<String, List<Int>>> = listOf(
            "Fajar" to listOf(0xFFFFE3D3, 0xFFFBD3E9),
            "Laut" to listOf(0xFFD6ECFF, 0xFFCFF5EC),
            "Daun" to listOf(0xFFE6F6D9, 0xFFCDEBD8),
            "Lavender" to listOf(0xFFEDE3FF, 0xFFDCE6FF),
            "Senja" to listOf(0xFFFFE0B8, 0xFFE9C9F2),
            "Pasir" to listOf(0xFFF7EEDC, 0xFFEADBC4),
            "Kabut" to listOf(0xFFF4F6F9, 0xFFDDE3EA),
            "Persik" to listOf(0xFFFFEFE3, 0xFFFFD6C9),
        ).map { (n, c) -> n to c.map { it.toInt() } }
    }
}
