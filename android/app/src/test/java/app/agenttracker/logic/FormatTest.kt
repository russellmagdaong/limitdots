package app.agenttracker.logic

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {

    @Test
    fun formatCountdown() {
        assertEquals("41m", formatCountdown(41 * 60_000L))
        assertEquals("2h 14m", formatCountdown((2 * 60 + 14) * 60_000L))
        assertEquals("4h 02m", formatCountdown((4 * 60 + 2) * 60_000L))
        assertEquals("4d 3h", formatCountdown((4 * 24 + 3) * 3_600_000L))
        assertEquals("now", formatCountdown(30_000L))
        assertEquals("now", formatCountdown(-5_000L))
        assertEquals("1m", formatCountdown(60_000L))
    }

    @Test
    fun formatResetClock() {
        val manila = ZoneId.of("Asia/Manila")
        assertEquals("7:00 AM", formatResetClock(1_795_993_200_000L, NOW, manila))
        assertEquals("Sat 1:00 PM", formatResetClock(1_796_446_800_437L, NOW, manila))
    }

    @Test
    fun formatAge() {
        assertEquals("never", formatAge(null, NOW))
        assertEquals("just now", formatAge(NOW - 30_000, NOW))
        assertEquals("2m ago", formatAge(NOW - 2 * 60_000, NOW))
        assertEquals("3h ago", formatAge(NOW - 3 * HOUR, NOW))
        assertEquals("2d ago", formatAge(NOW - 50 * HOUR, NOW))
    }
}
