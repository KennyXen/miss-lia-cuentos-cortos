package continental.valdez.miss_lia_v0.data.story

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryParserValidatorTest {

    @Test
    fun acceptsAFourParagraphStoryWithSummaryAndTransition() {
        val result = StoryParserValidator.validate(validStory())

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals(4, story.paragraphs.size)
        assertEquals("sun", story.englishWord)
        assertEquals("Nico y Luna encuentran una piedra brillante.", story.summary)
        assertEquals("Bosque", story.transitionOrigin)
        assertEquals("Casita", story.transitionDestination)
    }

    @Test
    fun rejectsThreeParagraphs() {
        val result = StoryParserValidator.validate(validStory(paragraphs = 3))

        assertInvalid(result)
    }

    @Test
    fun rejectsFiveParagraphs() {
        val result = StoryParserValidator.validate(validStory(paragraphs = 5))

        assertInvalid(result)
    }

    @Test
    fun rejectsAMissingSummaryMarker() {
        val result = StoryParserValidator.validate(
            validStory().replace(StoryParserValidator.SUMMARY_MARKER, ""),
        )

        assertInvalid(result)
    }

    @Test
    fun rejectsAMissingTransitionMarker() {
        val result = StoryParserValidator.validate(
            validStory().replace(StoryParserValidator.TRANSITION_MARKER, ""),
        )

        assertInvalid(result)
    }

    @Test
    fun rejectsAnUnclosedEnglishTag() {
        val result = StoryParserValidator.validate(
            validStory().replace("<en>sun</en>", "<en>sun"),
        )

        assertInvalid(result)
    }

    @Test
    fun rejectsAMissingEnglishTag() {
        val result = StoryParserValidator.validate(
            validStory().replace("<en>sun</en>", "sun"),
        )

        assertInvalid(result)
    }

    @Test
    fun rejectsTwoEnglishTags() {
        val result = StoryParserValidator.validate(
            validStory().replace("<en>sun</en>", "<en>sun</en> y <en>moon</en>"),
        )

        assertInvalid(result)
    }

    @Test
    fun rejectsAWordOtherThanTheChosenOne() {
        val result = StoryParserValidator.validate(validStory(), expectedEnglishWord = "moon")

        assertInvalid(result)
    }

    @Test
    fun acceptsTheChosenWordIgnoringCase() {
        val result = StoryParserValidator.validate(validStory(), expectedEnglishWord = "SUN")

        assertTrue(result is StoryParserValidator.Result.Valid)
    }

    @Test
    fun rejectsAForbiddenWord() {
        val result = StoryParserValidator.validate(
            validStory().replace("una piedra brillante", "una piedra con sangre"),
        )

        assertInvalid(result)
    }

    @Test
    fun rejectsATransitionWithoutArrow() {
        val result = StoryParserValidator.validate(
            validStory().replace("Bosque -> Casita", "Bosque hacia Casita"),
        )

        assertInvalid(result)
    }

    @Test
    fun rejectsATransitionThatDoesNotMove() {
        val result = StoryParserValidator.validate(
            validStory().replace("Bosque -> Casita", "Bosque -> Bosque"),
        )

        assertInvalid(result)
    }

    @Test
    fun rejectsAnEmptyReply() {
        assertInvalid(StoryParserValidator.validate("   \n\n "))
    }

    @Test
    fun acceptsWindowsLineEndings() {
        val result = StoryParserValidator.validate(validStory().replace("\n", "\r\n"))

        assertTrue(result is StoryParserValidator.Result.Valid)
    }

    private fun assertInvalid(result: StoryParserValidator.Result) {
        assertTrue(
            "se esperaba inválido y llegó $result",
            result is StoryParserValidator.Result.Invalid,
        )
    }

    private fun validStory(paragraphs: Int = 4): String {
        val all = listOf(
            "Nico el Zorrito y Luna la Ovejita caminan por el bosque.",
            "Encuentran una piedra brillante junto a un pino.",
            "Nico la levanta y Luna lee la palabra <en>sun</en>.",
            "Los dos sonríen y vuelven a casa contentos.",
            "Al llegar, guardan la piedra en una caja de madera.",
        )
        val body = all.take(paragraphs).joinToString("\n\n")

        return buildString {
            append(body)
            append("\n")
            append(StoryParserValidator.SUMMARY_MARKER)
            append("\n")
            append("Nico y Luna encuentran una piedra brillante.")
            append("\n")
            append(StoryParserValidator.TRANSITION_MARKER)
            append(" Bosque -> Casita")
        }
    }
}
