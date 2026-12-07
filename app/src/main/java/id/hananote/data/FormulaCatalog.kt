package id.hananote.data

/**
 * Daftar fungsi rumus untuk bantuan mengetik ala WPS/Excel: saran nama fungsi saat mengetik, petunjuk isian
 * (isian yang sedang diketik ditebalkan), dan daftar fungsi per golongan.
 */
object FormulaCatalog {
    class Fn(val name: String, val group: String, val args: List<String>, val desc: String) {
        /** "SUMIF(rentang; syarat; [rentang_jumlah])". */
        val syntax: String get() = name + "(" + args.joinToString("; ") + ")"
    }

    val GROUPS = listOf("Jumlah & statistik", "Bersyarat", "Logika", "Pencarian", "Angka", "Teks", "Tanggal")

    val ALL: List<Fn> = listOf(
        Fn("SUM", "Jumlah & statistik", listOf("angka1", "[angka2]", "…"), "Menjumlahkan angka atau rentang"),
        Fn("AVERAGE", "Jumlah & statistik", listOf("angka1", "[angka2]", "…"), "Rata-rata"),
        Fn("MIN", "Jumlah & statistik", listOf("angka1", "[angka2]", "…"), "Angka terkecil"),
        Fn("MAX", "Jumlah & statistik", listOf("angka1", "[angka2]", "…"), "Angka terbesar"),
        Fn("COUNT", "Jumlah & statistik", listOf("nilai1", "[nilai2]", "…"), "Banyak sel berisi angka"),
        Fn("COUNTA", "Jumlah & statistik", listOf("nilai1", "[nilai2]", "…"), "Banyak sel yang tidak kosong"),
        Fn("COUNTBLANK", "Jumlah & statistik", listOf("rentang"), "Banyak sel kosong"),
        Fn("PRODUCT", "Jumlah & statistik", listOf("angka1", "[angka2]", "…"), "Hasil kali semua angka"),
        Fn("MEDIAN", "Jumlah & statistik", listOf("angka1", "[angka2]", "…"), "Nilai tengah"),
        Fn("SUMPRODUCT", "Jumlah & statistik", listOf("rentang1", "rentang2", "…"), "Jumlah dari perkalian baris demi baris (mis. harga × jumlah)"),
        Fn("SUMIF", "Bersyarat", listOf("rentang", "syarat", "[rentang_jumlah]"), "Jumlah sel yang memenuhi syarat"),
        Fn("COUNTIF", "Bersyarat", listOf("rentang", "syarat"), "Banyak sel yang memenuhi syarat"),
        Fn("AVERAGEIF", "Bersyarat", listOf("rentang", "syarat", "[rentang_rata]"), "Rata-rata sel yang memenuhi syarat"),
        Fn("SUMIFS", "Bersyarat", listOf("rentang_jumlah", "rentang1", "syarat1", "…"), "Jumlah dengan beberapa syarat"),
        Fn("COUNTIFS", "Bersyarat", listOf("rentang1", "syarat1", "…"), "Banyak sel dengan beberapa syarat"),
        Fn("AVERAGEIFS", "Bersyarat", listOf("rentang_rata", "rentang1", "syarat1", "…"), "Rata-rata dengan beberapa syarat"),
        Fn("MAXIFS", "Bersyarat", listOf("rentang_maks", "rentang1", "syarat1", "…"), "Terbesar dengan syarat"),
        Fn("MINIFS", "Bersyarat", listOf("rentang_min", "rentang1", "syarat1", "…"), "Terkecil dengan syarat"),
        Fn("IF", "Logika", listOf("syarat", "jika_benar", "[jika_salah]"), "Pilih hasil menurut syarat"),
        Fn("IFS", "Logika", listOf("syarat1", "hasil1", "…"), "Syarat bertingkat: hasil dari syarat pertama yang benar"),
        Fn("IFERROR", "Logika", listOf("nilai", "jika_galat"), "Ganti hasil galat (#BAGI 0, #TIDAK ADA, …)"),
        Fn("IFNA", "Logika", listOf("nilai", "jika_tidak_ada"), "Ganti hasil #TIDAK ADA"),
        Fn("AND", "Logika", listOf("syarat1", "[syarat2]", "…"), "BENAR bila semua syarat benar"),
        Fn("OR", "Logika", listOf("syarat1", "[syarat2]", "…"), "BENAR bila salah satu syarat benar"),
        Fn("NOT", "Logika", listOf("syarat"), "Kebalikan BENAR/SALAH"),
        Fn("ISBLANK", "Logika", listOf("sel"), "BENAR bila sel kosong"),
        Fn("ISNUMBER", "Logika", listOf("nilai"), "BENAR bila angka"),
        Fn("ISTEXT", "Logika", listOf("nilai"), "BENAR bila teks"),
        Fn("ISERROR", "Logika", listOf("nilai"), "BENAR bila galat"),
        Fn("VLOOKUP", "Pencarian", listOf("dicari", "tabel", "no_kolom", "[kira_kira]"), "Cari di kolom pertama, ambil kolom ke-n (FALSE = sama persis)"),
        Fn("HLOOKUP", "Pencarian", listOf("dicari", "tabel", "no_baris", "[kira_kira]"), "Cari di baris pertama, ambil baris ke-n"),
        Fn("XLOOKUP", "Pencarian", listOf("dicari", "rentang_cari", "rentang_hasil", "[jika_tidak_ada]"), "Cari lalu ambil nilai pasangannya"),
        Fn("INDEX", "Pencarian", listOf("rentang", "no_baris", "[no_kolom]"), "Isi sel ke-n di rentang"),
        Fn("MATCH", "Pencarian", listOf("dicari", "rentang", "[jenis]"), "Letak nilai di rentang (0 = sama persis)"),
        Fn("CHOOSE", "Pencarian", listOf("nomor", "nilai1", "nilai2", "…"), "Pilih nilai ke-n"),
        Fn("ROUND", "Angka", listOf("angka", "[digit]"), "Bulatkan"),
        Fn("ROUNDUP", "Angka", listOf("angka", "[digit]"), "Bulatkan ke atas"),
        Fn("ROUNDDOWN", "Angka", listOf("angka", "[digit]"), "Bulatkan ke bawah"),
        Fn("INT", "Angka", listOf("angka"), "Bilangan bulat ke bawah"),
        Fn("TRUNC", "Angka", listOf("angka", "[digit]"), "Potong angka desimal"),
        Fn("MOD", "Angka", listOf("angka", "pembagi"), "Sisa bagi"),
        Fn("ABS", "Angka", listOf("angka"), "Nilai mutlak (tanpa minus)"),
        Fn("POWER", "Angka", listOf("angka", "pangkat"), "Pangkat"),
        Fn("SQRT", "Angka", listOf("angka"), "Akar kuadrat"),
        Fn("CEILING", "Angka", listOf("angka", "[kelipatan]"), "Bulatkan ke atas ke kelipatan (mis. 500)"),
        Fn("FLOOR", "Angka", listOf("angka", "[kelipatan]"), "Bulatkan ke bawah ke kelipatan"),
        Fn("CONCAT", "Teks", listOf("teks1", "[teks2]", "…"), "Gabung teks (bisa juga dengan &)"),
        Fn("TEXTJOIN", "Teks", listOf("pemisah", "lewati_kosong", "teks1", "…"), "Gabung teks dengan pemisah"),
        Fn("LEFT", "Teks", listOf("teks", "[banyak]"), "Huruf dari kiri"),
        Fn("RIGHT", "Teks", listOf("teks", "[banyak]"), "Huruf dari kanan"),
        Fn("MID", "Teks", listOf("teks", "mulai", "banyak"), "Huruf dari tengah"),
        Fn("LEN", "Teks", listOf("teks"), "Panjang teks"),
        Fn("UPPER", "Teks", listOf("teks"), "HURUF BESAR"),
        Fn("LOWER", "Teks", listOf("teks"), "huruf kecil"),
        Fn("PROPER", "Teks", listOf("teks"), "Huruf Awal Kata Besar"),
        Fn("TRIM", "Teks", listOf("teks"), "Buang spasi berlebih"),
        Fn("SUBSTITUTE", "Teks", listOf("teks", "lama", "baru"), "Ganti bagian teks"),
        Fn("TEXT", "Teks", listOf("nilai", "format"), "Angka/tanggal jadi teks berformat (\"#.##0\", \"dd/mm/yyyy\")"),
        Fn("VALUE", "Teks", listOf("teks"), "Teks berangka jadi angka"),
        Fn("TODAY", "Tanggal", emptyList(), "Tanggal hari ini"),
        Fn("DATE", "Tanggal", listOf("tahun", "bulan", "hari"), "Buat tanggal"),
        Fn("YEAR", "Tanggal", listOf("tanggal"), "Tahun"),
        Fn("MONTH", "Tanggal", listOf("tanggal"), "Bulan"),
        Fn("DAY", "Tanggal", listOf("tanggal"), "Hari (tanggalnya)"),
        Fn("WEEKDAY", "Tanggal", listOf("tanggal"), "Hari ke- dalam minggu (1 = Minggu)"),
        Fn("DAYS", "Tanggal", listOf("tanggal_akhir", "tanggal_awal"), "Selisih hari"),
        Fn("DATEDIF", "Tanggal", listOf("awal", "akhir", "satuan"), "Selisih dalam \"d\" hari, \"m\" bulan, \"y\" tahun"),
        Fn("EDATE", "Tanggal", listOf("tanggal", "bulan"), "Tanggal n bulan kemudian"),
        Fn("EOMONTH", "Tanggal", listOf("tanggal", "bulan"), "Akhir bulan"),
        Fn("NETWORKDAYS", "Tanggal", listOf("awal", "akhir"), "Banyak hari kerja (Senin–Jumat)"),
    )

    private val byName = ALL.associateBy { it.name }

    fun find(name: String): Fn? = byName[TableFormulas.canonical(name)]

    /** Fungsi yang namanya diawali [prefix] (juga nama Indonesia seperti JIKA), paling banyak [limit]. */
    fun suggest(prefix: String, limit: Int = 8): List<Fn> {
        if (prefix.isEmpty()) return emptyList()
        val p = prefix.uppercase().replace(".", "")
        val direct = ALL.filter { it.name.startsWith(p) }
        val alias = find(p)?.takeIf { it !in direct }
        return (direct + listOfNotNull(alias)).sortedBy { it.name.length }.take(limit)
    }

    /** Kata (nama fungsi) yang sedang diketik tepat sebelum [caret], beserta posisinya; null bila bukan. */
    fun wordAt(text: String, caret: Int): IntRange? {
        if (caret <= 0 || caret > text.length || !text.trimStart().startsWith("=")) return null
        if (inString(text, caret)) return null
        var s = caret
        while (s > 0 && (text[s - 1].isLetter() || text[s - 1] == '.' || text[s - 1] == '_')) s--
        if (s == caret) return null
        if (s > 0 && (text[s - 1].isLetterOrDigit() || text[s - 1] == '$' || text[s - 1] == '\'' || text[s - 1] == '!')) return null
        // Kata yang diikuti huruf/angka lagi (sedang menyunting tengah kata) tidak disarankan.
        if (caret < text.length && (text[caret].isLetterOrDigit() || text[caret] == '(')) return null
        return s until caret
    }

    /** Fungsi tempat [caret] berada dan nomor isiannya (0 = pertama), atau null. */
    fun callAt(text: String, caret: Int): Pair<Fn, Int>? {
        val stack = ArrayList<Pair<String, Int>>()
        var i = 0
        var quote = false
        val end = caret.coerceIn(0, text.length)
        while (i < end) {
            val ch = text[i]
            if (quote) { if (ch == '"' || ch == '”') quote = false; i++; continue }
            when (ch) {
                '"', '“' -> quote = true
                '(' -> {
                    var s = i
                    while (s > 0 && (text[s - 1].isLetterOrDigit() || text[s - 1] == '.' || text[s - 1] == '_')) s--
                    stack.add(text.substring(s, i) to 0)
                }
                ')' -> if (stack.isNotEmpty()) stack.removeAt(stack.size - 1)
                ';', ',' -> if (stack.isNotEmpty()) {
                    val numComma = ch == ',' && i > 0 && text[i - 1].isDigit() && i + 1 < text.length && text[i + 1].isDigit()
                    if (!numComma) stack[stack.size - 1] = stack.last().first to stack.last().second + 1
                }
            }
            i++
        }
        for (k in stack.indices.reversed()) {
            val fn = find(stack[k].first) ?: continue
            return fn to stack[k].second
        }
        return null
    }

    private fun inString(text: String, caret: Int): Boolean {
        var q = false
        for (k in 0 until caret.coerceAtMost(text.length)) if (text[k] == '"') q = !q
        return q
    }

    /**
     * Apakah mengetuk sel saat ini menyisipkan alamatnya ke rumus (seperti WPS/Excel): kursor sesudah "=", "(",
     * pemisah, atau tanda hitung. [lastRef] = rentang alamat yang terakhir disisipkan lewat ketukan (diganti bila
     * kursor tepat di ujungnya).
     */
    fun wantsRef(text: String, caret: Int, lastRef: IntRange?): Boolean {
        if (!text.trimStart().startsWith("=") || inString(text, caret)) return false
        if (lastRef != null && lastRef.last + 1 == caret && lastRef.last < text.length) return true
        var k = caret - 1
        while (k >= 0 && text[k] == ' ') k--
        if (k < 0) return false
        return text[k] in "=(;,:+-−*/×÷^&<>x".toSet() && !(text[k] == 'x' && k > 0 && text[k - 1].isLetter())
    }
}
