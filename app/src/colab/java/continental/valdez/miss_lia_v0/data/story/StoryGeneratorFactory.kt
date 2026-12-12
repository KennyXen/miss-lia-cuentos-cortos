package continental.valdez.miss_lia_v0.data.story

import android.content.Context

/**
 * Colab flavor factory: queries the fine-tuned Gemma 4 E4B LoRA v2 server
 * running on Google Colab, falling back cleanly to `CUENTO_RESPALDO` on error.
 */
object StoryGeneratorFactory {
    const val defaultTimeoutMillis: Long = 120_000L

    fun create(context: Context): StoryGenerator = ColabStoryGenerator(context)
}
