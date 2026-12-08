package sacompanion.pda.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Decoded pictures are kept here (up to about 32 MB) so a screen that comes back doesn't decode them all over again. */
private object AssetCache {
    private val images = object : LruCache<String, ImageBitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }
    private val missing = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun load(context: Context, path: String): ImageBitmap? {
        images.get(path)?.let { return it }
        if (path in missing) return null
        val decoded = try {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
        } catch (e: Exception) {
            null
        }
        if (decoded != null) images.put(path, decoded) else missing.add(path)
        return decoded
    }
}

/** Decodes the big home-screen pictures on a background thread at start-up, so the first screen doesn't stall. */
fun preloadAssets(context: Context) {
    val app = context.applicationContext
    Thread {
        for (path in listOf("skyline.webp", "classic/bg.webp", "ui/radio_frame.webp")) AssetCache.load(app, path)
    }.start()
}

/** Loads a picture from the app's assets folder (for example "weapons/31.webp"), or null if it is not there. */
@Composable
fun rememberAssetImage(path: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(path) { AssetCache.load(context, path) }
}

/**
 * Like [rememberAssetImage] but for big pictures: it shrinks the picture until its longest side is at most
 * [maxSide] pixels, and loads it off the main thread (null until it is ready, or if it is missing).
 */
@Composable
fun rememberAssetImageSampled(path: String, maxSide: Int): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(initialValue = null, path, maxSide) {
        value = withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }
    return image
}
