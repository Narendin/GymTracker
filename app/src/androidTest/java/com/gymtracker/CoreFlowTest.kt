package com.gymtracker

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_BLOCK_ROW
import com.gymtracker.ui.workout.TAG_FINISH_CONFIRM
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_LAST
import com.gymtracker.ui.workout.TAG_NOSETS_CONTINUE
import com.gymtracker.ui.workout.TAG_START
import com.gymtracker.ui.workout.TAG_MONTH
import com.gymtracker.ui.workout.TAG_REPS
import com.gymtracker.ui.history.TAG_ROW
import com.gymtracker.ui.workout.TAG_TOTAL
import com.gymtracker.ui.workout.TAG_WEIGHT
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Основной цикл приложения: пустая база, запись тренировок, счётчики,
 * перезапуск и сворачивание.
 *
 * Файл самодостаточен: база очищается перед классом (base-класс), методы идут
 * по нарастанию имён и состояние накапливается внутри файла.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class CoreFlowTest : FlowTestBase() {

    /** a1. Пустая база: счётчики, некликабельная «Последняя тренировка», пустой журнал. */
    @Test
    fun a1_emptyStateAndEmptyJournal() {
        compose.onNodeWithTag(TAG_LAST).assertIsDisplayed()
        compose.onNodeWithTag(TAG_LAST).assert(hasClickAction().not())
        displayed("—")
        compose.onNodeWithTag(TAG_MONTH).assert(hasClickAction())
        compose.onNodeWithTag(TAG_TOTAL).assert(hasClickAction())

        tapTab("Журнал")
        displayed("Журнал")
        displayed("Пока нет ни одной записанной тренировки.")
        compose.onNodeWithText("Всё").assert(isSelected())
        compose.onNodeWithText("Неделя").assert(isNotSelected())

        device.pressBack()
        displayed("Начать тренировку")
    }

    /** b2. Полный цикл первой тренировки: старт, упражнение из каталога, подход, завершение. */
    @Test
    fun b2_firstWorkoutFullCycle() {
        tapTag(TAG_START)
        displayed("Пока пусто. Добавьте первое упражнение.")

        tapTag(TAG_ADD_EXERCISE)
        displayed("← Тренировка")
        compose.onNodeWithText("Все").assert(isSelected())
        pickExercise("Жим штанги лёжа")

        // Активный блок раскрыт: повторы подставлены 10, вес пуст.
        displayed("Жим штанги лёжа")
        fieldHas(TAG_REPS, "10")
        fieldHas(TAG_WEIGHT, "")

        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        displayed("10 × 40 кг")
        // Следующий подход подставляет значение этого подхода.
        fieldHas(TAG_WEIGHT, "40")

        tapTag(TAG_FINISH_EXERCISE)
        // Блок свёрнут в одну строку: поля ввода исчезли, чипы скрыты.
        fieldGone(TAG_REPS)
        compose.onNodeWithText("10 × 40 кг").assertDoesNotExist()
        // Тап по строке раскрывает блок: bubble-подход появляется.
        tapTag(TAG_BLOCK_ROW)
        displayed("10 × 40 кг")
        // Тап по строке сворачивает блок обратно: чипы исчезают.
        tapTag(TAG_BLOCK_ROW)
        compose.onNodeWithText("10 × 40 кг").assertDoesNotExist()

        tapTag(TAG_FINISH_WORKOUT)
        displayed("Завершить тренировку?")
        tapTag(TAG_FINISH_CONFIRM)

        // A1 приходит из Room асинхронно (запись сессии и снятие плановых блоков):
        // счётчик ждёт появления строки, кликабельность проверяется после.
        counterValue(TAG_LAST, todayShort())
        compose.onNodeWithTag(TAG_LAST).assert(hasClickAction())
        counterValue(TAG_MONTH, "1 тренировка")
        counterValue(TAG_TOTAL, "1")
    }

    /** c3. Вторая тренировка: два упражнения, подставленный вес, завершение с подтверждением. */
    @Test
    fun c3_secondWorkoutTwoExercises() {
        tapTag(TAG_START)

        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Приседания со штангой")
        typeInto(TAG_WEIGHT, "60")
        tapTag(TAG_ADD_SET)
        displayed("10 × 60 кг")
        tapTag(TAG_FINISH_EXERCISE)

        // A3a: активного блока нет — нижние кнопки возвращаются.
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим гантелей лёжа")
        typeInto(TAG_WEIGHT, "20")
        typeInto(TAG_REPS, "12")
        tapTag(TAG_ADD_SET)
        displayed("12 × 20 кг")
        tapTag(TAG_FINISH_EXERCISE)

        tapTag(TAG_FINISH_WORKOUT)
        displayed("Завершить тренировку?")
        tapTag(TAG_FINISH_CONFIRM)

        counterValue(TAG_MONTH, "2 тренировки")
        counterValue(TAG_TOTAL, "2")
    }

    /** d4. Пустая сессия: завершение без подтверждения и без записи в журнал. */
    @Test
    fun d4_emptySessionIsNotRecorded() {
        tapTag(TAG_START)
        tapTag(TAG_FINISH_WORKOUT)

        compose.onNodeWithText("Завершить тренировку?").assertDoesNotExist()
        displayed("Начать тренировку")
        counterValue(TAG_TOTAL, "2")
    }

    /** e5. A6 «Подходов нет»: «Продолжить» оставляет блок активным, запись появляется после подхода. */
    @Test
    fun e5_noSetsDialogKeepsExercise() {
        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Тяга верхнего блока")

        tapTag(TAG_FINISH_EXERCISE)
        displayed("Подходов нет")
        tapTag(TAG_NOSETS_CONTINUE)

        compose.waitUntil(30_000) { compose.onNodeWithTag(TAG_REPS).isDisplayed() }
        typeInto(TAG_WEIGHT, "0")
        tapTag(TAG_ADD_SET)
        displayed("10 × 0 кг")

        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        counterValue(TAG_TOTAL, "3")
        counterValue(TAG_MONTH, "3 тренировки")
    }

    /** f6. Данные остаются после перезапуска приложения (Room). */
    @Test
    fun f6_dataSurvivesAppRestart() {
        // Экран пересоздаётся (recreate): процесс тот же, состояние ViewModel — новое,
        // данные читаются из Room.
        recreateActivity()
        compose.waitForIdle()

        displayed("Тренировка")
        counterValue(TAG_TOTAL, "3")
        compose.onNodeWithTag(TAG_LAST).assert(hasClickAction())

        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).assertCountEquals(3)
        device.pressBack()
    }

    /** g7. Двойной «Назад» на верхнем экране сворачивает приложение. */
    @Test
    fun g7_doubleBackMinimizesApp() {
        device.pressBack()
        displayed("Повторите действие для сворачивания приложения")

        device.pressBack()
        compose.waitUntil(30_000) { device.currentPackageName != appPackage }
    }
}
