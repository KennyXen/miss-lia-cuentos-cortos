package continental.valdez.miss_lia_v0.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = SelectionBlue,
    onPrimary = CardWhite,
    primaryContainer = SelectionBlue,
    onPrimaryContainer = CardWhite,
    secondary = DicePurple,
    onSecondary = CardWhite,
    tertiary = CrownYellow,
    onTertiary = InkBrown,
    background = BackgroundTop,
    onBackground = InkBrown,
    surface = CardWhite,
    onSurface = InkBrown,
    surfaceVariant = BackgroundMiddle,
    onSurfaceVariant = InkBrown,
    outline = InkBrown,
    // The palette has no red: the star-badge orange is the warning accent.
    error = StarBadgeOrange,
    onError = CardWhite,
    errorContainer = SurpriseEndingStart,
    onErrorContainer = InkBrown,
)

@Composable
fun MissLiaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
