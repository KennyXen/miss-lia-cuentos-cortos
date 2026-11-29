package continental.valdez.miss_lia_v0.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import continental.valdez.miss_lia_v0.data.local.entity.CharacterEntity
import continental.valdez.miss_lia_v0.data.local.entity.FallbackStoryEntity
import continental.valdez.miss_lia_v0.data.local.entity.ProfileEntity
import continental.valdez.miss_lia_v0.data.local.entity.SceneEntity
import continental.valdez.miss_lia_v0.data.local.entity.SeenVocabularyEntity
import continental.valdez.miss_lia_v0.data.local.entity.SettingsEntity
import continental.valdez.miss_lia_v0.data.local.entity.StoryEntity
import continental.valdez.miss_lia_v0.data.local.entity.StoryParagraphEntity
import continental.valdez.miss_lia_v0.data.local.entity.StorySeedEntity
import continental.valdez.miss_lia_v0.data.local.entity.ToneEntity
import continental.valdez.miss_lia_v0.data.local.entity.UsageSessionEntity
import continental.valdez.miss_lia_v0.data.local.entity.VocabularyEnEntity

/**
 * All reads and writes of the local 3FN model.
 *
 * The catalogue tables are only written by [DatabaseSeeder]; the story tables
 * are written by the repository after the text has been validated.
 */
@Dao
abstract class StoryDao {

    // region Catalogue counts (used by the seeder and the tests)

    @Query("SELECT COUNT(*) FROM PERFIL")
    abstract suspend fun profileCount(): Int

    @Query("SELECT COUNT(*) FROM AJUSTES")
    abstract suspend fun settingsCount(): Int

    @Query("SELECT COUNT(*) FROM ESCENARIO")
    abstract suspend fun sceneCount(): Int

    @Query("SELECT COUNT(*) FROM PERSONAJE")
    abstract suspend fun characterCount(): Int

    @Query("SELECT COUNT(*) FROM TONO")
    abstract suspend fun toneCount(): Int

    @Query("SELECT COUNT(*) FROM VOCABULARIO_EN")
    abstract suspend fun vocabularyCount(): Int

    @Query("SELECT COUNT(*) FROM INICIO_HISTORIA")
    abstract suspend fun seedCount(): Int

    @Query("SELECT COUNT(*) FROM CUENTO_RESPALDO")
    abstract suspend fun fallbackCount(): Int

    @Query("SELECT COUNT(*) FROM CUENTO")
    abstract suspend fun storyCount(): Int

    @Query("SELECT COUNT(*) FROM CUENTO_PARRAFO")
    abstract suspend fun paragraphCount(): Int

    // endregion

    // region Profile and settings

    @Query("SELECT * FROM PERFIL WHERE id = :profileId LIMIT 1")
    abstract suspend fun profile(profileId: Int = 1): ProfileEntity?

    @Query("SELECT * FROM AJUSTES WHERE perfil_id = :profileId LIMIT 1")
    abstract suspend fun settings(profileId: Int = 1): SettingsEntity?

    @Upsert
    abstract suspend fun upsertProfile(profile: ProfileEntity)

    @Upsert
    abstract suspend fun upsertSettings(settings: SettingsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertUsageSession(session: UsageSessionEntity): Long

    /** Seconds the child has already read today (`YYYY-MM-DD` prefix of `inicio`). */
    @Query(
        """
        SELECT COALESCE(SUM(segundos), 0) FROM SESION_USO
        WHERE perfil_id = :profileId AND substr(inicio, 1, 10) = :day
        """,
    )
    abstract suspend fun usageSecondsOn(day: String, profileId: Int = 1): Int

    @Query("SELECT COUNT(*) FROM SESION_USO")
    abstract suspend fun usageSessionCount(): Int

    @Query("UPDATE AJUSTES SET limite_diario_min = :minutes WHERE perfil_id = :profileId")
    abstract suspend fun updateDailyLimit(minutes: Int, profileId: Int = 1): Int

    @Query("UPDATE AJUSTES SET nivel_ingles_activo = :level WHERE perfil_id = :profileId")
    abstract suspend fun updateActiveEnglishLevel(level: Int, profileId: Int = 1): Int

    @Query("UPDATE AJUSTES SET velocidad_narracion = :rate WHERE perfil_id = :profileId")
    abstract suspend fun updateNarrationRate(rate: Float, profileId: Int = 1): Int

    // endregion

    // region Catalogues

    @Upsert
    abstract suspend fun upsertScenes(scenes: List<SceneEntity>)

    @Upsert
    abstract suspend fun upsertCharacters(characters: List<CharacterEntity>)

    @Upsert
    abstract suspend fun upsertTones(tones: List<ToneEntity>)

    @Upsert
    abstract suspend fun upsertVocabulary(words: List<VocabularyEnEntity>)

    @Upsert
    abstract suspend fun upsertSeeds(seeds: List<StorySeedEntity>)

    @Upsert
    abstract suspend fun upsertFallbacks(stories: List<FallbackStoryEntity>)

    @Query("SELECT * FROM ESCENARIO ORDER BY id")
    abstract suspend fun allScenes(): List<SceneEntity>

    @Query("SELECT * FROM PERSONAJE ORDER BY id")
    abstract suspend fun allCharacters(): List<CharacterEntity>

    @Query("SELECT * FROM TONO ORDER BY id")
    abstract suspend fun allTones(): List<ToneEntity>

    @Query("SELECT * FROM ESCENARIO WHERE codigo = :code LIMIT 1")
    abstract suspend fun sceneByCode(code: String): SceneEntity?

    @Query("SELECT * FROM PERSONAJE WHERE codigo = :code LIMIT 1")
    abstract suspend fun characterByCode(code: String): CharacterEntity?

    @Query("SELECT * FROM TONO WHERE codigo = :code LIMIT 1")
    abstract suspend fun toneByCode(code: String): ToneEntity?

    // endregion

    // region Story seeds and fallbacks

    @Query(
        """
        SELECT * FROM INICIO_HISTORIA
        WHERE escenario_id = :sceneId AND tono_id = :toneId AND variante = :variant
        LIMIT 1
        """,
    )
    abstract suspend fun seed(sceneId: Int, toneId: Int, variant: Int): StorySeedEntity?

    @Query(
        """
        SELECT * FROM INICIO_HISTORIA
        WHERE escenario_id = :sceneId AND tono_id = :toneId
        ORDER BY variante
        """,
    )
    abstract suspend fun seedsFor(sceneId: Int, toneId: Int): List<StorySeedEntity>

    @Query(
        """
        SELECT * FROM CUENTO_RESPALDO
        WHERE escenario_id = :sceneId AND tono_id = :toneId
        ORDER BY id
        LIMIT 1
        """,
    )
    abstract suspend fun fallbackStory(sceneId: Int, toneId: Int): FallbackStoryEntity?

    // endregion

    // region Vocabulary

    /**
     * The Level-1 word the child has heard the fewest times. `LEFT JOIN` keeps
     * unseen words in the result, where they sort first.
     */
    @Query(
        """
        SELECT v.* FROM VOCABULARIO_EN AS v
        LEFT JOIN VOCABULARIO_VISTO AS s
            ON s.vocabulario_id = v.id AND s.perfil_id = :profileId
        WHERE v.nivel <= :level
        ORDER BY COALESCE(s.veces, 0) ASC, v.id ASC
        LIMIT 1
        """,
    )
    abstract suspend fun leastSeenVocabulary(profileId: Int = 1, level: Int = 1): VocabularyEnEntity?

    @Query("SELECT * FROM VOCABULARIO_EN ORDER BY id")
    abstract suspend fun allVocabulary(): List<VocabularyEnEntity>

    @Query(
        """
        SELECT * FROM VOCABULARIO_VISTO
        WHERE perfil_id = :profileId AND vocabulario_id = :vocabularyId
        LIMIT 1
        """,
    )
    abstract suspend fun seenVocabulary(profileId: Int, vocabularyId: Int): SeenVocabularyEntity?

    @Upsert
    abstract suspend fun upsertSeenVocabulary(seen: SeenVocabularyEntity)

    // endregion

    // region Stories

    @Insert
    abstract suspend fun insertStory(story: StoryEntity): Long

    @Insert
    abstract suspend fun insertParagraphs(paragraphs: List<StoryParagraphEntity>)

    /** Writes the story and its four paragraphs in a single transaction. */
    @Transaction
    open suspend fun insertStoryWithParagraphs(
        story: StoryEntity,
        paragraphs: List<StoryParagraphEntity>,
    ): Int {
        val storyId = insertStory(story).toInt()
        insertParagraphs(paragraphs.map { it.copy(storyId = storyId) })
        return storyId
    }

    /** Counts one more sighting of a word without losing the previous count. */
    @Transaction
    open suspend fun recordVocabularySeen(
        vocabularyId: Int,
        profileId: Int = 1,
        timestamp: String,
    ) {
        val previous = seenVocabulary(profileId, vocabularyId)
        upsertSeenVocabulary(
            SeenVocabularyEntity(
                profileId = profileId,
                vocabularyId = vocabularyId,
                timesSeen = (previous?.timesSeen ?: 0) + 1,
                lastSeenTimestamp = timestamp,
            ),
        )
    }

    @Query("SELECT * FROM CUENTO ORDER BY id DESC")
    abstract suspend fun allStories(): List<StoryEntity>

    @Query("SELECT * FROM CUENTO WHERE estado = :status ORDER BY id DESC")
    abstract suspend fun storiesWithStatus(status: String): List<StoryEntity>

    @Query("UPDATE CUENTO SET estado = :status WHERE id = :storyId")
    abstract suspend fun updateStoryStatus(storyId: Int, status: String): Int

    @Query("SELECT * FROM CUENTO WHERE id = :storyId LIMIT 1")
    abstract suspend fun story(storyId: Int): StoryEntity?

    @Query("SELECT * FROM CUENTO_PARRAFO WHERE cuento_id = :storyId ORDER BY orden")
    abstract suspend fun paragraphsOf(storyId: Int): List<StoryParagraphEntity>

    // endregion

    // region Parental history

    @Query("DELETE FROM CUENTO")
    abstract suspend fun deleteAllStories()

    @Query("DELETE FROM SESION_USO")
    abstract suspend fun deleteAllUsageSessions()

    @Query("DELETE FROM VOCABULARIO_VISTO")
    abstract suspend fun deleteAllSeenVocabulary()

    /**
     * Erases the child's history but keeps the catalogues, the 54 openings and
     * the fallback stories, so the next story still has something to read.
     */
    @Transaction
    open suspend fun clearHistory() {
        deleteAllStories()
        deleteAllUsageSessions()
        deleteAllSeenVocabulary()
    }

    // endregion
}
