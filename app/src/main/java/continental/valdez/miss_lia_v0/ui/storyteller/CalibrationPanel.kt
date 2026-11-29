package continental.valdez.miss_lia_v0.ui.storyteller

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import continental.valdez.miss_lia_v0.R
import continental.valdez.miss_lia_v0.data.canon.CanonCharacter
import continental.valdez.miss_lia_v0.data.canon.CharacterCalibration
import continental.valdez.miss_lia_v0.ui.theme.CardWhite
import continental.valdez.miss_lia_v0.ui.theme.InkBrown
import continental.valdez.miss_lia_v0.ui.theme.PlayGreen
import continental.valdez.miss_lia_v0.ui.theme.SelectionBlue
import java.util.Locale

/**
 * Debug-only calibration of the composed illustration.
 *
 * The preview is passed as a lambda so the panel always draws the live
 * [continental.valdez.miss_lia_v0.ui.components.ComposedScene] with the values
 * of the sliders. «Guardar canon.json» writes a full replacement file to the
 * app's external storage, which the developer can copy over the asset.
 */
@Composable
fun CalibrationPanel(
    characters: List<CanonCharacter>,
    values: Map<String, CharacterCalibration>,
    savedPath: String?,
    saveFailed: Boolean,
    copied: Boolean,
    onScaleChange: (String, Float) -> Unit,
    onDyChange: (String, Float) -> Unit,
    onSave: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
    preview: @Composable (Modifier) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Card(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp)
                        .padding(top = 18.dp),
                ) {
                    Text(
                        text = stringResource(R.string.storyteller_calibration_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = InkBrown,
                    )
                    Text(
                        text = stringResource(R.string.storyteller_calibration_debug),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkBrown.copy(alpha = 0.7f),
                    )

                    Spacer(Modifier.height(10.dp))
                    preview(
                        Modifier
                            .fillMaxWidth(0.45f)
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(20.dp)),
                    )

                    characters.forEach { character ->
                        val value = values[character.id]
                            ?: CharacterCalibration(character.scale, character.dy)

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = character.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = InkBrown,
                        )
                        CalibrationSlider(
                            label = stringResource(R.string.storyteller_calibration_scale),
                            value = value.scale,
                            range = 0.4f..1.6f,
                            onChange = { onScaleChange(character.id, it) },
                        )
                        CalibrationSlider(
                            label = stringResource(R.string.storyteller_calibration_dy),
                            value = value.dy,
                            range = -0.25f..0.25f,
                            onChange = { onDyChange(character.id, it) },
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    if (savedPath != null) {
                        Text(
                            text = stringResource(R.string.storyteller_calibration_saved, savedPath),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkBrown,
                        )
                    }
                    if (saveFailed) {
                        Text(
                            text = stringResource(R.string.storyteller_calibration_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (copied) {
                        Text(
                            text = stringResource(R.string.storyteller_calibration_copied),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkBrown,
                        )
                    }
                }

                Column(modifier = Modifier.padding(18.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSave,
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PlayGreen,
                                contentColor = CardWhite,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.storyteller_calibration_save),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        OutlinedButton(
                            onClick = onCopy,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.heightIn(min = 56.dp),
                        ) {
                            Text(text = stringResource(R.string.storyteller_calibration_copy))
                        }
                    }

                    Text(
                        text = stringResource(R.string.storyteller_calibration_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkBrown.copy(alpha = 0.7f),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = stringResource(R.string.storyteller_calibration_close),
                                color = SelectionBlue,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalibrationSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = InkBrown,
        )
        Text(
            text = formatValue(value),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = InkBrown,
        )
    }
    Slider(
        value = value,
        onValueChange = onChange,
        valueRange = range,
        colors = SliderDefaults.colors(
            thumbColor = SelectionBlue,
            activeTrackColor = SelectionBlue,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun formatValue(value: Float): String =
    String.format(Locale.US, "%.3f", value)
