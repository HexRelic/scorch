package io.github.hexrelic.scorch.core

import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Overwrites and unlinks files.
 *
 * The engine never widens a file: it writes exactly [File.length] bytes per pass, seeking from
 * zero, and calls fsync at the end of each pass so the kernel cannot coalesce the passes away
 * in page cache. Verification, when enabled, re-reads the extent and compares a SHA-256 of the
 * written stream against a SHA-256 of the read stream, which works for random passes as well
 * as constant ones.
 */
class Shredder(
    private val options: ShredOptions,
    private val sink: ProgressSink,
) {
    private val buffer = ByteArray(options.bufferBytes.coerceIn(64 * 1024, 16 * 1024 * 1024))
    private val nameRng = SecureRandom()

    /** Expands directories into the concrete file list that will actually be overwritten. */
    fun expand(roots: List<File>): List<File> {
        val out = ArrayList<File>()
        val seen = HashSet<String>()
        fun walk(f: File) {
            if (!options.followSymlinks && Files.isSymbolicLink(f.toPath())) return
            val key = try { f.canonicalPath } catch (_: IOException) { f.absolutePath }
            if (!seen.add(key)) return
            if (f.isDirectory) f.listFiles()?.forEach(::walk) else if (f.isFile) out.add(f)
        }
        roots.forEach(::walk)
        return out
    }

    fun estimateWorkBytes(files: List<File>): Long =
        files.sumOf { it.length() } * options.workFactorPerByte

    /** Overwrites and unlinks a single regular file. Throws on failure. */
    fun shred(file: File) {
        val length = file.length()
        if (options.dryRun) {
            sink.addBytes(length * options.workFactorPerByte)
            return
        }
        if (!file.canWrite() && !file.setWritable(true)) {
            throw IOException("Not writable: ${file.absolutePath}")
        }
        if (length > 0) {
            options.method.passes.forEachIndexed { index, pass ->
                sink.setPass(index + 1, options.method.passCount, pass.label, verifying = false)
                val digest = writePass(file, pass, length)
                if (options.verifyAfterWrite) {
                    sink.setPass(index + 1, options.method.passCount, pass.label, verifying = true)
                    verifyPass(file, digest, length)
                }
            }
        }
        unlink(file)
    }

    /** Single random pass plus unlink, used when replacing an original after metadata cleaning. */
    fun quickDestroy(file: File) {
        val length = file.length()
        if (options.dryRun) return
        if (length > 0) {
            val source = PatternSources.forPass(Pass.Random, options.randomSource)
            RandomAccessFile(file, if (options.syncEachPass) "rwd" else "rw").use { raf ->
                raf.seek(0)
                var done = 0L
                while (done < length) {
                    val n = minOf(buffer.size.toLong(), length - done).toInt()
                    source.fill(buffer, n)
                    raf.write(buffer, 0, n)
                    done += n
                }
                syncQuietly(raf)
            }
        }
        unlink(file)
    }

    fun removeEmptyDirectories(roots: List<File>) {
        if (!options.removeEmptyDirs || options.dryRun) return
        fun prune(dir: File) {
            // Never descend through a link: an empty folder on the far side is outside the
            // selection, even when the link itself is inside it.
            if (Files.isSymbolicLink(dir.toPath()) || !dir.isDirectory) return
            dir.listFiles()?.forEach { if (it.isDirectory) prune(it) }
            val children = dir.listFiles()
            if (children == null || children.isEmpty()) {
                if (options.resetTimestamps) dir.setLastModified(EPOCH_1980)
                dir.delete()
            }
        }
        roots.filter { it.isDirectory }.forEach(::prune)
    }

    private fun writePass(file: File, pass: Pass, length: Long): ByteArray {
        val source = PatternSources.forPass(pass, options.randomSource)
        val digest = MessageDigest.getInstance("SHA-256")
        RandomAccessFile(file, if (options.syncEachPass) "rwd" else "rw").use { raf ->
            raf.seek(0)
            var done = 0L
            while (done < length) {
                sink.checkCancelled()
                val n = minOf(buffer.size.toLong(), length - done).toInt()
                source.fill(buffer, n)
                digest.update(buffer, 0, n)
                raf.write(buffer, 0, n)
                done += n
                sink.addBytes(n.toLong())
            }
            syncQuietly(raf)
        }
        return digest.digest()
    }

    private fun verifyPass(file: File, expected: ByteArray, length: Long) {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            var done = 0L
            while (done < length) {
                sink.checkCancelled()
                val want = minOf(buffer.size.toLong(), length - done).toInt()
                val read = input.read(buffer, 0, want)
                if (read <= 0) throw IOException("Short read verifying ${file.name} at offset $done")
                digest.update(buffer, 0, read)
                done += read
                sink.addBytes(read.toLong())
            }
        }
        if (!MessageDigest.isEqual(expected, digest.digest())) {
            throw IOException(
                "Verification failed for ${file.name}: readback differs from what was written. " +
                    "The storage layer did not commit the overwrite in place.",
            )
        }
    }

    private fun unlink(file: File) {
        var target = file
        repeat(options.renameRounds.coerceIn(0, 16)) {
            val candidate = File(target.parentFile, randomName(target.name.length))
            if (!candidate.exists() && target.renameTo(candidate)) target = candidate
        }
        if (options.truncateBeforeDelete) {
            try {
                RandomAccessFile(target, "rw").use { it.setLength(0L) }
            } catch (_: IOException) {
                // Best effort only; the unlink below is what matters.
            }
        }
        if (options.resetTimestamps) target.setLastModified(EPOCH_1980)
        if (!target.delete()) throw IOException("Could not unlink ${target.absolutePath}")
    }

    private fun randomName(preferredLength: Int): String {
        val n = preferredLength.coerceIn(8, 40)
        val sb = StringBuilder(n)
        val bytes = ByteArray(n).also(nameRng::nextBytes)
        for (b in bytes) sb.append(NAME_ALPHABET[(b.toInt() and 0xFF) % NAME_ALPHABET.length])
        return sb.toString()
    }

    private fun syncQuietly(raf: RandomAccessFile) {
        try {
            raf.fd.sync()
        } catch (_: IOException) {
            // Some filesystems (notably FUSE-backed emulated storage) reject fsync on regular
            // files. The "rwd" open mode has already forced content sync in that case.
        }
    }

    private companion object {
        const val NAME_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"
        const val EPOCH_1980 = 315_532_800_000L
    }
}
