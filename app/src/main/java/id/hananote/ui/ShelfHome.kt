@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package id.hananote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.hananote.data.Book
import id.hananote.data.FontRegistry
import id.hananote.data.FontEntry
import java.time.LocalTime
import kotlin.math.sin

/** Sapaan menurut jam. */
internal fun shelfGreeting(): String {
    val h = LocalTime.now().hour
    return when {
        h < 4 -> "Selamat malam"
        h < 11 -> "Selamat pagi"
        h < 15 -> "Selamat siang"
        h < 18 -> "Selamat sore"
        else -> "Selamat malam"
    }
}

/** Kalimat bawaan di bawah sapaan. */
internal const val SHELF_SUBTITLE = "Catat ide, rencana, dan hal pentingmu di sini."

/**
 * Kepala beranda: foto pilihan pengguna ([photo]) atau langit dan perbukitan yang digambar dengan kode
 * (mengikuti warna tema). Bagian bawahnya selalu memudar ke latar di belakangnya, apa pun gambarnya.
 * Tekan lama sapaan untuk mengubahnya ([onEditGreeting]). [trailing] = ikon di kanan atas, [bottom] = tombol pintas.
 */
@Composable
internal fun ShelfHeader(
    showBrand: Boolean,
    photo: ImageBitmap?,
    greeting: String,
    subtitle: String,
    onEditGreeting: () -> Unit,
    trailing: @Composable RowScope.() -> Unit,
    bottom: @Composable () -> Unit,
    onMeasured: (Int, Int) -> Unit = { _, _ -> },
    /** Warna tulisan sapaan (atau judul buku); bawaannya putih. */
    textColor: Color = Color.White,
    /** Tombol di kiri atas (mis. kembali), menggantikan nama aplikasi. */
    leading: (@Composable () -> Unit)? = null,
    editLabel: String = "Ubah sapaan",
    editDescription: String = "Sapaan, tahan lama untuk mengubah",
    /** Warna kalimat di bawah judul; bawaannya warna judul yang sedikit lebih pudar. */
    subtitleColor: Color = textColor.copy(alpha = 0.92f),
    titleFont: androidx.compose.ui.text.font.FontFamily? = null,
    subtitleFont: androidx.compose.ui.text.font.FontFamily? = null,
) {
    val cs = MaterialTheme.colorScheme
    val top = lerp(cs.primary, Color.Black, 0.12f)
    val mid = lerp(cs.primary, Color.White, 0.40f)
    val low = lerp(cs.primary, Color.White, 0.70f)
    val hillA = lerp(cs.primary, Color.White, 0.25f).copy(alpha = 0.55f)
    val hillB = cs.primary.copy(alpha = 0.40f)
    Box(Modifier.fillMaxWidth().onSizeChanged { onMeasured(it.width, it.height) }) {
        // Lapisan gambar dengan topeng gradasi: bawahnya benar-benar tembus pandang, jadi menyatu dengan latar rak.
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Black, 1f to Color.Transparent),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            if (photo != null) {
                Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                // Gelap tipis di atas supaya tulisan putih tetap terbaca di foto yang terang.
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.40f), Color.Black.copy(alpha = 0.10f)))
                    )
                )
            } else Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawRect(Brush.verticalGradient(listOf(top, mid, low), startY = 0f, endY = h))
                val sun = Offset(w * 0.84f, h * 0.30f)
                drawCircle(
                    Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), center = sun, radius = h * 0.42f),
                    radius = h * 0.42f, center = sun,
                )
                fun hill(y0: Float, amp: Float, phase: Float, color: Color) {
                    val p = Path()
                    p.moveTo(0f, h)
                    val n = 28
                    for (i in 0..n) {
                        val x = w * i / n
                        p.lineTo(x, y0 - amp * sin(phase + i * 0.30f))
                    }
                    p.lineTo(w, h)
                    p.close()
                    drawPath(p, color)
                }
                hill(h * 0.58f, h * 0.05f, 0.4f, hillA)
                hill(h * 0.70f, h * 0.06f, 2.1f, hillB)
                for (k in 0..5) {
                    val cx = w * (0.50f + 0.05f * k)
                    val cy = h * (0.04f + 0.035f * (k % 3))
                    rotate(35f + 22f * k, pivot = Offset(cx, cy)) {
                        drawOval(Color.White.copy(alpha = 0.16f), topLeft = Offset(cx, cy), size = Size(h * 0.20f, h * 0.075f))
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                CompositionLocalProvider(LocalContentColor provides Color.White) {
                    leading?.invoke()
                    if (showBrand && leading == null) {
                        Text("WInote", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.weight(1f))
                    trailing()
                }
            }
            Spacer(Modifier.height(6.dp))
            Column(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .combinedClickable(
                        onClickLabel = null,
                        onLongClickLabel = editLabel,
                        onLongClick = onEditGreeting,
                        onClick = {},
                    )
                    .semantics { contentDescription = editDescription },
            ) {
                Text(
                    greeting,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    fontFamily = titleFont,
                )
                if (subtitle.isNotBlank()) Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                    fontFamily = subtitleFont,
                )
            }
            Spacer(Modifier.height(18.dp))
            bottom()
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** Pilihan warna tulisan sapaan (0 = putih bawaan). */
internal val GREETING_COLORS = listOf(
    0 to "Putih",
    0xFF1F2430.toInt() to "Hitam",
    0xFFFFF3C4.toInt() to "Krem",
    0xFFFFD54F.toInt() to "Kuning",
    0xFFFFB3C7.toInt() to "Merah muda",
    0xFF1B5E20.toInt() to "Hijau tua",
    0xFF0D3B66.toInt() to "Biru tua",
)

/** Warna tulisan sapaan dari pengaturan (0 = putih). */
internal fun greetingColor(argb: Int): Color = if (argb == 0) Color.White else Color(argb)

/** Ubah sapaan, kalimat di bawahnya, dan warnanya; kosongkan sapaan untuk sapaan otomatis menurut jam. */
@Composable
internal fun GreetingDialog(greeting: String, subtitle: String, color: Int, onDismiss: () -> Unit, onSave: (String, String, Int) -> Unit) {
    var g by remember { mutableStateOf(greeting) }
    var sub by remember { mutableStateOf(subtitle) }
    var col by remember { mutableStateOf(color) }
    var free by remember { mutableStateOf(color != 0 && GREETING_COLORS.none { it.first == color }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah sapaan") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = g, onValueChange = { g = it.take(60) },
                    label = { Text("Sapaan") },
                    placeholder = { Text(shelfGreeting()) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = sub, onValueChange = { sub = it.take(120) },
                    label = { Text("Kalimat di bawahnya") },
                    placeholder = { Text(SHELF_SUBTITLE) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Warna tulisan", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GREETING_COLORS.forEach { (argb, name) ->
                        val on = !free && col == argb
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(greetingColor(argb))
                                .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { col = argb; free = false }
                                .semantics { contentDescription = "Warna $name" },
                        )
                    }
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                            .border(if (free) 3.dp else 1.dp, if (free) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { free = !free }
                            .semantics { contentDescription = "Warna bebas" },
                    )
                }
                if (free) {
                    AccentPalette(
                        color = if (col == 0) 0xFFFFFFFF.toInt() else col,
                        onChange = { c -> col = c or 0xFF000000.toInt() },
                    )
                }
                // Contoh tulisan di atas warna hijau kepala beranda.
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Brush.verticalGradient(listOf(lerp(MaterialTheme.colorScheme.primary, Color.Black, 0.12f), lerp(MaterialTheme.colorScheme.primary, Color.White, 0.40f))))
                        .padding(12.dp),
                ) {
                    Text(g.ifBlank { shelfGreeting() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = greetingColor(col))
                }
                Text(
                    "Biarkan sapaan kosong supaya otomatis: Selamat pagi, siang, sore, atau malam menurut jam. Warnanya juga dipakai judul di dalam buku.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(g.trim(), sub.trim(), col) }) { Text("Simpan") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onSave("", "", 0) }) { Text("Bawaan") }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        },
    )
}

/** Ubah keterangan singkat isi buku (tampil di bawah judul buku). */
@Composable
internal fun BookDescDialog(title: String, desc: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var d by remember { mutableStateOf(desc) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Keterangan buku") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = d, onValueChange = { d = it.take(200) },
                    label = { Text("Buku ini tentang apa?") },
                    placeholder = { Text("Mis. Catatan kuliah semester 3") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Keterangan buku" },
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(d.trim()) }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

/** Tombol pintas: kartu (HP) atau pil (tablet). */
@Composable
internal fun ShelfQuick(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    badge: Int = 0,
    pill: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val bg = if (primary) cs.primary else cs.surface.copy(alpha = 0.95f)
    val fg = if (primary) cs.onPrimary else cs.onSurface
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(if (pill) 26.dp else 20.dp),
        color = bg,
        contentColor = fg,
        shadowElevation = 3.dp,
    ) {
        if (pill) {
            Row(
                Modifier.height(50.dp).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BadgedBox(badge = { if (badge > 0) Badge { Text("$badge") } }) { Icon(icon, contentDescription = null) }
                Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        } else {
            Column(
                Modifier.fillMaxWidth().heightIn(min = 78.dp).padding(horizontal = 2.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                BadgedBox(badge = { if (badge > 0) Badge { Text("$badge") } }) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** "Koleksi Buku · n buku" dan pilihan kisi besar / kecil. */
@Composable
internal fun ShelfSectionBar(count: Int, compact: Boolean, onCompact: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tc = LocalTextColors.current
        val head = tc.pick("warna_judul_bagian", LocalContentColor.current)
        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(24.dp), tint = head)
        Spacer(Modifier.width(8.dp))
        Text("Koleksi Buku", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = head, fontFamily = tc.family("warna_judul_bagian"))
        Spacer(Modifier.width(8.dp))
        Text(
            "· $count buku",
            style = MaterialTheme.typography.labelLarge,
            color = if (tc.has("warna_judul_bagian")) head.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = tc.family("warna_judul_bagian"),
        )
        Spacer(Modifier.weight(1f))
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), shadowElevation = 1.dp) {
            Row(Modifier.padding(2.dp)) {
                ToggleCell(Icons.Filled.GridView, "Tampilan kisi", !compact) { onCompact(false) }
                ToggleCell(Icons.AutoMirrored.Filled.ViewList, "Tampilan daftar", compact) { onCompact(true) }
            }
        }
    }
}

@Composable
private fun ToggleCell(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(width = 46.dp, height = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) cs.primary else Color.Transparent)
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) cs.onPrimary else cs.onSurfaceVariant, modifier = Modifier.size(22.dp))
    }
}

/** Bilah bawah HP: Beranda, Cari, tombol + di tengah, Agenda, dan Saya (menu lainnya). */
@Composable
internal fun ShelfBottomBar(
    agendaBadge: Int,
    onSearch: () -> Unit,
    onAgenda: () -> Unit,
    addItems: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
    moreItems: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var addOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    Surface(
        color = cs.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        shadowElevation = 14.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavCell(Icons.Filled.Home, "Beranda", selected = true, modifier = Modifier.weight(1f)) {}
            NavCell(Icons.Filled.Search, "Cari", modifier = Modifier.weight(1f), onClick = onSearch)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(56.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(cs.primary)
                        .clickable(onClickLabel = "Tambah baru") { addOpen = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Tambah baru", tint = cs.onPrimary, modifier = Modifier.size(30.dp))
                }
                DropdownMenu(expanded = addOpen, onDismissRequest = { addOpen = false }) { addItems(this) { addOpen = false } }
            }
            NavCell(Icons.Filled.Alarm, "Agenda", badge = agendaBadge, modifier = Modifier.weight(1f), onClick = onAgenda)
            Box(Modifier.weight(1f)) {
                NavCell(Icons.Filled.Person, "Saya", modifier = Modifier.fillMaxWidth()) { moreOpen = true }
                DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) { moreItems(this) { moreOpen = false } }
            }
        }
    }
}

@Composable
private fun NavCell(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    badge: Int = 0,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(if (selected) cs.primary else Color.Transparent)
                .clickable(onClickLabel = label, onClick = onClick)
                .padding(horizontal = if (selected) 16.dp else 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val fg = if (selected) cs.onPrimary else cs.onSurface
            BadgedBox(badge = { if (badge > 0) Badge { Text("$badge") } }) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
            }
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

/** Sidebar hijau tablet: pintasan ke semua fitur beranda, dan daftar buku berwarna. */
@Composable
internal fun ShelfSidebar(
    books: List<Book>,
    items: List<SideEntry>,
    onBook: (Book) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val c1 = lerp(cs.primary, Color.Black, 0.18f)
    val c2 = lerp(cs.primary, Color.Black, 0.45f)
    Column(
        modifier
            .width(250.dp)
            .fillMaxHeight()
            .background(Brush.verticalGradient(listOf(c1, c2)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 14.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("WInote", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                items.forEach { e -> SideRow(e) }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.25f))
                Spacer(Modifier.height(10.dp))
                Text("Buku", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = Color.White.copy(alpha = 0.85f))
                books.forEach { b ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClickLabel = "Buka buku") { onBook(b) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(Color(b.color).copy(alpha = 1f)))
                        Spacer(Modifier.width(12.dp))
                        Text(b.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

internal class SideEntry(
    val icon: ImageVector,
    val label: String,
    val selected: Boolean = false,
    val badge: Int = 0,
    val onClick: () -> Unit,
)

@Composable
private fun SideRow(e: SideEntry) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (e.selected) Color.White.copy(alpha = 0.88f) else Color.Transparent)
            .clickable(onClickLabel = e.label, onClick = e.onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (e.selected) MaterialTheme.colorScheme.primary else Color.White
        BadgedBox(badge = { if (e.badge > 0) Badge { Text("${e.badge}") } }) {
            Icon(e.icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(e.label, style = MaterialTheme.typography.bodyLarge, color = fg, fontWeight = if (e.selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
    }
}


/**
 * Status bar di atas kepala bergambar: selama kepala masih terlihat, ikon status bar putih di atas fotonya; setelah
 * digulir lewat, status bar diberi alas warna latar dan ikonnya kembali seperti biasa.
 */
@Composable
internal fun HeaderStatusBar(grid: androidx.compose.foundation.lazy.grid.LazyGridState) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val top = WindowInsets.statusBars.getTop(density)
    // Kepala dianggap masih terlihat selama bagian fotonya yang tidak memudar masih di bawah status bar.
    val headerVisible by remember(grid, top) {
        androidx.compose.runtime.derivedStateOf {
            val info = grid.layoutInfo
            val f = info.visibleItemsInfo.firstOrNull()
            info.totalItemsCount == 0 || (f != null && f.key == "kepala" && f.offset.y + f.size.height * 0.55f > top)
        }
    }
    val view = androidx.compose.ui.platform.LocalView.current
    val bg = MaterialTheme.colorScheme.background
    val darkTheme = bg.luminance() < 0.5f
    DisposableEffect(headerVisible, darkTheme) {
        var ctx: android.content.Context? = view.context
        while (ctx is android.content.ContextWrapper && ctx !is android.app.Activity) ctx = ctx.baseContext
        val window = (ctx as? android.app.Activity)?.window
        val c = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val before = c?.isAppearanceLightStatusBars
        c?.isAppearanceLightStatusBars = !headerVisible && !darkTheme
        onDispose { if (c != null && before != null) c.isAppearanceLightStatusBars = before }
    }
    if (!headerVisible) {
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(bg.copy(alpha = 0.96f)),
        )
    }
}


/**
 * Warna dan huruf tulisan pilihan pengguna di beranda dan daftar catatan (tidak ada = bawaan tema). Kunci
 * selalu kunci warna (mis. "warna_nama_buku"); hurufnya dicari lewat [id.hananote.data.Repository.fontKeyFor].
 */
internal class TextColors(private val m: Map<String, Int>, private val f: Map<String, String> = emptyMap()) {
    fun has(key: String) = (m[key] ?: 0) != 0
    fun pick(key: String, default: Color): Color = m[key]?.takeIf { it != 0 }?.let { Color(it) } ?: default
    fun family(key: String): androidx.compose.ui.text.font.FontFamily? =
        f[id.hananote.data.Repository.fontKeyFor(key)]?.let { fontFamilyOf(it) }
}

private val familyCache = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.text.font.FontFamily>()

/** Keluarga huruf Compose dari id font WInote ("sys:…" atau "file:…"); null bila berkasnya belum ada. */
internal fun fontFamilyOf(fontId: String): androidx.compose.ui.text.font.FontFamily? {
    if (fontId.isEmpty()) return null
    familyCache[fontId]?.let { return it }
    if (fontId.startsWith("file:")) {
        val f = FontRegistry.dir?.let { java.io.File(it, fontId.removePrefix("file:")) }
        if (f == null || !f.exists()) return null
    }
    val fam = runCatching { androidx.compose.ui.text.font.FontFamily(FontRegistry.typeface(fontId)) }.getOrNull() ?: return null
    familyCache[fontId] = fam
    return fam
}

internal val LocalTextColors = androidx.compose.runtime.staticCompositionLocalOf { TextColors(emptyMap()) }

/** Pilihan warna siap pakai untuk tulisan (0 = bawaan). */
private val TEXT_SWATCHES = listOf(
    0 to "Bawaan",
    0xFFFFFFFF.toInt() to "Putih",
    0xFF1F2430.toInt() to "Hitam",
    0xFF6E3A5E.toInt() to "Anggur",
    0xFFFFF3C4.toInt() to "Krem",
    0xFFFFD54F.toInt() to "Kuning",
    0xFFFFB3C7.toInt() to "Merah muda",
    0xFF1B5E20.toInt() to "Hijau tua",
    0xFF0D3B66.toInt() to "Biru tua",
)

private val TEXT_COLOR_ROWS = listOf(
    Triple("Beranda", "sapaan_warna", "Sapaan (Selamat pagi…)"),
    Triple("Beranda", "warna_sapaan_bawah", "Kalimat di bawah sapaan"),
    Triple("Beranda", "warna_judul_bagian", "Judul Koleksi Buku"),
    Triple("Beranda", "warna_nama_buku", "Nama buku"),
    Triple("Beranda", "warna_info_buku", "Jumlah catatan di bawah nama buku"),
    Triple("Di dalam buku", "warna_judul_isi", "Judul buku"),
    Triple("Di dalam buku", "warna_ket_isi", "Keterangan buku"),
    Triple("Di dalam buku", "warna_judul_catatan", "Judul catatan"),
    Triple("Di dalam buku", "warna_info_catatan", "Tanggal dan jumlah halaman catatan"),
)

/** Atur warna dan huruf setiap tulisan di beranda dan di daftar catatan; perubahan langsung terlihat dan ikut sinkron. */
@Composable
internal fun TextColorsDialog(
    colors: Map<String, Int>,
    fonts: Map<String, String>,
    fontList: List<FontEntry>,
    onChange: (String, Int) -> Unit,
    onFont: (String, String) -> Unit,
    onAddFont: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var open by remember { mutableStateOf<String?>(null) }
    var free by remember { mutableStateOf(false) }
    val allFonts = remember(fontList) { FontRegistry.builtIn + fontList.filter { it.imported } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Warna & huruf tulisan") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                var group = ""
                for ((g, key, label) in TEXT_COLOR_ROWS) {
                    if (g != group) {
                        group = g
                        Text(g, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                    }
                    val cur = colors[key] ?: 0
                    val fontKey = id.hananote.data.Repository.fontKeyFor(key)
                    val curFont = fonts[fontKey].orEmpty()
                    val fontName = if (curFont.isEmpty()) "Huruf bawaan" else allFonts.firstOrNull { it.id == curFont }?.name ?: "Huruf lain"
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClickLabel = "Atur $label") { open = if (open == key) null else key; free = false }
                            .semantics { contentDescription = "Atur $label" }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, fontFamily = fontFamilyOf(curFont), modifier = Modifier.weight(1f))
                        Text(fontName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(10.dp))
                        if (cur == 0) {
                            Box(Modifier.size(26.dp).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape), contentAlignment = Alignment.Center) {
                                Text("A", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Box(Modifier.size(26.dp).clip(CircleShape).background(Color(cur)).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                        }
                    }
                    if (open == key) {
                        Text("Warna", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(start = 8.dp, top = 4.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for ((argb, name) in TEXT_SWATCHES) {
                                val on = !free && cur == argb
                                Box(
                                    Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(if (argb == 0) MaterialTheme.colorScheme.surfaceVariant else Color(argb))
                                        .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                                        .clickable { free = false; onChange(key, argb) }
                                        .semantics { contentDescription = "Warna $name" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (argb == 0) Text("A", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                                    .border(if (free) 3.dp else 1.dp, if (free) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable { free = !free }
                                    .semantics { contentDescription = "Warna bebas" },
                            )
                        }
                        if (free) {
                            AccentPalette(
                                color = if (cur == 0) 0xFF6E3A5E.toInt() else cur,
                                onChange = { c -> onChange(key, c or 0xFF000000.toInt()) },
                                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                            )
                        }
                        Text("Huruf", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(start = 8.dp, top = 4.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FontChip("Bawaan", null, curFont.isEmpty()) { onFont(fontKey, "") }
                            for (fe in allFonts) {
                                FontChip(fe.name, fontFamilyOf(fe.id), curFont == fe.id) { onFont(fontKey, fe.id) }
                            }
                            FontChip("+ Tambah font", null, false) { onAddFont(fontKey) }
                        }
                    }
                }
                Text(
                    "Bawaan mengikuti tema (gelap di mode terang, terang di mode gelap). Font tambahan berupa berkas .ttf atau .otf. Semua pilihan ikut tersinkron ke perangkat lain.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Selesai") } },
        dismissButton = { TextButton(onClick = onReset) { Text("Semua bawaan") } },
    )
}

@Composable
private fun FontChip(label: String, family: androidx.compose.ui.text.font.FontFamily?, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) cs.primaryContainer else cs.surfaceVariant.copy(alpha = 0.6f))
            .border(if (selected) 2.dp else 0.dp, if (selected) cs.primary else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Huruf $label" }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, fontFamily = family, style = MaterialTheme.typography.bodyMedium, color = if (selected) cs.onPrimaryContainer else cs.onSurface, maxLines = 1)
    }
}

/**
 * Status bar di atas kepala bergambar: selama kepala masih terlihat, ikon status bar putih di atas fotonya; setelah
 * digulir lewat, status bar diberi alas warna latar dan ikonnya kembali seperti biasa.
 */
@Composable
internal fun HeaderStatusBar(grid: androidx.compose.foundation.lazy.grid.LazyGridState) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val top = WindowInsets.statusBars.getTop(density)
    // Kepala dianggap masih terlihat selama bagian fotonya yang tidak memudar masih di bawah status bar.
    val headerVisible by remember(grid, top) {
        androidx.compose.runtime.derivedStateOf {
            val info = grid.layoutInfo
            val f = info.visibleItemsInfo.firstOrNull()
            info.totalItemsCount == 0 || (f != null && f.key == "kepala" && f.offset.y + f.size.height * 0.55f > top)
        }
    }
    val view = androidx.compose.ui.platform.LocalView.current
    val bg = MaterialTheme.colorScheme.background
    val darkTheme = bg.luminance() < 0.5f
    DisposableEffect(headerVisible, darkTheme) {
        var ctx: android.content.Context? = view.context
        while (ctx is android.content.ContextWrapper && ctx !is android.app.Activity) ctx = ctx.baseContext
        val window = (ctx as? android.app.Activity)?.window
        val c = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val before = c?.isAppearanceLightStatusBars
        c?.isAppearanceLightStatusBars = !headerVisible && !darkTheme
        onDispose { if (c != null && before != null) c.isAppearanceLightStatusBars = before }
    }
    if (!headerVisible) {
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(bg.copy(alpha = 0.96f)),
        )
    }
}


/**
 * Warna dan huruf tulisan pilihan pengguna di beranda dan daftar catatan (tidak ada = bawaan tema). Kunci
 * selalu kunci warna (mis. "warna_nama_buku"); hurufnya dicari lewat [id.hananote.data.Repository.fontKeyFor].
 */
internal class TextColors(private val m: Map<String, Int>, private val f: Map<String, String> = emptyMap()) {
    fun has(key: String) = (m[key] ?: 0) != 0
    fun pick(key: String, default: Color): Color = m[key]?.takeIf { it != 0 }?.let { Color(it) } ?: default
    fun family(key: String): androidx.compose.ui.text.font.FontFamily? =
        f[id.hananote.data.Repository.fontKeyFor(key)]?.let { fontFamilyOf(it) }
}

private val familyCache = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.text.font.FontFamily>()

/** Keluarga huruf Compose dari id font WInote ("sys:…" atau "file:…"); null bila berkasnya belum ada. */
internal fun fontFamilyOf(fontId: String): androidx.compose.ui.text.font.FontFamily? {
    if (fontId.isEmpty()) return null
    familyCache[fontId]?.let { return it }
    if (fontId.startsWith("file:")) {
        val f = FontRegistry.dir?.let { java.io.File(it, fontId.removePrefix("file:")) }
        if (f == null || !f.exists()) return null
    }
    val fam = runCatching { androidx.compose.ui.text.font.FontFamily(FontRegistry.typeface(fontId)) }.getOrNull() ?: return null
    familyCache[fontId] = fam
    return fam
}

internal val LocalTextColors = androidx.compose.runtime.staticCompositionLocalOf { TextColors(emptyMap()) }

/** Pilihan warna siap pakai untuk tulisan (0 = bawaan). */
private val TEXT_SWATCHES = listOf(
    0 to "Bawaan",
    0xFFFFFFFF.toInt() to "Putih",
    0xFF1F2430.toInt() to "Hitam",
    0xFF6E3A5E.toInt() to "Anggur",
    0xFFFFF3C4.toInt() to "Krem",
    0xFFFFD54F.toInt() to "Kuning",
    0xFFFFB3C7.toInt() to "Merah muda",
    0xFF1B5E20.toInt() to "Hijau tua",
    0xFF0D3B66.toInt() to "Biru tua",
)

private val TEXT_COLOR_ROWS = listOf(
    Triple("Beranda", "sapaan_warna", "Sapaan (Selamat pagi…)"),
    Triple("Beranda", "warna_sapaan_bawah", "Kalimat di bawah sapaan"),
    Triple("Beranda", "warna_judul_bagian", "Judul Koleksi Buku"),
    Triple("Beranda", "warna_nama_buku", "Nama buku"),
    Triple("Beranda", "warna_info_buku", "Jumlah catatan di bawah nama buku"),
    Triple("Di dalam buku", "warna_judul_isi", "Judul buku"),
    Triple("Di dalam buku", "warna_ket_isi", "Keterangan buku"),
    Triple("Di dalam buku", "warna_judul_catatan", "Judul catatan"),
    Triple("Di dalam buku", "warna_info_catatan", "Tanggal dan jumlah halaman catatan"),
)

/** Atur warna setiap tulisan di beranda dan di daftar catatan; perubahan langsung terlihat dan ikut sinkron. */
@Composable
internal fun TextColorsDialog(colors: Map<String, Int>, onChange: (String, Int) -> Unit, onReset: () -> Unit, onDismiss: () -> Unit) {
    var open by remember { mutableStateOf<String?>(null) }
    var free by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Warna tulisan") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                var group = ""
                for ((g, key, label) in TEXT_COLOR_ROWS) {
                    if (g != group) {
                        group = g
                        Text(g, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                    }
                    val cur = colors[key] ?: 0
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClickLabel = "Pilih warna $label") { open = if (open == key) null else key; free = false }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        if (cur == 0) {
                            Text("Bawaan", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Box(Modifier.size(26.dp).clip(CircleShape).background(Color(cur)).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                        }
                    }
                    if (open == key) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()).padding(start = 8.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for ((argb, name) in TEXT_SWATCHES) {
                                val on = !free && cur == argb
                                Box(
                                    Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(if (argb == 0) MaterialTheme.colorScheme.surfaceVariant else Color(argb))
                                        .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                                        .clickable { free = false; onChange(key, argb) }
                                        .semantics { contentDescription = "Warna $name" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (argb == 0) Text("A", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                                    .border(if (free) 3.dp else 1.dp, if (free) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable { free = !free }
                                    .semantics { contentDescription = "Warna bebas" },
                            )
                        }
                        if (free) {
                            AccentPalette(
                                color = if (cur == 0) 0xFF6E3A5E.toInt() else cur,
                                onChange = { c -> onChange(key, c or 0xFF000000.toInt()) },
                                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                            )
                        }
                    }
                }
                Text(
                    "Bawaan mengikuti tema (gelap di mode terang, terang di mode gelap). Warna ikut tersinkron ke perangkat lain.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Selesai") } },
        dismissButton = { TextButton(onClick = onReset) { Text("Semua bawaan") } },
    )
}
