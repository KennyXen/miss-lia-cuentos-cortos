package continental.valdez.miss_lia_v0.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import continental.valdez.miss_lia_v0.R

/**
 * Nunito (OFL), bundled as four real static weights so Android never has to
 * synthesise a thin or fake-bold face.
 */
val NunitoFontFamily = FontFamily(
    Font(R.font.nunito_regular, weight = FontWeight.Normal),
    Font(R.font.nunito_medium, weight = FontWeight.Medium),
    Font(R.font.nunito_semibold, weight = FontWeight.SemiBold),
    Font(R.font.nunito_bold, weight = FontWeight.Bold),
)

private val base = Typography()

/** Material 3 sizes, Nunito typeface. */
val AppTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = NunitoFontFamily),
    displayMedium = base.displayMedium.copy(fontFamily = NunitoFontFamily),
    displaySmall = base.displaySmall.copy(fontFamily = NunitoFontFamily),
    headlineLarge = base.headlineLarge.copy(fontFamily = NunitoFontFamily),
    headlineMedium = base.headlineMedium.copy(fontFamily = NunitoFontFamily),
    headlineSmall = base.headlineSmall.copy(fontFamily = NunitoFontFamily),
    titleLarge = base.titleLarge.copy(fontFamily = NunitoFontFamily),
    titleMedium = base.titleMedium.copy(fontFamily = NunitoFontFamily),
    titleSmall = base.titleSmall.copy(fontFamily = NunitoFontFamily),
    bodyLarge = base.bodyLarge.copy(fontFamily = NunitoFontFamily),
    bodyMedium = base.bodyMedium.copy(fontFamily = NunitoFontFamily),
    bodySmall = base.bodySmall.copy(fontFamily = NunitoFontFamily),
    labelLarge = base.labelLarge.copy(fontFamily = NunitoFontFamily),
    labelMedium = base.labelMedium.copy(fontFamily = NunitoFontFamily),
    labelSmall = base.labelSmall.copy(fontFamily = NunitoFontFamily),
)
