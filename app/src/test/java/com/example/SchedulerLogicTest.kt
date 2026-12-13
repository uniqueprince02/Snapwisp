package com.example

import com.example.domain.scheduler.DateGroupKey
import com.example.domain.scheduler.DurationFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class SchedulerLogicTest {

    @Test
    fun `formats durations across minutes hours and days`() {
        assertEquals("10 min", DurationFormatter.formatDurationMinutes(10L))
        assertEquals("45 min", DurationFormatter.formatDurationMinutes(45L))
        assertEquals("1 hr", DurationFormatter.formatDurationMinutes(60L))
        assertEquals("3 hr", DurationFormatter.formatDurationMinutes(180L))
        assertEquals("1 day", DurationFormatter.formatDurationMinutes(1440L))
        assertEquals("3 days", DurationFormatter.formatDurationMinutes(4320L))
    }

    @Test
    fun `formats live countdown accurately`() {
        val now = 1_000_000L
        assertEquals("Due", DurationFormatter.formatCountdown(now - 1_000L, now))
        assertEquals("45s", DurationFormatter.formatCountdown(now + 45_000L, now))
        assertEquals("10m 5s", DurationFormatter.formatCountdown(now + 605_000L, now))
        assertEquals("2h 30m", DurationFormatter.formatCountdown(now + 9_000_000L, now))
        assertEquals("3d 0h", DurationFormatter.formatCountdown(now + 3L * 86_400_000L, now))
    }

    @Test
    fun `formats megabytes cleanly`() {
        assertEquals("0.0", DurationFormatter.formatMegabytes(0L))
        assertEquals("1.0", DurationFormatter.formatMegabytes(1024L * 1024L))
        assertEquals("2.5", DurationFormatter.formatMegabytes((2.5 * 1024.0 * 1024.0).toLong()))
    }

    @Test
    fun `groups timestamps into Today Yesterday and Older`() {
        val todayNoon = DurationFormatter.startOfDayMs(1_765_600_000_000L) + 12 * 3_600_000L
        val yesterdayMorning = todayNoon - 24 * 3_600_000L
        val threeDaysAgo = todayNoon - 3L * 24 * 3_600_000L

        assertEquals(
            DateGroupKey.TODAY,
            DurationFormatter.groupHeaderForTimestamp(todayNoon - 3_600_000L, todayNoon).key
        )
        assertEquals(
            DateGroupKey.YESTERDAY,
            DurationFormatter.groupHeaderForTimestamp(yesterdayMorning, todayNoon).key
        )
        assertEquals(
            DateGroupKey.OLDER,
            DurationFormatter.groupHeaderForTimestamp(threeDaysAgo, todayNoon).key
        )
    }

    @Test
    fun `builds deterministic unique work name per mediaStoreId`() {
        assertEquals(
            "delete_screenshot_12345",
            com.example.domain.scheduler.DeletionScheduler.uniqueWorkName(12345L)
        )
    }
}
