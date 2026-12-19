package io.github.guscoria.metanoiaatril.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import io.github.guscoria.metanoiaatril.R

/** Letra de los títulos (docs/08). Fuente variable incluida en la app; licencia OFL en assets/licenses. */
val Newsreader = FontFamily(
    Font(
        R.font.newsreader,
        FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500), FontVariation.Setting("opsz", 24f)),
    ),
)

// titleSmall se queda con la del sistema: Material la usa en las pestañas y los ajustes en sus etiquetas.
internal val AtrilTypography = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontFamily = Newsreader, fontWeight = FontWeight.Medium),
        headlineSmall = headlineSmall.copy(fontFamily = Newsreader, fontWeight = FontWeight.Medium),
        titleLarge = titleLarge.copy(fontFamily = Newsreader, fontWeight = FontWeight.Medium),
        titleMedium = titleMedium.copy(fontFamily = Newsreader, fontWeight = FontWeight.Medium),
    )
}
