package continental.valdez.miss_lia_v0.data.tts

import org.junit.Assert.assertEquals
import org.junit.Test

/** HU-13: the three levels of `AJUSTES.velocidad_narracion` and their multiplier. */
class NarrationSpeedTest {

    @Test
    fun `maps the stored rates to the three levels`() {
        assertEquals(NarrationSpeed.PAUSADA, NarrationSpeed.fromRate(0.75f))
        assertEquals(NarrationSpeed.NORMAL, NarrationSpeed.fromRate(1.0f))
        assertEquals(NarrationSpeed.DINAMICA, NarrationSpeed.fromRate(1.25f))
    }

    @Test
    fun `an unknown rate snaps to the nearest level`() {
        assertEquals(NarrationSpeed.NORMAL, NarrationSpeed.fromRate(0.9f))
        assertEquals(NarrationSpeed.NORMAL, NarrationSpeed.fromRate(1.1f))
        assertEquals(NarrationSpeed.DINAMICA, NarrationSpeed.fromRate(1.4f))
    }

    @Test
    fun `multiplier scales the tuned base cadence`() {
        assertEquals(
            1.15f,
            NarrationSpeed.effectiveSpeechRate(baseRate = 0.92f, multiplier = 1.25f),
            0.0001f,
        )
        assertEquals(
            0.6375f,
            NarrationSpeed.effectiveSpeechRate(baseRate = 0.85f, multiplier = 0.75f),
            0.0001f,
        )
        assertEquals(
            0.92f,
            NarrationSpeed.effectiveSpeechRate(baseRate = 0.92f, multiplier = 1.0f),
            0f,
        )
    }
}
