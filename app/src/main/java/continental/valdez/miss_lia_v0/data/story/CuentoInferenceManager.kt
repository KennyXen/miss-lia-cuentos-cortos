package continental.valdez.miss_lia_v0.data.story

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Runs the fine-tuned story model (`model.litertlm`) fully on the device.
 *
 * The model is several gigabytes, so it is never shipped inside the APK: it
 * must be provisioned in the app's private storage (see [MODEL_FILE_NAME]).
 * [initialize] and [generate] block while the native engine works, so both are
 * `suspend` and always run on [Dispatchers.IO].
 */
class CuentoInferenceManager(
    context: Context,
    private val modelFile: File? = null,
    /** Hard cap on generated tokens; keeps latency and story length bounded. */
    private val maxOutputTokens: Int = DEFAULT_MAX_OUTPUT_TOKENS,
) : AutoCloseable, StoryGenerator {

    private val appContext = context.applicationContext
    private val initLock = Mutex()

    @Volatile
    private var engine: Engine? = null

    /** True once [initialize] has loaded the model successfully. */
    val isReady: Boolean
        get() = engine?.isInitialized() == true

    /** Absolute path of the model the manager will try to load, if any. */
    val resolvedModelPath: String?
        get() = (modelFile ?: findModelFile())?.absolutePath

    /**
     * Loads the model. Safe to call more than once; only the first successful
     * call does the heavy work. Returns `false` when the model file is missing
     * or the native engine cannot start.
     */
    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        initLock.withLock {
            if (isReady) return@withLock true

            val file = modelFile ?: findModelFile()
            if (file == null || !file.isFile) {
                Log.e(
                    TAG,
                    "No se encontró $MODEL_FILE_NAME. Copia el modelo a " +
                        "${File(appContext.filesDir, MODEL_FILE_NAME).absolutePath} " +
                        "o a ${appContext.getExternalFilesDir(null)?.absolutePath}.",
                )
                return@withLock false
            }

            val config = EngineConfig(
                modelPath = file.absolutePath,
                backend = Backend.CPU(),
                cacheDir = File(appContext.cacheDir, "litertlm").apply { mkdirs() }.absolutePath,
            )

            val newEngine = Engine(config)
            try {
                newEngine.initialize()
            } catch (t: Throwable) {
                // The engine must not be closed when initialize() throws.
                Log.e(TAG, "Error al inicializar el modelo LiteRT-LM: ${t.message}", t)
                return@withLock false
            }

            engine = newEngine
            Log.d(TAG, "Modelo LiteRT-LM inicializado (${file.name}, ${file.length() / 1_000_000} MB)")
            true
        }
    }

    /**
     * Generates the reply for [prompt]. Each call starts a fresh conversation,
     * so previous prompts do not leak into the next story.
     *
     * Returns an empty string when the model is not ready or generation fails.
     */
    override suspend fun generate(prompt: String): String = withContext(Dispatchers.IO) {
        val activeEngine = engine
        if (activeEngine == null || !activeEngine.isInitialized()) {
            Log.e(TAG, "generate() llamado antes de initialize()")
            return@withContext ""
        }

        var conversation: Conversation? = null
        try {
            conversation = activeEngine.createConversation(
                ConversationConfig(
                    systemInstruction = Contents.of(SYSTEM_INSTRUCTION),
                    samplerConfig = SamplerConfig(
                        topK = TOP_K,
                        topP = TOP_P,
                        temperature = TEMPERATURE,
                    ),
                    maxOutputToken = maxOutputTokens,
                ),
            )
            val reply = conversation.sendMessage(prompt)
            reply.contents.contents
                .filterIsInstance<Content.Text>()
                .joinToString(separator = "") { it.text }
        } catch (t: Throwable) {
            Log.e(TAG, "Error durante la inferencia: ${t.message}", t)
            ""
        } finally {
            runCatching { conversation?.close() }
                .onFailure { Log.e(TAG, "No se pudo cerrar la conversación", it) }
        }
    }

    /**
     * Temporary verification hook: generates [prompt] and logs both the prompt
     * and the reply to Logcat. Only used by debug builds.
     */
    suspend fun runSelfTest(prompt: String = SELF_TEST_PROMPT): String {
        Log.d(TAG, "Enviando prompt de prueba al modelo...")
        Log.d(TAG, "Prompt:\n$prompt")
        val reply = generate(prompt)
        if (reply.isBlank()) {
            Log.e(TAG, "El modelo no devolvió texto")
        } else {
            Log.d(TAG, "Respuesta del modelo:\n$reply")
        }
        return reply
    }

    /** Releases the native engine. Idempotent; never throws. */
    override fun close() {
        val current = engine
        engine = null
        if (current != null) {
            runCatching { current.close() }
                .onFailure { Log.e(TAG, "No se pudo cerrar el motor LiteRT-LM", it) }
            Log.d(TAG, "Modelo LiteRT-LM liberado")
        }
    }

    /** Same as [close], but off the main thread, for use from UI code. */
    suspend fun release() = withContext(Dispatchers.IO) { close() }

    private fun findModelFile(): File? {
        val candidates = buildList {
            add(File(appContext.filesDir, MODEL_FILE_NAME))
            appContext.getExternalFilesDir(null)?.let { add(File(it, MODEL_FILE_NAME)) }
        }
        return candidates.firstOrNull { it.isFile }
    }

    companion object {
        private const val TAG = "CuentoInferenceManager"

        const val MODEL_FILE_NAME = "model.litertlm"

        /** Low temperature and a narrow nucleus keep the story close to canon. */
        const val TEMPERATURE = 0.3
        const val TOP_P = 0.85
        const val TOP_K = 40

        /** Enough for a short children's story, short enough to stay responsive. */
        const val DEFAULT_MAX_OUTPUT_TOKENS = 256

        /** The emulator is far slower than a phone; keep the smoke test short. */
        const val SELF_TEST_MAX_OUTPUT_TOKENS = 48

        private const val SYSTEM_INSTRUCTION =
            "Eres un cuentacuentos infantil. Escribes cuentos cortos en español, " +
                "con frases sencillas, para niños de 3 a 6 años. Nunca das instrucciones " +
                "ni hablas de temas violentos o inapropiados."

        const val SELF_TEST_PROMPT =
            "Nivel: 1 (Palabra) | Personajes: Nico el Zorrito, Luna la Ovejita | " +
                "Transición: la panadería de la aldea -> el invernadero de cristal | " +
                "Tono: Sorpresa | Inglés: <en>mirror</en> (espejo) | " +
                "Contexto previo: Nico y Luna ayudaron a doña Peta. | " +
                "Gancho previo: Encontraron un objeto brillante."
    }
}
