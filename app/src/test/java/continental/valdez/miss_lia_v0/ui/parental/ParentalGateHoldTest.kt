package continental.valdez.miss_lia_v0.ui.parental

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * HU-11: the parental gate only opens after a full three-second hold; lifting
 * the finger early empties the ring and the count starts again.
 */
class ParentalGateHoldTest {

    @Test
    fun `three full seconds unlock the gate`() {
        val hold = ParentalGateHold()

        hold.press()
        assertFalse(hold.advance(2_999))
        assertEquals(0.999f, hold.progress, 0.01f)

        assertTrue(hold.advance(1))
        assertEquals(1f, hold.progress, 0f)
        assertTrue(hold.isComplete)
    }

    @Test
    fun `releasing early resets the ring to zero`() {
        val hold = ParentalGateHold()

        hold.press()
        hold.advance(1_500)
        assertEquals(0.5f, hold.progress, 0.01f)

        hold.release()
        assertEquals(0f, hold.progress, 0f)
        assertFalse(hold.isComplete)
    }

    @Test
    fun `a second press starts from zero`() {
        val hold = ParentalGateHold()

        hold.press()
        hold.advance(2_000)
        hold.release()
        hold.press()

        assertEquals(0f, hold.progress, 0f)
        assertTrue(hold.advance(3_000))
    }

    @Test
    fun `progress never passes one`() {
        val hold = ParentalGateHold()

        hold.press()
        hold.advance(10_000)

        assertEquals(1f, hold.progress, 0f)
    }
}
