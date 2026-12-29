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
