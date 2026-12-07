package id.hananote.sheet

/*
 * Isi lembar kerja (Excel/CSV) yang sudah dibaca atau akan ditulis, tanpa ketergantungan Android (bisa diuji di
 * JVM). Satuan panjang: poin; warna: ARGB (0 = tanpa warna).
 */

/**
 * Satu sheet, baris demi baris ([rows] × [cols]). [cells] isi sel cara WInote: rumus ("=SUM(A1:A3)") atau nilai
 * yang sudah ditulis cara Indonesia ("Rp150.000", "2,5", "07/12/2026"). [shown] isi tampil (hasil rumus) bila
 * diketahui. [merges] sel gabungan [r, c, rs, cs]. [colWidths]/[rowHeights] ukuran dalam poin.
 */
class XSheet(
    val name: String,
    val rows: Int,
    val cols: Int,
    val cells: List<String>,
    val fills: List<Int>,
    val bold: List<Boolean>,
    val merges: List<IntArray>,
    val colWidths: List<Float>,
    val rowHeights: List<Float>,
    val shown: List<String>? = null,
    /** Bagian yang tidak ikut karena sheet terlalu besar. */
    val clipped: Boolean = false,
    /** Rumus yang tidak bisa dihitung WInote sehingga dipakai hasil terakhirnya saja. */
    val frozen: Int = 0,
)

class XBook(val sheets: List<XSheet>)

/** Lembar kerja tidak bisa dibaca; [message] untuk ditampilkan. */
class SheetException(message: String) : Exception(message)

object SheetFiles {
    const val MAX_ROWS = 500
    const val MAX_COLS = 50

    /** Baca .xlsx (zip), atau CSV/TSV (teks). [name] nama berkas (dipakai untuk sheet CSV). */
    fun read(bytes: ByteArray, name: String): XBook = when {
        bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() -> XlsxReader.read(bytes)
        bytes.size >= 8 && (bytes[0].toInt() and 0xFF) == 0xD0 && (bytes[1].toInt() and 0xFF) == 0xCF ->
            throw SheetException("Berkas ini format Excel lama (.xls). Buka di Excel atau Google Sheets, simpan sebagai .xlsx, lalu buka lagi.")
        else -> CsvReader.read(bytes, name)
    }

    /** Lebar kolom Excel (satuan karakter) → poin. */
    fun charsToPt(w: Double): Float = (kotlin.math.floor(w * 7.0 + 5.0) * 0.75).toFloat().coerceAtLeast(6f)

    /** Poin → lebar kolom Excel (satuan karakter). */
    fun ptToChars(pt: Float): Double = ((pt / 0.75 - 5.0) / 7.0).coerceAtLeast(0.5)
}
