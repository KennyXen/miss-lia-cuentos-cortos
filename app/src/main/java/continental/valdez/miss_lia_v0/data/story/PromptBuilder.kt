package continental.valdez.miss_lia_v0.data.story

import continental.valdez.miss_lia_v0.data.canon.Canon
import continental.valdez.miss_lia_v0.data.canon.CanonScene
import continental.valdez.miss_lia_v0.data.creator.StoryChoices
import continental.valdez.miss_lia_v0.data.local.entity.StorySeedEntity
import continental.valdez.miss_lia_v0.data.local.entity.VocabularyEnEntity

/** Prompt ready to send to the story model, plus what it was built from. */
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
 * [transitionOrigin] records the scene the characters just came from.
 */
data class StoryContinuation(
    val previousStoryId: Int,
    val summary: String,
    val transitionOrigin: String,
    val previousHook: String = "",
)

/**
 * Builds the unified fine-tuned prompt for Gemma 4 E4B LoRA v2 (Colab or local).
 *
 * Per [SYSTEM_INSTRUCTION], paragraphs 1..3 take place in the current scene and
 * paragraph 4 opens the transition towards the next destination, closing with
 * `#TRANSICION# currentScene -> nextScene`. Therefore `Transición:` in the input
 * header always expresses `currentScenePromptName -> nextScenePromptName`.
 */
object PromptBuilder {

    const val PLACEHOLDER_MAIN = "{P1}"
    const val PLACEHOLDER_COMPANION = "{P2}"
    const val MAX_PREVIOUS_HOOK_CHARS = 180

    const val SYSTEM_INSTRUCTION =
        "Escribe un cuento infantil de 4 párrafos en español siguiendo estrictamente los parámetros dados y respetando la lógica cotidiana. Toda la historia de los párrafos 1 a 3 ocurre únicamente en el escenario actual; solo el párrafo 4 abre el paso hacia el destino exacto de #TRANSICION#. Introduce la palabra objetivo del campo Inglés primero en español y luego usa únicamente <en>...</en> para esa palabra en los párrafos 1 a 3 y en #RESUMEN#; nunca etiquetes otras palabras en inglés ni uses <en> en el párrafo 4. La casita amarilla en la pradera está deshabitada desde que la anciana se marchó. Finaliza con #RESUMEN# y #TRANSICION# origen -> destino. Lugares autorizados: la panadería de la aldea, el invernadero de cristal, el árbol hueco del búho, el huerto de las calabazas, la casita amarilla en la pradera, el bosque de los árboles altos, la orilla del río cristalino, la cueva de los ecos suaves, el sendero de las montañas. Vecinos autorizados: Doña Peta (panadería), Don Búho (árbol hueco), Gus el Ganso (invernadero), Bambú el Panda (huerto), Mateo el Tejón Carpintero, Nube la Alpaca, Chispa el Colibrí, Clara la Capibara, Leo el León, Lucas el Conejo Cartero, Gala la Vicuña, Nino el Cerdito, Pepe el Erizo, Luci la Luciérnaga, Paco el Pelícano, Pompo el Sapo y Bruno el Castor Constructor."

    private const val LEVEL_LABEL = "Nivel: 1 (Palabra)"
    private val EN_TAG = Regex("<en>(.*?)</en>", RegexOption.IGNORE_CASE)
    private val WHITESPACE = Regex("\\s+")
    private val SENTENCE_SPLIT = Regex("(?<=[.!?…][»\"')]?)\\s+")

    fun build(
        choices: StoryChoices,
        canon: Canon,
        seed: StorySeedEntity,
        vocabulary: VocabularyEnEntity,
        nextSceneCode: String,
        continuation: StoryContinuation? = null,
        originSceneCode: String? = null,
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
        val currentScenePromptName = scene.promptName

        val resolvedNextScene: CanonScene = canon.scenes
            .firstOrNull { it.id == nextSceneCode && it.id != sceneCode }
            ?: canon.scenes.firstOrNull { it.id != sceneCode }
            ?: scene
        val nextScenePromptName = resolvedNextScene.promptName

        val previousOriginScene: CanonScene = canon.scenes
            .firstOrNull { originSceneCode != null && it.id == originSceneCode && it.id != sceneCode }
            ?: canon.scenes.firstOrNull { it.id != sceneCode && it.id != resolvedNextScene.id }
            ?: resolvedNextScene

        val previousContext: String
        val previousHook: String

        if (continuation != null) {
            val cleanSummary = stripEnglishTags(continuation.summary)
                .replace(WHITESPACE, " ")
                .trim()
            previousContext = cleanSummary.ifBlank {
                "$mainName y $companionName vivieron una linda aventura antes de llegar a $currentScenePromptName."
            }
            val trimmedHook = compactHook(continuation.previousHook)
            previousHook = trimmedHook.ifBlank {
                "Con entusiasmo por seguir explorando juntos, $mainName y $companionName caminaron alegres hacia $currentScenePromptName."
            }
        } else {
            val previousOriginName = previousOriginScene.promptName
            previousContext =
                "$mainName y $companionName pasaron un rato tranquilo paseando por $previousOriginName antes de salir a explorar."
            previousHook =
                "Con muchas ganas de vivir una nueva historia, $mainName y $companionName caminaron contentos hacia $currentScenePromptName."
        }

        val inputLine = buildString {
            append(LEVEL_LABEL)
            append(" | Personajes: ").append(mainName).append(", ").append(companionName)
            append(" | Transición: ").append(currentScenePromptName).append(" -> ").append(nextScenePromptName)
            append(" | Tono: ").append(tone.name)
            append(" | Inglés: <en>").append(vocabulary.englishWord).append("</en>")
            append(" (").append(vocabulary.spanishGloss).append(")")
            append(" | Contexto previo: ").append(previousContext)
            append(" | Gancho previo: ").append(previousHook)
        }

        return StoryPrompt(
            text = "$SYSTEM_INSTRUCTION\n\n$inputLine",
            seedId = seed.id,
            variant = seed.variant,
            sceneCode = sceneCode,
            toneCode = toneCode,
            mainCharacterCode = mainCode,
            companionCharacterCode = companionCode,
            vocabularyId = vocabulary.id,
            englishWord = vocabulary.englishWord,
            nextSceneCode = resolvedNextScene.id,
        )
    }

    /**
     * Strips `<en>...</en>` tags, keeps only the last sentence of [rawHook] and
     * bounds its length to [maxChars] so continuations never drag a whole
     * paragraph into `Gancho previo`.
     */
    fun compactHook(rawHook: String, maxChars: Int = MAX_PREVIOUS_HOOK_CHARS): String {
        val cleaned = stripEnglishTags(rawHook)
            .replace(WHITESPACE, " ")
            .trim()
        if (cleaned.isEmpty()) return ""

        val lastSentence = SENTENCE_SPLIT.split(cleaned)
            .map { it.trim() }
            .lastOrNull { it.isNotEmpty() }
            ?: cleaned

        if (lastSentence.length <= maxChars) return lastSentence
        if (maxChars <= 1) return lastSentence.take(maxChars.coerceAtLeast(0))

        val limit = maxChars - 1
        val slice = lastSentence.take(limit)
        val lastSpace = slice.lastIndexOf(' ')
        val cut = if (lastSpace > limit / 2) slice.take(lastSpace) else slice
        return cut.trimEnd(',', ';', ':', ' ') + "…"
    }

    /** Turns `{P1}` and `{P2}` into the official names of the two characters. */
    fun replacePlaceholders(template: String, mainName: String, companionName: String): String =
        template
            .replace(PLACEHOLDER_MAIN, mainName)
            .replace(PLACEHOLDER_COMPANION, companionName)

    private fun stripEnglishTags(text: String): String =
        EN_TAG.replace(text) { it.groupValues[1] }

    private fun officialName(fullName: String, displayName: String): String =
        fullName.ifBlank { displayName }
}
