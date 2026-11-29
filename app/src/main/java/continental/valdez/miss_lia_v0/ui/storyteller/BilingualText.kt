package continental.valdez.miss_lia_v0.ui.storyteller

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * Pure-Kotlin handling of the `<en>word</en>` tag the model writes around the
 * English word of the story (RF-13).
 *
 * Kept free of Compose so the ViewModel and its JVM tests can strip or extract
 * the word without loading any UI class.
 */
object EnglishTags {

    /** Same pattern for stripping, extracting and highlighting. */
    val pattern: Regex = Regex("""<en>(.*?)</en>""", RegexOption.IGNORE_CASE)

    fun contains(rawParagraph: String): Boolean = pattern.containsMatchIn(rawParagraph)

    /** Removes the tags and keeps only the word: `… <en>sun</en> …` → `… sun …`. */
    fun strip(rawParagraph: String): String =
        pattern.replace(rawParagraph) { match -> match.groupValues[1] }

    /** First word of the paragraph, or null when it has no tag. */
    fun word(rawParagraph: String): String? =
        pattern.find(rawParagraph)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
}

/**
 * Renders a paragraph with its English word highlighted.
 *
 * The child never reads the story on the main screen (narration arrives with
 * TTS); this formatter is used by the debug inspection dialog, where an adult
 * checks that the tag was generated and cleaned correctly.
 */
object BilingualTextFormatter {

    fun containsEnglishTag(rawParagraph: String): Boolean = EnglishTags.contains(rawParagraph)

    fun stripTags(rawParagraph: String): String = EnglishTags.strip(rawParagraph)

    fun formatAnnotatedParagraph(
        rawParagraph: String,
        highlightColor: Color,
    ): AnnotatedString = buildAnnotatedString {
        var lastIndex = 0
        for (match in EnglishTags.pattern.findAll(rawParagraph)) {
            if (match.range.first > lastIndex) {
                append(rawParagraph.substring(lastIndex, match.range.first))
            }
            withStyle(
                style = SpanStyle(
                    color = highlightColor,
                    fontWeight = FontWeight.ExtraBold,
                ),
            ) {
                append(match.groupValues[1])
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < rawParagraph.length) {
            append(rawParagraph.substring(lastIndex))
        }
    }
}
