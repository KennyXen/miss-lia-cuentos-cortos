package continental.valdez.miss_lia_v0.data.story

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

class ColabStoryGeneratorTest {

    @Test
    fun blankUrlReturnsEmptyStringImmediately() = runTest {
        val generator = ColabStoryGenerator(baseUrlProvider = { "   " })

        val reply = generator.generate("prompt de prueba")

        assertEquals("", reply)
    }

    @Test
    fun normalizesBaseUrlsWithTrailingSlashGenerateOrHealthPaths() {
        assertEquals(
            "https://demo-tunnel.trycloudflare.com/generate",
            ColabStoryGenerator.buildGenerateEndpoint("https://demo-tunnel.trycloudflare.com"),
        )
        assertEquals(
            "https://demo-tunnel.trycloudflare.com/generate",
            ColabStoryGenerator.buildGenerateEndpoint("https://demo-tunnel.trycloudflare.com/"),
        )
        assertEquals(
            "https://demo-tunnel.trycloudflare.com/generate",
            ColabStoryGenerator.buildGenerateEndpoint("https://demo-tunnel.trycloudflare.com/generate/"),
        )
        assertEquals(
            "https://demo-tunnel.trycloudflare.com/generate",
            ColabStoryGenerator.buildGenerateEndpoint("https://demo-tunnel.trycloudflare.com/health"),
        )
        assertEquals(
            "https://demo-tunnel.trycloudflare.com/generate",
            ColabStoryGenerator.buildGenerateEndpoint("https://demo-tunnel.trycloudflare.com/health/"),
        )
        assertEquals("", ColabStoryGenerator.buildGenerateEndpoint("   "))
    }

    @Test
    fun encodesPromptAndExplicitSamplingParameters() {
        val payload = ColabStoryGenerator.encodeRequest("Prompt Gemma 4")

        assertTrue(payload.contains("\"prompt\":\"Prompt Gemma 4\""))
        assertTrue(payload.contains("\"max_tokens\":1100"))
        assertTrue(payload.contains("\"temperature\":0.25"))
        assertTrue(payload.contains("\"top_p\":0.8"))
        assertTrue(payload.contains("\"top_k\":40"))
    }

    @Test
    fun parsesBothTextAndLegacyStoryResponseKeysAndRejectsBlank() {
        val fastApiJson = """{"text":"Párrafo 1\n\nPárrafo 2","elapsed_seconds":12.3}"""
        val legacyJson = """{"story":"Cuento legado","latency_ms":1234}"""
        val emptyTextJson = """{"text":"   ","elapsed_seconds":1.1}"""

        assertEquals("Párrafo 1\n\nPárrafo 2", ColabStoryGenerator.parseStoryResponse(fastApiJson))
        assertEquals("Cuento legado", ColabStoryGenerator.parseStoryResponse(legacyJson))
        assertEquals("", ColabStoryGenerator.parseStoryResponse(emptyTextJson))
        assertEquals("", ColabStoryGenerator.parseStoryResponse("not-json"))
    }

    @Test
    fun postsJsonWithSamplingParametersAndReadsFastApiTextField() = runTest {
        var capturedPath = ""
        var capturedBody = ""
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/generate") { exchange ->
            capturedPath = exchange.requestURI.path
            capturedBody = exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            val responseBytes =
                """{"text":"Cuento desde FastAPI Colab","elapsed_seconds":8.45}""".toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
            exchange.sendResponseHeaders(200, responseBytes.size.toLong())
            exchange.responseBody.use { it.write(responseBytes) }
        }
        server.start()

        try {
            val port = server.address.port
            val generator = ColabStoryGenerator(
                baseUrlProvider = { "http://127.0.0.1:$port/health/" },
                connectTimeoutMillis = 3_000,
                readTimeoutMillis = 3_000,
            )

            val reply = generator.generate("Hola Miss Lia")

            assertEquals("Cuento desde FastAPI Colab", reply)
            assertEquals("/generate", capturedPath)
            assertTrue(capturedBody.contains("\"prompt\":\"Hola Miss Lia\""))
            assertTrue(capturedBody.contains("\"max_tokens\":1100"))
            assertTrue(capturedBody.contains("\"temperature\":0.25"))
            assertTrue(capturedBody.contains("\"top_p\":0.8"))
            assertTrue(capturedBody.contains("\"top_k\":40"))
        } finally {
            server.stop(0)
        }
    }
}
