package io.github.hexrelic.scorch.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import io.github.hexrelic.scorch.util.IncomingPaths
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer

/** Links another app handed over through "Open with" or "Share", waiting to be resolved. */
object IncomingFiles {
    private val _pending = MutableStateFlow<List<Uri>>(emptyList())
    val pending: StateFlow<List<Uri>> = _pending.asStateFlow()

    /** Pulls the links out of a VIEW, SEND or SEND_MULTIPLE intent. Returns false if none. */
    fun accept(intent: Intent?): Boolean {
        val uris = linksIn(intent ?: return false)
        if (uris.isEmpty()) return false
        _pending.value = uris
        return true
    }

    fun take(): List<Uri> {
        val uris = _pending.value
        _pending.value = emptyList()
        return uris
    }

    @Suppress("DEPRECATION")
    private fun linksIn(intent: Intent): List<Uri> {
        val found = LinkedHashSet<Uri>()
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let(found::add)
            Intent.ACTION_SEND -> {
                val single: Uri? = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                single?.let(found::add)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val many: List<Uri>? = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                many?.let(found::addAll)
            }
            else -> return emptyList()
        }
        val clip = intent.clipData
        if (clip != null && intent.action != Intent.ACTION_VIEW) {
            for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let(found::add)
        }
        return found.toList()
    }
}

/**
 * Finds the file behind a content:// link from another app. See [IncomingPaths] for why every
 * guess is checked against the bytes the link serves before it is accepted.
 */
class IncomingResolver(private val context: Context) {

    sealed interface Outcome {
        val label: String
        data class Found(val file: File, override val label: String) : Outcome
        data class NotFound(override val label: String, val reason: String) : Outcome
    }

    private val resolver: ContentResolver = context.contentResolver
    private val primaryRoot: String = Environment.getExternalStorageDirectory().absolutePath
    private val volumeRoots: List<String> =
        (FileRepository.volumes(context).map { it.root.absolutePath } + primaryRoot).distinct()

    fun resolve(uri: Uri): Outcome {
        val meta = runCatching { metadata(uri) }.getOrNull()
        val label = meta?.name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file"

        if (uri.scheme == ContentResolver.SCHEME_FILE) {
            // file:// links bypass the sender's own permissions entirely and Android stopped
            // allowing them between apps in version 7. Not accepted.
            return Outcome.NotFound(label, "The app sent an old style file link. Browse to the file in Scorch instead.")
        }
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            return Outcome.NotFound(label, "Not a file link.")
        }
        if (uri.authority == "${context.packageName}.provider" || uri.authority?.startsWith(context.packageName) == true) {
            return Outcome.NotFound(label, "Scorch cannot shred its own files this way.")
        }

        val trusted = uri.authority in SYSTEM_AUTHORITIES
        val candidates = IncomingPaths.inVolumes(candidatePaths(uri, meta), volumeRoots)
        if (candidates.isEmpty()) {
            return Outcome.NotFound(
                label,
                "Could not find where this file is stored. The app may have sent a copy, or the file is " +
                    "in a place Scorch cannot reach. Browse to it in Scorch instead.",
            )
        }
        for (candidate in candidates) {
            if (candidate.length() == 0L && !trusted) continue
            if (matches(uri, candidate, meta?.size)) return Outcome.Found(candidate, candidate.name)
        }
        return Outcome.NotFound(
            label,
            "Found a file with this name, but its contents differ from what the app sent, so it may be a copy. " +
                "Nothing will be shredded. Browse to the file in Scorch instead.",
        )
    }

    private data class Meta(val name: String?, val size: Long?)

    private fun metadata(uri: Uri): Meta? =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (!c.moveToFirst()) return null
            val nameIndex = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = c.getColumnIndex(OpenableColumns.SIZE)
            Meta(
                name = if (nameIndex >= 0 && !c.isNull(nameIndex)) c.getString(nameIndex) else null,
                size = if (sizeIndex >= 0 && !c.isNull(sizeIndex)) c.getLong(sizeIndex) else null,
            )
        }

    private fun candidatePaths(uri: Uri, meta: Meta?): List<String> {
        val out = LinkedHashSet<String>()

        if (DocumentsContract.isDocumentUri(context, uri)) {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (docId != null) {
                when (uri.authority) {
                    EXTERNAL_STORAGE_DOCS, DOWNLOADS_DOCS -> out += IncomingPaths.fromDocumentId(docId, primaryRoot)
                    MEDIA_DOCS -> docId.substringAfter(':', "").toLongOrNull()?.let { id ->
                        mediaStorePath(MediaStore.Files.getContentUri("external"), id)?.let(out::add)
                    }
                }
                if (uri.authority == DOWNLOADS_DOCS && docId.startsWith("msf:")) {
                    docId.removePrefix("msf:").toLongOrNull()?.let { id ->
                        mediaStorePath(MediaStore.Files.getContentUri("external"), id)?.let(out::add)
                    }
                }
            }
        }

        // MediaStore links and the many providers that still answer the old "_data" column.
        dataColumn(uri)?.let(out::add)

        uri.path?.let { out += IncomingPaths.fromLinkPath(Uri.decode(it), primaryRoot) }

        // Last resort: files MediaStore knows by this exact name and size.
        val name = meta?.name
        val size = meta?.size
        if (name != null && size != null && size > 0) out += mediaStoreByNameAndSize(name, size)

        return out.toList()
    }

    @Suppress("DEPRECATION")
    private fun dataColumn(uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
            val i = c.getColumnIndex(MediaStore.MediaColumns.DATA)
            if (i >= 0 && c.moveToFirst() && !c.isNull(i)) c.getString(i) else null
        }
    }.getOrNull()?.takeIf { it.startsWith("/") }

    @Suppress("DEPRECATION")
    private fun mediaStorePath(collection: Uri, id: Long): String? = runCatching {
        resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns.DATA),
            "${MediaStore.MediaColumns._ID}=?",
            arrayOf(id.toString()),
            null,
        )?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null }
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun mediaStoreByNameAndSize(name: String, size: Long): List<String> = runCatching {
        resolver.query(
            MediaStore.Files.getContentUri("external"),
            arrayOf(MediaStore.MediaColumns.DATA),
            "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.SIZE}=?",
            arrayOf(name, size.toString()),
            null,
        )?.use { c ->
            val paths = ArrayList<String>()
            while (c.moveToNext() && paths.size < 8) if (!c.isNull(0)) paths += c.getString(0)
            paths
        }
    }.getOrNull().orEmpty()

    private fun matches(uri: Uri, candidate: File, linkSize: Long?): Boolean = runCatching {
        resolver.openFileDescriptor(uri, "r")?.use { pfd ->
            FileInputStream(pfd.fileDescriptor).use { stream ->
                val channel = stream.channel
                IncomingPaths.sameContent(candidate, linkSize ?: pfd.statSize.takeIf { it >= 0 }) { offset, length ->
                    readAt(channel, offset, length)
                }
            }
        } ?: false
    }.getOrDefault(false)

    private fun readAt(channel: java.nio.channels.FileChannel, offset: Long, length: Int): ByteArray? {
        val buffer = ByteBuffer.allocate(length)
        // The first read is at 0 and needs no seek, so a pipe still gets its start compared.
        if (offset != 0L) {
            try {
                channel.position(offset)
            } catch (_: Exception) {
                return null // a pipe: cannot seek
            }
        }
        while (buffer.hasRemaining()) {
            val n = try { channel.read(buffer) } catch (_: Exception) { return null }
            if (n < 0) break
        }
        return if (buffer.hasRemaining()) null else buffer.array()
    }

    private companion object {
        const val EXTERNAL_STORAGE_DOCS = "com.android.externalstorage.documents"
        const val DOWNLOADS_DOCS = "com.android.providers.downloads.documents"
        const val MEDIA_DOCS = "com.android.providers.media.documents"
        val SYSTEM_AUTHORITIES = setOf(EXTERNAL_STORAGE_DOCS, DOWNLOADS_DOCS, MEDIA_DOCS, "media")
    }
}
