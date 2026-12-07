package id.hananote.data

/**
 * Pencocokan teks untuk pencarian. Tidak membedakan huruf besar-kecil; untuk tulisan Arab juga tidak membedakan
 * harakat, tatwil, bentuk alif (أ إ آ ٱ → ا), ta marbutah dan ha (ة → ه), alif maqsurah dan ya (ى → ي), hamzah di
 * atas wau/ya (ؤ → و, ئ → ي), serta angka Arab (٣) dan angka biasa (3). Jadi "الله" menemukan "اللّٰه" dan
 * "مدرسة" menemukan "مدرسه".
 */
object TextFold {

    /** Satu kecocokan di teks asli: [start] sampai sebelum [end]. */
    class Match(val start: Int, val end: Int) {
        val length get() = end - start
    }

    fun isArabic(c: Char): Boolean =
        c in '\u0600'..'\u06FF' || c in '\u0750'..'\u077F' || c in '\u08A0'..'\u08FF' ||
            c in '\uFB50'..'\uFDFF' || c in '\uFE70'..'\uFEFF'

    fun hasArabic(s: CharSequence): Boolean {
        for (c in s) if (isArabic(c)) return true
        return false
    }

    /** Arah paragraf menurut huruf berarah pertamanya: true bila huruf Arab (atau Ibrani) muncul sebelum huruf Latin. */
    fun startsRightToLeft(s: CharSequence): Boolean {
        for (c in s) {
            when (Character.getDirectionality(c)) {
                Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
                Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
            }
        }
        return false
    }

    /** Harakat, tanda baca Al-Qur'an, dan tatwil: tidak ikut dibandingkan. */
    private fun ignorable(c: Char): Boolean =
        c in '\u064B'..'\u065F' || c == '\u0670' || c == '\u0640' || c in '\u0610'..'\u061A' || c in '\u06D6'..'\u06ED'

    private fun base(c: Char): Char = when (c) {
        '\u0622', '\u0623', '\u0625', '\u0671', '\u0672', '\u0673' -> '\u0627'
        '\u0629' -> '\u0647'
        '\u0649', '\u0626', '\u06CC' -> '\u064A'
        '\u0624' -> '\u0648'
        '\u06A9' -> '\u0643'
        in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
        in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
        else -> c.lowercaseChar()
    }

    /** Teks yang sudah dinormalkan, dan letak tiap hurufnya di teks asli ([orig] sepanjang teks + 1). */
    class Folded(val text: String, val orig: IntArray)

    fun fold(s: String): Folded {
        val sb = StringBuilder(s.length)
        val orig = IntArray(s.length + 1)
        for (i in s.indices) {
            val c = s[i]
            if (ignorable(c)) continue
            orig[sb.length] = i
            sb.append(base(c))
        }
        orig[sb.length] = s.length
        return Folded(sb.toString(), orig)
    }

    /** Kata kunci perlu dinormalkan (ada huruf Arab atau angka); selain itu cukup cari biasa. */
    private fun needsFold(q: String): Boolean {
        for (c in q) if (isArabic(c) || c in '0'..'9') return true
        return false
    }

    /** Semua letak [q] di [text]. */
    fun find(text: String, q: String, limit: Int = Int.MAX_VALUE): List<Match> {
        if (q.isEmpty() || text.isEmpty()) return emptyList()
        val out = ArrayList<Match>()
        if (!needsFold(q)) {
            if (text.length < q.length) return out
            var at = text.indexOf(q, 0, ignoreCase = true)
            while (at >= 0 && out.size < limit) {
                out.add(Match(at, at + q.length))
                at = text.indexOf(q, at + q.length, ignoreCase = true)
            }
            return out
        }
        val key = fold(q).text
        if (key.isEmpty()) return out
        val f = fold(text)
        var at = f.text.indexOf(key)
        while (at >= 0 && out.size < limit) {
            val start = f.orig[at]
            var end = f.orig[at + key.length - 1] + 1
            // Harakat sesudah huruf terakhir ikut tercakup.
            while (end < text.length && ignorable(text[end])) end++
            out.add(Match(start, end))
            at = f.text.indexOf(key, at + key.length)
        }
        return out
    }

    fun first(text: String, q: String): Match? = find(text, q, 1).firstOrNull()
}
