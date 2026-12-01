import id.hananote.word.*
import java.io.File

/** Ringkasan isi dokumen Word yang terbaca, lalu pemeriksaan isi yang diharapkan dari contoh buat.py. */
fun ringkas(d: WDoc): String {
    val sb = StringBuilder()
    sb.append("kertas %.0fx%.0f batas %.0f/%.0f/%.0f/%.0f font '%s' %.1f pt\n".format(d.pageW, d.pageH, d.marginL, d.marginT, d.marginR, d.marginB, d.font, d.size))
    fun para(p: WPara, ind: String) {
        sb.append(ind).append("P[al=${p.align} kiri=${p.left} awal=${p.firstLine} sb=${p.before} ss=${p.after} br=${p.line}/${p.lineExact}${if (p.pageBreakBefore) " PB" else ""}${p.list?.let { " L='$it'" } ?: ""}${if (p.images.isNotEmpty()) " IMG=" + p.images.joinToString { "${it.ext} ${it.w.toInt()}x${it.h.toInt()} ${it.bytes.size}B" } else ""}] ")
        for (r in p.runs) {
            val f = (if (r.bold) "B" else "") + (if (r.italic) "I" else "") + (if (r.underline) "U" else "") + (if (r.strike) "S" else "")
            sb.append("{").append(r.text.replace("\n", "⏎").replace("\t", "⇥")).append("|").append(f).append(" ").append(r.size)
            if (r.color != BLACK) sb.append(" #%06X".format(r.color and 0xFFFFFF))
            if (r.font.isNotEmpty()) sb.append(" ").append(r.font)
            sb.append("}")
        }
        sb.append("\n")
    }
    for (b in d.blocks) when (b) {
        is WPara -> para(b, "")
        is WBreak -> sb.append("---- halaman baru ----\n")
        is WTable -> {
            sb.append("TABEL grid=${b.grid.map { it.toInt() }} garis=${b.borders} ind=${b.indent}\n")
            b.rows.forEachIndexed { i, r ->
                sb.append("  baris $i tinggi=${r.height} lewati=${r.skip}\n")
                for (c in r.cells) {
                    sb.append("    sel span=${c.span} vm=${c.vMerge} isi=${if (c.fill != 0) "#%06X".format(c.fill and 0xFFFFFF) else "-"}\n")
                    for (p in c.paras) para(p, "      ")
                }
            }
        }
    }
    return sb.toString()
}

fun main(args: Array<String>) {
    var fail = 0
    fun cek(c: Boolean, m: String) { if (c) println("OK  $m") else { println("GAGAL  $m"); fail++ } }
    for (path in args) {
        println("===== $path")
        val d = try { WordFiles.read(File(path).readBytes()) } catch (e: Exception) { println("GALAT: $e"); e.printStackTrace(); fail++; continue }
        val text = ringkas(d)
        println(text)
        val paras = d.blocks.filterIsInstance<WPara>()
        val all = paras.joinToString("\n") { it.text }
        val tables = d.blocks.filterIsInstance<WTable>()
        cek(kotlin.math.abs(d.pageW - 595f) < 3 && kotlin.math.abs(d.pageH - 842f) < 3, "$path: kertas A4")
        cek(all.contains("Laporan Penyulingan"), "$path: judul")
        val head = paras.first { it.text.contains("Laporan Penyulingan") }
        cek(head.runs.first().size >= 13f, "$path: judul lebih besar (${head.runs.first().size})")
        val p = paras.first { it.text.startsWith("Paragraf biasa") }
        cek(p.runs.any { it.text == "tebal" && it.bold }, "$path: tebal")
        cek(p.runs.any { it.text == "miring" && it.italic }, "$path: miring")
        cek(p.runs.any { it.text == "garis bawah" && it.underline }, "$path: garis bawah")
        cek(p.runs.any { it.text.contains("coret") && it.strike }, "$path: coret")
        cek(p.runs.any { it.text == "merah besar" && it.size == 16f && (it.color and 0xFFFFFF) == 0xC01010 }, "$path: merah 16 pt")
        cek(paras.first { it.text == "Rata tengah" }.align == WAlign.CENTER, "$path: rata tengah")
        cek(paras.first { it.text == "Rata kanan" }.align == WAlign.RIGHT, "$path: rata kanan")
        val j = paras.first { it.text.startsWith("Paragraf rata kanan-kiri") }
        cek(j.align == WAlign.JUSTIFY && j.firstLine > 30f, "$path: rata kanan-kiri + indentasi baris pertama (${j.firstLine})")
        cek(paras.any { it.text == "Nama\t: Wildan" }, "$path: tab")
        cek(paras.first { it.text == "Butir pertama" }.list == "• ", "$path: daftar berpoin")
        val n1 = paras.first { it.text == "Langkah satu" }.list
        val n3 = paras.first { it.text == "Langkah tiga" }.list
        cek(n1 == "1. " && n3 == "3. ", "$path: daftar bernomor ($n1 / $n3)")
        cek(tables.size == 1, "$path: satu tabel")
        tables.firstOrNull()?.let { t ->
            cek(t.grid.size == 3, "$path: tabel 3 kolom (${t.grid.size})")
            cek(t.rows.size == 4, "$path: tabel 4 baris (${t.rows.size})")
            cek(t.borders, "$path: tabel bergaris")
            val c0 = t.rows[0].cells[0]
            cek(c0.paras.first().text == "Bahan" && c0.paras.first().runs.first().bold, "$path: judul tabel tebal")
            cek((c0.fill and 0xFFFFFF) == 0xD9EAD3, "$path: warna sel judul")
            cek(t.rows[1].cells.getOrNull(2)?.vMerge == 1 && t.rows[2].cells.getOrNull(2)?.vMerge == 2, "$path: sel gabung ke bawah")
            cek(t.rows[3].cells[0].span == 2, "$path: sel gabung ke samping")
            cek(t.rows[1].cells[2].paras.joinToString("\n") { it.text }.contains("Disuling sore"), "$path: isi sel bergabung")
        }
        cek(paras.any { it.images.any { im -> im.ext == "png" && im.w in 150f..190f } }, "$path: gambar logo ±170 pt")
        val bi = d.blocks.indexOfFirst { it is WPara && it.text.contains("Sebelum pemisah") }
        val after = d.blocks.drop(bi + 1).firstOrNull { it is WPara || it is WBreak }
        val next = d.blocks.drop(bi + 1).firstOrNull { it is WPara } as? WPara
        cek(bi >= 0 && next?.text?.contains("Sesudah") == true && (after == WBreak || next.pageBreakBefore), "$path: pemisah halaman")
        cek(paras.count { it.text.startsWith("Baris isi nomor") } == 60, "$path: 60 baris isi")
    }
    println(if (fail == 0) "LULUS" else "GAGAL $fail")
    if (fail > 0) kotlin.system.exitProcess(1)
}
