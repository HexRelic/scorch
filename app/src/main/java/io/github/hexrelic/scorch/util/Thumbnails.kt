package io.github.hexrelic.scorch.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Decodes downsampled image thumbnails straight from disk.
 *
 * No image loading library: Coil or Glide would each pull a large transitive graph into an app
 * whose whole point is having nothing in it, and both keep a disk cache, which is the last thing
 * a shredder should be doing with the pictures you are about to destroy.
 *
 * The cache here is memory only, bounded to an eighth of the heap, and dies with the process.
 * Nothing about a previewed image is ever written anywhere.
 */
object Thumbnails {

    private val IMAGE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "jfif",
    )

    private val cache: LruCache<String, Bitmap> = run {
        val limitKb = (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt().coerceIn(4096, 65536)
        object : LruCache<String, Bitmap>(limitKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }
    }

    fun isImage(file: File): Boolean =
        file.isFile && file.name.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS

    fun clear() = cache.evictAll()

    suspend fun load(file: File, targetPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (!isImage(file) || targetPx <= 0) return@withContext null
        val key = "${file.absolutePath}|${file.lastModified()}|${file.length()}|$targetPx"
        cache.get(key)?.let { return@withContext it }

        val decoded = runCatching { decode(file, targetPx) }.getOrNull() ?: return@withContext null
        cache.put(key, decoded)
        decoded
    }

    /** A one-off larger decode for the preview popup, kept out of the cache. */
    suspend fun loadUncached(file: File, targetPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (!isImage(file) || targetPx <= 0) return@withContext null
        runCatching { decode(file, targetPx) }.getOrNull()
    }

    private fun decode(file: File, targetPx: Int): Bitmap? {
        val path = file.absolutePath

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetPx && bounds.outHeight / (sample * 2) >= targetPx) {
            sample *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeFile(path, options) ?: return null
        return applyExifRotation(path, bitmap)
    }

    /**
     * Framework ExifInterface, not the androidx one: it only understands JPEG, which is exactly
     * the case that needs it, and it costs no dependency.
     */
    private fun applyExifRotation(path: String, bitmap: Bitmap): Bitmap {
        val degrees = runCatching {
            when (
                ExifInterface(path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)

        if (degrees == 0f) return bitmap
        return runCatching {
            val matrix = Matrix().apply { postRotate(degrees) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap) bitmap.recycle()
            rotated
        }.getOrDefault(bitmap)
    }
}
