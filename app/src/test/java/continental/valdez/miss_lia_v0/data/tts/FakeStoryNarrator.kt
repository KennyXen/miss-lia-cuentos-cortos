package continental.valdez.miss_lia_v0.data.tts

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Deterministic [StoryNarrator] for the JVM tests.
 *
 * It records what the ViewModel asked and lets the test decide when the intro,
 * the English word or a paragraph «finish», so the whole narration flow runs
 * with the virtual clock and without the Android speech engine.
 */
class FakeStoryNarrator : StoryNarrator {

    data class Intro(
        val mainName: String,
        val companionName: String,
        val sceneName: String,
    )

    private val _isSpeaking = MutableStateFlow(false)
    override val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    val intros = mutableListOf<Intro>()
    val spokenParagraphs = mutableListOf<String>()
    val speechRates = mutableListOf<Float>()
    var stopCount = 0
        private set
    var shutdownCount = 0
        private set

    private var introFinished: (() -> Unit)? = null
    private var charSpoken: ((Int) -> Unit)? = null
    private var englishWordSpoken: ((Boolean) -> Unit)? = null
    private var paragraphFinished: (() -> Unit)? = null

    val lastIntro: Intro? get() = intros.lastOrNull()

    /** Last absolute character reported, or null if the fake never reported one. */
    var lastCharSpoken: Int? = null
        private set

    override fun speakIntro(
        mainName: String,
        companionName: String,
        sceneName: String,
        onFinished: () -> Unit,
    ) {
        intros += Intro(mainName, companionName, sceneName)
        introFinished = onFinished
        _isSpeaking.value = true
    }

    override fun speakParagraph(
        rawParagraph: String,
        startCharIndex: Int,
        onCharSpoken: (Int) -> Unit,
        onEnglishWordSpoken: (Boolean) -> Unit,
        onParagraphFinished: () -> Unit,
    ) {
        spokenParagraphs += rawParagraph.substring(startCharIndex.coerceIn(0, rawParagraph.length))
        charSpoken = onCharSpoken
        englishWordSpoken = onEnglishWordSpoken
        paragraphFinished = onParagraphFinished
        _isSpeaking.value = true
    }

    override fun stop() {
        stopCount++
        introFinished = null
        charSpoken = null
        englishWordSpoken = null
        paragraphFinished = null
        _isSpeaking.value = false
    }

    override fun setSpeechRate(multiplier: Float) {
        speechRates += multiplier
    }

    override fun shutdown() {
        shutdownCount++
        stop()
    }

    /** Ends the greeting so the ViewModel can narrate the first paragraph. */
    fun finishIntro() {
        val callback = introFinished ?: return
        introFinished = null
        _isSpeaking.value = false
        callback()
    }

    /** Emits the start (`true`) or the end (`false`) of the English segment. */
    fun emitEnglish(active: Boolean) {
        englishWordSpoken?.invoke(active)
    }

    /** Ends the paragraph currently being read. */
    fun finishParagraph() {
        val callback = paragraphFinished ?: return
        paragraphFinished = null
        englishWordSpoken = null
        _isSpeaking.value = false
        callback()
    }
}
