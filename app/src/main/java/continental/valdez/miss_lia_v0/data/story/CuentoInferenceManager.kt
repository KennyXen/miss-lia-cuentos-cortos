package continental.valdez.miss_lia_v0.data.story

import android.content.Context
import android.os.Build
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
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
     * call does the heavy work. On ARM64 devices it attempts [Backend.GPU]
     * first and falls back automatically to [Backend.CPU]. Returns `false` when
     * the model file is missing or no backend can start.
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

            val cacheDir = File(appContext.cacheDir, "litertlm").apply { mkdirs() }.absolutePath
            val isArm64 = Build.SUPPORTED_ABIS.any { it.startsWith("arm64") }
            val candidateBackends: List<Backend> = if (isArm64) {
                listOf(Backend.GPU(), Backend.CPU())
            } else {
                listOf(Backend.CPU())
            }

            for ((index, candidateBackend) in candidateBackends.withIndex()) {
                val config = EngineConfig(
                    modelPath = file.absolutePath,
                    backend = candidateBackend,
                    maxNumTokens = DEFAULT_MAX_NUM_TOKENS,
                    cacheDir = cacheDir,
                )
                val newEngine = Engine(config)
                try {
                    newEngine.initialize()
                    engine = newEngine
                    Log.i(
                        TAG,
                        "Modelo LiteRT-LM inicializado con backend ${candidateBackend.name} " +
                            "(${file.name}, ${file.length() / 1_000_000} MB, maxNumTokens=$DEFAULT_MAX_NUM_TOKENS)",
                    )
                    return@withLock true
                } catch (t: Throwable) {
                    // The engine must not be closed when initialize() throws.
                    val hasNext = index < candidateBackends.lastIndex
                    if (hasNext) {
                        Log.w(
                            TAG,
                            "Backend ${candidateBackend.name} falló al inicializar LiteRT-LM (${t.message}); " +
                                "probando fallback a ${candidateBackends[index + 1].name}...",
                            t,
                        )
                    } else {
                        Log.e(
                            TAG,
                            "Error al inicializar el modelo LiteRT-LM con backend ${candidateBackend.name}: ${t.message}",
                            t,
                        )
                    }
                }
            }

            false
        }
    }

    /**
     * Generates the reply for [prompt]. Each call starts a fresh conversation
     * without a separate `systemInstruction` role (the fine-tuned Gemma 4 model
     * expects the instructions embedded at the top of the user message).
     *
     * Returns an empty string when the model is not ready or generation fails.
     */
    override suspend fun generate(prompt: String): String = withContext(Dispatchers.IO) {
        var activeEngine = engine
        if (activeEngine == null || !activeEngine.isInitialized()) {
            val candidate = modelFile ?: findModelFile()
            if (candidate == null || !candidate.isFile) {
                return@withContext ""
            }
            if (!initialize()) {
                return@withContext ""
            }
            activeEngine = engine
        }
        if (activeEngine == null || !activeEngine.isInitialized()) {
            Log.e(TAG, "El motor LiteRT-LM no está disponible tras initialize()")
            return@withContext ""
        }

        var conversation: Conversation? = null
        try {
            conversation = activeEngine.createConversation(
                ConversationConfig(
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

        /** Tuned sampling parameters matching Gemma 4 E4B LoRA v2 evaluation. */
        const val TEMPERATURE = 0.25
        const val TOP_P = 0.80
        const val TOP_K = 40

        /** Matches the 2048 context window exported in the LiteRT-LM FlatBuffer. */
        const val DEFAULT_MAX_NUM_TOKENS = 2048

        /** Enough for a 4-paragraph fine-tuned story plus #RESUMEN# and #TRANSICION#. */
        const val DEFAULT_MAX_OUTPUT_TOKENS = 1100

        /** The emulator is far slower than a phone; keep the smoke test short. */
        const val SELF_TEST_MAX_OUTPUT_TOKENS = 48

        val SELF_TEST_PROMPT =
            PromptBuilder.SYSTEM_INSTRUCTION + "\n\n" +
                "Nivel: 1 (Palabra) | Personajes: Nico el Zorrito, Luna la Ovejita | " +
                "Transición: la panadería de la aldea -> el invernadero de cristal | " +
                "Tono: Sorpresa | Inglés: <en>mirror</en> (espejo) | " +
                "Contexto previo: Nico y Luna ayudaron a Doña Peta en la panadería. | " +
                "Gancho previo: Encontraron un objeto brillante y caminaron hacia el invernadero de cristal."
    }
}
