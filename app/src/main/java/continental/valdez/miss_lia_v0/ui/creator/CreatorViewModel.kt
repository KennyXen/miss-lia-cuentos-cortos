package continental.valdez.miss_lia_v0.ui.creator

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import continental.valdez.miss_lia_v0.data.canon.CanonCharacter
import continental.valdez.miss_lia_v0.data.canon.CanonEnding
import continental.valdez.miss_lia_v0.data.canon.CanonRepository
import continental.valdez.miss_lia_v0.data.canon.CanonScene
import continental.valdez.miss_lia_v0.data.creator.CharacterSelection
import continental.valdez.miss_lia_v0.data.creator.PairSelection
import continental.valdez.miss_lia_v0.data.creator.StoryChoices
import continental.valdez.miss_lia_v0.data.creator.StoryRandomizer
import continental.valdez.miss_lia_v0.data.library.LibraryImageSource
import continental.valdez.miss_lia_v0.data.library.LibraryRepository
import continental.valdez.miss_lia_v0.data.library.LibrarySlot
import continental.valdez.miss_lia_v0.data.library.SlotKind
import continental.valdez.miss_lia_v0.data.library.toLibrarySlots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the creator screen draws. */
data class CreatorUiState(
    val loading: Boolean = true,
    val characters: List<CanonCharacter> = emptyList(),
    val scenes: List<CanonScene> = emptyList(),
    val endings: List<CanonEnding> = emptyList(),
    /** Keyed by character id. */
    val characterImages: Map<String, LibraryImageSource> = emptyMap(),
    /** Keyed by scene id. */
    val sceneImages: Map<String, LibraryImageSource> = emptyMap(),
    val pair: PairSelection = PairSelection(),
    val sceneId: String? = null,
    val endingId: String? = null,
    val error: String? = null,
) {
    fun character(id: String?): CanonCharacter? = characters.firstOrNull { it.id == id }

    fun scene(id: String?): CanonScene? = scenes.firstOrNull { it.id == id }

    fun ending(id: String?): CanonEnding? = endings.firstOrNull { it.id == id }
}

/**
 * State of the creator screen and the two ways to leave it: the dice
 * (everything random) and the play button (only the missing parts random).
 */
class CreatorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = LibraryRepository(application)

    private val _uiState = MutableStateFlow(CreatorUiState())
    val uiState: StateFlow<CreatorUiState> = _uiState.asStateFlow()

    /** Emits the story the storyteller must open. */
    private val _openStory = MutableSharedFlow<StoryChoices>(extraBufferCapacity = 1)
    val openStory: SharedFlow<StoryChoices> = _openStory.asSharedFlow()

    private var slots: List<LibrarySlot> = emptyList()

    init {
        loadCanon()
    }

    fun toggleCharacter(id: String) {
        _uiState.update { state ->
            state.copy(pair = CharacterSelection.toggle(state.pair, id))
        }
    }

    /** One place at a time; tapping the selected one keeps it. */
    fun selectScene(id: String) {
        _uiState.update { state ->
            if (state.scenes.any { it.id == id }) state.copy(sceneId = id) else state
        }
    }

    /** One ending at a time; tapping the selected one keeps it. */
    fun selectEnding(id: String) {
        _uiState.update { state ->
            if (state.endings.any { it.id == id }) state.copy(endingId = id) else state
        }
    }

    /** Dice: two different characters, a scene and an ending, all random. */
    fun rollDice() {
        val state = _uiState.value
        if (state.characters.isEmpty()) return

        val choices = StoryRandomizer.randomStory(
            characters = state.characters.map { it.id },
            scenes = state.scenes.map { it.id },
            endings = state.endings.map { it.id },
        )
        apply(choices)
        _openStory.tryEmit(choices)
    }

    /** Play: keeps what the child chose and completes the rest at random. */
    fun play() {
        val state = _uiState.value
        if (state.characters.isEmpty()) return

        val choices = StoryRandomizer.complete(
            current = StoryChoices(
                characterIds = state.pair.ids,
                sceneId = state.sceneId,
                endingId = state.endingId,
            ),
            characters = state.characters.map { it.id },
            scenes = state.scenes.map { it.id },
            endings = state.endings.map { it.id },
        )
        apply(choices)
        _openStory.tryEmit(choices)
    }

    /**
     * «Terminar historia»: the creator goes back to an empty selection.
     * The canon and its artwork stay loaded.
     */
    fun clearSelection() {
        _uiState.update { state ->
            state.copy(
                pair = PairSelection(),
                sceneId = null,
                endingId = null,
            )
        }
    }

    /** Loads the bundled artwork for every character and place. */
    private fun loadImages() {
        val currentSlots = slots
        if (currentSlots.isEmpty()) return

        viewModelScope.launch {
            val images = withContext(Dispatchers.IO) { repository.images(currentSlots) }
            val characterImages = characterFiles(currentSlots, images)
            val sceneImages = sceneFiles(currentSlots, images)

            _uiState.update { state ->
                state.copy(
                    characterImages = characterImages,
                    sceneImages = sceneImages,
                )
            }
        }
    }

    private fun loadCanon() {
        viewModelScope.launch {
            val canon = withContext(Dispatchers.IO) {
                runCatching { CanonRepository.load(getApplication()) }.getOrNull()
            }
            if (canon == null) {
                _uiState.update {
                    it.copy(loading = false, error = "No se pudo leer canon.json.")
                }
                return@launch
            }

            slots = canon.toLibrarySlots()
            _uiState.update {
                it.copy(
                    loading = false,
                    characters = canon.characters,
                    scenes = canon.scenes,
                    endings = canon.endings,
                )
            }
            loadImages()
        }
    }

    private fun apply(choices: StoryChoices) {
        _uiState.update { state ->
            state.copy(
                pair = PairSelection(
                    mainId = choices.characterIds.getOrNull(0),
                    companionId = choices.characterIds.getOrNull(1),
                ),
                sceneId = choices.sceneId,
                endingId = choices.endingId,
            )
        }
    }

    private fun characterFiles(
        slots: List<LibrarySlot>,
        images: Map<String, LibraryImageSource>,
    ): Map<String, LibraryImageSource> = slots
        .filter { it.kind == SlotKind.CHARACTER }
        .mapNotNull { slot -> images[slot.fileName]?.let { file -> slot.id to file } }
        .toMap()

    private fun sceneFiles(
        slots: List<LibrarySlot>,
        images: Map<String, LibraryImageSource>,
    ): Map<String, LibraryImageSource> = slots
        .filter { it.kind == SlotKind.SCENE }
        .mapNotNull { slot -> images[slot.fileName]?.let { file -> slot.id to file } }
        .toMap()
}
