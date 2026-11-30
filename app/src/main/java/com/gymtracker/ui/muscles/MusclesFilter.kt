package com.gymtracker.ui.muscles

import com.gymtracker.data.AreaExerciseRow

/** Выбор фильтра мышц: «Все» (вся область) или конкретная мышца. */
sealed interface MuscleSelection {
    /** Все упражнения области по основной и вторичной мышце; чип «Все». */
    data object All : MuscleSelection

    data class Muscle(val id: Long) : MuscleSelection
}

/**
 * Строки связей мышцы области с упражнением (основная и вторичная роли) —
 * одна строка на связь. Функция отбирает строки по выбранному фильтру и по
 * признаку скрытости, убирает дубли упражнения (основная + вторичная мышца
 * дают несколько строк одного упражнения) и сортирует по алфавиту без учёта
 * регистра. В режиме «Все» — список всей области, при выборе мышцы —
 * упражнения этой мышцы, включая вторичные.
 */
fun filteredAreaRows(
    rows: List<AreaExerciseRow>,
    selection: MuscleSelection?,
    hidden: Boolean,
): List<AreaExerciseRow> {
    if (selection == null) return emptyList()
    val matched = rows.filter { it.isHidden == hidden }
    val bySelection =
        if (selection is MuscleSelection.Muscle) {
            matched.filter { it.muscleId == selection.id }
        } else {
            matched
        }
    // Сортировка стабильна, distinctBy оставляет первое вхождение упражнения.
    return bySelection.sortedBy { it.name.lowercase() }.distinctBy { it.exerciseId }
}
