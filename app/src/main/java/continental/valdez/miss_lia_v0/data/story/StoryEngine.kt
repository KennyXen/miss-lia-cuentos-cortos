package continental.valdez.miss_lia_v0.data.story

import continental.valdez.miss_lia_v0.data.creator.StoryChoices

/**
 * What the storyteller needs from the story layer: one complete story, already
 * validated and persisted.
 *
 * [StoryRepository] implements it with Room and the on-device model; the
 * ViewModel tests replace it with a lambda that answers fixed paragraphs.
 */
interface StoryEngine {

    suspend fun generateStory(
        choices: StoryChoices,
        continuation: StoryContinuation? = null,
    ): StoryResult
}
