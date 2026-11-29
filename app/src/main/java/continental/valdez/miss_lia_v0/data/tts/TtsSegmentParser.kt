package continental.valdez.miss_lia_v0.data.tts

/** One utterance of a paragraph: Spanish narration or the English word. */
data class TtsSegment(
    val text: String,
    val isEnglish: Boolean,
)

/** A [TtsSegment] plus the index where its text starts inside the paragraph. */
data class PlacedTtsSegment(
    val segment: TtsSegment,
    val startCharIndex: Int,
)

/**
 * Splits a paragraph with `<en>word</en>` tags into ordered utterances.
 *
 * Pure Kotlin so the ViewModel tests can check the segmentation without the
 * Android speech engine.
 */
object TtsSegmentParser {

    private val EN_TAG = Regex("""<en>\s*(.*?)\s*</en>""", RegexOption.IGNORE_CASE)

    /**
     * `"Nico vio un <en>mirror</en> dorado."` →
     * `[("Nico vio un", false), ("mirror", true), ("dorado.", false)]`.
     *
     * A chunk made only of punctuation (for example the final `.` glued to
     * `</en>`) is appended to the previous utterance so the sentence keeps its
     * intonation instead of producing an empty utterance.
     */
    fun parse(rawParagraph: String): List<TtsSegment> =
        parseWithOffsets(rawParagraph).map { it.segment }

    /**
     * Same segmentation as [parse], keeping the absolute index of every
     * utterance inside [rawParagraph]. The indices ignore the `<en>` tags,
     * because only their content is spoken, and are what the narrator adds to
     * `UtteranceProgressListener.onRangeStart`.
     */
    fun parseWithOffsets(rawParagraph: String): List<PlacedTtsSegment> {
        val firstVisible = rawParagraph.indexOfFirst { !it.isWhitespace() }
        if (firstVisible < 0) return emptyList()
        val input = rawParagraph.trim()

        val segments = mutableListOf<PlacedTtsSegment>()
        var lastIndex = 0

        for (match in EN_TAG.findAll(input)) {
            addSpanish(segments, input, lastIndex, match.range.first, firstVisible)
            val wordGroup = match.groups[1]
            if (wordGroup != null) {
                val word = wordGroup.value.trim()
                if (word.isNotEmpty()) {
                    val leading = wordGroup.value.indexOfFirst { !it.isWhitespace() }
                    segments += PlacedTtsSegment(
                        segment = TtsSegment(text = word, isEnglish = true),
                        startCharIndex = firstVisible + wordGroup.range.first +
                            leading.coerceAtLeast(0),
                    )
                }
            }
            lastIndex = match.range.last + 1
        }
        addSpanish(segments, input, lastIndex, input.length, firstVisible)
        return segments
    }

    private fun addSpanish(
        segments: MutableList<PlacedTtsSegment>,
        input: String,
        start: Int,
        end: Int,
        base: Int,
    ) {
        if (end <= start) return
        val chunk = input.substring(start, end)
        val text = chunk.trim()
        if (text.isEmpty()) return

        val leading = chunk.indexOfFirst { !it.isWhitespace() }
        if (text.any { it.isLetterOrDigit() }) {
            segments += PlacedTtsSegment(
                segment = TtsSegment(text = text, isEnglish = false),
                startCharIndex = base + start + leading.coerceAtLeast(0),
            )
        } else {
            val last = segments.lastOrNull() ?: return
            segments[segments.lastIndex] = last.copy(
                segment = last.segment.copy(text = last.segment.text + text),
            )
        }
    }
}
