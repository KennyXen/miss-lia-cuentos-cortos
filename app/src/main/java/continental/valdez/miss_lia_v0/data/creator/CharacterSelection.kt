package continental.valdez.miss_lia_v0.data.creator

/**
 * The pair of characters, in selection order.
 *
 * [mainId] wears the crown, [companionId] the orange star.
 */
data class PairSelection(
    val mainId: String? = null,
    val companionId: String? = null,
) {
    val ids: List<String> get() = listOfNotNull(mainId, companionId)

    val isFull: Boolean get() = mainId != null && companionId != null
}

/**
 * Selection rules for the character carousel (max two characters).
 *
 *  - first tap selects the main character;
 *  - second tap selects the companion;
 *  - tapping a selected character removes it, and the companion becomes main;
 *  - tapping a third character drops the oldest (the main) and the companion
 *    becomes main while the new one becomes the companion.
 *
 * Pure Kotlin so it can be unit tested without Android.
 */
object CharacterSelection {

    const val MAX = 2

    fun toggle(current: PairSelection, id: String): PairSelection {
        if (id.isBlank()) return current

        return when (id) {
            current.mainId -> PairSelection(mainId = current.companionId)
            current.companionId -> PairSelection(mainId = current.mainId)
            else -> when {
                current.mainId == null -> PairSelection(mainId = id)
                current.companionId == null -> PairSelection(
                    mainId = current.mainId,
                    companionId = id,
                )
                else -> PairSelection(mainId = current.companionId, companionId = id)
            }
        }
    }
}
