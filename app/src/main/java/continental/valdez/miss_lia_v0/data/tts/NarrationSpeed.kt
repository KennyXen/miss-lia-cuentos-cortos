package continental.valdez.miss_lia_v0.data.tts

import kotlin.math.abs

/**
 * The three narration speeds of `AJUSTES.velocidad_narracion`.
 *
 * The value is a multiplier over the base rate of [AndroidStoryNarrator], so
 * the preschooler cadence is kept at every setting: 0.75 is slower, 1.25 is
 * faster, and 1.0 leaves the tuned rate untouched.
 */
enum class NarrationSpeed(val multiplier: Float) {
    PAUSADA(0.75f),
    NORMAL(1.0f),
    DINAMICA(1.25f),
    ;

    companion object {

        /** Nearest speed, so a stored 0.9 or 1.1 still maps to a valid level. */
        fun fromRate(rate: Float): NarrationSpeed =
            entries.minBy { abs(it.multiplier - rate) }

        /** Base cadence of the engine times the chosen multiplier. */
        fun effectiveSpeechRate(baseRate: Float, multiplier: Float): Float =
            baseRate * multiplier
    }
}
