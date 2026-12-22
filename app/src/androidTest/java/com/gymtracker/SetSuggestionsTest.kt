package com.gymtracker

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_EDIT_REPS
import com.gymtracker.ui.workout.TAG_EDIT_CANCEL
import com.gymtracker.ui.workout.TAG_EDIT_SAVE
import com.gymtracker.ui.workout.TAG_EDIT_WEIGHT
import com.gymtracker.ui.workout.TAG_FINISH_CONFIRM
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_REPS
import com.gymtracker.ui.workout.TAG_SET_CHIP
import com.gymtracker.ui.workout.TAG_SUGGEST_CHIP
import com.gymtracker.ui.workout.TAG_SUGGEST_ROW
import com.gymtracker.ui.workout.TAG_WEIGHT
import org.junit.Assert.assertEquals
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Подсказки веса и повторов над клавиатурой (A3q): уникальные значения из
 * трёх последних завершённых тренировок и одно «на опережение», не более
 * четырёх чипов одной строкой; тап по чипу заменяет значение поля; ряд в
 * диалоге правки; пустая история — ряда нет; одно значение — без «на опережение».
 *
 * Файл самодостаточен: база очищается перед классом, тренировки создаются
 * внутри файла, методы идут по нарастанию имён.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class SetSuggestionsTest : FlowTestBase() {

    /** Тексты чипов ряда подсказок по порядку. */
    private fun chipTexts(): List<String> =
        compose.onAllNodesWithTag(TAG_SUGGEST_CHIP)
            .fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].joinToString() }

    /** Ждать ряд подсказок с ожидаемыми чипами. */
    private fun awaitChips(expected: List<String>) {
        try {
            compose.waitUntil(30_000) { chipTexts() == expected }
        } catch (e: ComposeTimeoutException) {
            // На таймауте показать фактические чипы — причина несовпадения.
            assertEquals(expected, chipTexts())
        }
        assertEquals(expected, chipTexts())
    }

    /** Завершённая тренировка с одним подходом упражнения. */
    private fun completeSessionWith(exercise: String, reps: String, weight: String) {
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise(exercise)
        typeInto(TAG_REPS, reps)
        if (weight.isNotEmpty()) typeInto(TAG_WEIGHT, weight)
        tapTag(TAG_ADD_SET)
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
    }

    /** a1. Четыре завершённые тренировки с разным весом и повторами. */
    @Test
    fun a1_historyFourSessions() {
        completeSessionWith("Жим штанги лёжа", "7", "25")
        completeSessionWith("Жим штанги лёжа", "12", "35")
        completeSessionWith("Жим штанги лёжа", "10", "40")
        completeSessionWith("Жим штанги лёжа", "5", "20")
    }

    /** b2. Ряд в блоке: три последние тренировки, чипы «на опережение». */
    @Test
    fun b2_blockSuggestionsFromLastThreeSessions() {
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        // Фокус в «Повторы»: подсказки повторов из трёх последних тренировок
        // (5×20, 10×40, 12×35): 5, 10, 12 и «на опережение» 14.
        compose.onNodeWithTag(TAG_REPS).performClick()
        awaitChips(listOf("5", "10", "12", "14"))
        // Чип, совпадающий с введённым значением, подсвечен: повторы «12» — третий чип.
        typeInto(TAG_REPS, "12")
        compose.onAllNodesWithTag(TAG_SUGGEST_CHIP).get(2).assertIsSelected()
        typeInto(TAG_REPS, "3")
        tapTagIndex(TAG_SUGGEST_CHIP, 1)
        fieldHas(TAG_REPS, "10")
        // Фокус в «Вес»: подсказки веса в шкале поля: 20, 35, 40 и 45.
        compose.onNodeWithTag(TAG_WEIGHT).performClick()
        awaitChips(listOf("20", "35", "40", "45"))
        tapTagIndex(TAG_SUGGEST_CHIP, 2)
        fieldHas(TAG_WEIGHT, "40")
        // Подход добавлен: чип подхода отражает значения полей.
        tapTag(TAG_ADD_SET)
        displayed("10 × 40 кг")
    }

    /** c3. Ряд в диалоге правки подхода: чипы и замена значений полей. */
    @Test
    fun c3_dialogSuggestions() {
        tapTag(TAG_SET_CHIP)
        displayed("Правка подхода")
        compose.onNodeWithTag(TAG_EDIT_REPS).performClick()
        awaitChips(listOf("5", "10", "12", "14"))
        // Чип, совпадающий с введённым значением, подсвечен: повторы «12» — третий чип.
        typeInto(TAG_EDIT_REPS, "12")
        compose.onAllNodesWithTag(TAG_SUGGEST_CHIP).get(2).assertIsSelected()
        tapTagIndex(TAG_SUGGEST_CHIP, 1)
        fieldHas(TAG_EDIT_REPS, "10")
        compose.onNodeWithTag(TAG_EDIT_WEIGHT).performClick()
        awaitChips(listOf("20", "35", "40", "45"))
        tapTagIndex(TAG_SUGGEST_CHIP, 1)
        fieldHas(TAG_EDIT_WEIGHT, "35")
        tapTag(TAG_EDIT_SAVE)
        displayed("10 × 35 кг")
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
    }

    /** c4. Диалог: переключение полей — вес первым, затем повторы, затем вес. */
    @Test
    fun c4_dialogFieldOrderSwitch() {
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_REPS, "10")
        typeInto(TAG_WEIGHT, "35")
        tapTag(TAG_ADD_SET)
        tapTag(TAG_SET_CHIP)
        displayed("Правка подхода")
        // Вес первым: ряд подсказок веса, а не повторов. Три последние
        // тренировки 10×40, 5×20, 10×35: вес 20, 35, 40 и «на опережение» 45.
        compose.onNodeWithTag(TAG_EDIT_WEIGHT).performClick()
        awaitChips(listOf("20", "35", "40", "45"))
        compose.onNodeWithTag(TAG_EDIT_REPS).performClick()
        awaitChips(listOf("5", "10", "15"))
        compose.onNodeWithTag(TAG_EDIT_WEIGHT).performClick()
        awaitChips(listOf("20", "35", "40", "45"))
        tapTag(TAG_EDIT_CANCEL)
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
    }

    /** d4. Пустая история: ряд подсказок не показывается. */
    @Test
    fun d4_emptyHistoryHidesRow() {
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Отжимания от пола")
        compose.onNodeWithTag(TAG_REPS).performClick()
        tagGone(TAG_SUGGEST_ROW)
        typeInto(TAG_REPS, "10")
        tapTag(TAG_ADD_SET)
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
    }

    /** e5. История с одним значением: тренировка создаётся. */
    @Test
    fun e5_createSingleValueHistory() {
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Подтягивания")
        compose.onNodeWithTag(TAG_REPS).performClick()
        tagGone(TAG_SUGGEST_ROW)
        typeInto(TAG_REPS, "12")
        tapTag(TAG_ADD_SET)
        displayed("12 повт.")
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
    }

    /** f6. Одно уникальное значение: один чип, без «на опережение». */
    @Test
    fun f6_singleValueOneChip() {
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Подтягивания")
        compose.onNodeWithTag(TAG_REPS).performClick()
        awaitChips(listOf("12"))
        countTag(TAG_SUGGEST_CHIP, 1)
    }
}