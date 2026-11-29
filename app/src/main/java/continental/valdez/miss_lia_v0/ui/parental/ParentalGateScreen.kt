package continental.valdez.miss_lia_v0.ui.parental

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import continental.valdez.miss_lia_v0.R
import continental.valdez.miss_lia_v0.ui.theme.CardWhite
import continental.valdez.miss_lia_v0.ui.theme.CreatorBackgroundBrush
import continental.valdez.miss_lia_v0.ui.theme.ParentalInk
import continental.valdez.miss_lia_v0.ui.theme.ParentalInkSoft
import continental.valdez.miss_lia_v0.ui.theme.SelectionBlue

/**
 * HU-11: «Pausa para Familias».
 *
 * A gate for adults in front of every parental setting. The lock only opens
 * after a three-second hold; lifting the finger early empties the ring and the
 * count starts again. The child never has to read: the only way forward is the
 * long press, and the bottom link returns to the stories immediately.
 */
@Composable
fun ParentalGateScreen(
    onUnlocked: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val hold = remember { ParentalGateHold() }
    var progress by remember { mutableFloatStateOf(0f) }
    var pressing by remember { mutableStateOf(false) }
    var unlocked by remember { mutableStateOf(false) }

    // One coroutine per press: it advances the ring with the frame clock and
    // navigates only when the hold reaches three seconds.
    LaunchedEffect(pressing) {
        if (!pressing) {
            hold.release()
            progress = 0f
            return@LaunchedEffect
        }

        hold.press()
        progress = 0f
        var lastFrame = withFrameNanos { it }
        while (!hold.isComplete) {
            val frame = withFrameNanos { it }
            hold.advance((frame - lastFrame) / NANOS_PER_MILLI)
            lastFrame = frame
            progress = hold.progress
        }

        if (!unlocked) {
            unlocked = true
            progress = 1f
            onUnlocked()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CreatorBackgroundBrush),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))

            Text(
                text = stringResource(R.string.parental_gate_adults),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.sp,
                color = ParentalInkSoft,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.parental_gate_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = ParentalInk,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.parental_gate_hint),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = ParentalInkSoft,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(36.dp))

            HoldToUnlockButton(
                progress = progress,
                onPressChange = { pressing = it },
            )

            Spacer(Modifier.weight(1f))

            TextButton(onClick = onBack) {
                Text(
                    text = stringResource(R.string.parental_gate_back),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = ParentalInkSoft,
                )
            }
        }
    }
}

/** Circular card with the blue lock artwork and the progress ring. */
@Composable
private fun HoldToUnlockButton(
    progress: Float,
    onPressChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.parental_gate_hold)

    Box(
        modifier = modifier
            .size(GATE_BUTTON_SIZE)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressChange(true)
                    waitForUpOrCancellation()
                    onPressChange(false)
                }
            }
            .semantics {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = RING_STROKE.toPx()
            val inset = stroke / 2f
            val ringSize = Size(size.width - stroke, size.height - stroke)
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = CardWhite.copy(alpha = 0.85f),
                radius = size.minDimension / 2f - inset,
                style = Stroke(width = stroke),
            )
            drawArc(
                color = SelectionBlue,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = ringSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            // Center dot keeps the ring visually attached to the card.
            drawCircle(color = CardWhite, radius = size.minDimension / 2f - stroke * 2f)
            drawCircle(color = SelectionBlue.copy(alpha = 0.12f), radius = size.minDimension / 2f - stroke * 2f)
        }

        Box(
            modifier = Modifier
                .size(GATE_CARD_SIZE)
                .shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .background(CardWhite, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lock_rounded),
                contentDescription = null,
                tint = SelectionBlue,
                modifier = Modifier.size(GATE_ICON_SIZE),
            )
        }
    }
}

private val GATE_BUTTON_SIZE = 200.dp
private val GATE_CARD_SIZE = 148.dp
private val GATE_ICON_SIZE = 84.dp
private val RING_STROKE = 12.dp
private const val NANOS_PER_MILLI = 1_000_000L
