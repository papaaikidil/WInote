package id.hananote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import id.hananote.ui.theme.GlassInk
import id.hananote.ui.theme.LocalGlass
import id.hananote.ui.theme.liquid
import id.hananote.ui.theme.glassTint
import androidx.compose.ui.graphics.lerp

/**
 * Menu tindakan aplikasi (pengganti DropdownMenu Material untuk seluruh layar WInote). Di Liquid Glass menu jadi
 * panel kaca bersudut bulat dengan buram, kilau, dan tepi bercahaya; isi dan urutan menunya tidak berubah.
 * Gaya lain: menu Material biasa.
 */
@Composable
internal fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    /** Menyembul halus dari titik ini (pojok tombolnya); null = gerak menu biasa. */
    popFrom: androidx.compose.ui.graphics.TransformOrigin? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val g = LocalGlass.current
    val pop = if (popFrom != null) rememberPop(expanded) else null
    val popMod = if (pop != null && popFrom != null) Modifier.popIn(pop, popFrom, from = 0.68f) else Modifier
    if (!g.liquid) {
        if (pop == null) {
            androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest, modifier = modifier, offset = offset, content = content)
        } else {
            // Panelnya digambar sendiri supaya ikut membesar bersama isinya.
            val shape = MaterialTheme.shapes.extraSmall
            androidx.compose.material3.DropdownMenu(
                expanded = expanded, onDismissRequest = onDismissRequest,
                modifier = modifier.then(popMod).background(MaterialTheme.colorScheme.surfaceContainer, shape),
                offset = offset, shape = shape, containerColor = Color.Transparent, tonalElevation = 0.dp, shadowElevation = 0.dp,
                content = content,
            )
        }
        return
    }
    // Saat ditutup langsung hilang: kalau masih memudar, ia menumpuk dengan jendela yang baru dibuka.
    if (!expanded) return
    val shape = RoundedCornerShape(22.dp)
    // Menu muncul di atas apa saja (foto, kertas, hutan), jadi kacanya lebih rapat supaya tulisannya selalu terbaca.
    // Kerapatannya ikut slider "Transparansi bilah dan wadah" (0% = padat), warnanya ikut "Warna kaca"
    // (Bening = putih susu, warna lain = kaca berwarna dengan tulisan putih).
    val tint = glassTint()
    val fill = when {
        tint != Color.Unspecified -> lerp(tint, Color.Black, 0.1f).copy(alpha = panelAlpha(g).coerceAtLeast(0.72f))
        else -> glassPanelFill()
    }
    // Menu punya warna panel sendiri: warna tulisan bilah pilihan pengguna tidak dipakai di sini.
    androidx.compose.runtime.CompositionLocalProvider(id.hananote.ui.theme.LocalBarInk provides id.hananote.ui.theme.BarInk()) {
    GlassInk(dark = g.dark || tint != Color.Unspecified) {
        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            // Tanpa lensa: menu ada di jendela sendiri; potongan latar digambar langsung supaya tidak tembus ke isi di belakangnya.
            modifier = modifier.then(popMod).liquid(shape, fill = fill, lens = false),
            offset = offset,
            shape = shape,
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            // Tanpa bayangan bawaan: ia digambar di kotak luar yang gerakannya beda, sehingga muncul lebih dulu (dobel).
            shadowElevation = 0.dp,
            content = content,
        )
    }
    }
}

/** Kerapatan panel kaca (menu, jendela) dari slider Transparansi kaca: 0% hampir padat, 70% bawaan, 100% tipis. */
private fun panelAlpha(g: id.hananote.ui.theme.Glass): Float {
    if (g.reduce) return 0.97f
    val s = g.seeFor(false)
    return ((if (g.dark) 0.84f else 0.80f) + 0.17f * g.solidOf(s)).coerceAtMost(1f) * (0.55f + 0.45f * g.thinOf(s))
}

/**
 * Isi panel kaca yang berisi banyak tulisan (jendela): kaca susu yang diberi sedikit Warna kaca (Bening = putih susu),
 * jadi tulisan dan isian di dalamnya tetap berwarna gelap dan terbaca; di tema gelap kaca gelap yang diberi sedikit warna.
 */
@Composable
internal fun glassPanelFill(): Color {
    val g = LocalGlass.current
    val tint = glassTint()
    val base = if (g.dark) Color(0xFF16261B) else Color(0xFFF7FAF2)
    val c = if (tint == Color.Unspecified) base else lerp(tint, base, if (g.dark) 0.74f else 0.84f)
    return c.copy(alpha = panelAlpha(g))
}

/**
 * Jendela tindakan (AlertDialog) dengan gaya kaca: di Liquid Glass panelnya kaca yang kerapatannya ikut slider
 * Transparansi kaca dan warnanya diberi sedikit Warna kaca. Gaya lain tetap jendela Material biasa.
 */
@Composable
internal fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    properties: androidx.compose.ui.window.DialogProperties = androidx.compose.ui.window.DialogProperties(),
    /** Jendela menyembul halus saat muncul (jendela tambah catatan/buku). */
    pop: Boolean = false,
) {
    val g = LocalGlass.current
    if (!g.liquid) {
        val popMod = if (pop) Modifier.popIn(rememberPop(), androidx.compose.ui.graphics.TransformOrigin.Center, from = 0.84f) else Modifier
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismissRequest, confirmButton = confirmButton, modifier = popMod.then(modifier),
            dismissButton = dismissButton, icon = icon, title = title, text = text, properties = properties,
        )
        return
    }
    val shape = RoundedCornerShape(28.dp)
    val fill = glassPanelFill()
    // Kaca: jendela langsung pekat dan hanya membesar sedikit. Kalau memudar masuk, kacanya terlihat samar dulu
    // seperti bayangan, baru panelnya (terasa dobel).
    val grow = rememberPop()
    val popMod = Modifier.graphicsLayer {
        val from = if (pop) 0.84f else 0.92f
        scaleX = from + (1f - from) * grow.value
        scaleY = scaleX
    }
    androidx.compose.runtime.CompositionLocalProvider(id.hananote.ui.theme.LocalBarInk provides id.hananote.ui.theme.BarInk()) {
    GlassInk(dark = g.dark) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = {
                // Gerak bawaan jendela Android dimatikan supaya panel dan gelap latarnya muncul serentak.
                val view = androidx.compose.ui.platform.LocalView.current
                androidx.compose.runtime.SideEffect {
                    (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.setWindowAnimations(0)
                }
                confirmButton()
            },
            modifier = popMod.then(modifier).liquid(shape, fill = fill, lens = false),
            dismissButton = dismissButton,
            icon = icon,
            title = title,
            text = text,
            shape = shape,
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            properties = properties,
        )
    }
    }
}
