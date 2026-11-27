package io.github.hexrelic.scorch.core

import android.os.StatFs
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.security.SecureRandom

/**
 * Fills the unallocated extents of a volume so that previously deleted file contents are
 * overwritten, then releases the space again.
 *
 * This is the closest an unprivileged app gets to "wiping the free list". It cannot touch the
 * ext4/f2fs journal, the FTL's over-provisioned pool, or blocks the wear-levelling layer has
 * remapped out. See README for what that means in practice.
 */
class FreeSpaceWiper(
    private val options: ShredOptions,
    private val sink: ProgressSink,
    /** Free bytes on the volume holding a path. Replaceable so tests need no real disk. */
    private val availableBytes: (File) -> Long = ::statFsAvailable,
) {
    private val buffer = ByteArray(options.bufferBytes.coerceIn(64 * 1024, 16 * 1024 * 1024))

    data class Result(val bytesWritten: Long, val filesCreated: Int, val inodesCreated: Int)

    fun wipe(volumeRoot: File): Result = synchronized(LOCK) { wipeLocked(volumeRoot) }

    private fun wipeLocked(volumeRoot: File): Result {
        if (options.dryRun) {
            // Report what a real run would cover, and create nothing.
            val wouldFill = (availableBytes(volumeRoot) - options.freeSpaceReserveMb.toLong() * MIB)
                .coerceAtLeast(0L)
            sink.setTotalBytes(wouldFill)
            sink.setItem(volumeRoot.absolutePath, 1, 1)
            sink.setPass(1, 1, "dry run", verifying = false)
            sink.addBytes(wouldFill)
            return Result(0L, 0, 0)
        }
        val work = File(volumeRoot, WORK_DIR)
        // A leftover from an interrupted run is reused; anything else by that name is not ours.
        if (Files.isSymbolicLink(work.toPath()) || (work.exists() && !work.isDirectory)) {
            throw IOException("${work.absolutePath} exists and is not a folder Scorch made. Remove it and try again.")
        }
        if (!work.exists() && !work.mkdirs()) {
            throw IOException("Cannot create scratch directory in ${volumeRoot.absolutePath}")
        }
        var written = 0L
        var files = 0
        var inodes = 0
        var leftOver = false
        try {
            val reserve = options.freeSpaceReserveMb.toLong() * MIB
            val chunk = options.freeSpaceChunkMb.toLong() * MIB
            val initialFree = (availableBytes(volumeRoot) - reserve).coerceAtLeast(0L)
            sink.setTotalBytes(initialFree)
            sink.setItem(volumeRoot.absolutePath, 1, 1)
            sink.setPass(1, if (options.inodeSaturation) 2 else 1, "bulk fill", verifying = false)

            var index = 0
            while (true) {
                sink.checkCancelled()
                val free = availableBytes(volumeRoot) - reserve
                if (free <= MIN_USEFUL_CHUNK) break
                val target = minOf(free, chunk)
                val f = File(work, "fill-%05d.bin".format(index++))
                val n = fillFile(f, target)
                written += n
                files++
                if (n < MIN_USEFUL_CHUNK) break
            }

            if (options.inodeSaturation) {
                sink.setPass(2, 2, "directory entry saturation", verifying = false)
                sink.setIndeterminate(true)
                inodes = saturateInodes(work)
                sink.setIndeterminate(false)
            }
        } finally {
            leftOver = !deleteScratch(work)
        }
        if (leftOver) {
            throw IOException(
                "Could not remove ${work.absolutePath}. Delete that folder to release the space.",
            )
        }
        return Result(written, files, inodes)
    }

    private fun fillFile(file: File, target: Long): Long {
        val source = PatternSources.forPass(
            if (options.method == ShredMethod.ZERO_1) Pass.ZERO else Pass.Random,
            options.randomSource,
        )
        var done = 0L
        try {
            RandomAccessFile(file, "rw").use { raf ->
                while (done < target) {
                    sink.checkCancelled()
                    val n = minOf(buffer.size.toLong(), target - done).toInt()
                    source.fill(buffer, n)
                    raf.write(buffer, 0, n)
                    done += n
                    sink.addBytes(n.toLong())
                }
                try {
                    raf.fd.sync()
                } catch (_: IOException) {
                    // Ignore: the data is already past the page cache boundary we care about.
                }
            }
        } catch (_: IOException) {
            // ENOSPC is the expected terminating condition for this loop, not a failure.
            // Any other IO error is also non-fatal here: we stop filling and report progress.
        }
        return done
    }

    /**
     * Creates a large number of zero length files. On ext4 this reuses inodes from the free
     * inode bitmap, which overwrites the old inode records (and therefore the old direct block
     * pointers) for previously deleted files. On f2fs the effect is weaker. Best effort.
     */
    private fun saturateInodes(work: File): Int {
        val dir = File(work, "n").also { it.mkdirs() }
        var created = 0
        val target = options.inodeTargetCount.coerceIn(0, 500_000)
        var bucket: File = File(dir, "0").also { it.mkdirs() }
        while (created < target) {
            sink.checkCancelled()
            if (created % 2_000 == 0) {
                bucket = File(dir, (created / 2_000).toString()).also { it.mkdirs() }
            }
            val f = File(bucket, "e%07d".format(created))
            if (!f.createNewFile()) break
            created++
        }
        return created
    }

    /**
     * Renames every entry inside the scratch folder to a random name of the same length, then
     * removes the tree. Returns false if anything is left. The folder itself is not renamed:
     * an earlier version did that and then deleted the old path, which left every fill file,
     * and so nearly all the free space, on the volume.
     */
    private fun deleteScratch(work: File): Boolean {
        if (options.wipeDirectoryEntries) {
            // Bottom-up, so a directory is renamed only after everything inside it.
            entriesBottomUp(work).forEach { f ->
                val parent = f.parentFile ?: return@forEach
                val renamed = File(parent, randomName(f.name.length))
                if (!renamed.exists()) f.renameTo(renamed)
            }
        }
        return removeTree(work)
    }

    private val nameRng = SecureRandom()

    private fun randomName(length: Int): String {
        val n = length.coerceIn(8, 40)
        val bytes = ByteArray(n).also(nameRng::nextBytes)
        return buildString(n) { bytes.forEach { append(NAME_ALPHABET[(it.toInt() and 0xFF) % NAME_ALPHABET.length]) } }
    }

    companion object {
        /** Wiping and leftover cleanup never run at the same time. */
        private val LOCK = Any()

        /**
         * Removes the scratch folder a run left behind when it could not finish (power loss,
         * a force stop, a crash): otherwise the filler keeps the volume full. Called at app
         * start, when no wipe can be running in this process. Returns true when nothing is
         * left. Never follows a link: a link in its place is removed, not its target.
         */
        fun removeLeftover(volumeRoot: File): Boolean = synchronized(LOCK) {
            val work = File(volumeRoot, WORK_DIR)
            if (!Files.exists(work.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) return true
            removeTree(work)
        }

        /**
         * Every entry below [dir], children before their folder. Links are listed as entries
         * but never entered, so nothing outside [dir] is renamed or deleted. (Kotlin's
         * walkBottomUp and deleteRecursively do follow links to folders.)
         */
        private fun entriesBottomUp(dir: File): List<File> {
            val out = ArrayList<File>()
            fun visit(f: File) {
                if (!Files.isSymbolicLink(f.toPath()) && f.isDirectory) f.listFiles()?.forEach(::visit)
                out += f
            }
            if (!Files.isSymbolicLink(dir.toPath())) dir.listFiles()?.forEach(::visit)
            return out
        }

        /** Deletes [dir] and everything in it without following links. True if it is gone. */
        private fun removeTree(dir: File): Boolean {
            entriesBottomUp(dir).forEach { it.delete() } // on a link, delete() removes the link
            dir.delete()
            return !Files.exists(dir.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)
        }

        private fun statFsAvailable(root: File): Long = try {
            StatFs(root.absolutePath).availableBytes
        } catch (_: IllegalArgumentException) {
            0L
        }

        private const val WORK_DIR = ".scorch-freespace"
        private const val NAME_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
        private const val MIB = 1024L * 1024L
        private const val MIN_USEFUL_CHUNK = 64L * 1024L
    }
}
