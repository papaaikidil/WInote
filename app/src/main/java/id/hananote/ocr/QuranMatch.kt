package id.hananote.ocr

import android.content.Context
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Mencocokkan hasil pindai ayat Al-Qur'an (yang belum sempurna) dengan teks Al-Qur'an, lalu mengembalikan ayat yang
 * cocok dalam rasm Utsmani lengkap dengan harakat, beserta nama surat dan nomor ayat.
 *
 * Teks Al-Qur'an: Tanzil Project (https://tanzil.net), CC BY 3.0, disalin apa adanya (termasuk catatan hak cipta) di
 * assets/quran/. "Simple Clean" (tanpa harakat) dipakai untuk mencari, "Uthmani" untuk hasil.
 *
 * Cara mencari: huruf hasil bacaan disederhanakan (harakat dibuang, bentuk alif/ya/ta marbutah disamakan), lalu tiap
 * tiga huruf berurutan "memilih" letaknya di mushaf. Letak dengan suara terbanyak dicocokkan huruf demi huruf
 * (Smith-Waterman), sehingga huruf yang salah baca, kata yang tergabung/terpisah, atau baris yang terlewat tetap
 * ketemu ayatnya.
 */
object QuranMatch {
    /** [text] = ayat (Utsmani) siap disisipkan; [reference] = "QS. Al-Baqarah [2]: 255". */
    class Found(val text: String, val reference: String, val verseCount: Int)

    private const val FIRST = 0x0621
    private const val LAST = 0x064A
    private const val ALPHA = LAST - FIRST + 1
    private const val KEYS = ALPHA * ALPHA * ALPHA
    private const val BUCKET = 24

    private class Data(
        val f: CharArray,
        /** Awal tiap ayat di [f]; elemen terakhir = panjang [f]. */
        val start: IntArray,
        val sura: IntArray,
        val aya: IntArray,
        val uthmani: Array<String>,
        val triStart: IntArray,
        val triPos: IntArray,
    )

    @Volatile private var cache: Data? = null

    private fun data(ctx: Context): Data = cache ?: synchronized(this) { cache ?: build(ctx).also { cache = it } }

    private fun verseLines(ctx: Context, name: String): List<String> =
        ctx.assets.open("quran/$name").bufferedReader(Charsets.UTF_8).useLines { seq ->
            seq.filter { it.isNotBlank() && !it.startsWith("#") }.toList()
        }

    private fun build(ctx: Context): Data {
        val simple = verseLines(ctx, "quran-simple-clean.txt")
        val uth = verseLines(ctx, "quran-uthmani.txt")
        check(simple.size == uth.size && simple.size > 6000) { "Teks Al-Qur'an tidak lengkap." }
        val n = simple.size
        val start = IntArray(n + 1)
        val sura = IntArray(n)
        val aya = IntArray(n)
        val sb = StringBuilder(340_000)
        simple.forEachIndexed { i, ln ->
            val p = ln.split('|', limit = 3)
            sura[i] = p[0].toInt()
            aya[i] = p[1].toInt()
            start[i] = sb.length
            fold(p[2], sb)
        }
        start[n] = sb.length
        val uthmani = Array(n) { uth[it].split('|', limit = 3)[2] }
        val f = CharArray(sb.length).also { sb.getChars(0, sb.length, it, 0) }
        // Indeks tiga huruf (CSR): letak setiap kombinasi tiga huruf di seluruh mushaf.
        val triStart = IntArray(KEYS + 1)
        for (p in 0..f.size - 3) triStart[key(f, p) + 1]++
        for (k in 0 until KEYS) triStart[k + 1] += triStart[k]
        val cur = triStart.copyOf()
        val triPos = IntArray(max(0, f.size - 2))
        for (p in 0..f.size - 3) { val k = key(f, p); triPos[cur[k]++] = p }
        return Data(f, start, sura, aya, uthmani, triStart, triPos)
    }

    private fun key(a: CharArray, i: Int): Int =
        ((a[i].code - FIRST) * ALPHA + (a[i + 1].code - FIRST)) * ALPHA + (a[i + 2].code - FIRST)

    /** Huruf dasar saja: harakat/tanda dibuang, alif/ya/ta marbutah/hamzah disamakan. */
    fun fold(s: CharSequence, out: StringBuilder) {
        for (ch in s) {
            val c = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا' // أ إ آ ٱ → ا
                'ى', 'ی', 'ئ' -> 'ي' // ى ی ئ → ي
                'ة' -> 'ه' // ة → ه
                'ؤ' -> 'و' // ؤ → و
                'ک' -> 'ك' // ک → ك
                else -> ch
            }
            if (c == 'ء' || c == 'ـ') continue // ء dan tatwil
            if (c.code in FIRST..LAST) out.append(c)
        }
    }

    /**
     * Cari ayat untuk hasil bacaan satu gambar atau lebih ([texts], masing-masing satu gambar). Null bila tidak ada
     * yang cukup yakin cocok.
     */
    fun find(ctx: Context, texts: List<String>): Found? {
        val d = data(ctx)
        val verses = sortedSetOf<Int>()
        for (t in texts) for (chunk in chunks(t)) {
            val hit = align(d, chunk) ?: continue
            for (v in versesIn(d, hit)) verses.add(v)
        }
        if (verses.isEmpty()) return null
        return format(d, verses.toList())
    }

    /** Teks panjang (beberapa halaman mushaf) dibagi per ±1000 huruf, dipotong di batas baris. */
    private fun chunks(text: String): List<String> {
        val out = ArrayList<String>()
        val buf = StringBuilder()
        var letters = 0
        for (line in text.split('\n')) {
            val n = StringBuilder().also { fold(line, it) }.length
            if (letters > 0 && letters + n > 1000) { out.add(buf.toString()); buf.setLength(0); letters = 0 }
            buf.append(line).append('\n')
            letters += n
        }
        if (letters > 0) out.add(buf.toString())
        return out
    }

    /** Kecocokan: [s, e) di mushaf (huruf dasar); [same] = huruf mushaf ke-(s+i) cocok dengan huruf bacaan. */
    private class Hit(val s: Int, val e: Int, val same: BooleanArray)

    /** Letak di mushaf (huruf dasar) yang paling cocok dengan [text], atau null. */
    private fun align(d: Data, text: String): Hit? {
        val q = StringBuilder().also { fold(text, it) }.toString().toCharArray()
        val l = q.size
        if (l < 12) return null
        val n = d.f.size
        // 1. Suara: tiap tiga huruf memilih letak (selisih letak mushaf - letak bacaan), dikelompokkan per 24 huruf.
        val off = l / BUCKET + 2
        val votes = FloatArray(n / BUCKET + off + 3)
        for (i in 0..l - 3) {
            val k = key(q, i)
            val from = d.triStart[k]
            val to = d.triStart[k + 1]
            val c = to - from
            if (c == 0 || c > 3000) continue
            val w = ln(n.toFloat() / c)
            for (j in from until to) {
                val b = Math.floorDiv(d.triPos[j] - i, BUCKET) + off
                if (b < 1 || b >= votes.size - 1) continue
                votes[b] += w
                votes[b - 1] += w / 2
                votes[b + 1] += w / 2
            }
        }
        // 2. Tiga calon terkuat yang letaknya berjauhan, dicocokkan huruf demi huruf.
        val picks = ArrayList<Int>()
        val sep = l / BUCKET + 4
        repeat(3) {
            var best = -1
            for (b in votes.indices) {
                if (votes[b] <= 0f || picks.any { kotlin.math.abs(it - b) <= sep }) continue
                if (best < 0 || votes[b] > votes[best]) best = b
            }
            if (best >= 0) picks.add(best)
        }
        val margin = max(60, l / 3)
        var result: Hit? = null
        var bestScore = 0
        var h = IntArray(0)
        for (b in picks) {
            val center = (b - off) * BUCKET
            val lo = (center - margin).coerceIn(0, n)
            val hi = (center + l + margin).coerceIn(0, n)
            val r = hi - lo
            if (r <= 0) continue
            val w = r + 1
            if (h.size < (l + 1) * w) h = IntArray((l + 1) * w)
            java.util.Arrays.fill(h, 0, (l + 1) * w, 0)
            var top = 0
            var ti = 0
            var tj = 0
            for (i in 1..l) {
                val a = q[i - 1]
                val row = i * w
                val prev = (i - 1) * w
                for (j in 1..r) {
                    var v = h[prev + j - 1] + if (a == d.f[lo + j - 1]) 10 else -5
                    val up = h[prev + j] - 6 // huruf bacaan berlebih (salah baca, coretan)
                    if (up > v) v = up
                    val left = h[row + j - 1] - 3 // huruf mushaf terlewat (baris tidak terbaca)
                    if (left > v) v = left
                    if (v < 0) v = 0
                    h[row + j] = v
                    if (v > top) { top = v; ti = i; tj = j }
                }
            }
            if (top <= bestScore) continue
            // Telusur balik ke awal kecocokan, sambil menandai huruf mushaf yang cocok.
            var i = ti
            var j = tj
            val same = BooleanArray(tj)
            while (i > 0 && j > 0 && h[i * w + j] > 0) {
                val v = h[i * w + j]
                val eq = q[i - 1] == d.f[lo + j - 1]
                when {
                    v == h[(i - 1) * w + j - 1] + (if (eq) 10 else -5) -> { if (eq) same[j - 1] = true; i--; j-- }
                    v == h[(i - 1) * w + j] - 6 -> i--
                    else -> j--
                }
            }
            val s = lo + j
            val e = lo + tj
            // Cukup yakin: skor ≥ 200 (±20 huruf cocok), rata-rata ≥ 2,5 per huruf mushaf yang dilalui, dan rentangnya
            // wajar dibanding panjang bacaan.
            if (top >= 200 && top >= 2.5f * (e - s) && e - s <= 2 * l + 60) {
                bestScore = top
                result = Hit(s, e, same.copyOfRange(j, tj))
            }
        }
        return result
    }

    /**
     * Ayat yang tercakup. Ayat di ujung kecocokan hanya diambil bila jelas terbaca (≥ 60% hurufnya cocok, atau ≥ 20
     * huruf), karena di ujung, huruf bacaan yang bukan ayat bisa kebetulan mirip; ayat di antaranya selalu diambil.
     */
    private fun versesIn(d: Data, hit: Hit): List<Int> {
        val s = hit.s
        val e = hit.e
        var lo = 0
        var hi = d.sura.size - 1
        while (lo < hi) { val m = (lo + hi + 1) / 2; if (d.start[m] <= s) lo = m else hi = m - 1 }
        val touched = ArrayList<Int>()
        val strong = ArrayList<Boolean>()
        var v = lo
        while (v < d.sura.size && d.start[v] < e) {
            val a = max(d.start[v], s)
            val b = min(d.start[v + 1], e)
            if (b > a) {
                var same = 0
                for (p in a until b) if (hit.same[p - s]) same++
                val len = d.start[v + 1] - d.start[v]
                touched.add(v)
                strong.add(same >= 0.6f * len || same >= 20)
            }
            v++
        }
        if (touched.size == 1) return touched // kecocokan sudah diterima; satu baris di tengah ayat panjang
        val first = strong.indexOf(true)
        if (first < 0) return emptyList()
        return touched.subList(first, strong.lastIndexOf(true) + 1)
    }

    private fun arabicDigits(n: Int) = n.toString().map { (it - '0' + 0x0660).toChar() }.joinToString("")

    private fun format(d: Data, verses: List<Int>): Found {
        val basmala = d.uthmani[0]
        val groups = ArrayList<MutableList<Int>>()
        for (v in verses) {
            val g = groups.lastOrNull()
            if (g != null && g.last() + 1 == v && d.sura[v] == d.sura[g.last()]) g.add(v) else groups.add(mutableListOf(v))
        }
        val blocks = ArrayList<String>()
        val refs = ArrayList<String>()
        for (g in groups) {
            val s = d.sura[g.first()]
            val sb = StringBuilder()
            g.forEachIndexed { k, v ->
                var t = d.uthmani[v]
                if (d.aya[v] == 1 && s != 1 && s != 9 && t.startsWith("$basmala ")) {
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(basmala).append('\n')
                    t = t.removePrefix("$basmala ")
                } else if (k > 0) sb.append(' ')
                sb.append(t).append(" ﴿").append(arabicDigits(d.aya[v])).append('﴾')
            }
            val a = d.aya[g.first()]
            val b = d.aya[g.last()]
            val ref = "QS. ${SURA.getOrElse(s - 1) { "Surat $s" }} [$s]: $a" + if (b != a) "–$b" else ""
            refs.add(ref)
            blocks.add("$sb\n($ref)")
        }
        return Found(blocks.joinToString("\n\n"), refs.joinToString("; "), verses.size)
    }

    /** Nama surat (ejaan Latin yang lazim di Indonesia). */
    private val SURA = listOf(
        "Al-Fatihah", "Al-Baqarah", "Ali 'Imran", "An-Nisa'", "Al-Ma'idah", "Al-An'am", "Al-A'raf", "Al-Anfal",
        "At-Taubah", "Yunus", "Hud", "Yusuf", "Ar-Ra'd", "Ibrahim", "Al-Hijr", "An-Nahl", "Al-Isra'", "Al-Kahf",
        "Maryam", "Taha", "Al-Anbiya'", "Al-Hajj", "Al-Mu'minun", "An-Nur", "Al-Furqan", "Asy-Syu'ara'", "An-Naml",
        "Al-Qasas", "Al-'Ankabut", "Ar-Rum", "Luqman", "As-Sajdah", "Al-Ahzab", "Saba'", "Fatir", "Yasin",
        "As-Saffat", "Sad", "Az-Zumar", "Gafir", "Fussilat", "Asy-Syura", "Az-Zukhruf", "Ad-Dukhan", "Al-Jasiyah",
        "Al-Ahqaf", "Muhammad", "Al-Fath", "Al-Hujurat", "Qaf", "Az-Zariyat", "At-Tur", "An-Najm", "Al-Qamar",
        "Ar-Rahman", "Al-Waqi'ah", "Al-Hadid", "Al-Mujadalah", "Al-Hasyr", "Al-Mumtahanah", "As-Saff", "Al-Jumu'ah",
        "Al-Munafiqun", "At-Tagabun", "At-Talaq", "At-Tahrim", "Al-Mulk", "Al-Qalam", "Al-Haqqah", "Al-Ma'arij",
        "Nuh", "Al-Jinn", "Al-Muzzammil", "Al-Muddassir", "Al-Qiyamah", "Al-Insan", "Al-Mursalat", "An-Naba'",
        "An-Nazi'at", "'Abasa", "At-Takwir", "Al-Infitar", "Al-Mutaffifin", "Al-Insyiqaq", "Al-Buruj", "At-Tariq",
        "Al-A'la", "Al-Gasyiyah", "Al-Fajr", "Al-Balad", "Asy-Syams", "Al-Lail", "Ad-Duha", "Asy-Syarh", "At-Tin",
        "Al-'Alaq", "Al-Qadr", "Al-Bayyinah", "Az-Zalzalah", "Al-'Adiyat", "Al-Qari'ah", "At-Takasur", "Al-'Asr",
        "Al-Humazah", "Al-Fil", "Quraisy", "Al-Ma'un", "Al-Kausar", "Al-Kafirun", "An-Nasr", "Al-Lahab", "Al-Ikhlas",
        "Al-Falaq", "An-Nas",
    )
}
