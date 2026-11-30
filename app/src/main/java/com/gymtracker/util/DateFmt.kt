package com.gymtracker.util

import java.time.Instant
import java.time.ZoneId

private val RU_MONTHS = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря",
)

/** «19 ноября 2026». */
fun formatDateFull(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val d = Instant.ofEpochMilli(millis).atZone(zone)
    return "${d.dayOfMonth} ${RU_MONTHS[d.monthValue - 1]} ${d.year}"
}

/** «19 ноября» — значение счётчика последней тренировки. */
fun formatDateShort(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val d = Instant.ofEpochMilli(millis).atZone(zone)
    return "${d.dayOfMonth} ${RU_MONTHS[d.monthValue - 1]}"
}

/** «14:30» — время на 24-часовых часах устройства, минуты и часы с нулём. */
fun formatTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val d = Instant.ofEpochMilli(millis).atZone(zone)
    return "${d.hour.toString().padStart(2, '0')}:${d.minute.toString().padStart(2, '0')}"
}

/** «19 ноября 2026 · 14:30» — дата с временем начала. */
fun formatDateWithTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    return "${formatDateFull(millis, zone)} · ${formatTime(millis, zone)}"
}

/**
 * «19 ноября 2026 · 14:30 - 15:12» — дата начала, время начала и время завершения.
 * Тренировка через полночь: дата не переносится, дата одна — дата начала,
 * время завершения показывается как есть.
 */
fun formatDateRange(startMillis: Long, endMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    return "${formatDateFull(startMillis, zone)} · ${formatTime(startMillis, zone)} - ${formatTime(endMillis, zone)}"
}
