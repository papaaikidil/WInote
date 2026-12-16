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
    GlassInk(dark = g.dark) {
        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier.liquid(
                shape,
                fill = if (g.dark) Color(0xFF16261B).copy(alpha = if (g.reduce) 0.97f else 0.84f)
                    else Color(0xFFF7FAF2).copy(alpha = if (g.reduce) 0.97f else 0.80f),
            ),
            offset = offset,
            shape = shape,
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
            content = content,
        )
    }
}
