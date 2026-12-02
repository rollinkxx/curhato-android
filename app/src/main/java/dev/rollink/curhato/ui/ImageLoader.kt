package dev.rollink.curhato.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.rollink.curhato.data.ImageAttach
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Message images are decoded at a bounded size and cached. Decoding the full
 * file used to cost tens of megabytes per photo and re-downloaded on every
 * scroll.
 */
object ImageLoader {
    private const val MAX_EDGE = 2048
    private const val CACHE_BYTES = 32 * 1024 * 1024

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val cache = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun cached(url: String): Bitmap? = cache.get(url)

    suspend fun load(url: String): Bitmap? = withContext(Dispatchers.IO) {
        cache.get(url)?.let { return@withContext it }
        if (url.startsWith("data:image")) {
            return@withContext ImageAttach.previewDataUri(url)?.also { cache.put(url, it) }
        }
        val bytes = when {
            url.startsWith("http") -> runCatching {
                client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    response.body?.bytes()
                }
            }.getOrNull()
            else -> null
        } ?: return@withContext null
        val bitmap = runCatching { decodeSampled(bytes, MAX_EDGE) }.getOrNull() ?: return@withContext null
        cache.put(url, bitmap)
        bitmap
    }

    private fun decodeSampled(bytes: ByteArray, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return null
        var sample = 1
        while (longest / (sample * 2) >= maxEdge) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
}

/** Keeps the bitmap across recompositions and drops the previous request when the URL changes. */
@Composable
fun rememberImageBitmap(url: String): Pair<Bitmap?, Boolean> {
    var bitmap by remember(url) { mutableStateOf(ImageLoader.cached(url)) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        if (bitmap == null) {
            val loaded = ImageLoader.load(url)
            bitmap = loaded
            failed = loaded == null
        }
    }
    return bitmap to failed
}
