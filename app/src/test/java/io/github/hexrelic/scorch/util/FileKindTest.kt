package io.github.hexrelic.scorch.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileKindTest {

    @Test
    fun commonTypesGetTheirOwnKind() {
        assertEquals(FileKind.PDF, FileKind.of("Invoice 2026.PDF"))
        assertEquals(FileKind.DOCUMENT, FileKind.of("cv.docx"))
        assertEquals(FileKind.DATA, FileKind.of("config.json"))
        assertEquals(FileKind.SPREADSHEET, FileKind.of("budget.xlsx"))
        assertEquals(FileKind.IMAGE, FileKind.of("IMG_0001.HEIC"))
        assertEquals(FileKind.VIDEO, FileKind.of("clip.ts"))
        assertEquals(FileKind.PRESENTATION, FileKind.of("talk.key"))
        assertEquals(FileKind.ARCHIVE, FileKind.of("backup.tar.gz"))
        assertEquals(FileKind.KEY, FileKind.of("vault.kdbx"))
    }

    @Test
    fun namesWithoutARealExtensionAreOther() {
        assertEquals(FileKind.OTHER, FileKind.of(".bashrc"))
        assertEquals(FileKind.OTHER, FileKind.of("README"))
        assertEquals(FileKind.OTHER, FileKind.of("trailing."))
        assertEquals(FileKind.OTHER, FileKind.of("data.unknownext"))
    }

    @Test
    fun badgeLabelIsTheShortExtension() {
        assertEquals("DOCX", FileKind.badgeLabel("cv.docx"))
        assertNull(FileKind.badgeLabel("archive.torrent"))
        assertNull(FileKind.badgeLabel(".bashrc"))
        assertNull(FileKind.badgeLabel("weird.p\u202Edf"))
    }
}
