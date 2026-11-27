package io.github.hexrelic.scorch.util

import java.io.File
import java.io.RandomAccessFile

/**
 * The Android-free half of "Open with Scorch": turning what another app hands over into
 * candidate paths, and proving a candidate really is the file behind the link.
 *
 * Another app gives Scorch a content:// link, never a path. Which file it means has to be
 * guessed from the link, and a guess is never trusted on its own: the candidate must have the
 * size the link reports and the same bytes the link serves. That also means a sending app can
 * only point Scorch at a file it can read itself, so it cannot use Scorch's all files access to
 * reach a file it has no access to.
 */
object IncomingPaths {

    /** Bytes compared at the start, middle and end of the file. */
    const val SAMPLE = 64 * 1024

    /**
     * Candidates from a DocumentsContract document id.
     * External storage: "primary:Download/a.pdf" or "1A2B-3C4D:DCIM/x.jpg".
     * Downloads: "raw:/storage/emulated/0/Download/a.pdf".
     */
    fun fromDocumentId(docId: String, primaryRoot: String, storageDir: String = "/storage"): List<String> {
        if (docId.startsWith("raw:")) return listOf(docId.removePrefix("raw:"))
        val colon = docId.indexOf(':')
        if (colon <= 0) return emptyList()
        val volume = docId.substring(0, colon)
        val relative = docId.substring(colon + 1).trimStart('/')
        val root = when {
            volume.equals("primary", ignoreCase = true) -> primaryRoot
            // A volume UUID: letters, digits and dashes only, so it cannot climb out of /storage.
            volume.all { it.isLetterOrDigit() || it == '-' } -> "$storageDir/$volume"
            else -> return emptyList()
        }
        return listOf(if (relative.isEmpty()) root else "$root/$relative")
    }

    /**
     * Candidates hidden in a provider's own link format, which many file managers use:
     * ".../root/storage/emulated/0/Download/a.pdf", ".../file:///storage/...",
     * ".../external_files/Download/a.pdf". [decodedPath] is the link's path, already URL-decoded.
     */
    fun fromLinkPath(decodedPath: String, primaryRoot: String): List<String> {
        val out = LinkedHashSet<String>()
        val storage = decodedPath.indexOf("/storage/")
        if (storage >= 0) out += decodedPath.substring(storage)
        val sdcard = decodedPath.indexOf("/sdcard/")
        if (sdcard >= 0) out += primaryRoot + decodedPath.substring(sdcard + "/sdcard".length)
        // Path-relative forms: try every tail of the link path below the primary volume, the
        // longest first. ".../external_files/Download/a.pdf" yields "Download/a.pdf".
        val segments = decodedPath.split('/').filter { it.isNotEmpty() }
        for (start in 1 until segments.size) {
            out += primaryRoot + "/" + segments.subList(start, segments.size).joinToString("/")
        }
        return out.toList()
    }

    /**
     * Keeps only candidates that are regular files inside one of [volumeRoots], after
     * resolving "..", symlinks and the like. Order is kept and duplicates are dropped.
     */
    fun inVolumes(candidates: List<String>, volumeRoots: Collection<String>): List<File> {
        val roots = volumeRoots.map { File(it).canonicalPath.trimEnd('/') }
        return candidates.asSequence()
            .mapNotNull { runCatching { File(it).canonicalFile }.getOrNull() }
            .filter { file -> roots.any { file.path.startsWith("$it/") } }
            .filter { it.isFile }
            .distinctBy { it.path }
            .toList()
    }

    /**
     * True when [candidate] holds the bytes the link serves. [linkSize] is the size the link
     * reports (null if it reports none). [readLink] reads up to `length` bytes at `offset` from
     * the link and returns null when the link cannot seek there; the start is always compared,
     * the middle and end too when the link allows it.
     */
    fun sameContent(candidate: File, linkSize: Long?, readLink: (offset: Long, length: Int) -> ByteArray?): Boolean {
        val size = candidate.length()
        if (linkSize != null && linkSize >= 0 && linkSize != size) return false
        RandomAccessFile(candidate, "r").use { raf ->
            val offsets = linkedSetOf(0L, (size / 2 - SAMPLE / 2).coerceAtLeast(0), (size - SAMPLE).coerceAtLeast(0))
            for ((index, offset) in offsets.withIndex()) {
                val length = minOf(SAMPLE.toLong(), size - offset).toInt()
                val fromLink = readLink(offset, length)
                if (fromLink == null) {
                    if (index == 0) return false
                    // Not seekable: the start matched, and with a matching size that is enough.
                    if (linkSize == null) return false
                    break
                }
                val fromFile = ByteArray(length)
                raf.seek(offset)
                raf.readFully(fromFile)
                if (!fromLink.contentEquals(fromFile)) return false
            }
        }
        return true
    }
}
