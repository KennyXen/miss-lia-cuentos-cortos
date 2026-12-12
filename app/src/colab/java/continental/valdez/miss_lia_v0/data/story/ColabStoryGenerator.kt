package continental.valdez.miss_lia_v0.data.story

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Remote [StoryGenerator] for the `colab` flavor.
 *
 * Calls `POST <baseUrl>/generate` using only [HttpURLConnection] and
 * `kotlinx.serialization.json`. Any empty URL, timeout, non-200 status or
 * malformed/empty payload logs a warning and returns `""` so [StoryRepository]
 * falls back immediately to `CUENTO_RESPALDO`.
 */
class ColabStoryGenerator(
    private val baseUrlProvider: () -> String,
    private val connectTimeoutMillis: Int = CONNECT_TIMEOUT_MILLIS,
    private val readTimeoutMillis: Int = READ_TIMEOUT_MILLIS,
) : StoryGenerator {

    constructor(context: Context) : this(
        baseUrlProvider = {
            val appContext = context.applicationContext
            ColabEndpointStore.currentUrl(appContext)
        },
    )

    override suspend fun generate(prompt: String): String = withContext(Dispatchers.IO) {
        val endpoint = buildGenerateEndpoint(baseUrlProvider())
        if (endpoint.isEmpty()) {
            logWarn("URL de Colab vacía; se usa CUENTO_RESPALDO de inmediato.")
            return@withContext ""
        }

        var connection: HttpURLConnection? = null
        try {
            val url = URL(endpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMillis
                readTimeout = readTimeoutMillis
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }

            val requestBody = encodeRequest(prompt)
            connection.outputStream.use { output ->
                output.write(requestBody.toByteArray(Charsets.UTF_8))
                output.flush()
            }

            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                val errorText = runCatching {
                    connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull().orEmpty().take(MAX_ERROR_LOG_CHARS)
                logWarn("Colab HTTP $code en $endpoint: $errorText")
                return@withContext ""
            }

            val rawResponse = connection.inputStream
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }

            parseStoryResponse(rawResponse)
        } catch (t: Throwable) {
            logWarn("Error de red hacia Colab ($endpoint): ${t.javaClass.simpleName}: ${t.message}")
            ""
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    @Serializable
    internal data class GenerateRequest(
        val prompt: String,
        val max_tokens: Int = DEFAULT_MAX_TOKENS,
        val temperature: Double = DEFAULT_TEMPERATURE,
        val top_p: Double = DEFAULT_TOP_P,
        val top_k: Int = DEFAULT_TOP_K,
    )

    @Serializable
    internal data class GenerateResponse(
        val text: String = "",
        val story: String = "",
        val elapsed_seconds: Double? = null,
    )

    companion object {
        private const val TAG = "ColabStoryGenerator"

        /** 15s connect + 100s read = 115s max, always below StoryGeneratorFactory.defaultTimeoutMillis (120s). */
        const val CONNECT_TIMEOUT_MILLIS = 15_000
        const val READ_TIMEOUT_MILLIS = 100_000

        const val DEFAULT_MAX_TOKENS = 1100
        const val DEFAULT_TEMPERATURE = 0.25
        const val DEFAULT_TOP_P = 0.80
        const val DEFAULT_TOP_K = 40

        private const val MAX_ERROR_LOG_CHARS = 300

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        /** Normalizes a base URL (`https://xxxx.trycloudflare.com/`) into `.../generate`. */
        internal fun buildGenerateEndpoint(rawBaseUrl: String): String {
            val base = ColabEndpointStore.sanitizeBaseUrl(rawBaseUrl)
            if (base.isEmpty()) return ""
            return "$base/generate"
        }

        internal fun encodeRequest(prompt: String): String =
            json.encodeToString(GenerateRequest(prompt = prompt))

        internal fun parseStoryResponse(rawJson: String): String {
            if (rawJson.isBlank()) {
                logWarn("Colab HTTP 200 devolvió cuerpo vacío.")
                return ""
            }
            val parsed = runCatching {
                json.decodeFromString<GenerateResponse>(rawJson)
            }.onFailure { t ->
                logWarn("JSON inválido desde Colab: ${t.message}")
            }.getOrNull() ?: return ""

            val content = parsed.text.ifBlank { parsed.story }
            if (content.isBlank()) {
                val preview = rawJson.replace(Regex("\\s+"), " ").trim().take(MAX_ERROR_LOG_CHARS)
                logWarn("Colab HTTP 200 devolvió texto vacío en 'text'/'story' | payload=\"$preview\"")
                return ""
            }

            val elapsedInfo = parsed.elapsed_seconds
                ?.let { String.format(Locale.US, ", elapsed=%.2fs", it) }
                .orEmpty()
            logInfo("Colab entregó cuento (${content.length} chars$elapsedInfo)")
            return content
        }

        private fun logInfo(message: String) {
            runCatching { Log.i(TAG, message) }
        }

        private fun logWarn(message: String) {
            runCatching { Log.w(TAG, message) }
        }
    }
}
