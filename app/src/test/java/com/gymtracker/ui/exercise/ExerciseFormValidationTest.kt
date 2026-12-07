package com.gymtracker.ui.exercise

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Валидация обязательных полей формы упражнения: название и основная мышца. */
class ExerciseFormValidationTest {

    @Test
    fun `сохранение без названия отклоняется`() {
        assertEquals("Введите название", formValidationError("", listOf(1L)))
        assertEquals("Введите название", formValidationError("   ", listOf(1L)))
    }

    @Test
    fun `сохранение без основной мышцы отклоняется`() {
        assertEquals(
            "Выберите хотя бы одну основную мышцу",
            formValidationError("Тяга", emptyList()),
        )
    }

    @Test
    fun `название и основная мышца — форма валидна`() {
        assertNull(formValidationError("Тяга", listOf(1L, 2L)))
    }

    @Test
    fun `название с пробелами по краям не отклоняется`() {
        assertNull(formValidationError("  Тяга  ", listOf(1L)))
    }
}