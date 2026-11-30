package com.gymtracker.util

/**
 * Длительность в формате «mm:ss.f»: минуты и секунды с ведущими нулями и
 * десятая доля секунды — «01:23.4». Минуты не ограничивают два знака:
 * «100:05.0». Отрицательное значение показывается как нулевое.
 */
fun formatDuration(millis: Long): String {
    val totalTenths = (millis / 100).coerceAtLeast(0)
    val tenth = totalTenths % 10
    val totalSeconds = totalTenths / 10
    return "%02d:%02d.%d".format(totalSeconds / 60, totalSeconds % 60, tenth)
}
