package continental.valdez.miss_lia_v0.data.story

import android.content.Context

/**
 * Offline flavor stub: no network endpoint exists in the offline build.
 */
object ColabEndpointConfig {
    fun currentUrl(context: Context): String = ""

    fun saveUrl(context: Context, url: String): String = ""
}
