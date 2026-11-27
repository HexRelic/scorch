package io.github.hexrelic.scorch.core

import io.github.hexrelic.scorch.core.TestFiles.contains
import io.github.hexrelic.scorch.core.TestFiles.indexOf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class MetadataCleanerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val copyOptions = ShredOptions(metadataOutput = MetadataOutput.COPY_ALONGSIDE, resetTimestamps = false)
    private val inPlaceOptions = copyOptions.copy(metadataOutput = MetadataOutput.IN_PLACE)

    private fun write(name: String, bytes: ByteArray): File = tmp.newFile(name).apply { writeBytes(bytes) }

    private fun clean(file: File, options: ShredOptions): MetadataCleaner.Report =
        MetadataCleaner.clean(file, options, Shredder(options, NoopSink))

    // ------------------------------------------------------------------ JPEG

    private val baseline = TestFiles.jpeg(
        TestFiles.SOI, TestFiles.app0Jfif, TestFiles.app1Exif("GPS 51.5N 0.1W"), TestFiles.dqt,
        TestFiles.sof0, TestFiles.sosHeader, TestFiles.entropy, TestFiles.EOI,
    )

    @Test
    fun jpegExifIsRemovedAndScanIsCopiedExactly() {
        val src = write("photo.jpg", baseline)
        val report = clean(src, copyOptions)
        val out = File(report.outputPath!!).readBytes()

        assertFalse(out.contains("Exif"))
        assertTrue(out.contains("JFIF"))
        val scan = TestFiles.sosHeader + TestFiles.entropy + TestFiles.EOI
        assertTrue("scan data must survive byte for byte", out.indexOf(scan) > 0)
        assertArrayEquals("copy mode must not touch the original", baseline, src.readBytes())
    }

    @Test
    fun jpegDataAfterEndOfImageIsRemoved() {
        // Phones append whole secondary JPEGs (depth maps, MPF images) or a video after EOI.
        // Those carry their own EXIF, GPS included.
        val embedded = TestFiles.jpeg(TestFiles.SOI, TestFiles.app1Exif("GPS 48.8N 2.3E"), TestFiles.EOI)
        val src = write("portrait.jpg", baseline + embedded + "ftypmp42 motion photo".toByteArray())

        val report = clean(src, copyOptions)
        val out = File(report.outputPath!!).readBytes()

        assertFalse("embedded EXIF after EOI survived", out.contains("Exif"))
        assertFalse(out.contains("motion photo"))
        assertArrayEquals(TestFiles.EOI, out.copyOfRange(out.size - 2, out.size))
        assertTrue(report.findings.any { it.label.contains("after the end of the image") })
    }

    @Test
    fun jpegAppSegmentBetweenProgressiveScansIsRemoved() {
        val progressive = TestFiles.jpeg(
            TestFiles.SOI, TestFiles.app0Jfif, TestFiles.dqt, TestFiles.sof0,
            TestFiles.sosHeader, TestFiles.entropy,
            TestFiles.app1Exif("GPS hidden between scans"),
            TestFiles.sosHeader, TestFiles.entropy, TestFiles.EOI,
        )
        val src = write("progressive.jpg", progressive)
        val out = File(clean(src, copyOptions).outputPath!!).readBytes()

        assertFalse(out.contains("Exif"))
        val bothScans = TestFiles.sosHeader + TestFiles.entropy + TestFiles.sosHeader + TestFiles.entropy + TestFiles.EOI
        assertTrue(out.indexOf(bothScans) > 0)
    }

    @Test
    fun jpegTrailerIsKeptWhenOnlyColourProfilesAreStripped() {
        val src = write("keep.jpg", baseline + "trailer".toByteArray())
        val options = copyOptions.copy(stripExif = false, stripColourProfiles = true)
        val report = MetadataCleaner.inspect(src, options)
        assertTrue(report.findings.none { it.label.contains("after the end") })
    }

    @Test
    fun jpegAdobeColourMarkerIsKept() {
        // APP14 "Adobe" says how to read the colour channels (RGB, YCbCr, CMYK or YCCK).
        // Without it a decoder guesses, and CMYK or RGB-encoded pictures come out in the
        // wrong colours. It holds no personal data.
        val adobe = TestFiles.jpegSegment(0xEE, "Adobe".toByteArray() + byteArrayOf(0, 100, 0, 0, 0, 0, 2))
        val src = write("cmyk.jpg", TestFiles.jpeg(
            TestFiles.SOI, adobe, TestFiles.app1Exif("GPS 41.9N 12.5E"), TestFiles.dqt,
            TestFiles.sof0, TestFiles.sosHeader, TestFiles.entropy, TestFiles.EOI,
        ))
        val out = File(clean(src, copyOptions).outputPath!!).readBytes()

        assertFalse(out.contains("GPS"))
        assertTrue("Adobe APP14 marker was dropped", out.indexOf(adobe) > 0)
    }

    @Test
    fun jpegOrientationSurvivesExifRemoval() {
        // Phones store portrait photos sideways and set EXIF Orientation; dropping the tag
        // makes the cleaned photo show up rotated. Only the orientation is kept.
        val src = write("portrait.jpg", TestFiles.jpeg(
            TestFiles.SOI, TestFiles.app0Jfif, TestFiles.exifWithOrientation(6, "Pixel 9 GPS 45.4N"),
            TestFiles.dqt, TestFiles.sof0, TestFiles.sosHeader, TestFiles.entropy, TestFiles.EOI,
        ))
        val report = clean(src, copyOptions)
        val out = File(report.outputPath!!).readBytes()

        assertFalse(out.contains("Pixel"))
        assertFalse(out.contains("GPS"))
        assertEquals(6, TestFiles.orientationIn(out))
        assertTrue(report.findings.any { it.label.contains("orientation kept") })
    }

    @Test
    fun jpegLittleEndianOrientationIsReadToo() {
        val src = write("le.jpg", TestFiles.jpeg(
            TestFiles.SOI, TestFiles.exifWithOrientation(8, "camera", littleEndian = true),
            TestFiles.dqt, TestFiles.sof0, TestFiles.sosHeader, TestFiles.entropy, TestFiles.EOI,
        ))
        val out = File(clean(src, copyOptions).outputPath!!).readBytes()
        assertFalse(out.contains("camera"))
        assertEquals(8, TestFiles.orientationIn(out))
    }

    @Test
    fun jpegNormalOrientationLeavesNoExifAtAll() {
        val src = write("upright.jpg", TestFiles.jpeg(
            TestFiles.SOI, TestFiles.exifWithOrientation(1, "camera"),
            TestFiles.dqt, TestFiles.sof0, TestFiles.sosHeader, TestFiles.entropy, TestFiles.EOI,
        ))
        val out = File(clean(src, copyOptions).outputPath!!).readBytes()
        assertFalse(out.contains("Exif"))
    }

    @Test
    fun inPlaceRewritesTheOriginalAndLeavesNothingBehind() {
        val src = write("portrait.jpg", TestFiles.jpeg(
            TestFiles.SOI, TestFiles.app0Jfif, TestFiles.exifWithOrientation(6, "Pixel 9 GPS 45.4N"),
            TestFiles.dqt, TestFiles.sof0, TestFiles.sosHeader, TestFiles.entropy, TestFiles.EOI,
        ))
        write("neighbour.jpg", baseline)

        val report = clean(src, inPlaceOptions)
        val out = src.readBytes()

        assertEquals(src.absolutePath, report.outputPath)
        assertFalse(out.contains("Pixel"))
        assertEquals(6, TestFiles.orientationIn(out))
        assertTrue(out.indexOf(TestFiles.sosHeader + TestFiles.entropy + TestFiles.EOI) > 0)
        assertEquals("staging copy left behind", listOf("neighbour.jpg", "portrait.jpg"), tmp.root.list()!!.sorted())
        assertArrayEquals(baseline, File(tmp.root, "neighbour.jpg").readBytes())
    }

    @Test
    fun copyModeNeverChangesTheOriginalsDate() {
        // "Never touches the original" includes its date: a reset date moves the photo to
        // 1980 in the gallery. Covers the paths where nothing is written, too.
        val options = copyOptions.copy(resetTimestamps = true)
        val stamp = 1_700_000_000_000L
        val withExif = write("a.jpg", baseline).apply { setLastModified(stamp) }
        val noMeta = write("b.jpg", TestFiles.jpeg(
            TestFiles.SOI, TestFiles.app0Jfif, TestFiles.dqt, TestFiles.sof0,
            TestFiles.sosHeader, TestFiles.entropy, TestFiles.EOI,
        )).apply { setLastModified(stamp) }
        val other = write("c.txt", "not a picture".toByteArray()).apply { setLastModified(stamp) }

        listOf(withExif, noMeta, other).forEach { clean(it, options) }
        clean(withExif, options.copy(stripExif = false, stripColourProfiles = false))

        listOf(withExif, noMeta, other).forEach { assertEquals(it.name, stamp, it.lastModified()) }
    }

    @Test
    fun copyModeNeverOverwritesAnExistingFile() {
        val src = write("photo.jpg", baseline)
        val mine = "my own file".toByteArray()
        write("photo_clean.jpg", mine)
        for (n in 2 until 1000) write("photo_clean-$n.jpg", mine)

        try {
            clean(src, copyOptions)
            fail("expected IOException when every name is taken")
        } catch (_: IOException) {
            // expected
        }
        assertArrayEquals(mine, File(tmp.root, "photo_clean.jpg").readBytes())
        assertArrayEquals(mine, File(tmp.root, "photo_clean-999.jpg").readBytes())
        assertArrayEquals(baseline, src.readBytes())
    }

    // ------------------------------------------------------------------ PNG

    @Test
    fun pngTextChunksAreRemoved() {
        val png = TestFiles.PNG_SIG + TestFiles.ihdr +
            TestFiles.pngChunk("tEXt", "Author\u0000someone".toByteArray()) +
            TestFiles.idat + TestFiles.iend
        val src = write("image.png", png)
        val out = File(clean(src, copyOptions).outputPath!!).readBytes()

        assertFalse(out.contains("someone"))
        assertArrayEquals(TestFiles.PNG_SIG + TestFiles.ihdr + TestFiles.idat + TestFiles.iend, out)
    }

    @Test
    fun pngWithHugeChunkLengthIsRejectedWithoutAllocating() {
        // A 2 GiB chunk length in a 60 byte file used to allocate a 2 GiB array: the
        // OutOfMemoryError is not an Exception, so it crashed the whole app from the preview.
        val bogus = TestFiles.intBytes(0x7FFF_FFF0) + "tEXt".toByteArray() + ByteArray(8)
        val src = write("evil.png", TestFiles.PNG_SIG + TestFiles.ihdr + bogus)

        val report = MetadataCleaner.inspect(src, copyOptions)
        assertFalse(report.supported)
        assertTrue(report.format.startsWith("malformed"))

        try {
            clean(src, copyOptions)
            fail("expected IOException")
        } catch (_: IOException) {
            // expected
        }
        assertEquals("no output file may be left behind", listOf("evil.png"), tmp.root.list()!!.sorted())
    }

    // ------------------------------------------------------------------ dry run

    @Test
    fun dryRunMetadataJobWritesNothing() {
        val src = write("photo.jpg", baseline)
        val options = inPlaceOptions.copy(dryRun = true)

        JobEngine.run(JobRequest.Metadata(listOf(src.absolutePath), options))

        assertArrayEquals("dry run modified the original", baseline, src.readBytes())
        assertEquals("dry run left files behind", listOf("photo.jpg"), tmp.root.list()!!.sorted())
        val state = JobEngine.state.value as JobState.Finished
        assertEquals(0, state.itemsFailed)
        assertTrue(state.notes.any { it.contains("dry run") })
        JobEngine.acknowledge()
    }
}

object NoopSink : ProgressSink {
    override fun checkCancelled() = Unit
    override fun addBytes(count: Long) = Unit
    override fun setItem(name: String, index: Int, count: Int) = Unit
    override fun setPass(index: Int, count: Int, label: String, verifying: Boolean) = Unit
    override fun setTotalBytes(total: Long) = Unit
    override fun setIndeterminate(indeterminate: Boolean) = Unit
}
