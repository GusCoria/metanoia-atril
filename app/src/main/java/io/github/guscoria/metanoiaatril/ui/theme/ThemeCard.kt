package io.github.guscoria.metanoiaatril.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.settings.ReaderTheme
import io.github.guscoria.metanoiaatril.ui.reader.palette

/** Muestra de un tema con su fondo, su letra y su acento, para verlos antes de elegirlo. */
@Composable
fun ThemeCard(theme: ReaderTheme, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = theme.palette
    val shape = RoundedCornerShape(12.dp)
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.clip(shape).selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        shape = shape,
        color = colors.surfaceContainer,
        border = if (selected) BorderStroke(3.dp, colors.primary) else BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().background(Color(palette.background)).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Solo es una muestra de la letra: el lector de pantalla ya dice el nombre del tema.
                Text("Aa", Modifier.clearAndSetSemantics {}, color = Color(palette.text), style = MaterialTheme.typography.titleLarge)
                Box(Modifier.size(20.dp).background(theme.accent, CircleShape))
            }
            Text(
                stringResource(theme.label),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

private val ReaderTheme.label: Int
    get() = when (this) {
        ReaderTheme.INK -> R.string.theme_ink
        ReaderTheme.INK_NIGHT -> R.string.theme_ink_night
        ReaderTheme.WAX -> R.string.theme_wax
        ReaderTheme.WAX_NIGHT -> R.string.theme_wax_night
        ReaderTheme.WALNUT -> R.string.theme_walnut
        ReaderTheme.WALNUT_NIGHT -> R.string.theme_walnut_night
        ReaderTheme.LIGHT -> R.string.theme_light
        ReaderTheme.DARK -> R.string.theme_dark
        ReaderTheme.SEPIA -> R.string.theme_sepia
        ReaderTheme.BLACK -> R.string.theme_black
        ReaderTheme.CREAM -> R.string.theme_cream
        ReaderTheme.SLATE -> R.string.theme_slate
        ReaderTheme.GREEN -> R.string.theme_green
        ReaderTheme.AMBER -> R.string.theme_amber
    }
