package com.gymtracker.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Контраст цвета индикации нажатия к фону кнопок: вспышка и оверлей должны
 * различаться на кнопке (критерий — соотношение контраста ≥ 4.5:1, WCAG AA).
 * Двухрежимная индикация: тёмные кнопки дают светлую вспышку, акцентные —
 * затемняются; проверены обе темы и цвет текста во время вспышки.
 */
class IndicationContrastTest {

    /** Относительная яркость цвета по WCAG 2.1. */
    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val s = value.toDouble()
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    /** Соотношение контраста по WCAG 2.1. */
    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun `тёмная тема — светлая вспышка на тёмных кнопках`() {
        // Контурные кнопки стоят на тёмном фоне экрана и панели.
        assertTrue(contrast(GymIndication, GymPanel) >= 4.5)
        assertTrue(contrast(GymIndication, GymBg) >= 4.5)
    }

    @Test
    fun `тёмная тема — затемнение акцентной кнопки`() {
        // Акцентная кнопка темнеет: вспышка в цвете текста различима на акценте.
        assertTrue(contrast(GymOnAccent, GymAccent) >= 4.5)
    }

    @Test
    fun `светлая тема — индикация затемняет кнопки`() {
        // На светлом фоне светлая вспышка не читается: индикация затемняет.
        assertTrue(contrast(GymOnAccent, LightPanel) >= 4.5)
        assertTrue(contrast(GymOnAccent, LightBg) >= 4.5)
    }

    @Test
    fun `светлая тема — затемнение акцентной кнопки`() {
        assertTrue(contrast(GymOnAccent, GymAccentDark) >= 4.5)
    }

    @Test
    fun `текст вспышки читаем на цвете индикации`() {
        // Во время вспышки текст кнопки переключается на контрастный.
        assertTrue(contrast(DarkPalette.indicationText, DarkPalette.indication) >= 4.5)
        assertTrue(contrast(LightPalette.indicationText, LightPalette.indication) >= 4.5)
    }

    @Test
    fun `текст акцентной кнопки читаем на вспышке`() {
        // Вспышка акцентной кнопки — тёмная; текст переключается на акцент.
        assertTrue(contrast(GymAccent, GymOnAccent) >= 4.5)
        assertTrue(contrast(GymAccentDark, GymOnAccent) >= 4.5)
    }
}