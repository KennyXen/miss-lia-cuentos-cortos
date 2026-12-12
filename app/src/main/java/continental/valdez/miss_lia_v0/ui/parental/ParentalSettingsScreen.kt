package continental.valdez.miss_lia_v0.ui.parental

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import continental.valdez.miss_lia_v0.BuildConfig
import continental.valdez.miss_lia_v0.MissLiaApplication
import continental.valdez.miss_lia_v0.R
import continental.valdez.miss_lia_v0.data.settings.ParentalSettings
import continental.valdez.miss_lia_v0.data.story.ColabEndpointConfig
import continental.valdez.miss_lia_v0.data.tts.NarrationSpeed
import continental.valdez.miss_lia_v0.ui.components.BadgeIcon
import continental.valdez.miss_lia_v0.ui.components.RoundIconButton
import continental.valdez.miss_lia_v0.ui.theme.CardWhite
import continental.valdez.miss_lia_v0.ui.theme.CreatorBackgroundBrush
import continental.valdez.miss_lia_v0.ui.theme.InkBrown
import continental.valdez.miss_lia_v0.ui.theme.ParentalAccentInk
import continental.valdez.miss_lia_v0.ui.theme.ParentalInk
import continental.valdez.miss_lia_v0.ui.theme.ParentalInkSoft
import continental.valdez.miss_lia_v0.ui.theme.ParentalLockedInk
import continental.valdez.miss_lia_v0.ui.theme.SelectionBlue
import continental.valdez.miss_lia_v0.ui.theme.StarBadgeOrange
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * HU-12, HU-13 and HU-16: «Ajustes Para Padres».
 *
 * Everything writes to `AJUSTES` as soon as it changes, so the storyteller
 * picks the new limit and speed on its next read. The reset button is the only
 * destructive action and always asks for confirmation.
 */
@Composable
fun ParentalSettingsScreen(
    onBack: () -> Unit,
    onBackToStories: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val repository = remember(context) {
        (context.applicationContext as MissLiaApplication).settingsRepository
    }
    val settings by repository.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var showResetConfirmation by remember { mutableStateOf(false) }
    var historyCleared by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)
    LaunchedEffect(repository) { repository.refresh() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreatorBackgroundBrush)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(
                icon = R.drawable.ic_back,
                description = stringResource(R.string.parental_settings_back),
                onClick = onBack,
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.parental_settings_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = ParentalInk,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.parental_settings_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = ParentalInkSoft,
        )

        Spacer(Modifier.height(18.dp))
        EnglishLevelCard(settings = settings)

        Spacer(Modifier.height(14.dp))
        DailyLimitCard(
            settings = settings,
            onLimitChange = { minutes -> scope.launch { repository.setDailyLimit(minutes) } },
        )

        Spacer(Modifier.height(14.dp))
        NarrationSpeedCard(
            settings = settings,
            onSpeedChange = { speed -> scope.launch { repository.setNarrationRate(speed.multiplier) } },
        )

        Spacer(Modifier.height(14.dp))
        DataCard(
            historyCleared = historyCleared,
            onReset = { showResetConfirmation = true },
        )

        if (BuildConfig.IS_COLAB_FLAVOR) {
            Spacer(Modifier.height(14.dp))
            ColabEndpointCard()
        }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onBackToStories,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InkBrown,
                contentColor = CardWhite,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp),
        ) {
            Text(
                text = stringResource(R.string.parental_back_to_stories),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(20.dp))
    }

    if (showResetConfirmation) {
        ResetHistoryDialog(
            onConfirm = {
                showResetConfirmation = false
                scope.launch {
                    repository.clearHistory()
                    historyCleared = true
                }
            },
            onDismiss = { showResetConfirmation = false },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    content: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        shape = RoundedCornerShape(28.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SelectionBlue.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(icon),
                            contentDescription = null,
                            tint = SelectionBlue,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ParentalInk,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun EnglishLevelCard(settings: ParentalSettings, modifier: Modifier = Modifier) {
    SettingsCard(
        title = stringResource(R.string.parental_english_title),
        modifier = modifier,
        icon = R.drawable.ic_book_rounded,
    ) {
        EnglishLevelOption(
            label = stringResource(R.string.parental_english_level1),
            selected = settings.activeEnglishLevel == 1,
            locked = false,
            onClick = null,
        )
        Spacer(Modifier.height(8.dp))
        EnglishLevelOption(
            label = stringResource(R.string.parental_english_level2),
            selected = false,
            locked = true,
            onClick = null,
        )
        Spacer(Modifier.height(8.dp))
        EnglishLevelOption(
            label = stringResource(R.string.parental_english_level3),
            selected = false,
            locked = true,
            onClick = null,
        )
    }
}

@Composable
private fun EnglishLevelOption(
    label: String,
    selected: Boolean,
    locked: Boolean,
    onClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(
                if (selected) SelectionBlue.copy(alpha = 0.10f) else Color.Transparent,
            )
            .then(if (selected) Modifier.border(2.dp, SelectionBlue, shape) else Modifier)
            .clickable(enabled = onClick != null, onClick = { onClick?.invoke() })
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = when {
                selected -> FontWeight.SemiBold
                locked -> FontWeight.Normal
                else -> FontWeight.Medium
            },
            color = if (locked) ParentalLockedInk else ParentalInk,
            modifier = Modifier.weight(1f),
        )
        when {
            selected -> BadgeIcon(
                icon = R.drawable.ic_check_blue,
                contentDescription = stringResource(R.string.parental_english_active),
                size = 26.dp,
            )

            locked -> {
                Text(
                    text = stringResource(R.string.parental_english_soon),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = ParentalLockedInk,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(ParentalLockedInk.copy(alpha = 0.10f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(ParentalLockedInk.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_lock_rounded),
                        contentDescription = stringResource(R.string.parental_english_locked),
                        tint = ParentalLockedInk,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyLimitCard(
    settings: ParentalSettings,
    onLimitChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sliderValue by remember(settings.dailyLimitMin) {
        mutableFloatStateOf(settings.dailyLimitMin.toFloat())
    }
    val shownMinutes = sliderValue.roundToInt()

    SettingsCard(
        title = stringResource(R.string.parental_limit_title),
        modifier = modifier,
        icon = R.drawable.ic_timer_rounded,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.parental_limit_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = ParentalInkSoft,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(12.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SelectionBlue)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(R.string.parental_limit_minutes, shownMinutes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = CardWhite,
                )
            }
        }

        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            valueRange = ParentalSettings.MIN_DAILY_LIMIT_MIN.toFloat()..
                ParentalSettings.MAX_DAILY_LIMIT_MIN.toFloat(),
            steps = SLIDER_STEPS,
            onValueChangeFinished = { onLimitChange(sliderValue.roundToInt()) },
            colors = SliderDefaults.colors(
                thumbColor = SelectionBlue,
                activeTrackColor = SelectionBlue,
                inactiveTrackColor = InkBrown.copy(alpha = 0.20f),
                activeTickColor = CardWhite,
                inactiveTickColor = InkBrown.copy(alpha = 0.30f),
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(
                    R.string.parental_limit_minutes,
                    ParentalSettings.MIN_DAILY_LIMIT_MIN,
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = ParentalInkSoft,
            )
            Text(
                text = stringResource(
                    R.string.parental_limit_minutes,
                    ParentalSettings.MAX_DAILY_LIMIT_MIN,
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = ParentalInkSoft,
            )
        }
    }
}

@Composable
private fun NarrationSpeedCard(
    settings: ParentalSettings,
    onSpeedChange: (NarrationSpeed) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsCard(
        title = stringResource(R.string.parental_speed_title),
        modifier = modifier,
        icon = R.drawable.ic_sound_rounded,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NarrationSpeed.entries.forEach { speed ->
                val selected = abs(settings.narrationRate - speed.multiplier) < RATE_TOLERANCE
                SpeedOption(
                    label = stringResource(speed.labelRes()),
                    rate = rateLabel(speed.multiplier),
                    selected = selected,
                    onClick = { onSpeedChange(speed) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SpeedOption(
    label: String,
    rate: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(if (selected) SelectionBlue.copy(alpha = 0.10f) else Color.Transparent)
            .then(if (selected) Modifier.border(2.dp, SelectionBlue, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = ParentalInk,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.parental_speed_multiplier, rate),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) ParentalAccentInk else ParentalInkSoft,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
private fun DataCard(
    historyCleared: Boolean,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsCard(
        title = stringResource(R.string.parental_data_title),
        modifier = modifier,
        icon = R.drawable.ic_storage_rounded,
    ) {
        Text(
            text = stringResource(R.string.parental_reset_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = ParentalInkSoft,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onReset,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StarBadgeOrange.copy(alpha = 0.12f),
                contentColor = StarBadgeOrange,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(
                text = stringResource(R.string.parental_reset_history),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
        if (historyCleared) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.parental_reset_done),
                style = MaterialTheme.typography.labelLarge,
                color = ParentalAccentInk,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ColabEndpointCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var activeUrl by remember(context) {
        mutableStateOf(ColabEndpointConfig.currentUrl(context))
    }
    var draftUrl by remember(activeUrl) {
        mutableStateOf(activeUrl)
    }
    var savedFeedback by remember { mutableStateOf(false) }

    SettingsCard(
        title = stringResource(R.string.parental_colab_title),
        modifier = modifier,
        icon = R.drawable.ic_storage_rounded,
    ) {
        Text(
            text = if (activeUrl.isBlank()) {
                stringResource(R.string.parental_colab_active_empty)
            } else {
                stringResource(R.string.parental_colab_active_url, activeUrl)
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (activeUrl.isBlank()) ParentalInkSoft else ParentalAccentInk,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = draftUrl,
            onValueChange = {
                draftUrl = it
                savedFeedback = false
            },
            placeholder = {
                Text(text = stringResource(R.string.parental_colab_placeholder))
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                val clean = ColabEndpointConfig.saveUrl(context, draftUrl)
                activeUrl = clean
                draftUrl = clean
                savedFeedback = true
            },
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SelectionBlue,
                contentColor = CardWhite,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Text(
                text = stringResource(R.string.parental_colab_save),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (savedFeedback) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.parental_colab_saved),
                style = MaterialTheme.typography.labelLarge,
                color = ParentalAccentInk,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ResetHistoryDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.parental_reset_confirm_title)) },
        text = { Text(stringResource(R.string.parental_reset_confirm_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.parental_reset_confirm),
                    color = StarBadgeOrange,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.parental_reset_cancel))
            }
        },
    )
}

private fun NarrationSpeed.labelRes(): Int = when (this) {
    NarrationSpeed.PAUSADA -> R.string.parental_speed_paused
    NarrationSpeed.NORMAL -> R.string.parental_speed_normal
    NarrationSpeed.DINAMICA -> R.string.parental_speed_dynamic
}

private fun rateLabel(multiplier: Float): String =
    if (multiplier % 1f == 0f) {
        String.format(Locale.US, "%.1f", multiplier)
    } else {
        String.format(Locale.US, "%.2f", multiplier)
    }

private const val SLIDER_STEPS = 9
private const val RATE_TOLERANCE = 0.01f
