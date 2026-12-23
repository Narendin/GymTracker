package com.gymtracker.util

/** Русская плюрализация: (одна, две, много). */
fun plural(n: Int, one: String, few: String, many: String): String {
    val mod10 = n % 10
    val mod100 = n % 100
    return when {
        mod10 == 1 && mod100 != 11 -> one
        mod10 in 2..4 && !(mod100 in 12..14) -> few
        else -> many
    }
}

fun workoutsWord(n: Int): String = plural(n, "тренировка", "тренировки", "тренировок")

fun exercisesWord(n: Int): String = plural(n, "упражнение", "упражнения", "упражнений")

fun photosWord(n: Int): String = plural(n, "изображение", "изображения", "изображений")

/** «12 тренировок», «1 тренировка». */
fun workoutsLabel(n: Int): String = "$n ${workoutsWord(n)}"

/** «3 упражнения». */
fun exercisesLabel(n: Int): String = "$n ${exercisesWord(n)}"

/** Диалог завершения тренировки, запущенной по шаблону: число плановых со склонением. */
fun plannedFinishText(n: Int): String {
    val phrase = plural(n, "плановое упражнение", "плановых упражнения", "плановых упражнений")
    // Глагол и местоимение согласуются с формой числа: 1, 21, 31 — единственное; 2–4, 11–14 — множественное.
    val mod10 = n % 10
    val mod100 = n % 100
    return if (mod10 == 1 && mod100 != 11) {
        "$n $phrase не выполнено — оно будет удалено, в журнал попадёт только записанное."
    } else {
        "$n $phrase не выполнены — они будут удалены, в журнал попадёт только записанное."
    }
}

/** Число с группировкой разрядов через неразрывный пробел: 1 495. */
fun groupNumber(n: Int): String {
    val s = n.toString()
    return buildString {
        s.reversed().forEachIndexed { i, c ->
            if (i > 0 && i % 3 == 0) append(' ')
            append(c)
        }
    }.reversed()
}

/**
 * Формат подхода без записанного тренажёра (старый подход или упражнение без
 * веса тренажёра): «5 × 85 кг» (повторы, затем вес) или «12 повт.» для
 * собственного веса. У подходов с записанным тренажёром формат — в formatSetChip.
 */
fun formatSet(weightKg: Double, reps: Int, isBodyweight: Boolean, machineWeightKg: Double = 0.0): String {
    return if (isBodyweight && machineWeightKg <= 0.0) {
        "$reps повт."
    } else {
        "$reps × ${formatWeight(weightKg)} кг"
    }
}

/** Подпись поля веса: «Вес» без веса тренажёра, «Вес 45 кг +» при его наличии. */
fun weightLabel(machineWeightKg: Double): String =
    if (machineWeightKg > 0.0) "Вес ${formatWeight(machineWeightKg)} кг +" else "Вес"

/**
 * Чип подхода. [setMachineKg] — вес тренажёра, записанный в подход: у подходов
 * с тренажёром [weightKg] хранит вес упражнения отдельно, чип показывает
 * «N × M+B кг» (или «N × M кг», если вес упражнения не задан). У старых подходов
 * тренажёра нет ([setMachineKg] = 0), в [weightKg] записана полная сумма, и чип
 * показывает её в прежнем формате.
 */
fun formatSetChip(
    weightKg: Double,
    reps: Int,
    isBodyweight: Boolean,
    exerciseMachineKg: Double,
    setMachineKg: Double,
): String = if (setMachineKg > 0.0) {
    if (weightKg > 0.0) {
        "$reps × ${formatWeight(setMachineKg)}+${formatWeight(weightKg)} кг"
    } else {
        "$reps × ${formatWeight(setMachineKg)} кг"
    }
} else {
    formatSet(weightKg, reps, isBodyweight, exerciseMachineKg)
}

/** Добавочный вес подхода: хранимая сумма минус вес тренажёра (подстановка и диалог правки). */
fun additionalWeight(storedKg: Double, machineKg: Double): Double =
    Math.round((storedKg - machineKg) * 10) / 10.0

/** Добавочный вес для поля ввода: у подхода с записанным тренажёром это его вес
 *  упражнения, у старого подхода — хранимая сумма минус вес тренажёра упражнения. */
fun additionalWeight(storedKg: Double, storedMachineKg: Double, exerciseMachineKg: Double): Double =
    if (storedMachineKg > 0.0) storedKg else additionalWeight(storedKg, exerciseMachineKg)

/** Вес: целые без знака, дробные — с одним знаком («40», «22.5»). */
fun formatWeight(kg: Double): String {
    val rounded = Math.round(kg * 10) / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        rounded.toString().replace('.', ',')
    }
}
