package com.gymtracker

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.exercise.TAG_ADD_PRIMARY
import com.gymtracker.ui.exercise.TAG_ADD_SECONDARY
import com.gymtracker.ui.exercise.TAG_CARD_HISTORY_ROW
import com.gymtracker.ui.exercise.TAG_DELETE
import com.gymtracker.ui.exercise.TAG_EDIT
import com.gymtracker.ui.exercise.TAG_FORM_CHIP
import com.gymtracker.ui.exercise.TAG_FORM_NAME
import com.gymtracker.ui.exercise.TAG_SAVE
import com.gymtracker.ui.history.TAG_ROW
import com.gymtracker.ui.muscles.TAG_ADD_EXERCISE
import com.gymtracker.ui.muscles.TAG_EYE
import com.gymtracker.ui.muscles.TAG_HIDDEN_HEADER
import com.gymtracker.ui.muscles.TAG_MUSCLE
import com.gymtracker.ui.muscles.TAG_MUSCLE_ALL
import com.gymtracker.ui.muscles.TAG_MUSCLE_ROW
import com.gymtracker.ui.workout.TAG_REPS
import com.gymtracker.ui.workout.TAG_TOTAL
import com.gymtracker.ui.workout.TAG_WEIGHT
import org.junit.Assert.fail
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Экран «Мышцы»: аккордеоны, фильтр «Все», скрытие упражнений, карточка
 * упражнения (история, правка, мягкое удаление), форма нового упражнения,
 * упражнения без веса, перенос чипов.
 *
 * Файл самодостаточен: база очищается перед классом, тренировки создаются
 * внутри файла, методы идут по нарастанию имён.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class MusclesTest : FlowTestBase() {

    /** a1. Подготовка: тренировка с Тягой верхнего блока (10 × 0 кг) — её история нужна для карточки в e5. */
    @Test
    fun a1_workoutForCardHistory() {
        tapText("Начать тренировку")
        tapText("Добавить упражнение")
        pickExercise("Тяга верхнего блока")

        tapText("Завершить упражнение")
        displayed("Подходов нет")
        tapText("Продолжить упражнение")

        compose.waitUntil(30_000) { compose.onNodeWithTag(TAG_REPS).isDisplayed() }
        typeInto(TAG_WEIGHT, "0")
        tapText("Добавить подход")
        displayed("10 × 0 кг")

        tapText("Завершить упражнение")
        tapText("Завершить тренировку")
        tapText("Завершить")

        counterValue(TAG_TOTAL, "1")
    }

    /** b2. «Мышцы»: аккордеон, выбор мышцы, скрытие и возврат упражнения. */
    @Test
    fun b2_musclesAccordionSelectionAndHiddenExercise() {
        tapTab("Мышцы")
        displayed("Мышцы")
        // При запуске все аккордеоны свёрнуты: кнопки «Добавить упражнение» нет.
        countTag(TAG_ADD_EXERCISE, 0)

        openArea("Спина")
        countTag(TAG_MUSCLE, 3)
        // «Все» выбран по умолчанию, а не первая мышца.
        compose.onNodeWithTag(TAG_MUSCLE_ALL).assert(isSelected())
        // Упражнения всей области (основная + вторичная), без дублей, по алфавиту:
        // Пуловер, Румынская тяга и Становая тяга входят через вторичную мышцу.
        countTag(TAG_MUSCLE_ROW, 9)

        tapText("Широчайшие")
        compose.onNodeWithText("Широчайшие").assert(isSelected())
        compose.onNodeWithTag(TAG_MUSCLE_ALL).assert(isNotSelected())
        countTag(TAG_MUSCLE_ROW, 5)

        // Смена мышцы: у «Большая круглая» нет упражнений с основной ролью,
        // но есть вторичные — Пуловер, Подтягивания, Разведение гантелей в наклоне.
        tapText("Большая круглая")
        compose.onNodeWithText("Большая круглая").assert(isSelected())
        countTag(TAG_MUSCLE_ROW, 3)

        tapText("Широчайшие")
        countTag(TAG_MUSCLE_ROW, 5)

        // Иконка глаза первой строки («Подтягивания») скрывает упражнение.
        tapTagIndex(TAG_EYE, 0)
        countTag(TAG_MUSCLE_ROW, 4)
        displayed("Скрытое")
        displayed("(1)")
        countTag(TAG_HIDDEN_HEADER, 1)

        // Блок «Скрытое» свёрнут по умолчанию: тап по слову раскрывает список.
        tapTag(TAG_HIDDEN_HEADER)
        displayed("Подтягивания")
        // Скрытая строка идёт после видимых: её глаз — пятый.
        tapTagIndex(TAG_EYE, 4)
        countTag(TAG_MUSCLE_ROW, 5)
        countTag(TAG_HIDDEN_HEADER, 0)

        // Повторный тап по заголовку сворачивает область.
        tapText("Спина")
        countTag(TAG_MUSCLE, 0)
        countTag(TAG_ADD_EXERCISE, 0)
    }

    /** c3. Фильтр «Все»: выбран по умолчанию, список всей области, сохранение выбора. */
    @Test
    fun c3_allFilterShowsWholeArea() {
        tapTab("Мышцы")
        openArea("Спина")
        compose.onNodeWithTag(TAG_MUSCLE_ALL).assert(isSelected())
        // Гиперэкстензии — первая по алфавиту, в списке области, по основной мышце.
        displayed("Гиперэкстензии")

        // Тап по мышце — список фильтруется по ней.
        tapText("Широчайшие")
        compose.onNodeWithTag(TAG_MUSCLE_ALL).assert(isNotSelected())
        countTag(TAG_MUSCLE_ROW, 5)

        // Тап по «Все» — полный список области возвращается (дублей нет).
        tapTag(TAG_MUSCLE_ALL)
        compose.onNodeWithTag(TAG_MUSCLE_ALL).assert(isSelected())
        countTag(TAG_MUSCLE_ROW, 9)

        // Иконка глаза первой строки («Гиперэкстензии») скрывает упражнение;
        // заголовок «Скрытое» считает по области.
        tapTagIndex(TAG_EYE, 0)
        countTag(TAG_MUSCLE_ROW, 8)
        displayed("Скрытое")
        displayed("(1)")

        // Выбор «Все» сохраняется после возврата из карточки упражнения.
        tapText("Пуловер")
        displayed("← Мышцы")
        device.pressBack()
        displayed("Спина")
        compose.onNodeWithTag(TAG_MUSCLE_ALL).assert(isSelected())
        countTag(TAG_MUSCLE_ROW, 8)

        // Скрытое упражнение области видно в блоке «Скрытое» в режиме «Все».
        tapTag(TAG_HIDDEN_HEADER)
        displayed("Гиперэкстензии")
        // Скрытая строка идёт после видимых: её глаз — девятый.
        tapTagIndex(TAG_EYE, 8)
        countTag(TAG_MUSCLE_ROW, 9)
        countTag(TAG_HIDDEN_HEADER, 0)
    }

    /** d4. Перенос баблов: чипы переносятся на новую строку целиком, текст чипа в одну строку. */
    @Test
    fun d4_chipsWrapToNewLine() {
        tapTab("Мышцы")
        openArea("Плечи")
        compose.onNodeWithTag(TAG_MUSCLE_ALL).assert(isSelected())
        // Все чипы области видны целиком; «Задняя дельта» — второй ряд.
        displayed("Все")
        displayed("Передняя дельта")
        displayed("Средняя дельта")
        displayed("Задняя дельта")
        val allChip = compose.onNodeWithTag(TAG_MUSCLE_ALL).getBoundsInRoot()
        val rearChip = compose.onNodeWithText("Задняя дельта").getBoundsInRoot()
        if (rearChip.top <= allChip.bottom) {
            fail("Чип «Задняя дельта» не перенесён на новую строку")
        }
        // Полный список области без дублей: 16 упражнений («Шраги» — основная
        // средняя дельта), первый по алфавиту.
        countTag(TAG_MUSCLE_ROW, 16)
        displayed("Жим гантелей лёжа")

        // Тап по чипу со второй строки — фильтр по мышце (основная и вторичные).
        tapText("Задняя дельта")
        countTag(TAG_MUSCLE_ROW, 3)
        displayed("Разведение гантелей в наклоне")

        // Возврат к «Все».
        tapTag(TAG_MUSCLE_ALL)
        compose.onNodeWithTag(TAG_MUSCLE_ALL).assert(isSelected())
        countTag(TAG_MUSCLE_ROW, 16)
    }

    /** e5. Карточка упражнения: история, детали, карандаш, мягкое удаление. */
    @Test
    fun e5_exerciseCardHistoryEditAndSoftDelete() {
        tapTab("Мышцы")
        openArea("Спина")
        tapText("Широчайшие")
        countTag(TAG_MUSCLE_ROW, 5)

        tapText("Тяга верхнего блока")
        displayed("← Мышцы")
        displayed("Тяга верхнего блока")
        displayed("Фото")
        displayed("История упражнения")
        // Подход из тренировки a1.
        countTag(TAG_CARD_HISTORY_ROW, 1)
        displayed("10 × 0 кг")

        // Строка истории ведёт в детали тренировки.
        tapTag(TAG_CARD_HISTORY_ROW)
        displayed("← Журнал")
        displayed("10 × 0 кг")
        tapText("← Журнал")
        displayed("Мышцы")
        countTag(TAG_MUSCLE_ROW, 5)

        // Карандаш: форма редактирования, название уже заполнено.
        tapText("Тяга верхнего блока")
        tapTag(TAG_EDIT)
        displayed("Редактировать упражнение")
        fieldHas(TAG_FORM_NAME, "Тяга верхнего блока")
        typeInto(TAG_FORM_NAME, "Тяга блока сверху")
        tapTag(TAG_SAVE)
        // Форма редактирования открыта из карточки: сохранение возвращает на карточку.
        displayed("← Мышцы")
        displayed("Тяга блока сверху")

        // Удаление: «Отмена» оставляет карточку, «Удалить» скрывает упражнение.
        tapTag(TAG_DELETE)
        displayed("Удалить упражнение?")
        tapText("Отмена")
        displayed("← Мышцы")

        tapTag(TAG_DELETE)
        displayed("Удалить упражнение?")
        tapText("Удалить")
        // Карточка закрывается: возврат на экран «Мышцы».
        displayed("Мышцы")
        countTag(TAG_MUSCLE_ROW, 4)
    }

    /** f6. Форма нового упражнения: основная мышца из «Мышцы», «+ добавить», сохранение. */
    @Test
    fun f6_exerciseFormCreate() {
        tapTab("Мышцы")
        openArea("Спина")
        tapText("Большая круглая")
        // После e5 «Тяга верхнего блока» удалена: Пуловер, Подтягивания, Разведение гантелей в наклоне.
        countTag(TAG_MUSCLE_ROW, 3)

        tapTag(TAG_ADD_EXERCISE)
        displayed("← Мышцы")
        displayed("Новое упражнение")
        displayed("Основные мышцы")
        displayed("Вторичные мышцы")
        // Основная мышца приходит из выбранной на экране «Мышцы».
        countTag(TAG_FORM_CHIP, 1)
        displayed("Большая круглая")

        typeInto(TAG_FORM_NAME, "Тяга блока сверху")

        // «+ добавить» в основных: лист мышц, тап добавляет чип.
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        tapText("Широчайшие")
        countTag(TAG_FORM_CHIP, 2)
        displayed("Широчайшие")

        tapTag(TAG_ADD_SECONDARY)
        displayed("Вторичная мышца")
        // Лист мышц не прокручивается: берём мышцу из видимой части списка.
        tapText("Грудь")
        displayed("Грудь")

        tapTag(TAG_SAVE)
        displayed("Мышцы")
        // Упражнение создано с основной «Большая круглая» — оно в списке этой мышцы.
        countTag(TAG_MUSCLE_ROW, 4)
        displayed("Тяга блока сверху")
    }

    /** g7. Карточка созданного упражнения: мышцы из формы, история пуста. */
    @Test
    fun g7_createdExerciseCard() {
        tapTab("Мышцы")
        openArea("Спина")
        tapText("Большая круглая")
        countTag(TAG_MUSCLE_ROW, 4)

        tapText("Тяга блока сверху")
        displayed("← Мышцы")
        displayed("Тяга блока сверху")
        displayed("Большая круглая")
        displayed("Широчайшие")
        displayed("Грудь")
        displayed("История упражнения")
        countTag(TAG_CARD_HISTORY_ROW, 0)

        // Возврат на верхний экран (A1).
        tapText("← Мышцы")
        displayed("Мышцы")
        device.pressBack()
        displayed("Начать тренировку")
    }

    /** h8. Упражнение без веса: чип по повторам, поле «Вес» отсутствует, тоннаж 0. */
    @Test
    fun h8_bodyweightExerciseChipAndNoWeightField() {
        tapText("Начать тренировку")
        tapText("Добавить упражнение")
        pickExercise("Подтягивания")

        // Поле «Вес» отсутствует — только «Повторы».
        compose.onNodeWithTag(TAG_WEIGHT).assertDoesNotExist()
        compose.onNodeWithTag(TAG_REPS).assertIsDisplayed()

        typeInto(TAG_REPS, "12")
        tapText("Добавить подход")
        displayed("12 повт.")

        tapText("Завершить упражнение")
        tapText("Завершить тренировку")
        tapText("Завершить")

        // Тоннаж: упражнения без веса дают 0 — тренировка показывает 0 кг.
        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayed("← Журнал")
        displayed("12 повт.")
        displayedInLabel("0 кг")

        tapText("← Журнал")
        device.pressBack()
        displayed("Начать тренировку")
    }

    /** i9. Баблы в истории карточки: чипы переносятся на новую строку целиком. */
    @Test
    fun i9_historyChipsWrapInCard() {
        startSession()
        tapText("Добавить упражнение")
        pickExercise("Жим штанги лёжа")

        // Шесть широких подходов — чипы не влезают в один ряд.
        repeat(6) {
            typeInto(TAG_REPS, "12")
            typeInto(TAG_WEIGHT, "120")
            tapText("Добавить подход")
        }
        tapText("Завершить упражнение")
        tapText("Завершить тренировку")
        tapText("Завершить")

        // Карточка упражнения: строка истории свежая — сверху.
        tapTab("Мышцы")
        // Имя области «Грудь» совпадает с чипом мышцы — открываем по tag.
        openAreaHeader(0)
        tapText("Жим штанги лёжа")
        // Строка истории кликабельна: в объединённом дереве чипы сливаются с ней
        // в один узел. Чипы считаются в независимом дереве.
        val chipNodes = compose.onAllNodes(hasText("12 × 120 кг"), useUnmergedTree = true)
        compose.waitUntil(30_000) { chipNodes.fetchSemanticsNodes().size == 6 }
        chipNodes.assertCountEquals(6)

        // Шестой чип не влезает в первый ряд и перенесён на вторую строку.
        val first = chipNodes.get(0).getBoundsInRoot()
        val sixth = chipNodes.get(5).getBoundsInRoot()
        if (sixth.top <= first.top) {
            fail("Чип подхода в истории карточки не перенесён на новую строку")
        }
    }
}
