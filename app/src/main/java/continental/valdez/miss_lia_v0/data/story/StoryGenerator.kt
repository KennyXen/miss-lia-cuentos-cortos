package continental.valdez.miss_lia_v0.data.story

/**
 * The only thing the repository needs from the model.
 *
 * [CuentoInferenceManager] implements it on the device; the tests replace it
 * with a lambda that returns a fixed reply.
 */
fun interface StoryGenerator {
    suspend fun generate(prompt: String): String
}
