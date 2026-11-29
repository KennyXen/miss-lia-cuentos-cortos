package continental.valdez.miss_lia_v0.data.story

import continental.valdez.miss_lia_v0.data.canon.Canon
import continental.valdez.miss_lia_v0.data.canon.CanonCharacter
import continental.valdez.miss_lia_v0.data.canon.CanonEnding
import continental.valdez.miss_lia_v0.data.canon.CanonScene
import continental.valdez.miss_lia_v0.data.creator.StoryChoices
import continental.valdez.miss_lia_v0.data.local.entity.StorySeedEntity
import continental.valdez.miss_lia_v0.data.local.entity.VocabularyEnEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {

    private val canon = Canon(
        characters = listOf(
            CanonCharacter(
                id = "nico",
                displayName = "Nico",
                species = "zorrito",
                fullName = "Nico el Zorrito",
            ),
            CanonCharacter(
                id = "luna",
                displayName = "Luna",
                species = "ovejita",
                fullName = "Luna la Ovejita",
            ),
        ),
        scenes = listOf(
            CanonScene(id = "casita", name = "Casita"),
            CanonScene(id = "bosque", name = "Bosque"),
        ),
        endings = listOf(
            CanonEnding(id = "feliz", name = "Final feliz", icon = "ic_sun"),
        ),
    )

    private val seed = StorySeedEntity(
        id = 1,
        sceneId = 1,
        toneId = 1,
        variant = 1,
        initialParagraph = "{P1} y {P2} juegan en la casita.",
        metadataJson = """{"objetivo":"que {P1} y {P2} compartan una merienda"}""",
    )

    private val vocabulary = VocabularyEnEntity(
        id = 1,
        englishWord = "sun",
        spanishGloss = "sol",
        wordType = "sustantivo",
    )

    private val choices = StoryChoices(
        characterIds = listOf("nico", "luna"),
        sceneId = "casita",
        endingId = "feliz",
    )

    @Test
    fun newStoryReplacesBothPlaceholdersWithOfficialNames() {
        val prompt = PromptBuilder.build(
            choices = choices,
            canon = canon,
            seed = seed,
            vocabulary = vocabulary,
            nextSceneCode = "bosque",
        )

        assertFalse(prompt.text.contains("{P1}"))
        assertFalse(prompt.text.contains("{P2}"))
        assertTrue(prompt.text.contains("Nico el Zorrito"))
        assertTrue(prompt.text.contains("Luna la Ovejita"))
        assertTrue(prompt.text.contains("Inicio: Nico el Zorrito y Luna la Ovejita juegan en la casita."))
        assertTrue(prompt.text.contains("Objetivo: que Nico el Zorrito y Luna la Ovejita compartan"))
    }

    @Test
    fun newStoryDescribesTheExactOutputTheValidatorExpects() {
        val prompt = PromptBuilder.build(
            choices = choices,
            canon = canon,
            seed = seed,
            vocabulary = vocabulary,
            nextSceneCode = "bosque",
        )

        assertTrue(prompt.text.contains("<en>sun</en>"))
        assertTrue(prompt.text.contains("(sol)"))
        assertTrue(prompt.text.contains("Lugar: Casita"))
        assertTrue(prompt.text.contains("Tono: Final feliz"))
        assertTrue(prompt.text.contains("#RESUMEN#"))
        assertTrue(prompt.text.contains("#TRANSICION# Casita -> Bosque"))
    }

    @Test
    fun continuationUsesThePreviousSummaryAndTheNewOpening() {
        val prompt = PromptBuilder.build(
            choices = choices,
            canon = canon,
            seed = seed,
            vocabulary = vocabulary,
            nextSceneCode = "bosque",
            continuation = StoryContinuation(
                previousStoryId = 12,
                summary = "Nico y Luna ayudaron a doña Peta.",
                transitionOrigin = "Casita",
                previousHook = "Encontraron un objeto brillante.",
            ),
        )

        assertTrue(prompt.text.contains("Transición: Casita -> Bosque"))
        assertTrue(prompt.text.contains("Contexto previo: Nico y Luna ayudaron a doña Peta."))
        assertTrue(prompt.text.contains("Gancho previo: Encontraron un objeto brillante."))
        assertTrue(prompt.text.contains("Inicio: Nico el Zorrito y Luna la Ovejita"))
        assertFalse(prompt.text.contains("Lugar: Casita"))
        assertFalse(prompt.text.contains("{P1}"))
        assertFalse(prompt.text.contains("{P2}"))
    }

    @Test
    fun promptKeepsTheCodesOfTheSeedAndTheWord() {
        val prompt = PromptBuilder.build(
            choices = choices,
            canon = canon,
            seed = seed,
            vocabulary = vocabulary,
            nextSceneCode = "bosque",
        )

        assertEquals(1, prompt.seedId)
        assertEquals(1, prompt.variant)
        assertEquals("casita", prompt.sceneCode)
        assertEquals("feliz", prompt.toneCode)
        assertEquals("nico", prompt.mainCharacterCode)
        assertEquals("luna", prompt.companionCharacterCode)
        assertEquals(1, prompt.vocabularyId)
        assertEquals("sun", prompt.englishWord)
        assertEquals("bosque", prompt.nextSceneCode)
    }

    @Test
    fun replacePlaceholdersIgnoresEverythingElse() {
        assertEquals(
            "Nico el Zorrito con Luna la Ovejita",
            PromptBuilder.replacePlaceholders(
                "{P1} con {P2}",
                "Nico el Zorrito",
                "Luna la Ovejita",
            ),
        )
    }
}
