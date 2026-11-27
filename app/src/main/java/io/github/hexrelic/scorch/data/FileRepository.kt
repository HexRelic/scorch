package io.github.hexrelic.scorch.data

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import io.github.hexrelic.scorch.core.SortBy
import java.io.File

data class Volume(val label: String, val root: File, val removable: Boolean)

data class Entry(
    val file: File,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long,
    val childCount: Int,
) {
    val name: String get() = file.name
    val extension: String get() = file.name.substringAfterLast('.', "").lowercase()
}

object FileRepository {

    fun hasFullFileAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager() else true

    /**
     * Enumerates writable volume roots. The primary volume comes from Environment; secondary
     * volumes are derived by trimming the app-private path returned by getExternalFilesDirs,
     * which is the only reliable way to get a real path for removable media without root.
     */
    fun volumes(context: Context): List<Volume> {
        val result = LinkedHashMap<String, Volume>()
        val primary = Environment.getExternalStorageDirectory()
        if (primary != null && primary.exists()) {
            result[primary.absolutePath] = Volume("Internal storage", primary, removable = false)
        }
        context.getExternalFilesDirs(null).filterNotNull().forEach { appDir ->
            val path = appDir.absolutePath
            val cut = path.indexOf("/Android/data/")
            if (cut > 0) {
                val root = File(path.substring(0, cut))
                if (root.exists() && result[root.absolutePath] == null) {
                    val removable = root.absolutePath != primary?.absolutePath
                    result[root.absolutePath] = Volume(
                        label = if (removable) "SD card (${root.name})" else "Internal storage",
                        root = root,
                        removable = removable,
                    )
                }
            }
        }
        return result.values.toList()
    }

    fun freeBytes(root: File): Long = runCatching { StatFs(root.absolutePath).availableBytes }.getOrDefault(0L)

    fun totalBytes(root: File): Long = runCatching { StatFs(root.absolutePath).totalBytes }.getOrDefault(0L)

    fun list(dir: File, showHidden: Boolean, sortBy: SortBy, descending: Boolean): List<Entry> {
        val children = dir.listFiles() ?: return emptyList()
        val entries = children.asSequence()
            .filter { showHidden || !it.name.startsWith(".") }
            .map { f ->
                val isDir = f.isDirectory
                Entry(
                    file = f,
                    isDirectory = isDir,
                    size = if (isDir) 0L else f.length(),
                    modified = f.lastModified(),
                    childCount = if (isDir) (f.list()?.size ?: 0) else 0,
                )
            }
            .toMutableList()

        val comparator: Comparator<Entry> = when (sortBy) {
            SortBy.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortBy.SIZE -> compareBy { it.size }
            SortBy.MODIFIED -> compareBy { it.modified }
            SortBy.TYPE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.extension }
        }
        val directoriesFirst = compareByDescending<Entry> { it.isDirectory }
        entries.sortWith(directoriesFirst.then(if (descending) comparator.reversed() else comparator))
        return entries
    }

    /** Recursive size, capped so a huge tree cannot stall the UI thread. */
    fun measure(file: File, limitFiles: Int = 20_000): Pair<Long, Int> {
        if (file.isFile) return file.length() to 1
        var bytes = 0L
        var count = 0
        val stack = ArrayDeque<File>()
        stack.addLast(file)
        while (stack.isNotEmpty() && count < limitFiles) {
            val current = stack.removeLast()
            val children = current.listFiles() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    stack.addLast(child)
                } else {
                    bytes += child.length()
                    count++
                    if (count >= limitFiles) break
                }
            }
        }
        return bytes to count
    }

    fun breadcrumbs(dir: File, stopAt: File?): List<File> {
        val chain = ArrayList<File>()
        var cursor: File? = dir
        while (cursor != null) {
            chain.add(cursor)
            if (stopAt != null && cursor.absolutePath == stopAt.absolutePath) break
            cursor = cursor.parentFile
        }
        return chain.reversed()
    }
}
