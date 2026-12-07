package id.hananote.data

/**
 * Satu jalur bentuk dalam koordinat kotak bentuknya (0..1 dari kiri atas). Perintah di [ops]: [M] pindah, [L] garis,
 * [C] kurva kubik, [Q] kurva kuadrat, [Z] tutup; titiknya berurutan di [pts] (x lalu y: M/L satu titik, Q dua,
 * C tiga).
 */
class ShapePath(
    val ops: ByteArray,
    val pts: FloatArray,
    val fill: Boolean = true,
    val stroke: Boolean = true,
    /** Isi dibuat lebih terang/gelap untuk sisi bentuk tiga dimensi (kubus, tabung): salah satu SHADE_*. */
    val shade: Int = SHADE_NONE,
) {
    companion object {
        const val M: Byte = 0
        const val L: Byte = 1
        const val C: Byte = 2
        const val Q: Byte = 3
        const val Z: Byte = 4

        const val SHADE_NONE = 0
        const val SHADE_LIGHTEN = 1
        const val SHADE_LIGHTEN_LESS = 2
        const val SHADE_DARKEN = 3
        const val SHADE_DARKEN_LESS = 4

        /** Banyak titik yang dibawa tiap perintah. */
        fun points(op: Byte): Int = when (op) {
            M, L -> 1
            Q -> 2
            C -> 3
            else -> 0
        }
    }
}

/**
 * Rupa bentuk ala PowerPoint: jalur-jalurnya, nama bentuk preset asli ("" untuk bentuk bebas) beserta nilai
 * penyesuainya (mis. "adj=16667"), supaya bisa disimpan kembali ke PowerPoint sebagai bentuk yang sama, dan kotak
 * tempat teks di dalam bentuk ([textRect]: kiri, atas, kanan, bawah dalam 0..1).
 */
class ShapeGeom(
    val preset: String,
    val adj: String,
    val paths: List<ShapePath>,
    val textRect: FloatArray = floatArrayOf(0f, 0f, 1f, 1f),
) {
    /** Hanya garis (tanpa bagian yang bisa diisi warna), mis. garis lurus dan penghubung. */
    val isLine: Boolean get() = paths.none { it.fill && it.ops.contains(ShapePath.Z) } && preset.let {
        it == "line" || it.endsWith("Connector1") || it.endsWith("Connector2") || it.endsWith("Connector3") ||
            it.endsWith("Connector4") || it.endsWith("Connector5") || it.isEmpty()
    }

    companion object {
        private fun rect(): ShapePath = ShapePath(
            byteArrayOf(ShapePath.M, ShapePath.L, ShapePath.L, ShapePath.L, ShapePath.Z),
            floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
        )

        val RECT = ShapeGeom("rect", "", listOf(rect()))
        val LINE = ShapeGeom("line", "", listOf(ShapePath(byteArrayOf(ShapePath.M, ShapePath.L), floatArrayOf(0f, 0f, 1f, 1f), fill = false)))
    }
}

/**
 * Isi bentuk: tanpa isi, satu warna, atau gradasi ([colors] pada posisi [stops] 0..1). [angle] arah gradasi lurus
 * dalam derajat (0 = kiri ke kanan, 90 = atas ke bawah); gradasi melingkar memancar dari tengah.
 */
class ShapeFill(val kind: Int, val colors: IntArray, val stops: FloatArray, val angle: Float = 0f) {
    val isNone: Boolean get() = kind == NONE || colors.isEmpty()

    /** Warna yang mewakili isi ini (warna pertama, atau rata-rata untuk gradasi). */
    val mainColor: Int
        get() = when {
            colors.isEmpty() -> 0
            colors.size == 1 -> colors[0]
            else -> {
                var a = 0; var r = 0; var g = 0; var b = 0
                for (c in colors) { a += c ushr 24; r += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF }
                val n = colors.size
                ((a / n) shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
            }
        }

    companion object {
        const val NONE = 0
        const val SOLID = 1
        const val LINEAR = 2
        const val RADIAL = 3

        val EMPTY = ShapeFill(NONE, IntArray(0), FloatArray(0))
        fun solid(color: Int) = ShapeFill(SOLID, intArrayOf(color), floatArrayOf(0f))
    }
}

/** Ujung garis: tanpa, segitiga, panah tajam (stealth), panah terbuka, bulat, atau belah ketupat. */
object LineEnd {
    const val NONE = 0
    const val TRIANGLE = 1
    const val STEALTH = 2
    const val ARROW = 3
    const val OVAL = 4
    const val DIAMOND = 5

    fun of(name: String): Int = when (name) {
        "triangle" -> TRIANGLE
        "stealth" -> STEALTH
        "arrow" -> ARROW
        "oval" -> OVAL
        "diamond" -> DIAMOND
        else -> NONE
    }

    fun nameOf(v: Int): String = when (v) {
        TRIANGLE -> "triangle"
        STEALTH -> "stealth"
        ARROW -> "arrow"
        OVAL -> "oval"
        DIAMOND -> "diamond"
        else -> "none"
    }
}
