package com.gymtracker

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.exercise.TAG_ADD_PRIMARY
import com.gymtracker.ui.exercise.TAG_BODYWEIGHT_TOGGLE
import com.gymtracker.ui.exercise.TAG_CARD_HISTORY_ROW
import com.gymtracker.ui.exercise.TAG_CHART_AVG_WEIGHT
import com.gymtracker.ui.exercise.TAG_CHART_GRAPH
import com.gymtracker.ui.exercise.TAG_CHART_MAX_REPS
import com.gymtracker.ui.exercise.TAG_CHART_MAX_WEIGHT
import com.gymtracker.ui.exercise.TAG_CHART_ONE_RM
import com.gymtracker.ui.exercise.TAG_CHART_TOTAL_REPS
import com.gymtracker.ui.exercise.TAG_CHART_TOTAL_WEIGHT
import com.gymtracker.ui.exercise.TAG_FORM_NAME
import com.gymtracker.ui.exercise.TAG_SAVE
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_FINISH_CONFIRM
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_REPS
import com.gymtracker.ui.workout.TAG_WEIGHT
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Графики карточки упражнения: переключатель метрик (Макс. вес / Общий вес /
 * 1ПМ / Средний вес), у упражнения без веса — две кнопки повторений; состояние
 * без записанных тренировок.
 *
 * Файл самодостаточен: база очищается перед классом, упражнения и тренировки
 * создаются внутри файла, методы идут по нарастанию имён.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class ExerciseChartsTest : FlowTestBase() {

    /** Подпись графика показывает выбранную метрику (описание узла графика). */
    private fun chartHasMetric(label: String) {
        compose.waitUntil(30_000) {
            compose.onNodeWithTag(TAG_CHART_GRAPH)
                .fetchSemanticsNode()
                .config[SemanticsProperties.StateDescription]
                ?.contains(label) == true
        }
    }

    /** a1. Упражнение с весом: переключатель из четырёх кнопок меняет метрику графика. */
    @Test
    fun a1_weightExerciseChartToggle() {
        tapTab("Мышцы")
        openArea("Спина")
        tapTag(com.gymtracker.ui.muscles.TAG_ADD_EXERCISE)
        typeInto(TAG_FORM_NAME, "Тестовый жим")
        tapTag(TAG_ADD_PRIMARY)
        tapText("Большая круглая")
        tapTag(TAG_SAVE)
        displayed("Тестовый жим")

        // Тренировка: два подхода 10×20 и 8×25.
        tapTab("Тренировка")
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Тестовый жим")
        typeInto(TAG_REPS, "10")
        typeInto(TAG_WEIGHT, "20")
        tapTag(TAG_ADD_SET)
        typeInto(TAG_REPS, "8")
        typeInto(TAG_WEIGHT, "25")
        tapTag(TAG_ADD_SET)
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        // Карточка: график показывает «Макс. вес» — первая метрика при открытии.
        tapTab("Мышцы")
        openArea("Спина")
        tapText("Тестовый жим")
        displayed("← Мышцы")
        chartHasMetric("Макс. вес")

        // Четыре кнопки переключателя видны; активна «Макс. вес».
        compose.onNodeWithTag(TAG_CHART_MAX_WEIGHT).assertIsDisplayed().assert(isSelected())
        compose.onNodeWithTag(TAG_CHART_TOTAL_WEIGHT).assertIsDisplayed().assert(isNotSelected())
        compose.onNodeWithTag(TAG_CHART_ONE_RM).assertIsDisplayed().assert(isNotSelected())
        compose.onNodeWithTag(TAG_CHART_AVG_WEIGHT).assertIsDisplayed().assert(isNotSelected())

        // Тап по «Общий вес»: выбор переходит, график показывает другую метрику.
        tapTag(TAG_CHART_TOTAL_WEIGHT)
        compose.onNodeWithTag(TAG_CHART_TOTAL_WEIGHT).assert(isSelected())
        compose.onNodeWithTag(TAG_CHART_MAX_WEIGHT).assert(isNotSelected())
        chartHasMetric("Общий вес")

        // 1ПМ и средний вес переключаются так же.
        tapTag(TAG_CHART_ONE_RM)
        compose.onNodeWithTag(TAG_CHART_ONE_RM).assert(isSelected())
        chartHasMetric("1ПМ")
        tapTag(TAG_CHART_AVG_WEIGHT)
        compose.onNodeWithTag(TAG_CHART_AVG_WEIGHT).assert(isSelected())
        chartHasMetric("Средний вес")
    }

    /** b2. Упражнение без веса: две кнопки повторений в один ряд, 1ПМ и среднего веса нет. */
    @Test
    fun b2_bodyweightExerciseChartToggle() {
        tapTab("Мышцы")
        openArea("Спина")
        tapTag(com.gymtracker.ui.muscles.TAG_ADD_EXERCISE)
        typeInto(TAG_FORM_NAME, "Тестовые отжимания")
        tapTag(TAG_ADD_PRIMARY)
        tapText("Большая круглая")
        // Упражнение без дополнительного веса и без веса тренажёра.
        tapTag(TAG_BODYWEIGHT_TOGGLE)
        tapTag(TAG_SAVE)
        displayed("Тестовые отжимания")

        // Тренировка: подходы только с повторами — 10 и 8.
        tapTab("Тренировка")
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Тестовые отжимания")
        typeInto(TAG_REPS, "10")
        tapTag(TAG_ADD_SET)
        typeInto(TAG_REPS, "8")
        tapTag(TAG_ADD_SET)
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        // Карточка: кнопки «Макс. повторы» и «Кол-во повторов»; весовых метрик нет.
        tapTab("Мышцы")
        openArea("Спина")
        tapText("Тестовые отжимания")
        displayed("← Мышцы")
        chartHasMetric("Макс. повторы")
        compose.onNodeWithTag(TAG_CHART_MAX_REPS).assertIsDisplayed().assert(isSelected())
        compose.onNodeWithTag(TAG_CHART_TOTAL_REPS).assertIsDisplayed().assert(isNotSelected())
        compose.onNodeWithTag(TAG_CHART_ONE_RM).assertDoesNotExist()
        compose.onNodeWithTag(TAG_CHART_AVG_WEIGHT).assertDoesNotExist()
        compose.onNodeWithTag(TAG_CHART_MAX_WEIGHT).assertDoesNotExist()
        compose.onNodeWithTag(TAG_CHART_TOTAL_WEIGHT).assertDoesNotExist()

        // Тап по «Кол-во повторов» меняет метрику графика.
        tapTag(TAG_CHART_TOTAL_REPS)
        compose.onNodeWithTag(TAG_CHART_TOTAL_REPS).assert(isSelected())
        chartHasMetric("Кол-во повторов")
    }

    /** c3. Упражнение без тренировок: график показывает «Нет записанных тренировок». */
    @Test
    fun c3_emptyChartState() {
        tapTab("Мышцы")
        openArea("Спина")
        tapTag(com.gymtracker.ui.muscles.TAG_ADD_EXERCISE)
        typeInto(TAG_FORM_NAME, "Тестовый пустой")
        tapTag(TAG_ADD_PRIMARY)
        tapText("Большая круглая")
        tapTag(TAG_SAVE)
        displayed("Тестовый пустой")

        tapText("Тестовый пустой")
        displayed("← Мышцы")
        // Тренировок нет: строк истории нет (текст графика рисуется на canvas и
        // в дерево семантики не входит — пустое состояние проверяется по истории).
        countTag(TAG_CARD_HISTORY_ROW, 0)
        // Переключатель виден: активна первая метрика, кнопки кликабельны.
        chartHasMetric("Макс. вес")
        compose.onNodeWithTag(TAG_CHART_MAX_WEIGHT).assertIsDisplayed().assert(isSelected())
        tapTag(TAG_CHART_TOTAL_WEIGHT)
        compose.onNodeWithTag(TAG_CHART_TOTAL_WEIGHT).assert(isSelected())
        chartHasMetric("Общий вес")
    }
}