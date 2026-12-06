package com.gymtracker

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.history.TAG_JOURNAL_BACK
import com.gymtracker.ui.history.TAG_ROW
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_BLOCK_ROW
import com.gymtracker.ui.workout.TAG_EDIT_DELETE
import com.gymtracker.ui.workout.TAG_EDIT_REPS
import com.gymtracker.ui.workout.TAG_EDIT_SAVE
import com.gymtracker.ui.workout.TAG_EDIT_WEIGHT
import com.gymtracker.ui.workout.TAG_FINISH_CONFIRM
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_NOSETS_FINISH
import com.gymtracker.ui.workout.TAG_RESUME_BLOCK
import com.gymtracker.ui.workout.TAG_START
import com.gymtracker.ui.workout.TAG_REPS
import com.gymtracker.ui.workout.TAG_REST_TIMER
import com.gymtracker.ui.workout.TAG_TOTAL
import com.gymtracker.ui.workout.TAG_WEIGHT
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Подходы тренировки: правка и удаление подхода из диалога, свёрнутые и
 * активные блоки, секундомер отдыха.
 *
 * Файл самодостаточен: база очищается перед классом, тренировки создаются
 * внутри файла, методы идут по нарастанию имён.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class WorkoutEditTest : FlowTestBase() {

    /** a1. Правка подхода: диалог с текущими значениями, чип и тоннаж обновляются. */
    @Test
    fun a1_editSetUpdatesChipAndTonnage() {
        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_WEIGHT, "50")
        typeInto(TAG_REPS, "8")
        tapTag(TAG_ADD_SET)
        displayed("8 × 50 кг")

        // Тап по чипу открывает диалог правки с текущими значениями.
        tapText("8 × 50 кг")
        displayed("Правка подхода")
        fieldHas(TAG_EDIT_WEIGHT, "50")
        fieldHas(TAG_EDIT_REPS, "8")

        // Изменить вес на 60, сохранить.
        // Поле должно показать набранное: диалог читает наблюдаемое состояние
        // экрана, а не vm.uiState.value (иначе набитый текст не появляется).
        typeInto(TAG_EDIT_WEIGHT, "60")
        fieldHas(TAG_EDIT_WEIGHT, "60")
        tapTag(TAG_EDIT_SAVE)

        // Чип обновлён, диалог закрыт.
        displayed("8 × 60 кг")
        compose.onNodeWithText("Правка подхода").assertDoesNotExist()

        // Завершить упражнение и тренировку — тоннаж пересчитан (60×8=480).
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        counterValue(TAG_TOTAL, "1")
        // Проверка тоннажа в журнале: 480 кг.
        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayedInLabel("480 кг")
        tapTag(TAG_JOURNAL_BACK)
        device.pressBack()
        displayed("Начать тренировку")
    }

    /** b2. Удаление подхода из завершённого блока: чип исчезает, тоннаж пересчитывается. */
    @Test
    fun b2_deleteSetFromCompletedBlock() {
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

        // Тап по первому чипу (5 × 80 кг) — диалог правки.
        tapText("5 × 80 кг")
        displayed("Правка подхода")
        fieldHas(TAG_EDIT_WEIGHT, "80")
        fieldHas(TAG_EDIT_REPS, "5")

        // Удалить подход.
        tapTag(TAG_EDIT_DELETE)

        // Чип «5 × 80 кг» исчез (удаление уходит через Room, ждём состояние),
        // «5 × 90 кг» остался.
        textGone("5 × 80 кг")
        displayed("5 × 90 кг")

        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        // Тоннаж: 90×5=450.
        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayedInLabel("450 кг")
        tapTag(TAG_JOURNAL_BACK)
        device.pressBack()
        displayed("Начать тренировку")
    }

    /** c3. Удаление последнего подхода блока — показывается A6 «Подходов нет». */
    @Test
    fun c3_deleteLastSetShowsNoSetsDialog() {
        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим гантелей лёжа")
        typeInto(TAG_WEIGHT, "30")
        typeInto(TAG_REPS, "10")
        tapTag(TAG_ADD_SET)
        displayed("10 × 30 кг")

        // Удалить единственный подход через диалог.
        tapText("10 × 30 кг")
        displayed("Правка подхода")
        tapTag(TAG_EDIT_DELETE)

        // A6: «Подходов нет».
        displayed("Подходов нет")
        tapTag(TAG_NOSETS_FINISH)

        // Блок удалён, сессия пуста — завершение без подтверждения.
        tapTag(TAG_FINISH_WORKOUT)
        compose.onNodeWithText("Завершить тренировку?").assertDoesNotExist()
        displayed("Начать тренировку")
        // Тренировка не записана: счётчик не вырос.
        counterValue(TAG_TOTAL, "2")
    }

    /** d4. Активный блок сворачивается в одну строку и раскрывается тапом по строке. */
    @Test
    fun d4_activeBlockCollapseAndExpand() {
        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим гантелей лёжа")

        // Активный блок по умолчанию раскрыт: поля ввода на месте.
        compose.onNodeWithTag(TAG_REPS).assertIsDisplayed()
        typeInto(TAG_REPS, "10")
        typeInto(TAG_WEIGHT, "25")
        tapTag(TAG_ADD_SET)
        displayed("10 × 25 кг")
        // Добавление подхода раскрытие не меняет — блок остаётся открытым.
        compose.onNodeWithTag(TAG_REPS).assertIsDisplayed()

        // Тап по строке сворачивает активный блок: поля и кнопки исчезают, чипы скрыты.
        tapTag(TAG_BLOCK_ROW)
        fieldGone(TAG_REPS)
        fieldGone(TAG_WEIGHT)
        compose.onNodeWithText("10 × 25 кг").assertDoesNotExist()
        compose.onNodeWithText("Добавить подход").assertDoesNotExist()
        // Свёрнутый активный блок — правило A3n: пока есть активный, кнопка
        // «Добавить упражнение» присутствует, «Завершить тренировку» скрыт, «↻» нет.
        displayed("Добавить упражнение")
        compose.onNodeWithText("Завершить тренировку").assertDoesNotExist()
        compose.onNodeWithText("↻").assertDoesNotExist()

        // Тап по строке активного блока раскрывает его, подход
        // не добавляет; тап по строке раскрытого блока сворачивает обратно.
        tapTag(TAG_BLOCK_ROW)
        fieldHas(TAG_REPS, "10")
        fieldHas(TAG_WEIGHT, "25")
        displayed("10 × 25 кг")
        tapTag(TAG_BLOCK_ROW)
        fieldGone(TAG_REPS)
        compose.onNodeWithText("Добавить подход").assertDoesNotExist()

        // Тап по строке раскрывает блок: значения полей не сбросились.
        tapTag(TAG_BLOCK_ROW)
        fieldHas(TAG_REPS, "10")
        fieldHas(TAG_WEIGHT, "25")
        displayed("10 × 25 кг")

        // В раскрытом блоке подход добавляется.
        typeInto(TAG_REPS, "12")
        tapTag(TAG_ADD_SET)
        displayed("12 × 25 кг")

        // Перезапуск приложения: состояние ViewModel новое, активный блок по
        // умолчанию снова раскрыт — чипы, поля и кнопки на месте, «↻» нет.
        recreateActivity()
        compose.waitForIdle()
        compose.onNodeWithTag(TAG_REPS).assertIsDisplayed()
        displayed("12 × 25 кг")
        textGone("↻")
        displayed("Добавить упражнение")

        tapTag(TAG_FINISH_EXERCISE)
        // Завершённый блок свёрнут: чипы скрыты; состояние приходит асинхронно,
        // поэтому ждем исчезновения, а не проверяем мгновенно.
        textGone("12 × 25 кг")

        // Второе упражнение: активный блок раскрыт; свёрнутый завершённый
        // раскрывают тапом по строке — на нём «↻» есть, даже пока активные есть (A3n).
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Приседания со штангой")
        tapTagIndex(TAG_BLOCK_ROW, 0)
        displayed("12 × 25 кг")
        displayed("↻")

        // Поля активного блока подставлены из истории упражнения (b2 оставил
        // 5 повторов), поэтому повторы задаем явно перед новым подходом.
        typeInto(TAG_REPS, "10")
        typeInto(TAG_WEIGHT, "70")
        tapTag(TAG_ADD_SET)
        displayed("10 × 70 кг")

        tapTag(TAG_FINISH_EXERCISE)
        // A3a: активного упражнения нет — нижние кнопки доступны; «↻» появляется
        // на завершённом блоке в раскрытом виде. Тап по «↻» делает блок активным
        // и раскрывает, поля подставлены из последнего подхода.
        compose.waitForIdle()
        // Кнопка под сгибом: прокручиваем к ней перед проверкой.
        displayed("Добавить упражнение")
        // Первый завершённый блок раскрыт: сворачиваем его, открываем второй —
        // так «↻» единственный и возобновляем второй блок.
        tapTagIndex(TAG_BLOCK_ROW, 0)
        tapTagIndex(TAG_BLOCK_ROW, 1)
        displayed("↻")
        tapTag(TAG_RESUME_BLOCK)
        // «↻» делает блок дополнительным активным: «Завершить тренировку»
        // скрыт, «Добавить упражнение» остаётся; ждем обновления состояния.
        compose.onNodeWithText("Завершить тренировку").assertDoesNotExist()
        displayed("Добавить упражнение")
        fieldHas(TAG_REPS, "10")
        fieldHas(TAG_WEIGHT, "70")
        displayed("10 × 70 кг")
        tapTag(TAG_FINISH_EXERCISE)

        tapTag(TAG_FINISH_WORKOUT)
        displayed("Завершить тренировку?")
        tapTag(TAG_FINISH_CONFIRM)

        // Тренировка записана: a1 и b2 добавили по одной, этот шаг — третью.
        counterValue(TAG_TOTAL, "3")
        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).assertCountEquals(3)
        device.pressBack()
    }

    /** e5. Секундомер отдыха: отсчёт от старта сессии, сброс при новом подходе, рост после него. */
    @Test
    fun e5_restTimerCountsFromLastSet() {
        startSession()
        compose.onNodeWithTag(TAG_REST_TIMER).assertIsDisplayed()
        // Отсчёт от старта сессии: значение малое, потом растёт («00:0x.x» → «00:1x.x»).
        compose.waitUntil(30_000) { timerHas("00:0") }
        compose.waitUntil(30_000) { timerHas("00:1") }

        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        // Поля подставлены из истории упражнения (a1 оставил 8 повторов),
        // поэтому повторы задаем явно.
        typeInto(TAG_REPS, "10")
        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        displayed("10 × 40 кг")
        // Сброс: время считается от нового подхода, значение снова малое.
        compose.waitUntil(30_000) { timerHas("00:0") }

        typeInto(TAG_WEIGHT, "50")
        tapTag(TAG_ADD_SET)
        displayed("10 × 50 кг")
        compose.waitUntil(30_000) { timerHas("00:0") }
        // Рост: счётчик идёт вперёд — через десять секунд значение в «00:1x.x».
        compose.waitUntil(30_000) { timerHas("00:1") }

        // Удаление подхода якорь отсчёта не двигает: сброс в «00:0x.x» недопустим,
        // значение только растёт. Допуск по реальному времени не берём: под
        // нагрузкой диалог и запись в Room занимают произвольное время.
        val before = timerSeconds()
        tapText("10 × 50 кг")
        displayed("Правка подхода")
        tapTag(TAG_EDIT_DELETE)
        // Удаление уходит через Room: чип исчезает не в момент тапа, ждём состояние.
        compose.waitUntil(30_000) {
            compose.onAllNodes(hasText("10 × 50 кг")).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText("10 × 50 кг").assertDoesNotExist()
        if (timerSeconds() < before) {
            throw AssertionError("Удаление последнего подхода сбросило отсчёт отдыха")
        }

        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
        // Сессии нет — таймер исчезает.
        countTag(TAG_REST_TIMER, 0)
    }
}
