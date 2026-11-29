package continental.valdez.miss_lia_v0.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Round icon button that uses the icon exactly as designed.
 *
 * Some icons of design/icons (gear, back, dice, play) already include their own
 * white circle and were exported with a checkerboard in the corners. The button
 * clips them to a circle and scales them slightly so the baked circle fills the
 * button, which hides those corners without editing the artwork.
 */
@Composable
fun RoundIconButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = description,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .scale(OVERSHOOT),
        )
    }
}

/**
 * Same artwork trick as [RoundIconButton], for an icon placed inside another
 * control (for example the gear of the parental gate).
 */
@Composable
fun CircularIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .scale(OVERSHOOT),
        )
    }
}

/**
 * Square icon with rounded corners, for the endings (sun, rocket, gift).
 *
 * Those files were exported as a white rounded tile with a thin grey border
 * and a baked checkerboard in the corners. Clipping to the tile shape hides the
 * corners and the slight overscale crops the border, so only the artwork shows.
 */
@Composable
fun SquareIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * SQUARE_CORNER_RATIO)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .scale(SQUARE_OVERSHOOT),
        )
    }
}

/** Small round badge (crown, star, check) without its exported corner noise. */
@Composable
fun BadgeIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .scale(BADGE_OVERSHOOT),
        )
    }
}

private const val OVERSHOOT = 1.22f
private const val BADGE_OVERSHOOT = 1.18f
private const val SQUARE_OVERSHOOT = 1.08f
private const val SQUARE_CORNER_RATIO = 0.22f
