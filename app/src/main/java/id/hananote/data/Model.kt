package id.hananote.data

import android.graphics.RectF
import android.text.StaticLayout
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Jenis goresan. Urutannya tersimpan di berkas, jadi jenis baru selalu ditambahkan di akhir.
 * LINE dipakai untuk bentuk (garis lurus, kotak, lingkaran, dan lainnya) dan tidak tampil di baki alat.
 */
enum class Tool(val label: String) {
    PEN("Pena"),
    PENCIL("Pensil"),
    BRUSH("Kuas"),
    MARKER("Spidol"),
    HIGHLIGHTER("Stabilo"),
    ERASER("Penghapus"),
    LINE("Bentuk"),
    WATERCOLOR("Cat air"),
    /** Selotip hafalan: bukan goresan, hanya menyimpan warna dan ketebalan alat Selotip. */
    TAPE("Selotip"),
    /** Qalam untuk khat Arab: ujung pipih ±70°, tarikan mendatar tebal dan alif ramping. */
    QALAM("Qalam"),
    /** Huruf gelembung: isi berwarna dengan garis luar; goresan yang bertemu menyatu tanpa garis di antaranya. */
    BUBBLE("Gelembung");

    val minWidth: Float
        get() = when (this) {
            PEN -> 0.8f; PENCIL -> 0.6f; BRUSH -> 2f; MARKER -> 2f; HIGHLIGHTER -> 6f; ERASER -> 4f; LINE -> 0.8f
            WATERCOLOR -> 4f; TAPE -> 4f; QALAM -> 2f; BUBBLE -> 6f
        }
    val maxWidth: Float
        get() = when (this) {
            PEN -> 8f; PENCIL -> 6f; BRUSH -> 24f; MARKER -> 16f; HIGHLIGHTER -> 30f; ERASER -> 40f; LINE -> 12f
            WATERCOLOR -> 48f; TAPE -> 60f; QALAM -> 30f; BUBBLE -> 60f
        }
    val defaultWidth: Float
        get() = when (this) {
            PEN -> 2f; PENCIL -> 1.6f; BRUSH -> 6f; MARKER -> 5f; HIGHLIGHTER -> 14f; ERASER -> 12f; LINE -> 2f
            WATERCOLOR -> 16f; TAPE -> 16f; QALAM -> 5f; BUBBLE -> 18f
        }
    /** Tiga ukuran cepat yang ditampilkan di bilah alat. */
    val presets: List<Float>
        get() = when (this) {
            PEN -> listOf(1.2f, 2f, 3.5f)
            PENCIL -> listOf(1f, 1.6f, 3f)
            BRUSH -> listOf(4f, 8f, 14f)
            MARKER -> listOf(3f, 5f, 9f)
            HIGHLIGHTER -> listOf(9f, 14f, 22f)
            ERASER -> listOf(6f, 12f, 24f)
            LINE -> listOf(1.2f, 2f, 4f)
            WATERCOLOR -> listOf(8f, 16f, 30f)
            TAPE -> listOf(10f, 16f, 28f)
            QALAM -> listOf(3.5f, 5f, 8f)
            BUBBLE -> listOf(10f, 18f, 30f)
        }

    /** Alat yang digambar di bawah teks dan tulisan (seperti cat di atas kertas). */
    val underlay: Boolean get() = this == HIGHLIGHTER || this == WATERCOLOR

    /** Goresan alat ini adalah tulisan yang bisa dibaca jadi teks. */
    val isWriting: Boolean get() = this == PEN || this == PENCIL || this == BRUSH || this == MARKER

    companion object {
        /** Alat yang tampil di baki, berurutan. */
        val tray = listOf(PEN, PENCIL, BRUSH, QALAM, BUBBLE, WATERCOLOR, MARKER, HIGHLIGHTER, ERASER)
    }
}

/**
 * Cara penghapus bekerja. BRUSH: kuas lembut yang memudarkan apa pun di bawahnya sedikit demi sedikit
 * (tepi bergradasi, makin ditekan makin kuat); PARTIAL: memotong bagian goresan yang tersapu;
 * WHOLE: menghapus goresan utuh.
 */
enum class EraserMode(val label: String) { BRUSH("Kuas halus"), PARTIAL("Sebagian"), WHOLE("Goresan utuh") }

/** Cara kanvas menanggapi sentuhan pena. */
/** Cara menyentuh halaman: menulis (pensil), bentuk, memilih, mengetik (mode teks), atau menempel selotip. */
enum class InputMode { INK, SHAPE, SELECT, TYPE, TAPE, PDF }

/**
 * Bentuk selotip hafalan. Urutannya tersimpan di berkas, jadi bentuk baru selalu ditambahkan di akhir.
 * STRAIGHT: pita lurus mengikuti arah tarikan; FREE: pita mengikuti jalur tarikan; lainnya: bidang penuh
 * seukuran kotak yang ditarik.
 */
enum class TapeShape(val label: String) {
    STRAIGHT("Lurus"), FREE("Bebas"), RECT("Kotak"), ROUNDED("Kotak tumpul"), ELLIPSE("Lingkaran"),
    TRIANGLE("Segitiga"), DIAMOND("Belah ketupat"), HEXAGON("Segi enam"), STAR("Bintang"), HEART("Hati"),
    ;

    /** Pita (ditarik seperti goresan): Lurus atau Bebas. Selain itu bidang berbentuk. */
    val isBand: Boolean get() = this == STRAIGHT || this == FREE

    companion object {
        /** Tipe pita. */
        val BANDS: List<TapeShape> = entries.filter { it.isBand }
        /** Bentuk bidang (kotak, lingkaran, bintang, ...). */
        val AREAS: List<TapeShape> = entries.filter { !it.isBand }
    }
}

/** Warna selotip: lembut tapi cukup pekat untuk menutupi tulisan. */
val TapeColors: List<Int> = listOf(
    0xFFE9746C.toInt(), // merah salem
    0xFFF2B33D.toInt(), // kuning mustard
    0xFF6CC08B.toInt(), // hijau mint
    0xFF5CA8E0.toInt(), // biru langit
    0xFFA58BDB.toInt(), // ungu lavender
    0xFFF19AC0.toInt(), // merah muda
    0xFF8A8F98.toInt(), // abu-abu
    0xFF2E3138.toInt(), // hitam
)

enum class ShapeKind(val label: String) {
    LINE("Garis"), ARROW("Panah"), RECT("Kotak"), ROUNDED("Kotak tumpul"), ELLIPSE("Lingkaran"), TRIANGLE("Segitiga"),
    DIAMOND("Belah ketupat"), HEXAGON("Segi enam"), STAR("Bintang"), HEART("Hati"),
}

val StickyColors: List<Int> = listOf(
    0xFFFFE98A.toInt(), 0xFFFFC7D9.toInt(), 0xFFCBEDB8.toInt(),
    0xFFC2E4FF.toInt(), 0xFFFFD4A6.toInt(), 0xFFE3D3FF.toInt(),
)

/**
 * Benda yang ditempel di halaman. Posisi dan ukuran dalam poin, untuk kotak sebelum diputar.
 * [rotation] dalam derajat searah jarum jam, berporos di tengah kotak.
 * Benda tidak diubah setelah dibuat; menggeser, memutar, atau mengubah ukuran membuat salinan baru.
 */
sealed class PageItem(val x: Float, val y: Float, val w: Float, val h: Float, val rotation: Float) {
    /** Nomor tetap benda: tetap sama walau benda digeser, diputar, atau diubah. Tulisan yang menempel memakainya. */
    var id: Long = newId()
    /** Kelompok benda; 0 bila tidak dikelompokkan. */
    var group: Long = 0L
    /** Urutan lapisan di halaman (bersama teks dan coretan): makin besar makin di depan. */
    var z: Long = 0L

    /**
     * Bekas kuas penghapus lembut yang menempel pada benda ini, dalam koordinat isi benda (0..1; untuk gambar:
     * seluruh gambar aslinya). Ikut tergeser, terputar, terbalik, dan terpotong bersama bendanya.
     */
    var masks: List<Stroke>? = null
    /** Bekas penghapus dalam koordinat halaman (dihitung sekali, tidak disimpan). */
    @Volatile var pageMasks: List<Stroke>? = null
    /** Animasi masuk saat halaman diputar sebagai slide; null: langsung tampil. */
    var anim: SlideAnim? = null
    /** Dikunci: tidak bisa digeser, diubah ukurannya, diputar, atau terhapus penghapus (isinya tetap bisa disunting). */
    var locked: Boolean = false
    /** Teks ketik di sekitarnya mengalir minggir (seperti "Wrap text: Square" di Word). */
    var wrap: Boolean = false
    /** Jarak teks yang minggir dari benda ini (poin); negatif = otomatis menurut ukuran huruf. */
    var wrapGap: Float = -1f

    /** Salinan dengan satu bekas penghapus lembut tambahan ([m] dalam koordinat isi benda). */
    fun withMask(m: Stroke): PageItem = placed(x, y, w, h).also { it.masks = masks.orEmpty() + m }

    protected abstract fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float): PageItem

    /** Salinan di tempat atau ukuran lain, dengan nomor dan kelompok yang sama. */
    fun placed(x: Float, y: Float, w: Float, h: Float, rotation: Float = this.rotation): PageItem =
        copyAt(x, y, w, h, rotation).keepFrom(this)

    /** Salinan membawa nomor, kelompok, dan lapisan benda asalnya. */
    protected fun <T : PageItem> T.keepFrom(src: PageItem): T {
        id = src.id
        group = src.group
        z = src.z
        masks = src.masks
        anim = src.anim
        locked = src.locked
        wrap = src.wrap
        wrapGap = src.wrapGap
        return this
    }

    /** Titik ini berada di dalam benda (memperhitungkan putaran), dengan kelonggaran [pad]. */
    fun containsPoint(px: Float, py: Float, pad: Float = 0f): Boolean {
        var dx = px - cx
        var dy = py - cy
        if (rotation != 0f) {
            val r = Math.toRadians(rotation.toDouble())
            val c = cos(r).toFloat()
            val s = sin(r).toFloat()
            val lx = dx * c + dy * s
            val ly = -dx * s + dy * c
            dx = lx
            dy = ly
        }
        return abs(dx) <= w / 2f + pad && abs(dy) <= h / 2f + pad
    }

    abstract val kindLabel: String
    /** Tulisan tangan di atas benda ini ikut pindah dan terhapus bersamanya. */
    open val carriesInk: Boolean get() = true
    /** Gambar menjaga perbandingan sisi saat diubah ukurannya. */
    open val keepAspect: Boolean get() = false
    /** Benda ini bisa diputar. */
    open val canRotate: Boolean get() = false
    val cx: Float get() = x + w / 2f
    val cy: Float get() = y + h / 2f

    companion object {
        private val counter = java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis() * 1000L)

        /** Nomor baru yang belum pernah dipakai. */
        fun newId(): Long = counter.incrementAndGet()

        /** Sudut dalam rentang -180..180 derajat. */
        fun normalizeDeg(d: Float): Float {
            var r = d % 360f
            if (r > 180f) r -= 360f
            if (r <= -180f) r += 360f
            return if (abs(r) < 0.01f) 0f else r
        }
    }
}

/**
 * Bayangan gambar. [distance] seberapa jauh gambar seolah terangkat dari kertas (poin), [blur] kelembutan
 * tepi bayangan (poin), [opacity] kepekatan 0..1. [angle] arah jatuhnya bayangan dalam derajat
 * (0 = ke kanan, 90 = ke bawah, 180 = ke kiri, 270 = ke atas); bawaannya jatuh ke bawah agak ke kanan (cahaya dari kiri atas).
 */
data class Shadow(val distance: Float, val blur: Float, val opacity: Float, val angle: Float = DEFAULT_ANGLE) {
    /** Sama dengan [o] selain arahnya. */
    fun sameLook(o: Shadow) = distance == o.distance && blur == o.blur && opacity == o.opacity

    companion object {
        const val DEFAULT_ANGLE = 70f
        val RAISED = Shadow(3f, 4f, 0.32f)
        val FLOATING = Shadow(14f, 18f, 0.28f)
        val STRONG = Shadow(6f, 2f, 0.5f)
    }
}

/** Rekaman suara di halaman: diketuk untuk diputar. [durationMs] lama rekaman. */
class AudioItem(x: Float, y: Float, w: Float, h: Float, val file: String, val durationMs: Long) : PageItem(x, y, w, h, 0f) {
    override fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float) = AudioItem(x, y, w, h, file, durationMs)
    override val kindLabel get() = "Rekaman"
    override val carriesInk get() = false
    override val keepAspect get() = true
}

/** Bagian gambar yang ditampilkan, dalam pecahan 0..1 dari lebar dan tinggi gambar asli. */
data class Crop(val l: Float, val t: Float, val r: Float, val b: Float) {
    val isFull: Boolean get() = l <= 0.0005f && t <= 0.0005f && r >= 0.9995f && b >= 0.9995f

    /** Cerminkan kotak potong (dipakai bila gambar ditampilkan terbalik). */
    fun mirrored(horizontal: Boolean, vertical: Boolean) = Crop(
        if (horizontal) 1f - r else l,
        if (vertical) 1f - b else t,
        if (horizontal) 1f - l else r,
        if (vertical) 1f - t else b,
    )

    companion object {
        val FULL = Crop(0f, 0f, 1f, 1f)
    }
}

class ImageItem(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    val file: String,
    rotation: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val crop: Crop = Crop.FULL,
    /** Bayangan di bawah gambar supaya tampak timbul atau melayang; null bila tanpa bayangan. */
    val shadow: Shadow? = null,
) : PageItem(x, y, w, h, rotation) {
    override fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float) =
        ImageItem(x, y, w, h, file, rotation, flipH, flipV, crop, shadow)

    fun withShadow(s: Shadow?) = ImageItem(x, y, w, h, file, rotation, flipH, flipV, crop, s).keepFrom(this)
    fun withFile(f: String) = ImageItem(x, y, w, h, f, rotation, flipH, flipV, crop, shadow).keepFrom(this)
    override val kindLabel get() = "Gambar"
    override val keepAspect get() = true
    override val canRotate get() = true

    /** Balik gambar seperti terlihat di layar: kiri-kanan atau atas-bawah. */
    fun flipped(horizontal: Boolean) = ImageItem(
        x, y, w, h, file, PageItem.normalizeDeg(0f - rotation),
        if (horizontal) !flipH else flipH,
        if (horizontal) flipV else !flipV,
        crop,
        shadow,
    ).keepFrom(this)

    /**
     * Potong ulang gambar. Skala gambar tetap sama dan bagian yang masih tampil tidak bergeser
     * di halaman, jadi memotong terasa seperti menggunting tepi foto.
     */
    fun cropped(next: Crop): ImageItem {
        val cw = crop.r - crop.l
        val ch = crop.b - crop.t
        if (cw <= 0f || ch <= 0f) return this
        val kx = w / cw
        val ky = h / ch
        val nw = (next.r - next.l) * kx
        val nh = (next.b - next.t) * ky
        var lx = ((next.l + next.r) / 2f - (crop.l + crop.r) / 2f) * kx
        var ly = ((next.t + next.b) / 2f - (crop.t + crop.b) / 2f) * ky
        if (flipH) lx = -lx
        if (flipV) ly = -ly
        val rad = Math.toRadians(rotation.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val ncx = cx + lx * c - ly * s
        val ncy = cy + lx * s + ly * c
        return ImageItem(ncx - nw / 2f, ncy - nh / 2f, nw, nh, file, rotation, flipH, flipV, next, shadow).keepFrom(this)
    }
}

/** Stiker catatan: bisa ditulisi pena, dan bisa diberi teks ketik dengan font pilihan. */
class StickyItem(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    val color: Int,
    val text: String = "",
    val font: String = FontRegistry.DEFAULT,
    val textSize: Float = 14f,
    rotation: Float = 0f,
    val align: Align = Align.LEFT,
) : PageItem(x, y, w, h, rotation) {
    override fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float) =
        StickyItem(x, y, w, h, color, text, font, textSize, rotation, align)
    fun withText(text: String, font: String, textSize: Float, align: Align = this.align) =
        StickyItem(x, y, w, h, color, text, font, textSize, rotation, align).keepFrom(this)
    override val kindLabel get() = "Stiker"
    override val canRotate get() = true
}

class LinkItem(x: Float, y: Float, w: Float, h: Float, val url: String, val label: String) : PageItem(x, y, w, h, 0f) {
    override fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float) = LinkItem(x, y, w, h, url, label)
    override val kindLabel get() = "Link"
    override val carriesInk get() = false
}

/**
 * Garis tabel yang tampil, seperti menu Batas (Borders) di Word: tepi atas, bawah, kiri, kanan, garis dalam
 * mendatar (antarbaris), dan garis dalam tegak (antarkolom). Disimpan sebagai gabungan bit.
 */
object TableBorders {
    const val TOP = 1
    const val BOTTOM = 2
    const val LEFT = 4
    const val RIGHT = 8
    const val INSIDE_H = 16
    const val INSIDE_V = 32
    const val OUTSIDE = TOP or BOTTOM or LEFT or RIGHT
    const val INSIDE = INSIDE_H or INSIDE_V
    const val ALL = OUTSIDE or INSIDE
    const val NONE = 0
}

/** Satu sisi garis sel yang diatur sendiri: warna dan tebal (poin); tebal 0 = sisi ini tanpa garis. */
data class CellEdge(val color: Int, val width: Float)

/**
 * Garis tepi satu sel yang diatur sendiri (Garis & warna untuk sel terpilih, seperti Batas di Word). Sisi null
 * mengikuti garis tabel.
 */
data class CellLines(val top: CellEdge? = null, val bottom: CellEdge? = null, val left: CellEdge? = null, val right: CellEdge? = null) {
    val isEmpty: Boolean get() = top == null && bottom == null && left == null && right == null
}

/**
 * Tampilan garis dan warna tabel (seperti Batas dan Bayangan di Word).
 * [borders] garis yang tampil ([TableBorders]); [lineWidth] tebal garis dalam poin, 0 = bawaan (tepi 1,2 pt,
 * garis dalam 0,8 pt); [fill] warna isi semua sel, 0 = tanpa warna; [headerFill] warna baris judul, 0 = warna
 * garis yang dibuat tipis; [banded] baris isi selang-seling diberi warna samar.
 */
data class TableStyle(
    val borders: Int = TableBorders.ALL,
    val lineWidth: Float = 0f,
    val fill: Int = 0,
    val headerFill: Int = 0,
    val banded: Boolean = false,
) {
    fun has(edge: Int) = borders and edge == edge

    /** Tebal garis tepi dan garis dalam yang benar-benar digambar. */
    val outerWidth: Float get() = if (lineWidth > 0f) lineWidth else 1.2f
    val innerWidth: Float get() = if (lineWidth > 0f) lineWidth else 0.8f

    companion object {
        /** Pilihan tebal garis seperti di Word (poin). */
        val WIDTHS = floatArrayOf(0.5f, 0.75f, 1f, 1.5f, 2.25f, 3f, 4.5f, 6f)
    }
}

/**
 * Satu sel tabel yang tampil: mulai di baris [r] kolom [c], selebar [rs] baris × [cs] kolom. Sel biasa 1 × 1; sel
 * gabungan lebih besar dan menutupi sel-sel di bawahnya (isi dan warnanya disimpan di sel kiri atasnya).
 */
data class CellSpan(val r: Int, val c: Int, val rs: Int = 1, val cs: Int = 1) {
    fun contains(rr: Int, cc: Int) = rr in r until r + rs && cc in c until c + cs
    val merged: Boolean get() = rs > 1 || cs > 1
    val lastRow: Int get() = r + rs - 1
    val lastCol: Int get() = c + cs - 1
}

/**
 * Tabel untuk ditulisi atau diketik. Lebar tiap kolom dan tinggi tiap baris disimpan sebagai bagian dari
 * ukuran tabel (jumlahnya 1), jadi tetap sebanding saat tabel diperbesar atau diperkecil. Teks ketik tiap sel
 * menjadi bagian dari tabel, jadi ikut tergeser dan mengalir ulang mengikuti lebar kolom.
 * [color] warna garis; [style] garis yang tampil, tebalnya, dan warna isi; [cellFills] warna isi tiap sel
 * (rows × cols, 0 = mengikuti [style]).
 */
class TableItem(
    x: Float, y: Float, w: Float, h: Float,
    val rows: Int, val cols: Int, val color: Int,
    colSizes: FloatArray? = null,
    rowSizes: FloatArray? = null,
    /** Baris pertama diberi warna latar sebagai judul. */
    val header: Boolean = true,
    /** Isi tiap sel, baris demi baris (rows × cols); kosong bila belum diisi. */
    cells: List<String>? = null,
    /** Ukuran, huruf, dan perataan teks di semua sel. */
    val textSize: Float = CELL_TEXT_SIZE,
    val font: String = FontRegistry.DEFAULT,
    val align: Align = Align.LEFT,
    val style: TableStyle = TableStyle(),
    cellFills: List<Int>? = null,
    /** Sel gabungan (lihat [CellSpan]); sel yang tidak disebut di sini sel biasa 1 × 1. */
    merges: List<CellSpan>? = null,
    /** Garis tepi sel yang diatur sendiri (rows × cols; null = ikut garis tabel). */
    cellLines: List<CellLines?>? = null,
) : PageItem(x, y, w, h, 0f) {
    val colFrac: FloatArray = normalized(colSizes, cols)
    val rowFrac: FloatArray = normalized(rowSizes, rows)
    val cells: List<String> = when {
        cells == null || cells.isEmpty() -> List(rows * cols) { "" }
        cells.size == rows * cols -> cells
        else -> List(rows * cols) { cells.getOrNull(it) ?: "" }
    }
    val cellFills: List<Int> = when {
        cellFills == null || cellFills.isEmpty() -> List(rows * cols) { 0 }
        cellFills.size == rows * cols -> cellFills
        else -> List(rows * cols) { cellFills.getOrNull(it) ?: 0 }
    }
    val cellLines: List<CellLines?> = when {
        cellLines == null || cellLines.isEmpty() -> List(rows * cols) { null }
        cellLines.size == rows * cols -> cellLines.map { it?.takeIf { l -> !l.isEmpty } }
        else -> List(rows * cols) { cellLines.getOrNull(it)?.takeIf { l -> !l.isEmpty } }
    }
    val hasCellLines: Boolean get() = cellLines.any { it != null }
    fun cellLine(r: Int, c: Int): CellLines? = cellLines.getOrNull(r * cols + c)

    /** Sel gabungan yang sah: di dalam tabel, lebih dari satu sel, dan tidak saling bertumpuk. */
    val merges: List<CellSpan> = run {
        if (merges.isNullOrEmpty()) return@run emptyList()
        val taken = BooleanArray(rows * cols)
        val out = ArrayList<CellSpan>()
        for (m in merges) {
            if (m.r < 0 || m.c < 0 || m.rs < 1 || m.cs < 1 || m.r + m.rs > rows || m.c + m.cs > cols || !m.merged) continue
            var free = true
            for (rr in m.r until m.r + m.rs) for (cc in m.c until m.c + m.cs) if (taken[rr * cols + cc]) free = false
            if (!free) continue
            for (rr in m.r until m.r + m.rs) for (cc in m.c until m.c + m.cs) taken[rr * cols + cc] = true
            out.add(m)
        }
        out
    }

    /** Untuk tiap sel: nomor sel gabungan yang menutupinya di [merges], atau -1. */
    private val mergeOf: IntArray by lazy {
        val a = IntArray(rows * cols) { -1 }
        this.merges.forEachIndexed { i, m -> for (rr in m.r until m.r + m.rs) for (cc in m.c until m.c + m.cs) a[rr * cols + cc] = i }
        a
    }

    val hasMerges: Boolean get() = merges.isNotEmpty()

    /** Sel yang tampil di posisi ([r], [c]): sel gabungan yang menutupinya, atau sel itu sendiri. */
    fun spanAt(r: Int, c: Int): CellSpan {
        val i = if (r in 0 until rows && c in 0 until cols) mergeOf[r * cols + c] else -1
        return if (i >= 0) merges[i] else CellSpan(r, c)
    }

    /** Semua sel yang tampil, urut baris demi baris (urutan mengetik dan pindah sel). */
    fun spans(): List<CellSpan> {
        val out = ArrayList<CellSpan>()
        for (r in 0 until rows) for (c in 0 until cols) {
            val s = spanAt(r, c)
            if (s.r == r && s.c == c) out.add(s)
        }
        return out
    }

    /** Ada sel yang sudah berisi teks. */
    val hasText: Boolean get() = cells.any { it.isNotEmpty() }

    /** Ada sel yang diberi warna sendiri. */
    val hasCellFills: Boolean get() = cellFills.any { it != 0 }

    fun cell(r: Int, c: Int): String = cells.getOrNull(r * cols + c) ?: ""

    /** Ada sel berumus (diawali "="). */
    val hasFormulas: Boolean by lazy { this.cells.any { TableFormulas.isFormula(it) } }

    /** Ada rumus yang memakai tabel di halaman lain ('Stok'!B5): hasilnya ikut berubah bila tabel itu berubah. */
    private val usesOtherTables: Boolean by lazy { hasFormulas && this.cells.any { TableFormulas.isFormula(it) && it.contains('!') } }
    @Volatile private var shownCache: List<String>? = null
    @Volatile private var shownVersion = -1

    /** Isi sel yang tampil: hasil rumus untuk sel berumus, isi sel itu sendiri untuk yang lain. */
    val shown: List<String>
        get() {
            if (!hasFormulas) return this.cells
            val ver = if (usesOtherTables) TableFormulas.bookVersion else 0
            shownCache?.let { if (shownVersion == ver) return it }
            val out = TableFormulas.evaluate(rows, cols, this.cells) { r, c ->
                val s = spanAt(r, c)
                intArrayOf(s.r, s.c, s.rs, s.cs)
            }
            shownCache = out
            shownVersion = ver
            return out
        }

    /** Isi sel ([r], [c]) yang tampil (lihat [shown]). */
    fun shownCell(r: Int, c: Int): String = shown.getOrNull(r * cols + c) ?: ""

    /** Hasil rumus [formula] bila ditaruh di sel ([r], [c]), untuk pratinjau. */
    fun previewFormula(r: Int, c: Int, formula: String): String =
        TableFormulas.preview(rows, cols, cells, { rr, cc -> spanAt(rr, cc).let { intArrayOf(it.r, it.c, it.rs, it.cs) } }, r, c, formula)

    fun cellFill(r: Int, c: Int): Int = cellFills.getOrNull(r * cols + c) ?: 0

    /** Salinan dengan bagian yang diganti; nomor, kelompok, dan lapisannya tetap. */
    private fun rebuilt(
        x: Float = this.x, y: Float = this.y, w: Float = this.w, h: Float = this.h,
        rows: Int = this.rows, cols: Int = this.cols, color: Int = this.color,
        colSizes: FloatArray = colFrac, rowSizes: FloatArray = rowFrac, header: Boolean = this.header,
        cells: List<String> = this.cells, textSize: Float = this.textSize, font: String = this.font,
        align: Align = this.align, style: TableStyle = this.style, fills: List<Int> = cellFills,
        merges: List<CellSpan> = this.merges, lines: List<CellLines?> = cellLines,
    ): TableItem =
        TableItem(x, y, w, h, rows, cols, color, colSizes, rowSizes, header, cells, textSize, font, align, style, fills, merges, lines).keepFrom(this)

    override fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float) =
        TableItem(x, y, w, h, rows, cols, color, colFrac, rowFrac, header, cells, textSize, font, align, style, cellFills, merges, cellLines)

    /** Susunan baru: jumlah baris/kolom, ukurannya, dan tinggi tabel. Posisi dan lebar tetap; isi sel tetap di tempatnya. */
    fun withLayout(rows: Int, cols: Int, colSizes: FloatArray, rowSizes: FloatArray, header: Boolean, height: Float): TableItem {
        fun <T> moved(src: (Int, Int) -> T, empty: T) = List(rows * cols) { k ->
            val r = k / cols
            val c = k % cols
            if (r < this.rows && c < this.cols) src(r, c) else empty
        }
        // Sel gabungan yang terpotong oleh baris/kolom yang dibuang ikut dipendekkan.
        val kept = merges.mapNotNull { m ->
            if (m.r >= rows || m.c >= cols) null
            else CellSpan(m.r, m.c, minOf(m.rs, rows - m.r), minOf(m.cs, cols - m.c)).takeIf { it.merged }
        }
        return rebuilt(
            h = height, rows = rows, cols = cols, colSizes = colSizes, rowSizes = rowSizes, header = header,
            cells = moved({ r, c -> cell(r, c) }, ""), fills = moved({ r, c -> cellFill(r, c) }, 0), merges = kept,
            lines = moved({ r, c -> cellLine(r, c) }, null),
        )
    }

    /** Isi satu sel diganti. */
    fun withCell(r: Int, c: Int, text: String): TableItem {
        val next = cells.toMutableList()
        val k = r * cols + c
        if (k in next.indices) next[k] = text
        return rebuilt(cells = next)
    }

    /** Sel yang terkena dari sel ([r], [c]): [scope] 0 sel itu, 1 seluruh barisnya, 2 seluruh kolomnya, 3 semua sel. */
    fun scopeCells(r: Int, c: Int, scope: Int): List<Pair<Int, Int>> = when (scope) {
        1 -> (0 until cols).map { r to it }
        2 -> (0 until rows).map { it to c }
        3 -> (0 until rows).flatMap { rr -> (0 until cols).map { rr to it } }
        else -> listOf(r to c)
    }

    /** Warna isi sel-sel [targets] (pasangan baris, kolom) diganti; 0 = mengikuti warna tabel. */
    fun withCellFill(targets: List<Pair<Int, Int>>, fill: Int): TableItem {
        val next = cellFills.toMutableList()
        // Warna sel gabungan disimpan di sel kiri atasnya.
        for ((r, c) in targets.map { (r, c) -> spanAt(r, c).let { it.r to it.c } }.distinct()) {
            val k = r * cols + c
            if (r in 0 until rows && c in 0 until cols && k in next.indices) next[k] = fill
        }
        return rebuilt(fills = next)
    }

    /** Garis, tebal garis, dan warna diganti. [color] warna garis. */
    fun withStyle(style: TableStyle, color: Int = this.color, header: Boolean = this.header, clearCellFills: Boolean = false): TableItem =
        rebuilt(
            style = style, color = color, header = header, fills = if (clearCellFills) List(rows * cols) { 0 } else cellFills,
            lines = if (clearCellFills) List(rows * cols) { null } else cellLines,
        )

    /** Semua garis sel sendiri diganti sekaligus (rows × cols). */
    fun withCellLinesAll(lines: List<CellLines?>): TableItem = rebuilt(lines = lines)

    /**
     * Garis sel-sel di kotak [box] diatur sendiri, seperti Batas di Word untuk sel terpilih. [edges] garis yang
     * tampil ([TableBorders]: TOP/BOTTOM/LEFT/RIGHT = tepi luar kotak, INSIDE_H/INSIDE_V = garis di dalamnya); garis
     * lain di kotak itu dihilangkan. [edge] null = semua garis di kotak kembali mengikuti tabel.
     */
    fun withCellLines(box: CellSpan, edges: Int, edge: CellEdge?): TableItem {
        val next = cellLines.toMutableList()
        fun put(r: Int, c: Int, f: (CellLines) -> CellLines) {
            if (r !in 0 until rows || c !in 0 until cols) return
            val k = r * cols + c
            next[k] = f(next[k] ?: CellLines()).takeIf { !it.isEmpty }
        }
        val none = edge?.copy(width = 0f)
        for (sp in spans()) {
            if (!box.contains(sp.r, sp.c)) continue
            fun pick(outer: Boolean, outerFlag: Int, innerFlag: Int): CellEdge? = when {
                edge == null -> null
                outer -> if (edges and outerFlag != 0) edge else none
                else -> if (edges and innerFlag != 0) edge else none
            }
            val top = pick(sp.r == box.r, TableBorders.TOP, TableBorders.INSIDE_H)
            val bottom = pick(sp.lastRow == box.lastRow, TableBorders.BOTTOM, TableBorders.INSIDE_H)
            val left = pick(sp.c == box.c, TableBorders.LEFT, TableBorders.INSIDE_V)
            val right = pick(sp.lastCol == box.lastCol, TableBorders.RIGHT, TableBorders.INSIDE_V)
            put(sp.r, sp.c) { CellLines(top, bottom, left, right) }
        }
        // Sisi sel tetangga yang menempel pada tepi kotak dikosongkan, supaya garis kotak ini yang tampil.
        for (sp in spans()) {
            if (box.contains(sp.r, sp.c)) continue
            val overlapsCols = sp.c <= box.lastCol && sp.lastCol >= box.c
            val overlapsRows = sp.r <= box.lastRow && sp.lastRow >= box.r
            if (overlapsCols && sp.lastRow == box.r - 1) put(sp.r, sp.c) { it.copy(bottom = null) }
            if (overlapsCols && sp.r == box.lastRow + 1) put(sp.r, sp.c) { it.copy(top = null) }
            if (overlapsRows && sp.lastCol == box.c - 1) put(sp.r, sp.c) { it.copy(right = null) }
            if (overlapsRows && sp.c == box.lastCol + 1) put(sp.r, sp.c) { it.copy(left = null) }
        }
        return rebuilt(lines = next)
    }

    /**
     * Garis ruas di antara sel-sel yang diatur sendiri (null = ikut tabel). Ruas mendatar di atas baris [r] kolom
     * [c] ([horizontal]), atau ruas tegak di kiri kolom [c] baris [r].
     */
    fun edgeOverride(horizontal: Boolean, r: Int, c: Int): CellEdge? {
        if (!hasCellLines) return null
        val a: CellEdge?
        val b: CellEdge?
        if (horizontal) {
            a = if (r > 0) spanAt(r - 1, c).let { s -> cellLine(s.r, s.c)?.bottom?.takeIf { s.lastRow == r - 1 } } else null
            b = if (r < rows) spanAt(r, c).let { s -> cellLine(s.r, s.c)?.top?.takeIf { s.r == r } } else null
        } else {
            a = if (c > 0) spanAt(r, c - 1).let { s -> cellLine(s.r, s.c)?.right?.takeIf { s.lastCol == c - 1 } } else null
            b = if (c < cols) spanAt(r, c).let { s -> cellLine(s.r, s.c)?.left?.takeIf { s.c == c } } else null
        }
        if (a == null) return b
        if (b == null) return a
        return if (b.width >= a.width) b else a
    }

    /** Semua warna isi sel diganti sekaligus (rows × cols). */
    fun withCellFills(fills: List<Int>): TableItem = rebuilt(fills = fills)

    /** Semua sel gabungan diganti sekaligus. */
    fun withMerges(merges: List<CellSpan>): TableItem = rebuilt(merges = merges)

    /**
     * Kotak sel dari baris [r0] kolom [c0] sampai baris [r1] kolom [c1] (urutan bebas), diperluas sampai tidak ada
     * sel gabungan yang terpotong olehnya, seperti pilihan sel di Word.
     */
    fun rangeBox(r0: Int, c0: Int, r1: Int, c1: Int): CellSpan {
        var top = minOf(r0, r1).coerceIn(0, rows - 1)
        var left = minOf(c0, c1).coerceIn(0, cols - 1)
        var bottom = maxOf(r0, r1).coerceIn(0, rows - 1)
        var right = maxOf(c0, c1).coerceIn(0, cols - 1)
        var grew = true
        while (grew) {
            grew = false
            for (m in merges) {
                val hit = m.r <= bottom && m.lastRow >= top && m.c <= right && m.lastCol >= left
                if (!hit) continue
                if (m.r < top) { top = m.r; grew = true }
                if (m.c < left) { left = m.c; grew = true }
                if (m.lastRow > bottom) { bottom = m.lastRow; grew = true }
                if (m.lastCol > right) { right = m.lastCol; grew = true }
            }
        }
        return CellSpan(top, left, bottom - top + 1, right - left + 1)
    }

    /** Sel-sel yang tampil di dalam kotak [box]: (baris, kolom) sel kiri atas masing-masing. */
    fun cellsIn(box: CellSpan): List<Pair<Int, Int>> = spans().filter { box.contains(it.r, it.c) }.map { it.r to it.c }

    /** Ada sel berisi teks di dalam kotak [box]. */
    fun hasTextIn(box: CellSpan): Boolean = cellsIn(box).any { (r, c) -> cell(r, c).isNotBlank() }

    /** Isi sel-sel di dalam kotak [box] dikosongkan; warna dan gabungannya tetap. */
    fun withCellsCleared(box: CellSpan): TableItem {
        val next = cells.toMutableList()
        for ((r, c) in cellsIn(box)) next[r * cols + c] = ""
        return rebuilt(cells = next)
    }

    /**
     * Baris [r0] sampai [r1] dibuang; tabel memendek setinggi baris-baris itu. Sel gabungan yang melewatinya
     * dipendekkan (isinya pindah ke baris pertama yang tersisa). Null bila semua baris akan terbuang.
     */
    fun withRowsRemoved(r0: Int, r1: Int): TableItem? {
        val a = minOf(r0, r1).coerceIn(0, rows - 1)
        val b = maxOf(r0, r1).coerceIn(0, rows - 1)
        val gone = b - a + 1
        if (gone >= rows) return null
        val heights = ArrayList<Float>()
        for (i in 0 until rows) if (i !in a..b) heights.add(rowEdge(i + 1) - rowEdge(i))
        val src = cells.toMutableList()
        val srcFills = cellFills.toMutableList()
        val srcLines = cellLines.toMutableList()
        val nextMerges = ArrayList<CellSpan>()
        for (m in merges) {
            val kept = (m.r..m.lastRow).filter { it !in a..b }
            if (kept.isEmpty()) continue
            val first = kept.first()
            if (first != m.r) {
                src[first * cols + m.c] = cell(m.r, m.c)
                srcFills[first * cols + m.c] = cellFill(m.r, m.c)
                srcLines[first * cols + m.c] = cellLine(m.r, m.c)
            }
            val nr = if (first < a) first else first - gone
            nextMerges.add(CellSpan(nr, m.c, kept.size, m.cs))
        }
        val nextCells = ArrayList<String>()
        val nextFills = ArrayList<Int>()
        val nextLines = ArrayList<CellLines?>()
        for (i in 0 until rows) {
            if (i in a..b) continue
            for (c in 0 until cols) {
                nextCells.add(src[i * cols + c])
                nextFills.add(srcFills[i * cols + c])
                nextLines.add(srcLines[i * cols + c])
            }
        }
        val keptRows = (0 until rows).filter { it !in a..b }
        val shifted = TableFormulas.shift(nextCells, rowsAxis = true, at = a, delta = -gone) { k -> keptRows[k / cols] }
        return rebuilt(
            h = heights.sum(), rows = rows - gone, rowSizes = heights.toFloatArray(), cells = shifted,
            fills = nextFills, merges = nextMerges.filter { it.merged }, lines = nextLines,
        )
    }

    /**
     * Kolom [c0] sampai [c1] dibuang; tabel menyempit selebar kolom-kolom itu, kolom lain tetap lebarnya. Sel
     * gabungan yang melewatinya disempitkan (isinya pindah ke kolom pertama yang tersisa). Null bila semua kolom
     * akan terbuang.
     */
    fun withColsRemoved(c0: Int, c1: Int): TableItem? {
        val a = minOf(c0, c1).coerceIn(0, cols - 1)
        val b = maxOf(c0, c1).coerceIn(0, cols - 1)
        val gone = b - a + 1
        if (gone >= cols) return null
        val widths = ArrayList<Float>()
        for (j in 0 until cols) if (j !in a..b) widths.add(colEdge(j + 1) - colEdge(j))
        val src = cells.toMutableList()
        val srcFills = cellFills.toMutableList()
        val srcLines = cellLines.toMutableList()
        val nextMerges = ArrayList<CellSpan>()
        for (m in merges) {
            val kept = (m.c..m.lastCol).filter { it !in a..b }
            if (kept.isEmpty()) continue
            val first = kept.first()
            if (first != m.c) {
                src[m.r * cols + first] = cell(m.r, m.c)
                srcFills[m.r * cols + first] = cellFill(m.r, m.c)
                srcLines[m.r * cols + first] = cellLine(m.r, m.c)
            }
            val nc = if (first < a) first else first - gone
            nextMerges.add(CellSpan(m.r, nc, m.rs, kept.size))
        }
        val nextCells = ArrayList<String>()
        val nextFills = ArrayList<Int>()
        val nextLines = ArrayList<CellLines?>()
        for (r in 0 until rows) for (j in 0 until cols) {
            if (j in a..b) continue
            nextCells.add(src[r * cols + j])
            nextFills.add(srcFills[r * cols + j])
            nextLines.add(srcLines[r * cols + j])
        }
        val keptCols = (0 until cols).filter { it !in a..b }
        val newCols = cols - gone
        val shifted = TableFormulas.shift(nextCells, rowsAxis = false, at = a, delta = -gone) { k -> keptCols[k % newCols] }
        return rebuilt(
            w = widths.sum(), cols = newCols, colSizes = widths.toFloatArray(), cells = shifted,
            fills = nextFills, merges = nextMerges.filter { it.merged }, lines = nextLines,
        )
    }

    /**
     * Gabungkan sel dari baris [r0] kolom [c0] sampai baris [r1] kolom [c1] jadi satu sel. Kotaknya diperluas bila
     * memotong sel gabungan lain. Isi sel-sel itu disatukan (dipisah baris baru) di sel kiri atas, seperti di Word.
     */
    fun withMerged(r0: Int, c0: Int, r1: Int, c1: Int): TableItem {
        val box = rangeBox(r0, c0, r1, c1)
        if (!box.merged) return this
        val top = box.r
        val left = box.c
        val bottom = box.lastRow
        val right = box.lastCol
        val texts = ArrayList<String>()
        var fill = 0
        for (s in spans()) {
            if (!box.contains(s.r, s.c)) continue
            val t = cell(s.r, s.c).trimEnd()
            if (t.isNotEmpty()) texts.add(t)
            if (fill == 0) fill = cellFill(s.r, s.c)
        }
        val nextCells = cells.toMutableList()
        val nextFills = cellFills.toMutableList()
        val nextLines = cellLines.toMutableList()
        // Garis sel gabungan: sisi atas/kiri dari sel kiri atas, sisi bawah/kanan dari sel kanan bawah.
        val tl = cellLine(top, left)
        val br = spanAt(bottom, right).let { cellLine(it.r, it.c) }
        for (rr in top..bottom) for (cc in left..right) {
            nextCells[rr * cols + cc] = ""
            nextFills[rr * cols + cc] = 0
            nextLines[rr * cols + cc] = null
        }
        nextCells[top * cols + left] = texts.joinToString("\n")
        nextFills[top * cols + left] = fill
        nextLines[top * cols + left] = CellLines(tl?.top, br?.bottom, tl?.left, br?.right).takeIf { !it.isEmpty }
        val nextMerges = merges.filterNot { m -> box.contains(m.r, m.c) } + box
        return rebuilt(cells = nextCells, fills = nextFills, merges = nextMerges, lines = nextLines)
    }

    /**
     * Pisah sel di ([r], [c]) jadi [rowsN] baris × [colsN] kolom, seperti Pisah Sel di Word. Sel gabungan dibelah
     * mengikuti garis yang sudah ada (jumlahnya harus membagi rata ukurannya); sel biasa dibelah dengan garis baru:
     * kolomnya dibagi rata (lebar tabel tetap), barisnya ditambah setinggi baris itu (tabel memanjang), dan sel lain
     * di kolom/baris itu tetap utuh. Hasil null bila tidak bisa dibelah begitu.
     */
    fun withSplit(r: Int, c: Int, rowsN: Int, colsN: Int): TableItem? {
        val s0 = spanAt(r, c)
        if (rowsN < 1 || colsN < 1 || (rowsN == 1 && colsN == 1)) return null
        val colsOk = colsN == 1 || s0.cs % colsN == 0 || s0.cs == 1
        val rowsOk = rowsN == 1 || s0.rs % rowsN == 0 || s0.rs == 1
        if (!colsOk || !rowsOk) return null
        var t = this
        var s = s0
        if (colsN > 1 && s.cs == 1) {
            t = t.columnSplitAt(s.c, colsN)
            s = t.spanAt(s.r, s.c)
        }
        if (rowsN > 1 && s.rs == 1) {
            t = t.rowSplitAt(s.r, rowsN)
            s = t.spanAt(s.r, s.c)
        }
        // Sekarang sel itu menutupi (rowsN × a) × (colsN × b) sel: belah rata jadi rowsN × colsN.
        val subR = s.rs / rowsN
        val subC = s.cs / colsN
        val fill = t.cellFill(s.r, s.c)
        val parts = ArrayList<CellSpan>()
        for (i in 0 until rowsN) for (j in 0 until colsN) parts.add(CellSpan(s.r + i * subR, s.c + j * subC, subR, subC))
        val nextFills = t.cellFills.toMutableList()
        for (p in parts) nextFills[p.r * t.cols + p.c] = fill
        val nextMerges = t.merges.filterNot { it == s } + parts.filter { it.merged }
        return t.rebuilt(fills = nextFills, merges = nextMerges)
    }

    /**
     * Kolom [c] dibelah jadi [k] kolom sama lebar. Semua sel di kolom itu (kecuali yang nanti dibelah sendiri) jadi
     * sel gabungan selebar [k] kolom, jadi tampilannya tidak berubah.
     */
    private fun columnSplitAt(c: Int, k: Int): TableItem {
        val newCols = cols + k - 1
        val widths = ArrayList<Float>()
        for (j in 0 until cols) {
            val wj = colEdge(j + 1) - colEdge(j)
            if (j == c) repeat(k) { widths.add(wj / k) } else widths.add(wj)
        }
        fun nj(j: Int) = if (j <= c) j else j + k - 1
        val nextCells = ArrayList<String>(rows * newCols)
        val nextFills = ArrayList<Int>(rows * newCols)
        val nextLines = ArrayList<CellLines?>(rows * newCols)
        for (rr in 0 until rows) for (j in 0 until newCols) {
            val oj = when {
                j <= c -> j
                j < c + k -> -1
                else -> j - k + 1
            }
            nextCells.add(if (oj >= 0) cell(rr, oj) else "")
            nextFills.add(if (oj >= 0) cellFill(rr, oj) else cellFill(rr, c))
            nextLines.add(if (oj >= 0) cellLine(rr, oj) else null)
        }
        val nextMerges = ArrayList<CellSpan>()
        val widened = BooleanArray(rows)
        for (m in merges) {
            when {
                c in m.c..m.lastCol -> {
                    nextMerges.add(CellSpan(m.r, m.c, m.rs, m.cs + k - 1))
                    for (rr in m.r..m.lastRow) widened[rr] = true
                }
                m.c > c -> nextMerges.add(CellSpan(m.r, nj(m.c), m.rs, m.cs))
                else -> nextMerges.add(m)
            }
        }
        for (rr in 0 until rows) if (!widened[rr]) nextMerges.add(CellSpan(rr, c, 1, k))
        val shifted = TableFormulas.shift(nextCells, rowsAxis = false, at = c + 1, delta = k - 1) { q ->
            val j = q % newCols
            if (j <= c) j else if (j < c + k) -1 else j - k + 1
        }
        return TableItem(
            x, y, w, h, rows, newCols, color, widths.toFloatArray(), rowFrac, header, shifted, textSize, font, align,
            style, nextFills, nextMerges, nextLines,
        ).keepFrom(this)
    }

    /**
     * Baris [r] dibelah jadi [k] baris, masing-masing setinggi baris itu (tabel memanjang). Semua sel di baris itu
     * (kecuali yang nanti dibelah sendiri) jadi sel gabungan setinggi [k] baris.
     */
    private fun rowSplitAt(r: Int, k: Int): TableItem {
        val newRows = rows + k - 1
        val heights = ArrayList<Float>()
        for (i in 0 until rows) {
            val hi = rowEdge(i + 1) - rowEdge(i)
            if (i == r) repeat(k) { heights.add(hi) } else heights.add(hi)
        }
        fun ni(i: Int) = if (i <= r) i else i + k - 1
        val nextCells = ArrayList<String>(newRows * cols)
        val nextFills = ArrayList<Int>(newRows * cols)
        val nextLines = ArrayList<CellLines?>(newRows * cols)
        for (i in 0 until newRows) for (cc in 0 until cols) {
            val oi = when {
                i <= r -> i
                i < r + k -> -1
                else -> i - k + 1
            }
            nextCells.add(if (oi >= 0) cell(oi, cc) else "")
            nextFills.add(if (oi >= 0) cellFill(oi, cc) else cellFill(r, cc))
            nextLines.add(if (oi >= 0) cellLine(oi, cc) else null)
        }
        val nextMerges = ArrayList<CellSpan>()
        val widened = BooleanArray(cols)
        for (m in merges) {
            when {
                r in m.r..m.lastRow -> {
                    nextMerges.add(CellSpan(m.r, m.c, m.rs + k - 1, m.cs))
                    for (cc in m.c..m.lastCol) widened[cc] = true
                }
                m.r > r -> nextMerges.add(CellSpan(ni(m.r), m.c, m.rs, m.cs))
                else -> nextMerges.add(m)
            }
        }
        for (cc in 0 until cols) if (!widened[cc]) nextMerges.add(CellSpan(r, cc, k, 1))
        val shifted = TableFormulas.shift(nextCells, rowsAxis = true, at = r + 1, delta = k - 1) { q ->
            val i = q / cols
            if (i <= r) i else if (i < r + k) -1 else i - k + 1
        }
        return TableItem(
            x, y, w, h + heights[r] * (k - 1), newRows, cols, color, colFrac, heights.toFloatArray(), header, shifted,
            textSize, font, align, style, nextFills, nextMerges, nextLines,
        ).keepFrom(this)
    }

    /** Lebar tiap kolom (poin, atau sebanding) diganti; lebar tabel tetap. */
    fun withColumnWidths(widths: FloatArray): TableItem = rebuilt(colSizes = widths)

    /** Tinggi tiap baris (poin) diganti; tinggi tabel ikut. */
    fun withRowHeights(heights: FloatArray): TableItem = rebuilt(h = heights.sum(), rowSizes = heights)

    fun withTextStyle(font: String, size: Float, align: Align): TableItem = rebuilt(textSize = size, font = font, align = align)

    /** Satu baris kosong ditambahkan di bawah baris [after], setinggi baris itu. */
    fun withRowAdded(after: Int): TableItem {
        val at = (after + 1).coerceIn(0, rows)
        val heights = ArrayList<Float>()
        for (k in 0 until rows) heights.add(rowEdge(k + 1) - rowEdge(k))
        val newH = heights.getOrNull(after.coerceIn(0, rows - 1)) ?: (h / rows)
        heights.add(at, newH)
        val next = ArrayList<String>()
        val fills = ArrayList<Int>()
        val lines = ArrayList<CellLines?>()
        for (r in 0 until rows + 1) for (c in 0 until cols) {
            // Baris baru ikut garis baris di atasnya.
            lines.add(
                when {
                    r < at -> cellLine(r, c)
                    r == at -> if (at > 0) cellLine(at - 1, c) else null
                    else -> cellLine(r - 1, c)
                }
            )
            next.add(
                when {
                    r < at -> cell(r, c)
                    r == at -> ""
                    else -> cell(r - 1, c)
                }
            )
            // Baris baru ikut warna baris di atasnya, seperti di Word.
            fills.add(
                when {
                    r < at -> cellFill(r, c)
                    r == at -> if (at > 0 && !(header && at - 1 == 0)) cellFill(at - 1, c) else 0
                    else -> cellFill(r - 1, c)
                }
            )
        }
        // Sel gabungan yang melewati batas baris baru ikut memanjang; yang di bawahnya bergeser turun.
        val nextMerges = merges.map { m ->
            when {
                m.r >= at -> CellSpan(m.r + 1, m.c, m.rs, m.cs)
                m.lastRow >= at -> CellSpan(m.r, m.c, m.rs + 1, m.cs)
                else -> m
            }
        }
        val shifted = TableFormulas.shift(next, rowsAxis = true, at = at, delta = 1) { k ->
            val i = k / cols
            if (i < at) i else if (i == at) -1 else i - 1
        }
        return rebuilt(h = h + newH, rows = rows + 1, rowSizes = heights.toFloatArray(), cells = shifted, fills = fills, merges = nextMerges, lines = lines)
    }

    /** Jarak tepi kiri kolom [i] (0..cols) dari tepi kiri tabel. */
    fun colEdge(i: Int): Float {
        var s = 0f
        for (k in 0 until i.coerceAtMost(cols)) s += colFrac[k]
        return s * w
    }

    /** Jarak tepi atas baris [i] (0..rows) dari tepi atas tabel. */
    fun rowEdge(i: Int): Float {
        var s = 0f
        for (k in 0 until i.coerceAtMost(rows)) s += rowFrac[k]
        return s * h
    }

    override val kindLabel get() = "Tabel"

    companion object {
        /** Ukuran teks sel bawaan (poin), pas untuk baris setinggi 26 poin. */
        const val CELL_TEXT_SIZE = 12f

        fun normalized(f: FloatArray?, n: Int): FloatArray {
            val count = n.coerceAtLeast(1)
            if (f == null || f.size != count || f.any { !(it > 0f) }) return FloatArray(count) { 1f / count }
            val sum = f.sum()
            return FloatArray(count) { f[it] / sum }
        }
    }
}

/**
 * Kalender satu bulan yang bisa ditulisi di tiap tanggalnya.
 * [month] 1..12, [mark] tanggal yang ditandai (0 bila tidak ada).
 */
class CalendarItem(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    val year: Int,
    val month: Int,
    val color: Int,
    val mark: Int = 0,
) : PageItem(x, y, w, h, 0f) {
    override fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float) = CalendarItem(x, y, w, h, year, month, color, mark)
    override val kindLabel get() = "Kalender"
}

/**
 * Selotip hafalan: menutupi bagian catatan supaya bisa dipakai menghafal. Ketuk untuk membuka (jadi tembus
 * pandang, isi di bawahnya terlihat) dan ketuk lagi untuk menutup. Selalu tampil di atas isi halaman.
 *
 * STRAIGHT: pita lurus, [w] = panjang, [h] = tebal, diputar mengikuti arah tarikan. FREE: pita setebal [thick]
 * mengikuti [path] (pasangan x, y dalam 0..1 terhadap kotak benda). Bentuk lain: bidang penuh seukuran kotak.
 */
class TapeItem(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    val shape: TapeShape,
    val color: Int,
    val thick: Float = 0f,
    val path: FloatArray? = null,
    rotation: Float = 0f,
    covered: Boolean = true,
) : PageItem(x, y, w, h, rotation) {
    /** Tertutup (menyembunyikan isi di bawahnya) atau terbuka. Diubah langsung oleh ketukan, tanpa salinan baru. */
    @Volatile var covered: Boolean = covered

    override fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float) =
        TapeItem(x, y, w, h, shape, color, thick, path, rotation, covered)
    fun withColor(c: Int) = TapeItem(x, y, w, h, shape, c, thick, path, rotation, covered).keepFrom(this)
    override val kindLabel get() = "Selotip"
    override val carriesInk get() = false
    override val canRotate get() = true
}

/**
 * Penutup: bidang berwarna polos (biasanya warna kertas PDF) untuk menutupi tulisan asli PDF yang diubah. Teks
 * penggantinya kotak teks biasa yang dikelompokkan dengan penutup ini.
 */
class CoverItem(x: Float, y: Float, w: Float, h: Float, val color: Int) : PageItem(x, y, w, h, 0f) {
    override fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float) = CoverItem(x, y, w, h, color)
    fun withColor(c: Int) = CoverItem(x, y, w, h, c).keepFrom(this)
    override val kindLabel get() = "Penutup"
    override val carriesInk get() = false
}

/**
 * Bentuk bingkai foto. Urutannya tersimpan di berkas, jadi bentuk baru selalu ditambahkan di akhir.
 * [square]: bentuk ini dibuat persegi dan menjaga perbandingan sisinya. [decorated]: bingkai berhias (kartu
 * polaroid, pita film) yang fotonya hanya mengisi bagian dalamnya, sehingga tepinya tidak bisa dipudarkan.
 */
enum class FrameShape(val label: String, val square: Boolean = false, val decorated: Boolean = false) {
    RECT("Kotak"),
    ROUNDED("Kotak tumpul"),
    CIRCLE("Lingkaran", square = true),
    OVAL("Oval"),
    ARCH("Lengkung"),
    LEAF("Daun"),
    TRIANGLE("Segitiga"),
    DIAMOND("Belah ketupat"),
    PENTAGON("Segi lima"),
    HEXAGON("Segi enam"),
    STAR("Bintang", square = true),
    HEART("Hati", square = true),
    FLOWER("Bunga", square = true),
    CLOUD("Awan"),
    BLOB("Organik"),
    SPEECH("Balon kata"),
    POLAROID("Polaroid", decorated = true),
    FILM("Film", decorated = true),

    /** Bentuk gambar sendiri: titik-titiknya ada di [FrameItem.custom]. Harus tetap paling akhir (urutan disimpan). */
    CUSTOM("Bentuk saya"),
}

/**
 * Bingkai foto seperti di Canva: bentuk yang diisi gambar. Gambar selalu menutupi seluruh bingkai (dipotong
 * seperlunya); [zoom] memperbesarnya (1 = pas menutupi), [panX]/[panY] menggeser bagian yang tampil (-1..1,
 * 0 di tengah). [feather] lebar tepi yang memudar sampai bening, dalam pecahan sisi terpendek (0 = tepi tegas),
 * supaya foto tampak menyatu dengan latar. [file] kosong: bingkai belum diisi.
 */
class FrameItem(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    val shape: FrameShape,
    val file: String = "",
    rotation: Float = 0f,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val feather: Float = 0f,
    /** Titik tepi bentuk gambar sendiri (x, y berpasangan, 0..1 dari kotak bingkai); hanya untuk [FrameShape.CUSTOM]. */
    val custom: FloatArray? = null,
) : PageItem(x, y, w, h, rotation) {
    override fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float) =
        FrameItem(x, y, w, h, shape, file, rotation, zoom, panX, panY, feather, custom)

    val filled: Boolean get() = file.isNotEmpty()

    /** Isi (atau ganti) gambarnya; letak gambar kembali ke tengah. */
    fun withImage(f: String) = FrameItem(x, y, w, h, shape, f, rotation, 1f, 0f, 0f, feather, custom).keepFrom(this)
    fun emptied() = withImage("")
    fun withFit(zoom: Float, panX: Float, panY: Float) =
        FrameItem(x, y, w, h, shape, file, rotation, zoom.coerceIn(1f, MAX_ZOOM), panX.coerceIn(-1f, 1f), panY.coerceIn(-1f, 1f), feather, custom).keepFrom(this)
    fun withFeather(f: Float) = FrameItem(x, y, w, h, shape, file, rotation, zoom, panX, panY, if (shape.decorated) 0f else f.coerceIn(0f, 0.5f), custom).keepFrom(this)

    /** Ganti bentuk. Bentuk persegi dan polaroid disesuaikan ukurannya dengan tengah yang tetap. */
    fun withShape(s: FrameShape): FrameItem {
        var nw = w
        var nh = h
        if (s.square) { nw = minOf(w, h); nh = nw }
        if (s == FrameShape.POLAROID) nh = nw * POLAROID_RATIO
        if (s == FrameShape.FILM && shape != FrameShape.FILM) nh = nw * 0.8f
        return FrameItem(cx - nw / 2f, cy - nh / 2f, nw, nh, s, file, rotation, zoom, panX, panY, if (s.decorated) 0f else feather, if (s == FrameShape.CUSTOM) custom else null).keepFrom(this)
    }

    override val kindLabel get() = "Bingkai"
    override val keepAspect get() = shape.square || shape == FrameShape.POLAROID
    override val canRotate get() = true

    companion object {
        const val MAX_ZOOM = 5f
        /** Tinggi kartu polaroid dibanding lebarnya. */
        const val POLAROID_RATIO = 1.2f
    }
}

/**
 * Bentuk ala PowerPoint/DeckCraft: jalur bentuk [geom] (187 bentuk preset atau bentuk bebas) berisi warna atau
 * gradasi [fill], bergaris tepi [line] setebal [lineWidth] poin ([dash] 0 utuh, 1 putus-putus, 2 titik-titik) dengan
 * ujung panah [head] (awal jalur) dan [tail] (akhir jalur), lihat [LineEnd]. Warna 0 = tanpa garis.
 */
class ShapeItem(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    rotation: Float = 0f,
    val geom: ShapeGeom,
    val fill: ShapeFill,
    val line: Int,
    val lineWidth: Float,
    val dash: Int = 0,
    val head: Int = LineEnd.NONE,
    val tail: Int = LineEnd.NONE,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val shadow: Boolean = false,
) : PageItem(x, y, w, h, rotation) {
    override fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float) =
        ShapeItem(x, y, w, h, rotation, geom, fill, line, lineWidth, dash, head, tail, flipH, flipV, shadow)

    fun withFill(f: ShapeFill) = ShapeItem(x, y, w, h, rotation, geom, f, line, lineWidth, dash, head, tail, flipH, flipV, shadow).keepFrom(this)
    fun withLine(color: Int, width: Float = lineWidth, dash: Int = this.dash) =
        ShapeItem(x, y, w, h, rotation, geom, fill, color, width, dash, head, tail, flipH, flipV, shadow).keepFrom(this)
    fun withEnds(head: Int, tail: Int) =
        ShapeItem(x, y, w, h, rotation, geom, fill, line, lineWidth, dash, head, tail, flipH, flipV, shadow).keepFrom(this)
    fun withGeom(g: ShapeGeom) = ShapeItem(x, y, w, h, rotation, g, fill, line, lineWidth, dash, head, tail, flipH, flipV, shadow).keepFrom(this)

    override val kindLabel get() = if (geom.isLine) "Garis" else "Bentuk"
    override val canRotate get() = true
}


/** Satu ide di mind map. [x], [y] pusatnya dalam satuan peta; [parent] -1 untuk ide utama. */
/**
 * Satu ide mind map. [note] dan [image]: kartu penjelasan yang muncul saat mind map dipresentasikan
 * (teks penjelasan dan berkas gambar di folder catatan; kosong bila tidak ada).
 */
class MindNode(
    val id: Int,
    val parent: Int,
    val x: Float,
    val y: Float,
    val text: String,
    val color: Int,
    val note: String = "",
    val image: String = "",
    val look: CardLook = CardLook.NONE,
    /** Nomor urut presentasi di antara saudaranya (0 = ikut urutan otomatis dari letaknya). */
    val order: Int = 0,
    /** Warna dan font tulisan ide di mind map (0 dan kosong = bawaan). */
    val ink: Int = 0,
    val font: String = "",
) {
    fun moved(x: Float, y: Float) = copy(x = x, y = y)
    fun withText(text: String) = copy(text = text)
    fun withColor(color: Int) = copy(color = color)
    fun withNote(note: String, image: String, look: CardLook = this.look) = copy(note = note, image = image, look = look)
    fun withOrder(order: Int) = copy(order = order)
    fun withTextLook(ink: Int, font: String) = copy(ink = ink, font = font)

    private fun copy(
        x: Float = this.x, y: Float = this.y, text: String = this.text, color: Int = this.color, note: String = this.note,
        image: String = this.image, look: CardLook = this.look, order: Int = this.order, ink: Int = this.ink, font: String = this.font,
    ) = MindNode(id, parent, x, y, text, color, note, image, look, order, ink, font)

    /** Punya kartu penjelasan (teks, gambar/GIF, video, atau suara). */
    val hasNote: Boolean get() = note.isNotBlank() || image.isNotEmpty() || look.video.isNotEmpty() || look.audio.isNotEmpty()

    /** Semua berkas yang dipakai kartu penjelasannya (untuk disalin bersama mind map). */
    val cardFiles: List<String> get() = listOf(image, look.video, look.audio, look.bg).filter { it.isNotEmpty() }
}

/** Bentuk kartu penjelasan. */
enum class CardShape(val label: String) {
    ROUNDED("Tumpul"),
    RECT("Kotak"),
    ROUND("Bulat"),
    BUBBLE("Balon kata"),
    STICKY("Kertas tempel"),
    TICKET("Tiket"),
    /** Tanpa latar kartu: hanya gambar dan penjelasan. */
    NONE("Tanpa kartu");

    companion object {
        fun of(name: String): CardShape = entries.firstOrNull { it.name == name } ?: ROUNDED
    }
}

/** Cara foto ditata di kartu penjelasan. */
enum class CardLayout(val label: String) {
    PLAIN("Biasa"),
    POLAROID("Polaroid"),
    FULL("Foto penuh"),
    CIRCLE("Foto bulat"),
    SIDE("Foto samping"),
}

/**
 * Tampilan dan media tambahan kartu penjelasan ide mind map. [video] dan [audio] nama berkas di folder catatan;
 * [frame] bingkai gambar/GIF/video di kartu (nama [FrameShape], kosong = tanpa bingkai) dengan tepi pudar
 * [feather]; [shape] bentuk kartu (nama [CardShape]); [color] warna kartu (0 = bawaan); [bg] gambar latar kartu
 * dengan [bgFade] seberapa tertutup warna kartu (0 = gambar jelas, 1 = tertutup warna).
 */
data class CardLook(
    val video: String = "",
    val audio: String = "",
    val frame: String = "",
    val feather: Float = 0f,
    val shape: String = "",
    val color: Int = 0,
    val bg: String = "",
    val bgFade: Float = 0.55f,
    /** Model kartu foto (nama [CardLayout], kosong = biasa), titik foto yang ditampilkan (0..1), dan lebar kartu (0 = bawaan). */
    val layout: String = "",
    val focusX: Float = 0.5f,
    val focusY: Float = 0.5f,
    val wide: Float = 0f,
    /** Warna tulisan (0 = otomatis) dan perataannya ("", "LEFT", "CENTER", "RIGHT", "JUSTIFY"). */
    val textColor: Int = 0,
    val align: String = "",
    /** Font judul dan isi kartu (id [FontRegistry], kosong = bawaan). */
    val titleFont: String = "",
    val bodyFont: String = "",
) {
    val cardLayout: CardLayout get() = CardLayout.entries.firstOrNull { it.name == layout } ?: CardLayout.PLAIN
    val cardShape: CardShape get() = CardShape.of(shape)
    val frameShape: FrameShape? get() = FrameShape.entries.firstOrNull { it.name == frame }

    companion object {
        val NONE = CardLook()
    }
}

/**
 * Mind map: ide utama dan cabang-cabangnya. Simpul disimpan dalam satuan peta; kotak isinya
 * ([mapL], [mapT], [mapW], [mapH]) ditampilkan memenuhi kotak benda di halaman, jadi tetap tajam
 * berapa pun ukurannya. [tidy] berarti susunannya masih diatur otomatis (belum digeser tangan).
 */
class MindMapItem(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    val nodes: List<MindNode>,
    val mapL: Float,
    val mapT: Float,
    val mapW: Float,
    val mapH: Float,
    val tidy: Boolean = true,
) : PageItem(x, y, w, h, 0f) {
    override fun copyAt(x: Float, y: Float, w: Float, h: Float, rotation: Float) =
        MindMapItem(x, y, w, h, nodes, mapL, mapT, mapW, mapH, tidy)

    /** Salinan dengan daftar ide lain di kotak yang sama (nomor, kelompok, dan lapisannya tetap). */
    fun withNodes(ns: List<MindNode>) = MindMapItem(x, y, w, h, ns, mapL, mapT, mapW, mapH, tidy).keepFrom(this)

    override val kindLabel get() = "Mind map"
    override val keepAspect get() = true

    /** Isi teks dari atas ke bawah sebagai kerangka berjenjang (untuk pencarian dan ekspor). */
    fun outline(): List<String> {
        val byParent = nodes.groupBy { it.parent }
        val out = ArrayList<String>()
        fun walk(n: MindNode, depth: Int) {
            val t = n.text.trim()
            if (t.isNotEmpty()) out.add("    ".repeat(depth) + (if (depth == 0) "" else "• ") + t)
            for (c in byParent[n.id].orEmpty().sortedBy { it.y }) walk(c, depth + 1)
        }
        for (r in byParent[-1].orEmpty()) walk(r, 0)
        return out
    }
}

/** Perataan teks. */
enum class Align(val label: String) {
    LEFT("Rata kiri"), CENTER("Rata tengah"), RIGHT("Rata kanan"), JUSTIFY("Rata kanan-kiri")
}

/** Nama bulan dan hari dalam bahasa Indonesia, tidak bergantung pada bahasa perangkat. */
object IndoDate {
    val months = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember",
    )
    val monthsShort = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
    /** Senin sampai Minggu (urutan ISO, Senin = 1). */
    val days = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")
    val daysShort = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
}

/** Warna cat air: lembut dan sedikit kusam seperti pigmen sungguhan. */
val WatercolorColors: List<Int> = listOf(
    0xFF2B5BA8.toInt(), // biru ultramarin
    0xFFD0435B.toInt(), // merah mawar
    0xFF3E8E5A.toInt(), // hijau daun
    0xFFE0A526.toInt(), // kuning oker
    0xFF9A5B34.toInt(), // coklat sienna
    0xFF7A4FA0.toInt(), // ungu
    0xFF2A9D9A.toInt(), // toska
    0xFF4A505C.toInt(), // abu tinta
)

enum class PaperTemplate(val label: String) {
    BLANK("Polos"), LINED("Bergaris"), GRID("Kotak"), DOTS("Titik"),
    TODO("Daftar tugas"), DAILY("Agenda harian"), WEEKLY("Mingguan"), MEETING("Rapat"), CORNELL("Cornell"),

    // Templat berwarna penuh yang imut dan hangat (disimpan dengan nama, jadi urutan bebas; tambahkan di akhir).
    CUTE_DIARY("Jurnal harian"), CUTE_GRATITUDE("Syukur"), CUTE_STUDY("Belajar"), CUTE_PLANNER("Rencana minggu"),
    CUTE_TODO("Tugas imut"), CUTE_MEAL("Menu makan"), CUTE_RECIPE("Resep"), CUTE_HABIT("Kebiasaan"),
    CUTE_COFFEE("Kopi senja"), CUTE_FLORAL("Bunga"), CUTE_RAINBOW("Pelangi"), CUTE_NIGHT("Refleksi malam"),
    CUTE_BUNNY("Kelinci"), CUTE_BEAR("Beruang madu"), CUTE_BUDGET("Uang harian"), CUTE_TIMETABLE("Jadwal pelajaran"),
    CUTE_PEACH("Garis persik"), CUTE_MINT("Garis mint"), CUTE_SKY("Garis langit"), CUTE_LILAC("Garis lila"),
}

/** Ukuran kertas dalam milimeter, termasuk F4 yang umum di Indonesia. */
enum class PaperSize(val label: String, val wMm: Float, val hMm: Float) {
    A4("A4", 210f, 297f),
    A5("A5", 148f, 210f),
    B5("B5", 176f, 250f),
    F4("F4", 215f, 330f),
    LETTER("Letter", 215.9f, 279.4f),
    SQUARE("Persegi", 210f, 210f);

    fun widthPt(landscape: Boolean) = mmToPt(if (landscape) hMm else wMm)
    fun heightPt(landscape: Boolean) = mmToPt(if (landscape) wMm else hMm)

    companion object {
        fun mmToPt(mm: Float) = mm * 72f / 25.4f

        fun ptToMm(pt: Float) = pt * 25.4f / 72f

        /** Tebak ukuran kertas dari dimensi halaman. Hasil null berarti ukuran custom. */
        fun match(w: Float, h: Float): Pair<PaperSize?, Boolean> {
            for (s in PaperSize.entries) {
                if (kotlin.math.abs(s.widthPt(false) - w) < 1f && kotlin.math.abs(s.heightPt(false) - h) < 1f) return s to false
                if (kotlin.math.abs(s.widthPt(true) - w) < 1f && kotlin.math.abs(s.heightPt(true) - h) < 1f) return s to true
            }
            return null to (w > h)
        }

        /** Batas ukuran custom, dalam milimeter. */
        const val CUSTOM_MIN_MM = 50f
        const val CUSTOM_MAX_MM = 1000f
    }
}

val PaperColors: List<Pair<String, Int>> = listOf(
    "Putih" to 0xFFFFFFFF.toInt(),
    "Krem" to 0xFFFBF5E6.toInt(),
    "Abu" to 0xFFEEF0F3.toInt(),
    "Hijau" to 0xFFE8F2EA.toInt(),
    "Gelap" to 0xFF23262C.toInt(),
)

val BookColors: List<Int> = listOf(
    0xFF6E3A5E.toInt(), // plum
    0xFF2F43B5.toInt(), // biru tinta
    0xFF2E6B4F.toInt(), // hijau hutan
    0xFFB4532A.toInt(), // bata
    0xFFC9962B.toInt(), // kunyit
    0xFF46505E.toInt(), // batu
    0xFFD9798F.toInt(), // mawar
    0xFF1F7A80.toInt(), // toska
)

val InkColors: List<Int> = listOf(
    0xFF1F2430.toInt(), 0xFF2F43B5.toInt(), 0xFFC0392B.toInt(), 0xFF1E7B52.toInt(),
    0xFF6E3A5E.toInt(), 0xFFE07B00.toInt(), 0xFF6B7280.toInt(), 0xFFFFFFFF.toInt(),
)

/** Warna isi sel tabel: warna muda seperti bayangan sel di Word, lalu beberapa warna tegas. */
val TableFillColors: List<Int> = listOf(
    0xFFF2F2F2.toInt(), 0xFFD9D9D9.toInt(), 0xFFDEEAF6.toInt(), 0xFFE2EFD9.toInt(), 0xFFFFF2CC.toInt(),
    0xFFFBE4D5.toInt(), 0xFFF8D7E3.toInt(), 0xFFE6DDF2.toInt(),
    0xFF2F43B5.toInt(), 0xFF1E7B52.toInt(), 0xFFC0392B.toInt(), 0xFFE07B00.toInt(), 0xFF6E3A5E.toInt(), 0xFF1F2430.toInt(),
)

/** Nama warna [TableFillColors], untuk pembaca layar. */
val TableFillNames: List<String> = listOf(
    "Abu muda", "Abu", "Biru muda", "Hijau muda", "Kuning muda", "Jingga muda", "Merah muda", "Ungu muda",
    "Biru", "Hijau", "Merah", "Jingga", "Ungu", "Hitam",
)

/** Nama warna [InkColors], untuk pembaca layar. */
val InkColorNames: List<String> = listOf("Hitam", "Biru", "Merah", "Hijau", "Ungu", "Jingga", "Abu-abu", "Putih")

val HighlighterColors: List<Int> = listOf(
    0xFFFFE14D.toInt(), 0xFF8BE38B.toInt(), 0xFFFF9FC6.toInt(),
    0xFF8ECFFF.toInt(), 0xFFFFB86B.toInt(), 0xFFC9A7FF.toInt(),
)

data class Book(
    val id: String,
    val title: String,
    val color: Int,
    val created: Long,
    val updated: Long,
    /** Urutan di rak (kecil di depan). Buku lama memakai waktu dibuat. */
    val order: Long = created,
    /** Disematkan: selalu di depan rak. */
    val pinned: Boolean = false,
    /** Catatan di buku ini diurutkan sendiri (diseret), bukan menurut terakhir diubah. */
    val manualNotes: Boolean = false,
    /** Gambar sampul (nama berkas di folder sampul), atau kosong untuk sampul warna. */
    val cover: String = "",
    /** Buku induk (folder bertingkat); kosong = langsung di rak. */
    val parent: String = "",
    /** Dikunci: dibuka dengan sidik jari/wajah atau PIN HP; berlaku juga untuk isi dan sub-bukunya. */
    val locked: Boolean = false,
    /** Latar di dalam buku ([Backdrop]); kosong = sama dengan latar rak. */
    val backdrop: String = "",
    /** Keterangan singkat isi buku, tampil di kepala layar isi buku. */
    val desc: String = "",
    /** Foto kepala layar isi buku (potongan yang tampil, di folder sampul); kosong = sampul foto atau foto beranda. */
    val head: String = "",
    /** Foto asli kepala buku (untuk mengatur ulang posisinya), dan letak potongannya "kiri,atas,kanan,bawah" (0..1). */
    val headOrig: String = "",
    val headCrop: String = "",
)

data class Note(
    val id: String,
    val bookId: String,
    val title: String,
    val created: Long,
    val updated: Long,
    val pageCount: Int,
    /** Urutan di bukunya bila bukunya diurutkan sendiri (kecil di atas). */
    val order: Long = 0L,
    /** Disematkan: selalu paling atas di bukunya. */
    val pinned: Boolean = false,
    /** Bila tidak kosong: entri ini adalah gambar dari ruang gambar (id karyanya), bukan catatan berhalaman. */
    val art: String = "",
    /** Nomor halaman yang dicetak di tiap halaman (lihat [PageNumberSpec]); kosong = tanpa nomor. */
    val pageNumbers: String = "",
    /** Dikunci: dibuka dengan sidik jari/wajah atau PIN HP; isi dan gambar kecilnya disembunyikan. */
    val locked: Boolean = false,
    /** Header dan footer tiap halaman (lihat [HeadFootSpec]); kosong = tanpa. */
    val headFoot: String = "",
    /** Ditandai sebagai buku bacaan: kartunya menampilkan bar kemajuan membaca. */
    val reading: Boolean = false,
)

/**
 * Link di dalam WInote: ke halaman catatan ini ("winote:page/<idHalaman>") atau ke catatan lain
 * ("winote:note/<idCatatan>" atau "winote:note/<idCatatan>/<idHalaman>").
 */
object InternalLink {
    const val PREFIX = "winote:"

    fun page(pageId: String) = "${PREFIX}page/$pageId"
    fun note(noteId: String, pageId: String? = null) = "${PREFIX}note/$noteId" + (pageId?.let { "/$it" } ?: "")
    fun isInternal(url: String) = url.startsWith(PREFIX)

    /** Hasil: (idCatatan atau null untuk catatan ini, idHalaman atau null). */
    fun parse(url: String): Pair<String?, String?>? {
        if (!isInternal(url)) return null
        val parts = url.removePrefix(PREFIX).split('/')
        return when (parts.firstOrNull()) {
            "page" -> parts.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let { null to it }
            "note" -> parts.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let { it to parts.getOrNull(2)?.takeIf { p -> p.isNotEmpty() } }
            else -> null
        }
    }
}

/**
 * Kartu hafalan. Kartu teks: [front] pertanyaan, [back] jawaban. Kartu selotip: [tapeKey] = "idHalaman:idSelotip",
 * depannya potongan halaman dengan selotip tertutup, belakangnya terbuka. [box] tingkat hafal 0..5 (Leitner),
 * [due] waktu kartu perlu diulang lagi.
 */
data class StudyCard(
    val id: String,
    val front: String,
    val back: String,
    val pageId: String = "",
    val tapeKey: String = "",
    val box: Int = 0,
    val due: Long = 0L,
) {
    val isTape: Boolean get() = tapeKey.isNotEmpty()

    /** Penilaian setelah melihat jawaban: 0 lupa, 1 ragu, 2 ingat. Hasil: kartu dengan jadwal ulang barunya. */
    fun rated(rating: Int, now: Long = System.currentTimeMillis()): StudyCard {
        val nb = when (rating) {
            0 -> 0
            1 -> box.coerceAtLeast(1)
            else -> (box + 1).coerceAtMost(5)
        }
        val wait = when (rating) {
            0 -> 60_000L
            1 -> INTERVALS[nb] / 2
            else -> INTERVALS[nb]
        }
        return copy(box = nb, due = now + wait)
    }

    companion object {
        private const val DAY = 24L * 3600_000L
        /** Jarak ulang tiap tingkat hafal: langsung, 1, 3, 7, 14, dan 30 hari. */
        val INTERVALS = longArrayOf(0L, DAY, 3 * DAY, 7 * DAY, 14 * DAY, 30 * DAY)
    }
}

/** Satu baris daftar isi catatan: judul bab yang menunjuk ke halaman [pageId]; [level] 0 = bab, 1 = sub-bab. */
data class OutlineEntry(val title: String, val pageId: String, val level: Int = 0)

/**
 * Penanda bacaan di Mode baca: halaman [pageId], titik ([x], [y]) dalam satuan halaman, [text] keterangannya (boleh
 * kosong), [color] warnanya. [edge]: menempel di tepi kanan halaman (dari tombol penanda) setinggi [y]; bila tidak,
 * menempel tepat di titik yang ditahan.
 */
data class ReadMark(
    val id: String,
    val pageId: String,
    val x: Float,
    val y: Float,
    val text: String,
    val color: Int,
    val created: Long,
    val edge: Boolean,
) {
    companion object {
        /** Warna penanda: merah, oranye, kuning, hijau, biru, ungu. */
        val COLORS = listOf(0xFFD84343.toInt(), 0xFFEF8A2B.toInt(), 0xFFE0B21C.toInt(), 0xFF3B9B57.toInt(), 0xFF3A73D6.toInt(), 0xFF8A55C8.toInt())
        fun newId(): String = java.util.UUID.randomUUID().toString().take(12)
    }
}

/**
 * Pengaturan nomor halaman sebuah catatan. [position]: 0 bawah tengah, 1 bawah kanan, 2 bawah kiri, 3 atas kanan,
 * 4 atas tengah. [format]: 0 "1", 1 "Hal. 1", 2 "1 / 12", 3 "- 1 -". [start]: nomor halaman pertama.
 * [skipFirst]: halaman pertama (sampul) tidak diberi nomor.
 */
data class PageNumberSpec(val position: Int = 0, val format: Int = 0, val start: Int = 1, val skipFirst: Boolean = false, val size: Float = 10f) {
    fun encode(): String = "$position,$format,$start,${if (skipFirst) 1 else 0},$size"

    /** Teks nomor untuk halaman ke-[index] (mulai 0) dari [total] halaman, atau null bila tanpa nomor. */
    fun label(index: Int, total: Int): String? {
        if (skipFirst && index == 0) return null
        val n = start + index - (if (skipFirst) 1 else 0)
        val last = start + total - 1 - (if (skipFirst) 1 else 0)
        return when (format) {
            1 -> "Hal. $n"
            2 -> "$n / $last"
            3 -> "- $n -"
            else -> "$n"
        }
    }

    companion object {
        val POSITIONS = listOf("Bawah tengah", "Bawah kanan", "Bawah kiri", "Atas kanan", "Atas tengah")
        val FORMATS = listOf("1", "Hal. 1", "1 / 12", "- 1 -")

        fun decode(s: String): PageNumberSpec? {
            if (s.isBlank()) return null
            val p = s.split(',')
            return runCatching {
                PageNumberSpec(
                    p[0].toInt().coerceIn(0, POSITIONS.lastIndex), p[1].toInt().coerceIn(0, FORMATS.lastIndex),
                    p[2].toInt(), p.getOrNull(3) == "1", p.getOrNull(4)?.toFloatOrNull()?.coerceIn(6f, 28f) ?: 10f,
                )
            }.getOrNull()
        }
    }
}

/** Urutan rak: buku yang disematkan dulu, lalu menurut urutan yang diatur. */
/** Buku yang tampil langsung di rak: tanpa induk, atau induknya sudah tidak ada. */
fun topBooks(books: List<Book>): List<Book> {
    val ids = books.mapTo(HashSet()) { it.id }
    return books.filter { it.parent.isEmpty() || it.parent == it.id || it.parent !in ids }
}

/** Sub-buku langsung di dalam buku [parent]. */
fun childBooks(books: List<Book>, parent: String): List<Book> = books.filter { it.parent == parent && it.id != parent }

/** Jalur dari buku paling atas sampai buku [id] (termasuk [id]). */
fun bookPath(books: List<Book>, id: String): List<Book> {
    val byId = books.associateBy { it.id }
    val out = ArrayList<Book>()
    var cur = byId[id]
    while (cur != null && out.none { it.id == cur!!.id } && out.size < 32) {
        out.add(0, cur)
        cur = cur.parent.takeIf { it.isNotEmpty() }?.let { byId[it] }
    }
    return out
}

/** Semua buku di dalam buku [id], sampai ke dalam-dalamnya (tanpa [id] sendiri). */
fun descendantBooks(books: List<Book>, id: String): Set<String> {
    val out = HashSet<String>()
    val todo = ArrayDeque(listOf(id))
    while (todo.isNotEmpty()) {
        val cur = todo.removeFirst()
        for (b in books) if (b.parent == cur && b.id != id && out.add(b.id)) todo.addLast(b.id)
    }
    return out
}

/** Semua buku sebagai pohon (urut rak), dengan kedalamannya: untuk daftar pilihan tujuan pindah. */
fun bookTree(books: List<Book>): List<Pair<Book, Int>> {
    val out = ArrayList<Pair<Book, Int>>()
    val seen = HashSet<String>()
    fun walk(list: List<Book>, depth: Int) {
        for (b in shelfOrder(list)) {
            if (!seen.add(b.id)) continue
            out.add(b to depth)
            if (depth < 12) walk(childBooks(books, b.id), depth + 1)
        }
    }
    walk(topBooks(books), 0)
    return out
}

fun shelfOrder(books: List<Book>): List<Book> =
    books.sortedWith(compareByDescending<Book> { it.pinned }.thenBy { it.order }.thenBy { it.created })

/**
 * Urutan catatan di satu buku: yang disematkan dulu, lalu menurut urutan yang diseret ([manual]) atau
 * yang terakhir diubah.
 */
fun notesOrder(notes: List<Note>, manual: Boolean): List<Note> =
    if (manual) notes.sortedWith(compareByDescending<Note> { it.pinned }.thenBy { it.order }.thenByDescending { it.updated })
    else notes.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.updated })

/** Satu lembar kertas. Ukuran dalam poin (1/72 inci). */
data class PageMeta(
    val id: String,
    val width: Float,
    val height: Float,
    val template: PaperTemplate,
    val paperColor: Int,
    /** Latar: "" polos, "tex:…" tekstur kertas, "img:…" gambar dari perangkat (lihat [PageBackground]). */
    val background: String = PageBackground.PLAIN,
    /** Transisi saat slide ini masuk ketika catatan diputar sebagai presentasi (nama [SlideTransition]; "" = tanpa). */
    val transition: String = "",
    /** Titik kunjung presentasi kanvas, menurut urutan dikunjungi (kosong = halaman biasa). */
    val scenes: List<Scene> = emptyList(),
    /** Halaman ini dilewati saat presentasi. */
    val skip: Boolean = false,
    /** Kamera langsung pindah antar titik kunjung, tanpa terbang. */
    val cut: Boolean = false,
) {
    val slideTransition: SlideTransition get() = SlideTransition.of(transition)
}

/** Satu titik kunjung di halaman kanvas, dalam satuan halaman. */
data class Scene(val l: Float, val t: Float, val r: Float, val b: Float)

/** Cara halaman berikutnya masuk saat catatan diputar sebagai slide. */
enum class SlideTransition(val label: String, val durationMs: Long) {
    NONE("Tanpa", 0),
    FADE("Pudar", 550),
    PUSH("Geser", 600),
    COVER("Menutup", 600),
    ZOOM("Zoom", 650),
    FLIP("Balik", 750);

    companion object {
        fun of(name: String): SlideTransition = entries.firstOrNull { it.name == name } ?: NONE
    }
}

/**
 * Animasi masuk benda, teks, atau tulisan tangan saat halaman diputar sebagai slide. Urutannya tersimpan di berkas,
 * jadi efek baru selalu ditambahkan di akhir. [durationMs] 0 untuk "Tertulis": lamanya mengikuti panjang tulisan.
 */
enum class AnimEffect(val label: String, val durationMs: Long) {
    APPEAR("Muncul", 0),
    FADE("Memudar", 500),
    ZOOM("Membesar", 550),
    POP("Melenting", 650),
    FLY_LEFT("Dari kiri", 650),
    FLY_RIGHT("Dari kanan", 650),
    FLY_BOTTOM("Dari bawah", 650),
    FLY_TOP("Dari atas", 650),
    WIPE("Mengusap", 750),
    SPIN("Berputar", 800),
    WRITE("Tertulis", 0),
}

/** Animasi satu objek: muncul pada langkah ke-[order] (1, 2, ...); objek dengan langkah sama muncul bersamaan. */
data class SlideAnim(val order: Int, val effect: AnimEffect)

/** Lapisan benda, teks, atau coretan (untuk mengurutkan gambarnya). */
fun layerZ(o: Any): Long = when (o) {
    is PageItem -> o.z
    is TextItem -> o.z
    is Stroke -> o.z
    else -> 0L
}

/** Satu goresan. Koordinat dalam satuan halaman, tekanan 0..1. Tidak diubah setelah dibuat. */
/** Tulisan yang dibuat saat merekam: rekaman [file] (di folder catatan) pada milidetik ke-[at]. */
data class AudioMark(val file: String, val at: Long)

class Stroke(
    val tool: Tool,
    val color: Int,
    val width: Float,
    val xs: FloatArray,
    val ys: FloatArray,
    val ps: FloatArray,
) {
    val size: Int get() = xs.size
    val bounds = RectF()

    /** Waktu tiap titik (ms). Hanya ada untuk goresan yang baru ditulis; membantu pengenal tulisan. */
    var times: LongArray? = null

    /** Kelompok; 0 bila tidak dikelompokkan. */
    var group: Long = 0L
    /** Urutan lapisan di halaman: makin besar makin di depan. */
    var z: Long = 0L

    /** Bekas kuas penghapus lembut yang menempel pada goresan ini (koordinat halaman). */
    var masks: List<Stroke>? = null
    /** Animasi masuk saat halaman diputar sebagai slide; null: langsung tampil. */
    var anim: SlideAnim? = null
    /** Dikunci: tidak bisa digeser atau terhapus penghapus. */
    var locked: Boolean = false
    /** Ditulis saat merekam rapat: detik rekaman ketika goresan ini ditulis. */
    var audio: AudioMark? = null

    /** Gelembung: warna isi (warna garis luarnya adalah [color]). */
    var fill: Int = 0xFFFFFFFF.toInt()
    /** Gelembung: tebal garis luar di tiap sisi, dalam satuan halaman. */
    var edge: Float = 3f

    /**
     * Garis putus-putus: panjang potongan yang tampak dan jarak antar potongan, keduanya kelipatan tebal goresan
     * (0 = garis utuh). Potongan berujung bulat; potongan sepanjang 1× tebal = titik-titik.
     */
    var dash: Float = 0f
    var gap: Float = 0f
    /** Alpha Lock: goresan hanya tampil di atas tinta yang sudah ada sebelumnya. */
    var clip: Boolean = false
    /** Isi warna hasil seret-warna: titik-titiknya kontur daerah ([ps] 1 = awal kontur baru). */
    var area: Boolean = false

    /** Salinan dengan titik yang sama, lengkap dengan kelompok, lapisan, bekas penghapus, animasi, dan kuncinya. */
    fun copyAll(): Stroke = Stroke(tool, color, width, xs, ys, ps).also {
        it.fill = fill
        it.edge = edge
        it.dash = dash
        it.gap = gap
        it.clip = clip
        it.area = area
        it.group = group
        it.z = z
        it.times = times
        it.masks = masks
        it.anim = anim
        it.locked = locked
        it.audio = audio
    }

    /** Salinan dengan satu bekas penghapus lembut tambahan. */
    fun withMask(m: Stroke): Stroke = copyAll().also { it.masks = masks.orEmpty() + m }

    init {
        if (xs.isNotEmpty()) {
            var l = xs[0]; var t = ys[0]; var r = xs[0]; var b = ys[0]
            for (i in 1 until xs.size) {
                val x = xs[i]; val y = ys[i]
                if (x < l) l = x; if (x > r) r = x
                if (y < t) t = y; if (y > b) b = y
            }
            val pad = width * 1.2f + 1f + (if (tool == Tool.BUBBLE) 18f else 0f)
            bounds.set(l - pad, t - pad, r + pad, b + pad)
        }
    }
}

/** Teks ketik di halaman, misalnya hasil ubah tulisan tangan. Posisi dan ukuran dalam poin. */
class TextItem(
    val x: Float,
    val y: Float,
    val width: Float,
    val text: String,
    val size: Float,
    val color: Int,
    val font: String = FontRegistry.DEFAULT,
    val align: Align = Align.LEFT,
    /** Huruf tebal, miring, bergaris bawah, atau dicoret. */
    val runs: TextRuns = TextRuns.EMPTY,
    /**
     * Jarak antarbaris tetap (poin), supaya tiap baris duduk tepat di garis kertas bergaris; 0 = jarak biasa.
     */
    val linePitch: Float = 0f,
) {
    /** Kelompok; 0 bila tidak dikelompokkan. */
    var group: Long = 0L
    /** Urutan lapisan di halaman: makin besar makin di depan. */
    var z: Long = 0L

    /**
     * Bekas kuas penghapus lembut yang menempel pada teks ini, dalam koordinat teks (titik kiri atas = 0,
     * satuan = ukuran huruf), jadi ikut tergeser dan membesar bersama teksnya.
     */
    var masks: List<Stroke>? = null
    /** Bekas penghapus dalam koordinat halaman (dihitung sekali, tidak disimpan). */
    @Volatile var pageMasks: List<Stroke>? = null
    /** Animasi masuk saat halaman diputar sebagai slide; null: langsung tampil. */
    var anim: SlideAnim? = null
    /** Dikunci: tidak bisa digeser, diubah lebarnya, atau terhapus penghapus (isinya tetap bisa diketik). */
    var locked: Boolean = false

    private fun keep(t: TextItem): TextItem {
        t.group = group
        t.z = z
        t.masks = masks
        t.anim = anim
        t.locked = locked
        return t
    }

    /** Salinan dengan satu bekas penghapus lembut tambahan ([m] dalam koordinat teks). */
    fun withMask(m: Stroke) = keep(TextItem(x, y, width, text, size, color, font, align, runs, linePitch)).also { it.masks = masks.orEmpty() + m }

    /** Isi lain; gaya hurufnya dipotong bila teksnya lebih pendek (atau diberikan sendiri lewat [runs]). */
    fun withText(text: String, runs: TextRuns = this.runs.clamp(text.length)) =
        keep(TextItem(x, y, width, text, size, color, font, align, runs, linePitch))
    fun withRuns(r: TextRuns) = keep(TextItem(x, y, width, text, size, color, font, align, r, linePitch))
    fun withAlign(a: Align) = keep(TextItem(x, y, width, text, size, color, font, a, runs, linePitch))
    fun withColor(c: Int) = keep(TextItem(x, y, width, text, size, c, font, align, runs, linePitch))
    /** Posisi lain (misalnya diselaraskan ke garis kertas), isi dan gaya sama. */
    fun at(x: Float, y: Float) = keep(TextItem(x, y, width, text, size, color, font, align, runs, linePitch))
    /** Salinan dengan posisi, lebar, dan ukuran huruf lain. */
    fun moved(x: Float, y: Float, width: Float, size: Float) =
        keep(TextItem(x, y, width, text, size, color, font, align, runs, if (this.size > 0f) linePitch * size / this.size else linePitch))
    /** Kotak teks dengan lebar lain; ukuran huruf tetap, barisnya mengalir ulang. */
    fun withBox(x: Float, width: Float) = keep(TextItem(x, y, width, text, size, color, font, align, runs, linePitch))
    /** Tata letak teks yang sudah dihitung, disimpan supaya tidak dihitung ulang tiap bingkai. */
    @Volatile var layout: StaticLayout? = null
    /**
     * Benda di halaman yang harus dihindari teks ini (l, t, r, b berurutan, satuan halaman); diisi saat halaman
     * digambar ([id.hananote.ink.TextWrap]), tidak disimpan.
     */
    @Volatile var wrapRects: FloatArray? = null
}

/** Isi satu halaman: goresan, teks, dan benda tempelan. Daftar ini diubah langsung oleh kanvas. */
class PageContent(
    val strokes: MutableList<Stroke> = mutableListOf(),
    val texts: MutableList<TextItem> = mutableListOf(),
    val items: MutableList<PageItem> = mutableListOf(),
) {
    fun copy() = PageContent(ArrayList(strokes), ArrayList(texts), ArrayList(items))

    /** Salinan lepas (untuk halaman duplikat): kelompok di salinan bisa diubah tanpa memengaruhi aslinya. */
    fun deepCopy(): PageContent {
        val ss = strokes.mapTo(ArrayList()) { s -> s.copyAll() }
        val ts = texts.mapTo(ArrayList()) { it.moved(it.x, it.y, it.width, it.size) }
        val its = items.mapTo(ArrayList()) { it.placed(it.x, it.y, it.w, it.h) }
        return PageContent(ss, ts, its)
    }
}

// ---------------- tema aplikasi ----------------

enum class Accent(val label: String, val light: Long, val lightContainer: Long, val dark: Long, val darkContainer: Long) {
    HANA("Anggur", 0xFF6E3A5E, 0xFFF4DDEA, 0xFFE8B6D3, 0xFF5A2B4C),
    TINTA("Tinta", 0xFF2F43B5, 0xFFDDE1FF, 0xFFB9C3FF, 0xFF283593),
    DAUN("Daun", 0xFF2E6B4F, 0xFFCDEBD9, 0xFF9BD5B4, 0xFF1E4D38),
    SENJA("Senja", 0xFFB4532A, 0xFFFFDBCC, 0xFFFFB693, 0xFF7A3416),
    KUNYIT("Kunyit", 0xFF7F5A00, 0xFFFFE08F, 0xFFF2C14E, 0xFF5E4300),
    BATU("Batu", 0xFF46505E, 0xFFDCE2EC, 0xFFBCC6D3, 0xFF333B47),
}

enum class ThemeMode(val label: String) { SYSTEM("Ikuti sistem"), LIGHT("Terang"), DARK("Gelap") }

/**
 * Gaya kaca khusus layar menulis dan Mode baca (titik tiga › Gaya kaca layar menulis), terpisah dari Tampilan
 * aplikasi. [tint] = warna badan semua kaca ("BENING" = kaca tanpa warna, kunci warna kaca, atau "#RRGGBB");
 * [see] transparansi 0..100; [blur] dp 0..40; [shine] kilau tepi 0..100; [refract] pembiasan tepi 0..5.
 */
data class EditorGlass(
    val tint: String = "BENING",
    val see: Int = 70,
    val blur: Int = 24,
    val shine: Int = 80,
    val refract: Int = 2,
)

data class ThemeSettings(
    val accent: Accent = Accent.HANA,
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val serifTitles: Boolean = true,
    /** Gaya kaca ringan (bawaan). Mati = tampilan lama. */
    val glass: Boolean = true,
    /** Transparansi panel kaca dalam persen, 0..60. */
    val glassClear: Int = 30,
    /** Warna utama pilihan bebas dari palet (ARGB); 0 = pakai [accent]. */
    val customAccent: Int = 0,
    /** Ukuran semua tulisan aplikasi dalam persen (80..140), di atas ukuran huruf sistem HP. */
    val textScale: Int = 100,
    /** Gaya Liquid Glass: latar hutan, kaca buram dengan kilau dan bias di tepi. */
    val liquid: Boolean = false,
    /** Kekuatan buram kaca Liquid Glass (dp, 0..40). */
    val liquidBlur: Int = 24,
    /** Kilau tepi kaca Liquid Glass dalam persen (0..100). */
    val liquidShine: Int = 80,
    /** Kurangi transparansi: panel hampir padat (khusus perangkat ini). */
    val reduceClear: Boolean = false,
    /** Warna kaca Liquid Glass untuk menu samping, pil, dan tombol utama: BENING, DAUN, LANGIT, ANGGUR, SENJA. */
    val liquidTint: String = "DAUN",
    /** Pembiasan tepi kaca (lensa di pinggir panel), 0..5. Butuh Android 13 ke atas. */
    val liquidRefract: Int = 2,
    /** Saat mode hemat baterai menyala, kaca diganti versi ringan (khusus perangkat ini). */
    val liquidSaver: Boolean = true,
    /** Transparansi tombol dan panel kaca: 0 = tidak transparan (padat), 100 = paling bening. */
    val liquidSee: Int = 70,
    /** Transparansi bilah dan wadah kaca (bilah kuas, wadah tombol, bilah atas, panel): 0 = padat, 100 = paling bening. */
    val liquidSeeBar: Int = 70,
    /** Lengkung sudut kertas di layar 0..100 (0 = kotak); -1 = otomatis (bulat di Liquid Glass). */
    val paperCorner: Int = -1,
    /** Ring di tepi kiri kertas: 1 ya, 0 tidak, -1 otomatis (ya di Liquid Glass). */
    val paperRings: Int = -1,
    /** Pita pembatas di pojok kertas: 1 ya, 0 tidak, -1 otomatis (ya di Liquid Glass). */
    val paperRibbon: Int = -1,
    /** Kertas bening di layar 0..30 %. */
    val paperClear: Int = 0,
) {
    val cornerPct: Int get() = if (paperCorner < 0) (if (liquid) 40 else 0) else paperCorner.coerceIn(0, 100)
    val ringsOn: Boolean get() = if (paperRings < 0) liquid else paperRings == 1
    val ribbonOn: Boolean get() = if (paperRibbon < 0) liquid else paperRibbon == 1
}

/** Penampung titik selama goresan masih ditulis. */
class StrokeBuilder(val tool: Tool, val color: Int, val width: Float) {
    /** Gelembung: warna isi dan tebal garis luar. */
    var fill: Int = 0xFFFFFFFF.toInt()
    var edge: Float = 3f
    /** Garis putus-putus (lihat [Stroke.dash]). */
    var dash: Float = 0f
    var gap: Float = 0f
    var clip = false
    var xs = FloatArray(256); private set
    var ys = FloatArray(256); private set
    var ps = FloatArray(256); private set
    private var ts = LongArray(256)
    var size = 0; private set

    val lastX get() = xs[size - 1]
    val lastY get() = ys[size - 1]

    fun add(x: Float, y: Float, p: Float, t: Long = 0L) {
        if (size == xs.size) {
            val n = size * 2
            xs = xs.copyOf(n); ys = ys.copyOf(n); ps = ps.copyOf(n); ts = ts.copyOf(n)
        }
        xs[size] = x; ys[size] = y; ps[size] = p; ts[size] = t
        size++
    }

    fun build() = Stroke(tool, color, width, xs.copyOf(size), ys.copyOf(size), ps.copyOf(size)).also {
        it.fill = fill
        it.edge = edge
        it.dash = dash
        it.gap = gap
        it.clip = clip
        if (size > 0 && ts[0] > 0L) it.times = ts.copyOf(size)
    }
}


/**
 * Header (atas) dan footer (bawah) tiap halaman catatan. [headAlign]/[footAlign]: 0 kiri, 1 tengah, 2 kanan.
 * Isinya boleh memakai {judul}, {tanggal}, {hal}, dan {jumlah}.
 */
data class HeadFootSpec(
    val head: String = "",
    val foot: String = "",
    val headAlign: Int = 0,
    val footAlign: Int = 2,
    val line: Boolean = true,
    val skipFirst: Boolean = false,
    val size: Float = 9f,
) {
    val empty: Boolean get() = head.isBlank() && foot.isBlank()

    fun encode(): String = org.json.JSONObject()
        .put("h", head).put("f", foot).put("ha", headAlign).put("fa", footAlign)
        .put("l", line).put("s1", skipFirst).put("sz", size.toDouble()).toString()

    /** Isi header/footer halaman ke-[index] (mulai 0) dari [total] halaman. */
    fun fill(text: String, title: String, index: Int, total: Int, date: String): String =
        text.replace("{judul}", title).replace("{tanggal}", date)
            .replace("{hal}", (index + 1).toString()).replace("{jumlah}", total.toString())

    companion object {
        val ALIGNS = listOf("Kiri", "Tengah", "Kanan")

        fun decode(s: String): HeadFootSpec? {
            if (s.isBlank()) return null
            return runCatching {
                val o = org.json.JSONObject(s)
                HeadFootSpec(
                    o.optString("h", ""), o.optString("f", ""), o.optInt("ha", 0).coerceIn(0, 2), o.optInt("fa", 2).coerceIn(0, 2),
                    o.optBoolean("l", true), o.optBoolean("s1", false), o.optDouble("sz", 9.0).toFloat().coerceIn(6f, 20f),
                )
            }.getOrNull()?.takeIf { !it.empty }
        }
    }
}

/** Tema stiker buatan sendiri: nama dan berkas-berkas stiker (di folder stiker) yang masuk ke dalamnya. */
data class StickerTheme(val id: String, val name: String, val files: List<String>)
