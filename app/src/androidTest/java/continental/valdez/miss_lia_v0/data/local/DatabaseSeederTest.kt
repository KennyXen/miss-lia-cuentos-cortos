package continental.valdez.miss_lia_v0.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import continental.valdez.miss_lia_v0.data.canon.CanonRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseSeederTest {

    private lateinit var context: Context
    private lateinit var database: StoryDatabase

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, StoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun seedsEveryTableOfTheModel() = runBlocking {
        DatabaseSeeder(context, database).seed()
        val dao = database.storyDao()

        assertEquals(1, dao.profileCount())
        assertEquals(1, dao.settingsCount())
        assertEquals(9, dao.sceneCount())
        assertEquals(8, dao.characterCount())
        assertEquals(3, dao.toneCount())
        assertEquals(54, dao.seedCount())
        assertEquals(27, dao.fallbackCount())
        assertTrue(dao.vocabularyCount() >= 30)

        assertEquals("Explorador", dao.profile()?.alias)
        assertEquals(1, dao.settings()?.profileId)
        assertEquals(1, dao.settings()?.activeEnglishLevel)
    }

    @Test
    fun cataloguesMirrorCanonJson() = runBlocking {
        DatabaseSeeder(context, database).seed()
        val dao = database.storyDao()
        val canon = CanonRepository.load(context)

        assertEquals(canon.scenes.map { it.id }, dao.allScenes().map { it.code })
        assertEquals(canon.scenes.map { it.name }, dao.allScenes().map { it.officialName })
        assertEquals(canon.characters.map { it.id }, dao.allCharacters().map { it.code })
        assertEquals(canon.endings.map { it.id }, dao.allTones().map { it.code })
    }

    @Test
    fun everySceneAndToneHasTwoOpeningsAndAFallback() = runBlocking {
        DatabaseSeeder(context, database).seed()
        val dao = database.storyDao()

        for (scene in dao.allScenes()) {
            for (tone in dao.allTones()) {
                val seeds = dao.seedsFor(scene.id, tone.id)
                assertEquals(
                    "${scene.code}/${tone.code} debe tener dos variantes",
                    2,
                    seeds.size,
                )
                assertEquals(listOf(1, 2), seeds.map { it.variant })
                assertNotNull(
                    "falta CUENTO_RESPALDO de ${scene.code}/${tone.code}",
                    dao.fallbackStory(scene.id, tone.id),
                )
            }
        }
    }

    @Test
    fun everyOpeningKeepsBothPlaceholders() = runBlocking {
        DatabaseSeeder(context, database).seed()
        val dao = database.storyDao()

        for (scene in dao.allScenes()) {
            for (tone in dao.allTones()) {
                for (seed in dao.seedsFor(scene.id, tone.id)) {
                    assertTrue(
                        "semilla ${scene.code}/${tone.code}/${seed.variant} sin {P1}",
                        seed.initialParagraph.contains("{P1}"),
                    )
                    assertTrue(
                        "semilla ${scene.code}/${tone.code}/${seed.variant} sin {P2}",
                        seed.initialParagraph.contains("{P2}"),
                    )
                }
            }
        }
    }

    @Test
    fun everyFallbackTeachesAnEnglishWord() = runBlocking {
        DatabaseSeeder(context, database).seed()
        val dao = database.storyDao()

        for (scene in dao.allScenes()) {
            for (tone in dao.allTones()) {
                val fallback = requireNotNull(dao.fallbackStory(scene.id, tone.id)) {
                    "falta CUENTO_RESPALDO de ${scene.code}/${tone.code}"
                }
                val paragraphs = fallback.fullStoryTemplate.split("\n\n")
                assertEquals(
                    "${scene.code}/${tone.code} debe tener cuatro párrafos",
                    4,
                    paragraphs.size,
                )
                assertTrue(
                    "${scene.code}/${tone.code} sin <en>{EN}</en>",
                    paragraphs[3].contains("<en>{EN}</en>"),
                )
            }
        }
    }

    @Test
    fun seedingTwiceDoesNotDuplicateRows() = runBlocking {
        val seeder = DatabaseSeeder(context, database)
        seeder.seed()
        seeder.seed()

        assertEquals(54, database.storyDao().seedCount())
        assertEquals(27, database.storyDao().fallbackCount())
    }

    @Test
    fun seedIfNeededLeavesAnAlreadySeededDatabaseUntouched() = runBlocking {
        DatabaseSeeder(context, database).seed()
        DatabaseSeeder(context, database).seedIfNeeded()

        assertEquals(54, database.storyDao().seedCount())
    }
}
