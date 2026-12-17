package id.hananote.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    content: @Composable ColumnScope.() -> Unit,
) {
    val g = LocalGlass.current
    if (!g.liquid) {
        androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest, modifier = modifier, offset = offset, content = content)
        return
    }
    val shape = RoundedCornerShape(22.dp)
    // Menu muncul di atas apa saja (foto, kertas, hutan), jadi kacanya lebih rapat supaya tulisannya selalu terbaca.
    // Kerapatannya ikut slider "Transparansi bilah dan wadah" (0% = padat), warnanya ikut "Warna kaca"
    // (Bening = putih susu, warna lain = kaca berwarna dengan tulisan putih).
    val tint = glassTint()
    val solid = g.solidOf(g.seeBar)
    val thin = g.thinOf(g.seeBar)
    val a = if (g.reduce) 0.97f else ((if (g.dark) 0.84f else 0.80f) + 0.17f * solid).coerceAtMost(1f) * (0.55f + 0.45f * thin)
    val fill = when {
        tint != Color.Unspecified -> lerp(tint, Color.Black, 0.1f).copy(alpha = a.coerceAtLeast(0.72f))
        g.dark -> Color(0xFF16261B).copy(alpha = a)
        else -> Color(0xFFF7FAF2).copy(alpha = a)
    }
    GlassInk(dark = g.dark || tint != Color.Unspecified) {
        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier.liquid(shape, fill = fill),
            offset = offset,
            shape = shape,
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
            content = content,
        )
    }
}
