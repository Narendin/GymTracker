package com.gymtracker

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_BLOCK_ROW
import com.gymtracker.ui.workout.TAG_EDIT_DELETE
import com.gymtracker.ui.workout.TAG_FINISH_CONFIRM
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_LAST
import com.gymtracker.ui.workout.TAG_NOSETS_CONTINUE
import com.gymtracker.ui.workout.TAG_NOSETS_FINISH
import com.gymtracker.ui.workout.TAG_REPS
import com.gymtracker.ui.workout.TAG_RESUME_BLOCK
import com.gymtracker.ui.workout.TAG_SET_CHIP
import com.gymtracker.ui.workout.TAG_TOTAL
import com.gymtracker.ui.workout.TAG_WEIGHT
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Несколько активных упражнений одновременно: свободное чередование подходов
 * между тренажёрами, завершение одного упражнения при активных остальных,
 * удаление подхода в активном блоке.
 *
 * Файл самодостаточен: база очищается перед классом, методы идут по нарастанию
 * имён и состояние накапливается внутри файла.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class MultiActiveTest : FlowTestBase() {

    /** a1. Два активных упражнения: подходы записываются в оба блока, завершение
     *  второго не затрагивает первый; журнал показывает оба блока с подходами. */
    @Test
    fun a1_twoActiveExercisesSetsGoToBothBlocks() {
        startSession()

        // Первое упражнение активно и раскрыто.
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        displayed("10 × 40 кг")

        // Второе добавляется, не завершая первое: активных блоков два,
        // каждый раскрыт со своими полями и кнопками.
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Приседания со штангой")
        typeInto(TAG_WEIGHT, "60", 1)
        tapTagIndex(TAG_ADD_SET, 1)
        displayed("10 × 60 кг")
        countTag(TAG_ADD_SET, 2)

        // Поля блоков не перемешались: у первого блока 40, у второго 60.
        compose.waitUntil(10_000) {
            try {
                compose.onAllNodesWithTag(TAG_WEIGHT).get(0).assertTextEquals("40")
                compose.onAllNodesWithTag(TAG_WEIGHT).get(1).assertTextEquals("60")
                true
            } catch (_: Throwable) {
                false
            }
        }

        // Чередование: подход снова в первое упражнение.
        tapTagIndex(TAG_ADD_SET, 0)
        countText("10 × 40 кг", 2)

        // Завершение второго блока сворачивает только его; первый остаётся активным.
        tapTagIndex(TAG_FINISH_EXERCISE, 1)
        countTag(TAG_ADD_SET, 1)
        compose.onNodeWithTag(TAG_REPS).assertIsDisplayed()
        compose.onNodeWithText("Завершить тренировку").assertDoesNotExist()

        // Пока активен первый блок, завершение тренировки недоступно.
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        // Журнал: оба блока с подходами в деталях тренировки.
        tapTag(TAG_LAST)
        displayed("2 упражнения · 1 400 кг")
        countText("10 × 40 кг", 2)
        displayed("10 × 60 кг")
        device.pressBack()
    }

    /** a2. Удаление подхода, добавленного не туда: активный блок правится,
     *  второй активный блок не затрагивается. */
    @Test
    fun a2_deleteSetInOneActiveLeavesOtherUntouched() {
        startSession()

        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Тяга горизонтального блока сидя")
        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        displayed("10 × 40 кг")

        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Приседания со штангой")
        typeInto(TAG_WEIGHT, "60", 1)
        tapTagIndex(TAG_ADD_SET, 1)
        displayed("10 × 60 кг")

        // Подход добавлен не туда: чип второго блока — правка и удаление.
        tapTagIndex(TAG_SET_CHIP, 1)
        tapTag(TAG_EDIT_DELETE)
        // Блок остался без подходов — диалог «Подходов нет», «Продолжить»
        // оставляет его активным.
        displayed("Подходов нет")
        tapTag(TAG_NOSETS_CONTINUE)

        // Первый активный блок не затронут: подход на месте, оба блока активны.
        countText("10 × 40 кг", 1)
        countTag(TAG_ADD_SET, 2)

        // Завершение тренировки — после завершения активных блоков.
        tapTagIndex(TAG_FINISH_EXERCISE, 0)
        tapTag(TAG_FINISH_EXERCISE)
        displayed("Подходов нет")
        tapTag(TAG_NOSETS_FINISH)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
        counterValue(TAG_TOTAL, "2")
    }

    /** a3. Возобновление любого завершённого упражнения при активном остальном:
     *  «↻» делает блок дополнительным активным, первый остаётся активным. */
    @Test
    fun a3_resumeAnyCompletedWhileAnotherActive() {
        startSession()

        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        displayed("10 × 40 кг")

        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Приседания со штангой")
        typeInto(TAG_WEIGHT, "60", 1)
        tapTagIndex(TAG_ADD_SET, 1)
        tapTagIndex(TAG_FINISH_EXERCISE, 1)

        // Порядок — по времени запуска: завершённый блок остаётся на своём месте
        // (второй); свёрнутый раскрывают тапом по строке — «↻» на нём есть,
        // хотя первое упражнение активно.
        tapTagIndex(TAG_BLOCK_ROW, 1)
        displayed("↻")
        tapTag(TAG_RESUME_BLOCK)

        // Возобновлённый блок — дополнительный активный; первый остаётся активным.
        countTag(TAG_ADD_SET, 2)
        displayed("Добавить упражнение")

        // Завершение обоих блоков и тренировки.
        tapTagIndex(TAG_FINISH_EXERCISE, 0)
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
        counterValue(TAG_TOTAL, "3")
    }
}