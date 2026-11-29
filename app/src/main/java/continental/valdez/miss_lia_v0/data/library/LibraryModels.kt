package continental.valdez.miss_lia_v0.data.library

import continental.valdez.miss_lia_v0.data.canon.Canon

/** Where a slot comes from: a character or a place of the canon. */
enum class SlotKind(val fileNamePrefix: String) {
    CHARACTER("character"),
    SCENE("scene"),
}

/** One artwork target of the canon. */
data class LibrarySlot(
    val kind: SlotKind,
    val id: String,
) {
    /** Base name used to resolve the packaged artwork. */
    val fileName: String get() = "${kind.fileNamePrefix}_$id"
}

/**
 * Characters first, then scenes. The order mirrors `canon.json`.
 */
fun Canon.toLibrarySlots(): List<LibrarySlot> =
    characters.map { character ->
        LibrarySlot(kind = SlotKind.CHARACTER, id = character.id)
    } + scenes.map { scene ->
        LibrarySlot(kind = SlotKind.SCENE, id = scene.id)
    }
