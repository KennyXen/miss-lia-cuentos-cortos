package continental.valdez.miss_lia_v0.data.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure tests of the `<en>` segmentation used to chain the utterances. */
class TtsSegmentParserTest {

    @Test
    fun `splits one tag into Spanish and English segments`() {
        val segments = TtsSegmentParser.parse("Nico vio un <en>mirror</en> dorado.")

        assertEquals(
            listOf(
                TtsSegment("Nico vio un", isEnglish = false),
                TtsSegment("mirror", isEnglish = true),
                TtsSegment("dorado.", isEnglish = false),
            ),
            segments,
        )
    }

    @Test
    fun `keeps the order with several tags`() {
        val segments = TtsSegmentParser.parse("Un <en>sun</en> y una <en>moon</en> brillan.")

        assertEquals(
            listOf(
                TtsSegment("Un", isEnglish = false),
                TtsSegment("sun", isEnglish = true),
                TtsSegment("y una", isEnglish = false),
                TtsSegment("moon", isEnglish = true),
                TtsSegment("brillan.", isEnglish = false),
            ),
            segments,
        )
    }

    @Test
    fun `a paragraph without tags is a single Spanish segment`() {
        val segments = TtsSegmentParser.parse("  Lúa lo miró con curiosidad.  ")

        assertEquals(listOf(TtsSegment("Lúa lo miró con curiosidad.", isEnglish = false)), segments)
    }

    @Test
    fun `punctuation glued to the closing tag stays with the sentence`() {
        val segments = TtsSegmentParser.parse("Dijo <en>hello</en>, y sonrió.")

        assertEquals(
            listOf(
                TtsSegment("Dijo", isEnglish = false),
                TtsSegment("hello", isEnglish = true),
                TtsSegment(", y sonrió.", isEnglish = false),
            ),
            segments,
        )
    }

    @Test
    fun `a punctuation-only tail is appended to the previous segment`() {
        val segments = TtsSegmentParser.parse("Un <en>sun</en>.")

        assertEquals(
            listOf(
                TtsSegment("Un", isEnglish = false),
                TtsSegment("sun.", isEnglish = true),
            ),
            segments,
        )
    }

    @Test
    fun `accepts uppercase tags and inner spaces`() {
        val segments = TtsSegmentParser.parse("Mira el <EN> star </EN> del cielo.")

        assertEquals(
            listOf(
                TtsSegment("Mira el", isEnglish = false),
                TtsSegment("star", isEnglish = true),
                TtsSegment("del cielo.", isEnglish = false),
            ),
            segments,
        )
    }

    @Test
    fun `an empty paragraph produces no segments`() {
        assertTrue(TtsSegmentParser.parse("   ").isEmpty())
        assertTrue(TtsSegmentParser.parse("").isEmpty())
    }
}
