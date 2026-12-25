package com.gymtracker

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.changes.TAG_ADD_GROUP
import com.gymtracker.ui.changes.TAG_CANCEL_GROUP
import com.gymtracker.ui.changes.TAG_GROUP_NAME
import com.gymtracker.ui.exercise.TAG_ADD_PRIMARY
import com.gymtracker.ui.exercise.TAG_FORM_NAME
import com.gymtracker.ui.exercise.TAG_PICKER_ROW
import com.gymtracker.ui.muscles.TAG_ADD_EXERCISE
import com.gymtracker.ui.muscles.TAG_MUSCLE_ROW
import com.gymtracker.ui.workout.TAG_WEIGHT
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE as TAG_WORKOUT_ADD
import org.junit.Assert.assertNull
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Сокрытие клавиатуры снимает фокус с поля ввода: после сворачивания поле не
 * держит фокус, и при возврате окна к нему (закрытие листа выбора мышцы, смена
 * экрана) клавиатура не открывается снова. Сценарии покрывают форму упражнения
 * (лист выбора мышцы), диалог изменений и поле веса тренировки.
 *
 * Файл самодостаточен: база очищается перед классом, методы идут по
 * нарастанию имён.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class KeyboardFocusTest : FlowTestBase() {

    /** Поле в фокусе: значение свойства Focused в семантике узла. */
    private fun fieldFocused(tag: String): Boolean {
        val node = try {
            compose.onNodeWithTag(tag).fetchSemanticsNode()
        } catch (_: Throwable) {
            return false
        }
        return node.config[SemanticsProperties.Focused] == true
    }

    /** Клавиатура закрыта и не открывается в течение заданного времени. */
    private fun keyboardStaysClosed(ms: Long, message: String) {
        assertNull(message, pollUntil(ms) { if (imeOpen()) true else null })
    }

    /** a1. Форма: ввод в название, сворачивание клавиатуры снимает фокус; закрытие листа мышц — клавиатура не открывается снова. */
    @Test
    fun a1_formKeyboardStaysClosedAfterSheet() {
        tapTab("Мышцы")
        openArea("Спина")
        tapText("Большая круглая")
        countTag(TAG_MUSCLE_ROW, 3)
        tapTag(TAG_ADD_EXERCISE)
        displayed("Новое упражнение")

        // Тап по полю: фокус и клавиатура открыта; ввод названия.
        tapTag(TAG_FORM_NAME)
        compose.waitUntil(10_000) { fieldFocused(TAG_FORM_NAME) && imeOpen() }
        typeInto(TAG_FORM_NAME, "Тяга блока клавиатура")

        // Системная кнопка «назад» сворачивает клавиатуру; фокус снят.
        device.pressBack()
        compose.waitUntil(10_000) { !imeOpen() }
        compose.waitUntil(10_000) { !fieldFocused(TAG_FORM_NAME) }

        // Возврат окна к полю через лист выбора мышцы: клавиатура не открывается
        // снова без действия пользователя.
        tapTag(TAG_ADD_PRIMARY)
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(TAG_PICKER_ROW).fetchSemanticsNodes().isNotEmpty() }
        device.pressBack()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(TAG_PICKER_ROW).fetchSemanticsNodes().isEmpty() }
        keyboardStaysClosed(2500, "Клавиатура открылась после закрытия листа")
    }

    /** b2. Диалог изменений: ввод в название группы; закрытие и повторное открытие диалога — клавиатура не появляется. */
    @Test
    fun b2_changesDialogKeyboardStaysClosed() {
        tapTab("Изменения")
        displayed("Изменения")
        tapTag(TAG_ADD_GROUP)
        tapTag(TAG_GROUP_NAME)
        compose.waitUntil(10_000) { fieldFocused(TAG_GROUP_NAME) && imeOpen() }
        typeInto(TAG_GROUP_NAME, "Группа клавиатура")

        // В диалоге BACK закрывает сам диалог, поэтому клавиатура сворачивается
        // закрытием диалога; после повторного открытия поля не в фокусе и
        // клавиатура не появляется.
        tapTag(TAG_CANCEL_GROUP)
        compose.waitUntil(10_000) { !imeOpen() }
        tapTag(TAG_ADD_GROUP)
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(TAG_GROUP_NAME).fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(10_000) { !fieldFocused(TAG_GROUP_NAME) }
        keyboardStaysClosed(1500, "Клавиатура открылась при повторном открытии диалога")
    }

    /** c3. Тренировка: ввод в поле веса, сворачивание клавиатуры снимает фокус; клавиатура не появляется. */
    @Test
    fun c3_workoutWeightKeyboardStaysClosed() {
        tapTab("Тренировка")
        displayed("Начать тренировку")
        startSession()
        tapTag(TAG_WORKOUT_ADD)
        pickExercise("Жим штанги лёжа")
        tapTag(TAG_WEIGHT)
        compose.waitUntil(10_000) { fieldFocused(TAG_WEIGHT) && imeOpen() }
        typeInto(TAG_WEIGHT, "40")
        device.pressBack()
        compose.waitUntil(10_000) { !imeOpen() }
        compose.waitUntil(10_000) { !fieldFocused(TAG_WEIGHT) }
        keyboardStaysClosed(2500, "Клавиатура открылась после сворачивания")
    }
}