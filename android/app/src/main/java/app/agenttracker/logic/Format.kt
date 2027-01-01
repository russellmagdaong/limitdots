package app.agenttracker.logic

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE
private const val DAY = 24 * HOUR

/** "now", "41m", "2h 14m", "4h 02m", "4d 3h". */
fun formatCountdown(ms: Long): String = when {
    ms < MINUTE -> "now"
    ms < HOUR -> "${ms / MINUTE}m"
    ms < DAY -> "${ms / HOUR}h ${((ms % HOUR) / MINUTE).toString().padStart(2, '0')}m"
    else -> "${ms / DAY}d ${(ms % DAY) / HOUR}h"
}

private val CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
private val DAY_CLOCK = DateTimeFormatter.ofPattern("EEE h:mm a", Locale.US)

/** Same local day: "4:26 AM"; otherwise "Sat 1:00 PM". */
fun formatResetClock(at: Long, now: Long, zone: ZoneId): String {
    val atTime = Instant.ofEpochMilli(at).atZone(zone)
    val sameDay = atTime.toLocalDate() == Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return (if (sameDay) CLOCK else DAY_CLOCK).format(atTime)
}

/** "just now", "2m ago", "3h ago", "2d ago", or "never". */
fun formatAge(fetchedAt: Long?, now: Long): String {
    if (fetchedAt == null) return "never"
    val age = (now - fetchedAt).coerceAtLeast(0)
    return when {
        age < MINUTE -> "just now"
        age < HOUR -> "${age / MINUTE}m ago"
        age < DAY -> "${age / HOUR}h ago"
        else -> "${age / DAY}d ago"
    }
}
