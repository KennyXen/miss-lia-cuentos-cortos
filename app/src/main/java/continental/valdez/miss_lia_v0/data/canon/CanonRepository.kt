package continental.valdez.miss_lia_v0.data.canon

import android.content.Context
import kotlinx.serialization.json.Json

/** Loads the single source of truth for characters, places and endings. */
object CanonRepository {

    private const val CANON_ASSET = "canon.json"

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cached: Canon? = null

    fun load(context: Context): Canon {
        cached?.let { return it }
        return synchronized(this) {
            cached ?: read(context).also { cached = it }
        }
    }

    private fun read(context: Context): Canon {
        val raw = context.assets.open(CANON_ASSET).bufferedReader().use { it.readText() }
        return json.decodeFromString<Canon>(raw)
    }
}
