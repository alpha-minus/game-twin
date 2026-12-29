package com.twinlore.app.data

import java.time.LocalDateTime
import java.time.ZoneId

internal fun neoLaunch(
    filename: String, path: String, title: String?, system: String?, timestamp: String, seconds: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): PlayHistoryCandidate {
    // Dart DateTime.now().toIso8601String() uses local time without an offset.
    val played = LocalDateTime.parse(timestamp).atZone(zone).toInstant().toEpochMilli()
    return PlayHistoryCandidate(
        LastPlayedSource.NEOSTATION, "neo:$played:$seconds:$path",
        title?.trim()?.takeIf { it.isNotEmpty() } ?: filename.substringBeforeLast('.'),
        system, path, filename, null, played,
    )
}

// Playtime flushes update last_played too. A launch only touches the timestamp.
internal fun isNeoLaunch(previous: String?, candidate: PlayHistoryCandidate): Boolean {
    val played = candidate.playedAt ?: return false
    if (candidate.observedAt - played !in -60_000..300_000) return false
    if (previous == null) return true
    val before = previous.substringAfter("neo:").split(':', limit = 3)
    val after = candidate.record.substringAfter("neo:").split(':', limit = 3)
    return before.size == 3 && after.size == 3 && (before[2] != after[2] || before[1] == after[1])
}
