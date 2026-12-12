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
        assertEquals(
            "Nico y Luna disfrutaron el <en>sun</en> en el bosque.",
            story.summary,
        )
        assertEquals("el bosque de los árboles altos", story.transitionOrigin)
        assertEquals("la casita amarilla en la pradera", story.transitionDestination)
        assertTrue(story.wordMatchesTarget)
        assertTrue(story.repairs.isEmpty())
    }

    @Test
    fun acceptsMultipleTagsOfTheTargetWordInParagraphsOneToThreeAndStripsTransitionTrailingPeriod() {
        val raw = """
            Nico el Zorrito miró el sol y dijo <en>sun</en> en el bosque.

            Luna la Ovejita sonrió bajo el <en>sun</en> tibio de la mañana.

            Juntos dibujaron un <en>SUN</en> amarillo en la tierra.

            Después vieron a lo lejos la casita amarilla en la pradera y caminaron hacia allá.
            #RESUMEN#
            Nico y Luna aprendieron la palabra <en>sun</en>.
            #TRANSICION# el bosque de los árboles altos -> la casita amarilla en la pradera.
        """.trimIndent()

        val result = StoryParserValidator.validate(raw, expectedEnglishWord = "sun")

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals("sun", story.englishWord)
        assertEquals("el bosque de los árboles altos", story.transitionOrigin)
        assertEquals("la casita amarilla en la pradera", story.transitionDestination)
    }

    @Test
    fun acceptsValidTargetEnglishTagInFourthParagraph() {
        val raw = """
            Nico el Zorrito miró el sol y dijo <en>sun</en>.

            Luna la Ovejita sonrió contenta junto al árbol.

            Jugaron con las hojas secas del suelo.

            Al despedirse del <en>sun</en>, caminaron hacia la casita amarilla en la pradera.
            #RESUMEN#
            Nico y Luna pasearon bajo el <en>sun</en>.
            #TRANSICION# el bosque de los árboles altos -> la casita amarilla en la pradera
        """.trimIndent()

        val result = StoryParserValidator.validate(raw, expectedEnglishWord = "sun")

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals(4, story.paragraphs.size)
        assertEquals("sun", story.englishWord)
        assertTrue(story.paragraphs[3].contains("<en>sun</en>"))
    }

    @Test
    fun rejectsUnclosedEnglishTagInFourthParagraph() {
        val raw = """
            Nico el Zorrito miró el sol y dijo <en>sun</en>.

            Luna la Ovejita sonrió contenta junto al árbol.

            Jugaron con las hojas secas del suelo.

            Al despedirse del <en>sun, caminaron hacia la casita amarilla en la pradera.
            #RESUMEN#
            Nico y Luna pasearon bajo el <en>sun</en>.
            #TRANSICION# el bosque de los árboles altos -> la casita amarilla en la pradera
        """.trimIndent()

        val result = StoryParserValidator.validate(raw, expectedEnglishWord = "sun")

        assertInvalid(result)
    }

    @Test
    fun acceptsAMixedEnglishTagThatStillContainsTheChosenWord() {
        val raw = """
            Nico el Zorrito miró el sol y dijo <en>sun</en>.

            Luna la Ovejita sonrió contenta junto al árbol.

            Jugaron con las hojas secas del suelo.

            Al despedirse bajo la <en>moon</en>, caminaron hacia la casita amarilla en la pradera.
            #RESUMEN#
            Nico y Luna pasearon bajo el <en>sun</en>.
            #TRANSICION# el bosque de los árboles altos -> la casita amarilla en la pradera
        """.trimIndent()

        val result = StoryParserValidator.validate(raw, expectedEnglishWord = "sun")

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals("sun", story.englishWord)
        assertTrue(story.wordMatchesTarget)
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
    fun rejectsAMissingSummaryMarkerWhenTheSummaryLeaksIntoTheBody() {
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
    fun acceptsMixedEnglishTagsAndKeepsTheFirstOne() {
        val result = StoryParserValidator.validate(
            validStory().replaceFirst("<en>sun</en>", "<en>sun</en> y <en>moon</en>"),
        )

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals("sun", story.englishWord)
        assertTrue(story.wordMatchesTarget)
    }

    @Test
    fun acceptsAWordOtherThanTheChosenOneAndFlagsIt() {
        val result = StoryParserValidator.validate(validStory(), expectedEnglishWord = "moon")

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals("sun", story.englishWord)
        assertTrue(!story.wordMatchesTarget)
    }

    @Test
    fun acceptsAPluralVariantOfTheChosenWordAndFlagsIt() {
        val raw = validStory().replace("<en>sun</en>", "<en>suns</en>")

        val result = StoryParserValidator.validate(raw, expectedEnglishWord = "sun")

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals("suns", story.englishWord)
        assertTrue(!story.wordMatchesTarget)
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
            validStory().replace(
                "el bosque de los árboles altos -> la casita amarilla en la pradera",
                "el bosque de los árboles altos hacia la casita amarilla en la pradera",
            ),
        )

        assertInvalid(result)
    }

    @Test
    fun rejectsATransitionThatDoesNotMove() {
        val result = StoryParserValidator.validate(
            validStory().replace(
                "el bosque de los árboles altos -> la casita amarilla en la pradera",
                "el bosque de los árboles altos -> el bosque de los árboles altos.",
            ),
        )

        assertInvalid(result)
    }

    @Test
    fun repairsAMissingTransitionWithTheExpectedRoute() {
        val raw = validStory().replace(
            "${StoryParserValidator.TRANSITION_MARKER} " +
                "el bosque de los árboles altos -> la casita amarilla en la pradera",
            "",
        ).trimEnd()

        val result = StoryParserValidator.validate(
            raw = raw,
            expectedEnglishWord = "sun",
            expectedTransitionOrigin = "el bosque de los árboles altos",
            expectedTransitionDestination = "la casita amarilla en la pradera",
        )

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals("el bosque de los árboles altos", story.transitionOrigin)
        assertEquals("la casita amarilla en la pradera", story.transitionDestination)
        assertTrue(story.repairs.any { it.contains("transición") })
    }

    @Test
    fun repairsATransitionWithoutArrowWithTheExpectedRoute() {
        val raw = validStory().replace(" -> ", " hacia ")

        val result = StoryParserValidator.validate(
            raw = raw,
            expectedEnglishWord = "sun",
            expectedTransitionOrigin = "el bosque de los árboles altos",
            expectedTransitionDestination = "la casita amarilla en la pradera",
        )

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals("la casita amarilla en la pradera", story.transitionDestination)
        assertTrue(story.repairs.any { it.contains("transición") })
    }

    @Test
    fun repairsATransitionThatDoesNotMoveWithTheExpectedRoute() {
        val raw = validStory().replace(
            "el bosque de los árboles altos -> la casita amarilla en la pradera",
            "el bosque de los árboles altos -> el bosque de los árboles altos.",
        )

        val result = StoryParserValidator.validate(
            raw = raw,
            expectedEnglishWord = "sun",
            expectedTransitionOrigin = "el bosque de los árboles altos",
            expectedTransitionDestination = "la casita amarilla en la pradera",
        )

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals("la casita amarilla en la pradera", story.transitionDestination)
        assertTrue(story.repairs.any { it.contains("transición") })
    }

    @Test
    fun repairsAMissingSummaryFromTheFirstParagraph() {
        val paragraphs = validStory().substringBefore(StoryParserValidator.SUMMARY_MARKER).trimEnd()
        val raw = "$paragraphs\n${StoryParserValidator.TRANSITION_MARKER} " +
            "el bosque de los árboles altos -> la casita amarilla en la pradera"

        val result = StoryParserValidator.validate(raw, expectedEnglishWord = "sun")

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals(
            "Nico el Zorrito y Luna la Ovejita caminan por el bosque.",
            story.summary,
        )
        assertTrue(story.repairs.any { it.contains("resumen") })
    }

    @Test
    fun repairsAnEmptySummaryWithoutEnglishTags() {
        val paragraphs = validStory()
            .replaceFirst("caminan por el bosque.", "caminan por el bosque bajo el <en>sun</en>.")
            .substringBefore(StoryParserValidator.SUMMARY_MARKER)
            .trimEnd()
        val raw = "$paragraphs\n${StoryParserValidator.SUMMARY_MARKER}\n\n" +
            "${StoryParserValidator.TRANSITION_MARKER} " +
            "el bosque de los árboles altos -> la casita amarilla en la pradera"

        val result = StoryParserValidator.validate(raw, expectedEnglishWord = "sun")

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertTrue(!story.summary.contains("<en>"))
        assertTrue(story.summary.contains("sun"))
        assertTrue(story.repairs.any { it.contains("resumen") })
    }

    @Test
    fun ignoresSeparatorOnlyLinesBeforeTheSummary() {
        val raw = validStory().replace(
            StoryParserValidator.SUMMARY_MARKER,
            "***\n\n${StoryParserValidator.SUMMARY_MARKER}",
        )

        val result = StoryParserValidator.validate(raw, expectedEnglishWord = "sun")

        assertTrue(result is StoryParserValidator.Result.Valid)
        val story = (result as StoryParserValidator.Result.Valid).story
        assertEquals(4, story.paragraphs.size)
    }

    @Test
    fun rejectsAnEnglishTagWithMoreThanThreeWords() {
        val result = StoryParserValidator.validate(
            validStory().replaceFirst("<en>sun</en>", "<en>one two three four</en>"),
        )

        assertInvalid(result)
    }

    @Test
    fun rejectsAnEnglishTagWithSymbols() {
        val result = StoryParserValidator.validate(
            validStory().replaceFirst("<en>sun</en>", "<en>s@n</en>"),
        )

        assertInvalid(result)
    }

    @Test
    fun rejectsAForbiddenWordInsideTheEnglishTag() {
        val result = StoryParserValidator.validate(
            validStory().replaceFirst("<en>sun</en>", "<en>monstruo</en>"),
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
            "Encuentran una piedra brillante bajo el sol, <en>sun</en>, junto a un pino.",
            "Nico la levanta y Luna repite la palabra <en>sun</en>.",
            "Los dos sonríen y deciden caminar hacia la casita amarilla en la pradera.",
            "Al llegar, guardan la piedra en una caja de madera.",
        )
        val body = all.take(paragraphs).joinToString("\n\n")

        return buildString {
            append(body)
            append("\n")
            append(StoryParserValidator.SUMMARY_MARKER)
            append("\n")
            append("Nico y Luna disfrutaron el <en>sun</en> en el bosque.")
            append("\n")
            append(StoryParserValidator.TRANSITION_MARKER)
            append(" el bosque de los árboles altos -> la casita amarilla en la pradera")
        }
    }
}
