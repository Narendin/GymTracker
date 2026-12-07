package com.gymtracker

import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymtracker.data.Exercise
import com.gymtracker.data.ExerciseType
import com.gymtracker.data.GymDatabase
import com.gymtracker.ui.exercise.TAG_ADD_PRIMARY
import com.gymtracker.ui.exercise.TAG_CARD_BACK
import com.gymtracker.ui.exercise.TAG_EDIT
import com.gymtracker.ui.exercise.TAG_FORM_BACK
import com.gymtracker.ui.exercise.TAG_FORM_CHIP
import com.gymtracker.ui.exercise.TAG_FORM_NAME
import com.gymtracker.ui.exercise.TAG_LEAVE_CANCEL
import com.gymtracker.ui.exercise.TAG_LEAVE_DISCARD
import com.gymtracker.ui.exercise.TAG_LEAVE_MESSAGE
import com.gymtracker.ui.exercise.TAG_PICKER_ROW
import com.gymtracker.ui.exercise.TAG_SAVE
import com.gymtracker.ui.muscles.TAG_ADD_EXERCISE
import com.gymtracker.ui.muscles.TAG_EYE
import com.gymtracker.ui.muscles.TAG_NO_MUSCLE_HEADER
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE as TAG_WORKOUT_ADD
import com.gymtracker.ui.workout.TAG_BACK as TAG_PICKER_BACK
import com.gymtracker.ui.workout.TAG_PICK_ROW
import com.gymtracker.ui.workout.TAG_SEARCH
import com.gymtracker.ui.workout.TAG_START
import kotlinx.coroutines.runBlocking
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Обязательные поля формы упражнения и блок «Не задано»: создание и сохранение
 * без основной мышцы блокируются с сообщением снизу, выход из формы с
 * несохранёнными изменениями подтверждается, упражнение без основной мышцы
 * живёт только в блоке «Не задано» экрана «Мышцы» и не попадает в выбор
 * тренировки (A4).
 *
 * Файл самодостаточен: база очищается перед классом; упражнение без основной
 * мышцы в базу кладётся вторым соединением Room (через интерфейс оно больше не
 * создаётся — это данные прошлых версий).
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class ExerciseValidationTest : FlowTestBase() {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db by lazy { GymDatabase.get(context) }

    /** a1. Создание без основной мышцы блокируется: сообщение снизу, форма остаётся. */
    @Test
    fun a1_createWithoutPrimaryBlocked() {
        tapTab("Мышцы")
        openArea("Спина")
        // Упражнений без основной мышцы в посеве нет: блок «Не задано» скрыт.
        countTag(TAG_NO_MUSCLE_HEADER, 0)

        tapTag(TAG_ADD_EXERCISE)
        displayed("Новое упражнение")
        // Режим «Все»: основная мышца не предвыбрана.
        countTag(TAG_FORM_CHIP, 0)

        typeInto(TAG_FORM_NAME, "Тяга без мышц")
        tapTag(TAG_SAVE)
        // Сохранение отклонено: сообщение в snackbar, форма открыта.
        displayed("Выберите хотя бы одну основную мышцу")
        displayed("Новое упражнение")

        // С основной мышцей сохранение проходит; snackbar ошибки успевает исчезнуть,
        // иначе он перекрывает кнопку «Сохранить» внизу экрана.
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        tapTagIndex(TAG_PICKER_ROW, 0)
        countTag(TAG_FORM_CHIP, 1)
        textGone("Выберите хотя бы одну основную мышцу")
        tapTag(TAG_SAVE)
        displayed("Мышцы")
    }

    /** b2. Выход из правки с несохранёнными изменениями: диалог, отмена и отбрасывание. */
    @Test
    fun b2_editExitWithUnsavedChanges() {
        tapTab("Мышцы")
        openArea("Спина")
        tapText("Тяга верхнего блока")
        displayed("← Мышцы")
        tapTag(TAG_EDIT)
        displayed("Редактировать упражнение")
        typeInto(TAG_FORM_NAME, "Изменённое название")

        // Выход с несохранёнными изменениями — диалог подтверждения.
        tapTag(TAG_FORM_BACK)
        displayed("Выйти без сохранения?")
        tagHas(TAG_LEAVE_MESSAGE, "Изменения формы не сохранены.")

        // «Отмена» возвращает в форму: правка на месте.
        tapTag(TAG_LEAVE_CANCEL)
        textGone("Выйти без сохранения?")
        fieldHas(TAG_FORM_NAME, "Изменённое название")

        // «Выйти без сохранения» отбрасывает изменения: карточка со старым названием.
        tapTag(TAG_FORM_BACK)
        displayed("Выйти без сохранения?")
        tapTag(TAG_LEAVE_DISCARD)
        displayed("← Мышцы")
        displayed("Тяга верхнего блока")
        tapTag(TAG_CARD_BACK)
        displayed("Мышцы")
    }

    /** c3. Блок «Не задано» и исключение из выбора тренировки (A4). */
    @Test
    fun c3_noMuscleBlockAndA4Exclusion() {
        // Данные прошлых версий: упражнение без связи PRIMARY.
        runBlocking {
            db.catalogDao().insertExercise(
                Exercise(name = "Без основной мышцы", type = ExerciseType.CUSTOM),
            )
        }

        tapTab("Мышцы")
        openArea("Спина")
        // Вставка шла вторым соединением Room: трекер инвалидации приложения его
        // не видит. Запись через UI (глаз) обновляет таблицу exercise и потоки
        // экрана перезапускаются — блок появляется.
        tapTagIndex(TAG_EYE, 0)
        tapTagIndex(TAG_EYE, 0)
        // Блок виден, когда такое упражнение есть; свёрнут по умолчанию.
        countTag(TAG_NO_MUSCLE_HEADER, 1)
        displayed("Не задано")
        tapTag(TAG_NO_MUSCLE_HEADER)
        displayed("Без основной мышцы")
        // Строка блока кликабельна: карточка открывается.
        tapText("Без основной мышцы")
        displayed("← Мышцы")
        tapTag(TAG_CARD_BACK)
        displayed("Мышцы")

        // A4: в выборе упражнения его нет ни по названию, ни по мышцам.
        tapTab("Тренировка")
        startSession()
        tapTag(TAG_WORKOUT_ADD)
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_SEARCH).isDisplayed() }

        // Поиск работает: упражнение с основной мышцей находится.
        compose.onNodeWithTag(TAG_SEARCH).performTextClearance()
        compose.onNodeWithTag(TAG_SEARCH).performTextInput("Тяга верхнего блока")
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(TAG_PICK_ROW).fetchSemanticsNodes().isNotEmpty()
        }

        // Упражнения без основной мышцы в списке нет.
        compose.onNodeWithTag(TAG_SEARCH).performTextClearance()
        compose.onNodeWithTag(TAG_SEARCH).performTextInput("Без основной")
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(TAG_PICK_ROW).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag(TAG_SEARCH).performTextClearance()
        compose.onNodeWithTag(TAG_SEARCH).performTextInput("Бицепс")
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(TAG_PICK_ROW).fetchSemanticsNodes().isNotEmpty()
        }

        tapTag(TAG_PICKER_BACK)
    }
}