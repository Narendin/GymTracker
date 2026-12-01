package com.gymtracker

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.components.TAG_COMMENT_CANCEL
import com.gymtracker.ui.components.TAG_COMMENT_COUNTER
import com.gymtracker.ui.components.TAG_COMMENT_DELETE
import com.gymtracker.ui.components.TAG_COMMENT_FIELD
import com.gymtracker.ui.components.TAG_COMMENT_SAVE
import com.gymtracker.ui.history.TAG_DETAIL_BLOCK_COMMENT
import com.gymtracker.ui.history.TAG_DETAIL_COMMENT
import com.gymtracker.ui.history.TAG_JOURNAL_BACK
import com.gymtracker.ui.history.TAG_ROW
import com.gymtracker.ui.history.TAG_ROW_COMMENT
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_FINISH_CONFIRM
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_START
import com.gymtracker.ui.workout.TAG_BLOCK_COMMENT
import com.gymtracker.ui.workout.TAG_BLOCK_ROW
import com.gymtracker.ui.workout.TAG_INFO
import com.gymtracker.ui.workout.TAG_INFO_CHIP
import com.gymtracker.ui.workout.TAG_INFO_COMMENT
import com.gymtracker.ui.workout.TAG_INFO_SESSION
import com.gymtracker.ui.workout.TAG_INFO_SHEET
import com.gymtracker.ui.workout.TAG_REPS
import com.gymtracker.ui.workout.TAG_TOTAL
import com.gymtracker.ui.workout.TAG_WEIGHT
import com.gymtracker.ui.workout.TAG_WORKOUT_COMMENT
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Комментарии и лист истории: комментарий тренировки над блоками, комментарий
 * упражнения под чипами, лимит 250 знаков, лист истории упражнения по
 * иконке «i», пустое состояние и дата строк листа.
 *
 * Файл самодостаточен: база очищается перед классом, тренировки создаются
 * внутри файла, методы идут по нарастанию имён.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class CommentsAndInfoTest : FlowTestBase() {

    /** a1. Комментарий тренировки над блоками, комментарий упражнения под чипами. */
    @Test
    fun a1_workoutAndExerciseComments() {
        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        // Повторы не набраны: на чистой базе поля подставлены подстановкой
        // (повторы по умолчанию 10), чип «10 × 40 кг».
        displayed("10 × 40 кг")

        // Строка комментария тренировки — над блоками: пустый комментарий показан
        // подсказом, текста комментария строка не показывает.
        tagHas(TAG_WORKOUT_COMMENT, "Добавить комментарий")
        tapTag(TAG_WORKOUT_COMMENT)
        displayed("Комментарий тренировки")
        fieldHas(TAG_COMMENT_FIELD, "")
        typeInto(TAG_COMMENT_FIELD, "Было сложно")
        fieldHas(TAG_COMMENT_FIELD, "Было сложно")
        tapTag(TAG_COMMENT_SAVE)
        displayed("Было сложно")

        // Комментарий упражнения — под чипами раскрытого блока.
        tapTag(TAG_BLOCK_COMMENT)
        displayed("Комментарий упражнения")
        typeInto(TAG_COMMENT_FIELD, "Левая рука отставала")
        tapTag(TAG_COMMENT_SAVE)
        displayed("Левая рука отставала")

        // Тап по строке сворачивает блок: комментарий упражнения скрыт, комментарий
        // тренировки над блоками остаётся.
        tapTag(TAG_BLOCK_ROW)
        tagGone(TAG_BLOCK_COMMENT)
        displayed("Было сложно")

        // Раскрыть блок тапом по строке, завершить упражнение — свёрнутый завершённый
        // блок комментария не показывает; нижние кнопки появляются (A3a).
        tapTag(TAG_BLOCK_ROW)
        displayed("Левая рука отставала")
        tapTag(TAG_FINISH_EXERCISE)
        tagGone(TAG_BLOCK_COMMENT)

        tapTag(TAG_FINISH_WORKOUT)
        displayed("Завершить тренировку?")
        tapTag(TAG_FINISH_CONFIRM)
        counterValue(TAG_TOTAL, "1")

        // B2: комментарий тренировки над блоками, комментарий упражнения под чипами.
        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayed("← Журнал")
        displayed("Было сложно")
        displayed("Левая рука отставала")

        // B1: комментарий тренировки в строке журнала под датой.
        tapTag(TAG_JOURNAL_BACK)
        tagHas(TAG_ROW_COMMENT, "Было сложно")

        device.pressBack()
        displayed("Начать тренировку")
    }

    /** b2. Лимит 250 знаков, правка комментария из деталей журнала, «Удалить» очищает. */
    @Test
    fun b2_commentLimitHistoryEditAndClear() {
        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayed("← Журнал")

        // Диалог комментария упражнения подставляет сохранённый текст: первый блок,
        // у блоков без комментария строка показывает подсказ под тем же тегом.
        tapTagIndex(TAG_DETAIL_BLOCK_COMMENT, 0)
        fieldHas(TAG_COMMENT_FIELD, "Левая рука отставала")
        tapTag(TAG_COMMENT_CANCEL)

        // Ввод 250 знаков: поле принимает, счётчик показывает «250 / 250».
        // 251-й знак отклоняется: поле остаётся 250 знаков.
        tapTag(TAG_DETAIL_COMMENT)
        typeInto(TAG_COMMENT_FIELD, longText(250))
        fieldHas(TAG_COMMENT_FIELD, longText(250))
        tagHas(TAG_COMMENT_COUNTER, "250 / 250")
        compose.onNodeWithTag(TAG_COMMENT_FIELD).performTextInput("!")
        fieldHas(TAG_COMMENT_FIELD, longText(250))
        tagHas(TAG_COMMENT_COUNTER, "250 / 250")
        tapTag(TAG_COMMENT_SAVE)

        // Строка журнала показывает длинный комментарий (обрывается многоточием).
        tapTag(TAG_JOURNAL_BACK)
        tagHas(TAG_ROW_COMMENT, longText(250))

        // «Удалить» очищает комментарий: строка деталей снова с подсказом,
        // строка комментария в журнале исчезает.
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        tapTag(TAG_DETAIL_COMMENT)
        fieldHas(TAG_COMMENT_FIELD, longText(250))
        tapTag(TAG_COMMENT_DELETE)
        tagHas(TAG_DETAIL_COMMENT, "Добавить комментарий")
        tapTag(TAG_JOURNAL_BACK)
        tagGone(TAG_ROW_COMMENT)

        device.pressBack()
        displayed("Начать тренировку")
    }

    /** c3. Иконка «i» в раскрытом активном блоке: лист истории упражнения. */
    @Test
    fun c3_infoIconOpensHistorySheet() {
        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_REPS, "10")
        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        displayed("10 × 40 кг")

        // Иконка «i» в раскрытом активном блоке: тап открывает лист истории.
        tapTag(TAG_INFO)
        // Заголовок листа в слитом дереве сливается с содержимым — ищем подстроку.
        displayedInLabel("История упражнения")
        countTag(TAG_INFO_SHEET, 1)
        // В листе — завершённая тренировка из a1 (текущая сессия в лист не
        // попадает): дата, чип, комментарий упражнения. Строка листа не
        // кликабельная, дата и чипы лежат дочерними текстами: в слитом дереве
        // они подстроки листа.
        countTag(TAG_INFO_SESSION, 1)
        displayedInLabel(todayFull())
        countTag(TAG_INFO_CHIP, 1)
        displayedInLabel("10 × 40 кг")
        tagHas(TAG_INFO_COMMENT, "Левая рука отставала")

        // Свёрнутый активный блок: иконки «i» нет; тап по строке раскрывает — она появляется.
        tapTag(TAG_BLOCK_ROW)
        tagGone(TAG_INFO)
        tapTag(TAG_BLOCK_ROW)
        compose.waitUntil(30_000) { compose.onNodeWithTag(TAG_INFO).isDisplayed() }

        // «Назад» закрывает лист, приложение остаётся на экране.
        device.pressBack()
        tagGone(TAG_INFO_SHEET)
        displayed("Тренировка")
        compose.waitUntil(30_000) { device.currentPackageName == appPackage }

        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
        counterValue(TAG_TOTAL, "2")
    }

    /** d4. Упражнение без истории: лист показывает пустое состояние. */
    @Test
    fun d4_infoSheetEmptyState() {
        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Отжимания от пола")
        typeInto(TAG_REPS, "10")
        tapTag(TAG_ADD_SET)
        displayed("10 повт.")

        tapTag(TAG_INFO)
        // Заголовок листа в слитом дереве сливается с содержимым — ищем подстроку.
        displayedInLabel("История упражнения")
        displayedInLabel("Данных о прошлых тренировках нет")
        countTag(TAG_INFO_SHEET, 1)
        countTag(TAG_INFO_SESSION, 0)

        device.pressBack()
        tagGone(TAG_INFO_SHEET)

        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
        counterValue(TAG_TOTAL, "3")
    }

    /** e5. Дата строки листа — дата тренировки, не id сессии. */
    @Test
    fun e5_infoSheetDateIsTrainingDate() {
        tapTag(TAG_START)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_REPS, "10")
        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        tapTag(TAG_INFO)
        displayedInLabel("История упражнения")
        // Строки листа: завершённые тренировки с этим упражнением (a1 и c3);
        // дата каждой — дата тренировки, не id сессии (1970 — признак подмены).
        countTag(TAG_INFO_SESSION, 2)
        displayedInLabel(todayFull())
        displayedInLabel("10 × 40 кг")
        device.pressBack()
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
    }
}
