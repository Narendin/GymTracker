package com.gymtracker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.exercise.TAG_ADD_PRIMARY
import com.gymtracker.ui.exercise.TAG_BODYWEIGHT_TOGGLE
import com.gymtracker.ui.exercise.TAG_CARD_BACK
import com.gymtracker.ui.exercise.TAG_CARD_BODYWEIGHT
import com.gymtracker.ui.exercise.TAG_CARD_MACHINE_WEIGHT
import com.gymtracker.ui.exercise.TAG_EDIT
import com.gymtracker.ui.exercise.TAG_FORM_BACK
import com.gymtracker.ui.exercise.TAG_FORM_MACHINE_WEIGHT
import com.gymtracker.ui.exercise.TAG_FORM_NAME
import com.gymtracker.ui.exercise.TAG_SAVE
import com.gymtracker.ui.history.TAG_JOURNAL_BACK
import com.gymtracker.ui.history.TAG_ROW
import com.gymtracker.ui.muscles.TAG_ADD_EXERCISE as TAG_ADD_EXERCISE_MUSCLES
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_EDIT_CANCEL
import com.gymtracker.ui.workout.TAG_EDIT_SAVE
import com.gymtracker.ui.workout.TAG_EDIT_WEIGHT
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
 * Вес тренажёра: поле в форме упражнения, подпись поля веса «Вес 45 кг +»,
 * подход хранит вес тренажёра и вес упражнения отдельно, чип «N × M+B кг»,
 * запись и тоннаж журнала по сумме, упражнение без дополнительного веса
 * с весом тренажёра, смена веса тренажёра не меняет записанные подходы.
 *
 * Файл самодостаточен: база очищается перед классом, упражнения и тренировки
 * создаются внутри файла, методы идут по нарастанию имён.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class MachineWeightTest : FlowTestBase() {

    /** a1. Форма: поле «Вес тренажёра» пусто по умолчанию; при правке подставлено значение. */
    @Test
    fun a1_createExerciseWithMachineWeight() {
        tapTab("Мышцы")
        openArea("Спина")
        tapTag(TAG_ADD_EXERCISE_MUSCLES)
        displayed("Новое упражнение")

        typeInto(TAG_FORM_NAME, "Жим в тренажёре")
        // Упражнение без мышечных связей не появляется в списке области и в выборе:
        // добавляем основную мышцу.
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        // Мышца из раздела «Спина»: упражнение с этой связью появляется в списке области.
        tapText("Большая круглая")
        typeInto(TAG_FORM_MACHINE_WEIGHT, "45")
        tapTag(TAG_SAVE)
        displayed("Жим в тренажёре")

        // Карточка показывает вес тренажёра; признак «без дополнительного веса»
        // у этого упражнения не включён.
        tapText("Жим в тренажёре")
        displayed("← Мышцы")
        displayed("Вес тренажёра: 45 кг")
        compose.onNodeWithTag(TAG_CARD_BODYWEIGHT).assertDoesNotExist()
        tapTag(TAG_EDIT)
        fieldHas(TAG_FORM_MACHINE_WEIGHT, "45")
        tapTag(TAG_FORM_BACK)
        displayed("Жим в тренажёре")
    }

    /** b2. Тренировка: подпись поля «Вес 45 кг +», чип «10 × 45+10 кг», правка пишет вес упражнения. */
    @Test
    fun b2_workoutSetSumsMachineWeight() {
        tapTab("Тренировка")
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим в тренажёре")

        // Поле веса подписано весом тренажёра: пользователь вводит вес упражнения.
        displayed("Вес 45 кг +")
        typeInto(TAG_REPS, "10")
        typeInto(TAG_WEIGHT, "10")
        tapTag(TAG_ADD_SET)
        // Чип показывает тренажёр и вес упражнения отдельно: 45 + 10.
        displayed("10 × 45+10 кг")

        // Правка: поле показывает вес упражнения, при сохранении он пишется как есть.
        tapText("10 × 45+10 кг")
        displayed("Правка подхода")
        // Подпись поля за диалогом и подпись в диалоге одинаковы («Вес 45 кг +»),
        // проверка по тексту неоднозначна: поле показывает вес упражнения (ниже).
        fieldHas(TAG_EDIT_WEIGHT, "10")
        typeInto(TAG_EDIT_WEIGHT, "12")
        tapTag(TAG_EDIT_SAVE)
        displayed("10 × 45+12 кг")
    }

    /** c3. Журнал: чип подхода и тоннаж считаются по сумме (57 × 10 = 570 кг). */
    @Test
    fun c3_journalShowsSummedWeight() {
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        tapTab("Журнал")
        // Строку журнала ждём и берём первую (последнюю по дате): переход на вкладку
        // может коротко показывать список в переходном состоянии.
        compose.waitUntil(30_000) { compose.onAllNodesWithTag(TAG_ROW).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayed("10 × 45+12 кг")
        displayedInLabel("570 кг")
        tapTag(TAG_JOURNAL_BACK)
        device.pressBack()
        displayed("Начать тренировку")
    }

    /** d4. Тоггл «Без дополнительного веса» + вес тренажёра: подход весит тренажёр, «10 × 30 кг». */
    @Test
    fun d4_bodyweightExerciseWithMachineWeight() {
        tapTab("Мышцы")
        openArea("Спина")
        tapTag(TAG_ADD_EXERCISE_MUSCLES)
        displayed("Новое упражнение")
        typeInto(TAG_FORM_NAME, "Разгибание в тренажёре")
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        tapText("Большая круглая")
        tapTag(TAG_BODYWEIGHT_TOGGLE)
        typeInto(TAG_FORM_MACHINE_WEIGHT, "30")
        tapTag(TAG_SAVE)
        displayed("Разгибание в тренажёре")

        // Карточка показывает обе настройки: вес тренажёра и тоггл.
        tapText("Разгибание в тренажёре")
        displayed("← Мышцы")
        displayed("Вес тренажёра: 30 кг")
        displayed("Без дополнительного веса")
        tapTag(TAG_CARD_BACK)

        tapTab("Тренировка")
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Разгибание в тренажёре")

        // Поля веса нет — только повторы; вес подхода равен весу тренажёра.
        compose.onNodeWithTag(TAG_WEIGHT).assertDoesNotExist()
        compose.onNodeWithTag(TAG_REPS).assertIsDisplayed()
        typeInto(TAG_REPS, "10")
        tapTag(TAG_ADD_SET)
        displayed("10 × 30 кг")

        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
    }

    /** e5. Упражнение без веса тренажёра: подпись «Вес», формат и правка прежние. */
    @Test
    fun e5_zeroMachineWeightKeepsOldFormat() {
        tapTab("Мышцы")
        openArea("Спина")
        tapTag(TAG_ADD_EXERCISE_MUSCLES)
        displayed("Новое упражнение")
        typeInto(TAG_FORM_NAME, "Тяга в тренажёре")
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        tapText("Большая круглая")
        // Поле веса тренажёра не заполнено — вес 0; подпись и формат прежние
        // (проверяются ниже: «Вес» и «10 × 20 кг»).
        tapTag(TAG_SAVE)
        displayed("Тяга в тренажёре")

        // Без веса тренажёра подпись на карточке не появляется.
        tapText("Тяга в тренажёре")
        displayed("← Мышцы")
        compose.onNodeWithTag(TAG_CARD_MACHINE_WEIGHT).assertDoesNotExist()
        tapTag(TAG_CARD_BACK)

        tapTab("Тренировка")
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Тяга в тренажёре")

        displayed("Вес")
        typeInto(TAG_REPS, "10")
        typeInto(TAG_WEIGHT, "20")
        tapTag(TAG_ADD_SET)
        displayed("10 × 20 кг")

        // Правка: поле показывает хранимый вес, без вычета тренажёра.
        tapText("10 × 20 кг")
        displayed("Правка подхода")
        fieldHas(TAG_EDIT_WEIGHT, "20")
        tapTag(TAG_EDIT_CANCEL)

        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)
    }

    /** f6. Смена веса тренажёра в карточке: записанные подходы хранят прежний тренажёр. */
    @Test
    fun f6_changeMachineWeightKeepsRecordedSets() {
        tapTab("Мышцы")
        openArea("Спина")
        tapTag(TAG_ADD_EXERCISE_MUSCLES)
        displayed("Новое упражнение")
        typeInto(TAG_FORM_NAME, "Жим ногами с весом")
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        tapText("Большая круглая")
        typeInto(TAG_FORM_MACHINE_WEIGHT, "60")
        tapTag(TAG_SAVE)
        displayed("Жим ногами с весом")

        tapTab("Тренировка")
        startSession()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим ногами с весом")
        typeInto(TAG_REPS, "10")
        typeInto(TAG_WEIGHT, "20")
        tapTag(TAG_ADD_SET)
        displayed("10 × 60+20 кг")
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        // Смена веса тренажёра в карточке упражнения: 60 → 80.
        tapTab("Мышцы")
        openArea("Спина")
        tapText("Жим ногами с весом")
        displayed("← Мышцы")
        tapTag(TAG_EDIT)
        fieldHas(TAG_FORM_MACHINE_WEIGHT, "60")
        typeInto(TAG_FORM_MACHINE_WEIGHT, "80")
        tapTag(TAG_SAVE)
        displayed("Вес тренажёра: 80 кг")

        // Записанный подход хранит прежний тренажёр: чип и тоннаж не изменились.
        // С карточки возвращаемся в список, как в d4/e5: тап по табу идёт с таб-панели.
        tapTag(TAG_CARD_BACK)
        tapTab("Журнал")
        compose.waitUntil(30_000) { compose.onAllNodesWithTag(TAG_ROW).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayed("10 × 60+20 кг")
        displayedInLabel("800 кг")
        tapTag(TAG_JOURNAL_BACK)
        // В стек этого сценария добавлен таб «Мышцы»: выход на A1 — тапом по табу.
        tapTab("Тренировка")
        displayed("Начать тренировку")
    }
}