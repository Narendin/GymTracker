package com.gymtracker.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Юнит-тест общих опций клавиатуры текстового поля: тип «Text» и режим
 * заглавного символа предложения. Числовые поля («Повторы», «Вес») этот
 * построитель не собирает — их опции остаются цифровыми.
 */
class KeyboardOptionsTest {

    @Test
    fun `text field options use text keyboard with sentence capitalization`() {
        val options = textKeyboardOptions()
        assertEquals(KeyboardType.Text, options.keyboardType)
        assertEquals(KeyboardCapitalization.Sentences, options.capitalization)
    }

    @Test
    fun `text builder never turns keyboard numeric`() {
        val options = textKeyboardOptions()
        assertEquals(false, options.keyboardType == KeyboardType.Decimal)
        assertEquals(false, options.keyboardType == KeyboardType.Number)
        // Числовые поля строят опции сами: цифровые опции не меняются построителем.
        val numeric = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        assertEquals(KeyboardType.Decimal, numeric.keyboardType)
    }
}
