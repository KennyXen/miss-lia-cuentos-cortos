package continental.valdez.miss_lia_v0.data.library

import android.content.Context

/**
 * Resolves the demo art packaged in `assets/images` for every canon slot.
 */
class LibraryRepository(context: Context) {

    private val appContext = context.applicationContext
    private val bundledCharacters = appContext.assets.list(BUNDLED_CHARACTERS).orEmpty().toSet()
    private val bundledScenes = appContext.assets.list(BUNDLED_SCENES).orEmpty().toSet()

    /**
     * Best image per slot, keyed by [LibrarySlot.fileName]. Slots without
     * packaged artwork are left out.
     */
    fun images(slots: List<LibrarySlot>): Map<String, LibraryImageSource> =
        slots.mapNotNull { slot ->
            bundled(slot)?.let { source -> slot.fileName to source }
        }.toMap()

    private fun bundled(slot: LibrarySlot): LibraryImageSource? {
        val (folder, extension, names) = when (slot.kind) {
            SlotKind.CHARACTER -> Triple("characters", "png", bundledCharacters)
            SlotKind.SCENE -> Triple("scenes", "jpg", bundledScenes)
        }
        val fileName = "${slot.id}.$extension"
        return if (fileName in names) {
            LibraryImageSource("$BUNDLED_DIRECTORY/$folder/$fileName")
        } else {
            null
        }
    }

    companion object {
        private const val BUNDLED_DIRECTORY = "images"
        private const val BUNDLED_CHARACTERS = "$BUNDLED_DIRECTORY/characters"
        private const val BUNDLED_SCENES = "$BUNDLED_DIRECTORY/scenes"
    }
}
