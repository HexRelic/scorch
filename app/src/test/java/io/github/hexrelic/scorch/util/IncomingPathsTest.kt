package io.github.hexrelic.scorch.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files
import kotlin.random.Random

class IncomingPathsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val primary = "/storage/emulated/0"

    @Test
    fun documentIdsMapToVolumes() {
        assertEquals(listOf("$primary/Download/a.pdf"), IncomingPaths.fromDocumentId("primary:Download/a.pdf", primary))
        assertEquals(listOf("/storage/1A2B-3C4D/DCIM/x.jpg"), IncomingPaths.fromDocumentId("1A2B-3C4D:DCIM/x.jpg", primary))
        assertEquals(listOf("$primary/Download/a.pdf"), IncomingPaths.fromDocumentId("raw:$primary/Download/a.pdf", primary))
        // A volume name that tries to climb out of /storage is refused.
        assertEquals(emptyList<String>(), IncomingPaths.fromDocumentId("../../data:x", primary))
        assertEquals(emptyList<String>(), IncomingPaths.fromDocumentId("msf:42", primary).filter { it.contains("..") })
    }

    @Test
    fun fileManagerLinkFormatsYieldThePath() {
        val root = IncomingPaths.fromLinkPath("/root/storage/emulated/0/Download/a b.pdf", primary)
        assertEquals("/storage/emulated/0/Download/a b.pdf", root.first())
        val fileUri = IncomingPaths.fromLinkPath("/file:///storage/emulated/0/Notes/x.txt", primary)
        assertEquals("/storage/emulated/0/Notes/x.txt", fileUri.first())
        val relative = IncomingPaths.fromLinkPath("/external_files/Download/a.pdf", primary)
        assertTrue("$primary/Download/a.pdf" in relative)
    }

    @Test
    fun candidatesOutsideTheVolumesAreDropped() {
        val volume = tmp.newFolder("vol")
        val inside = File(volume, "doc.txt").apply { writeText("x") }
        val outside = tmp.newFile("secret.txt")
        val sneaky = "${volume.path}/../secret.txt"
        val link = File(volume, "link.txt").also { Files.createSymbolicLink(it.toPath(), outside.toPath()) }

        val kept = IncomingPaths.inVolumes(listOf(sneaky, outside.path, link.path, inside.path, inside.path), listOf(volume.path))

        assertEquals(listOf(inside.canonicalFile), kept)
    }

    @Test
    fun sameContentNeedsSizeAndBytesToMatch() {
        val data = Random(7).nextBytes(300_000)
        val file = tmp.newFile("a.bin").apply { writeBytes(data) }
        val seekable = { offset: Long, length: Int -> data.copyOfRange(offset.toInt(), offset.toInt() + length) }

        assertTrue(IncomingPaths.sameContent(file, data.size.toLong(), seekable))
        assertFalse(IncomingPaths.sameContent(file, data.size + 1L, seekable))

        // Same size, same start, different end: a different file.
        val other = data.copyOf().also { it[it.size - 10] = (it[it.size - 10] + 1).toByte() }
        assertFalse(
            IncomingPaths.sameContent(file, data.size.toLong()) { o, l -> other.copyOfRange(o.toInt(), o.toInt() + l) },
        )
    }

    @Test
    fun aPipeIsCheckedByStartAndReportedSize() {
        val data = Random(8).nextBytes(200_000)
        val file = tmp.newFile("b.bin").apply { writeBytes(data) }
        val pipe = { offset: Long, length: Int -> if (offset == 0L) data.copyOf(length) else null }

        assertTrue(IncomingPaths.sameContent(file, data.size.toLong(), pipe))
        // Without a size, the start alone is not enough.
        assertFalse(IncomingPaths.sameContent(file, null, pipe))
    }
}
