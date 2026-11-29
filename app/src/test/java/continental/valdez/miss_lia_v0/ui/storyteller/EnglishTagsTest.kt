package continental.valdez.miss_lia_v0.ui.storyteller

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `<en>word</en>` handling used by the state and the debug dialog. */
class EnglishTagsTest {

    @Test
    fun `strip keeps the word and removes the tags`() {
        val raw = "Nico miró el <en>sun</en> y sonrió."

        assertEquals("Nico miró el sun y sonrió.", EnglishTags.strip(raw))
    }

    @Test
    fun `strip is case insensitive`() {
        val raw = "Lúa dijo <EN>moon</EN> muy fuerte."

        assertEquals("Lúa dijo moon muy fuerte.", EnglishTags.strip(raw))
    }

    @Test
    fun `word returns the first tagged word`() {
        assertEquals("sun", EnglishTags.word("Nico miró el <en>sun</en>."))
    }

    @Test
    fun `word trims the content of the tag`() {
        assertEquals("sun", EnglishTags.word("Nico miró el <en> sun </en>."))
    }

    @Test
    fun `word is null without tags`() {
        assertNull(EnglishTags.word("Nico miró el sol."))
    }

    @Test
    fun `word is null for an empty tag`() {
        assertNull(EnglishTags.word("Nico miró el <en>  </en>."))
    }

    @Test
    fun `contains detects the tag only when present`() {
        assertTrue(EnglishTags.contains("Lúa dijo <en>moon</en>."))
        assertFalse(EnglishTags.contains("Lúa dijo luna."))
    }

    @Test
    fun `strip leaves a paragraph without tags untouched`() {
        val raw = "Nico y Lúa corrieron por el bosque."

        assertEquals(raw, EnglishTags.strip(raw))
    }
}
