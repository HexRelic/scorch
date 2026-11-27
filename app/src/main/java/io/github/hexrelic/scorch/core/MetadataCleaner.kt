package io.github.hexrelic.scorch.core

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.SecureRandom

/**
 * Strips container level metadata without re-encoding pixel data.
 *
 * JPEG: drops APP1..APP15 (EXIF, XMP, Photoshop IRB, and friends) and COM segments, keeping
 * APP0/JFIF, the Adobe APP14 colour-transform marker (without it CMYK and RGB-encoded pictures
 * decode in the wrong colours) and, optionally, the ICC profile in APP2. When EXIF goes, its
 * Orientation tag is written back in a minimal EXIF block of its own, so a portrait photo does
 * not turn sideways. Every scan's entropy-coded data is
 * copied byte for byte, so the pixels are bit identical. Segments between progressive scans
 * get the same treatment as those before the first one, and anything after EOI (embedded
 * extra pictures, Motion Photo video) is dropped along with EXIF.
 *
 * PNG: drops tEXt, zTXt, iTXt, tIME, eXIf, dSIG and sPLT chunks, and iCCP when colour profiles
 * are not being kept. IDAT is copied untouched. Chunks are streamed, never buffered whole.
 *
 * The visible file always survives. See [clean] for the ordering guarantee.
 */
object MetadataCleaner {

    data class Finding(val label: String, val bytes: Int)

    data class Report(
        val supported: Boolean,
        val format: String,
        val findings: List<Finding>,
        val bytesRemoved: Long,
        val timestampsReset: Boolean,
        /** Absolute path of a file this operation created, if any. */
        val outputPath: String? = null,
        /** Ordered trace of what actually happened, surfaced in the UI after the job. */
        val steps: List<String> = emptyList(),
    )

    enum class Format { JPEG, PNG, UNSUPPORTED }

    fun detect(file: File): Format = try {
        FileInputStream(file).use { input ->
            val head = ByteArray(8)
            val read = input.read(head)
            when {
                read >= 3 && head[0] == 0xFF.toByte() && head[1] == 0xD8.toByte() &&
                    head[2] == 0xFF.toByte() -> Format.JPEG

                read >= 8 && head[0] == 0x89.toByte() && head[1] == 'P'.code.toByte() &&
                    head[2] == 'N'.code.toByte() && head[3] == 'G'.code.toByte() -> Format.PNG

                else -> Format.UNSUPPORTED
            }
        }
    } catch (_: IOException) {
        Format.UNSUPPORTED
    }

    /** Read-only inspection reflecting what [clean] would remove under [options]. */
    fun inspect(file: File, options: ShredOptions): Report {
        val format = detect(file)
        val findings = ArrayList<Finding>()
        return try {
            when (format) {
                Format.JPEG -> {
                    transcodeJpeg(file, null, options.stripExif, !options.stripColourProfiles, findings)
                    Report(true, "JPEG", findings, findings.sumOf { it.bytes.toLong() }, false)
                }

                Format.PNG -> {
                    transcodePng(file, null, options.stripExif, !options.stripColourProfiles, findings)
                    Report(true, "PNG", findings, findings.sumOf { it.bytes.toLong() }, false)
                }

                Format.UNSUPPORTED -> Report(false, "unsupported", emptyList(), 0L, false)
            }
        } catch (e: IOException) {
            Report(false, "malformed (${e.message})", findings, 0L, false)
        }
    }

    /**
     * Strips metadata from [file].
     *
     * Two output modes, selected by [ShredOptions.metadataOutput].
     *
     * COPY_ALONGSIDE, the default, writes name_clean.ext beside the original and **never opens
     * the original for writing**. There is no code path in this mode that can modify or remove
     * the source file, which makes it the mode to use when something is going wrong.
     *
     * IN_PLACE rewrites the original's bytes through a RandomAccessFile: no rename, no unlink,
     * same inode, so the MediaStore row and any content URI another app holds survive. A
     * staging copy is kept beside it for the duration and only destroyed once the rewrite has
     * completed, so an interrupted write is recoverable by hand.
     *
     * Every branch appends to [Report.steps] so the ProgressScreen can show exactly which path
     * ran and where it stopped.
     */
    fun clean(file: File, options: ShredOptions, shredder: Shredder): Report {
        val steps = ArrayList<String>()
        val findings = ArrayList<Finding>()
        val format = detect(file)
        val startLength = file.length()
        steps += "input ${file.name}, $startLength bytes, detected ${format.name}"

        if (options.dryRun) {
            val preview = inspect(file, options)
            steps += "dry run: would remove ${preview.bytesRemoved} bytes in " +
                "${preview.findings.size} block(s); nothing written"
            return preview.copy(steps = steps)
        }

        val inPlace = options.metadataOutput == MetadataOutput.IN_PLACE
        // Only in place mode may change the original, its date included: a reset date moves a
        // photo to 1980 in the gallery, which copy mode promises never to do.
        fun resetOriginal() = inPlace && options.resetTimestamps && file.setLastModified(EPOCH_1980)

        if (!options.stripExif && !options.stripColourProfiles) {
            steps += "both stripping switches are off, nothing to do"
            return Report(false, "nothing enabled", emptyList(), 0L, resetOriginal(), null, steps)
        }
        if (format == Format.UNSUPPORTED) {
            steps += "container not supported, original untouched"
            return Report(false, "unsupported", emptyList(), 0L, resetOriginal(), null, steps)
        }

        val parent = file.parentFile ?: throw IOException("No parent directory for ${file.name}")
        val extension = file.name.substringAfterLast('.', "")
        val stem = if (extension.isEmpty()) file.name else file.name.substringBeforeLast('.')
        val suffix = if (extension.isEmpty()) "" else ".$extension"

        // Created here, atomically, so the transcode can never write over a file that exists.
        val target = if (inPlace) {
            newFile(parent) { ".scorch-staged-${token()}$suffix" }
        } else {
            newFile(parent) { n -> if (n == 1) "${stem}_clean$suffix" else "${stem}_clean-$n$suffix" }
        }
        steps += if (inPlace) "staging into ${target.name}" else "writing copy to ${target.name}"

        // ---- transcode
        try {
            BufferedOutputStream(FileOutputStream(target), 1 shl 16).use { out ->
                when (format) {
                    Format.JPEG ->
                        transcodeJpeg(file, out, options.stripExif, !options.stripColourProfiles, findings)

                    Format.PNG ->
                        transcodePng(file, out, options.stripExif, !options.stripColourProfiles, findings)

                    Format.UNSUPPORTED -> Unit
                }
            }
        } catch (e: Exception) {
            target.delete()
            steps += "transcode failed: ${e.message}"
            throw IOException("Could not transcode ${file.name}: ${e.message}. Original untouched.", e)
        }

        if (findings.isEmpty()) {
            target.delete()
            steps += "no removable metadata found, original untouched"
            return Report(true, format.name, emptyList(), 0L, resetOriginal(), null, steps)
        }

        val cleanedLength = target.length()
        if (cleanedLength <= 0L || detect(target) != format) {
            target.delete()
            steps += "output failed sanity check, original untouched"
            throw IOException(
                "Transcode of ${file.name} produced an unusable result; the original was not touched",
            )
        }
        val removed = findings.sumOf { it.bytes.toLong() }
        steps += "transcoded to $cleanedLength bytes, removed $removed bytes of metadata"

        // ---- COPY_ALONGSIDE: done, the original was never opened for writing
        if (!inPlace) {
            val reset = options.resetTimestamps && target.setLastModified(EPOCH_1980)
            steps += "copy mode: original ${file.name} left exactly as it was"
            return Report(true, format.name, findings, removed, reset, target.absolutePath, steps)
        }

        // ---- IN_PLACE: rewrite the original's bytes, never renaming or unlinking it
        if (!file.canWrite() && !file.setWritable(true)) {
            target.delete()
            steps += "original is not writable, aborted"
            throw IOException("${file.name} is not writable; original untouched")
        }
        try {
            RandomAccessFile(file, "rw").use { raf ->
                val originalLength = raf.length()
                raf.seek(0)
                val buffer = ByteArray(1 shl 16)
                var written = 0L
                FileInputStream(target).use { input ->
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        raf.write(buffer, 0, n)
                        written += n
                    }
                }
                steps += "wrote $written bytes over the original from offset 0"
                if (originalLength > cleanedLength) {
                    val source = PatternSources.forPass(Pass.Random, options.randomSource)
                    var remaining = originalLength - cleanedLength
                    steps += "scrubbing $remaining surplus tail bytes"
                    while (remaining > 0) {
                        val n = minOf(buffer.size.toLong(), remaining).toInt()
                        source.fill(buffer, n)
                        raf.write(buffer, 0, n)
                        remaining -= n
                    }
                }
                runCatching { raf.fd.sync() }
                raf.setLength(cleanedLength)
                runCatching { raf.fd.sync() }
                steps += "truncated to $cleanedLength bytes"
            }
        } catch (e: Exception) {
            steps += "in-place rewrite failed: ${e.message}; cleaned copy kept as ${target.name}"
            throw IOException(
                "In-place rewrite of ${file.name} failed. A complete cleaned copy is still on " +
                    "disk as ${target.name} in the same folder.",
                e,
            )
        }

        runCatching {
            if (options.shredOriginalAfterClean) shredder.quickDestroy(target) else target.delete()
        }.onFailure { target.delete() }
        steps += "removed staging copy"

        val reset = options.resetTimestamps && file.setLastModified(EPOCH_1980)
        steps += "final size ${file.length()} bytes, exists=${file.exists()}"
        return Report(true, format.name, findings, removed, reset, file.absolutePath, steps)
    }

    /**
     * Creates and returns a new empty file in [parent], trying [name] for attempts 1, 2, 3...
     * createNewFile is atomic (O_EXCL), so an existing file is never reused or overwritten,
     * even one that appears between the check and the write.
     */
    private fun newFile(parent: File, name: (Int) -> String): File {
        for (attempt in 1 until 1000) {
            val candidate = File(parent, name(attempt))
            if (candidate.createNewFile()) return candidate
        }
        throw IOException("No free name for the cleaned file in ${parent.absolutePath}; original untouched")
    }

    // ---------------------------------------------------------------- JPEG

    private fun transcodeJpeg(
        file: File,
        out: OutputStream?,
        stripAppSegments: Boolean,
        keepIcc: Boolean,
        findings: MutableList<Finding>,
    ) {
        BufferedInputStream(FileInputStream(file), 1 shl 16).use { input ->
            val soi = ByteArray(2)
            if (input.read(soi) != 2 || soi[0] != 0xFF.toByte() || soi[1] != 0xD8.toByte()) {
                throw IOException("not a JPEG")
            }
            out?.write(soi)

            // Set when a scan ends on a marker that the main loop still has to handle.
            var pendingMarker = -1
            // The first EXIF block's orientation is written back once, in a block of its own.
            var orientationKept = false
            while (true) {
                var marker: Int
                if (pendingMarker >= 0) {
                    marker = pendingMarker
                    pendingMarker = -1
                } else {
                    val b = input.read()
                    if (b < 0) return
                    if (b != 0xFF) continue // resynchronise on fill bytes
                    marker = input.read()
                    while (marker == 0xFF) marker = input.read()
                    if (marker < 0) return
                }

                when {
                    marker == 0xD9 -> { // EOI
                        out?.write(0xFF); out?.write(marker)
                        dropTrailer(input, stripAppSegments, out, findings)
                        return
                    }

                    marker == 0x01 || marker in 0xD0..0xD7 -> {
                        out?.write(0xFF); out?.write(marker)
                    }

                    marker == 0xDA -> { // SOS: copy the header, then the entropy-coded scan
                        val payload = readSegment(input)
                        out?.write(0xFF); out?.write(marker)
                        writeLength(out, payload.size + 2)
                        out?.write(payload)
                        pendingMarker = copyScan(input, out)
                        if (pendingMarker < 0) return
                    }

                    else -> {
                        val payload = readSegment(input)
                        val drop = shouldDropJpegSegment(marker, payload, stripAppSegments, keepIcc)
                        val orientation = if (drop != null && !orientationKept && marker == 0xE1 &&
                            asciiPrefix(payload).startsWith("Exif")
                        ) {
                            exifOrientation(payload)
                        } else {
                            null
                        }
                        if (orientation != null) {
                            orientationKept = true
                            val kept = orientationOnlyExif(orientation)
                            findings.add(Finding("$drop, orientation kept", payload.size - kept.size))
                            out?.write(0xFF); out?.write(0xE1)
                            writeLength(out, kept.size + 2)
                            out?.write(kept)
                        } else if (drop != null) {
                            findings.add(Finding(drop, payload.size + 4))
                        } else {
                            out?.write(0xFF); out?.write(marker)
                            writeLength(out, payload.size + 2)
                            out?.write(payload)
                        }
                    }
                }
            }
        }
    }

    /**
     * Copies entropy-coded data up to the next real marker and returns that marker, or -1 at
     * end of file. Inside a scan 0xFF is followed by 0x00 (a stuffed data byte), a restart
     * marker or more 0xFF fill bytes; anything else ends the scan. Progressive images have
     * several scans with other segments between them, so the caller keeps parsing.
     */
    private fun copyScan(input: InputStream, out: OutputStream?): Int {
        while (true) {
            val b = input.read()
            if (b < 0) return -1
            if (b != 0xFF) {
                out?.write(b)
                continue
            }
            var next = input.read()
            while (next == 0xFF) next = input.read()
            if (next < 0) {
                out?.write(0xFF)
                return -1
            }
            if (next == 0x00 || next in 0xD0..0xD7) {
                out?.write(0xFF); out?.write(next)
                continue
            }
            return next
        }
    }

    /**
     * Anything after EOI is not part of the image. Phones put whole extra JPEGs there
     * (portrait depth maps, MPF secondary images with their own EXIF and GPS) or a Motion
     * Photo video, so it goes whenever EXIF stripping is on.
     */
    private fun dropTrailer(
        input: InputStream,
        stripAppSegments: Boolean,
        out: OutputStream?,
        findings: MutableList<Finding>,
    ) {
        if (!stripAppSegments) {
            input.copyTo(out ?: NullOutputStream, 1 shl 16)
            return
        }
        val buffer = ByteArray(1 shl 16)
        var skipped = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            skipped += n
        }
        if (skipped > 0) {
            findings.add(
                Finding(
                    "Data after the end of the image (embedded pictures or video)",
                    skipped.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                ),
            )
        }
    }

    private fun shouldDropJpegSegment(
        marker: Int,
        payload: ByteArray,
        stripAppSegments: Boolean,
        keepIcc: Boolean,
    ): String? {
        if (marker == 0xFE) return if (stripAppSegments) "JPEG comment (COM)" else null
        if (marker !in 0xE1..0xEF) return null

        val tag = asciiPrefix(payload)
        // Colour-transform flags only (RGB, YCbCr, CMYK or YCCK). Decoders need them to read
        // the channels right, and they hold nothing personal.
        if (marker == 0xEE && tag.startsWith("Adobe")) return null
        val isIcc = marker == 0xE2 && tag.startsWith("ICC_PROFILE")
        if (isIcc) return if (keepIcc) null else "ICC colour profile (APP2)"
        if (!stripAppSegments) return null

        return when {
            marker == 0xE1 && tag.startsWith("Exif") -> "EXIF (APP1)"
            marker == 0xE1 && tag.startsWith("http://ns.adobe.com/xap") -> "XMP (APP1)"
            marker == 0xE1 -> "APP1 segment"
            marker == 0xE2 && tag.startsWith("MPF") -> "Multi-picture index (APP2)"
            marker == 0xED -> "Photoshop IRB / IPTC (APP13)"
            marker == 0xEE -> "Adobe APP14"
            else -> "APP${marker - 0xE0} segment"
        }
    }

    /**
     * The Orientation tag (0x0112) from IFD0 of an EXIF APP1 payload, when it says anything
     * other than "upright" (1). Every offset is checked against the payload; anything odd
     * yields null and the orientation is simply dropped with the rest.
     */
    internal fun exifOrientation(payload: ByteArray): Int? {
        val t = 6 // after "Exif\0\0"
        if (payload.size < t + 8) return null
        val little = when {
            payload[t] == 'I'.code.toByte() && payload[t + 1] == 'I'.code.toByte() -> true
            payload[t] == 'M'.code.toByte() && payload[t + 1] == 'M'.code.toByte() -> false
            else -> return null
        }
        fun u16(o: Int): Int? {
            if (o < 0 || t + o + 2 > payload.size) return null
            val a = payload[t + o].toInt() and 0xFF
            val b = payload[t + o + 1].toInt() and 0xFF
            return if (little) a or (b shl 8) else (a shl 8) or b
        }
        fun u32(o: Int): Long? {
            val hi = u16(if (little) o + 2 else o) ?: return null
            val lo = u16(if (little) o else o + 2) ?: return null
            return (hi.toLong() shl 16) or lo.toLong()
        }
        if (u16(2) != 42) return null
        val ifd = u32(4)?.takeIf { it in 8L..65_535L }?.toInt() ?: return null
        val count = u16(ifd) ?: return null
        for (i in 0 until minOf(count, 512)) {
            val e = ifd + 2 + i * 12
            if (u16(e) != 0x0112) continue
            if (u16(e + 2) != 3 || u32(e + 4) != 1L) return null // SHORT, one value
            val value = u16(e + 8) ?: return null
            return value.takeIf { it in 2..8 }
        }
        return null
    }

    /** "Exif\0\0" and a big-endian TIFF whose only IFD holds the Orientation tag. */
    private fun orientationOnlyExif(orientation: Int): ByteArray = byteArrayOf(
        'E'.code.toByte(), 'x'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0, 0,
        'M'.code.toByte(), 'M'.code.toByte(), 0, 42, 0, 0, 0, 8, // header, IFD0 at offset 8
        0, 1, // one entry
        0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, orientation.toByte(), 0, 0, // Orientation, SHORT, 1
        0, 0, 0, 0, // no next IFD
    )

    // ---------------------------------------------------------------- PNG

    private val PNG_DROP = setOf("tEXt", "zTXt", "iTXt", "tIME", "eXIf", "dSIG", "sPLT")

    private fun transcodePng(
        file: File,
        out: OutputStream?,
        stripTextChunks: Boolean,
        keepIcc: Boolean,
        findings: MutableList<Finding>,
    ) {
        val fileLength = file.length()
        DataInputStream(BufferedInputStream(FileInputStream(file), 1 shl 16)).use { input ->
            val sig = ByteArray(8)
            input.readFully(sig)
            out?.write(sig)
            var position = 8L
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val length = try {
                    input.readInt()
                } catch (_: EOFException) {
                    return
                }
                // The length comes from the file, so check it against the file before trusting
                // it. Chunk data is streamed, never held whole: a crafted length must not be
                // able to ask for a 2 GiB allocation.
                if (length < 0 || length > fileLength - position - 12) {
                    throw IOException("PNG chunk length $length runs past the end of the file")
                }
                val type = ByteArray(4); input.readFully(type)
                val name = String(type, Charsets.US_ASCII)

                val drop = (stripTextChunks && name in PNG_DROP) || (name == "iCCP" && !keepIcc)
                val sink = if (drop || out == null) NullOutputStream else out
                sink.write(intToBytes(length))
                sink.write(type)
                var remaining = length.toLong()
                while (remaining > 0) {
                    val n = minOf(buffer.size.toLong(), remaining).toInt()
                    input.readFully(buffer, 0, n)
                    sink.write(buffer, 0, n)
                    remaining -= n
                }
                val crc = ByteArray(4); input.readFully(crc)
                sink.write(crc)
                position += 12L + length

                if (drop) findings.add(Finding("PNG $name chunk", length + 12))
                if (name == "IEND") return
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private val tokenRng = SecureRandom()

    private fun token(): String {
        val bytes = ByteArray(6).also(tokenRng::nextBytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun readSegment(input: InputStream): ByteArray {
        val hi = input.read()
        val lo = input.read()
        if (hi < 0 || lo < 0) throw IOException("truncated JPEG segment")
        val length = (hi shl 8) or lo
        if (length < 2) throw IOException("bad JPEG segment length $length")
        val payload = ByteArray(length - 2)
        var read = 0
        while (read < payload.size) {
            val n = input.read(payload, read, payload.size - read)
            if (n < 0) throw IOException("truncated JPEG segment body")
            read += n
        }
        return payload
    }

    private fun writeLength(out: OutputStream?, length: Int) {
        out?.write((length shr 8) and 0xFF)
        out?.write(length and 0xFF)
    }

    private fun intToBytes(v: Int) = byteArrayOf(
        (v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte(),
    )

    private fun asciiPrefix(payload: ByteArray): String {
        val n = minOf(payload.size, 32)
        val sb = StringBuilder(n)
        for (i in 0 until n) {
            val c = payload[i].toInt() and 0xFF
            if (c in 0x20..0x7E) sb.append(c.toChar()) else break
        }
        return sb.toString()
    }

    private object NullOutputStream : OutputStream() {
        override fun write(b: Int) = Unit
        override fun write(b: ByteArray, off: Int, len: Int) = Unit
    }

    private const val EPOCH_1980 = 315_532_800_000L
}
