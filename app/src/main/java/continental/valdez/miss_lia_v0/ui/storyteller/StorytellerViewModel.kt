package continental.valdez.miss_lia_v0.ui.storyteller

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import continental.valdez.miss_lia_v0.data.canon.Canon
import continental.valdez.miss_lia_v0.data.canon.CanonEnding
import continental.valdez.miss_lia_v0.data.canon.CanonScene
import continental.valdez.miss_lia_v0.data.creator.StoryChoices
import continental.valdez.miss_lia_v0.data.creator.StoryRandomizer
import continental.valdez.miss_lia_v0.data.library.LibraryImageSource
import continental.valdez.miss_lia_v0.data.library.LibrarySlot
import continental.valdez.miss_lia_v0.data.library.SlotKind
import continental.valdez.miss_lia_v0.data.story.PromptBuilder
import continental.valdez.miss_lia_v0.data.story.StoryContinuation
import continental.valdez.miss_lia_v0.data.story.StoryEngine
import continental.valdez.miss_lia_v0.data.story.StoryRepository
import continental.valdez.miss_lia_v0.data.story.StoryResult
import continental.valdez.miss_lia_v0.data.tts.StoryNarrator
import continental.valdez.miss_lia_v0.ui.components.ComposedCharacter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Everything the storyteller draws and plays.
 *
 * The four paragraphs stay in the state but are never printed on the main
 * screen: children of 3 to 6 do not read. They are narrated by TTS in the next
 * phase; for now the frame and the progress dots move between them.
 */
data class StorytellerUiState(
    /** True while the canon and the images are still being read. */
    val loading: Boolean = true,
    /** True while [StoryEngine] writes the story (or falls back). */
    val isGenerating: Boolean = false,
    val main: ComposedCharacter? = null,
    val companion: ComposedCharacter? = null,
    val scene: CanonScene? = null,
    val sceneImage: LibraryImageSource? = null,
    val ending: CanonEnding? = null,
    val error: String? = null,
    /** `CUENTO.id` of the story on screen. */
    val storyId: Int? = null,
    /** `CUENTO.cuento_padre_id` when this story continues another one. */
    val parentStoryId: Int? = null,
    /** The four paragraphs as the model wrote them, `<en>` tags included. */
    val paragraphs: List<String> = emptyList(),
    /** 0..3 */
    val currentParagraphIndex: Int = 0,
    /** English word of the story, from `VOCABULARIO_EN`. */
    val targetEnglishWord: String = "",
    /** Spanish meaning of [targetEnglishWord]. */
    val spanishGloss: String = "",
    /** `resumen_generado`, used as context by the next story. */
    val summary: String = "",
    /** `transicion_destino` of the story: where «Continuar» goes next. */
    val nextSceneCode: String? = null,
    /** True when the story came from `CUENTO_RESPALDO`. */
    val isFallback: Boolean = false,
    /** Exact diagnostic reason when [isFallback] is true; cleared when GENERATED. */
    val fallbackReason: String? = null,
    /** True while Miss speaks the intro or a paragraph. */
    val isSpeaking: Boolean = false,
    /** True when the child paused the narration of the current paragraph. */
    val isPaused: Boolean = false,
    /** True only while the English word of the paragraph is being pronounced. */
    val isEnglishSegmentActive: Boolean = false,
    /** HU-08: the modal that asks whether to leave the story is on screen. */
    val showExitConfirmation: Boolean = false,
) {

    val totalParagraphs: Int get() = paragraphs.size

    val currentParagraph: String get() = paragraphs.getOrElse(currentParagraphIndex) { "" }

    /** Current paragraph without the `<en>` tags, ready to be shown or read. */
    val currentParagraphText: String get() = EnglishTags.strip(currentParagraph)

    /** True when the paragraph on screen carries the English word. */
    val showEnglishFlash: Boolean get() = EnglishTags.contains(currentParagraph)

    val canGoNextParagraph: Boolean
        get() = !isGenerating && currentParagraphIndex < paragraphs.lastIndex

    val canGoPreviousParagraph: Boolean
        get() = !isGenerating && currentParagraphIndex > 0

    /**
     * Only the fourth paragraph enables «Continuar la aventura» and
     * «Terminar historia» (RF-15, HU-07).
     */
    val isLastParagraph: Boolean
        get() = !isGenerating &&
            paragraphs.size == PARAGRAPH_COUNT &&
            currentParagraphIndex == paragraphs.lastIndex

    /**
     * RF-15: «Terminar historia» and «Continuar la aventura» only react at the
     * end of the fourth paragraph and after Miss has finished speaking.
     */
    val actionsEnabled: Boolean get() = isLastParagraph && !isSpeaking

    companion object {
        const val PARAGRAPH_COUNT = 4
    }
}

/**
 * One-shot effects the screen has to perform; navigation lives outside the
 * state so a recomposition never pops the back stack twice.
 */
sealed interface StorytellerEvent {
    /** HU-08: «Volver a elegir» (or Back on the final screen) leaves the story. */
    data object ExitToCreator : StorytellerEvent
}

/**
 * Storyteller state: resolves the ids of the route against `canon.json`, links
 * each character and the scene to its packaged image, asks [StoryEngine] for a
 * new story, narrates it with [StoryNarrator] and chains continuations with
 * `cuento_padre_id`.
 */
class StorytellerViewModel(
    private val resources: StorytellerResources,
    private val storyEngine: StoryEngine,
    private val storyNarrator: StoryNarrator,
    private val mainId: String?,
    private val companionId: String?,
    private val endingId: String?,
    private val initialSceneId: String?,
    private val random: Random = Random.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StorytellerUiState())
    val uiState: StateFlow<StorytellerUiState> = _uiState.asStateFlow()

    private val _events = Channel<StorytellerEvent>(Channel.BUFFERED)
    val events: Flow<StorytellerEvent> = _events.receiveAsFlow()

    private var canon: Canon? = null
    private var slots: List<LibrarySlot> = emptyList()
    private var images: Map<String, LibraryImageSource> = emptyMap()
    private var currentSceneId: String? = initialSceneId
    private var generationJob: Job? = null

    /** Choices of the story on screen, to replay the greeting after a pause. */
    private var lastChoices: StoryChoices? = null
    /** Guards the back stack against a second exit while the screen pops. */
    private var exitNavigationSent = false

    /** The intro greeting finished (or was skipped). */
    private var introFinished = false
    /** The four paragraphs are already in the state. */
    private var storyReady = false
    /** Paragraph narration has begun; avoids narrating twice after the intro. */
    private var narrationStarted = false
    /** The four paragraphs are really on screen, not behind the loading card. */
    private var storyVisible = false

    /** Absolute index inside the paragraph the engine is pronouncing. */
    private var lastSpokenCharIndex = 0
    /** Where the next resume starts, a few words before [lastSpokenCharIndex]. */
    private var resumeCharIndex = 0
    /** False when the device never reports `onRangeStart`; then resume from 0. */
    private var rangeCallbackReceived = false

    init {
        viewModelScope.launch {
            storyNarrator.isSpeaking.collect { speaking ->
                _uiState.value = _uiState.value.copy(isSpeaking = speaking)
            }
        }
        load()
    }

    /** Moves to the next paragraph and reads it; ignored on the fourth. */
    fun nextParagraph() {
        val state = _uiState.value
        if (!state.canGoNextParagraph) return
        moveToParagraph(state.currentParagraphIndex + 1)
    }

    /** Moves back one paragraph and reads it; ignored on the first. */
    fun previousParagraph() {
        val state = _uiState.value
        if (!state.canGoPreviousParagraph) return
        moveToParagraph(state.currentParagraphIndex - 1)
    }

    /** Miss tap: stops whatever is playing and reads the paragraph again. */
    fun repeatParagraph() {
        val state = _uiState.value
        if (state.isGenerating || state.paragraphs.isEmpty()) return
        storyNarrator.stop()
        resetNarrationPosition()
        _uiState.value = _uiState.value.copy(
            isPaused = false,
            isEnglishSegmentActive = false,
        )
        narrateCurrentParagraph()
    }

    /** Wave tap while Miss is speaking: silence until the child asks again. */
    fun stopNarration() {
        storyNarrator.stop()
        resetNarrationPosition()
        _uiState.value = _uiState.value.copy(
            isPaused = false,
            isEnglishSegmentActive = false,
        )
    }

    /**
     * Pause / resume of the paragraph narration.
     *
     * Pausing only stops the engine: the paragraph index does not move and the
     * end-of-story callback never fires. Resuming speaks the paragraph from a
     * few words before the last position reported by the engine, so the child
     * recovers the sentence context. When nothing is playing (the fourth
     * paragraph already ended) the same button replays the current paragraph.
     */
    fun togglePause() {
        val state = _uiState.value
        if (state.isGenerating || state.paragraphs.isEmpty()) return

        when {
            state.isPaused -> resumeNarration()
            state.isSpeaking -> pauseNarration()
            else -> {
                resetNarrationPosition()
                _uiState.value = _uiState.value.copy(
                    isPaused = false,
                    isEnglishSegmentActive = false,
                )
                narrateCurrentParagraph()
            }
        }
    }

    private fun pauseNarration() {
        val state = _uiState.value
        storyNarrator.stop()

        // Paused during the greeting: skip it so resuming goes to the story.
        if (!narrationStarted) introFinished = true

        resumeCharIndex = if (rangeCallbackReceived) {
            resumeIndexFor(state.currentParagraph, lastSpokenCharIndex)
        } else {
            0
        }
        _uiState.value = _uiState.value.copy(
            isPaused = true,
            isEnglishSegmentActive = false,
        )
    }

    private fun resumeNarration() {
        val state = _uiState.value
        if (state.paragraphs.isEmpty()) return
        val from = resumeCharIndex.coerceIn(0, state.currentParagraph.length)

        _uiState.value = state.copy(
            isPaused = false,
            isEnglishSegmentActive = false,
        )
        narrateCurrentParagraph(fromCharIndex = from)
    }

    /** HU-13: applies `AJUSTES.velocidad_narracion` to the speech engine. */
    fun setNarrationRate(rate: Float) {
        storyNarrator.setSpeechRate(rate)
    }

    /**
     * The screen confirms that the story is visible (the loading card is gone).
     *
     * Paragraph narration waits for this signal, so it never starts while Miss
     * is still covering the frame with the loading card.
     */
    fun onStoryVisible() {
        if (storyVisible) return
        storyVisible = true
        maybeNarrate()
    }

    /**
     * HU-08: `<` and the system Back go through here.
     *
     * While the story is still going, the narration pauses and the confirmation
     * modal appears; on the final screen (or after an error) there is nothing
     * to lose, so it leaves directly. A second Back closes the modal and
     * continues, which is the least destructive choice for a child.
     */
    fun onBackRequested() {
        val state = _uiState.value
        if (state.showExitConfirmation) {
            dismissExitConfirmation()
            return
        }

        storyNarrator.stop()
        if (state.error != null ||
            (state.isLastParagraph && !state.isSpeaking && !state.isPaused)
        ) {
            navigateToCreator()
            return
        }

        _uiState.value = state.copy(
            showExitConfirmation = true,
            isEnglishSegmentActive = false,
        )
    }

    /** «Seguir escuchando»: closes the modal and picks the narration back up. */
    fun dismissExitConfirmation() {
        val state = _uiState.value
        if (!state.showExitConfirmation) return

        _uiState.value = state.copy(
            showExitConfirmation = false,
            isEnglishSegmentActive = false,
        )

        // Opening «Regresar» while paused must not resume the narration.
        if (state.isPaused) return

        if (state.isGenerating || state.paragraphs.isEmpty() || !introFinished) {
            lastChoices?.let { speakIntro(it) }
        } else {
            narrateCurrentParagraph()
        }
    }

    /** «Volver a elegir»: silences Miss and leaves for [StorytellerEvent]. */
    fun confirmExitToCreator() {
        if (!_uiState.value.showExitConfirmation) return

        storyNarrator.stop()
        _uiState.value = _uiState.value.copy(
            showExitConfirmation = false,
            isEnglishSegmentActive = false,
        )
        navigateToCreator()
    }

    private fun navigateToCreator() {
        if (exitNavigationSent) return
        exitNavigationSent = true
        _events.trySend(StorytellerEvent.ExitToCreator)
    }

    /**
     * «Continuar la aventura»: only at the end of the fourth paragraph.
     *
     * Keeps the pair of characters and moves to `transicion_destino`; when the
     * stored code is not a scene of the canon, a random different scene is used.
     * The new story stores the current one as `cuento_padre_id` (RF-16).
     */
    fun continueAdventure() {
        val state = _uiState.value
        if (!state.actionsEnabled) return

        val previousStoryId = state.storyId ?: return
        val loadedCanon = canon ?: return
        val sceneIds = loadedCanon.scenes.map { it.id }
        val targetScene = state.nextSceneCode?.takeIf { it in sceneIds }
            ?: StoryRandomizer.nextScene(
                currentId = state.scene?.id ?: currentSceneId,
                scenes = sceneIds,
                random = random,
            )
            ?: return

        val choices = StoryChoices(
            characterIds = listOfNotNull(
                state.main?.character?.id,
                state.companion?.character?.id,
            ),
            sceneId = targetScene,
            endingId = state.ending?.id ?: endingId,
        )
        val continuation = StoryContinuation(
            previousStoryId = previousStoryId,
            summary = EnglishTags.strip(state.summary),
            transitionOrigin = state.scene?.name.orEmpty(),
            previousHook = PromptBuilder.compactHook(state.paragraphs.lastOrNull().orEmpty()),
        )

        generate(choices, continuation)
    }

    private fun load() {
        viewModelScope.launch {
            val assets = withContext(ioDispatcher) {
                runCatching { resources.load() }.getOrNull()
            }

            if (assets == null) {
                _uiState.value = StorytellerUiState(loading = false, error = ERROR_MESSAGE)
                return@launch
            }

            canon = assets.canon
            slots = assets.slots
            images = assets.images

            val choices = StoryRandomizer.complete(
                current = StoryChoices(
                    characterIds = listOfNotNull(mainId, companionId),
                    sceneId = initialSceneId,
                    endingId = endingId,
                ),
                characters = assets.canon.characters.map { it.id },
                scenes = assets.canon.scenes.map { it.id },
                endings = assets.canon.endings.map { it.id },
                random = random,
            )
            currentSceneId = choices.sceneId
            publish(choices, isGenerating = true)
            generate(choices, continuation = null)
        }
    }

    private fun generate(choices: StoryChoices, continuation: StoryContinuation?) {
        generationJob?.cancel()
        storyNarrator.stop()
        storyReady = false
        introFinished = false
        narrationStarted = false
        storyVisible = false
        resetNarrationPosition()
        lastChoices = choices
        exitNavigationSent = false
        _uiState.value = _uiState.value.copy(
            isGenerating = true,
            error = null,
            isPaused = false,
            isEnglishSegmentActive = false,
            showExitConfirmation = false,
        )
        speakIntro(choices)

        generationJob = viewModelScope.launch {
            val result = try {
                storyEngine.generateStory(choices, continuation)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                null
            }

            if (result == null) {
                storyNarrator.stop()
                storyReady = false
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    error = ERROR_MESSAGE,
                    isEnglishSegmentActive = false,
                    showExitConfirmation = false,
                )
                return@launch
            }

            publish(result)
        }
    }

    /**
     * Warm greeting that covers the model latency. If the story is ready before
     * the greeting ends, [maybeNarrate] waits for [onFinished].
     */
    private fun speakIntro(choices: StoryChoices) {
        val main = characterOf(choices.characterIds.getOrNull(0))
        val companion = characterOf(choices.characterIds.getOrNull(1))

        val mainName = main?.character?.let { it.fullName.ifBlank { it.displayName } }.orEmpty()
        val companionName =
            companion?.character?.let { it.fullName.ifBlank { it.displayName } }.orEmpty()

        storyNarrator.speakIntro(
            mainName = mainName,
            companionName = companionName,
        ) {
            introFinished = true
            maybeNarrate()
        }
    }

    private fun maybeNarrate() {
        if (_uiState.value.isPaused) return
        if (!storyReady || !introFinished || narrationStarted || !storyVisible) return
        narrateCurrentParagraph()
    }

    /**
     * Reads the paragraph on screen from [fromCharIndex]; callbacks of other
     * paragraphs are ignored. The narrator reports the absolute character the
     * engine is pronouncing so a pause can resume inside the same paragraph.
     */
    private fun narrateCurrentParagraph(fromCharIndex: Int = 0) {
        val state = _uiState.value
        if (state.isGenerating) return
        val rawParagraph = state.currentParagraph
        if (rawParagraph.isBlank()) return

        val start = fromCharIndex.coerceIn(0, rawParagraph.length)
        narrationStarted = true
        lastSpokenCharIndex = start
        if (start == 0) {
            resumeCharIndex = 0
            rangeCallbackReceived = false
        }
        val storyId = state.storyId
        val index = state.currentParagraphIndex
        _uiState.value = state.copy(isEnglishSegmentActive = false)

        storyNarrator.speakParagraph(
            rawParagraph = rawParagraph,
            startCharIndex = start,
            onCharSpoken = { absolute ->
                if (isCurrentParagraph(storyId, index)) {
                    lastSpokenCharIndex = absolute
                    rangeCallbackReceived = true
                }
            },
            onEnglishWordSpoken = { active ->
                if (isCurrentParagraph(storyId, index)) {
                    _uiState.value = _uiState.value.copy(isEnglishSegmentActive = active)
                }
            },
            onParagraphFinished = {
                if (isCurrentParagraph(storyId, index)) onParagraphNarrated(index)
            },
        )
    }

    private fun onParagraphNarrated(index: Int) {
        _uiState.value = _uiState.value.copy(isEnglishSegmentActive = false)
        val state = _uiState.value
        if (index >= state.paragraphs.lastIndex) return

        resetNarrationPosition()
        _uiState.value = state.copy(
            currentParagraphIndex = index + 1,
            isPaused = false,
        )
        narrateCurrentParagraph()
    }

    private fun moveToParagraph(index: Int) {
        storyNarrator.stop()
        resetNarrationPosition()
        _uiState.value = _uiState.value.copy(
            currentParagraphIndex = index,
            isPaused = false,
            isEnglishSegmentActive = false,
        )
        if (!_uiState.value.isGenerating) narrateCurrentParagraph()
    }

    private fun isCurrentParagraph(storyId: Int?, index: Int): Boolean {
        val state = _uiState.value
        return state.storyId == storyId && state.currentParagraphIndex == index
    }

    /** Paragraph changes and new stories always start from the beginning. */
    private fun resetNarrationPosition() {
        lastSpokenCharIndex = 0
        resumeCharIndex = 0
        rangeCallbackReceived = false
    }

    /**
     * Rewinds up to three complete words before [spokenIndex], never before the
     * start of the current sentence (or paragraph). The result always points at
     * a spoken word, and starts at the opening `<en>` tag when the word is the
     * English one, so the voice switch is preserved.
     */
    private fun resumeIndexFor(paragraph: String, spokenIndex: Int): Int {
        val limit = spokenIndex.coerceIn(0, paragraph.length)
        if (limit == 0) return 0

        val starts = wordStartsOutsideTags(paragraph)
        if (starts.isEmpty()) return 0

        val currentWord = starts.indexOfLast { it <= limit }.coerceAtLeast(0)
        var target = starts[(currentWord - RESUME_WORDS_BACK).coerceAtLeast(0)]

        val sentenceStart = sentenceStartBefore(paragraph, limit)
        if (target < sentenceStart) {
            target = starts.firstOrNull { it >= sentenceStart } ?: target
        }
        return protectEnglishTag(paragraph, target).coerceIn(0, paragraph.length)
    }

    /** Start index of every word that the narrator can actually pronounce. */
    private fun wordStartsOutsideTags(paragraph: String): List<Int> {
        val starts = mutableListOf<Int>()
        var inTag = false
        var inWord = false
        for (i in paragraph.indices) {
            val char = paragraph[i]
            when {
                char == '<' -> {
                    inTag = true
                    inWord = false
                }

                char == '>' -> {
                    inTag = false
                    inWord = false
                }

                inTag -> Unit

                char.isLetterOrDigit() -> {
                    if (!inWord) {
                        starts += i
                        inWord = true
                    }
                }

                else -> inWord = false
            }
        }
        return starts
    }

    /** A resume inside `<en>word</en>` must include the tag to sound English. */
    private fun protectEnglishTag(paragraph: String, index: Int): Int {
        for (match in EnglishTags.pattern.findAll(paragraph)) {
            if (index in (match.range.first + 1)..match.range.last) {
                return match.range.first
            }
        }
        return index
    }

    private fun sentenceStartBefore(text: String, limit: Int): Int {
        for (i in (limit - 1) downTo 0) {
            if (text[i] in SENTENCE_ENDINGS) {
                var start = i + 1
                while (start < limit && text[start].isWhitespace()) start++
                return start
            }
        }
        return 0
    }

    override fun onCleared() {
        super.onCleared()
        storyNarrator.stop()
        storyNarrator.shutdown()
    }

    /** First paint: the chosen pair and scene while the story is written. */
    private fun publish(choices: StoryChoices, isGenerating: Boolean) {
        val loadedCanon = canon ?: return
        val scene = loadedCanon.scenes.firstOrNull { it.id == choices.sceneId }

        resetNarrationPosition()
        _uiState.value = StorytellerUiState(
            loading = false,
            isGenerating = isGenerating,
            main = characterOf(choices.characterIds.getOrNull(0)),
            companion = characterOf(choices.characterIds.getOrNull(1)),
            scene = scene,
            sceneImage = scene?.let { imageFor(SlotKind.SCENE, it.id) },
            ending = loadedCanon.endings.firstOrNull { it.id == choices.endingId },
            isSpeaking = storyNarrator.isSpeaking.value,
        )
    }

    /** The story is ready: four paragraphs, the word and the next scene. */
    private fun publish(result: StoryResult) {
        val loadedCanon = canon ?: return
        val scene = loadedCanon.scenes.firstOrNull { it.id == result.sceneCode }
        currentSceneId = scene?.id ?: currentSceneId

        val isFallback = result.status == StoryRepository.STATUS_FALLBACK
        resetNarrationPosition()
        _uiState.value = _uiState.value.copy(
            loading = false,
            isGenerating = false,
            main = characterOf(result.mainCharacterCode) ?: _uiState.value.main,
            companion = characterOf(result.companionCharacterCode) ?: _uiState.value.companion,
            scene = scene ?: _uiState.value.scene,
            sceneImage = scene?.let { imageFor(SlotKind.SCENE, it.id) },
            ending = loadedCanon.endings.firstOrNull { it.id == result.toneCode }
                ?: _uiState.value.ending,
            error = null,
            storyId = result.storyId,
            parentStoryId = result.parentStoryId,
            paragraphs = result.paragraphs,
            currentParagraphIndex = 0,
            targetEnglishWord = result.englishWord.orEmpty(),
            spanishGloss = result.spanishGloss.orEmpty(),
            summary = result.summary,
            nextSceneCode = result.transitionTargetSceneCode,
            isFallback = isFallback,
            fallbackReason = if (isFallback) result.fallbackReason else null,
            isPaused = false,
            isEnglishSegmentActive = false,
        )

        storyReady = true
        maybeNarrate()
    }

    private fun characterOf(id: String?): ComposedCharacter? {
        val character = canon?.characters?.firstOrNull { it.id == id } ?: return null
        return ComposedCharacter(character, imageFor(SlotKind.CHARACTER, character.id))
    }

    private fun imageFor(kind: SlotKind, id: String): LibraryImageSource? {
        val slot = slots.firstOrNull { it.kind == kind && it.id == id } ?: return null
        return images[slot.fileName]
    }

    private companion object {
        const val ERROR_MESSAGE = "No se pudo preparar el cuento."

        /** How many whole words the resume rewinds for natural context. */
        const val RESUME_WORDS_BACK = 3

        val SENTENCE_ENDINGS = charArrayOf('.', '!', '?', '…')
    }
}
