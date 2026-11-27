package io.github.hexrelic.scorch.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

/**
 * Large previews for the preview popup. Like [Thumbnails], nothing is written anywhere: the
 * result lives in memory until the popup closes.
 *
 * Everything decoded here is untrusted. Pictures, video frames and audio art go through the
 * platform decoders (video runs in the system's media process, not in Scorch); PDFs go through
 * the platform's PdfRenderer, the same one the system print preview uses. Text is read raw,
 * capped at [TEXT_BYTES], and never interpreted.
 */
object Previews {

    sealed interface Preview {
        data class Picture(val bitmap: Bitmap, val caption: String?) : Preview
        data class Text(val text: String, val truncated: Boolean) : Preview
        data class None(val reason: String) : Preview
    }

    const val TEXT_BYTES = 16 * 1024
    private const val MAX_HEIGHT_FACTOR = 3

    suspend fun load(file: File, maxPx: Int): Preview = withContext(Dispatchers.IO) {
        if (!file.isFile) return@withContext Preview.None("Not a regular file.")
        if (!file.canRead()) return@withContext Preview.None("Scorch cannot read this file.")
        if (file.length() == 0L) return@withContext Preview.None("The file is empty.")
        runCatching {
            when (FileKind.of(file.name)) {
                FileKind.IMAGE -> image(file, maxPx)
                FileKind.VIDEO -> video(file, maxPx)
                FileKind.AUDIO -> audio(file, maxPx)
                FileKind.PDF -> pdf(file, maxPx)
                FileKind.TEXT, FileKind.CODE, FileKind.DATA -> text(file)
                else -> text(file).takeIf { it is Preview.Text } ?: Preview.None("No preview for this kind of file.")
            }
        }.getOrElse { Preview.None("Could not open a preview: ${it.javaClass.simpleName}.") }
    }

    private suspend fun image(file: File, maxPx: Int): Preview {
        // SVG and friends: not decodable as a bitmap, but readable as text.
        val bitmap = Thumbnails.loadUncached(file, maxPx)
            ?: return text(file).takeIf { it is Preview.Text } ?: Preview.None("Not a picture Android can decode.")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val caption = if (bounds.outWidth > 0) "${bounds.outWidth} × ${bounds.outHeight}" else null
        return Preview.Picture(bitmap, caption)
    }

    private fun video(file: File, maxPx: Int): Preview = retriever(file) { r ->
        val frame = r.getFrameAtTime(-1)?.let { scaleDown(it, maxPx) }
        val caption = listOfNotNull(
            duration(r),
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.let { w ->
                "$w × ${r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)}"
            },
        ).joinToString("  ·  ").ifEmpty { null }
        if (frame != null) Preview.Picture(frame, caption) else Preview.None(caption ?: "No frame could be decoded.")
    }

    private fun audio(file: File, maxPx: Int): Preview = retriever(file) { r ->
        val caption = listOfNotNull(
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
            duration(r),
        ).joinToString("  ·  ").ifEmpty { null }
        val art = r.embeddedPicture?.let { bytes -> decodeBytes(bytes, maxPx) }
        if (art != null) Preview.Picture(art, caption) else Preview.None(caption ?: "Audio file without cover art.")
    }

    private fun pdf(file: File, maxPx: Int): Preview {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return try {
            PdfRenderer(fd).use { renderer ->
                if (renderer.pageCount == 0) return Preview.None("The PDF has no pages.")
                renderer.openPage(0).use { page ->
                    val width = maxPx
                    val height = (width.toLong() * page.height / page.width.coerceAtLeast(1))
                        .toInt().coerceIn(1, width * MAX_HEIGHT_FACTOR)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    val pages = renderer.pageCount
                    Preview.Picture(bitmap, if (pages == 1) "1 page" else "Page 1 of $pages")
                }
            }
        } catch (_: SecurityException) {
            Preview.None("The PDF is password protected.")
        } finally {
            runCatching { fd.close() }
        }
    }

    private fun text(file: File): Preview {
        val length = minOf(file.length(), TEXT_BYTES.toLong()).toInt()
        val bytes = ByteArray(length)
        RandomAccessFile(file, "r").use { it.readFully(bytes) }
        if (!TextSniffer.looksLikeText(bytes)) return Preview.None("This file is binary, so there is no text to show.")
        return Preview.Text(TextSniffer.printable(bytes), truncated = file.length() > length)
    }

    private fun <T> retriever(file: File, block: (MediaMetadataRetriever) -> T): T {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(file.absolutePath)
            return block(r)
        } finally {
            runCatching { r.release() }
        }
    }

    private fun duration(r: MediaMetadataRetriever): String? =
        r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { ms ->
            val s = ms / 1000
            if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
        }

    private fun decodeBytes(bytes: ByteArray, maxPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxPx || bounds.outHeight / (sample * 2) >= maxPx) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun scaleDown(bitmap: Bitmap, maxPx: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxPx) return bitmap
        val scale = maxPx.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
        if (scaled != bitmap) bitmap.recycle()
        return scaled
    }
}
