@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package id.hananote.ui

import androidx.compose.foundation.Canvas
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
                    if (showBrand) {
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
                        onLongClickLabel = "Ubah sapaan",
                        onLongClick = onEditGreeting,
                        onClick = {},
                    )
                    .semantics { contentDescription = "Sapaan, tahan lama untuk mengubah" },
            ) {
                Text(
                    greeting,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                if (subtitle.isNotBlank()) Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.92f),
                )
            }
            Spacer(Modifier.height(18.dp))
            bottom()
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** Ubah sapaan dan kalimat di bawahnya; kosongkan sapaan untuk sapaan otomatis menurut jam. */
@Composable
internal fun GreetingDialog(greeting: String, subtitle: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var g by remember { mutableStateOf(greeting) }
    var sub by remember { mutableStateOf(subtitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah sapaan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                Text(
                    "Biarkan sapaan kosong supaya otomatis: Selamat pagi, siang, sore, atau malam menurut jam.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(g.trim(), sub.trim()) }) { Text("Simpan") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onSave("", "") }) { Text("Bawaan") }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        },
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
        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(8.dp))
        Text("Koleksi Buku", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(
            "· $count buku",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
