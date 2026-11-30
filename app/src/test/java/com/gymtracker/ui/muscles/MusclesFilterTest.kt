package com.gymtracker.ui.muscles

import com.gymtracker.data.AreaExerciseRow
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Юнит-тесты фильтра C1: чистая функция отбора строк области.
 * Проверки: режим «Все», фильтр мышцы (вторичные входят), убирание дублей,
 * алфавит без учёта регистра, разделение видимых и скрытых, число скрытых.
 */
class MusclesFilterTest {

    private fun row(muscleId: Long, exerciseId: Long, name: String, hidden: Boolean = false) =
        AreaExerciseRow(muscleId, exerciseId, name, null, hidden)

    /** Строки области: Пуловер связан с мышцами 1 и 2, Подтягивания — 2 и 3. */
    private val rows = listOf(
        row(2L, 10L, "Подтягивания"),
        row(3L, 10L, "Подтягивания"),
        row(2L, 11L, "Тяга верхнего блока"),
        row(1L, 9L, "пуловер"),
        row(2L, 9L, "пуловер"),
        row(4L, 15L, "Становая тяга", hidden = true),
    )

    @Test
    fun `all mode shows whole area once, alphabetically`() {
        val result = filteredAreaRows(rows, MuscleSelection.All, hidden = false)
        // Пуловер идёт по основной и вторичной мышце — одна строка.
        // Порядок по алфавиту: Подтягивания, пуловер, Тяга верхнего блока.
        assertEquals(listOf(10L, 9L, 11L), result.map { it.exerciseId })
    }

    @Test
    fun `all mode orders alphabetically ignoring case`() {
        val rows = listOf(
            row(2L, 3L, "Жим"),
            row(2L, 2L, "гиперэкстензии"),
            row(2L, 1L, "Подтягивания"),
        )
        val result = filteredAreaRows(rows, MuscleSelection.All, hidden = false)
        // Порядок по алфавиту без учёта регистра: гиперэкстензии, Жим, Подтягивания.
        assertEquals(listOf("гиперэкстензии", "Жим", "Подтягивания"), result.map { it.name })
    }

    @Test
    fun `muscle filter keeps exercises where the muscle is secondary`() {
        // Мышца 3 — вторичная у Подтягиваний; видна только эта строка.
        val result = filteredAreaRows(rows, MuscleSelection.Muscle(3L), hidden = false)
        assertEquals(listOf(10L), result.map { it.exerciseId })
    }

    @Test
    fun `muscle filter keeps exercise linked only as secondary`() {
        // Пуловер: основная 1, вторичная 2. По мышце 2 он виден, порядок по алфавиту.
        val result = filteredAreaRows(rows, MuscleSelection.Muscle(2L), hidden = false)
        assertEquals(listOf(10L, 9L, 11L), result.map { it.exerciseId })
    }

    @Test
    fun `hidden split counts by filter`() {
        val visible = filteredAreaRows(rows, MuscleSelection.All, hidden = false)
        val hidden = filteredAreaRows(rows, MuscleSelection.All, hidden = true)
        assertEquals(listOf(15L), hidden.map { it.exerciseId })
        assertEquals(1, hidden.size)
        assertEquals(3, visible.size)
    }

    @Test
    fun `no selection means empty lists`() {
        assertEquals(emptyList<AreaExerciseRow>(), filteredAreaRows(rows, null, hidden = false))
        assertEquals(emptyList<AreaExerciseRow>(), filteredAreaRows(rows, null, hidden = true))
    }
}
