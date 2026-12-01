package com.gymtracker

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.exercise.TAG_CARD_HISTORY_ROW
import com.gymtracker.ui.history.TAG_DELETE_CONFIRM
import com.gymtracker.ui.history.TAG_DELETE_SESSION
import com.gymtracker.ui.history.TAG_DETAIL_DATE
import com.gymtracker.ui.history.TAG_JOURNAL_BACK
import com.gymtracker.ui.history.TAG_ROW
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_BLOCK_ROW
import com.gymtracker.ui.workout.TAG_FINISH_CONFIRM
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_START
import com.gymtracker.ui.workout.TAG_EDIT_DELETE
import com.gymtracker.ui.workout.TAG_EDIT_REPS
import com.gymtracker.ui.workout.TAG_EDIT_WEIGHT
import com.gymtracker.ui.workout.TAG_LAST
import com.gymtracker.ui.workout.TAG_MONTH
import com.gymtracker.ui.workout.TAG_REPS
import com.gymtracker.ui.workout.TAG_TOTAL
import com.gymtracker.ui.workout.TAG_WEIGHT
import com.gymtracker.ui.workout.TAG_WORKOUT_SUB
import com.gymtracker.util.formatTime
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Журнал и детали тренировок: строки, фильтры периодов, чипы read-only,
 * удаления из деталей и время тренировки.
 *
 * Файл самодостаточен: база очищается перед классом, тренировки создаются
 * внутри файла, методы идут по нарастанию имён.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class JournalDetailsTest : FlowTestBase() {

    /** a1. Первая тренировка: создание полного цикла и детали через счётчик «Последняя тренировка». */
    @Test
    fun a1_firstWorkoutDetailsFromCounter() {
        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        displayed("10 × 40 кг")
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
        counterValue(TAG_TOTAL, "1")

        tapTag(TAG_LAST)
        displayed("← Журнал")
        // Заголовок деталей: дата с временем начала и завершения — дата подстрока заголовка.
        displayedInLabel(todayFull())
        displayed("1 упражнение · 400 кг")
        displayed("10 × 40 кг")
        displayed("Удалить тренировку")

        tapTag(TAG_JOURNAL_BACK)
        // Строка журнала: основная мышца, число упражнений, тоннаж.
        displayed("грудь")
        displayed("1 упражнение")
        displayed("400 кг")

        device.pressBack()
        compose.onNodeWithTag(TAG_LAST).assertIsDisplayed()
    }

    /** b2. Журнал: фильтры «Неделя/Месяц/Год/Всё» — выбранный отмечен семантически. */
    @Test
    fun b2_journalPeriodFilters() {
        val labels = listOf("Неделя", "Месяц", "Год", "Всё")
        tapTab("Журнал")
        for (label in labels) {
            tapText(label)
            compose.onNodeWithText(label).assert(isSelected())
            for (other in labels - label) {
                compose.onNodeWithText(other).assert(isNotSelected())
            }
            // Тренировка сегодня — попадает в каждый период.
            displayed("400 кг")
        }

        device.pressBack()
        displayed("Начать тренировку")
    }

    /** c3. Вторая тренировка: строки журнала, детали через верхнюю строку, счётчики. */
    @Test
    fun c3_secondWorkoutJournalRowsAndDetails() {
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

        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).assertCountEquals(2)
        displayed("2 упражнения")
        displayed("840 кг")

        // Порядок строк — по дате, свежая сверху: первая строка — вторая тренировка.
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayed("← Журнал")
        displayed("2 упражнения · 840 кг")
        displayed("10 × 60 кг")
        displayed("12 × 20 кг")

        tapTag(TAG_JOURNAL_BACK)
        device.pressBack()
        compose.onNodeWithTag(TAG_LAST).assertIsDisplayed()

        counterValue(TAG_LAST, todayShort())
        counterValue(TAG_MONTH, "2 тренировки")
        counterValue(TAG_TOTAL, "2")
    }

    /** d4. Удаление подхода из завершённого блока пересчитывает тоннаж; чипы в деталях прошлой тренировки read-only. */
    @Test
    fun d4_journalChipsAreReadOnly() {
        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Приседания со штангой")
        typeInto(TAG_WEIGHT, "80")
        typeInto(TAG_REPS, "5")
        tapTag(TAG_ADD_SET)
        displayed("5 × 80 кг")

        typeInto(TAG_WEIGHT, "90")
        tapTag(TAG_ADD_SET)
        displayed("5 × 90 кг")

        // Завершить блок — он свёрнут в одну строку, чипы скрыты.
        tapTag(TAG_FINISH_EXERCISE)

        // Раскрыть блок тапом по строке: чипы появляются, тап по чипу — диалог правки.
        tapTag(TAG_BLOCK_ROW)

        // Тап по первому чипу (5 × 80 кг) — диалог правки, удалить подход.
        tapText("5 × 80 кг")
        displayed("Правка подхода")
        fieldHas(TAG_EDIT_WEIGHT, "80")
        fieldHas(TAG_EDIT_REPS, "5")
        tapTag(TAG_EDIT_DELETE)

        // Чип «5 × 80 кг» исчез (удаление идёт через Room — ждём), «5 × 90 кг»
        // остался; тоннаж: 90×5=450.
        textGone("5 × 80 кг")
        displayed("5 × 90 кг")

        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayedInLabel("450 кг")
        tapTag(TAG_JOURNAL_BACK)
        device.pressBack()
        displayed("Начать тренировку")

        // Чип «5 × 90 кг» в деталях есть, но не кликабельный.
        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayed("← Журнал")
        val chip = compose.onNodeWithText("5 × 90 кг")
        compose.waitUntil(30_000) { chip.isDisplayed() }
        chip.assertIsDisplayed()
        chip.assert(hasClickAction().not())

        tapTag(TAG_JOURNAL_BACK)
        device.pressBack()
        displayed("Начать тренировку")
    }

    /** e5. Две тренировки перед цепочкой удалений: журнал, счётчик и карточка «Жим штанги лёжа». */
    @Test
    fun e5_twoWorkoutsBeforeDeletionChain() {
        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        displayed("10 × 40 кг")
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим гантелей лёжа")
        typeInto(TAG_WEIGHT, "20")
        typeInto(TAG_REPS, "12")
        tapTag(TAG_ADD_SET)
        displayed("12 × 20 кг")
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        counterValue(TAG_TOTAL, "5")
    }

    /** f6. Удаление тренировки из деталей: нижняя панель возвращается, навигация корректна. */
    @Test
    fun f6_deleteWorkoutFromDetailsRestoresBottomBar() {
        // Часть 1: удаление из деталей, открытых тапом по строке журнала.
        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayed("← Журнал")
        // В деталях панель не показывается: табы отсутствуют в дереве.
        compose.onNodeWithContentDescription("Журнал").assertDoesNotExist()

        tapTag(TAG_DELETE_SESSION)
        tapTag(TAG_DELETE_CONFIRM)

        // После удаления: список журнала, панель видна.
        displayed("Журнал")
        compose.onNodeWithContentDescription("Журнал").assertIsDisplayed()
        compose.onAllNodesWithTag(TAG_ROW).assertCountEquals(4)

        // Часть 2: удаление из деталей, открытых из счётчика «Последняя тренировка».
        tapTab("Тренировка")
        tapTag(TAG_LAST)
        displayed("← Журнал")

        tapTag(TAG_DELETE_SESSION)
        tapTag(TAG_DELETE_CONFIRM)

        // Возврат на журнал, панель видна, активен таб «Журнал».
        displayed("Журнал")
        compose.onNodeWithContentDescription("Журнал").assertIsDisplayed()
        compose.onNodeWithContentDescription("Тренировка").assertIsDisplayed()
        compose.onAllNodesWithTag(TAG_ROW).assertCountEquals(3)

        // Часть 3: удаление из деталей, открытых из карточки упражнения.
        tapTab("Мышцы")
        openArea("Грудь")
        tapText("Жим штанги лёжа")
        displayed("← Мышцы")
        // Строка истории ведёт в детали тренировки (карточка снимается со стека):
        // верхняя строка истории — свежая тренировка с этим упражнением.
        tapTag(TAG_CARD_HISTORY_ROW)
        displayed("← Журнал")

        tapTag(TAG_DELETE_SESSION)
        tapTag(TAG_DELETE_CONFIRM)

        // Возврат на «Мышцы»: панель видна (top — Tab).
        displayed("Мышцы")
        compose.onNodeWithContentDescription("Мышцы").assertIsDisplayed()

        // Часть 4: «Назад» — возврат на Журнал, затем на Тренировку.
        device.pressBack()
        displayed("Журнал")
        device.pressBack()
        displayed("Начать тренировку")
    }

    /**
     * g7. Время тренировки: подзаголовок активной сессии — дата и время начала,
     * строка журнала — дата с временем начала и завершения, детали — дата,
     * начало и завершение.
     */
    @Test
    fun g7_timesInSubtitleJournalAndDetails() {
        val startBefore = formatTime(System.currentTimeMillis())
        startSession()
        val startAfter = formatTime(System.currentTimeMillis())

        // Подзаголовок активной сессии: дата и время начала из старта сессии.
        displayedInLabel(todayFull())
        tagHasTime(TAG_WORKOUT_SUB, listOf(startBefore, startAfter))

        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_WEIGHT, "60")
        tapTag(TAG_ADD_SET)
        displayed("10 × 60 кг")

        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        val finishBefore = formatTime(System.currentTimeMillis())
        tapTag(TAG_FINISH_CONFIRM)
        val finishAfter = formatTime(System.currentTimeMillis())

        tapTab("Журнал")
        // Верхняя строка журнала — эта тренировка: дата, время начала и завершения.
        displayedInLabel(todayFull())
        rowHasTime(0, listOf(startBefore, startAfter))
        rowHasTime(0, listOf(finishBefore, finishAfter))

        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        // Детали: дата одна — дата начала; время начала и время завершения.
        tagHasTime(TAG_DETAIL_DATE, listOf(startBefore, startAfter))
        tagHasTime(TAG_DETAIL_DATE, listOf(finishBefore, finishAfter))

        tapTag(TAG_JOURNAL_BACK)
        // Из журнала-таба возвращаемся на A1 табом «Тренировка»: «Назад» от
        // верхнего экрана сворачивает приложение.
        tapTab("Тренировка")
        // Эта тренировка — третья записанная: a1 и c3, две удалены в f6.
        counterValue(TAG_TOTAL, "3")
    }
}
