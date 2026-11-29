package continental.valdez.miss_lia_v0.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import continental.valdez.miss_lia_v0.data.library.LibraryImageSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import kotlin.math.max

/**
 * Decoded canon artwork, shared by every card of the creator.
 *
 * The creator shows at most a dozen small previews at once, so a small in-memory
 * cache avoids decoding the same file again while paging.
 */
private object LibraryImageCache {

    private val cache = object : LruCache<String, ImageBitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

/**
 * Decoded bitmap of one canon image, shared by every caller through the same
 * cache. Composables that need the pixels (for example a Canvas) use this
 * directly; [LibraryImage] wraps it in an `Image`.
 */
@Composable
fun rememberLibraryBitmap(source: LibraryImageSource, maxEdge: Int = 512): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    val key = "${source.key}:$maxEdge"
    val bitmap by produceState(
        initialValue = LibraryImageCache.get(key),
        key1 = key,
    ) {
        val cached = LibraryImageCache.get(key)
        if (cached != null) {
            value = cached
        } else {
            val decoded = withContext(Dispatchers.IO) { decodeSampled(context, source, maxEdge) }
            if (decoded != null) {
                LibraryImageCache.put(key, decoded)
            }
            value = decoded
        }
    }
    return bitmap
}

/**
 * Draws one packaged canon image, decoded off the main thread.
 *
 * Nothing is shown until the bitmap is ready; callers paint their own neutral
 * background underneath, so a slow or broken file never leaves a hole.
 */
@Composable
fun LibraryImage(
    source: LibraryImageSource,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    maxEdge: Int = 512,
) {
    val bitmap = rememberLibraryBitmap(source, maxEdge)
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}

private fun decodeSampled(
    context: Context,
    source: LibraryImageSource,
    maxEdge: Int,
): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    openStream(context, source).use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) {
        sample *= 2
    }

    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    openStream(context, source).use {
        BitmapFactory.decodeStream(it, null, options)?.asImageBitmap()
    }
}.getOrNull()

private fun openStream(context: Context, source: LibraryImageSource): InputStream =
    context.assets.open(source.assetPath)
