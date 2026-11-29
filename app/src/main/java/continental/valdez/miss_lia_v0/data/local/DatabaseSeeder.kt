package continental.valdez.miss_lia_v0.data.local

import android.content.Context
import androidx.room.withTransaction
import continental.valdez.miss_lia_v0.data.canon.CanonRepository
import continental.valdez.miss_lia_v0.data.local.entity.CharacterEntity
import continental.valdez.miss_lia_v0.data.local.entity.FallbackStoryEntity
import continental.valdez.miss_lia_v0.data.local.entity.ProfileEntity
import continental.valdez.miss_lia_v0.data.local.entity.SceneEntity
import continental.valdez.miss_lia_v0.data.local.entity.SettingsEntity
import continental.valdez.miss_lia_v0.data.local.entity.StorySeedEntity
import continental.valdez.miss_lia_v0.data.local.entity.ToneEntity
import continental.valdez.miss_lia_v0.data.local.entity.VocabularyEnEntity
import kotlinx.serialization.KSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Fills the twelve tables the first time the app opens.
 *
 * `ESCENARIO`, `PERSONAJE` and `TONO` come straight from `assets/canon.json`
 * through [CanonRepository]; the openings, the fallback stories and the
 * vocabulary come from the three JSON assets. Nothing is hard-coded here.
 */
class DatabaseSeeder(
    private val context: Context,
    private val database: StoryDatabase,
) {

    private val json = Json { ignoreUnknownKeys = true }

    /** Seeds only when the database is still empty; safe to call on every start. */
    suspend fun seedIfNeeded() {
        if (database.storyDao().seedCount() > 0) return
        seed()
    }

    /** Writes the whole catalogue in one transaction. */
    suspend fun seed() {
        val canon = CanonRepository.load(context)
        require(canon.scenes.isNotEmpty()) { "canon.json no tiene escenarios" }
        require(canon.characters.isNotEmpty()) { "canon.json no tiene personajes" }
        require(canon.endings.isNotEmpty()) { "canon.json no tiene finales" }

        val scenes = canon.scenes.mapIndexed { index, scene ->
            SceneEntity(id = index + 1, code = scene.id, officialName = scene.name)
        }
        val characters = canon.characters.mapIndexed { index, character ->
            CharacterEntity(
                id = index + 1,
                code = character.id,
                officialName = character.fullName.ifBlank { character.displayName },
            )
        }
        // TONO is the endings of the canon, one row per ending.
        val tones = canon.endings.mapIndexed { index, ending ->
            ToneEntity(id = index + 1, code = ending.id)
        }

        val sceneIds = scenes.associate { it.code to it.id }
        val toneIds = tones.associate { it.code to it.id }
        val combinationIds = combinationIds(canon.scenes.map { it.id }, canon.endings.map { it.id })

        val vocabulary = readAsset(VOCABULARY_ASSET, VocabularyFile.serializer())
            .words
            .map { word ->
                VocabularyEnEntity(
                    id = word.id,
                    englishWord = word.english,
                    spanishGloss = word.spanish,
                    wordType = word.type,
                    level = word.level,
                )
            }

        val seeds = readAsset(SEEDS_ASSET, StorySeedsFile.serializer())
            .seeds
            .mapNotNull { asset ->
                val sceneId = sceneIds[asset.scene] ?: return@mapNotNull null
                val toneId = toneIds[asset.tone] ?: return@mapNotNull null
                val combination = combinationIds[asset.scene to asset.tone] ?: return@mapNotNull null
                require(asset.variant in 1..VARIANTS_PER_COMBINATION) {
                    "variante fuera de rango: ${asset.variant} (${asset.scene}/${asset.tone})"
                }
                StorySeedEntity(
                    id = combination * VARIANTS_PER_COMBINATION + asset.variant,
                    sceneId = sceneId,
                    toneId = toneId,
                    variant = asset.variant,
                    initialParagraph = asset.paragraph,
                    metadataJson = json.encodeToString(SeedMetadata(asset.objective)),
                )
            }

        val fallbacks = readAsset(FALLBACKS_ASSET, FallbackStoriesFile.serializer())
            .stories
            .mapNotNull { asset ->
                val sceneId = sceneIds[asset.scene] ?: return@mapNotNull null
                val toneId = toneIds[asset.tone] ?: return@mapNotNull null
                val combination = combinationIds[asset.scene to asset.tone] ?: return@mapNotNull null
                require(asset.paragraphs.size == STORY_PARAGRAPHS) {
                    "el respaldo de ${asset.scene}/${asset.tone} no tiene $STORY_PARAGRAPHS párrafos"
                }
                FallbackStoryEntity(
                    id = combination + 1,
                    sceneId = sceneId,
                    toneId = toneId,
                    fullStoryTemplate = asset.paragraphs.joinToString(PARAGRAPH_SEPARATOR),
                )
            }

        val expectedSeeds = scenes.size * tones.size * VARIANTS_PER_COMBINATION
        val expectedFallbacks = scenes.size * tones.size
        require(seeds.size == expectedSeeds) {
            "$SEEDS_ASSET tiene ${seeds.size} semillas y se esperaban $expectedSeeds"
        }
        require(fallbacks.size == expectedFallbacks) {
            "$FALLBACKS_ASSET tiene ${fallbacks.size} cuentos y se esperaban $expectedFallbacks"
        }

        database.withTransaction {
            val dao = database.storyDao()
            dao.upsertProfile(ProfileEntity())
            dao.upsertSettings(SettingsEntity())
            dao.upsertScenes(scenes)
            dao.upsertCharacters(characters)
            dao.upsertTones(tones)
            dao.upsertVocabulary(vocabulary)
            dao.upsertSeeds(seeds)
            dao.upsertFallbacks(fallbacks)
        }
    }

    /**
     * Deterministic index for every (scene, tone) pair. Openings and fallbacks
     * use it as base of their primary key, so seeding twice updates instead of
     * duplicating rows.
     */
    private fun combinationIds(
        sceneCodes: List<String>,
        toneCodes: List<String>,
    ): Map<Pair<String, String>, Int> {
        val ids = LinkedHashMap<Pair<String, String>, Int>(sceneCodes.size * toneCodes.size)
        var index = 0
        for (scene in sceneCodes) {
            for (tone in toneCodes) {
                ids[scene to tone] = index++
            }
        }
        return ids
    }

    private fun <T> readAsset(name: String, serializer: KSerializer<T>): T {
        val raw = context.assets.open(name).bufferedReader().use { it.readText() }
        return json.decodeFromString(serializer, raw)
    }

    companion object {
        const val VOCABULARY_ASSET = "vocabulary_en.json"
        const val SEEDS_ASSET = "story_seeds.json"
        const val FALLBACKS_ASSET = "fallback_stories.json"

        const val VARIANTS_PER_COMBINATION = 2
        const val STORY_PARAGRAPHS = 4
        const val PARAGRAPH_SEPARATOR = "\n\n"
    }
}
