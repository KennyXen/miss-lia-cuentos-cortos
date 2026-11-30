package continental.valdez.miss_lia_v0.data.settings

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import continental.valdez.miss_lia_v0.data.local.DatabaseSeeder
import continental.valdez.miss_lia_v0.data.local.StoryDao
import continental.valdez.miss_lia_v0.data.local.StoryDatabase
import continental.valdez.miss_lia_v0.data.local.entity.StoryEntity
import continental.valdez.miss_lia_v0.data.local.entity.StoryParagraphEntity
import continental.valdez.miss_lia_v0.data.local.entity.UsageSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Room tests of [SettingsRepository]: `AJUSTES` writes, the daily counter of
 * `SESION_USO`, the `REPORTED` status of HU-17 and the local reset of HU-16.
 */
@RunWith(AndroidJUnit4::class)
class SettingsTest {

    private lateinit var context: Context
    private lateinit var database: StoryDatabase
    private lateinit var dao: StoryDao
    private lateinit var scope: CoroutineScope
    private lateinit var repository: SettingsRepository

    /** A fixed instant, so «today» never depends on when the suite runs. */
    private val nowMillis = 1_779_000_000_000L

    @Before
    fun setUp() = runBlocking {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, StoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.storyDao()
        DatabaseSeeder(context, database).seed()

        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        repository = SettingsRepository(dao, scope = scope, now = { nowMillis })
        repository.refresh()
    }

    @After
    fun tearDown() = runBlocking {
        // Wait for in-flight Room queries before closing the pool, otherwise
        // close() disposes the connections under a running coroutine.
        scope.coroutineContext[Job]?.cancelAndJoin()
        database.close()
    }

    @Test
    fun defaultsMatchTheSeededRow() = runBlocking {
        assertEquals(30, repository.settings.value.dailyLimitMin)
        assertEquals(1, repository.settings.value.activeEnglishLevel)
        assertEquals(1.0f, repository.settings.value.narrationRate, 0f)
        assertFalse(repository.isDailyLimitReached.value)
    }

    @Test
    fun settingsUpdatesPersistInRoom() = runBlocking {
        repository.setDailyLimit(45)
        repository.setActiveEnglishLevel(1)
        repository.setNarrationRate(1.25f)

        val stored = requireNotNull(dao.settings())
        assertEquals(45, stored.dailyLimitMin)
        assertEquals(1, stored.activeEnglishLevel)
        assertEquals(1.25f, stored.narrationRate, 0f)
        assertEquals(45, repository.settings.value.dailyLimitMin)
        assertEquals(1.25f, repository.settings.value.narrationRate, 0f)
    }

    @Test
    fun dailyLimitIsClampedToTheAllowedRange() = runBlocking {
        repository.setDailyLimit(120)
        assertEquals(60, dao.settings()?.dailyLimitMin)

        repository.setDailyLimit(1)
        assertEquals(10, dao.settings()?.dailyLimitMin)
    }

    @Test
    fun usageAccumulatesOnlyForTheCurrentDay() = runBlocking {
        repository.recordUsage(60)
        repository.recordUsage(30)

        assertEquals(90, dao.usageSecondsOn(dayOf(nowMillis)))
        assertEquals(90, repository.settings.value.usedSecondsToday)

        // A session from another day never counts towards today's limit.
        dao.insertUsageSession(
            UsageSessionEntity(
                startTimestamp = "2000-01-01T00:00:00",
                durationSeconds = 600,
            ),
        )
        repository.refresh()
        assertEquals(90, repository.settings.value.usedSecondsToday)
        assertFalse(repository.isDailyLimitReached.value)
    }

    @Test
    fun reachingTheLimitIsExposedAsAStateFlow() = runBlocking {
        repository.setDailyLimit(10)
        repository.recordUsage(599)
        assertFalse(repository.isDailyLimitReached.value)

        repository.recordUsage(1)
        assertTrue(repository.isDailyLimitReached.value)
    }

    @Test
    fun reportingAStoryKeepsItsParagraphs() = runBlocking {
        val storyId = insertStory()

        assertTrue(repository.reportStory(storyId))

        assertEquals(SettingsRepository.STATUS_REPORTED, dao.story(storyId)?.status)
        assertEquals(4, dao.paragraphsOf(storyId).size)
        assertEquals(1, repository.reportedStories().size)
        assertEquals(1, repository.storyHistory().size)
    }

    @Test
    fun clearingHistoryKeepsSettingsCataloguesAndSeeds() = runBlocking {
        repository.setDailyLimit(45)
        repository.recordUsage(120)
        val vocabularyId = requireNotNull(dao.leastSeenVocabulary()).id
        dao.recordVocabularySeen(vocabularyId, timestamp = "2026-05-20T10:00:00")
        insertStory()

        repository.clearHistory()

        assertEquals(0, dao.storyCount())
        assertEquals(0, dao.paragraphCount())
        assertEquals(0, dao.usageSessionCount())
        assertNull(dao.seenVocabulary(1, vocabularyId))

        // The parental choices and every catalogue survive the reset.
        assertEquals(45, dao.settings()?.dailyLimitMin)
        assertEquals(0, repository.settings.value.usedSecondsToday)
        assertEquals(9, dao.sceneCount())
        assertEquals(8, dao.characterCount())
        assertEquals(3, dao.toneCount())
        assertEquals(54, dao.seedCount())
        assertEquals(27, dao.fallbackCount())
    }

    private suspend fun insertStory(): Int = dao.insertStoryWithParagraphs(
        story = StoryEntity(
            sceneId = requireNotNull(dao.sceneByCode("casita")).id,
            toneId = requireNotNull(dao.toneByCode("feliz")).id,
            mainCharacterId = requireNotNull(dao.characterByCode("nico")).id,
            companionCharacterId = requireNotNull(dao.characterByCode("luna")).id,
            vocabularyId = requireNotNull(dao.leastSeenVocabulary()).id,
            status = "GENERATED",
            generatedSummary = "Nico y Luna encuentran una piedra brillante.",
            transitionTargetSceneCode = "playa",
        ),
        paragraphs = (1..4).map { order ->
            StoryParagraphEntity(
                storyId = 0,
                orderIndex = order,
                content = "Párrafo $order del cuento.",
            )
        },
    )

    private fun dayOf(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
}
