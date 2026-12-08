package id.hananote.data

/**
 * Tenggat di daftar centang: ditulis di ujung baris tugasnya, misalnya "☐ Kirim laporan ⏰ 14 Des 2026 09.00".
 * Karena tersimpan di dalam teks, tenggat ikut tersinkron, dicari, dan diekspor seperti teks biasa.
 */
object DeadlineText {
    const val MARK = '⏰'
    val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

    /** Tanggal (dan jam bila ada) tenggat. Bulan 1–12. Tanpa jam = sepanjang hari. */
    data class Due(val year: Int, val month: Int, val day: Int, val hour: Int = -1, val minute: Int = 0) {
        val hasTime get() = hour >= 0
    }

    /** Letak penanda tenggat di dalam baris. */
    data class Found(val start: Int, val end: Int, val due: Due)

    /** Satu tugas bertenggat: [text] tanpa kotak centang dan tanpa tenggatnya; [start] = awal barisnya di teks. */
    data class Task(val line: Int, val start: Int, val text: String, val done: Boolean, val due: Due)

    private val re = Regex(
        " ?⏰\\s?(\\d{1,2})\\s+(jan|feb|mar|apr|mei|may|jun|jul|agu|aug|sep|okt|oct|nov|des|dec)[a-z]*\\.?\\s+(\\d{4})" +
            "(?:,?\\s+(\\d{1,2})[.:](\\d{2}))?",
        RegexOption.IGNORE_CASE,
    )

    private fun monthOf(s: String): Int = when (s.lowercase().take(3)) {
        "jan" -> 1; "feb" -> 2; "mar" -> 3; "apr" -> 4; "mei", "may" -> 5; "jun" -> 6
        "jul" -> 7; "agu", "aug" -> 8; "sep" -> 9; "okt", "oct" -> 10; "nov" -> 11; "des", "dec" -> 12
        else -> 0
    }

    private fun daysIn(y: Int, m: Int): Int = when (m) {
        2 -> if ((y % 4 == 0 && y % 100 != 0) || y % 400 == 0) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }

    /** Tenggat pertama di [line], atau null. */
    fun find(line: String): Found? {
        if (line.indexOf(MARK) < 0) return null
        for (m in re.findAll(line)) {
            val d = m.groupValues[1].toInt()
            val mo = monthOf(m.groupValues[2])
            val y = m.groupValues[3].toInt()
            if (mo == 0 || y < 1970 || y > 2200 || d < 1 || d > daysIn(y, mo)) continue
            val h = m.groupValues[4].toIntOrNull() ?: -1
            val mi = m.groupValues[5].toIntOrNull() ?: 0
            if (h > 23 || mi > 59) continue
            return Found(m.range.first, m.range.last + 1, Due(y, mo, d, h, if (h >= 0) mi else 0))
        }
        return null
    }

    /** "⏰ 14 Des 2026 09.00" (tanpa jam: "⏰ 14 Des 2026"). */
    fun format(due: Due): String {
        val t = if (due.hasTime) String.format(java.util.Locale.ROOT, " %02d.%02d", due.hour, due.minute) else ""
        return "$MARK ${due.day} ${MONTHS[due.month - 1]} ${due.year}$t"
    }

    /** Baris (awal, akhir) yang memuat posisi [at]. */
    fun lineAt(text: String, at: Int): IntRange {
        val p = at.coerceIn(0, text.length)
        val s = text.lastIndexOf('\n', p - 1).let { if (it < 0) 0 else it + 1 }
        val e = text.indexOf('\n', p).let { if (it < 0) text.length else it }
        return s until e
    }

    /** Tenggat di baris tempat kursor berada. */
    fun dueAt(text: String, at: Int): Due? {
        val r = lineAt(text, at)
        return find(text.substring(r.first, r.last + 1))?.due
    }

    /**
     * Pasang (atau ganti) tenggat di ujung baris tempat [at] berada; [due] null = hapus tenggatnya.
     * Bila baris itu belum berupa daftar centang, diberi kotak centang. Hasil: teks baru dan posisi kursor di ujung baris.
     */
    fun setAt(text: String, at: Int, due: Due?): Pair<String, Int> {
        val r = lineAt(text, at)
        var line = text.substring(r.first, r.last + 1)
        find(line)?.let { f -> line = line.removeRange(f.start, f.end) }
        line = line.trimEnd()
        if (due != null) {
            if (!line.startsWith(TextLists.BOX) && !line.startsWith(TextLists.DONE)) {
                line = TextLists.BOX + (TextLists.prefixOf(line)?.let { line.substring(it.length) } ?: line)
            }
            line = line + " " + format(due)
        }
        val out = text.substring(0, r.first) + line + text.substring(r.last + 1)
        return out to (r.first + line.length)
    }

    /** Teks tugas tanpa kotak centang dan tanpa tenggat. */
    fun taskText(line: String): String {
        var s = line
        find(s)?.let { f -> s = s.removeRange(f.start, f.end) }
        TextLists.prefixOf(s)?.let { s = s.substring(it.length) }
        return s.trim()
    }

    /** Semua tugas bertenggat (baris berkotak centang yang memuat tenggat) di [text]. */
    fun tasks(text: String): List<Task> {
        if (text.indexOf(MARK) < 0) return emptyList()
        val out = ArrayList<Task>()
        var start = 0
        for ((i, line) in text.split('\n').withIndex()) {
            val at = start
            start += line.length + 1
            val f = find(line) ?: continue
            val box = line.startsWith(TextLists.BOX)
            val done = line.startsWith(TextLists.DONE)
            if (!box && !done) continue
            out.add(Task(i, at, taskText(line), done, f.due))
        }
        return out
    }
}
