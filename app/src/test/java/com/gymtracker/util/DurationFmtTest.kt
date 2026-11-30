package com.gymtracker.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFmtTest {

    @Test
    fun `zero and negatives show as zero`() {
        assertEquals("00:00.0", formatDuration(0))
        assertEquals("00:00.0", formatDuration(99))
        assertEquals("00:00.0", formatDuration(-500))
    }

    @Test
    fun `tenths of second`() {
        assertEquals("00:00.4", formatDuration(400))
        assertEquals("00:09.9", formatDuration(9900))
        assertEquals("00:10.0", formatDuration(10000))
    }

    @Test
    fun `minutes with leading zero`() {
        assertEquals("01:23.4", formatDuration(83400))
        assertEquals("00:59.9", formatDuration(59900))
        assertEquals("01:00.0", formatDuration(60000))
    }

    @Test
    fun `minutes beyond two digits`() {
        assertEquals("99:59.9", formatDuration(60000 * 99 + 59900))
        assertEquals("100:05.0", formatDuration(60000 * 100 + 5000))
    }

    @Test
    fun `full seconds floor tenths`() {
        assertEquals("00:01.7", formatDuration(1790))
        assertEquals("02:05.0", formatDuration(125049))
    }
}
