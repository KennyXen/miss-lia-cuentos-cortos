package continental.valdez.miss_lia_v0.data.settings

import continental.valdez.miss_lia_v0.data.local.StoryDao
import continental.valdez.miss_lia_v0.data.local.entity.SettingsEntity
import continental.valdez.miss_lia_v0.data.local.entity.StoryEntity
import continental.valdez.miss_lia_v0.data.local.entity.UsageSessionEntity
import continental.valdez.miss_lia_v0.data.tts.NarrationSpeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reads and writes `AJUSTES` and `SESION_USO` for the parental screens.
 *
 * It owns the single row of settings (`perfil_id = 1`), exposes the daily limit
 * as a [StateFlow] and accumulates the reading time in `SESION_USO` while the
 * storyteller is on screen. The history helpers keep `CUENTO` and let the
 * parent mark a story as `REPORTED` (HU-17) or erase the child's history
 * (HU-16) without touching the catalogues nor the 54 openings.
 */
class SettingsRepository(
    private val dao: StoryDao,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val now: () -> Long = System::currentTimeMillis,
) {

    private val _settings = MutableStateFlow(ParentalSettings())
    val settings: StateFlow<ParentalSettings> = _settings.asStateFlow()

    private val _isDailyLimitReached = MutableStateFlow(false)
    val isDailyLimitReached: StateFlow<Boolean> = _isDailyLimitReached.asStateFlow()

    init {
        scope.launch { refresh() }
    }

    /** Re-reads `AJUSTES` and the seconds already used today. */
    suspend fun refresh() {
        val stored = dao.settings()
        val used = todaySeconds(now())
        publish(
            ParentalSettings(
                dailyLimitMin = (stored?.dailyLimitMin ?: ParentalSettings.DEFAULT_DAILY_LIMIT_MIN)
                    .coerceIn(ParentalSettings.MIN_DAILY_LIMIT_MIN, ParentalSettings.MAX_DAILY_LIMIT_MIN),
                activeEnglishLevel = (stored?.activeEnglishLevel ?: ParentalSettings.DEFAULT_ENGLISH_LEVEL)
                    .coerceIn(ParentalSettings.DEFAULT_ENGLISH_LEVEL, ParentalSettings.MAX_ENGLISH_LEVEL),
                narrationRate = NarrationSpeed.fromRate(
                    stored?.narrationRate ?: ParentalSettings.DEFAULT_NARRATION_RATE,
                ).multiplier,
                usedSecondsToday = used,
                loaded = true,
            ),
        )
    }

    /** Slider of the parental screen: 10..60 minutes, stored immediately. */
    suspend fun setDailyLimit(minutes: Int) {
        val clamped = minutes.coerceIn(
            ParentalSettings.MIN_DAILY_LIMIT_MIN,
            ParentalSettings.MAX_DAILY_LIMIT_MIN,
        )
        ensureSettingsRow()
        dao.updateDailyLimit(clamped)
        refresh()
    }

    /** Only Level 1 is available; 2 and 3 stay locked in the UI. */
    suspend fun setActiveEnglishLevel(level: Int) {
        val clamped = level.coerceIn(
            ParentalSettings.DEFAULT_ENGLISH_LEVEL,
            ParentalSettings.MAX_ENGLISH_LEVEL,
        )
        ensureSettingsRow()
        dao.updateActiveEnglishLevel(clamped)
        refresh()
    }

    /** `0.75`, `1.0` or `1.25`; any other value snaps to the nearest speed. */
    suspend fun setNarrationRate(rate: Float) {
        val normalized = NarrationSpeed.fromRate(rate).multiplier
        ensureSettingsRow()
        dao.updateNarrationRate(normalized)
        refresh()
    }

    /** Adds one `SESION_USO` row and refreshes the limit. */
    suspend fun recordUsage(seconds: Int) {
        if (seconds <= 0) return
        val millis = now()
        dao.insertUsageSession(
            UsageSessionEntity(
                startTimestamp = timestampOf(millis),
                durationSeconds = seconds,
            ),
        )
        publish(_settings.value.copy(usedSecondsToday = todaySeconds(millis), loaded = true))
    }

    /**
     * Keeps [SESION_USO] up to date while the child reads.
     *
     * Call it from a `LaunchedEffect`: the loop records a row every
     * [intervalMillis] and, when the screen leaves (cancellation), flushes the
     * seconds of the last partial interval.
     */
    suspend fun trackUsage(intervalMillis: Long = USAGE_TICK_MILLIS) {
        var last = now()
        try {
            while (true) {
                delay(intervalMillis)
                val current = now()
                val seconds = ((current - last) / MILLIS_PER_SECOND).toInt()
                if (seconds > 0) {
                    last += seconds * MILLIS_PER_SECOND
                    recordUsage(seconds)
                }
            }
        } finally {
            withContext(NonCancellable) {
                val seconds = ((now() - last) / MILLIS_PER_SECOND).toInt()
                if (seconds > 0) recordUsage(seconds)
            }
        }
    }

    /** HU-17: `estado = "REPORTED"`; the paragraphs stay for the adult review. */
    suspend fun reportStory(storyId: Int): Boolean =
        dao.updateStoryStatus(storyId, STATUS_REPORTED) > 0

    suspend fun storyHistory(): List<StoryEntity> = dao.allStories()

    suspend fun reportedStories(): List<StoryEntity> = dao.storiesWithStatus(STATUS_REPORTED)

    /**
     * HU-16: erases `CUENTO`, `CUENTO_PARRAFO`, `VOCABULARIO_VISTO` and
     * `SESION_USO`; the catalogues, the seeds and `AJUSTES` stay untouched.
     */
    suspend fun clearHistory() {
        dao.clearHistory()
        publish(_settings.value.copy(usedSecondsToday = 0, loaded = true))
    }

    private suspend fun ensureSettingsRow() {
        if (dao.settings() == null) dao.upsertSettings(SettingsEntity())
    }

    private fun publish(value: ParentalSettings) {
        _settings.value = value
        _isDailyLimitReached.value = value.isDailyLimitReached
    }

    private suspend fun todaySeconds(millis: Long): Int = dao.usageSecondsOn(dayOf(millis))

    private fun timestampOf(millis: Long): String = timestampFormat().format(Date(millis))

    private fun dayOf(millis: Long): String = timestampOf(millis).take(DAY_LENGTH)

    private fun timestampFormat(): SimpleDateFormat =
        SimpleDateFormat(TIMESTAMP_PATTERN, Locale.US)

    companion object {
        /** HU-17 status of a story an adult flagged. */
        const val STATUS_REPORTED = "REPORTED"

        /** How often [trackUsage] writes the elapsed seconds. */
        const val USAGE_TICK_MILLIS = 15_000L

        private const val TIMESTAMP_PATTERN = "yyyy-MM-dd'T'HH:mm:ss"
        private const val DAY_LENGTH = 10
        private const val MILLIS_PER_SECOND = 1_000L
    }
}
