package continental.valdez.miss_lia_v0.data.story

import continental.valdez.miss_lia_v0.data.canon.Canon
import continental.valdez.miss_lia_v0.data.creator.StoryChoices
import continental.valdez.miss_lia_v0.data.creator.StoryRandomizer
import continental.valdez.miss_lia_v0.data.local.StoryDatabase
import continental.valdez.miss_lia_v0.data.local.entity.CharacterEntity
import continental.valdez.miss_lia_v0.data.local.entity.SceneEntity
import continental.valdez.miss_lia_v0.data.local.entity.StoryEntity
import continental.valdez.miss_lia_v0.data.local.entity.StoryParagraphEntity
import continental.valdez.miss_lia_v0.data.local.entity.ToneEntity
import continental.valdez.miss_lia_v0.data.local.entity.VocabularyEnEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

/** What the storyteller receives after generation, validation and storage. */
data class StoryResult(
    val storyId: Int,
    val status: String,
    val paragraphs: List<String>,
    val englishWord: String?,
    val summary: String,
    val transitionTargetSceneCode: String,
    val sceneCode: String,
    val toneCode: String,
    val mainCharacterCode: String,
    val companionCharacterCode: String,
    /** Spanish meaning of [englishWord], shown next to the badge. */
    val spanishGloss: String? = null,
    /** `CUENTO.cuento_padre_id` when this story continues another one. */
    val parentStoryId: Int? = null,
)

/**
 * Orchestrates one story: pick a seed and a word, build the prompt, ask the
 * model, validate the reply, fall back to `CUENTO_RESPALDO` when it is not
 * acceptable, and store `CUENTO` + four `CUENTO_PARRAFO` rows.
 */
class StoryRepository(
    private val database: StoryDatabase,
    private val generator: StoryGenerator,
    private val canon: Canon,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
    private val random: Random = Random.Default,
    private val timestamp: () -> String = { System.currentTimeMillis().toString() },
) : StoryEngine {

    private val dao get() = database.storyDao()

    override suspend fun generateStory(
        choices: StoryChoices,
        continuation: StoryContinuation?,
    ): StoryResult {
        val complete = StoryRandomizer.complete(
            current = choices,
            characters = canon.characters.map { it.id },
            scenes = canon.scenes.map { it.id },
            endings = canon.endings.map { it.id },
            random = random,
        )

        val mainCode = complete.characterIds.firstOrNull()
            ?: error("El canon no tiene personajes")
        // `complete()` fills both slots; the guard keeps the type non-null.
        val companionCode = complete.characterIds.getOrNull(1) ?: mainCode
        val sceneCode = complete.sceneId ?: error("El canon no tiene escenarios")
        val toneCode = complete.endingId ?: error("El canon no tiene finales")

        val scene = dao.sceneByCode(sceneCode) ?: error("ESCENARIO sin sembrar: $sceneCode")
        val tone = dao.toneByCode(toneCode) ?: error("TONO sin sembrar: $toneCode")
        val main = dao.characterByCode(mainCode) ?: error("PERSONAJE sin sembrar: $mainCode")
        val companion = dao.characterByCode(companionCode)
            ?: error("PERSONAJE sin sembrar: $companionCode")
        val vocabulary = dao.leastSeenVocabulary() ?: error("VOCABULARIO_EN sin sembrar")

        val nextSceneCode = StoryRandomizer.nextScene(
            currentId = sceneCode,
            scenes = canon.scenes.map { it.id },
            random = random,
        ) ?: sceneCode

        val variant = if (random.nextBoolean()) 1 else 2
        val seed = dao.seed(scene.id, tone.id, variant)
            ?: dao.seed(scene.id, tone.id, if (variant == 1) 2 else 1)

        if (seed != null) {
            val prompt = PromptBuilder.build(
                choices = complete,
                canon = canon,
                seed = seed,
                vocabulary = vocabulary,
                nextSceneCode = nextSceneCode,
                continuation = continuation,
            )
            val reply = generate(prompt.text)
            val validation = StoryParserValidator.validate(reply, prompt.englishWord)
            if (validation is StoryParserValidator.Result.Valid) {
                return persistGenerated(
                    prompt = prompt,
                    parsed = validation.story,
                    scene = scene,
                    tone = tone,
                    main = main,
                    companion = companion,
                    vocabulary = vocabulary,
                    continuation = continuation,
                    nextSceneCode = nextSceneCode,
                )
            }
        }

        return persistFallback(
            seedId = seed?.id,
            scene = scene,
            tone = tone,
            main = main,
            companion = companion,
            vocabulary = vocabulary,
            nextSceneCode = nextSceneCode,
            continuation = continuation,
        )
    }

    private suspend fun generate(prompt: String): String = try {
        withTimeoutOrNull(timeoutMillis) { generator.generate(prompt) } ?: ""
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Throwable) {
        ""
    }

    private suspend fun persistGenerated(
        prompt: StoryPrompt,
        parsed: StoryParserValidator.ParsedStory,
        scene: SceneEntity,
        tone: ToneEntity,
        main: CharacterEntity,
        companion: CharacterEntity,
        vocabulary: VocabularyEnEntity,
        continuation: StoryContinuation?,
        nextSceneCode: String,
    ): StoryResult {
        // Store the destination as a canon code, not as the name the model wrote.
        val targetCode = canon.scenes
            .firstOrNull { it.name.equals(parsed.transitionDestination, ignoreCase = true) }
            ?.id
            ?: nextSceneCode

        val storyId = persist(
            status = STATUS_GENERATED,
            seedId = prompt.seedId,
            scene = scene,
            tone = tone,
            main = main,
            companion = companion,
            vocabularyId = vocabulary.id,
            summary = parsed.summary,
            transitionTargetSceneCode = targetCode,
            paragraphs = parsed.paragraphs,
            englishWord = parsed.englishWord,
            continuation = continuation,
        )
        dao.recordVocabularySeen(vocabulary.id, timestamp = timestamp())

        return StoryResult(
            storyId = storyId,
            status = STATUS_GENERATED,
            paragraphs = parsed.paragraphs,
            englishWord = parsed.englishWord,
            summary = parsed.summary,
            transitionTargetSceneCode = targetCode,
            sceneCode = scene.code,
            toneCode = tone.code,
            mainCharacterCode = main.code,
            companionCharacterCode = companion.code,
            spanishGloss = vocabulary.spanishGloss,
            parentStoryId = continuation?.previousStoryId,
        )
    }

    private suspend fun persistFallback(
        seedId: Int?,
        scene: SceneEntity,
        tone: ToneEntity,
        main: CharacterEntity,
        companion: CharacterEntity,
        vocabulary: VocabularyEnEntity,
        nextSceneCode: String,
        continuation: StoryContinuation?,
    ): StoryResult {
        val fallback = dao.fallbackStory(scene.id, tone.id)
            ?: error("CUENTO_RESPALDO sin sembrar para ${scene.code}/${tone.code}")

        val paragraphs = fallback.fullStoryTemplate
            .split(PARAGRAPH_BREAK)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map {
                PromptBuilder.replacePlaceholders(it, main.officialName, companion.officialName)
                    .replace(EN_PLACEHOLDER, vocabulary.englishWord)
            }
            .take(StoryParserValidator.PARAGRAPHS_REQUIRED)
        check(paragraphs.size == StoryParserValidator.PARAGRAPHS_REQUIRED) {
            "CUENTO_RESPALDO de ${scene.code}/${tone.code} no tiene 4 párrafos"
        }

        val summary = summaryOf(paragraphs.last())
        val storyId = persist(
            status = STATUS_FALLBACK,
            seedId = seedId,
            scene = scene,
            tone = tone,
            main = main,
            companion = companion,
            vocabularyId = vocabulary.id,
            summary = summary,
            transitionTargetSceneCode = nextSceneCode,
            paragraphs = paragraphs,
            englishWord = vocabulary.englishWord,
            continuation = continuation,
        )

        // The fallback now also teaches its word: it is counted as seen so the
        // next story (generated or not) rotates to another one.
        dao.recordVocabularySeen(vocabulary.id, timestamp = timestamp())

        return StoryResult(
            storyId = storyId,
            status = STATUS_FALLBACK,
            paragraphs = paragraphs,
            englishWord = vocabulary.englishWord,
            summary = summary,
            transitionTargetSceneCode = nextSceneCode,
            sceneCode = scene.code,
            toneCode = tone.code,
            mainCharacterCode = main.code,
            companionCharacterCode = companion.code,
            spanishGloss = vocabulary.spanishGloss,
            parentStoryId = continuation?.previousStoryId,
        )
    }

    private suspend fun persist(
        status: String,
        seedId: Int?,
        scene: SceneEntity,
        tone: ToneEntity,
        main: CharacterEntity,
        companion: CharacterEntity,
        vocabularyId: Int,
        summary: String,
        transitionTargetSceneCode: String,
        paragraphs: List<String>,
        englishWord: String?,
        continuation: StoryContinuation?,
    ): Int = dao.insertStoryWithParagraphs(
        story = StoryEntity(
            profileId = PROFILE_ID,
            parentStoryId = continuation?.previousStoryId,
            seedId = seedId,
            sceneId = scene.id,
            toneId = tone.id,
            mainCharacterId = main.id,
            companionCharacterId = companion.id,
            vocabularyId = vocabularyId,
            status = status,
            generatedSummary = summary,
            transitionTargetSceneCode = transitionTargetSceneCode,
        ),
        paragraphs = paragraphs.mapIndexed { index, content ->
            StoryParagraphEntity(
                storyId = 0,
                orderIndex = index + 1,
                content = content,
                // Only the paragraph that really carries the tag records it.
                englishWord = englishWord?.takeIf { content.contains("<en>$it</en>") },
            )
        },
    )

    /** First [SUMMARY_MAX_LENGTH] characters of the closing paragraph, without `<en>` tags. */
    private fun summaryOf(lastParagraph: String): String {
        val clean = EN_TAG.replace(lastParagraph) { it.groupValues[1] }.trim()
        if (clean.length <= SUMMARY_MAX_LENGTH) return clean
        val cut = clean.take(SUMMARY_MAX_LENGTH)
        val lastSpace = cut.lastIndexOf(' ')
        return (if (lastSpace > 0) cut.take(lastSpace) else cut).trimEnd() + "…"
    }

    companion object {
        const val STATUS_GENERATED = "GENERATED"
        const val STATUS_FALLBACK = "FALLBACK"

        const val PROFILE_ID = 1
        const val DEFAULT_TIMEOUT_MILLIS = 60_000L
        const val SUMMARY_MAX_LENGTH = 200

        /** Placeholder of `CUENTO_RESPALDO` replaced by the chosen English word. */
        const val EN_PLACEHOLDER = "{EN}"

        private val PARAGRAPH_BREAK = Regex("\\n\\s*\\n")
        private val EN_TAG = Regex("<en>(.*?)</en>", RegexOption.IGNORE_CASE)
    }
}
