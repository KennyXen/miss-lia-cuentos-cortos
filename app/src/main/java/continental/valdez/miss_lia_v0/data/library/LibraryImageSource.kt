package continental.valdez.miss_lia_v0.data.library

/**
 * Artwork packaged in `assets/images` for one canon slot.
 */
data class LibraryImageSource(val assetPath: String) {

    /** Identifies the pixels; used as the key of the bitmap cache. */
    val key: String get() = "asset:$assetPath"
}
