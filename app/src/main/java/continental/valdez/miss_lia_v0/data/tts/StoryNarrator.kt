package continental.valdez.miss_lia_v0.data.tts

import kotlinx.coroutines.flow.StateFlow

/**
 * Greeting spoken before the story starts. It deliberately omits the scene:
 * the narration introduces the characters and the adventure, nothing else.
 */
fun introGreeting(mainName: String, companionName: String): String =
    if (companionName.isBlank()) {
        "Y ahora vamos a acompañar a $mainName a una fascinante aventura."
    } else {
        "Y ahora vamos a acompañar a $mainName y $companionName a una fascinante aventura."
    }

/**
 * Speaks the story with the on-device speech engine.
 *
 * An interface so [continental.valdez.miss_lia_v0.ui.storyteller.StorytellerViewModel]
 * can run its JVM tests with a deterministic fake instead of Android TTS.
 */
interface StoryNarrator {

    /** True while the intro or a paragraph is being pronounced. */
    val isSpeaking: StateFlow<Boolean>

    /**
     * Applies the parental speed of `AJUSTES.velocidad_narracion` (0.75, 1.0 or
     * 1.25) to every segment spoken from now on.
     */
    fun setSpeechRate(multiplier: Float)

    /**
     * Warm Spanish greeting played while the model writes the story, so the
     * wait is covered by Miss's voice. It names the characters only.
     */
    fun speakIntro(
        mainName: String,
        companionName: String,
        onFinished: () -> Unit = {},
    )

    /**
     * Reads one paragraph in order, optionally starting at [startCharIndex]
     * (used to resume after a pause).
     *
     * [onCharSpoken] receives the absolute index inside [rawParagraph] of the
     * text the engine is currently pronouncing; the screen uses it to rewind a
     * few words when the child pauses. Engines that never report ranges simply
     * do not call it, and the caller resumes from 0.
     * [onEnglishWordSpoken] receives `true` when the English segment starts and
     * `false` when it ends; [onParagraphFinished] fires after the last segment.
     */
    fun speakParagraph(
        rawParagraph: String,
        startCharIndex: Int = 0,
        onCharSpoken: (Int) -> Unit = {},
        onEnglishWordSpoken: (Boolean) -> Unit,
        onParagraphFinished: () -> Unit,
    )

    /** Stops the current utterance and discards the rest of the paragraph. */
    fun stop()

    /** Releases the engine; the instance is not usable afterwards. */
    fun shutdown()
}
