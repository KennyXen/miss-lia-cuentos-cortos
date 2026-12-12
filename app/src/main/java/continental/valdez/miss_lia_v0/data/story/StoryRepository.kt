package continental.valdez.miss_lia_v0.data.story

import android.util.Log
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
import java.text.Normalizer
import java.util.Locale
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
    /** Diagnostic reason when [status] is [StoryRepository.STATUS_FALLBACK]; null for GENERATED. */
    val fallbackReason: String? = null,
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

        var fallbackReason = "sin semilla en INICIO_HISTORIA para ${scene.code}/${tone.code}"
        var fallbackLogDetail = fallbackReason
        if (seed != null) {
            val prompt = PromptBuilder.build(
                choices = complete,
                canon = canon,
                seed = seed,
                vocabulary = vocabulary,
                nextSceneCode = nextSceneCode,
                continuation = continuation,
            )
            val attempt = generate(prompt.text)
            if (attempt.failureReason != null) {
                fallbackReason = attempt.failureReason
                fallbackLogDetail = fallbackReason
            } else {
                val expectedOrigin = canon.scenes
                    .firstOrNull { it.id == sceneCode }
                    ?.promptName
                    ?: scene.officialName
                val expectedDestination = canon.scenes
                    .firstOrNull { it.id == prompt.nextSceneCode }
                    ?.promptName
                    ?: nextSceneCode
                when (
                    val validation = StoryParserValidator.validate(
                        raw = attempt.reply,
                        expectedEnglishWord = prompt.englishWord,
                        expectedTransitionOrigin = expectedOrigin,
                        expectedTransitionDestination = expectedDestination,
                    )
                ) {
                    is StoryParserValidator.Result.Valid -> {
                        if (!validation.story.wordMatchesTarget) {
                            logWarn(
                                "Validador aceptó una palabra distinta a la elegida: " +
                                    "esperaba <en>${prompt.englishWord}</en> y usó " +
                                    "<en>${validation.story.englishWord}</en>",
                            )
                        }
                        validation.story.repairs.forEach { repair ->
                            logWarn("Validador reparó metadatos (${scene.code}/${tone.code}): $repair")
                        }
                        return persistGenerated(
                            prompt = prompt,
                            parsed = validation.story,
                            scene = scene,
                            tone = tone,
                            main = main,
                            companion = companion,
                            vocabulary = vocabulary,
                            continuation = continuation,
                            nextSceneCode = prompt.nextSceneCode,
                        )
                    }
                    is StoryParserValidator.Result.Invalid -> {
                        fallbackReason = "validador rechazó la respuesta: ${validation.reason}"
                        val previewSuffix = if (attempt.reply.isNotBlank()) {
                            val preview = attempt.reply
                                .replace(WHITESPACE, " ")
                                .trim()
                                .take(REJECTED_PREVIEW_MAX_LENGTH)
                            " | extracto=\"$preview\""
                        } else {
                            ""
                        }
                        fallbackLogDetail = "$fallbackReason$previewSuffix"
                    }
                }
            }
        }

        logWarn("Cuento en FALLBACK (${scene.code}/${tone.code}, <en>${vocabulary.englishWord}</en>): $fallbackLogDetail")
        return persistFallback(
            seedId = seed?.id,
            scene = scene,
            tone = tone,
            main = main,
            companion = companion,
            vocabulary = vocabulary,
            nextSceneCode = nextSceneCode,
            continuation = continuation,
            fallbackReason = fallbackReason,
        )
    }

    private data class GenerationAttempt(
        val reply: String,
        val failureReason: String? = null,
    )

    private suspend fun generate(prompt: String): GenerationAttempt = try {
        val reply = withTimeoutOrNull(timeoutMillis) { generator.generate(prompt) }
        when {
            reply == null -> GenerationAttempt("", "timeout del generador tras ${timeoutMillis}ms")
            reply.isBlank() -> GenerationAttempt("", "el generador devolvió respuesta vacía")
            else -> GenerationAttempt(reply)
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (t: Throwable) {
        GenerationAttempt("", "excepción del generador: ${t.javaClass.simpleName}: ${t.message}")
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
        // Store the destination as a canon code, matching canonicalName, name or id
        // without case or accent sensitivity so continuations land on the model's destination.
        val targetCode = resolveSceneCode(parsed.transitionDestination)
            ?.takeIf { it != scene.code }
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
        logInfo(
            "Cuento #$storyId guardado como GENERATED (${scene.code} -> $targetCode, <en>${parsed.englishWord}</en>)",
        )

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

    private fun resolveSceneCode(rawDestination: String): String? {
        val normalizedTarget = normalizeLookup(rawDestination)
        if (normalizedTarget.isEmpty()) return null
        return canon.scenes.firstOrNull { candidate ->
            normalizeLookup(candidate.canonicalName) == normalizedTarget ||
                normalizeLookup(candidate.name) == normalizedTarget ||
                normalizeLookup(candidate.id) == normalizedTarget
        }?.id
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
        fallbackReason: String,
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
            fallbackReason = fallbackReason,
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
                // Only paragraphs that really carry the tag record it.
                englishWord = englishWord?.takeIf { word ->
                    EN_TAG.findAll(content).any { it.groupValues[1].trim().equals(word, ignoreCase = true) }
                },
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

    private fun normalizeLookup(value: String): String =
        Normalizer.normalize(value.trim().trimEnd('.').trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(ACCENTS, "")

    private fun logInfo(message: String) {
        runCatching { Log.i(TAG, message) }
    }

    private fun logWarn(message: String) {
        runCatching { Log.w(TAG, message) }
    }

    companion object {
        private const val TAG = "StoryRepository"

        const val STATUS_GENERATED = "GENERATED"
        const val STATUS_FALLBACK = "FALLBACK"

        const val PROFILE_ID = 1
        const val DEFAULT_TIMEOUT_MILLIS = 60_000L
        const val SUMMARY_MAX_LENGTH = 200
        private const val REJECTED_PREVIEW_MAX_LENGTH = 200

        /** Placeholder of `CUENTO_RESPALDO` replaced by the chosen English word. */
        const val EN_PLACEHOLDER = "{EN}"

        private val PARAGRAPH_BREAK = Regex("\\n\\s*\\n")
        private val EN_TAG = Regex("<en>(.*?)</en>", RegexOption.IGNORE_CASE)
        private val ACCENTS = Regex("\\p{Mn}+")
        private val WHITESPACE = Regex("\\s+")
    }
}
