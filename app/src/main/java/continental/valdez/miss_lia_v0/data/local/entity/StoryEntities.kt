package continental.valdez.miss_lia_v0.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * The twelve tables of the local 3FN model.
 *
 * Kotlin identifiers stay in English; every `@Entity(tableName = ...)` and
 * `@ColumnInfo(name = ...)` keeps the exact Spanish name of the diagram.
 * Catalogues (scenes, characters, tones) only mirror `assets/canon.json`;
 * nothing here hard-codes a character, a place or an ending.
 */

@Entity(tableName = "PERFIL")
data class ProfileEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: Int = 1,
    @ColumnInfo(name = "alias") val alias: String = "Explorador",
    @ColumnInfo(name = "avatar_key") val avatarKey: String = "default",
)

@Entity(
    tableName = "AJUSTES",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["perfil_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SettingsEntity(
    @PrimaryKey @ColumnInfo(name = "perfil_id") val profileId: Int = 1,
    @ColumnInfo(name = "limite_diario_min") val dailyLimitMin: Int = 30,
    @ColumnInfo(name = "nivel_ingles_activo") val activeEnglishLevel: Int = 1,
    /** TTS multiplier: 0.75 (paused), 1.0 (normal) or 1.25 (dynamic). */
    @ColumnInfo(name = "velocidad_narracion", defaultValue = "1.0")
    val narrationRate: Float = 1.0f,
)

@Entity(
    tableName = "SESION_USO",
    indices = [Index(value = ["perfil_id"])],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["perfil_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class UsageSessionEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Int = 0,
    @ColumnInfo(name = "perfil_id") val profileId: Int = 1,
    @ColumnInfo(name = "inicio") val startTimestamp: String,
    @ColumnInfo(name = "segundos") val durationSeconds: Int,
)

@Entity(tableName = "VOCABULARIO_EN")
data class VocabularyEnEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: Int,
    @ColumnInfo(name = "ingles_en") val englishWord: String,
    @ColumnInfo(name = "glosa_es") val spanishGloss: String,
    /** "sustantivo", "frase_nominal", ... */
    @ColumnInfo(name = "tipo") val wordType: String,
    @ColumnInfo(name = "nivel") val level: Int = 1,
)

@Entity(
    tableName = "VOCABULARIO_VISTO",
    primaryKeys = ["perfil_id", "vocabulario_id"],
    indices = [Index(value = ["vocabulario_id"])],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["perfil_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = VocabularyEnEntity::class,
            parentColumns = ["id"],
            childColumns = ["vocabulario_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SeenVocabularyEntity(
    @ColumnInfo(name = "perfil_id") val profileId: Int = 1,
    @ColumnInfo(name = "vocabulario_id") val vocabularyId: Int,
    @ColumnInfo(name = "veces") val timesSeen: Int,
    @ColumnInfo(name = "ultima_vez") val lastSeenTimestamp: String,
)

@Entity(tableName = "ESCENARIO")
data class SceneEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: Int,
    /** Maps to the string id of [continental.valdez.miss_lia_v0.data.canon.CanonScene]. */
    @ColumnInfo(name = "codigo") val code: String,
    @ColumnInfo(name = "nombre_oficial") val officialName: String,
    @ColumnInfo(name = "nivel_min") val minLevel: Int = 1,
)

@Entity(tableName = "PERSONAJE")
data class CharacterEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: Int,
    /** Maps to the string id of [continental.valdez.miss_lia_v0.data.canon.CanonCharacter]. */
    @ColumnInfo(name = "codigo") val code: String,
    @ColumnInfo(name = "nombre_oficial") val officialName: String,
    @ColumnInfo(name = "nivel_min") val minLevel: Int = 1,
)

@Entity(tableName = "TONO")
data class ToneEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: Int,
    /** Maps to the string id of [continental.valdez.miss_lia_v0.data.canon.CanonEnding]. */
    @ColumnInfo(name = "codigo") val code: String,
)

@Entity(
    tableName = "INICIO_HISTORIA",
    indices = [
        Index(value = ["escenario_id", "tono_id", "variante"], unique = true),
        Index(value = ["tono_id"]),
    ],
    foreignKeys = [
        ForeignKey(
            entity = SceneEntity::class,
            parentColumns = ["id"],
            childColumns = ["escenario_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ToneEntity::class,
            parentColumns = ["id"],
            childColumns = ["tono_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class StorySeedEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Int = 0,
    @ColumnInfo(name = "escenario_id") val sceneId: Int,
    @ColumnInfo(name = "tono_id") val toneId: Int,
    /** 1 or 2: each place and tone has two openings. */
    @ColumnInfo(name = "variante") val variant: Int,
    /** Opening paragraph, still carrying `{P1}` and `{P2}`. */
    @ColumnInfo(name = "parrafo_inicial") val initialParagraph: String,
    /** Extra guidance for the model, still carrying `{P1}` and `{P2}`. */
    @ColumnInfo(name = "metadata_json") val metadataJson: String,
)

@Entity(
    tableName = "CUENTO_RESPALDO",
    indices = [Index(value = ["escenario_id", "tono_id"])],
    foreignKeys = [
        ForeignKey(
            entity = SceneEntity::class,
            parentColumns = ["id"],
            childColumns = ["escenario_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ToneEntity::class,
            parentColumns = ["id"],
            childColumns = ["tono_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class FallbackStoryEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Int = 0,
    @ColumnInfo(name = "escenario_id") val sceneId: Int,
    @ColumnInfo(name = "tono_id") val toneId: Int,
    /** Full four-paragraph story, still carrying `{P1}` and `{P2}`. */
    @ColumnInfo(name = "parrafo1") val fullStoryTemplate: String,
)

@Entity(
    tableName = "CUENTO",
    indices = [
        Index(value = ["perfil_id"]),
        Index(value = ["cuento_padre_id"]),
        Index(value = ["inicio_id"]),
        Index(value = ["escenario_id"]),
        Index(value = ["tono_id"]),
        Index(value = ["personaje_principal_id"]),
        Index(value = ["personaje_acomp_id"]),
        Index(value = ["vocabulario_id"]),
    ],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["perfil_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["cuento_padre_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = StorySeedEntity::class,
            parentColumns = ["id"],
            childColumns = ["inicio_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = SceneEntity::class,
            parentColumns = ["id"],
            childColumns = ["escenario_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ToneEntity::class,
            parentColumns = ["id"],
            childColumns = ["tono_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["personaje_principal_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["personaje_acomp_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = VocabularyEnEntity::class,
            parentColumns = ["id"],
            childColumns = ["vocabulario_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class StoryEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Int = 0,
    @ColumnInfo(name = "perfil_id") val profileId: Int = 1,
    @ColumnInfo(name = "cuento_padre_id") val parentStoryId: Int? = null,
    @ColumnInfo(name = "inicio_id") val seedId: Int? = null,
    @ColumnInfo(name = "escenario_id") val sceneId: Int,
    @ColumnInfo(name = "tono_id") val toneId: Int,
    @ColumnInfo(name = "personaje_principal_id") val mainCharacterId: Int,
    /** `StoryRandomizer.complete()` always fills it, so it is never null. */
    @ColumnInfo(name = "personaje_acomp_id") val companionCharacterId: Int,
    @ColumnInfo(name = "vocabulario_id") val vocabularyId: Int,
    /** "GENERATED", "FALLBACK" or "REPORTED". */
    @ColumnInfo(name = "estado") val status: String,
    @ColumnInfo(name = "resumen_generado") val generatedSummary: String,
    @ColumnInfo(name = "transicion_destino") val transitionTargetSceneCode: String,
)

@Entity(
    tableName = "CUENTO_PARRAFO",
    primaryKeys = ["cuento_id", "orden"],
    foreignKeys = [
        ForeignKey(
            entity = StoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["cuento_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class StoryParagraphEntity(
    @ColumnInfo(name = "cuento_id") val storyId: Int,
    /** 1..4 */
    @ColumnInfo(name = "orden") val orderIndex: Int,
    @ColumnInfo(name = "contenido") val content: String,
    @ColumnInfo(name = "ingles") val englishWord: String? = null,
)
