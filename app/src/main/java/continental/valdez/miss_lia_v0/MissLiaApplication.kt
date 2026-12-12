package continental.valdez.miss_lia_v0

import android.app.Application
import android.util.Log
import continental.valdez.miss_lia_v0.data.canon.CanonRepository
import continental.valdez.miss_lia_v0.data.local.DatabaseSeeder
import continental.valdez.miss_lia_v0.data.local.StoryDatabase
import continental.valdez.miss_lia_v0.data.settings.SettingsRepository
import continental.valdez.miss_lia_v0.data.story.StoryEngine
import continental.valdez.miss_lia_v0.data.story.StoryGeneratorFactory
import continental.valdez.miss_lia_v0.data.story.StoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Seeds the local database the first time the app starts and owns the single
 * story repository of the process.
 *
 * The screens receive [storyRepository] through their `ViewModel.Factory`, so a
 * test can inject its own engine instead of touching the database.
 */
class MissLiaApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The single Room database of the app. */
    val storyDatabase: StoryDatabase by lazy { StoryDatabase.get(this) }

    /**
     * Prompt → on-device model → validation → `CUENTO` + `CUENTO_PARRAFO`.
     *
     * The model is not loaded here: if `model.litertlm` is not provisioned yet,
     * [StoryRepository] falls back to `CUENTO_RESPALDO` immediately.
     */
    val storyRepository: StoryEngine by lazy {
        StoryRepository(
            database = storyDatabase,
            generator = StoryGeneratorFactory.create(this),
            canon = CanonRepository.load(this),
            timeoutMillis = StoryGeneratorFactory.defaultTimeoutMillis,
        )
    }

    /**
     * `AJUSTES` + `SESION_USO`: daily limit, English level and narration speed.
     * The creator, the storyteller and the parental screens share this instance.
     */
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(dao = storyDatabase.storyDao(), scope = applicationScope)
    }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            runCatching {
                DatabaseSeeder(
                    context = this@MissLiaApplication,
                    database = storyDatabase,
                ).seedIfNeeded()
            }.onSuccess {
                Log.i(TAG, "Base local lista (catálogos, 54 semillas y respaldos)")
            }.onFailure {
                Log.e(TAG, "No se pudo sembrar la base de datos local", it)
            }
        }
    }

    private companion object {
        const val TAG = "MissLiaApplication"
    }
}
