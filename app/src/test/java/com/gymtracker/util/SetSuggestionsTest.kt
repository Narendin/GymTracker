package com.gymtracker.util

import org.junit.Assert.assertEquals
import org.junit.Test

class SetSuggestionsTest {

    @Test
    fun `unique values ascending with one ahead`() {
        // Пример из задачи: подходы 12×35, 12×35, 10×40, 12×35.
        assertEquals(listOf(35.0, 40.0, 45.0), buildSuggestions(listOf(35.0, 35.0, 40.0, 35.0)))
        assertEquals(listOf(10.0, 12.0, 14.0), buildSuggestions(listOf(12.0, 12.0, 10.0, 12.0)))
    }

    @Test
    fun `no more than three unique values plus ahead`() {
        // Пять уникальных: берутся три наибольших, «на опережение» от максимума.
        assertEquals(
            listOf(10.0, 12.0, 20.0, 28.0),
            buildSuggestions(listOf(5.0, 8.0, 10.0, 12.0, 20.0)),
        )
    }

    @Test
    fun `two unique values get ahead value`() {
        assertEquals(listOf(35.0, 40.0, 45.0), buildSuggestions(listOf(40.0, 35.0)))
    }

    @Test
    fun `single unique value has no ahead`() {
        // Дельту вычислить нельзя: «на опережение» не показывается.
        assertEquals(listOf(12.0), buildSuggestions(listOf(12.0, 12.0)))
    }

    @Test
    fun `empty history has no suggestions`() {
        assertEquals(emptyList<Double>(), buildSuggestions(emptyList()))
    }

    @Test
    fun `fractional weights`() {
        assertEquals(
            listOf(37.5, 40.0, 42.5, 45.0),
            buildSuggestions(listOf(42.5, 37.5, 40.0)),
        )
    }
}