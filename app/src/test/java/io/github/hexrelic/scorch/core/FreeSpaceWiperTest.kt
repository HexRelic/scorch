package io.github.hexrelic.scorch.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.nio.file.Files

class FreeSpaceWiperTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val options = ShredOptions(freeSpaceReserveMb = 0, freeSpaceChunkMb = 1, method = ShredMethod.ZERO_1)

    /** Pretends the volume has [budget] bytes free, minus whatever the wiper has written. */
    private fun fakeFree(root: File, budget: Long): (File) -> Long = {
        budget - root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    @Test
    fun fillsUntilFullThenCleansUp() {
        val root = tmp.newFolder("vol")
        val result = FreeSpaceWiper(options, NoopSink, fakeFree(root, 3L * 1024 * 1024)).wipe(root)

        assertTrue("wrote ${result.bytesWritten} in ${result.filesCreated} files", result.bytesWritten >= 3L * 1024 * 1024 - 64 * 1024)
        assertEquals("scratch folder must be removed, found ${root.walkTopDown().map { it.relativeTo(root).path }.toList()}", 0, root.list()!!.size)
    }

    @Test
    fun inodeSaturationTreeIsRemovedToo() {
        val root = tmp.newFolder("vol")
        val opts = options.copy(inodeSaturation = true, inodeTargetCount = 4_500)
        val result = FreeSpaceWiper(opts, NoopSink, fakeFree(root, 1L * 1024 * 1024)).wipe(root)

        assertEquals(4_500, result.inodesCreated)
        assertEquals(0, root.list()!!.size)
    }

    @Test
    fun dryRunWritesNothing() {
        val root = tmp.newFolder("vol")
        var sawScratch = false
        val free: (File) -> Long = {
            if (File(root, ".scorch-freespace").exists()) sawScratch = true
            8L * 1024 * 1024
        }
        val result = FreeSpaceWiper(options.copy(dryRun = true), NoopSink, free).wipe(root)

        assertEquals(0L, result.bytesWritten)
        assertFalse("dry run created the scratch folder", sawScratch)
        assertEquals(0, root.list()!!.size)
    }

    /** A folder outside the scratch area that must come through every test untouched. */
    private fun bystander(): File = tmp.newFolder("photos").apply {
        File(this, "IMG_0001.jpg").writeText("holiday")
        File(this, "sub").mkdirs()
        File(this, "sub/IMG_0002.jpg").writeText("birthday")
    }

    private fun assertUntouched(dir: File) {
        assertEquals("holiday", File(dir, "IMG_0001.jpg").readText())
        assertEquals("birthday", File(dir, "sub/IMG_0002.jpg").readText())
        assertEquals(listOf("IMG_0001.jpg", "sub"), dir.list()!!.sorted())
    }

    @Test
    fun leftoverFromAnInterruptedRunIsRemoved() {
        // Power loss or a force stop in the middle of a wipe leaves gigabytes of filler in a
        // hidden folder, and the phone stays full until something removes it.
        val root = tmp.newFolder("vol")
        val scratch = File(root, ".scorch-freespace").apply { mkdirs() }
        File(scratch, "fill-00000.bin").writeBytes(ByteArray(4096))
        File(scratch, "n/0").mkdirs()
        File(scratch, "n/0/e0000000").createNewFile()
        File(root, "Download").mkdirs()
        File(root, "Download/keep.pdf").writeText("mine")

        assertTrue(FreeSpaceWiper.removeLeftover(root))

        assertFalse(scratch.exists())
        assertEquals("mine", File(root, "Download/keep.pdf").readText())
        assertTrue("nothing to do is a success too", FreeSpaceWiper.removeLeftover(root))
    }

    @Test
    fun leftoverCleanupNeverFollowsALinkOut() {
        val outside = bystander()
        val root = tmp.newFolder("vol")
        val scratch = File(root, ".scorch-freespace").apply { mkdirs() }
        File(scratch, "fill-00000.bin").writeBytes(ByteArray(10))
        Files.createSymbolicLink(File(scratch, "link").toPath(), outside.toPath())

        assertTrue(FreeSpaceWiper.removeLeftover(root))

        assertFalse(scratch.exists())
        assertUntouched(outside)
    }

    @Test
    fun scrubbingNamesNeverFollowsALinkOut() {
        val outside = bystander()
        val root = tmp.newFolder("vol")
        val scratch = File(root, ".scorch-freespace").apply { mkdirs() }
        Files.createSymbolicLink(File(scratch, "link").toPath(), outside.toPath())

        FreeSpaceWiper(options.copy(wipeDirectoryEntries = true), NoopSink, fakeFree(root, 1L * 1024 * 1024)).wipe(root)

        assertFalse(scratch.exists())
        assertUntouched(outside)
    }

    @Test
    fun scratchThatIsALinkIsRefused() {
        val outside = bystander()
        val root = tmp.newFolder("vol")
        Files.createSymbolicLink(File(root, ".scorch-freespace").toPath(), outside.toPath())

        try {
            FreeSpaceWiper(options, NoopSink, fakeFree(root, 1L * 1024 * 1024)).wipe(root)
            fail("expected IOException")
        } catch (_: IOException) {
            // expected
        }
        assertUntouched(outside)
        // Cleanup removes the link itself and nothing it points to.
        assertTrue(FreeSpaceWiper.removeLeftover(root))
        assertFalse(Files.exists(File(root, ".scorch-freespace").toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS))
        assertUntouched(outside)
    }
}
