package continental.valdez.miss_lia_v0.data.tts

import org.junit.Assert.assertEquals
import org.junit.Test

class IntroGreetingTest {

    @Test
    fun `greets both characters without mentioning the scene`() {
        val greeting = introGreeting(
            mainName = "Nico el Zorrito",
            companionName = "Luna la Ovejita",
        )

        assertEquals(
            "Y ahora vamos a acompañar a Nico el Zorrito y Luna la Ovejita a una fascinante aventura.",
            greeting,
        )
    }

    @Test
    fun `keeps the same style when the character has no companion`() {
        val greeting = introGreeting(
            mainName = "Nico el Zorrito",
            companionName = "",
        )

        assertEquals(
            "Y ahora vamos a acompañar a Nico el Zorrito a una fascinante aventura.",
            greeting,
        )
    }
}
