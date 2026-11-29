package continental.valdez.miss_lia_v0.data.creator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterSelectionTest {

    @Test
    fun maxPairIsTwo() {
        assertEquals(2, CharacterSelection.MAX)
    }

    @Test
    fun firstTapBecomesTheMainCharacter() {
        val result = CharacterSelection.toggle(PairSelection(), "nico")

        assertEquals("nico", result.mainId)
        assertNull(result.companionId)
    }

    @Test
    fun secondTapBecomesTheCompanion() {
        val result = CharacterSelection.toggle(
            PairSelection(mainId = "nico"),
            "kin",
        )

        assertEquals("nico", result.mainId)
        assertEquals("kin", result.companionId)
    }

    @Test
    fun thirdTapDropsTheOldestAndPromotesTheCompanion() {
        val result = CharacterSelection.toggle(
            PairSelection(mainId = "nico", companionId = "kin"),
            "luna",
        )

        assertEquals("kin", result.mainId)
        assertEquals("luna", result.companionId)
    }

    @Test
    fun tappingTheMainRemovesItAndPromotesTheCompanion() {
        val result = CharacterSelection.toggle(
            PairSelection(mainId = "nico", companionId = "kin"),
            "nico",
        )

        assertEquals("kin", result.mainId)
        assertNull(result.companionId)
    }

    @Test
    fun tappingTheCompanionRemovesItAndKeepsTheMain() {
        val result = CharacterSelection.toggle(
            PairSelection(mainId = "nico", companionId = "kin"),
            "kin",
        )

        assertEquals("nico", result.mainId)
        assertNull(result.companionId)
    }

    @Test
    fun tappingTheOnlySelectedCharacterClearsThePair() {
        val result = CharacterSelection.toggle(PairSelection(mainId = "nico"), "nico")

        assertTrue(result.ids.isEmpty())
    }

    @Test
    fun fourTapsKeepOnlyTheLastTwo() {
        var selection = PairSelection()
        listOf("nico", "kin", "luna", "mia").forEach { id ->
            selection = CharacterSelection.toggle(selection, id)
        }

        assertEquals(listOf("luna", "mia"), selection.ids)
    }

    @Test
    fun selectedCharacterCanBeToggledBackIn() {
        var selection = CharacterSelection.toggle(PairSelection(), "nico")
        selection = CharacterSelection.toggle(selection, "kin")
        selection = CharacterSelection.toggle(selection, "nico")
        selection = CharacterSelection.toggle(selection, "nico")

        assertEquals(listOf("kin", "nico"), selection.ids)
    }

    @Test
    fun blankIdsAreIgnored() {
        val current = PairSelection(mainId = "nico")
        assertEquals(current, CharacterSelection.toggle(current, " "))
        assertEquals(current, CharacterSelection.toggle(current, ""))
    }

    @Test
    fun pairNeverHoldsMoreThanTwoIds() {
        var selection = PairSelection()
        listOf("nico", "kin", "luna", "mia", "toby", "coco").forEach { id ->
            selection = CharacterSelection.toggle(selection, id)
            assertTrue(selection.ids.size <= CharacterSelection.MAX)
        }
    }
}
