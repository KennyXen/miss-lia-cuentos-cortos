package continental.valdez.miss_lia_v0.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import continental.valdez.miss_lia_v0.data.canon.CanonCharacter
import continental.valdez.miss_lia_v0.data.canon.CanonScene
import continental.valdez.miss_lia_v0.data.canon.CharacterCalibration
import continental.valdez.miss_lia_v0.data.library.LibraryImageSource
import continental.valdez.miss_lia_v0.ui.theme.BackgroundMiddle
import continental.valdez.miss_lia_v0.ui.theme.InkBrown
import kotlin.math.roundToInt

/** One character of the composed square, already linked to its image. */
data class ComposedCharacter(
    val character: CanonCharacter,
    val image: LibraryImageSource?,
)

/**
 * Square illustration of DESIGN.md («Composición»):
 * scene as background, contact shadows, the main character on the left and the
 * companion mirrored on the right so they look at each other.
 *
 * All positions are fractions of the shortest side, so the composition keeps
 * its proportions on any screen. [calibration] temporarily overrides the scale
 * and `dy` of `canon.json` while the debug panel is open.
 */
@Composable
fun ComposedScene(
    scene: CanonScene?,
    sceneImage: LibraryImageSource?,
    main: ComposedCharacter?,
    companion: ComposedCharacter?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    calibration: Map<String, CharacterCalibration> = emptyMap(),
) {
    val sceneBitmap = sceneImage?.let { rememberLibraryBitmap(it, SCENE_MAX_EDGE) }
    val mainBitmap = main?.image?.let { rememberLibraryBitmap(it) }
    val companionBitmap = companion?.image?.let { rememberLibraryBitmap(it) }

    Box(modifier = modifier.semantics { this.contentDescription = contentDescription }) {
        if (sceneBitmap != null) {
            Image(
                bitmap = sceneBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MissingScene(scene)
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvas = size.minDimension
            val placements = buildList {
                main?.let { character ->
                    mainBitmap?.let { add(Placement(character.character, it, MAIN_CENTER_X, mirrored = false)) }
                }
                companion?.let { character ->
                    companionBitmap?.let { add(Placement(character.character, it, COMPANION_CENTER_X, mirrored = true)) }
                }
            }
            val measured = placements.map { it to it.metrics(canvas, calibration) }

            // Order of DESIGN.md: scene (already painted), shadows, main, companion.
            measured.forEach { (placement, metrics) -> drawContactShadow(placement, metrics, canvas) }
            measured.forEach { (placement, metrics) -> drawComposedCharacter(placement, metrics) }
        }
    }
}

@Composable
private fun MissingScene(scene: CanonScene?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundMiddle),
        contentAlignment = Alignment.Center,
    ) {
        if (scene != null) {
            Text(
                text = scene.name,
                style = MaterialTheme.typography.titleLarge,
                color = InkBrown.copy(alpha = 0.35f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
        }
    }
}

private class Placement(
    val character: CanonCharacter,
    val bitmap: ImageBitmap,
    val centerXFraction: Float,
    val mirrored: Boolean,
)

private data class Metrics(
    val centerX: Float,
    val feetY: Float,
    val width: Float,
    val height: Float,
)

private fun Placement.metrics(
    canvas: Float,
    calibration: Map<String, CharacterCalibration>,
): Metrics {
    val calibrationValues = calibration[character.id]
    val scale = calibrationValues?.scale ?: character.scale
    val dy = calibrationValues?.dy ?: character.dy
    val height = canvas * CHARACTER_HEIGHT_FRACTION * scale
    val aspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
    return Metrics(
        centerX = canvas * centerXFraction,
        feetY = canvas * GROUND_FRACTION + canvas * dy,
        width = height * aspect,
        height = height,
    )
}

private fun DrawScope.drawContactShadow(placement: Placement, metrics: Metrics, canvas: Float) {
    val shadowWidth = metrics.width * SHADOW_WIDTH_FRACTION
    val shadowHeight = canvas * SHADOW_HEIGHT_FRACTION
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(CONTACT_SHADOW.copy(alpha = SHADOW_ALPHA), Color.Transparent),
            center = Offset(metrics.centerX, metrics.feetY),
            radius = shadowWidth / 2f,
        ),
        topLeft = Offset(metrics.centerX - shadowWidth / 2f, metrics.feetY - shadowHeight / 2f),
        size = Size(shadowWidth, shadowHeight),
    )
}

private fun DrawScope.drawComposedCharacter(placement: Placement, metrics: Metrics) {
    withTransform({
        // The companion answers to the main character: same drawing, mirrored.
        if (placement.mirrored) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(metrics.centerX, 0f))
        }
    }) {
        drawImage(
            image = placement.bitmap,
            dstOffset = IntOffset(
                (metrics.centerX - metrics.width / 2f).roundToInt(),
                (metrics.feetY - metrics.height).roundToInt(),
            ),
            dstSize = IntSize(metrics.width.roundToInt(), metrics.height.roundToInt()),
            filterQuality = FilterQuality.Medium,
        )
    }
}

/** DESIGN.md: height = 40 % of the canvas x scale of canon.json. */
private const val CHARACTER_HEIGHT_FRACTION = 0.40f

/** DESIGN.md: feet on y = 88 %. */
private const val GROUND_FRACTION = 0.88f

/** DESIGN.md: main character on the left, companion on the right. */
private const val MAIN_CENTER_X = 0.28f
private const val COMPANION_CENTER_X = 0.72f

/** DESIGN.md: soft dark brown ellipse, 35 % alpha, 66 % of the character width. */
private const val SHADOW_WIDTH_FRACTION = 0.66f
private const val SHADOW_ALPHA = 0.35f
private const val SHADOW_HEIGHT_FRACTION = 0.035f
private val CONTACT_SHADOW = Color(0xFF4A2C1D)

/** Backgrounds are shown big, so they are decoded at a higher edge. */
private const val SCENE_MAX_EDGE = 1024
