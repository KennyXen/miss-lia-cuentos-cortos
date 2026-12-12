package continental.valdez.miss_lia_v0.ui.storyteller

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import continental.valdez.miss_lia_v0.data.canon.Canon
import continental.valdez.miss_lia_v0.data.canon.CanonCharacter
import continental.valdez.miss_lia_v0.data.canon.CanonEnding
import continental.valdez.miss_lia_v0.data.canon.CanonScene
import continental.valdez.miss_lia_v0.data.creator.StoryChoices
import continental.valdez.miss_lia_v0.data.story.StoryContinuation
import continental.valdez.miss_lia_v0.data.story.StoryEngine
import continental.valdez.miss_lia_v0.data.story.StoryRepository
import continental.valdez.miss_lia_v0.data.story.StoryResult
import continental.valdez.miss_lia_v0.data.tts.FakeStoryNarrator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.random.Random

/**
 * JVM tests of [StorytellerViewModel]: four paragraphs, movement between them,
 * `<en>` handling, the chained continuation and the narration flow.
 *
 * The canon is fixed, [RecordingEngine] answers without Room or the model and
 * [FakeStoryNarrator] decides when each utterance ends, so the whole flow runs
 * with a virtual clock.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StorytellerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val canon = Canon(
        characters = listOf(
            CanonCharacter(id = "zorro", displayName = "Nico", species = "zorro"),
            CanonCharacter(id = "buho", displayName = "Lúa", species = "búho"),
        ),
        scenes = listOf(
            CanonScene(
                id = "bosque",
                name = "Bosque",
                canonicalName = "el bosque de los árboles altos",
            ),
            CanonScene(id = "playa", name = "Playa"),
            CanonScene(id = "cueva", name = "Cueva"),
        ),
        endings = listOf(
            CanonEnding(id = "feliz", name = "Feliz", icon = "ic_sun"),
        ),
    )

    private val fourParagraphs = listOf(
        "Nico encontró un <en>sun</en> en el bosque.",
        "Lúa lo miró con curiosidad.",
        "Los dos amigos siguieron el camino.",
        "Y el sol brilló para siempre.",
    )

    private fun viewModel(
        engine: StoryEngine,
        narrator: FakeStoryNarrator = FakeStoryNarrator(),
    ): StorytellerViewModel =
        StorytellerViewModel(
            resources = { StorytellerAssets(canon = canon) },
            storyEngine = engine,
            storyNarrator = narrator,
            mainId = "zorro",
            companionId = "buho",
            endingId = "feliz",
            initialSceneId = "bosque",
            random = Random(0),
            ioDispatcher = mainDispatcherRule.dispatcher,
        )

    @Test
    fun `loads the four paragraphs of a new story`() = runTest {
        val engine = RecordingEngine(generated(paragraphs = fourParagraphs))
        val vm = viewModel(engine)

        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(4, state.paragraphs.size)
        assertEquals(4, state.totalParagraphs)
        assertEquals(0, state.currentParagraphIndex)
        assertEquals(1, state.storyId)
        assertNull(state.parentStoryId)
        assertEquals("sun", state.targetEnglishWord)
        assertEquals("sol", state.spanishGloss)
        assertFalse(state.isFallback)
        assertFalse(state.isGenerating)
        assertFalse(state.loading)
        assertNull(state.error)
        assertEquals(1, engine.calls.size)
        assertNull(engine.calls.single().continuation)
        assertEquals(
            StoryChoices(
                characterIds = listOf("zorro", "buho"),
                sceneId = "bosque",
                endingId = "feliz",
            ),
            engine.calls.single().choices,
        )
    }

    @Test
    fun `marks a fallback story and exposes fallbackReason until a generated story arrives`() = runTest {
        val engine = RecordingEngine(
            generated(
                storyId = 1,
                paragraphs = fourParagraphs,
                status = StoryRepository.STATUS_FALLBACK,
                englishWord = null,
                spanishGloss = null,
                fallbackReason = "validador rechazó la respuesta: la transición no usa ->",
            ),
            generated(
                storyId = 2,
                paragraphs = fourParagraphs,
                status = StoryRepository.STATUS_GENERATED,
                sceneCode = "playa",
                fallbackReason = "residual",
            ),
        )
        val narrator = FakeStoryNarrator()
        val vm = viewModel(engine, narrator)

        advanceUntilIdle()

        assertTrue(vm.uiState.value.isFallback)
        assertEquals(
            "validador rechazó la respuesta: la transición no usa ->",
            vm.uiState.value.fallbackReason,
        )
        assertEquals("", vm.uiState.value.targetEnglishWord)
        assertEquals("", vm.uiState.value.spanishGloss)

        repeat(3) { vm.nextParagraph() }
        narrator.finishParagraph()
        advanceUntilIdle()
        vm.continueAdventure()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isFallback)
        assertNull(vm.uiState.value.fallbackReason)
    }

    @Test
    fun `moves from the first paragraph to the fourth and back`() = runTest {
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)))
        advanceUntilIdle()

        repeat(3) { vm.nextParagraph() }
        assertEquals(3, vm.uiState.value.currentParagraphIndex)
        assertTrue(vm.uiState.value.isLastParagraph)

        // The fourth is the last one: the extra call does nothing.
        vm.nextParagraph()
        assertEquals(3, vm.uiState.value.currentParagraphIndex)

        vm.previousParagraph()
        assertEquals(2, vm.uiState.value.currentParagraphIndex)
        assertFalse(vm.uiState.value.isLastParagraph)

        repeat(2) { vm.previousParagraph() }
        assertEquals(0, vm.uiState.value.currentParagraphIndex)
        vm.previousParagraph()
        assertEquals(0, vm.uiState.value.currentParagraphIndex)
    }

    @Test
    fun `strips the tags and exposes the English word only in its paragraph`() = runTest {
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showEnglishFlash)
        assertEquals("Nico encontró un sun en el bosque.", vm.uiState.value.currentParagraphText)
        assertFalse(vm.uiState.value.currentParagraphText.contains("<en>"))

        vm.nextParagraph()

        assertFalse(vm.uiState.value.showEnglishFlash)
        assertEquals("Lúa lo miró con curiosidad.", vm.uiState.value.currentParagraphText)
    }

    @Test
    fun `actions are enabled only on the last paragraph`() = runTest {
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)))
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLastParagraph)
        repeat(2) { vm.nextParagraph() }
        assertFalse(vm.uiState.value.isLastParagraph)
        vm.nextParagraph()
        assertTrue(vm.uiState.value.isLastParagraph)
    }

    @Test
    fun `continuing chains the parent and moves to the transition scene`() = runTest {
        val multiSentenceLastParagraph =
            "Primero guardaron las hojas bajo el <en>sun</en> tibio. Luego se despidieron y caminaron contentos hacia la playa."
        val engine = RecordingEngine(
            generated(
                storyId = 7,
                paragraphs = fourParagraphs.take(3) + multiSentenceLastParagraph,
                transitionTarget = "playa",
                summary = "resumen del cuento con <en>sun</en>",
            ),
            generated(
                storyId = 8,
                paragraphs = listOf("Uno.", "Dos.", "Tres.", "Cuatro."),
                sceneCode = "playa",
                transitionTarget = "cueva",
            ),
        )
        val narrator = FakeStoryNarrator()
        val vm = viewModel(engine, narrator)
        advanceUntilIdle()

        repeat(3) { vm.nextParagraph() }
        narrator.finishParagraph()
        advanceUntilIdle()
        vm.continueAdventure()
        advanceUntilIdle()

        assertEquals(2, engine.calls.size)
        assertEquals(2, narrator.intros.size)
        val continuationCall = engine.calls[1]
        assertEquals(listOf("zorro", "buho"), continuationCall.choices.characterIds)
        assertEquals("playa", continuationCall.choices.sceneId)
        assertEquals("feliz", continuationCall.choices.endingId)
        val continuation = continuationCall.continuation
        assertEquals(7, continuation?.previousStoryId)
        assertEquals("resumen del cuento con sun", continuation?.summary)
        assertEquals("Bosque", continuation?.transitionOrigin)
        assertEquals(
            "Luego se despidieron y caminaron contentos hacia la playa.",
            continuation?.previousHook,
        )

        val state = vm.uiState.value
        assertEquals(8, state.storyId)
        assertEquals(7, state.parentStoryId)
        assertEquals(0, state.currentParagraphIndex)
        assertEquals(4, state.paragraphs.size)
        assertEquals("Cueva", state.nextSceneCode?.let { code -> canon.scenes.first { it.id == code }.name })
        assertFalse(state.isLastParagraph)
    }

    @Test
    fun `continuing with an unknown transition picks another scene of the canon`() = runTest {
        val engine = RecordingEngine(
            generated(storyId = 1, paragraphs = fourParagraphs, transitionTarget = "marte"),
            generated(storyId = 2, paragraphs = fourParagraphs, sceneCode = "cueva"),
        )
        val narrator = FakeStoryNarrator()
        val vm = viewModel(engine, narrator)
        advanceUntilIdle()

        repeat(3) { vm.nextParagraph() }
        narrator.finishParagraph()
        advanceUntilIdle()
        vm.continueAdventure()
        advanceUntilIdle()

        val chosen = engine.calls[1].choices.sceneId
        assertTrue(chosen in listOf("playa", "cueva"))
        assertTrue(chosen != "bosque")
    }

    @Test
    fun `continuing before the last paragraph does nothing`() = runTest {
        val engine = RecordingEngine(generated(paragraphs = fourParagraphs))
        val vm = viewModel(engine)
        advanceUntilIdle()

        vm.nextParagraph()
        vm.continueAdventure()
        advanceUntilIdle()

        assertEquals(1, engine.calls.size)
        assertEquals(1, vm.uiState.value.storyId)
    }

    @Test
    fun `an engine failure shows the friendly error and no story`() = runTest {
        val engine = RecordingEngine(failure = IllegalStateException("boom"))
        val vm = viewModel(engine)

        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.loading)
        assertFalse(state.isGenerating)
        assertNull(state.storyId)
        assertTrue(state.paragraphs.isEmpty())
        assertTrue(state.error != null)
    }

    @Test
    fun `speaks the intro and waits for it before narrating`() = runTest {
        val narrator = FakeStoryNarrator()
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)), narrator)

        advanceUntilIdle()

        // The screen confirms the loading card is gone before the narration starts.
        vm.onStoryVisible()

        assertEquals(1, narrator.intros.size)
        assertEquals(
            FakeStoryNarrator.Intro(
                mainName = "Nico",
                companionName = "Lúa",
            ),
            narrator.lastIntro,
        )
        assertTrue(narrator.spokenParagraphs.isEmpty())
        assertTrue(vm.uiState.value.isSpeaking)

        narrator.finishIntro()
        advanceUntilIdle()

        assertEquals(listOf(fourParagraphs[0]), narrator.spokenParagraphs)
        assertEquals(0, vm.uiState.value.currentParagraphIndex)
        assertTrue(vm.uiState.value.isSpeaking)
    }

    @Test
    fun `advances from paragraph 0 to 3 as each narration finishes`() = runTest {
        val narrator = FakeStoryNarrator()
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)), narrator)
        advanceUntilIdle()
        vm.onStoryVisible()
        narrator.finishIntro()
        advanceUntilIdle()

        for (expected in 1..3) {
            narrator.finishParagraph()
            advanceUntilIdle()
            assertEquals(expected, vm.uiState.value.currentParagraphIndex)
        }

        assertEquals(4, narrator.spokenParagraphs.size)
        assertEquals(fourParagraphs[3], narrator.spokenParagraphs.last())
        assertTrue(vm.uiState.value.isLastParagraph)

        // The fourth paragraph does not advance any further.
        narrator.finishParagraph()
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.currentParagraphIndex)
        assertFalse(vm.uiState.value.isSpeaking)
    }

    @Test
    fun `keeps the action cards disabled while the last paragraph is read`() = runTest {
        val engine = RecordingEngine(generated(paragraphs = fourParagraphs))
        val narrator = FakeStoryNarrator()
        val vm = viewModel(engine, narrator)
        advanceUntilIdle()
        vm.onStoryVisible()
        narrator.finishIntro()
        advanceUntilIdle()

        repeat(3) {
            narrator.finishParagraph()
            advanceUntilIdle()
        }

        val speaking = vm.uiState.value
        assertEquals(3, speaking.currentParagraphIndex)
        assertTrue(speaking.isLastParagraph)
        assertTrue(speaking.isSpeaking)
        assertFalse(speaking.actionsEnabled)

        vm.continueAdventure()
        advanceUntilIdle()
        assertEquals(1, engine.calls.size)

        narrator.finishParagraph()
        advanceUntilIdle()

        val idle = vm.uiState.value
        assertFalse(idle.isSpeaking)
        assertTrue(idle.actionsEnabled)
    }

    @Test
    fun `marks the English segment while the word is spoken`() = runTest {
        val narrator = FakeStoryNarrator()
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)), narrator)
        advanceUntilIdle()
        vm.onStoryVisible()
        narrator.finishIntro()
        advanceUntilIdle()

        narrator.emitEnglish(true)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isEnglishSegmentActive)

        narrator.emitEnglish(false)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isEnglishSegmentActive)
    }

    @Test
    fun `Miss repeats the current paragraph`() = runTest {
        val narrator = FakeStoryNarrator()
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)), narrator)
        advanceUntilIdle()
        vm.onStoryVisible()
        narrator.finishIntro()
        advanceUntilIdle()

        vm.repeatParagraph()
        advanceUntilIdle()

        assertEquals(2, narrator.spokenParagraphs.size)
        assertEquals(fourParagraphs[0], narrator.spokenParagraphs.last())
        assertTrue(narrator.stopCount >= 1)
        assertEquals(0, vm.uiState.value.currentParagraphIndex)
    }

    @Test
    fun `back pauses the narration and shows the exit confirmation`() = runTest {
        val narrator = FakeStoryNarrator()
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)), narrator)
        advanceUntilIdle()
        vm.onStoryVisible()
        narrator.finishIntro()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isSpeaking)
        val stopsBefore = narrator.stopCount

        vm.onBackRequested()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.showExitConfirmation)
        assertFalse(state.isSpeaking)
        assertFalse(narrator.isSpeaking.value)
        assertTrue(narrator.stopCount > stopsBefore)
    }

    @Test
    fun `continuing to listen closes the modal and repeats the current paragraph`() = runTest {
        val narrator = FakeStoryNarrator()
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)), narrator)
        advanceUntilIdle()
        narrator.finishIntro()
        advanceUntilIdle()

        vm.onBackRequested()
        advanceUntilIdle()
        val spokenBefore = narrator.spokenParagraphs.size

        vm.dismissExitConfirmation()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.showExitConfirmation)
        assertEquals(spokenBefore + 1, narrator.spokenParagraphs.size)
        assertEquals(fourParagraphs[0], narrator.spokenParagraphs.last())
        assertTrue(narrator.isSpeaking.value)
    }

    @Test
    fun `confirming the exit stops Miss and asks the screen to go back`() = runTest {
        val narrator = FakeStoryNarrator()
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)), narrator)
        advanceUntilIdle()
        narrator.finishIntro()
        advanceUntilIdle()

        val events = mutableListOf<StorytellerEvent>()
        val collector = launch { vm.events.collect { events += it } }
        advanceUntilIdle()

        vm.onBackRequested()
        advanceUntilIdle()
        vm.confirmExitToCreator()
        advanceUntilIdle()
        collector.cancel()

        assertFalse(vm.uiState.value.showExitConfirmation)
        assertFalse(narrator.isSpeaking.value)
        assertEquals(listOf(StorytellerEvent.ExitToCreator), events)
    }

    @Test
    fun `back on the final screen leaves without the confirmation`() = runTest {
        val narrator = FakeStoryNarrator()
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)), narrator)
        advanceUntilIdle()
        vm.onStoryVisible()
        narrator.finishIntro()
        advanceUntilIdle()
        repeat(4) {
            narrator.finishParagraph()
            advanceUntilIdle()
        }
        assertTrue(vm.uiState.value.isLastParagraph)
        assertFalse(vm.uiState.value.isSpeaking)

        val events = mutableListOf<StorytellerEvent>()
        val collector = launch { vm.events.collect { events += it } }
        advanceUntilIdle()

        vm.onBackRequested()
        advanceUntilIdle()
        collector.cancel()

        assertFalse(vm.uiState.value.showExitConfirmation)
        assertEquals(listOf(StorytellerEvent.ExitToCreator), events)
    }

    @Test
    fun `clearing the view model stops and shuts the narrator down`() = runTest {
        val narrator = FakeStoryNarrator()
        val vm = viewModel(RecordingEngine(generated(paragraphs = fourParagraphs)), narrator)
        advanceUntilIdle()
        assertTrue(narrator.isSpeaking.value)

        val store = ViewModelStore()
        val provider = ViewModelProvider.create(
            store,
            viewModelFactory { initializer { vm } },
        )
        assertSame(vm, provider[StorytellerViewModel::class.java])
        store.clear()

        assertEquals(1, narrator.shutdownCount)
        assertTrue(narrator.stopCount >= 1)
        assertFalse(narrator.isSpeaking.value)
    }

    private fun generated(
        storyId: Int = 1,
        paragraphs: List<String> = fourParagraphs,
        status: String = StoryRepository.STATUS_GENERATED,
        englishWord: String? = "sun",
        spanishGloss: String? = "sol",
        sceneCode: String = "bosque",
        transitionTarget: String = "playa",
        summary: String = "resumen del cuento",
        fallbackReason: String? = null,
    ): StoryResult = StoryResult(
        storyId = storyId,
        status = status,
        paragraphs = paragraphs,
        englishWord = englishWord,
        summary = summary,
        transitionTargetSceneCode = transitionTarget,
        sceneCode = sceneCode,
        toneCode = "feliz",
        mainCharacterCode = "zorro",
        companionCharacterCode = "buho",
        spanishGloss = spanishGloss,
        parentStoryId = null,
        fallbackReason = fallbackReason,
    )

    /** Answers the queued results and records what the ViewModel asked. */
    private class RecordingEngine(
        vararg results: StoryResult,
        private val failure: Throwable? = null,
    ) : StoryEngine {

        data class Call(
            val choices: StoryChoices,
            val continuation: StoryContinuation?,
        )

        val calls = mutableListOf<Call>()
        private val queue = ArrayDeque(results.toList())

        override suspend fun generateStory(
            choices: StoryChoices,
            continuation: StoryContinuation?,
        ): StoryResult {
            calls += Call(choices, continuation)
            failure?.let { throw it }
            val answer = queue.removeFirstOrNull() ?: error("Sin resultado preparado")
            // The real repository stores `cuento_padre_id`; mirror it here.
            return answer.copy(
                parentStoryId = answer.parentStoryId ?: continuation?.previousStoryId,
            )
        }
    }
}
