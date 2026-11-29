package continental.valdez.miss_lia_v0.data.canon

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanonCalibrationTest {

    private val testJson = Json { ignoreUnknownKeys = true }

    private val characters = listOf(
        CanonCharacter("nico", "Nico", "oso", scale = 1f, dy = 0f),
        CanonCharacter("luna", "Luna", "conejo", scale = 0.9f, dy = 0.02f),
    )

    private val canon = Canon(
        characters = characters,
        scenes = listOf(CanonScene("bosque", "Bosque")),
        endings = listOf(CanonEnding("feliz", "Final feliz", "ic_sun", listOf("#FDE799", "#FFE294"))),
    )

    @Test
    fun appliesTheOverrideToTheMatchingCharacter() {
        val calibrated = canon.withCalibration(
            mapOf("nico" to CharacterCalibration(scale = 1.25f, dy = -0.05f)),
        )

        val nico = calibrated.characters.first { it.id == "nico" }
        assertEquals(1.25f, nico.scale, 0f)
        assertEquals(-0.05f, nico.dy, 0f)
    }

    @Test
    fun keepsTheValuesOfCharactersWithoutAnEntry() {
        val calibrated = canon.withCalibration(
            mapOf("nico" to CharacterCalibration(scale = 1.25f, dy = -0.05f)),
        )

        val luna = calibrated.characters.first { it.id == "luna" }
        assertEquals(0.9f, luna.scale, 0f)
        assertEquals(0.02f, luna.dy, 0f)
    }

    @Test
    fun ignoresOverridesOfUnknownCharacters() {
        val calibrated = canon.withCalibration(
            mapOf("dragon" to CharacterCalibration(scale = 2f, dy = 0.4f)),
        )

        assertEquals(canon.characters, calibrated.characters)
    }

    @Test
    fun keepsScenesAndEndingsUntouched() {
        val calibrated = canon.withCalibration(
            mapOf("nico" to CharacterCalibration(scale = 1.1f, dy = 0f)),
        )

        assertEquals(canon.scenes, calibrated.scenes)
        assertEquals(canon.endings, calibrated.endings)
    }

    @Test
    fun writesTheCalibratedValuesAndEveryCharacter() {
        val calibrated = canon.withCalibration(
            mapOf(
                "nico" to CharacterCalibration(scale = 1.3f, dy = 0.01f),
                "luna" to CharacterCalibration(scale = 0.8f, dy = -0.02f),
            ),
        )

        val reloaded = testJson.decodeFromString<Canon>(calibrated.toCanonJson())

        assertEquals(2, reloaded.characters.size)
        assertEquals(1.3f, reloaded.characters.first { it.id == "nico" }.scale, 0f)
        assertEquals(-0.02f, reloaded.characters.first { it.id == "luna" }.dy, 0f)
        assertEquals(canon.scenes, reloaded.scenes)
        assertEquals(canon.endings, reloaded.endings)
    }

    @Test
    fun theJsonIsReadable() {
        val text = canon.withCalibration(emptyMap()).toCanonJson()

        assertTrue(text.contains("\n"))
        assertTrue(text.contains("\"characters\""))
        assertTrue(text.contains("\"dy\""))
    }
}
