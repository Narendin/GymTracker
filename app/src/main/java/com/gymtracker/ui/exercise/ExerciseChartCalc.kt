package com.gymtracker.ui.exercise

import com.gymtracker.data.ExerciseChartSet

/**
 * Метрика графика карточки упражнения: какой показатель тренировка показывает.
 * У упражнения без веса (нет дополнительного веса и нет веса тренажёра)
 * доступны только метрики повторений.
 */
enum class ChartMetric(val label: String) {
    MAX_WEIGHT("Макс. вес"),
    TOTAL_WEIGHT("Общий вес"),
    ONE_RM("1ПМ"),
    AVG_WEIGHT("Средний вес"),
    MAX_REPS("Макс. повторы"),
    TOTAL_REPS("Кол-во повторов"),
}

/** Метрики графика за одну завершённую тренировку. */
data class ExerciseChartPoint(
    val dateMillis: Long,
    /** Максимальный рабочий вес подхода (полный: тренажёр + добавочный). */
    val maxWeight: Double,
    val maxReps: Int,
    /** Общий вес тренировки: сумма вес × повторы по подходам. */
    val totalWeight: Double,
    /** Оценка 1ПМ по формуле Эпли: максимум по всем подходам. */
    val oneRm: Double,
    /** Средний вес подхода за тренировку. */
    val avgWeight: Double,
    /** Сумма повторений за тренировку. */
    val totalReps: Int,
)

/** Оценка 1ПМ по формуле Эпли: вес × (1 + повторы / 30). */
fun epleOneRepMax(weightKg: Double, reps: Int): Double = weightKg * (1.0 + reps / 30.0)

/**
 * Метрики графика по подходам упражнения: подходы группируются по тренировкам,
 * точки идут по дате тренировки. Весовой метрике подхода — полный вес: вес
 * упражнения плюс записанный вес тренажёра (у старых подходов тренажёра нет,
 * и вес подхода уже полная сумма) — та же шкала, что и в тоннаже журнала.
 */
fun buildChartPoints(sets: List<ExerciseChartSet>): List<ExerciseChartPoint> =
    sets.groupBy { it.sessionId }
        .entries
        .sortedBy { (_, rows) -> rows.minOf { it.startMillis } }
        .map { (_, rows) ->
            val fullWeights = rows.map { it.weightKg + it.machineWeightKg }
            ExerciseChartPoint(
                dateMillis = rows.minOf { it.startMillis },
                maxWeight = fullWeights.max(),
                maxReps = rows.maxOf { it.reps },
                totalWeight = rows.sumOf { (it.weightKg + it.machineWeightKg) * it.reps },
                oneRm = rows.maxOf { epleOneRepMax(it.weightKg + it.machineWeightKg, it.reps) },
                avgWeight = fullWeights.average(),
                totalReps = rows.sumOf { it.reps },
            )
        }

/** Значение выбранной метрики для точки графика. */
fun chartValue(point: ExerciseChartPoint, metric: ChartMetric): Double = when (metric) {
    ChartMetric.MAX_WEIGHT -> point.maxWeight
    ChartMetric.TOTAL_WEIGHT -> point.totalWeight
    ChartMetric.ONE_RM -> point.oneRm
    ChartMetric.AVG_WEIGHT -> point.avgWeight
    ChartMetric.MAX_REPS -> point.maxReps.toDouble()
    ChartMetric.TOTAL_REPS -> point.totalReps.toDouble()
}

/**
 * Метрики, доступные упражнению: с весом — весовые метрики;
 * у упражнения без веса — только повторения (1ПМ и средний вес не считаются).
 */
fun chartMetricsFor(hasWeight: Boolean): List<ChartMetric> =
    if (hasWeight) {
        listOf(ChartMetric.MAX_WEIGHT, ChartMetric.TOTAL_WEIGHT, ChartMetric.ONE_RM, ChartMetric.AVG_WEIGHT)
    } else {
        listOf(ChartMetric.MAX_REPS, ChartMetric.TOTAL_REPS)
}

/** Метрика показывается в килограммах (весовая), иначе — в повторах. */
fun ChartMetric.isWeightMetric(): Boolean =
    this == ChartMetric.MAX_WEIGHT || this == ChartMetric.TOTAL_WEIGHT ||
        this == ChartMetric.ONE_RM || this == ChartMetric.AVG_WEIGHT