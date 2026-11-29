package continental.valdez.miss_lia_v0.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Schema upgrades of the local 3FN model.
 *
 * Version 2 adds `AJUSTES.velocidad_narracion`, the TTS multiplier chosen by the
 * parents. Existing rows keep the normal speed (1.0).
 */
object StoryMigrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE AJUSTES ADD COLUMN velocidad_narracion REAL NOT NULL DEFAULT 1.0",
            )
        }
    }

    /** Every migration, in order, for [StoryDatabase.get]. */
    val ALL = arrayOf(MIGRATION_1_2)
}
