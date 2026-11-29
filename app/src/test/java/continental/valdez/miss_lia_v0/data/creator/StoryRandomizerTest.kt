package continental.valdez.miss_lia_v0.data.creator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StoryRandomizerTest {

    private val characters = listOf("nico", "kin", "toby", "coco", "tita", "rosi", "luna", "mia")
    private val scenes = listOf("casita", "panaderia", "huerto", "bosque", "rio", "arbol", "sendero", "cueva")
    private val endings = listOf("feliz", "aventura", "sorpresa")

    @Test
    fun randomStoryPicksTwoDistinctCharactersSceneAndEnding() {
        val story = StoryRandomizer.randomStory(characters, scenes, endings, Random(7))

        assertEquals(2, story.characterIds.size)
        assertEquals(story.characterIds.distinct(), story.characterIds)
        assertTrue(story.characterIds.all { it in characters })
        assertNotNull(story.sceneId)
        assertTrue(story.sceneId in scenes)
        assertNotNull(story.endingId)
        assertTrue(story.endingId in endings)
    }

    @Test
    fun diceNeverRepeatsACharacter() {
        repeat(50) { seed ->
            val story = StoryRandomizer.randomStory(characters, scenes, endings, Random(seed))
            assertEquals(
                "seed $seed produced ${story.characterIds}",
                story.characterIds.size,
                story.characterIds.toSet().size,
            )
        }
    }

    @Test
    fun completeKeepsTheCurrentPairAndFillsScenes() {
        val current = StoryChoices(
            characterIds = listOf("nico", "kin"),
            sceneId = null,
            endingId = "feliz",
        )

        val story = StoryRandomizer.complete(current, characters, scenes, endings, Random(3))

        assertEquals(listOf("nico", "kin"), story.characterIds)
        assertEquals("feliz", story.endingId)
        assertNotNull(story.sceneId)
    }

    @Test
    fun completeKeepsTheMainCharacterAndAddsTheCompanion() {
        val current = StoryChoices(characterIds = listOf("luna"))

        val story = StoryRandomizer.complete(current, characters, scenes, endings, Random(11))

        assertEquals(2, story.characterIds.size)
        assertEquals("luna", story.characterIds.first())
        assertTrue(story.characterIds[1] != "luna")
    }

    @Test
    fun completeDoesNotRepeatTheKeptCharacter() {
        repeat(30) { seed ->
            val story = StoryRandomizer.complete(
                StoryChoices(characterIds = listOf("mia")),
                characters, scenes, endings, Random(seed),
            )
            assertEquals(story.characterIds.size, story.characterIds.toSet().size)
        }
    }

    @Test
    fun completeKeepsEverythingWhenNothingIsMissing() {
        val current = StoryChoices(listOf("nico", "kin"), "rio", "aventura")

        val story = StoryRandomizer.complete(current, characters, scenes, endings, Random(1))

        assertEquals(current, story)
    }

    @Test
    fun unknownIdsAreReplaced() {
        val current = StoryChoices(listOf("dragon"), "castillo", "triste")

        val story = StoryRandomizer.complete(current, characters, scenes, endings, Random(5))

        assertEquals(2, story.characterIds.size)
        assertTrue(story.characterIds.none { it == "dragon" })
        assertTrue(story.sceneId in scenes)
        assertTrue(story.endingId in endings)
    }

    @Test
    fun moreThanTwoCharactersAreTrimmedToTheFirstTwo() {
        val current = StoryChoices(listOf("nico", "kin", "luna"))

        val story = StoryRandomizer.complete(current, characters, scenes, endings, Random(2))

        assertEquals(listOf("nico", "kin"), story.characterIds)
    }

    @Test
    fun aSingleCharacterIsNotRepeated() {
        val story = StoryRandomizer.randomStory(
            characters = listOf("nico"),
            scenes = listOf("rio"),
            endings = listOf("feliz"),
            random = Random(9),
        )

        assertEquals(listOf("nico"), story.characterIds)
        assertEquals("rio", story.sceneId)
        assertEquals("feliz", story.endingId)
    }

    @Test
    fun emptyPoolsProduceAnEmptyStoryWithoutCrashing() {
        val story = StoryRandomizer.randomStory(emptyList(), emptyList(), emptyList(), Random(0))

        assertTrue(story.characterIds.isEmpty())
        assertNull(story.sceneId)
        assertNull(story.endingId)
    }

    @Test
    fun seededRandomIsDeterministic() {
        val first = StoryRandomizer.randomStory(characters, scenes, endings, Random(42))
        val second = StoryRandomizer.randomStory(characters, scenes, endings, Random(42))

        assertEquals(first, second)
    }

    @Test
    fun nextSceneAlwaysMovesToADifferentPlace() {
        repeat(30) { seed ->
            val next = StoryRandomizer.nextScene("bosque", scenes, Random(seed))

            assertNotNull("seed $seed", next)
            assertTrue("seed $seed returned $next", next != "bosque")
            assertTrue(next in scenes)
        }
    }

    @Test
    fun nextSceneReturnsNullWhenThereIsNoOtherPlace() {
        assertNull(StoryRandomizer.nextScene("bosque", listOf("bosque"), Random(1)))
        assertNull(StoryRandomizer.nextScene("bosque", emptyList(), Random(1)))
    }

    @Test
    fun nextSceneIgnoresBlankIds() {
        val next = StoryRandomizer.nextScene(null, listOf("", "  ", "rio"), Random(2))

        assertEquals("rio", next)
    }
}
