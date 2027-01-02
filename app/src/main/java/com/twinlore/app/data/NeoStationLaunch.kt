package com.twinlore.app.data

import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.time.ZoneId

internal fun neoLaunch(
    filename: String, path: String, title: String?, system: String?, timestamp: String, seconds: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): PlayHistoryCandidate {
    // Dart DateTime.now().toIso8601String() uses local time without an offset.
    val iso = timestamp.replace(' ', 'T')
    val played = try {
        OffsetDateTime.parse(iso).toInstant()
    } catch (_: DateTimeParseException) {
        LocalDateTime.parse(iso).atZone(zone).toInstant()
    }.toEpochMilli()
    return PlayHistoryCandidate(
        LastPlayedSource.NEOSTATION, "neo:$played:$seconds:$path",
        title?.trim()?.takeIf { it.isNotEmpty() } ?: filename.substringBeforeLast('.'),
        system, path, filename, null, played,
    )
}

// A setup result still refers to the same game after NeoStation writes playtime.
internal fun PlayHistoryCandidate.matchesPendingRecord(pending: String): Boolean {
    if (record == pending) return true
    if (source != LastPlayedSource.NEOSTATION || !pending.startsWith("neo:")) return false
    return pending.removePrefix("neo:").split(':', limit = 3).getOrNull(2) == romPath
}

// NeoStation advances both fields during play, roughly every ten seconds in 0.11.
internal fun isNeoLaunch(previous: String?, candidate: PlayHistoryCandidate): Boolean {
    val played = candidate.playedAt ?: return false
    if (candidate.observedAt - played !in -60_000..300_000) return false
    if (previous == null) return true
    val before = previous.substringAfter("neo:").split(':', limit = 3)
    val after = candidate.record.substringAfter("neo:").split(':', limit = 3)
    if (before.size != 3 || after.size != 3) return false
    val previousPlayed = before[0].toLongOrNull() ?: return false
    if (played <= previousPlayed) return false
    if (before[2] != after[2]) return true

    val previousPlaytime = before[1].toLongOrNull() ?: return false
    val playtime = after[1].toLongOrNull() ?: return false
    if (playtime == previousPlaytime) return true
    if (playtime < previousPlaytime || previousPlaytime < 0) return false

    // A poll can miss the timestamp-only write and see the next playtime flush.
    // Allow two flush intervals plus drift. In the 0.11 capture, playtime
    // advanced by 1,861 seconds over 1,956 wall-clock seconds of one session.
    val elapsedSeconds = (played - previousPlayed) / 1000
    val tolerance = 20 + elapsedSeconds / 10
    return elapsedSeconds - (playtime - previousPlaytime) > tolerance
}
