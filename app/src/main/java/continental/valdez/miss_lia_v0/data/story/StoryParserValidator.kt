package continental.valdez.miss_lia_v0.data.story

import java.text.Normalizer
import java.util.Locale

/**
 * Deterministic gate between the model and the child.
 *
 * Hard rules (a failure falls back to `CUENTO_RESPALDO`):
 * - exactly four narrative paragraphs before the metadata markers;
 * - at least one balanced `<en>...</en>` tag with clean content (one to three
 *   short alphabetic words) and no unclosed tags;
 * - no forbidden words anywhere, including inside the tags.
 *
 * Softer rules (repaired instead of rejected):
 * - the English tag may differ from the chosen vocabulary word (plurals,
 *   variants or another safe English word are accepted and flagged);
 * - a missing, arrow-less, incomplete or non-moving `#TRANSICION#` is replaced
 *   with the route the app already knows;
 * - a missing or empty `#RESUMEN#` is rebuilt from the first clean sentence.
 *
 * Every repair or relaxation is reported through [ParsedStory.repairs] and
 * [ParsedStory.wordMatchesTarget] so the repository can log it.
 */
object StoryParserValidator {

    const val PARAGRAPHS_REQUIRED = 4
    const val SUMMARY_MARKER = "#RESUMEN#"
    const val TRANSITION_MARKER = "#TRANSICION#"
    const val TRANSITION_ARROW = "->"

    /** Bound of a deterministic summary rebuilt from the first paragraph. */
    const val FALLBACK_SUMMARY_MAX_LENGTH = 180

    private const val MAX_ENGLISH_WORD_CHARS = 40
    private const val MAX_ENGLISH_TOKEN_CHARS = 20

    data class ParsedStory(
        val paragraphs: List<String>,
        val summary: String,
        val transitionOrigin: String,
        val transitionDestination: String,
        val englishWord: String,
        /** False when the story teaches a different (but safe) English word. */
        val wordMatchesTarget: Boolean = true,
        /** Human readable metadata repairs performed by the validator. */
        val repairs: List<String> = emptyList(),
    )

    sealed interface Result {
        data class Valid(val story: ParsedStory) : Result
        data class Invalid(val reason: String) : Result
    }

    private val blankLine = Regex("\\n[ \\t]*\\n")
    private val whitespace = Regex("\\s+")
    private val sentenceSplit = Regex("(?<=[.!?…][»\"')]?)\\s+")
    private val englishTag = Regex("<en>([^<>\\n]+)</en>", RegexOption.IGNORE_CASE)
    private val englishOpening = Regex("<\\s*en\\b", RegexOption.IGNORE_CASE)
    private val englishClosing = Regex("</\\s*en\\b", RegexOption.IGNORE_CASE)
    private val englishWordShape =
        Regex("[A-Za-z][A-Za-z'\\-]*(?: [A-Za-z][A-Za-z'\\-]*){0,2}")
    private val accents = Regex("\\p{Mn}+")

    /**
     * Words a story for a 3-to-6-year-old must never contain. Already
     * normalised (lowercase, no accents) because the check runs on normalised
     * text.
     */
    private val forbiddenWords = listOf(
        "matar", "mato", "mataron", "matando", "muerte", "muerto", "muerta", "muertos",
        "sangre", "pistola", "cuchillo", "navaja", "bala", "balas", "guerra",
        "violencia", "violento", "golpear", "pelear", "pelea", "herir", "herido",
        "veneno", "envenenar", "secuestro", "secuestrar", "terror", "terrorifico",
        "fantasma", "zombi", "cadaver", "asesinar", "asesino", "suicidio",
        "droga", "drogas", "alcohol", "fumar", "infierno", "diablo", "demonio",
        "monstruo",
    )

    private val forbidden = Regex("\\b(" + forbiddenWords.joinToString("|") + ")\\b")

    fun validate(
        raw: String,
        expectedEnglishWord: String? = null,
        expectedTransitionOrigin: String? = null,
        expectedTransitionDestination: String? = null,
    ): Result {
        val text = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (text.isEmpty()) return Result.Invalid("respuesta vacía")

        val summaryIndex = text.indexOf(SUMMARY_MARKER)
        val transitionIndex = text.indexOf(TRANSITION_MARKER)
        val bodyEnd = listOfNotNull(
            summaryIndex.takeIf { it >= 0 },
            transitionIndex.takeIf { it >= 0 },
        ).minOrNull() ?: text.length

        val body = text.substring(0, bodyEnd).trim()
        val paragraphs = body.split(blankLine)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            // Separator-only lines ("***", "---") are not narrative paragraphs.
            .filter { paragraph -> paragraph.any { it.isLetter() } }
        if (paragraphs.size != PARAGRAPHS_REQUIRED) {
            return Result.Invalid(
                "se esperaban $PARAGRAPHS_REQUIRED párrafos y hay ${paragraphs.size}",
            )
        }

        val repairs = mutableListOf<String>()

        val expectedOrigin = expectedTransitionOrigin?.trim()?.takeIf { it.isNotEmpty() }
        val expectedDestination = expectedTransitionDestination?.trim()?.takeIf { it.isNotEmpty() }

        var origin = ""
        var destination = ""
        val transitionLine = if (transitionIndex >= 0) {
            text.substring(transitionIndex + TRANSITION_MARKER.length).trim()
                .lineSequence()
                .firstOrNull { it.isNotBlank() }
                ?.trim()
                .orEmpty()
        } else {
            ""
        }
        if (transitionLine.isNotEmpty()) {
            val parts = transitionLine.split(TRANSITION_ARROW, limit = 2)
            if (parts.size == 2) {
                origin = parts[0].trim().trimEnd('.').trim()
                destination = parts[1].trim().trimEnd('.').trim()
            }
        }

        val transitionLooksValid = origin.isNotEmpty() &&
            destination.isNotEmpty() &&
            !origin.equals(destination, ignoreCase = true)
        if (!transitionLooksValid) {
            if (
                expectedOrigin == null ||
                expectedDestination == null ||
                expectedOrigin.equals(expectedDestination, ignoreCase = true)
            ) {
                return Result.Invalid(
                    when {
                        transitionLine.isEmpty() -> "falta $TRANSITION_MARKER"
                        !transitionLine.contains(TRANSITION_ARROW) ->
                            "la transición no usa $TRANSITION_ARROW"
                        origin.isEmpty() || destination.isEmpty() -> "transición incompleta"
                        else -> "la transición no cambia de lugar"
                    },
                )
            }
            origin = expectedOrigin
            destination = expectedDestination
            repairs += "transición reparada a «$origin -> $destination»"
        }

        var summary = if (summaryIndex >= 0) {
            val summaryEnd = if (transitionIndex > summaryIndex) transitionIndex else text.length
            text.substring(summaryIndex + SUMMARY_MARKER.length, summaryEnd)
                .replace(whitespace, " ")
                .trim()
        } else {
            ""
        }
        if (summary.isEmpty()) {
            summary = fallbackSummary(paragraphs.first())
            repairs += "resumen generado desde el primer párrafo"
        }

        val allParagraphs = paragraphs.joinToString("\n\n")
        val tags = englishTag.findAll(allParagraphs).toList()
        val openings = englishOpening.findAll(allParagraphs).count()
        val closings = englishClosing.findAll(allParagraphs).count()
        if (tags.isEmpty() || tags.size != openings || tags.size != closings) {
            return Result.Invalid("la etiqueta <en> no está bien formada")
        }

        val words = tags.map { it.groupValues[1].trim() }
        val badWord = words.firstOrNull { !isCleanEnglishWord(it) }
        if (badWord != null) {
            return Result.Invalid("palabra en inglés no válida: $badWord")
        }

        val target = expectedEnglishWord?.trim()?.takeIf { it.isNotEmpty() }
        val targetTag = target?.let { expected ->
            words.firstOrNull { it.equals(expected, ignoreCase = true) }
        }
        val wordMatchesTarget = target == null || targetTag != null
        val englishWord = when {
            target == null -> words.first()
            targetTag != null -> target
            else -> words.first()
        }

        val match = forbidden.find(normalize(text))
        if (match != null) return Result.Invalid("palabra prohibida: ${match.value}")

        return Result.Valid(
            ParsedStory(
                paragraphs = paragraphs,
                summary = summary,
                transitionOrigin = origin,
                transitionDestination = destination,
                englishWord = englishWord,
                wordMatchesTarget = wordMatchesTarget,
                repairs = repairs.toList(),
            ),
        )
    }

    private fun isCleanEnglishWord(value: String): Boolean {
        if (value.length !in 1..MAX_ENGLISH_WORD_CHARS) return false
        if (!englishWordShape.matches(value)) return false
        return value.split(' ').all { token ->
            token.isNotEmpty() && token.length <= MAX_ENGLISH_TOKEN_CHARS
        }
    }

    /** First clean sentence of the opening paragraph, without `<en>` tags. */
    private fun fallbackSummary(firstParagraph: String): String {
        val cleaned = englishTag.replace(firstParagraph) { it.groupValues[1] }
            .replace(whitespace, " ")
            .trim()
        if (cleaned.isEmpty()) return "Un cuento breve para disfrutar juntos."
        val sentence = sentenceSplit.split(cleaned)
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: cleaned
        if (sentence.length <= FALLBACK_SUMMARY_MAX_LENGTH) return sentence
        val slice = sentence.take(FALLBACK_SUMMARY_MAX_LENGTH - 1)
        val lastSpace = slice.lastIndexOf(' ')
        val cut = if (lastSpace > FALLBACK_SUMMARY_MAX_LENGTH / 2) slice.take(lastSpace) else slice
        return cut.trimEnd(',', ';', ':', ' ') + "…"
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(accents, "")
}
