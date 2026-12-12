package continental.valdez.miss_lia_v0.data.story

import android.content.Context

/**
 * Offline flavor factory: uses on-device LiteRT-LM (`CuentoInferenceManager`)
 * with zero network access.
 */
object StoryGeneratorFactory {
    const val defaultTimeoutMillis: Long = 300_000L

    fun create(context: Context): StoryGenerator = CuentoInferenceManager(context)
}
