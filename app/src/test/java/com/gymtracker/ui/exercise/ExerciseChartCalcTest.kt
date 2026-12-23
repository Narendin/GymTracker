package com.gymtracker.ui.exercise

import com.gymtracker.data.ExerciseChartSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Расчёты метрик графика карточки упражнения: Эпли, общий вес, средний вес, повторения. */
class ExerciseChartCalcTest {

    /** Две тренировки: 01.01 — подходы 10×20 и 8×25; 08.01 — один подход 5×30. */
    private val sets = listOf(
        ExerciseChartSet(sessionId = 1, startMillis = 1_000, weightKg = 20.0, reps = 10),
        ExerciseChartSet(sessionId = 1, startMillis = 1_000, weightKg = 25.0, reps = 8),
        ExerciseChartSet(sessionId = 2, startMillis = 2_000, weightKg = 30.0, reps = 5),
    )

    @Test
    fun `формула Эпли считает 1ПМ из веса и повторов`() {
        // 100 кг × 10 повторов: 100 × (1 + 10/30) = 133.33...
        assertEquals(100.0 * (1.0 + 10.0 / 30.0), epleOneRepMax(100.0, 10), 0.0001)
        // 60 кг × 1 повтор: 60 × (1 + 1/30) = 62.
        assertEquals(62.0, epleOneRepMax(60.0, 1), 0.0001)
    }

    @Test
    fun `точки группируются по тренировкам и идут по дате`() {
        val points = buildChartPoints(sets.reversed())
        assertEquals(2, points.size)
        assertEquals(1_000L, points[0].dateMillis)
        assertEquals(2_000L, points[1].dateMillis)
    }

    @Test
    fun `максимумы, сумма и средний вес считаются по подходам тренировки`() {
        val point = buildChartPoints(sets)[0]
        assertEquals(25.0, point.maxWeight, 0.0001)
        assertEquals(10, point.maxReps)
        // Общий вес: 20×10 + 25×8 = 400 кг.
        assertEquals(400.0, point.totalWeight, 0.0001)
        // Средний вес подхода: (20 + 25) / 2 = 22.5 кг.
        assertEquals(22.5, point.avgWeight, 0.0001)
        // Сумма повторений: 10 + 8 = 18.
        assertEquals(18, point.totalReps)
        // 1ПМ — максимум по подходам: max(20×(1+10/30), 25×(1+8/30)) = 31.66...
        assertEquals(25.0 * (1.0 + 8.0 / 30.0), point.oneRm, 0.0001)
    }

    @Test
    fun `одиночный подход — все метрики сходятся к нему`() {
        val point = buildChartPoints(sets)[1]
        assertEquals(30.0, point.maxWeight, 0.0001)
        assertEquals(150.0, point.totalWeight, 0.0001)
        assertEquals(30.0, point.avgWeight, 0.0001)
        assertEquals(5, point.totalReps)
        assertEquals(30.0 * (1.0 + 5.0 / 30.0), point.oneRm, 0.0001)
    }

    @Test
    fun `метрики учитывают записанный вес тренажёра`() {
        // Подходы с тренажёром: полный вес — тренажёр плюс вес упражнения.
        val machineSets = listOf(
            ExerciseChartSet(sessionId = 1, startMillis = 1_000, weightKg = 10.0, reps = 10, machineWeightKg = 45.0),
            ExerciseChartSet(sessionId = 1, startMillis = 1_000, weightKg = 0.0, reps = 8, machineWeightKg = 30.0),
        )
        val point = buildChartPoints(machineSets)[0]
        // Полный вес: 45+10 = 55 и 30+0 = 30; максимум — 55.
        assertEquals(55.0, point.maxWeight, 0.0001)
        // Общий вес: 55×10 + 30×8 = 790 кг.
        assertEquals(790.0, point.totalWeight, 0.0001)
        // Средний вес: (55 + 30) / 2 = 42.5 кг.
        assertEquals(42.5, point.avgWeight, 0.0001)
        // 1ПМ — максимум по подходам: 55 × (1 + 10/30).
        assertEquals(55.0 * (1.0 + 10.0 / 30.0), point.oneRm, 0.0001)
    }

    @Test
    fun `chartValue отдаёт значение выбранной метрики`() {
        val point = buildChartPoints(sets)[0]
        assertEquals(25.0, chartValue(point, ChartMetric.MAX_WEIGHT), 0.0001)
        assertEquals(400.0, chartValue(point, ChartMetric.TOTAL_WEIGHT), 0.0001)
        assertEquals(31.6666, chartValue(point, ChartMetric.ONE_RM), 0.001)
        assertEquals(22.5, chartValue(point, ChartMetric.AVG_WEIGHT), 0.0001)
        assertEquals(10.0, chartValue(point, ChartMetric.MAX_REPS), 0.0001)
        assertEquals(18.0, chartValue(point, ChartMetric.TOTAL_REPS), 0.0001)
    }

    @Test
    fun `упражнение с весом получает четыре весовые метрики`() {
        assertEquals(
            listOf(ChartMetric.MAX_WEIGHT, ChartMetric.TOTAL_WEIGHT, ChartMetric.ONE_RM, ChartMetric.AVG_WEIGHT),
            chartMetricsFor(hasWeight = true),
        )
    }

    @Test
    fun `упражнение без веса получает только метрики повторений`() {
        // 1ПМ и средний вес для такого упражнения не считаются.
        assertEquals(
            listOf(ChartMetric.MAX_REPS, ChartMetric.TOTAL_REPS),
            chartMetricsFor(hasWeight = false),
        )
    }

    @Test
    fun `весовые метрики отличаются от метрик повторений`() {
        assertTrue(ChartMetric.MAX_WEIGHT.isWeightMetric())
        assertTrue(ChartMetric.TOTAL_WEIGHT.isWeightMetric())
        assertTrue(ChartMetric.ONE_RM.isWeightMetric())
        assertTrue(ChartMetric.AVG_WEIGHT.isWeightMetric())
        assertTrue(!ChartMetric.MAX_REPS.isWeightMetric())
        assertTrue(!ChartMetric.TOTAL_REPS.isWeightMetric())
    }

    @Test
    fun `пустой список подходов даёт пустой график`() {
        assertEquals(0, buildChartPoints(emptyList()).size)
    }
}