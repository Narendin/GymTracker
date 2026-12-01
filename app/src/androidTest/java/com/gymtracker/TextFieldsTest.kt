package com.gymtracker

import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.changes.TAG_ADD_GROUP
import com.gymtracker.ui.changes.TAG_GROUP_NAME
import com.gymtracker.ui.changes.TAG_GROUP_ROW
import com.gymtracker.ui.changes.TAG_SAVE_GROUP
import com.gymtracker.ui.components.TAG_COMMENT_COUNTER
import com.gymtracker.ui.components.TAG_COMMENT_FIELD
import com.gymtracker.ui.components.TAG_COMMENT_SAVE
import com.gymtracker.ui.exercise.TAG_FORM_NAME
import com.gymtracker.ui.exercise.TAG_SAVE
import com.gymtracker.ui.history.TAG_JOURNAL_BACK
import com.gymtracker.ui.history.TAG_ROW
import com.gymtracker.ui.history.TAG_ROW_COMMENT
import com.gymtracker.ui.muscles.TAG_ADD_EXERCISE
import com.gymtracker.ui.muscles.TAG_MUSCLE_ROW
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE as TAG_WORKOUT_ADD
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_FINISH_CONFIRM
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_START
import com.gymtracker.ui.workout.TAG_TOTAL
import com.gymtracker.ui.workout.TAG_WEIGHT
import com.gymtracker.ui.workout.TAG_WORKOUT_COMMENT
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Регрессия текстовых полей: название упражнения в форме (C2), название группы
 * изменений (E1) и поле комментария (диалог). Ввод, сохранение и показ
 * введённого текста; лимит комментария 250 знаков. Заглавный режим клавиатуры
 * задаётся общими опциями полей и на устройстве проверяется вручную.
 *
 * Файл самодостаточен: база очищается перед классом, методы идут по
 * нарастанию имён.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class TextFieldsTest : FlowTestBase() {

    /** a1. Форма нового упражнения: ввод названия, сохранение, строка в списке мышцы. */
    @Test
    fun a1_newExerciseFormName() {
        tapTab("Мышцы")
        openArea("Спина")
        tapText("Большая круглая")
        // Посев: у «Большая круглая» три упражнения (Пуловер, Подтягивания,
        // Разведение гантелей в наклоне) — все вторичные.
        countTag(TAG_MUSCLE_ROW, 3)

        tapTag(TAG_ADD_EXERCISE)
        displayed("Новое упражнение")
        typeInto(TAG_FORM_NAME, "Тяга блока одной рукой")
        // Пустое поле формы содержит placeholder в декор-боксе, пустоту по
        // тегу не проверить; проверяем содержимое после ввода.
        fieldHas(TAG_FORM_NAME, "Тяга блока одной рукой")
        tapTag(TAG_SAVE)
        displayed("Мышцы")
        // Новая строка добавляется к списку выбранной мышцы: основная мышца
        // «Большая круглая» из фильтра формы.
        countTag(TAG_MUSCLE_ROW, 4)
        displayed("Тяга блока одной рукой")

        // Возврат на верхний экран (A1).
        device.pressBack()
        displayed("Начать тренировку")
    }

    /** b2. Новая группа изменений: ввод названия, сохранение, строка списка. */
    @Test
    fun b2_changeGroupName() {
        tapTab("Изменения")
        displayed("Изменения")
        // Посев: четыре готовых группы.
        countTag(TAG_GROUP_ROW, 4)

        tapTag(TAG_ADD_GROUP)
        // Заголовок диалога совпадает с подписью кнопки списка, по тексту не
        // отличить; диалог подтверждается полем `changes_group_name`.
        typeInto(TAG_GROUP_NAME, "Группа для теста")
        fieldHas(TAG_GROUP_NAME, "Группа для теста")
        tapTag(TAG_SAVE_GROUP)
        countTag(TAG_GROUP_ROW, 5)
        displayed("Группа для теста")
    }

    /** c3. Комментарий тренировки: 250-знаковый лимит, сохранение, показ в журнале. */
    @Test
    fun c3_workoutCommentLimitAndJournal() {
        tapTab("Тренировка")
        displayed("Начать тренировку")
        startSession()

        tapTag(TAG_WORKOUT_ADD)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        displayed("10 × 40 кг")

        tagHas(TAG_WORKOUT_COMMENT, "Добавить комментарий")
        tapTag(TAG_WORKOUT_COMMENT)
        displayed("Комментарий тренировки")
        fieldHas(TAG_COMMENT_FIELD, "")

        // Ввод 250 знаков: поле принимает, счётчик «250 / 250»; 251-й знак
        // отклоняется, поле остаётся 250 знаков.
        typeInto(TAG_COMMENT_FIELD, longText(250))
        fieldHas(TAG_COMMENT_FIELD, longText(250))
        tagHas(TAG_COMMENT_COUNTER, "250 / 250")
        compose.onNodeWithTag(TAG_COMMENT_FIELD).performTextInput("!")
        fieldHas(TAG_COMMENT_FIELD, longText(250))
        tapTag(TAG_COMMENT_SAVE)

        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
        counterValue(TAG_TOTAL, "1")

        // B1: длинный комментарий в строке журнала (обрывается многоточием).
        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayed("← Журнал")
        tapTag(TAG_JOURNAL_BACK)
        tagHas(TAG_ROW_COMMENT, longText(250))

        device.pressBack()
        displayed("Начать тренировку")
    }
}
