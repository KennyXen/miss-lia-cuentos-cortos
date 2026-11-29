package continental.valdez.miss_lia_v0.data.tts

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * [StoryNarrator] backed by Android [TextToSpeech].
 *
 * Spanish uses `es-PE`, then `es-419`, then `es-ES`, then the device language,
 * at a slow rate for preschoolers; the English word is pronounced with
 * `Locale.US` and an even slower rate.
 *
 * The utterances are never queued inside the engine. The narrator keeps its own
 * queue of steps (speech or silence) and hands the engine one step at a time
 * with `QUEUE_FLUSH`; the next step, and the language it needs, is only chosen
 * from [UtteranceProgressListener.onDone], so the engine never switches voice
 * while a segment is still sounding. Short silences separate the English word
 * from the Spanish sentence and every paragraph from the next one, which avoids
 * clipped syllables when the voice changes between languages.
 *
 * When the device has no usable engine (or no Spanish voice) the narration is
 * simulated with reading-time pauses instead of blocking the story: the wave
 * still moves, the paragraph still advances and the child can always tap.
 */
class AndroidStoryNarrator(context: Context) : StoryNarrator {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isSpeaking = MutableStateFlow(false)
    override val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private var tts: TextToSpeech? = null
    private var initialized = false
    private var available = false
    private var released = false
    private var spanishLocale: Locale = SPANISH_CANDIDATES.first()

    /** Parental speed multiplier; the base cadence stays tuned per language. */
    private var speechRateMultiplier = 1f

    /** Increments on every request/stop; stale engine callbacks are ignored. */
    private var token = 0
    private var pending: Request? = null
    private var active: Request? = null

    /** One utterance of a request: a speech segment or a transition pause. */
    private sealed interface Step {
        data class Speech(val segment: TtsSegment, val charStart: Int) : Step
        data class Silence(val millis: Long) : Step
    }

    /**
     * One narration request (the greeting or a paragraph) with its own Kotlin
     * queue. Only the head step is handed to the engine at any moment.
     */
    private class Request(
        val token: Int,
        val steps: ArrayDeque<Step>,
        val onCharSpoken: (Int) -> Unit,
        val onEnglishWordSpoken: (Boolean) -> Unit,
        val onFinished: () -> Unit,
    ) {
        var currentStep: Step? = null
        var lastUtteranceId: String? = null
        var utteranceCount = 0
        var simulating = false
    }

    init {
        tts = runCatching { TextToSpeech(appContext) { status -> onInitialized(status) } }
            .onFailure { Log.e(TAG, "No se pudo crear TextToSpeech", it) }
            .getOrNull()
        if (tts == null) {
            initialized = true
            available = false
        }
    }

    override fun speakIntro(
        mainName: String,
        companionName: String,
        sceneName: String,
        onFinished: () -> Unit,
    ) {
        val sentence = buildString {
            append("¡Muy bien! Hoy acompañaremos a ")
            append(mainName)
            append(" y a ")
            append(companionName)
            append(" en ")
            append(sceneName)
            append(". Escuchemos qué aventura les espera.")
        }
        speak(
            steps = ArrayDeque<Step>().apply {
                addLast(Step.Speech(TtsSegment(text = sentence, isEnglish = false), charStart = 0))
                addLast(Step.Silence(INTRO_TRANSITION_MILLIS))
            },
            onCharSpoken = {},
            onEnglishWordSpoken = {},
            onFinished = onFinished,
        )
    }

    override fun speakParagraph(
        rawParagraph: String,
        startCharIndex: Int,
        onCharSpoken: (Int) -> Unit,
        onEnglishWordSpoken: (Boolean) -> Unit,
        onParagraphFinished: () -> Unit,
    ) {
        val from = startCharIndex.coerceIn(0, rawParagraph.length)
        val remaining = rawParagraph.substring(from)
        val segments = TtsSegmentParser.parseWithOffsets(remaining)
        if (segments.isEmpty()) {
            onParagraphFinished()
            return
        }
        speak(
            steps = paragraphSteps(segments, from),
            onCharSpoken = onCharSpoken,
            onEnglishWordSpoken = onEnglishWordSpoken,
            onFinished = onParagraphFinished,
        )
    }

    override fun stop() {
        mainHandler.post { stopInternal() }
    }

    override fun setSpeechRate(multiplier: Float) {
        mainHandler.post {
            speechRateMultiplier = multiplier.coerceIn(MIN_SPEECH_MULTIPLIER, MAX_SPEECH_MULTIPLIER)
        }
    }

    override fun shutdown() {
        mainHandler.post {
            stopInternal()
            released = true
            tts?.shutdown()
            tts = null
        }
    }

    /**
     * Builds the step queue of a paragraph: a short silence before and after
     * the English word (so the engine can change voice without cutting
     * syllables) and a pause at the end that separates it from the next one.
     */
    private fun paragraphSteps(
        segments: List<PlacedTtsSegment>,
        baseOffset: Int,
    ): ArrayDeque<Step> =
        ArrayDeque<Step>().apply {
            for (placed in segments) {
                val segment = placed.segment
                val charStart = baseOffset + placed.startCharIndex
                if (segment.isEnglish) {
                    addLast(Step.Silence(ENGLISH_TRANSITION_MILLIS))
                    addLast(Step.Speech(segment, charStart))
                    addLast(Step.Silence(ENGLISH_TRANSITION_MILLIS))
                } else {
                    addLast(Step.Speech(segment, charStart))
                }
            }
            addLast(Step.Silence(PARAGRAPH_TRANSITION_MILLIS))
        }

    private fun speak(
        steps: ArrayDeque<Step>,
        onCharSpoken: (Int) -> Unit,
        onEnglishWordSpoken: (Boolean) -> Unit,
        onFinished: () -> Unit,
    ) {
        mainHandler.post {
            if (released) {
                onFinished()
                return@post
            }
            token++
            pending = null
            active = null
            cancelPendingWork()
            if (available) tts?.stop()
            _isSpeaking.value = true

            val request = Request(token, steps, onCharSpoken, onEnglishWordSpoken, onFinished)
            when {
                !initialized -> pending = request
                available -> startSpeech(request)
                else -> startSimulation(request)
            }
        }
    }

    private fun onInitialized(status: Int) {
        mainHandler.post {
            if (released) return@post
            initialized = true
            available = status == TextToSpeech.SUCCESS && tts != null
            if (available) {
                available = selectSpanishLanguage()
            }
            if (available) {
                tts?.setSpeechRate(
                    NarrationSpeed.effectiveSpeechRate(SPANISH_SPEECH_RATE, speechRateMultiplier),
                )
                tts?.setOnUtteranceProgressListener(listener)
            } else {
                Log.w(TAG, "TTS no disponible (status=$status); se simula la narración")
            }

            val request = pending ?: return@post
            pending = null
            if (available) startSpeech(request) else startSimulation(request)
        }
    }

    /** `es-PE` → `es-419` → `es-ES` → device language. */
    private fun selectSpanishLanguage(): Boolean {
        val engine = tts ?: return false
        for (locale in SPANISH_CANDIDATES) {
            if (engine.setLanguage(locale).isAvailable()) {
                spanishLocale = locale
                return true
            }
        }
        val device = Locale.getDefault()
        if (engine.setLanguage(device).isAvailable()) {
            spanishLocale = device
            return true
        }
        return false
    }

    private fun Int.isAvailable(): Boolean =
        this != TextToSpeech.LANG_MISSING_DATA && this != TextToSpeech.LANG_NOT_SUPPORTED

    private fun startSpeech(request: Request) {
        active = request
        playNextStep(request)
    }

    /**
     * Hands the head of the Kotlin queue to the engine. It is the only place
     * that speaks or enqueues a silence, always with `QUEUE_FLUSH`.
     */
    private fun playNextStep(request: Request) {
        if (active !== request) return
        mainHandler.removeCallbacksAndMessages(SILENCE_WATCHDOG_TOKEN)

        val step = request.steps.removeFirstOrNull() ?: return finish(request)
        val engine = tts
        if (engine == null) {
            request.steps.addFirst(step)
            return startSimulation(request)
        }

        request.currentStep = step
        request.utteranceCount++
        val id = "${request.token}$UTTERANCE_SEPARATOR${request.utteranceCount}"
        request.lastUtteranceId = id

        val result = runCatching {
            when (step) {
                is Step.Speech -> {
                    applyVoice(step.segment.isEnglish)
                    engine.speak(step.segment.text, TextToSpeech.QUEUE_FLUSH, null, id)
                }
                is Step.Silence -> engine.playSilentUtterance(
                    step.millis,
                    TextToSpeech.QUEUE_FLUSH,
                    id,
                )
            }
        }.getOrDefault(TextToSpeech.ERROR)

        if (result == TextToSpeech.ERROR) {
            Log.w(TAG, "No se pudo reproducir un paso; se simula la lectura")
            request.currentStep = null
            request.steps.addFirst(step)
            startSimulation(request)
            return
        }

        if (step is Step.Silence) {
            // Safety net: some engines do not report silent utterances.
            mainHandler.postAtTime(
                Runnable {
                    if (active === request && request.currentStep === step) {
                        request.currentStep = null
                        playNextStep(request)
                    }
                },
                SILENCE_WATCHDOG_TOKEN,
                SystemClock.uptimeMillis() + step.millis + SILENCE_WATCHDOG_SLACK_MILLIS,
            )
        }
    }

    private fun applyVoice(english: Boolean) {
        val engine = tts ?: return
        if (english) {
            if (!engine.setLanguage(Locale.US).isAvailable()) {
                Log.w(TAG, "Voz en inglés no disponible; se usa la voz actual")
            }
            engine.setSpeechRate(
                NarrationSpeed.effectiveSpeechRate(ENGLISH_SPEECH_RATE, speechRateMultiplier),
            )
        } else {
            engine.setLanguage(spanishLocale)
            engine.setSpeechRate(
                NarrationSpeed.effectiveSpeechRate(SPANISH_SPEECH_RATE, speechRateMultiplier),
            )
        }
    }

    private val listener = object : UtteranceProgressListener() {

        override fun onStart(utteranceId: String?) = dispatch(utteranceId, started = true)

        override fun onDone(utteranceId: String?) = dispatch(utteranceId, started = false)

        override fun onRangeStart(
            utteranceId: String?,
            start: Int,
            end: Int,
            frame: Int,
        ) = dispatchRange(utteranceId, start)

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) =
            dispatch(utteranceId, started = false, failed = true)

        override fun onError(utteranceId: String?, errorCode: Int) =
            dispatch(utteranceId, started = false, failed = true)
    }

    private fun dispatchRange(utteranceId: String?, start: Int) {
        mainHandler.post { handleRange(utteranceId, start) }
    }

    /**
     * `onRangeStart` reports the index inside the utterance the engine is
     * pronouncing. Adding the segment offset turns it into an absolute index
     * inside the paragraph, even after resuming in the middle of it.
     */
    private fun handleRange(utteranceId: String?, start: Int) {
        val request = active ?: return
        if (request.simulating) return
        if (utteranceId == null || utteranceId != request.lastUtteranceId) return
        val step = request.currentStep as? Step.Speech ?: return
        request.onCharSpoken(step.charStart + start.coerceAtLeast(0))
    }

    private fun dispatch(utteranceId: String?, started: Boolean, failed: Boolean = false) {
        mainHandler.post { handleUtterance(utteranceId, started, failed) }
    }

    /**
     * Advances the Kotlin queue strictly from the engine callbacks. The next
     * segment and its language are only chosen here, once the previous one has
     * really finished.
     */
    private fun handleUtterance(utteranceId: String?, started: Boolean, failed: Boolean) {
        val request = active ?: return
        if (request.simulating) return
        if (utteranceId == null || utteranceId != request.lastUtteranceId) return
        val step = request.currentStep ?: return

        if (started) {
            if (step is Step.Speech && step.segment.isEnglish) {
                request.onEnglishWordSpoken(true)
            }
            return
        }

        if (step is Step.Speech && step.segment.isEnglish) {
            request.onEnglishWordSpoken(false)
        }
        request.currentStep = null

        if (failed) {
            Log.w(TAG, "La voz falló en un paso; se simula el resto de la narración")
            request.steps.addFirst(step)
            if (available) tts?.stop()
            startSimulation(request)
            return
        }

        playNextStep(request)
    }

    /**
     * Fallback without a speech engine: walks the same queue with reading-time
     * pauses, keeps the wave moving and advances the story exactly like the
     * real narration.
     */
    private fun startSimulation(request: Request) {
        active = request
        request.simulating = true
        mainHandler.removeCallbacksAndMessages(SILENCE_WATCHDOG_TOKEN)
        simulateNextStep(request)
    }

    private fun simulateNextStep(request: Request) {
        if (active !== request) return
        val step = request.steps.removeFirstOrNull() ?: return finish(request)
        request.currentStep = step
        if (step is Step.Speech) {
            request.onCharSpoken(step.charStart)
            if (step.segment.isEnglish) {
                request.onEnglishWordSpoken(true)
            }
        }

        val delay = when (step) {
            is Step.Silence -> step.millis
            is Step.Speech -> simulatedDelay(step.segment.text)
        }
        mainHandler.postAtTime(
            Runnable {
                if (active !== request || request.token != token) return@Runnable
                if (step is Step.Speech && step.segment.isEnglish) {
                    request.onEnglishWordSpoken(false)
                }
                request.currentStep = null
                simulateNextStep(request)
            },
            SIMULATION_TOKEN,
            SystemClock.uptimeMillis() + delay,
        )
    }

    private fun simulatedDelay(text: String): Long {
        val words = text.split(WHITESPACE).count { it.isNotBlank() }
        return (words * MILLIS_PER_SIMULATED_WORD).coerceIn(
            MIN_SIMULATED_MILLIS,
            MAX_SIMULATED_MILLIS,
        )
    }

    private fun finish(request: Request) {
        if (active !== request) return
        active = null
        pending = null
        cancelPendingWork()
        _isSpeaking.value = false
        request.onEnglishWordSpoken(false)
        request.onFinished()
    }

    private fun stopInternal() {
        token++
        pending = null
        active = null
        cancelPendingWork()
        if (available) tts?.stop()
        _isSpeaking.value = false
    }

    private fun cancelPendingWork() {
        mainHandler.removeCallbacksAndMessages(SIMULATION_TOKEN)
        mainHandler.removeCallbacksAndMessages(SILENCE_WATCHDOG_TOKEN)
    }

    private companion object {
        const val TAG = "AndroidStoryNarrator"

        const val SPANISH_SPEECH_RATE = 0.92f
        const val ENGLISH_SPEECH_RATE = 0.85f

        /** Guards a corrupted `AJUSTES.velocidad_narracion` value. */
        const val MIN_SPEECH_MULTIPLIER = 0.5f
        const val MAX_SPEECH_MULTIPLIER = 2f

        /** Pause before and after the English word, so the voice can switch. */
        const val ENGLISH_TRANSITION_MILLIS = 150L

        /** Pause between the greeting and the first paragraph. */
        const val INTRO_TRANSITION_MILLIS = 400L

        /** Pause between consecutive paragraphs. */
        const val PARAGRAPH_TRANSITION_MILLIS = 350L

        /** Extra time before assuming a silent utterance was not reported. */
        const val SILENCE_WATCHDOG_SLACK_MILLIS = 600L

        const val UTTERANCE_SEPARATOR = ":"
        const val MILLIS_PER_SIMULATED_WORD = 260L
        const val MIN_SIMULATED_MILLIS = 900L
        const val MAX_SIMULATED_MILLIS = 4_000L

        val SPANISH_CANDIDATES = listOf(
            Locale.forLanguageTag("es-PE"),
            Locale.forLanguageTag("es-419"),
            Locale.forLanguageTag("es-ES"),
        )
        val WHITESPACE = Regex("\\s+")

        /** Tag of the delayed simulation callbacks. */
        val SIMULATION_TOKEN = Any()

        /** Tag of the delayed silent-utterance watchdog callbacks. */
        val SILENCE_WATCHDOG_TOKEN = Any()
    }
}
