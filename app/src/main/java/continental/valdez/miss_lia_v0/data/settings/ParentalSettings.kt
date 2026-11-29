package continental.valdez.miss_lia_v0.data.settings

/**
 * Everything the parental screens read from `AJUSTES` plus the time already
 * spent reading today.
 *
 * [isDailyLimitReached] is the value the creator and the storyteller compare:
 * the child may start a story while the used seconds are below
 * `limite_diario_min * 60`.
 */
data class ParentalSettings(
    val dailyLimitMin: Int = DEFAULT_DAILY_LIMIT_MIN,
    /** `AJUSTES.nivel_ingles_activo`; only Level 1 is available today. */
    val activeEnglishLevel: Int = DEFAULT_ENGLISH_LEVEL,
    /** `AJUSTES.velocidad_narracion`: 0.75, 1.0 or 1.25. */
    val narrationRate: Float = DEFAULT_NARRATION_RATE,
    /** Seconds of `SESION_USO` whose `inicio` falls on the current day. */
    val usedSecondsToday: Int = 0,
    /** False until the first read of `AJUSTES` finishes. */
    val loaded: Boolean = false,
) {

    val usedMinutesToday: Int get() = usedSecondsToday / SECONDS_PER_MINUTE

    val dailyLimitSeconds: Int get() = dailyLimitMin * SECONDS_PER_MINUTE

    val isDailyLimitReached: Boolean get() = usedSecondsToday >= dailyLimitSeconds

    companion object {
        const val DEFAULT_DAILY_LIMIT_MIN = 30
        const val MIN_DAILY_LIMIT_MIN = 10
        const val MAX_DAILY_LIMIT_MIN = 60
        const val DAILY_LIMIT_STEP_MIN = 5

        const val DEFAULT_ENGLISH_LEVEL = 1
        const val MAX_ENGLISH_LEVEL = 3

        const val DEFAULT_NARRATION_RATE = 1.0f

        const val SECONDS_PER_MINUTE = 60
    }
}
