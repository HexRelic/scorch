package io.github.hexrelic.scorch.core

import java.io.ByteArrayOutputStream
import java.util.zip.CRC32

/** Small builders for hand-made JPEG and PNG files, so tests show exactly which bytes go in. */
object TestFiles {

    fun jpegSegment(marker: Int, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0xFF); out.write(marker)
        val length = payload.size + 2
        out.write(length shr 8); out.write(length and 0xFF)
        out.write(payload)
        return out.toByteArray()
    }

    val SOI = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
    val EOI = byteArrayOf(0xFF.toByte(), 0xD9.toByte())

    val app0Jfif = jpegSegment(0xE0, "JFIF\u0000".toByteArray() + ByteArray(9))
    fun app1Exif(text: String) = jpegSegment(0xE1, "Exif\u0000\u0000".toByteArray() + text.toByteArray())
    /** EXIF with IFD0 holding a camera model string and the Orientation tag (0x0112). */
    fun exifWithOrientation(orientation: Int, model: String, littleEndian: Boolean = false): ByteArray {
        fun u16(v: Int) = if (littleEndian) byteArrayOf(v.toByte(), (v shr 8).toByte()) else byteArrayOf((v shr 8).toByte(), v.toByte())
        fun u32(v: Int) = if (littleEndian) intBytes(v).reversedArray() else intBytes(v)
        val text = model.toByteArray() + 0
        val dataOffset = 8 + 2 + 2 * 12 + 4
        val tiff = (if (littleEndian) "II" else "MM").toByteArray() + u16(42) + u32(8) +
            u16(2) +
            u16(0x0110) + u16(2) + u32(text.size) + u32(dataOffset) +
            u16(0x0112) + u16(3) + u32(1) + u16(orientation) + u16(0) +
            u32(0) + text
        return jpegSegment(0xE1, "Exif\u0000\u0000".toByteArray() + tiff)
    }

    /** Orientation from the first EXIF APP1 in [jpeg], or null if there is none. */
    fun orientationIn(jpeg: ByteArray): Int? {
        val at = jpeg.indexOf("Exif\u0000\u0000".toByteArray())
        if (at < 0) return null
        val t = at + 6
        val le = jpeg[t] == 'I'.code.toByte()
        fun u16(o: Int): Int {
            val a = jpeg[t + o].toInt() and 0xFF; val b = jpeg[t + o + 1].toInt() and 0xFF
            return if (le) a or (b shl 8) else (a shl 8) or b
        }
        fun u32(o: Int): Int = if (le) u16(o) or (u16(o + 2) shl 16) else (u16(o) shl 16) or u16(o + 2)
        val ifd = u32(4)
        for (i in 0 until u16(ifd)) {
            val e = ifd + 2 + i * 12
            if (u16(e) == 0x0112) return u16(e + 8)
        }
        return null
    }

    val dqt = jpegSegment(0xDB, ByteArray(65) { it.toByte() })
    val sof0 = jpegSegment(0xC0, byteArrayOf(8, 0, 16, 0, 16, 1, 1, 0x11, 0))
    val sosHeader = jpegSegment(0xDA, byteArrayOf(1, 1, 0, 0, 63, 0))

    /**
     * Entropy-coded bytes that contain a stuffed 0xFF00 and a restart marker, the two
     * sequences a scan may legally hold that look like markers.
     */
    val entropy = byteArrayOf(
        0x12, 0x34, 0xFF.toByte(), 0x00, 0x56, 0xFF.toByte(), 0xD0.toByte(), 0x78, 0x00, 0x7F,
    )

    fun jpeg(vararg parts: ByteArray): ByteArray = parts.fold(ByteArray(0)) { acc, p -> acc + p }

    fun pngChunk(type: String, data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(intBytes(data.size))
        val typeBytes = type.toByteArray(Charsets.US_ASCII)
        out.write(typeBytes)
        out.write(data)
        val crc = CRC32().apply { update(typeBytes); update(data) }.value
        out.write(intBytes(crc.toInt()))
        return out.toByteArray()
    }

    val PNG_SIG = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A, 0x1A, 0x0A)
    val ihdr = pngChunk("IHDR", intBytes(1) + intBytes(1) + byteArrayOf(8, 2, 0, 0, 0))
    val idat = pngChunk("IDAT", byteArrayOf(0x78, 0x9C.toByte(), 0x63, 0x60, 0x60, 0x60, 0, 0, 0, 4, 0, 1))
    val iend = pngChunk("IEND", ByteArray(0))

    fun intBytes(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())

    fun ByteArray.indexOf(needle: ByteArray): Int {
        outer@ for (i in 0..size - needle.size) {
            for (j in needle.indices) if (this[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }

    fun ByteArray.contains(text: String): Boolean = indexOf(text.toByteArray()) >= 0
}
