package com.gymtracker.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

/** Форматирование времени: «чч:мм», дата с временем, дата с началом и завершением. */
class DateFmtTest {

    private val utc = ZoneOffset.UTC

    private fun millis(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long =
        java.time.LocalDateTime.of(y, mo, d, h, mi).toInstant(utc).toEpochMilli()

    @Test
    fun `time 24 hour with zero`() {
        assertEquals("00:00", formatTime(millis(2026, 11, 19, 0, 0), utc))
        assertEquals("00:05", formatTime(millis(2026, 11, 19, 0, 5), utc))
        assertEquals("09:07", formatTime(millis(2026, 11, 19, 9, 7), utc))
        assertEquals("14:30", formatTime(millis(2026, 11, 19, 14, 30), utc))
        assertEquals("23:59", formatTime(millis(2026, 11, 19, 23, 59), utc))
    }

    @Test
    fun `date with start time`() {
        assertEquals("19 ноября 2026 · 14:30", formatDateWithTime(millis(2026, 11, 19, 14, 30), utc))
        assertEquals("5 января 2026 · 09:07", formatDateWithTime(millis(2026, 1, 5, 9, 7), utc))
    }

    @Test
    fun `date with start and finish`() {
        assertEquals(
            "19 ноября 2026 · 14:30 - 15:12",
            formatDateRange(millis(2026, 11, 19, 14, 30), millis(2026, 11, 19, 15, 12), utc),
        )
    }

    @Test
    fun `workout through midnight keeps start date`() {
        // Дата не переносится: одна дата — дата начала, время завершения как есть.
        assertEquals(
            "19 ноября 2026 · 23:30 - 01:12",
            formatDateRange(millis(2026, 11, 19, 23, 30), millis(2026, 11, 20, 1, 12), utc),
        )
    }
}
