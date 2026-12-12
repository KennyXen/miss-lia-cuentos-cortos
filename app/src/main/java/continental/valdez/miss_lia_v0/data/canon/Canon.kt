package continental.valdez.miss_lia_v0.data.canon

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Typed view of `assets/canon.json`.
 *
 * Characters, scenes and endings only ever come from that file; nothing here
 * hard-codes an id, a name or a colour.
 */
@Serializable
data class Canon(
    val characters: List<CanonCharacter> = emptyList(),
    val scenes: List<CanonScene> = emptyList(),
    val endings: List<CanonEnding> = emptyList(),
)

@Serializable
data class CanonCharacter(
    val id: String,
    @SerialName("displayName") val displayName: String,
    val species: String,
    /** Full name used in narration, for example «Nico el Zorrito». */
    val fullName: String = "",
    /** Other ways the narration may name the character. */
    val aliases: List<String> = emptyList(),
    val selectable: Boolean = true,
    /** Short description of the character for future story generation. */
    val profile: String? = null,
    val scale: Float = 1f,
    val dy: Float = 0f,
)

@Serializable
data class CanonScene(
    val id: String,
    val name: String,
    val canonicalName: String = "",
) {
    val promptName: String
        get() = canonicalName.ifBlank { name }
}

@Serializable
data class CanonEnding(
    val id: String,
    val name: String,
    /** Drawable resource name, resolved at runtime (for example `ic_sun`). */
    val icon: String,
    /** Hex colours, top to bottom. */
    val gradient: List<String> = emptyList(),
)
