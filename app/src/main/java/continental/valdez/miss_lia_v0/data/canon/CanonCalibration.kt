package continental.valdez.miss_lia_v0.data.canon

import kotlinx.serialization.json.Json

/**
 * Composition values the debug panel edits for one character.
 *
 * Both values mirror the fields of `canon.json`: [scale] multiplies the base
 * height of the character and [dy] is a fraction of the canvas height added to
 * the feet line.
 */
data class CharacterCalibration(
    val scale: Float,
    val dy: Float,
)

/**
 * Copy of the canon with [overrides] applied.
 *
 * Characters without an entry keep the values of `canon.json`, so callers can
 * calibrate only the pair that is on screen.
 */
fun Canon.withCalibration(overrides: Map<String, CharacterCalibration>): Canon = copy(
    characters = characters.map { character ->
        val override = overrides[character.id] ?: return@map character
        character.copy(scale = override.scale, dy = override.dy)
    },
)

private val canonJson = Json {
    prettyPrint = true
    encodeDefaults = true
}

/**
 * Text in the exact shape of `assets/canon.json`, ready to replace the asset
 * after a calibration session.
 */
fun Canon.toCanonJson(): String = canonJson.encodeToString(Canon.serializer(), this)
