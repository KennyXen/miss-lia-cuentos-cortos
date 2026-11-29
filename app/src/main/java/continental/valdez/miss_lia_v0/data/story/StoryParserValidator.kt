package continental.valdez.miss_lia_v0.data.story

import java.text.Normalizer
import java.util.Locale

/**
 * Deterministic gate between the model and the child.
 *
 * A reply is accepted only when it has the four paragraphs, the well-formed
 * `<en>word</en>` tag, `#RESUMEN#`, `#TRANSICION# origin -> destination` and
 * none of the forbidden words. Anything else is thrown away and the repository
 * reads a `CUENTO_RESPALDO` instead.
 */
object StoryParserValidator {

    const val PARAGRAPHS_REQUIRED = 4
    const val SUMMARY_MARKER = "#RESUMEN#"
    const val TRANSITION_MARKER = "#TRANSICION#"
    const val TRANSITION_ARROW = "->"

    data class ParsedStory(
        val paragraphs: List<String>,
        val summary: String,
        val transitionOrigin: String,
        val transitionDestination: String,
        val englishWord: String,
    )

    sealed interface Result {
        data class Valid(val story: ParsedStory) : Result
        data class Invalid(val reason: String) : Result
    }

    private val blankLine = Regex("\\n[ \\t]*\\n")
    private val englishTag = Regex("<en>([^<>\\n]+)</en>")
    private val englishOpening = Regex("<\\s*en\\b")
    private val englishWordShape = Regex("[A-Za-z][A-Za-z'\\- ]*")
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

    fun validate(raw: String, expectedEnglishWord: String? = null): Result {
        val text = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (text.isEmpty()) return Result.Invalid("respuesta vacía")

        val summaryIndex = text.indexOf(SUMMARY_MARKER)
        if (summaryIndex < 0) return Result.Invalid("falta $SUMMARY_MARKER")

        val body = text.substring(0, summaryIndex).trim()
        val tail = text.substring(summaryIndex + SUMMARY_MARKER.length)

        val transitionIndex = tail.indexOf(TRANSITION_MARKER)
        if (transitionIndex < 0) return Result.Invalid("falta $TRANSITION_MARKER")

        val summary = tail.substring(0, transitionIndex).trim()
        if (summary.isEmpty()) return Result.Invalid("resumen vacío")

        val transitionText = tail.substring(transitionIndex + TRANSITION_MARKER.length).trim()
        val transitionLine = transitionText.lineSequence()
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            .orEmpty()
        if (transitionLine.isEmpty()) return Result.Invalid("transición vacía")

        val transitionParts = transitionLine.split(TRANSITION_ARROW, limit = 2)
        if (transitionParts.size != 2) {
            return Result.Invalid("la transición no usa $TRANSITION_ARROW")
        }
        val origin = transitionParts[0].trim()
        val destination = transitionParts[1].trim()
        if (origin.isEmpty() || destination.isEmpty()) {
            return Result.Invalid("transición incompleta")
        }
        if (origin.equals(destination, ignoreCase = true)) {
            return Result.Invalid("la transición no cambia de lugar")
        }

        if (body.contains(SUMMARY_MARKER) || body.contains(TRANSITION_MARKER)) {
            return Result.Invalid("marcadores fuera de orden")
        }

        val paragraphs = body.split(blankLine)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (paragraphs.size != PARAGRAPHS_REQUIRED) {
            return Result.Invalid(
                "se esperaban $PARAGRAPHS_REQUIRED párrafos y hay ${paragraphs.size}",
            )
        }

        val tags = englishTag.findAll(body).toList()
        val openings = englishOpening.findAll(body).count()
        if (tags.size != 1 || openings != 1) {
            return Result.Invalid("la etiqueta <en> no está bien formada")
        }
        val word = tags.single().groupValues[1].trim()
        if (!englishWordShape.matches(word)) {
            return Result.Invalid("palabra en inglés no válida: $word")
        }
        if (expectedEnglishWord != null && !word.equals(expectedEnglishWord, ignoreCase = true)) {
            return Result.Invalid(
                "se esperaba <en>$expectedEnglishWord</en> y llegó <en>$word</en>",
            )
        }

        val match = forbidden.find(normalize(body + " " + summary))
        if (match != null) return Result.Invalid("palabra prohibida: ${match.value}")

        return Result.Valid(
            ParsedStory(
                paragraphs = paragraphs,
                summary = summary,
                transitionOrigin = origin,
                transitionDestination = destination,
                englishWord = word,
            ),
        )
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(accents, "")
}
