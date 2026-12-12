package continental.valdez.miss_lia_v0.data.story

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import continental.valdez.miss_lia_v0.data.canon.Canon
import continental.valdez.miss_lia_v0.data.canon.CanonRepository
import continental.valdez.miss_lia_v0.data.creator.StoryChoices
import continental.valdez.miss_lia_v0.data.local.DatabaseSeeder
import continental.valdez.miss_lia_v0.data.local.StoryDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class StoryRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: StoryDatabase
    private lateinit var canon: Canon

    private val choices = StoryChoices(
        characterIds = listOf("nico", "luna"),
        sceneId = "casita",
        endingId = "feliz",
    )

    @Before
    fun setUp() = runBlocking {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, StoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        canon = CanonRepository.load(context)
        DatabaseSeeder(context, database).seed()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun validReplyIsPersistedAsGenerated() = runBlocking {
        val dao = database.storyDao()
        val repository = newRepository(StoryGenerator { replyFor(it) })

        val result = repository.generateStory(choices)

        assertEquals(StoryRepository.STATUS_GENERATED, result.status)
        assertEquals(4, result.paragraphs.size)
        assertEquals("sun", result.englishWord)
        assertNotNull(result.spanishGloss)
        assertNull(result.parentStoryId)
        assertEquals(4, dao.paragraphCount())

        val story = requireNotNull(dao.story(result.storyId))
        assertEquals("GENERATED", story.status)
        assertEquals(dao.characterByCode("nico")?.id, story.mainCharacterId)
        assertEquals(dao.characterByCode("luna")?.id, story.companionCharacterId)
        assertEquals(dao.sceneByCode("casita")?.id, story.sceneId)
        assertEquals(dao.toneByCode("feliz")?.id, story.toneId)
        assertNotNull(story.generatedSummary)

        // The chosen word is now counted, so the next story moves on to another.
        assertEquals(1, dao.seenVocabulary(1, 1)?.timesSeen)
    }

    @Test
    fun invalidReplyFallsBackToTheSeededStory() = runBlocking {
        val dao = database.storyDao()
        val repository = newRepository(StoryGenerator { "Hoy no puedo escribir el cuento." })

        val result = repository.generateStory(choices)

        assertEquals(StoryRepository.STATUS_FALLBACK, result.status)
        assertEquals(4, result.paragraphs.size)
        assertTrue(result.paragraphs.none { it.contains("{P1}") || it.contains("{P2}") })
        assertTrue(result.paragraphs.any { it.contains("Nico el Zorrito") })
        assertTrue(result.paragraphs.any { it.contains("Luna la Ovejita") })
        assertEquals("FALLBACK", dao.story(result.storyId)?.status)
        assertEquals(4, dao.paragraphCount())
        assertEquals("sun", result.englishWord)
        assertEquals("sol", result.spanishGloss)
        assertTrue(result.paragraphs.last().contains("<en>sun</en>"))
        assertTrue(result.paragraphs.none { it.contains("{EN}") })
        assertEquals(1, dao.seenVocabulary(1, 1)?.timesSeen)
    }

    @Test
    fun aTimeoutAlsoFallsBack() = runBlocking {
        val repository = newRepository(
            generator = StoryGenerator {
                delay(5_000)
                replyFor(it)
            },
            timeoutMillis = 50,
        )

        val result = repository.generateStory(choices)

        assertEquals(StoryRepository.STATUS_FALLBACK, result.status)
        assertEquals(4, result.paragraphs.size)
    }

    @Test
    fun continuationStoresTheParentStory() = runBlocking {
        val dao = database.storyDao()
        val repository = newRepository(StoryGenerator { replyFor(it) })

        val first = repository.generateStory(choices)
        val second = repository.generateStory(
            choices = choices,
            continuation = StoryContinuation(
                previousStoryId = first.storyId,
                summary = "Nico y Luna encontraron una piedra brillante.",
                transitionOrigin = "Casita",
            ),
        )

        assertEquals(first.storyId, dao.story(second.storyId)?.parentStoryId)
        assertEquals(first.storyId, second.parentStoryId)
    }

    @Test
    fun brokenTransitionIsRepairedAndPersistedAsGenerated() = runBlocking {
        var capturedPrompt = ""
        val repository = newRepository(
            StoryGenerator { prompt ->
                capturedPrompt = prompt
                replyFor(prompt).replace("->", "hacia")
            },
        )

        val result = repository.generateStory(choices)

        assertEquals(StoryRepository.STATUS_GENERATED, result.status)
        assertEquals(4, result.paragraphs.size)
        assertNull(result.fallbackReason)

        val nextName = requireNotNull(TRANSITION.find(capturedPrompt))
            .groupValues[2]
            .trim()
        val expectedCode = requireNotNull(canon.scenes.firstOrNull { it.promptName == nextName }).id
        assertEquals(expectedCode, result.transitionTargetSceneCode)
    }

    @Test
    fun missingSummaryIsRebuiltAndPersistedAsGenerated() = runBlocking {
        val repository = newRepository(
            StoryGenerator { prompt ->
                val word = requireNotNull(WORD.find(prompt)).groupValues[1]
                val match = TRANSITION.find(prompt)
                val currentScene = match?.groupValues?.get(1)?.trim() ?: "la casita amarilla en la pradera"
                val nextScene = match?.groupValues?.get(2)?.trim() ?: "el bosque de los árboles altos"

                """
                    Nico el Zorrito y Luna la Ovejita caminan juntos por el lugar.

                    Encuentran una piedra brillante y la miran con atención.

                    Nico dice «<en>$word</en>» y Luna repite la palabra <en>$word</en> en voz baja.

                    Los dos sonríen y deciden seguir su camino hacia $nextScene.
                    ${StoryParserValidator.TRANSITION_MARKER} $currentScene -> $nextScene
                """.trimIndent()
            },
        )

        val result = repository.generateStory(choices)

        assertEquals(StoryRepository.STATUS_GENERATED, result.status)
        assertTrue(result.summary.isNotBlank())
        assertTrue(!result.summary.contains("<en>"))
        assertNull(result.fallbackReason)
    }

    @Test
    fun leastSeenVocabularyRotatesToAnUnseenWord() = runBlocking {
        val dao = database.storyDao()

        val first = requireNotNull(dao.leastSeenVocabulary())
        dao.recordVocabularySeen(first.id, timestamp = "t1")
        val second = requireNotNull(dao.leastSeenVocabulary())

        assertNotEquals(first.id, second.id)
        assertNull(dao.seenVocabulary(1, second.id))
    }

    @Test
    fun clearingHistoryKeepsCataloguesAndSeeds() = runBlocking {
        val dao = database.storyDao()
        val repository = newRepository(StoryGenerator { replyFor(it) })
        repository.generateStory(choices)

        dao.clearHistory()

        assertEquals(0, dao.storyCount())
        assertEquals(0, dao.paragraphCount())
        assertNull(dao.seenVocabulary(1, 1))
        assertEquals(9, dao.sceneCount())
        assertEquals(8, dao.characterCount())
        assertEquals(3, dao.toneCount())
        assertEquals(54, dao.seedCount())
        assertEquals(27, dao.fallbackCount())
    }

    private fun newRepository(
        generator: StoryGenerator,
        timeoutMillis: Long = StoryRepository.DEFAULT_TIMEOUT_MILLIS,
    ) = StoryRepository(
        database = database,
        generator = generator,
        canon = canon,
        timeoutMillis = timeoutMillis,
        random = Random(7),
        timestamp = { "2026-01-01T00:00:00" },
    )

    /**
     * Reads the chosen word and the requested transition from the prompt and
     * answers with a story the validator must accept.
     */
    private fun replyFor(prompt: String): String {
        val word = requireNotNull(WORD.find(prompt)).groupValues[1]
        val match = TRANSITION.find(prompt)
        val currentScene = match?.groupValues?.get(1)?.trim()
            ?: "la casita amarilla en la pradera"
        val nextScene = match?.groupValues?.get(2)?.trim()
            ?: "el bosque de los árboles altos"

        return """
            Nico el Zorrito y Luna la Ovejita caminan juntos por el lugar.

            Encuentran una piedra brillante y la miran con atención.

            Nico dice «<en>$word</en>» y Luna repite la palabra <en>$word</en> en voz baja.

            Los dos sonríen y deciden seguir su camino hacia $nextScene.
            ${StoryParserValidator.SUMMARY_MARKER}
            Nico y Luna encuentran una piedra brillante y aprenden <en>$word</en>.
            ${StoryParserValidator.TRANSITION_MARKER} $currentScene -> $nextScene
        """.trimIndent()
    }

    private companion object {
        val WORD = Regex("Inglés:\\s*<en>([^<]+)</en>")
        val TRANSITION = Regex("Transición:\\s*([^|>\\n]+?)\\s*->\\s*([^|\\n]+)")
    }
}
