package continental.valdez.miss_lia_v0.data.local

import kotlinx.serialization.Serializable

/**
 * Shape of the three JSON assets that feed the catalogue tables.
 *
 * They are data only: no character, place or ending is written in Kotlin.
 */

@Serializable
data class VocabularyFile(
    val level: Int = 1,
    val words: List<VocabularyAsset> = emptyList(),
)

@Serializable
data class VocabularyAsset(
    val id: Int,
    val english: String,
    val spanish: String,
    val type: String,
    val level: Int = 1,
)

@Serializable
data class StorySeedsFile(
    val seeds: List<StorySeedAsset> = emptyList(),
)

@Serializable
data class StorySeedAsset(
    /** String id of a `CanonScene`. */
    val scene: String,
    /** String id of a `CanonEnding`. */
    val tone: String,
    /** 1 or 2. */
    val variant: Int,
    /** Opening paragraph with `{P1}` and `{P2}`. */
    val paragraph: String,
    /** What the model should achieve, also with `{P1}` and `{P2}`. */
    val objective: String,
)

@Serializable
data class FallbackStoriesFile(
    val stories: List<FallbackStoryAsset> = emptyList(),
)

@Serializable
data class FallbackStoryAsset(
    val scene: String,
    val tone: String,
    /** Four paragraphs with `{P1}` and `{P2}`. */
    val paragraphs: List<String> = emptyList(),
)

/** Stored inside `INICIO_HISTORIA.metadata_json`. */
@Serializable
data class SeedMetadata(
    val objetivo: String,
)
