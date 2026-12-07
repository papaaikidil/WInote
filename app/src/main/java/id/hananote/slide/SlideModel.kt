package id.hananote.slide

import id.hananote.data.ShapeFill
import id.hananote.data.ShapeGeom

/**
 * Isi presentasi PowerPoint yang sudah dibaca, sebelum ditata jadi halaman WInote. Semua ukuran dalam poin
 * (1/72 inci), posisi dari kiri atas slide, warna ARGB.
 */
class SlideException(message: String) : Exception(message)

class PImage(val bytes: ByteArray, val ext: String)

class PRun(
    val text: String,
    val size: Float,
    val color: Int,
    val bold: Boolean,
    val italic: Boolean,
    val underline: Boolean,
    val strike: Boolean,
    val font: String,
)

object PAlign {
    const val LEFT = 0
    const val CENTER = 1
    const val RIGHT = 2
    const val JUSTIFY = 3
}

class PPara(
    val runs: List<PRun>,
    val align: Int,
    val level: Int,
    /** Jarak kiri teks dari tepi kotak teks, dan geser baris pertama (negatif = menggantung untuk butir). */
    val marL: Float,
    val indent: Float,
    /** Tanda butir yang sudah jadi ("•", "1.", "a)"), kosong bila tanpa butir. */
    val bullet: String,
    val spaceBefore: Float,
    val spaceAfter: Float,
    /** Kelipatan jarak baris (1 = biasa); 0 bila memakai [linePts]. */
    val lineSpacing: Float,
    val linePts: Float,
    /** Ukuran, warna, dan font paragraf (untuk paragraf kosong, dan sebagai gaya yang dominan). */
    val size: Float,
    val color: Int,
    val font: String,
) {
    val text: String get() = runs.joinToString("") { it.text }
}

object PAnchor {
    const val TOP = 0
    const val MIDDLE = 1
    const val BOTTOM = 2
}

class PText(
    val paras: List<PPara>,
    val insL: Float,
    val insT: Float,
    val insR: Float,
    val insB: Float,
    val anchor: Int,
    val wrap: Boolean,
    /** Teks diputar tegak (vert270 dan sebagainya); ditampilkan mendatar di WInote. */
    val vertical: Boolean = false,
) {
    val isBlank: Boolean get() = paras.all { p -> p.runs.all { it.text.isBlank() } }
}

sealed class PEl(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val rot: Float,
    val flipH: Boolean,
    val flipV: Boolean,
) {
    /** Nomor bentuk di slide (untuk animasi). */
    var spid: String = ""
    /** Kelompok PowerPoint (grpSp); 0 bila tidak dikelompokkan. */
    var group: Int = 0
    /** Bagian dari master/tata letak (hiasan yang sama di tiap slide). */
    var fromMaster: Boolean = false
}

class PShape(
    x: Float, y: Float, w: Float, h: Float, rot: Float, flipH: Boolean, flipV: Boolean,
    val geom: ShapeGeom,
    val fill: ShapeFill,
    val line: Int,
    val lineWidth: Float,
    val dash: Int,
    val head: Int,
    val tail: Int,
    val text: PText?,
    /** Bentuk berisi gambar (blipFill). */
    val image: PImage? = null,
    val shadow: Boolean = false,
) : PEl(x, y, w, h, rot, flipH, flipV)

class PPic(
    x: Float, y: Float, w: Float, h: Float, rot: Float, flipH: Boolean, flipV: Boolean,
    val image: PImage,
    /** Bagian gambar yang tampil (kiri, atas, kanan, bawah; 0..1). */
    val crop: FloatArray,
) : PEl(x, y, w, h, rot, flipH, flipV)

class PCell(val text: PText, val fill: Int)

class PTable(
    x: Float, y: Float, w: Float, h: Float,
    val colW: FloatArray,
    val rowH: FloatArray,
    /** rows × cols; null untuk sel yang tertutup sel gabungan. */
    val cells: List<PCell?>,
    /** Sel gabungan: baris, kolom, banyak baris, banyak kolom. */
    val merges: List<IntArray>,
    val border: Int,
    val borderWidth: Float,
    val header: Boolean,
) : PEl(x, y, w, h, 0f, false, false) {
    val rows: Int get() = rowH.size
    val cols: Int get() = colW.size
}

/** Satu deret data grafik. */
class PSeries(val name: String, val values: List<Double?>, val color: Int, val pointColors: List<Int>)

/**
 * Grafik dari angka yang tersimpan di presentasi: kolom/batang (berdampingan atau bertumpuk), garis, area, pai,
 * atau donat.
 */
class PChart(
    x: Float, y: Float, w: Float, h: Float,
    val kind: String,
    val stacked: Boolean,
    val title: String,
    val categories: List<String>,
    val series: List<PSeries>,
    val legend: Boolean,
    val textSize: Float,
) : PEl(x, y, w, h, 0f, false, false)

/** Grafik atau isi lain yang belum bisa digambar: ditampilkan sebagai kotak berlabel. */
class PPlaceholder(x: Float, y: Float, w: Float, h: Float, val label: String) : PEl(x, y, w, h, 0f, false, false)

/** Animasi masuk satu bentuk (atau paragraf [paraFrom]..[paraTo] di dalamnya; -1 = seluruh bentuk). */
class PAnim(val spid: String, val paraFrom: Int, val paraTo: Int, val step: Int, val effect: String)

class PSlide(
    val background: Int,
    /** Latar gradasi (null bila satu warna atau gambar). */
    val backgroundFill: ShapeFill?,
    val backgroundImage: PImage?,
    val elements: List<PEl>,
    /** Nama SlideTransition WInote; "" bila tanpa transisi. */
    val transition: String,
    val anims: List<PAnim>,
    val notes: String,
    val hidden: Boolean,
)

class PDeck(val width: Float, val height: Float, val slides: List<PSlide>) {
    /** Isi yang dilewati karena belum didukung (mis. "2 grafik", "1 gambar EMF"). */
    val skipped = LinkedHashMap<String, Int>()
}
