package continental.valdez.miss_lia_v0.data.story

import android.content.Context
import continental.valdez.miss_lia_v0.BuildConfig

/**
 * Persists the active Cloudflare / Colab tunnel base URL in `SharedPreferences`,
 * falling back to [BuildConfig.COLAB_DEFAULT_URL] (`colab.api.url` in `local.properties`).
 */
object ColabEndpointStore {

    private const val PREFS_NAME = "colab_endpoint_prefs"
    private const val KEY_BASE_URL = "colab_base_url"

    fun currentUrl(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_BASE_URL, null)
        val raw = if (stored != null) stored else BuildConfig.COLAB_DEFAULT_URL
        return sanitizeBaseUrl(raw)
    }

    fun saveUrl(context: Context, url: String): String {
        val clean = sanitizeBaseUrl(url)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_BASE_URL, clean).apply()
        return clean
    }

    internal fun sanitizeBaseUrl(raw: String): String {
        var current = raw.trim()
        while (true) {
            val next = current
                .trimEnd('/')
                .removeSuffix("/generate")
                .removeSuffix("/health")
                .trimEnd('/')
                .trim()
            if (next == current) return next
            current = next
        }
    }
}

/**
 * Common facade consumed by `ParentalSettingsScreen` when `BuildConfig.IS_COLAB_FLAVOR` is true.
 */
object ColabEndpointConfig {
    fun currentUrl(context: Context): String = ColabEndpointStore.currentUrl(context)

    fun saveUrl(context: Context, url: String): String = ColabEndpointStore.saveUrl(context, url)
}
