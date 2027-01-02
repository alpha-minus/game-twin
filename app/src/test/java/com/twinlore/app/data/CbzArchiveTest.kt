package com.twinlore.app.data

import com.twinlore.app.domain.GuideFileType
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CbzArchiveTest {
    @get:Rule val folder = TemporaryFolder()

    private fun archive(vararg names: String) = folder.newFile().also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            names.forEach {
                zip.putNextEntry(ZipEntry(it))
                zip.write(it.toByteArray())
                zip.closeEntry()
            }
        }
    }

    @Test fun sortsChaptersAndPagesAndSkipsMetadata() {
        val file = archive("10/1.jpg", "2/10.PNG", "2/2.webp", "ComicInfo.xml", "__MACOSX/1.jpg",
            "2/._2.jpg", "../outside.jpg", "2/01.JPEG")
        assertEquals(listOf("2/01.JPEG", "2/2.webp", "2/10.PNG", "10/1.jpg"), CbzArchive.pages(file))
        val out = folder.newFile()
        CbzArchive.extractPage(file, "2/2.webp", out)
        assertEquals("2/2.webp", out.readText())
    }

    @Test fun rejectsEmptyAndMalformedArchives() {
        assertThrows(IllegalArgumentException::class.java) { CbzArchive.pages(archive("ComicInfo.xml")) }
        assertThrows(java.util.zip.ZipException::class.java) { CbzArchive.pages(folder.newFile()) }
    }

    @Test fun distinguishesComicsFromOrdinaryZips() {
        assertTrue(CbzArchive.matches("Book.CBZ", "application/zip"))
        assertTrue(CbzArchive.matches("download", "application/vnd.comicbook+zip"))
        assertFalse(CbzArchive.matches("site.zip", "application/zip"))
        assertEquals(GuideFileType.CBZ, GuideFileType.fromFileName("Book.CBZ"))
        assertEquals("CBZ", GuideFileType.fromFileTypeColumn("cbz").displayLabel)
    }
}
