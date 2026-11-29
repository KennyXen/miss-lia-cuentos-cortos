package continental.valdez.miss_lia_v0.data.story

import continental.valdez.miss_lia_v0.data.canon.Canon
import continental.valdez.miss_lia_v0.data.creator.StoryChoices
import continental.valdez.miss_lia_v0.data.local.SeedMetadata
import continental.valdez.miss_lia_v0.data.local.entity.StorySeedEntity
import continental.valdez.miss_lia_v0.data.local.entity.VocabularyEnEntity
import kotlinx.serialization.json.Json

/** Prompt ready to send to the on-device model, plus what it was built from. */
data class StoryPrompt(
    val text: String,
    val seedId: Int,
    val variant: Int,
    val sceneCode: String,
    val toneCode: String,
    val mainCharacterCode: String,
    val companionCharacterCode: String,
    val vocabularyId: Int,
    val englishWord: String,
    val nextSceneCode: String,
)

/**
 * Link with a story that is already on screen.
 *
 * [previousStoryId] becomes `CUENTO.cuento_padre_id`; [summary] feeds
 * `Contexto previo`, [previousHook] feeds `Gancho previo` and
 * [transitionOrigin] is the origin of `#TRANSICION#`.
 */
data class StoryContinuation(
    val previousStoryId: Int,
    val summary: String,
    val transitionOrigin: String,
    val previousHook: String = "",
)

/**
 * Builds the prompt for [continental.valdez.miss_lia_v0.data.story.CuentoInferenceManager].
 *
 * The choices are already complete (`StoryRandomizer.complete()` never leaves a
 * gap), so this object only turns ids into official names, replaces `{P1}` and
 * `{P2}`, and describes the exact output the validator will accept.
 */
object PromptBuilder {

    const val PLACEHOLDER_MAIN = "{P1}"
    const val PLACEHOLDER_COMPANION = "{P2}"

    private const val LEVEL_LABEL = "Nivel: 1 (Palabra)"

    private val json = Json { ignoreUnknownKeys = true }

    fun build(
        choices: StoryChoices,
        canon: Canon,
        seed: StorySeedEntity,
        vocabulary: VocabularyEnEntity,
        nextSceneCode: String,
        continuation: StoryContinuation? = null,
    ): StoryPrompt {
        val mainCode = requireNotNull(choices.characterIds.firstOrNull()) {
            "StoryChoices sin personaje principal"
        }
        val companionCode = choices.characterIds.getOrNull(1) ?: mainCode
        val sceneCode = requireNotNull(choices.sceneId) { "StoryChoices sin escenario" }
        val toneCode = requireNotNull(choices.endingId) { "StoryChoices sin final" }

        val main = requireNotNull(canon.characters.firstOrNull { it.id == mainCode }) {
            "Personaje desconocido: $mainCode"
        }
        val companion = requireNotNull(canon.characters.firstOrNull { it.id == companionCode }) {
            "Personaje desconocido: $companionCode"
        }
        val scene = requireNotNull(canon.scenes.firstOrNull { it.id == sceneCode }) {
            "Escenario desconocido: $sceneCode"
        }
        val tone = requireNotNull(canon.endings.firstOrNull { it.id == toneCode }) {
            "Final desconocido: $toneCode"
        }

        val mainName = officialName(main.fullName, main.displayName)
        val companionName = officialName(companion.fullName, companion.displayName)
        val sceneName = scene.name
        val nextSceneName = canon.scenes.firstOrNull { it.id == nextSceneCode }?.name ?: sceneName
        val transitionOrigin = continuation?.transitionOrigin ?: sceneName

        val opening = replacePlaceholders(seed.initialParagraph, mainName, companionName)
        val objective = objectiveOf(seed.metadataJson)
            ?.let { replacePlaceholders(it, mainName, companionName) }

        val header = buildString {
            append(LEVEL_LABEL)
            append(" | Personajes: ").append(mainName).append(", ").append(companionName)
            if (continuation == null) {
                append(" | Lugar: ").append(sceneName)
            } else {
                append(" | Transición: ").append(transitionOrigin)
                append(" -> ").append(nextSceneName)
            }
            append(" | Tono: ").append(tone.name)
            append(" | Inglés: ").append("<en>").append(vocabulary.englishWord).append("</en>")
            append(" (").append(vocabulary.spanishGloss).append(")")
            if (continuation != null) {
                append(" | Contexto previo: ").append(continuation.summary)
                if (continuation.previousHook.isNotBlank()) {
                    append(" | Gancho previo: ").append(continuation.previousHook)
                }
            }
            append(" | Inicio: ").append(opening)
            if (objective != null) append(" | Objetivo: ").append(objective)
        }

        val instructions = buildString {
            append("Escribe exactamente 4 párrafos separados por una línea en blanco. ")
            append("Usa frases cortas y palabras sencillas, para un niño de 3 a 6 años. ")
            append("Escribe la palabra en inglés una sola vez, así: <en>")
            append(vocabulary.englishWord).append("</en>. ")
            append("Después escribe una línea con ").append(StoryParserValidator.SUMMARY_MARKER)
            append(" y un resumen de una frase. ")
            append("Después escribe una línea con ").append(StoryParserValidator.TRANSITION_MARKER)
            append(" ").append(transitionOrigin).append(" -> ").append(nextSceneName).append(".")
        }

        return StoryPrompt(
            text = header + "\n" + instructions,
            seedId = seed.id,
            variant = seed.variant,
            sceneCode = sceneCode,
            toneCode = toneCode,
            mainCharacterCode = mainCode,
            companionCharacterCode = companionCode,
            vocabularyId = vocabulary.id,
            englishWord = vocabulary.englishWord,
            nextSceneCode = nextSceneCode,
        )
    }

    /** Turns `{P1}` and `{P2}` into the official names of the two characters. */
    fun replacePlaceholders(template: String, mainName: String, companionName: String): String =
        template
            .replace(PLACEHOLDER_MAIN, mainName)
            .replace(PLACEHOLDER_COMPANION, companionName)

    private fun objectiveOf(raw: String): String? = runCatching {
        json.decodeFromString<SeedMetadata>(raw).objetivo
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun officialName(fullName: String, displayName: String): String =
        fullName.ifBlank { displayName }
}
