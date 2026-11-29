package continental.valdez.miss_lia_v0.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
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
 * Local SQLite database with the twelve tables of the 3FN model.
 *
 * The database is seeded from `assets/canon.json` and the three story assets;
 * see [DatabaseSeeder]. Version 2 adds the narration speed to `AJUSTES`; the
 * schema is exported to `app/schemas` and upgraded with [StoryMigrations].
 */
@Database(
    entities = [
        ProfileEntity::class,
        SettingsEntity::class,
        UsageSessionEntity::class,
        VocabularyEnEntity::class,
        SeenVocabularyEntity::class,
        SceneEntity::class,
        CharacterEntity::class,
        ToneEntity::class,
        StorySeedEntity::class,
        FallbackStoryEntity::class,
        StoryEntity::class,
        StoryParagraphEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class StoryDatabase : RoomDatabase() {

    abstract fun storyDao(): StoryDao

    companion object {

        const val DATABASE_NAME = "miss_ia.db"

        @Volatile
        private var instance: StoryDatabase? = null

        /** The single database of the app, created on first use. */
        fun get(context: Context): StoryDatabase {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StoryDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(*StoryMigrations.ALL)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
