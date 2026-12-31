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
        val initial = launch(10)
        val before = initial.record.replace(initial.playedAt.toString(), "1000")
        assertFalse(isNeoLaunch(before, launch(20)))
        assertTrue(isNeoLaunch(before, launch(20, "/roms/B.gba")))
        assertTrue(isNeoLaunch(before, initial))
    }

    @Test
    fun oldSyncDoesNotCountAsLaunch() {
        val game = launch(0)
        assertFalse(isNeoLaunch(null, game.copy(observedAt = game.observedAt + 301_000)))
    }
}
