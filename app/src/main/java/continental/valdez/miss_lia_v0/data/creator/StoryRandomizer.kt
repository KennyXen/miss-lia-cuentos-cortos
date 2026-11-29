package continental.valdez.miss_lia_v0.data.creator

import kotlin.random.Random

/** What the storyteller needs: up to two characters, one scene, one ending. */
data class StoryChoices(
    val characterIds: List<String> = emptyList(),
    val sceneId: String? = null,
    val endingId: String? = null,
)

/**
 * Random completion of a story, shared by the dice (randomise everything) and
 * the play button (only fill in what is missing).
 *
 * Pure Kotlin so it can be unit tested with a seeded [Random].
 */
object StoryRandomizer {

    const val MAX_CHARACTERS = 2

    /**
     * Keeps the current valid choices and fills the gaps with random ones.
     * Characters are always distinct.
     */
    fun complete(
        current: StoryChoices,
        characters: List<String>,
        scenes: List<String>,
        endings: List<String>,
        random: Random = Random.Default,
    ): StoryChoices {
        val availableCharacters = characters.filter { it.isNotBlank() }.distinct()
        val kept = current.characterIds
            .filter { it in availableCharacters }
            .distinct()
            .take(MAX_CHARACTERS)

        val needed = MAX_CHARACTERS - kept.size
        val pool = (availableCharacters - kept.toSet()).shuffled(random)
        val chosen = kept + pool.take(needed)

        val scene = current.sceneId?.takeIf { it in scenes }
            ?: scenes.filter { it.isNotBlank() }.let { if (it.isEmpty()) null else it[random.nextInt(it.size)] }

        val ending = current.endingId?.takeIf { it in endings }
            ?: endings.filter { it.isNotBlank() }.let { if (it.isEmpty()) null else it[random.nextInt(it.size)] }

        return StoryChoices(characterIds = chosen, sceneId = scene, endingId = ending)
    }

    /**
     * Demo behaviour of «Continuar la aventura»: another scene of the canon,
     * never the current one. Null when there is no other scene to move to.
     */
    fun nextScene(
        currentId: String?,
        scenes: List<String>,
        random: Random = Random.Default,
    ): String? {
        val candidates = scenes.filter { it.isNotBlank() && it != currentId }
        if (candidates.isEmpty()) return null
        return candidates[random.nextInt(candidates.size)]
    }

    /** Dice: two distinct random characters, a random scene and a random ending. */
    fun randomStory(
        characters: List<String>,
        scenes: List<String>,
        endings: List<String>,
        random: Random = Random.Default,
    ): StoryChoices = complete(
        current = StoryChoices(),
        characters = characters,
        scenes = scenes,
        endings = endings,
        random = random,
    )
}
