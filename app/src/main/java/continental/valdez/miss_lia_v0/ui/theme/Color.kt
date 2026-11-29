package continental.valdez.miss_lia_v0.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Sampled from design/DESIGN.md and design/screens/*.png.
val BackgroundTop = Color(0xFFFEFBEA)
val BackgroundMiddle = Color(0xFFFEF3C8)
val BackgroundBottom = Color(0xFFFDE68B)

val HappyEndingTop = Color(0xFFFDE799)
val HappyEndingBottom = Color(0xFFFFE294)

val PlayGreen = Color(0xFF36D16F)
val DicePurple = Color(0xFF8249F1)
val CrownYellow = Color(0xFFF8BA25)
val StarBadgeOrange = Color(0xFFEA580C)
val SelectionBlue = Color(0xFF0284C7)
val FinishCheckGreen = Color(0xFF34D399)
val ContinueArrowBlue = Color(0xFF3B82F6)
val CardWhite = Color(0xFFFFFFFF)
val InkBrown = Color(0xFF935D3F)

// Parental settings: deeper warm browns for WCAG AA contrast on white cards
// (#5A3A28 is about 10.2:1, #7A4A31 about 7.4:1 and #6E625A about 4.6:1).
val ParentalInk = Color(0xFF5A3A28)
val ParentalInkSoft = Color(0xFF7A4A31)
val ParentalLockedInk = Color(0xFF6E625A)

/** Darker sky blue for small text: about 5.9:1 on white. */
val ParentalAccentInk = Color(0xFF0369A1)

// Storyteller.
val ProgressDotActive = Color(0xFFF59E0B)
val WavePink = Color(0xFFF9A8D4)
val WaveLilac = Color(0xFFA5B4FC)
val WaveBlue = Color(0xFF60A5FA)

/** HU-08: «Seguir escuchando» of the exit modal (#16A34A). */
val ResumeGreen = Color(0xFF16A34A)

// Rest time (HU-12): soft sky over the warm cream of the app.
val RestSkyTop = Color(0xFFDBEAFE)
val RestSkyBottom = Color(0xFFFEFBEA)

val RestSkyBrush = Brush.verticalGradient(
    listOf(RestSkyTop, RestSkyBottom),
)

// Ending gradients.
val HappyEndingStart = Color(0xFFFDE799)
val HappyEndingEnd = Color(0xFFFFE294)
val AdventureEndingStart = Color(0xFFC7D2FE)
val AdventureEndingEnd = Color(0xFFE9E3FF)
val SurpriseEndingStart = Color(0xFFFFD2C2)
val SurpriseEndingEnd = Color(0xFFFFE3D6)

/** Vertical background of the creator screen. */
val CreatorBackgroundBrush = Brush.verticalGradient(
    listOf(BackgroundTop, BackgroundMiddle, BackgroundBottom),
)

/** Vertical background of the storyteller screen for the happy ending. */
val HappyEndingBrush = Brush.verticalGradient(
    listOf(HappyEndingTop, HappyEndingBottom),
)
