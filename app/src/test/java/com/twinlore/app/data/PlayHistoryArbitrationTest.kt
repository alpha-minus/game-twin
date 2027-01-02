package com.twinlore.app.data

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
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
        assertNull(PlayHistoryArbitration.choose(listOf(neo, retroArch.copy(playedAt = 200))))
        assertEquals(neo, PlayHistoryArbitration.choose(listOf(neo,
            retroArch.copy(romPath = "/storage/AB12-CD34/ROMs/Quartz.gba", playedAt = 200))))
    }

    @Test
    fun `Thor historical conflict resolves from the launch timestamps in the logs`() {
        val now = Instant.parse("2027-01-02T12:27:15Z").toEpochMilli()
        val zone = ZoneId.of("Europe/Berlin")
        val cocoonTime = playHistoryLogTime(LastPlayedSource.COCOON,
            "[2027-01-02 13:19:00.656] [----] ══════ Launch: Quartz ══════", now, zone)
        val esDeTime = playHistoryLogTime(LastPlayedSource.ES_DE,
            """Jan 02 13:24:27 Info: Launching game "Jade" from system "gba"""", now, zone)
        assertEquals(Instant.parse("2027-01-02T12:19:00.656Z").toEpochMilli(), cocoonTime)
        assertEquals(Instant.parse("2027-01-02T12:24:27Z").toEpochMilli(), esDeTime)

        val cocoon = launch(LastPlayedSource.COCOON, "/roms/Quartz.gba", cocoonTime).copy(observedAt = now)
        val esDe = launch(LastPlayedSource.ES_DE, "/roms/Jade.gba", esDeTime).copy(observedAt = now)
        val retroArch = launch(LastPlayedSource.RETROARCH, "/roms/Onyx.gba").copy(observedAt = now)
        assertEquals(cocoon, PlayHistoryArbitration.resolve(emptyList(), listOf(retroArch, cocoon), true))
        assertEquals(esDe, PlayHistoryArbitration.resolve(emptyList(), listOf(cocoon, retroArch, esDe), true))

        val neo = neoLaunch("Amber.gba", "/roms/Amber.gba", null, "gba", "2027-01-02T13:26:57.559644",
            0, zone).copy(observedAt = now)
        assertEquals(neo, PlayHistoryArbitration.choose(listOf(esDe, retroArch, neo, cocoon)))
    }

    @Test
    fun `ambiguous undated histories and equally dated different games need more evidence`() {
        val gba = launch(LastPlayedSource.ES_DE, "/roms/gba/Quartz.gba")
        val psp = launch(LastPlayedSource.COCOON, "/roms/psp/Quartz.iso")
        assertNull(PlayHistoryArbitration.choose(listOf(gba, psp)))
        assertNull(PlayHistoryArbitration.choose(listOf(gba.copy(playedAt = 200), psp.copy(playedAt = 200))))
        assertEquals(psp.copy(playedAt = 200), PlayHistoryArbitration.choose(listOf(gba, psp.copy(playedAt = 200))))
    }

    @Test
    fun `a newly added RetroArch game can follow an older dated frontend launch`() {
        val cocoon = launch(LastPlayedSource.COCOON, "/roms/Quartz.gba", 200)
        val retroArch = launch(LastPlayedSource.RETROARCH, "/roms/Onyx.gba")
        assertEquals(retroArch, PlayHistoryArbitration.resolve(listOf(retroArch), listOf(cocoon, retroArch), false))
        assertNull(PlayHistoryArbitration.resolve(emptyList(), listOf(cocoon, retroArch), false))
    }

    @Test
    fun `multiple logs from one frontend are ranked by content regardless of discovery order`() {
        val older = launch(LastPlayedSource.COCOON, "/roms/Quartz.gba", 100)
        val newer = launch(LastPlayedSource.COCOON, "/roms/Jade.gba", 200)
        assertEquals(newer, PlayHistoryArbitration.choose(listOf(older, newer)))
        assertEquals(newer, PlayHistoryArbitration.choose(listOf(newer, older)))
        assertEquals(newer, PlayHistoryArbitration.choose(listOf(newer, older.copy(playedAt = 90_000))))
    }

    @Test
    fun `ES-DE year rollover and Cocoon timestamp formats retain launch order`() {
        val now = Instant.parse("2027-01-01T00:02:00Z").toEpochMilli()
        val zone = ZoneOffset.UTC
        assertEquals(Instant.parse("2026-12-31T23:59:59Z").toEpochMilli(),
            playHistoryLogTime(LastPlayedSource.ES_DE, "Dec 31 23:59:59 Info: Launching game", now, zone))
        assertEquals(Instant.parse("2027-01-01T00:01:00Z").toEpochMilli(),
            playHistoryLogTime(LastPlayedSource.COCOON, "[2027-01-01 01:01:00+01:00] Launch", now, zone))
        assertEquals(Instant.parse("2027-01-01T00:01:00Z").toEpochMilli(),
            playHistoryLogTime(LastPlayedSource.COCOON, "[2027-01-01 00:01:00] Launch", now, zone))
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
