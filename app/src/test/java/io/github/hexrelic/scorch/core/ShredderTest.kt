package io.github.hexrelic.scorch.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class ShredderTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val options = ShredOptions(method = ShredMethod.RANDOM_1, renameRounds = 2)

    @Test
    fun shredRemovesFileAndVerifies() {
        val dir = tmp.newFolder("sel")
        val f = File(dir, "secret.txt").apply { writeText("x".repeat(200_000)) }
        val shredder = Shredder(options, NoopSink)

        shredder.expand(listOf(dir)).forEach(shredder::shred)
        shredder.removeEmptyDirectories(listOf(dir))

        assertFalse(f.exists())
        assertFalse(dir.exists())
    }

    @Test
    fun emptyDirectoryCleanupDoesNotFollowSymlinks() {
        // Outside the selection: a folder with an empty subfolder another app relies on.
        val outside = tmp.newFolder("DCIM")
        val keep = File(outside, "Camera").apply { mkdirs() }

        val selected = tmp.newFolder("selected")
        File(selected, "doc.txt").writeText("hello")
        Files.createSymbolicLink(File(selected, "link").toPath(), outside.toPath())

        val shredder = Shredder(options, NoopSink)
        val files = shredder.expand(listOf(selected))
        assertEquals("symlinked folder must not be expanded", 1, files.size)
        files.forEach(shredder::shred)
        shredder.removeEmptyDirectories(listOf(selected))

        assertTrue("an empty folder outside the selection was deleted", keep.isDirectory)
    }

    @Test
    fun dryRunTouchesNothing() {
        val f = tmp.newFile("a.bin").apply { writeBytes(ByteArray(4096) { 7 }) }
        Shredder(options.copy(dryRun = true), NoopSink).shred(f)
        assertTrue(f.exists())
        assertTrue(f.readBytes().all { it == 7.toByte() })
    }
}
