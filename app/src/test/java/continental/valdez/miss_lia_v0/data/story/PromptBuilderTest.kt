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
            CanonScene(
                id = "casita",
                name = "Casita",
                canonicalName = "la casita amarilla en la pradera",
            ),
            CanonScene(
                id = "bosque",
                name = "Bosque",
                canonicalName = "el bosque de los árboles altos",
            ),
            CanonScene(
                id = "panaderia",
                name = "Panadería",
                canonicalName = "la panadería de la aldea",
            ),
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
    fun newStoryExpressesCurrentSceneToNextDestinationInTransition() {
        val prompt = PromptBuilder.build(
            choices = choices,
            canon = canon,
            seed = seed,
            vocabulary = vocabulary,
            nextSceneCode = "bosque",
        )

        assertTrue(prompt.text.startsWith(PromptBuilder.SYSTEM_INSTRUCTION + "\n\n"))
        val inputLine = prompt.text.removePrefix(PromptBuilder.SYSTEM_INSTRUCTION + "\n\n")
        val fields = inputLine.split(" | ")
        assertEquals(7, fields.size)
        assertEquals("Nivel: 1 (Palabra)", fields[0])
        assertEquals("Personajes: Nico el Zorrito, Luna la Ovejita", fields[1])
        assertEquals(
            "Transición: la casita amarilla en la pradera -> el bosque de los árboles altos",
            fields[2],
        )
        assertEquals("Tono: Final feliz", fields[3])
        assertEquals("Inglés: <en>sun</en> (sol)", fields[4])
        assertEquals(
            "Contexto previo: Nico el Zorrito y Luna la Ovejita pasaron un rato tranquilo paseando por la panadería de la aldea antes de salir a explorar.",
            fields[5],
        )
        assertEquals(
            "Gancho previo: Con muchas ganas de vivir una nueva historia, Nico el Zorrito y Luna la Ovejita caminaron contentos hacia la casita amarilla en la pradera.",
            fields[6],
        )
        assertFalse(inputLine.contains("\n"))
        assertFalse(inputLine.contains("Lugar:"))
        assertFalse(inputLine.contains("Inicio:"))
        assertFalse(inputLine.contains("Objetivo:"))
        assertFalse(prompt.text.contains("{P1}"))
        assertFalse(prompt.text.contains("{P2}"))
    }

    @Test
    fun continuationExpressesCurrentSceneToNextDestinationAndKeepsLastSentenceHook() {
        val prompt = PromptBuilder.build(
            choices = choices.copy(sceneId = "bosque"),
            canon = canon,
            seed = seed,
            vocabulary = vocabulary,
            nextSceneCode = "panaderia",
            continuation = StoryContinuation(
                previousStoryId = 12,
                summary = "Nico y Luna exploraron la casita amarilla.",
                transitionOrigin = "Casita",
                previousHook = "Limpiaron la mesa y regaron las flores. «¡Qué bonito quedó todo!», celebró Luna. Después decidieron caminar juntos hacia el bosque de los árboles altos.",
            ),
        )

        val inputLine = prompt.text.removePrefix(PromptBuilder.SYSTEM_INSTRUCTION + "\n\n")
        val fields = inputLine.split(" | ")
        assertEquals(7, fields.size)
        assertEquals(
            "Transición: el bosque de los árboles altos -> la panadería de la aldea",
            fields[2],
        )
        assertEquals(
            "Contexto previo: Nico y Luna exploraron la casita amarilla.",
            fields[5],
        )
        assertEquals(
            "Gancho previo: Después decidieron caminar juntos hacia el bosque de los árboles altos.",
            fields[6],
        )
    }

    @Test
    fun continuationStripsPreviousEnglishTagsFromSummaryAndHook() {
        val prompt = PromptBuilder.build(
            choices = choices.copy(sceneId = "bosque"),
            canon = canon,
            seed = seed,
            vocabulary = VocabularyEnEntity(
                id = 2,
                englishWord = "moon",
                spanishGloss = "luna",
                wordType = "sustantivo",
            ),
            nextSceneCode = "panaderia",
            continuation = StoryContinuation(
                previousStoryId = 20,
                summary = "Nico y Luna disfrutaron el <en>sun</en> brillante en la casita.",
                transitionOrigin = "casita",
                previousHook = "Miraron el jardín soleado. Se despidieron del <EN>sun</EN> y caminaron hacia el bosque.",
            ),
        )

        val inputLine = prompt.text.removePrefix(PromptBuilder.SYSTEM_INSTRUCTION + "\n\n")
        val fields = inputLine.split(" | ")
        assertEquals("Inglés: <en>moon</en> (luna)", fields[4])
        assertEquals(
            "Contexto previo: Nico y Luna disfrutaron el sun brillante en la casita.",
            fields[5],
        )
        assertEquals(
            "Gancho previo: Se despidieron del sun y caminaron hacia el bosque.",
            fields[6],
        )
        assertFalse(fields[5].contains("<en", ignoreCase = true))
        assertFalse(fields[6].contains("<en", ignoreCase = true))
    }

    @Test
    fun compactHookCapsVeryLongLastSentenceAtMaxPreviousHookChars() {
        val longParagraph =
            "Primera oración corta con <en>leaf</en>. " +
                "Mientras caminaban muy entusiasmados por el sendero largo lleno de flores amarillas, mariposas azules, piedras brillantes y árboles gigantes, Nico el Zorrito y Luna la Ovejita conversaban sobre todas las sorpresas que querían descubrir al llegar a la panadería de la aldea."

        val compacted = PromptBuilder.compactHook(longParagraph)

        assertFalse(compacted.contains("Primera oración"))
        assertFalse(compacted.contains("<en", ignoreCase = true))
        assertTrue(
            "longitud real=${compacted.length}",
            compacted.length <= PromptBuilder.MAX_PREVIOUS_HOOK_CHARS,
        )
        assertTrue(compacted.endsWith("…"))
    }

    @Test
    fun continuationPicksDifferentNextSceneAndDefaultHookWhenNextMatchesCurrent() {
        val prompt = PromptBuilder.build(
            choices = choices,
            canon = canon,
            seed = seed,
            vocabulary = vocabulary,
            nextSceneCode = "casita",
            continuation = StoryContinuation(
                previousStoryId = 15,
                summary = "Resumen previo.",
                transitionOrigin = "Panadería",
                previousHook = "   ",
            ),
        )

        val inputLine = prompt.text.removePrefix(PromptBuilder.SYSTEM_INSTRUCTION + "\n\n")
        assertTrue(
            inputLine.contains("Transición: la casita amarilla en la pradera -> el bosque de los árboles altos"),
        )
        assertEquals("bosque", prompt.nextSceneCode)
        assertTrue(
            inputLine.contains(
                "Gancho previo: Con entusiasmo por seguir explorando juntos, Nico el Zorrito y Luna la Ovejita caminaron alegres hacia la casita amarilla en la pradera.",
            ),
        )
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
