package continental.valdez.miss_lia_v0.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** HU-12: the daily limit compares the seconds used today with `limite_diario_min`. */
class ParentalSettingsTest {

    @Test
    fun `defaults allow thirty minutes`() {
        val settings = ParentalSettings()

        assertEquals(30, settings.dailyLimitMin)
        assertEquals(1_800, settings.dailyLimitSeconds)
        assertFalse(settings.isDailyLimitReached)
    }

    @Test
    fun `one second before the limit still allows reading`() {
        val settings = ParentalSettings(dailyLimitMin = 30, usedSecondsToday = 1_799)

        assertFalse(settings.isDailyLimitReached)
    }

    @Test
    fun `reaching the limit exactly blocks a new story`() {
        val settings = ParentalSettings(dailyLimitMin = 30, usedSecondsToday = 1_800)

        assertTrue(settings.isDailyLimitReached)
    }

    @Test
    fun `a custom ten minute limit scales the seconds`() {
        assertFalse(ParentalSettings(dailyLimitMin = 10, usedSecondsToday = 599).isDailyLimitReached)
        assertTrue(ParentalSettings(dailyLimitMin = 10, usedSecondsToday = 600).isDailyLimitReached)
    }

    @Test
    fun `used minutes ignore the partial minute`() {
        assertEquals(1, ParentalSettings(usedSecondsToday = 119).usedMinutesToday)
        assertEquals(2, ParentalSettings(usedSecondsToday = 120).usedMinutesToday)
    }
}
