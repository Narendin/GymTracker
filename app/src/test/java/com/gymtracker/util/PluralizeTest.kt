package com.gymtracker.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class PluralizeTest {

    @Test
    fun `training plurals`() {
        assertEquals("тренировка", plural(1, "тренировка", "тренировки", "тренировок"))
        assertEquals("тренировки", plural(2, "тренировка", "тренировки", "тренировок"))
        assertEquals("тренировок", plural(5, "тренировка", "тренировки", "тренировок"))
        assertEquals("тренировок", plural(11, "тренировка", "тренировки", "тренировок"))
        assertEquals("тренировка", plural(21, "тренировка", "тренировки", "тренировок"))
        assertEquals("тренировки", plural(22, "тренировка", "тренировки", "тренировок"))
        assertEquals("тренировок", plural(25, "тренировка", "тренировки", "тренировок"))
    }

    @Test
    fun `labels`() {
        assertEquals("12 тренировок", workoutsLabel(12))
        assertEquals("1 тренировка", workoutsLabel(1))
        assertEquals("3 упражнения", exercisesLabel(3))
        assertEquals("6 упражнений", exercisesLabel(6))
        assertEquals("1 упражнение", exercisesLabel(1))
    }

    @Test
    fun `planned finish text`() {
        assertEquals(
            "1 плановое упражнение не выполнено — оно будет удалено, в журнал попадёт только записанное.",
            plannedFinishText(1),
        )
        assertEquals(
            "2 плановых упражнения не выполнены — они будут удалены, в журнал попадёт только записанное.",
            plannedFinishText(2),
        )
        assertEquals(
            "5 плановых упражнений не выполнены — они будут удалены, в журнал попадёт только записанное.",
            plannedFinishText(5),
        )
        assertEquals(
            "11 плановых упражнений не выполнены — они будут удалены, в журнал попадёт только записанное.",
            plannedFinishText(11),
        )
        assertEquals(
            "21 плановое упражнение не выполнено — оно будет удалено, в журнал попадёт только записанное.",
            plannedFinishText(21),
        )
    }

    @Test
    fun `grouped numbers`() {
        assertEquals("1 495", groupNumber(1495))
        assertEquals("23", groupNumber(23))
        assertEquals("10 000", groupNumber(10000))
        assertEquals("1 060", groupNumber(1060))
    }

    @Test
    fun `weight formatting`() {
        assertEquals("40", formatWeight(40.0))
        assertEquals("22,5", formatWeight(22.5))
        assertEquals("2,8", formatWeight(2.75))
        assertEquals("0", formatWeight(0.0))
    }

    @Test
    fun `weight field label`() {
        assertEquals("Вес", weightLabel(0.0))
        assertEquals("Вес 45 кг +", weightLabel(45.0))
        assertEquals("Вес 22,5 кг +", weightLabel(22.5))
    }

    @Test
    fun `additional weight from stored sum`() {
        assertEquals(10.0, additionalWeight(55.0, 45.0), 0.0)
        // Без веса тренажёра хранимая сумма и есть добавочный вес.
        assertEquals(10.0, additionalWeight(10.0, 0.0), 0.0)
        assertEquals(22.5, additionalWeight(67.5, 45.0), 0.0)
    }

    @Test
    fun `additional weight with stored set machine`() {
        // Подход с записанным тренажёром: вес упражнения и есть добавочный.
        assertEquals(10.0, additionalWeight(10.0, 45.0, 60.0), 0.0)
        // Старый подход: хранимая сумма минус вес тренажёра упражнения.
        assertEquals(10.0, additionalWeight(55.0, 0.0, 45.0), 0.0)
    }

    @Test
    fun `set chip with machine weight`() {
        // Подход с записанным тренажёром: тренажёр и вес упражнения отдельно.
        assertEquals("10 × 45+10 кг", formatSetChip(10.0, 10, false, 45.0, 45.0))
        // Вес упражнения не задан (упражнение без доп. веса): чип — вес тренажёра.
        assertEquals("10 × 30 кг", formatSetChip(0.0, 10, true, 30.0, 30.0))
        // Дробные веса: формат как у formatWeight.
        assertEquals("10 × 45+2,5 кг", formatSetChip(2.5, 10, false, 45.0, 45.0))
        // Старый подход без записанного тренажёра: прежний формат хранимой суммы.
        assertEquals("10 × 55 кг", formatSetChip(55.0, 10, false, 45.0, 0.0))
        // Старый подход без веса: прежний формат собственного веса.
        assertEquals("10 повт.", formatSetChip(0.0, 10, true, 0.0, 0.0))
    }

    @Test
    fun `set format with machine weight`() {
        // Обычное упражнение: прежний формат.
        assertEquals("10 × 55 кг", formatSet(55.0, 10, false, 45.0))
        // Без дополнительного веса, но с тренажёром: вес подхода — вес тренажёра.
        assertEquals("10 × 45 кг", formatSet(45.0, 10, true, 45.0))
        // Без тренажёра: прежний формат собственного веса.
        assertEquals("10 повт.", formatSet(0.0, 10, true))
        assertEquals("10 повт.", formatSet(0.0, 10, true, 0.0))
    }

    @Test
    fun `russian dates`() {
        val utc = ZoneId.of("UTC")
        val millis = Instant.parse("2026-11-19T12:00:00Z").toEpochMilli()
        assertEquals("19 ноября 2026", formatDateFull(millis, utc))
        assertEquals("19 ноября", formatDateShort(millis, utc))
        val jan = Instant.parse("2026-01-05T09:00:00Z").toEpochMilli()
        assertEquals("5 января 2026", formatDateFull(jan, utc))
    }
}
