package com.twinlore.app.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val esDeLogFormat = DateTimeFormatter.ofPattern("uuuu MMM d HH:mm:ss", Locale.ENGLISH)
private val logSpaces = Regex("\\s+")
private val paddedDay = Regex("^(\\w{3} )0")

internal fun playHistoryLogTime(
    source: LastPlayedSource,
    record: String,
    observedAt: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Long? = when (source) {
    LastPlayedSource.COCOON -> runCatching {
        val timestamp = record.substringAfter('[', "").substringBefore(']').replaceFirst(' ', 'T')
        val parsed = DateTimeFormatter.ISO_DATE_TIME.parse(timestamp)
        val local = LocalDateTime.from(parsed)
        val offset = parsed.query(java.time.temporal.TemporalQueries.offset())
        (offset?.let { local.toInstant(it) } ?: local.atZone(zone).toInstant()).toEpochMilli()
    }.getOrNull()
    LastPlayedSource.ES_DE -> runCatching {
        val now = Instant.ofEpochMilli(observedAt).atZone(zone)
        val prefix = record.substringBefore(" Info:").trim()
            .replace(logSpaces, " ")
            .replace(paddedDay, "$1")
        val parsed = LocalDateTime.parse("${now.year} $prefix", esDeLogFormat)
        // The log omits the year, including when a December launch survives into January.
        val date = if (parsed.monthValue == 12 && now.monthValue == 1) parsed.minusYears(1) else parsed
        date.atZone(zone).toInstant().toEpochMilli().takeIf { it <= observedAt + 5_000 }
    }.getOrNull()
    else -> null
}
