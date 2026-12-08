package id.hananote.word

/*
 * Isi dokumen Word yang sudah dibaca, tanpa ketergantungan Android (bisa diuji di JVM). Satuan panjang: poin
 * (1/72 inci); warna: ARGB.
 */

/** Potongan teks dengan satu gaya. [size] poin; [font] nama font Word ("" = bawaan dokumen). */
class WRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val size: Float = 11f,
    val color: Int = BLACK,
    val font: String = "",
)

/** Gambar di dalam paragraf. [ext] akhiran berkas (png, jpeg, …); [w] × [h] ukuran tampil dalam poin (0 = belum tahu). */
class WImage(val bytes: ByteArray, val ext: String, val w: Float, val h: Float)

/** Perataan paragraf. */
object WAlign {
    const val LEFT = 0
    const val CENTER = 1
    const val RIGHT = 2
    const val JUSTIFY = 3
}

/**
 * Satu paragraf. [left]/[right] indentasi; [firstLine] indentasi baris pertama (negatif = gantung);
 * [before]/[after] jarak sebelum/sesudah; [line] jarak baris: kelipatan bila [lineExact] = 0, atau tinggi baris
 * tetap/minimum (poin) di [lineExact]. [list] penanda daftar ("• ", "1. ", …) atau null.
 */
class WPara(
    val runs: List<WRun>,
    val align: Int = WAlign.LEFT,
    val left: Float = 0f,
    val right: Float = 0f,
    val firstLine: Float = 0f,
    val before: Float = 0f,
    val after: Float = 0f,
    val line: Float = 1f,
    val lineExact: Float = 0f,
    val list: String? = null,
    val pageBreakBefore: Boolean = false,
    val images: List<WImage> = emptyList(),
    /** Gaya paragraf (untuk "jarak kontekstual": paragraf bergaya sama tanpa jarak di antaranya). */
    val style: String = "",
    val contextual: Boolean = false,
) {
    val text: String get() = runs.joinToString("") { it.text }
}

/** Sel tabel. [span] lebar dalam kolom grid; [vMerge] 0 = biasa, 1 = awal gabungan ke bawah, 2 = lanjutan dari atas. */
/** Sel tabel. [formula] rumus kolom isian Word di sel itu (mis. "=SUM(ABOVE)"), kosong bila tidak ada. */
class WCell(val paras: List<WPara>, val span: Int = 1, val vMerge: Int = 0, val fill: Int = 0, val formula: String = "")

/** Baris tabel. [height] tinggi minimum (0 = otomatis); [skip] kolom grid kosong di depan baris. */
class WRow(val cells: List<WCell>, val height: Float = 0f, val skip: Int = 0)

/** Tabel. [grid] lebar tiap kolom grid; [borders] garis tampil; [indent] geser dari batas kiri; [align] perataan tabel. */
class WTable(val grid: List<Float>, val rows: List<WRow>, val borders: Boolean = true, val indent: Float = 0f, val align: Int = WAlign.LEFT)

/** Pindah ke halaman baru. */
object WBreak

/**
 * Dokumen: ukuran kertas dan batasnya, lalu isinya berurutan ([WPara], [WTable], [WBreak]).
 * [font] font bawaan dokumen (misalnya "Calibri"); [size] ukuran huruf bawaan.
 */
class WDoc(
    val pageW: Float,
    val pageH: Float,
    val marginL: Float,
    val marginT: Float,
    val marginR: Float,
    val marginB: Float,
    val blocks: List<Any>,
    val font: String,
    val size: Float,
)

const val BLACK = 0xFF000000.toInt()

/** Dokumen tidak bisa dibaca; [message] untuk ditampilkan. */
class WordException(message: String) : Exception(message)

object WordFiles {
    /** Baca dokumen Word dari isi berkasnya: .docx (zip) atau .doc lama (Word 97–2003). */
    fun read(bytes: ByteArray): WDoc = when {
        bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() -> DocxReader.read(bytes)
        bytes.size >= 8 && (bytes[0].toInt() and 0xFF) == 0xD0 && (bytes[1].toInt() and 0xFF) == 0xCF &&
            (bytes[2].toInt() and 0xFF) == 0x11 && (bytes[3].toInt() and 0xFF) == 0xE0 -> DocReader.read(bytes)
        bytes.size >= 5 && String(bytes, 0, 5, Charsets.ISO_8859_1) == "{\\rtf" ->
            throw WordException("Berkas ini format RTF. Simpan ulang sebagai .docx di Word, lalu buka lagi.")
        else -> throw WordException("Berkas ini bukan dokumen Word (.docx atau .doc).")
    }

    /** Nomor daftar dalam bentuk huruf/angka Romawi/angka biasa. */
    fun formatNumber(n: Int, fmt: String): String = when (fmt) {
        "lowerLetter" -> letters(n).lowercase()
        "upperLetter" -> letters(n)
        "lowerRoman" -> roman(n).lowercase()
        "upperRoman" -> roman(n)
        "decimalZero" -> if (n < 10) "0$n" else n.toString()
        "none" -> ""
        else -> n.toString()
    }

    private fun letters(n: Int): String {
        if (n <= 0) return ""
        // Word: a..z, lalu aa..zz, aaa..
        val ch = 'A' + (n - 1) % 26
        return ch.toString().repeat((n - 1) / 26 + 1)
    }

    private fun roman(n: Int): String {
        if (n <= 0 || n >= 4000) return n.toString()
        val v = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
        val s = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
        val sb = StringBuilder()
        var x = n
        for (i in v.indices) while (x >= v[i]) { sb.append(s[i]); x -= v[i] }
        return sb.toString()
    }

    /** Akhiran berkas gambar dari isi bitnya (atau [fallback]); null bila bukan gambar yang bisa ditampilkan. */
    fun imageExt(b: ByteArray, fallback: String = ""): String? {
        fun at(i: Int) = if (i < b.size) b[i].toInt() and 0xFF else -1
        return when {
            at(0) == 0x89 && at(1) == 0x50 && at(2) == 0x4E && at(3) == 0x47 -> "png"
            at(0) == 0xFF && at(1) == 0xD8 -> "jpg"
            at(0) == 'G'.code && at(1) == 'I'.code && at(2) == 'F'.code -> "gif"
            at(0) == 'B'.code && at(1) == 'M'.code -> "bmp"
            at(0) == 'R'.code && at(1) == 'I'.code && at(8) == 'W'.code && at(9) == 'E'.code -> "webp"
            else -> fallback.lowercase().takeIf { it in setOf("png", "jpg", "jpeg", "gif", "bmp", "webp") }
        }
    }
}
