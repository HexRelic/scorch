package io.github.hexrelic.scorch.util

import android.content.Context
import android.media.MediaScannerConnection
import java.io.File

/**
 * Nudges MediaStore after the filesystem has been changed underneath it.
 *
 * Writing through java.io with all-files access bypasses the MediaProvider, so the index keeps
 * the pre-operation size, date and metadata. Two visible consequences: a file that was cleaned
 * in place keeps showing stale EXIF in a gallery, and a file that was shredded keeps an orphan
 * row that makes galleries render a broken thumbnail, which looks exactly like the app having
 * deleted something it should not have.
 *
 * scanFile on a path that no longer exists drops the row, which is the behaviour wanted after
 * shredding. This is best effort and never throws.
 */
object MediaIndex {

    fun refresh(context: Context, paths: Collection<String>) {
        if (paths.isEmpty()) return
        runCatching {
            val targets = LinkedHashSet<String>()
            paths.forEach { path ->
                val file = File(path)
                targets.add(file.absolutePath)
                // A shredded file's parent may also have lost children, and a scan of the
                // directory refreshes entries the provider still believes are present.
                file.parentFile?.absolutePath?.let(targets::add)
            }
            MediaScannerConnection.scanFile(
                context.applicationContext,
                targets.toTypedArray(),
                null,
                null,
            )
        }
    }
}
