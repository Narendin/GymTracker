package com.gymtracker

import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.components.TAG_PRESS_INDICATION
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_REPS
import com.gymtracker.ui.workout.TAG_REST_TIMER
import com.gymtracker.ui.workout.TAG_START
import com.gymtracker.ui.workout.TAG_WEIGHT
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Индикация нажатия основных кнопок: тап засчитывается (действие выполняется),
 * а на кнопке появляется оверлей индикации (узел TAG_PRESS_INDICATION, пока
 * кнопка нажата). Кнопки нажимаются удержанием пальца (down), проверка оверлея
 * идёт в момент нажатия, затем отпускание (up) засчитывает тап.
 *
 * Файл самодостаточен: база очищается перед классом, методы идут по нарастанию
 * имён и состояние накапливается внутри файла.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class PressIndicationTest : FlowTestBase() {

    /**
     * Нажать кнопку удержанием пальца: дождаться оверлея индикации (он есть,
     * пока кнопка нажата), затем отпустить — тап засчитывается.
     */
    private fun pressWithIndication(tag: String) {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
        val node = compose.onAllNodesWithTag(tag).get(0)
        try {
            node.performScrollTo()
        } catch (_: Throwable) {
            // Прокрутка не нужна: элемент вне прокручиваемого контейнера.
        }
        node.performTouchInput { down(center) }
        // Оверлей индикации читается в неразбитом дереве: узел лежит внутри
        // кликабельной кнопки и в слитом дереве сливается с ней.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_PRESS_INDICATION, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        node.performTouchInput { up() }
    }

    /** a1. Кнопка «Начать тренировку»: оверлей индикации при нажатии, тап засчитан. */
    @Test
    fun a1_startButtonPressShowsIndicationAndRegisters() {
        pressWithIndication(TAG_START)
        // Тап засчитан: сессия начата, секундомер отдыха на экране.
        compose.waitUntil(30_000) { compose.onNodeWithTag(TAG_REST_TIMER).isDisplayed() }
    }

    /** b2. Кнопка «Добавить подход»: оверлей индикации при нажатии, подход добавлен. */
    @Test
    fun b2_addSetPressShowsIndicationAndRegisters() {
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_WEIGHT, "40")
        pressWithIndication(TAG_ADD_SET)
        // Тап засчитан: подход добавлен, чип виден.
        displayed("10 × 40 кг")
    }

    /** c3. Кнопка «Завершить упражнение»: оверлей индикации, блок завершён. */
    @Test
    fun c3_finishExercisePressShowsIndicationAndRegisters() {
        pressWithIndication(TAG_FINISH_EXERCISE)
        // Тап засчитан: блок свёрнут в строку, поля ввода скрыты.
        fieldGone(TAG_REPS)
    }

    /** d4. Кнопка «Завершить тренировка» в A3a: оверлей индикации, диалог открыт. */
    @Test
    fun d4_finishWorkoutPressShowsIndicationAndOpensConfirm() {
        pressWithIndication(TAG_FINISH_WORKOUT)
        // Тап засчитан: диалог подтверждения завершения открыт.
        displayed("Завершить тренировку?")
    }
}