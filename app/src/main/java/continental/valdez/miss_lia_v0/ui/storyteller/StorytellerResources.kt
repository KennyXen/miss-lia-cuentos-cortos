package continental.valdez.miss_lia_v0.ui.storyteller

import android.content.Context
import continental.valdez.miss_lia_v0.data.canon.Canon
import continental.valdez.miss_lia_v0.data.canon.CanonRepository
import continental.valdez.miss_lia_v0.data.library.LibraryImageSource
import continental.valdez.miss_lia_v0.data.library.LibraryRepository
import continental.valdez.miss_lia_v0.data.library.LibrarySlot
import continental.valdez.miss_lia_v0.data.library.toLibrarySlots

/** Everything the storyteller needs from the canon and its packaged artwork. */
data class StorytellerAssets(
    val canon: Canon,
    val slots: List<LibrarySlot> = emptyList(),
    val images: Map<String, LibraryImageSource> = emptyMap(),
)

/**
 * Loads the canon and the images of the storyteller.
 *
 * An interface so the ViewModel can be unit tested on the JVM with a fake
 * canon and no `Context`; [LibraryStorytellerResources] is the real one.
 */
fun interface StorytellerResources {
    suspend fun load(): StorytellerAssets
}

/** Reads `canon.json` and the artwork packaged in `assets/images`. */
class LibraryStorytellerResources(context: Context) : StorytellerResources {

    private val appContext = context.applicationContext
    private val artwork = LibraryRepository(appContext)

    override suspend fun load(): StorytellerAssets {
        val canon = CanonRepository.load(appContext)
        val slots = canon.toLibrarySlots()
        return StorytellerAssets(
            canon = canon,
            slots = slots,
            images = artwork.images(slots),
        )
    }
}
