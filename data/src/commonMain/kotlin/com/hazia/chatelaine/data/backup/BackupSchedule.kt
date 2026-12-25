package com.hazia.chatelaine.data.backup

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** When the automatic backup runs (R60): once a day. */
object BackupSchedule {
    /**
     * Whether a backup is due: none was made yet ([lastMillis] null), or the last one was made on another date, as the
     * date in its name goes. Not after 24 hours: an app opened a little earlier each day would skip days.
     */
    fun due(lastMillis: Long?, now: Long, zone: TimeZone = TimeZone.currentSystemDefault()): Boolean =
        lastMillis == null || dateOf(lastMillis, zone) != dateOf(now, zone)

    private fun dateOf(millis: Long, zone: TimeZone) = Instant.fromEpochMilliseconds(millis).toLocalDateTime(zone).date
}
