package com.twinlore.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayHistoryArbitrationTest {
    @Test
    fun `a frontend and RetroArch reporting the same ROM resolve once`() {
        val frontend = launch(LastPlayedSource.ES_DE, "/roms/gba/Quartz.gba")
        val retroArch = launch(LastPlayedSource.RETROARCH, "/roms/gba/Quartz.gba")
        assertEquals(frontend, PlayHistoryArbitration.choose(listOf(frontend, retroArch)))
    }

    @Test
    fun `NeoStation document and RetroArch path identify the same ROM`() {
        val neo = launch(LastPlayedSource.NEOSTATION,
            "content://com.android.externalstorage.documents/tree/primary%3AROMs" +
                "/document/primary%3AROMs%2Fsnes%2FQuartz+%20(Europe).zip", playedAt = 200)
        val retroArch = launch(LastPlayedSource.RETROARCH, "/sdcard/ROMs/snes/Quartz+ (Europe).zip")
        assertEquals(neo, PlayHistoryArbitration.choose(listOf(neo, retroArch)))
    }

    @Test
    fun `SD card and internal paths remain separate`() {
        val neo = launch(LastPlayedSource.NEOSTATION,
            "content://com.android.externalstorage.documents/document/AB12-CD34%3AROMs%2FQuartz.gba",
            playedAt = 200)
        val retroArch = launch(LastPlayedSource.RETROARCH, "/storage/emulated/0/ROMs/Quartz.gba")
        assertNull(PlayHistoryArbitration.choose(listOf(neo, retroArch)))
        assertEquals(neo, PlayHistoryArbitration.choose(listOf(neo,
            retroArch.copy(romPath = "/storage/AB12-CD34/ROMs/Quartz.gba"))))
    }

    @Test
    fun `equal titles with different ROM paths require ordering`() {
        val gba = launch(LastPlayedSource.ES_DE, "/roms/gba/Quartz.gba")
        val psp = launch(LastPlayedSource.COCOON, "/roms/psp/Quartz.iso", playedAt = 200)
        assertNull(PlayHistoryArbitration.choose(listOf(gba, psp)))
        assertEquals(psp, PlayHistoryArbitration.choose(listOf(gba.copy(playedAt = 100), psp)))
    }

    @Test
    fun `an undated playlist reorder cannot switch the vault`() {
        val before = listOf("A.gba", "B.gba", "C.gba")
        assertFalse(PlayHistoryArbitration.newPlaylistHead(before, listOf("C.gba", "A.gba", "B.gba")))
        assertFalse(PlayHistoryArbitration.newPlaylistHead(before, listOf("Z.gba", "Y.gba")))
        assertTrue(PlayHistoryArbitration.newPlaylistHead(before, listOf("Y.gba", "Z.gba", "A.gba", "B.gba")))
        assertTrue(PlayHistoryArbitration.newPlaylistHead(emptyList(), listOf("A.gba")))
    }

    private fun launch(source: LastPlayedSource, path: String, playedAt: Long? = null) =
        PlayHistoryCandidate(
            source = source,
            record = source.name,
            name = "Quartz",
            platform = null,
            romPath = path,
            romFilename = path.substringAfterLast('/'),
            intent = null,
            playedAt = playedAt,
            observedAt = 300,
        )
}
