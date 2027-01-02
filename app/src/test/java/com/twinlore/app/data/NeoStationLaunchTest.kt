package com.twinlore.app.data

import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeoStationLaunchTest {
    private fun launch(seconds: Long, path: String = "content://roms/a:b") =
        neoLaunch("Quartz.v2.gba", path, " ", "gba", "2026-03-01T02:00:00.123456", seconds,
            ZoneOffset.ofHours(2)).let { it.copy(observedAt = requireNotNull(it.playedAt)) }

    @Test
    fun localTimestampAndFilenameFallback() {
        val game = launch(0)
        assertEquals("Quartz.v2", game.name)
        assertEquals("gba", game.platform)
        assertEquals(java.time.Instant.parse("2026-03-01T00:00:00.123Z").toEpochMilli(), game.playedAt)
    }

    @Test
    fun playtimeFlushIsIgnoredButAnotherRomAndRelaunchAreAllowed() {
        val game = launch(68_125)
        val playedAt = requireNotNull(game.playedAt)
        val before = "neo:${playedAt - 10_000}:68115:content://roms/a:b"
        assertFalse(isNeoLaunch(before, game))
        assertTrue(isNeoLaunch(before, launch(68_125, "/roms/B.gba")))
        assertTrue(isNeoLaunch(before, launch(68_115)))
        assertFalse(isNeoLaunch(game.record, game))
    }

    @Test
    fun detectsRelaunchWhenFirstPollSeesAnotherPlaytimeFlush() {
        val game = launch(120)
        val playedAt = requireNotNull(game.playedAt)
        val before = "neo:${playedAt - 90_000}:112:content://roms/a:b"
        assertTrue(isNeoLaunch(before, game))
        assertFalse(isNeoLaunch(before, launch(200)))
        assertFalse(isNeoLaunch(before, launch(100)))
    }

    @Test
    fun longSessionWithTimerDriftDoesNotCountAsARelaunch() {
        val game = launch(69_976)
        val playedAt = requireNotNull(game.playedAt)
        val before = "neo:${playedAt - 1_956_000}:68115:content://roms/a:b"
        assertFalse(isNeoLaunch(before, game))
    }

    @Test
    fun playtimeFlushKeepsPendingGameFromSetup() {
        val scanned = launch(68_115)
        assertTrue(launch(68_125).matchesPendingRecord(scanned.record))
        assertFalse(launch(68_125, "/roms/B.gba").matchesPendingRecord(scanned.record))
    }

    @Test
    fun offsetTimestampDoesNotUseDeviceZone() {
        val game = neoLaunch("Quartz.gba", "/roms/Quartz.gba", null, "gba",
            "2026-03-01 02:00:00.123456+01:00", 0, ZoneOffset.ofHours(2))
        assertEquals(java.time.Instant.parse("2026-03-01T01:00:00.123Z").toEpochMilli(), game.playedAt)
    }

    @Test
    fun oldSyncDoesNotCountAsLaunch() {
        val game = launch(0)
        assertFalse(isNeoLaunch(null, game.copy(observedAt = game.observedAt + 301_000)))
    }
}
