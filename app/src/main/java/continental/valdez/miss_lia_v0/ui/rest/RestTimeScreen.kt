package continental.valdez.miss_lia_v0.ui.rest

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import continental.valdez.miss_lia_v0.R
import continental.valdez.miss_lia_v0.ui.components.RoundIconButton
import continental.valdez.miss_lia_v0.ui.theme.InkBrown
import continental.valdez.miss_lia_v0.ui.theme.RestSkyBrush

/**
 * HU-12: the daily limit is over, so it is time to rest.
 *
 * Sky and cream, Miss Lia and a warm goodnight. The discreet gear in the
 * bottom-right corner opens the parental gate, in case an adult wants to raise
 * the limit. The system Back returns to the creator, where «Jugar» shows this
 * screen again instead of starting another story.
 */
@Composable
fun RestTimeScreen(
    onOpenParentalGate: () -> Unit,
    onBackToCreator: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBackToCreator)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(RestSkyBrush),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))

            Image(
                painter = painterResource(R.drawable.logo_miss),
                contentDescription = null,
                modifier = Modifier.size(132.dp),
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.rest_title),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = InkBrown,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.rest_message),
                style = MaterialTheme.typography.titleMedium,
                color = InkBrown.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.weight(1f))
        }

        RoundIconButton(
            icon = R.drawable.ic_gear,
            description = stringResource(R.string.rest_open_parental),
            onClick = onOpenParentalGate,
            size = 52.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .alpha(0.62f),
        )
    }
}
