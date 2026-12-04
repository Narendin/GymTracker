package com.gymtracker

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import com.gymtracker.ui.crop.TAG_CROP_CONFIRM
import com.gymtracker.ui.crop.TAG_CROP_FRAME
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.exercise.TAG_ADD_PRIMARY
import com.gymtracker.ui.exercise.TAG_ADD_SECONDARY
import com.gymtracker.ui.exercise.TAG_CARD_BACK
import com.gymtracker.ui.exercise.TAG_CARD_HISTORY_ROW
import com.gymtracker.ui.exercise.TAG_CARD_NAME
import com.gymtracker.ui.exercise.TAG_CARD_PHOTO
import com.gymtracker.ui.exercise.TAG_DELETE
import com.gymtracker.ui.exercise.TAG_DELETE_CANCEL
import com.gymtracker.ui.exercise.TAG_DELETE_CONFIRM
import com.gymtracker.ui.exercise.TAG_EDIT
import com.gymtracker.ui.exercise.TAG_FORM_CHIP
import com.gymtracker.ui.exercise.TAG_FORM_NAME
import com.gymtracker.ui.exercise.TAG_FORM_PHOTO
import com.gymtracker.ui.exercise.TAG_PICKER_ROW
import com.gymtracker.ui.exercise.TAG_SAVE
import com.gymtracker.ui.exercise.TAG_SHEET_DELETE_PHOTO
import com.gymtracker.ui.exercise.TAG_SHEET_GALLERY
import com.gymtracker.ui.history.TAG_JOURNAL_BACK
import com.gymtracker.ui.history.TAG_ROW
import com.gymtracker.ui.muscles.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE as TAG_WORKOUT_ADD
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_FINISH_CONFIRM
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_NOSETS_CONTINUE
import com.gymtracker.ui.workout.TAG_START
import com.gymtracker.ui.muscles.TAG_EYE
import com.gymtracker.ui.muscles.TAG_HIDDEN_HEADER
import com.gymtracker.ui.muscles.TAG_MUSCLE
import com.gymtracker.ui.muscles.TAG_MUSCLE_ALL
import com.gymtracker.ui.muscles.TAG_MUSCLE_ROW
import com.gymtracker.ui.workout.TAG_REPS
import com.gymtracker.ui.workout.TAG_TOTAL
import com.gymtracker.ui.workout.TAG_WEIGHT
import org.junit.Assert.assertEquals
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
        tapTag(TAG_START)
        tapTag(TAG_WORKOUT_ADD)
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
        tapTag(TAG_JOURNAL_BACK)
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
        tapTag(TAG_DELETE_CANCEL)
        displayed("← Мышцы")

        tapTag(TAG_DELETE)
        displayed("Удалить упражнение?")
        tapTag(TAG_DELETE_CONFIRM)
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

        // «+ добавить» в основных: лист мышц по алфавиту, тап добавляет чип.
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        // Лист не прокручивается: берём мышцу из видимой части списка.
        tapText("Бицепс бедра")
        countTag(TAG_FORM_CHIP, 2)
        displayed("Бицепс бедра")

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
        displayed("Бицепс бедра")
        displayed("Грудь")
        displayed("История упражнения")
        countTag(TAG_CARD_HISTORY_ROW, 0)

        // Возврат на верхний экран (A1).
        tapTag(TAG_CARD_BACK)
        displayed("Мышцы")
        device.pressBack()
        displayed("Начать тренировку")
    }

    /** h8. Упражнение без веса: чип по повторам, поле «Вес» отсутствует, тоннаж 0. */
    @Test
    fun h8_bodyweightExerciseChipAndNoWeightField() {
        tapTag(TAG_START)
        tapTag(TAG_WORKOUT_ADD)
        pickExercise("Подтягивания")

        // Поле «Вес» отсутствует — только «Повторы».
        compose.onNodeWithTag(TAG_WEIGHT).assertDoesNotExist()
        compose.onNodeWithTag(TAG_REPS).assertIsDisplayed()

        typeInto(TAG_REPS, "12")
        tapTag(TAG_ADD_SET)
        displayed("12 повт.")

        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        // Тоннаж: упражнения без веса дают 0 — тренировка показывает 0 кг.
        tapTab("Журнал")
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayed("← Журнал")
        displayed("12 повт.")
        displayedInLabel("0 кг")

        tapTag(TAG_JOURNAL_BACK)
        device.pressBack()
        displayed("Начать тренировку")
    }

    /** i9. Баблы в истории карточки: чипы переносятся на новую строку целиком. */
    @Test
    fun i9_historyChipsWrapInCard() {
        startSession()
        tapTag(TAG_WORKOUT_ADD)
        pickExercise("Жим штанги лёжа")

        // Шесть широких подходов — чипы не влезают в один ряд.
        repeat(6) {
            typeInto(TAG_REPS, "12")
            typeInto(TAG_WEIGHT, "120")
            tapTag(TAG_ADD_SET)
        }
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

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

    /** j10. Алфавитный порядок мышц в форме: лист по алфавиту, чипы по алфавиту, повторный вход не меняет порядок. */
    @Test
    fun j10_musclesAlphabeticalInForm() {
        // Конец i9 — экран A1 «Тренировка»: карточка закрыта (факт из дампа дерева).
        tapTab("Мышцы")
        // Сброс выбора мышцы (после f6 выбрана «Большая круглая»): с «Все» форма
        // открывается пустой, лист показывает весь каталог по алфавиту.
        tapText("Все")

        // Открытая область — «Спина»: четыре строки, кнопка «Добавить упражнение» видна под ними.
        openArea("Спина")
        tapTag(TAG_ADD_EXERCISE)
        displayed("Новое упражнение")

        // Лист основных мышц: первые строки по русскому алфавиту.
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        compose.waitUntil(30_000) { textsOf(TAG_PICKER_ROW).size >= 4 }
        assertEquals(
            listOf("Бицепс", "Бицепс бедра", "Большая круглая", "Грудь"),
            textsOf(TAG_PICKER_ROW).take(4),
        )
        tapTagIndex(TAG_PICKER_ROW, 3)
        countTag(TAG_FORM_CHIP, 1)

        // Лист фильтрается: выбранная «Грудь» исчезла, порядок остался алфавитным.
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        compose.waitUntil(30_000) { textsOf(TAG_PICKER_ROW).size >= 3 }
        assertEquals(
            listOf("Бицепс", "Бицепс бедра", "Большая круглая"),
            textsOf(TAG_PICKER_ROW).take(3),
        )
        tapTagIndex(TAG_PICKER_ROW, 0)
        // Порядок чипов — алфавитный: «Грудь» добавлена раньше, «Бицепс» стоит первой.
        assertEquals(listOf("Бицепс", "Грудь"), textsOf(TAG_FORM_CHIP))

        // Лист вторичных мышц: лист исключает уже выбранные вторичные, порядок алфавитный.
        tapTag(TAG_ADD_SECONDARY)
        displayed("Вторичная мышца")
        compose.waitUntil(30_000) { textsOf(TAG_PICKER_ROW).size >= 3 }
        assertEquals(
            listOf("Бицепс", "Бицепс бедра", "Большая круглая"),
            textsOf(TAG_PICKER_ROW).take(3),
        )
        tapTagIndex(TAG_PICKER_ROW, 1)

        typeInto(TAG_FORM_NAME, "Разведение в сторону")
        tapTag(TAG_SAVE)
        displayed("Мышцы")

        // C3c: повторный вход через карточку — порядок чипов тот же.
        openAreaHeader(0)
        tapText("Разведение в сторону")
        displayed("← Мышцы")
        tapTag(TAG_EDIT)
        displayed("Редактировать упражнение")
        // Секции чипов: основные по алфавиту, затем вторичные; порядок не зависит
        // от порядка добавления («Грудь» выбрана раньше, стоит после «Бицепс»).
        // Форма правки грузится из Room в корутине — ждём полной формы.
        compose.waitUntil(30_000) {
            textsOf(TAG_FORM_CHIP) == listOf("Бицепс", "Грудь", "Бицепс бедра")
        }
        assertEquals(listOf("Бицепс", "Грудь", "Бицепс бедра"), textsOf(TAG_FORM_CHIP))
        tapTag(TAG_SAVE)
        displayed("← Мышцы")
        tapTag(TAG_CARD_BACK)
        displayed("Мышцы")
    }

    /** k11. Фото карточки read-only: тап по фото не открывает лист, «+» нет; правка — только через карандаш формы. */
    @Test
    fun k11_cardPhotoReadOnly() {
        // Каждый тест стартует с экрана A1. Первая строка первой области
        // («Грудь») — упражнение без фото: тап по строке открывает карточку,
        // имя карточки читается из заголовка и сверяется с полем формы.
        tapTab("Мышцы")
        openAreaHeader(0)
        tapTagIndex(TAG_MUSCLE_ROW, 0)
        displayed("История упражнения")
        displayed("← Мышцы")
        val name = textsOf(TAG_CARD_NAME).first()
        // Карточка без фото: заглушка, узла фото с описанием нет.
        photoAbsent()

        // Фото в карточке: заглушка не кликабельна, лист правки и просмотр не открываются.
        tapTagCenter(TAG_CARD_PHOTO)
        absent("Снять фото камерой")
        viewerGone()

        // Карандаш открывает форму правки — правка фото только там.
        tapTag(TAG_EDIT)
        displayed("Редактировать упражнение")
        fieldHas(TAG_FORM_NAME, name)
        tapTag(TAG_FORM_PHOTO)
        displayed("Снять фото камерой")
        displayed("Выбрать из галереи")
        // Фото нет: строка «Удалить фото» в листе отсутствует.
        countTag(TAG_SHEET_DELETE_PHOTO, 0)

        tapTag(TAG_SHEET_GALLERY)
        pickFromGallery("gym_form_1.png")
        // Галерея ведёт на кадрирование: галочка сохраняет вырез в форму.
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_CROP_FRAME).isDisplayed() }
        tapTag(TAG_CROP_CONFIRM)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
        photoPresent()
        // Лист фото открываем заново: при наличии фото появилась строка «Удалить фото».
        tapTag(TAG_FORM_PHOTO)
        countTag(TAG_SHEET_DELETE_PHOTO, 1)
        deletePickedPhoto()
        device.pressBack()
        textGone("Снять фото камерой")

        tapTag(TAG_SAVE)
        displayed("← Мышцы")
        // Карточка показывает сохранённый снимок.
        photoPresent()

        // Тап по фото открывает полноэкранный просмотр (без правки); свайп вверх закрывает.
        tapTag(TAG_CARD_PHOTO)
        viewerShown()
        swipeUp()
        viewerGone()

        // Тап по фото, «назад» телефона закрывает просмотр.
        tapTag(TAG_CARD_PHOTO)
        viewerShown()
        device.pressBack()
        viewerGone()

        tapTag(TAG_CARD_BACK)
        displayed("Мышцы")
    }

    /** l12. Создание упражнения со снимком: лист фото в форме C2, карточка новой записи показывает снимок. */
    @Test
    fun l12_createWithPhoto() {
        // Каждый тест стартует с экрана A1; область «Спина» маленькая —
        // кнопка «Добавить упражнение» под её строками видна.
        tapTab("Мышцы")
        openArea("Спина")
        tapTag(TAG_ADD_EXERCISE)
        displayed("Новое упражнение")
        photoAbsent()
        tapTag(TAG_FORM_PHOTO)
        displayed("Выбрать из галереи")
        tapTag(TAG_SHEET_GALLERY)
        pickFromGallery("gym_form_2.png")
        // Галерея ведёт на кадрирование: галочка сохраняет вырез в форму.
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_CROP_FRAME).isDisplayed() }
        tapTag(TAG_CROP_CONFIRM)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
        photoPresent()
        // Лист фото открываем заново: при наличии фото появилась строка «Удалить фото».
        tapTag(TAG_FORM_PHOTO)
        countTag(TAG_SHEET_DELETE_PHOTO, 1)
        deletePickedPhoto()
        device.pressBack()
        textGone("Снять фото камерой")

        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        tapTagIndex(TAG_PICKER_ROW, 0)
        typeInto(TAG_FORM_NAME, "Разведение с канатом")
        tapTag(TAG_SAVE)
        displayed("Мышцы")

        // Новая запись в области «Руки» («Бицепс» — первая по алфавиту): карточка со снимком.
        // Строки области имеют тег; индекс созданного упражнения берётся из самого списка.
        openArea("Руки")
        val idx = textsOf(TAG_MUSCLE_ROW).indexOf("Разведение с канатом")
        if (idx < 0) fail("Созданное упражнение не в списке области «Руки»")
        tapTagIndex(TAG_MUSCLE_ROW, idx)
        displayed("История упражнения")
        photoPresent()
        tapTag(TAG_CARD_BACK)
        displayed("Мышцы")
    }

    /** Тексты узлов с тегом в порядке дерева (видимые элементы). */
    private fun textsOf(tag: String): List<String> =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().map {
            it.config[SemanticsProperties.Text].joinToString()
        }
}

