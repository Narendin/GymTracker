package com.gymtracker

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymtracker.ui.history.TAG_CREATE_TEMPLATE
import com.gymtracker.ui.history.TAG_JOURNAL_BACK
import com.gymtracker.ui.history.TAG_ROW
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_BACK
import com.gymtracker.ui.workout.TAG_EDITOR_ADD
import com.gymtracker.ui.workout.TAG_EDITOR_BACK
import com.gymtracker.ui.workout.TAG_EDITOR_TITLE
import com.gymtracker.ui.workout.TAG_EDITOR_ROW
import com.gymtracker.ui.workout.TAG_EDITOR_ROW_DELETE
import com.gymtracker.ui.workout.TAG_DRAG_HANDLE
import com.gymtracker.ui.workout.TAG_FINISH_CONFIRM
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_MESSAGE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_PLANNED_ADD
import com.gymtracker.ui.workout.TAG_PLANNED_BLOCK
import com.gymtracker.ui.workout.TAG_PLANNED_DELETE
import com.gymtracker.ui.workout.TAG_PLANNED_START
import com.gymtracker.ui.workout.TAG_RENAME_FIELD
import com.gymtracker.ui.workout.TAG_SEARCH
import com.gymtracker.ui.workout.TAG_RENAME_SAVE
import com.gymtracker.ui.workout.TAG_REST_TIMER
import com.gymtracker.ui.workout.TAG_START
import com.gymtracker.ui.workout.TAG_START_PLAIN
import com.gymtracker.ui.workout.TAG_START_SHEET
import com.gymtracker.ui.workout.TAG_START_TEMPLATE
import com.gymtracker.ui.workout.TAG_TEMPLATE_ACTIONS
import com.gymtracker.ui.workout.TAG_TEMPLATE_BACK
import com.gymtracker.ui.workout.TAG_TEMPLATE_CREATE
import com.gymtracker.ui.workout.TAG_TEMPLATE_DELETE_CONFIRM
import com.gymtracker.ui.workout.TAG_TEMPLATE_ROW
import com.gymtracker.ui.workout.TAG_TEMPLATES
import com.gymtracker.ui.workout.TAG_ACTION_COPY
import com.gymtracker.ui.workout.TAG_ACTION_DELETE
import com.gymtracker.ui.workout.TAG_ACTION_RENAME
import com.gymtracker.ui.workout.TAG_REPS
import com.gymtracker.ui.workout.TAG_WEIGHT
import com.gymtracker.util.plannedFinishText
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Шаблоны тренировок: список, создание, переименование, копирование, удаление,
 * запуск тренировки по шаблону с плановыми блоками, шаблон из записи журнала
 * и плановые упражнения в тренировке, запущенной без шаблона.
 *
 * Файл самодостаточен: база очищается перед классом, шаблоны и тренировки
 * создаются внутри файла, методы идут по нарастанию имён.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class TemplatesFlowTest : FlowTestBase() {

    /** a1. Без шаблонов: строка «Шаблоны» открывает пустой список, создание и счётчик. */
    @Test
    fun a1_createFromEmptyList() {
        counterValue(TAG_TEMPLATES, "0")
        // Шаблонов нет — тренировка начинается сразу, лист не показывается.
        startSession()
        // Пустая сессия завершается без записи.
        tapTag(TAG_FINISH_WORKOUT)
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(TAG_REST_TIMER).fetchSemanticsNodes().isEmpty()
        }

        // Строка кликабельна и при числе 0: пустой список с кнопкой создания.
        tapTag(TAG_TEMPLATES)
        displayed("Пока нет ни одного шаблона.")
        tapTag(TAG_TEMPLATE_CREATE)
        // Созданный шаблон открыт в редакторе: поле названия заполнено именем по умолчанию.
        fieldHas(TAG_EDITOR_TITLE, "Новый шаблон")
        displayed("Новый шаблон")
        displayed("0 упражнений")

        // Два упражнения в шаблон: подзаголовок и строка списка.
        tapTag(TAG_EDITOR_ADD)
        pickExercise("Жим штанги лёжа")
        tapTag(TAG_EDITOR_ADD)
        pickExercise("Подтягивания")
        displayed("2 упражнения")
        tapTag(TAG_EDITOR_BACK)
        // Название строки списка и кнопка «Новый шаблон» дают два узла с этим текстом.
        displayedInLabel("Новый шаблон")
        displayed("2 упражнения")
        tapTag(TAG_TEMPLATE_BACK)
        counterValue(TAG_TEMPLATES, "1")
    }

    /** b2. Карандаш строки: лист действий, переименование и копирование. */
    @Test
    fun b2_renameAndCopy() {
        tapTag(TAG_TEMPLATES)
        // Карандаш — внутри кликабельной строки: тап по неразбитому дереву.
        tapTagUnmerged(TAG_TEMPLATE_ACTIONS, 0)
        displayed("Новый шаблон · 2 упражнения")
        tapTag(TAG_ACTION_RENAME)
        fieldHas(TAG_RENAME_FIELD, "Новый шаблон")
        typeInto(TAG_RENAME_FIELD, "Грудь и трицепс")
        tapTag(TAG_RENAME_SAVE)
        displayed("Грудь и трицепс")

        // Копия: «Название Копия» с тем же числом упражнений.
        tapTagUnmerged(TAG_TEMPLATE_ACTIONS, 0)
        tapTag(TAG_ACTION_COPY)
        displayed("Грудь и трицепс Копия")
        compose.onAllNodesWithTag(TAG_TEMPLATE_ROW).assertCountEquals(2)
        // Счётчик на A1: список закрывают и проверяют строку «Шаблоны».
        tapTag(TAG_TEMPLATE_BACK)
        counterValue(TAG_TEMPLATES, "2")
    }

    /** c3. Удаление копии — подтверждение с названием и числом упражнений. */
    @Test
    fun c3_deleteCopyWithConfirm() {
        tapTag(TAG_TEMPLATES)
        // Прокрутка к строке: pencil находится в строке, прокручиваем список к ней.
        compose.onNodeWithText("Грудь и трицепс Копия").performScrollTo()
        tapTagUnmerged(TAG_TEMPLATE_ACTIONS, 1)
        displayed("Грудь и трицепс Копия · 2 упражнения")
        tapTag(TAG_ACTION_DELETE)
        displayed("Удалить шаблон?")
        tapTag(TAG_TEMPLATE_DELETE_CONFIRM)
        countTag(TAG_TEMPLATE_ROW, 1)
        tapTag(TAG_TEMPLATE_BACK)
        counterValue(TAG_TEMPLATES, "1")
    }

    /** d4. Запуск по шаблону: лист старта и плановые блоки по строкам шаблона. */
    @Test
    fun d4_startFromTemplateMakesPlannedBlocks() {
        tapTag(TAG_START)
        displayed("Без шаблона")
        displayed("Грудь и трицепс · 2 упражнения")
        tapTagIndex(TAG_START_TEMPLATE, 0)
        // Плановые блоки полупрозрачные, под ними пунктирная строка добавления.
        countTag(TAG_PLANNED_BLOCK, 2)
        displayed("Плановое упражнение")
        displayed("Жим штанги лёжа")
        displayed("Подтягивания")
    }

    /** e5. Фокус плановой строки: «Начать упражнение» делает блок активным. */
    @Test
    fun e5_focusPlannedStartsExercise() {
        tapTagIndex(TAG_PLANNED_BLOCK, 0)
        unmergedVisible(TAG_PLANNED_START)
        tapTagUnmerged(TAG_PLANNED_START)
        // Начатый блок активен и раскрыт: поля и кнопки.
        unmergedVisible(TAG_ADD_SET)
        typeInto(TAG_WEIGHT, "50")
        typeInto(TAG_REPS, "8")
        tapTag(TAG_ADD_SET)
        displayed("8 × 50 кг")
        // Подзаголовок считает только начатые упражнения.
        displayedInLabel("1 упражнение")
        // Остался один плановый блок.
        countTag(TAG_PLANNED_BLOCK, 1)
    }

    /** f6. Завершение с плановым блоком: текст со склонением, плановый не попадает в журнал. */
    @Test
    fun f6_finishRemovesPlannedFromJournal() {
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        // Текст диалога проверяется целиком по тегу, со склонением числа.
        tagHas(TAG_FINISH_MESSAGE, plannedFinishText(1))
        tapTag(TAG_FINISH_CONFIRM)

        tapTab("Журнал")
        // Строка журнала появляется после записи: ждём ровно одну, затем открываем её.
        countTag(TAG_ROW, 1)
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayedInLabel("1 упражнение")
        // Плановое упражнение в запись не попало.
        compose.waitUntil(30_000) {
            compose.onAllNodesWithText("Подтягивания").fetchSemanticsNodes().isEmpty()
        }
        tapTag(TAG_JOURNAL_BACK)
    }

    /** g7. Плановое добавляется пунктирной строкой и снимается фокусом; диалог со склонением. */
    @Test
    fun g7_plannedAddAndRemove() {
        tapTab("Тренировка")
        tapTag(TAG_START)
        tapTagIndex(TAG_START_TEMPLATE, 0)
        countTag(TAG_PLANNED_BLOCK, 2)

        tapTag(TAG_PLANNED_ADD)
        pickExercise("Подъём гантелей на бицепс")
        countTag(TAG_PLANNED_BLOCK, 3)

        // «Удалить» в фокусе убирает блок из сессии, шаблон не меняется.
        tapTagIndex(TAG_PLANNED_BLOCK, 0)
        unmergedVisible(TAG_PLANNED_DELETE)
        tapTagUnmerged(TAG_PLANNED_DELETE)
        countTag(TAG_PLANNED_BLOCK, 2)

        tapTag(TAG_FINISH_WORKOUT)
        tagHas(TAG_FINISH_MESSAGE, plannedFinishText(2))
        tapTag(TAG_FINISH_CONFIRM)
        // Ни одно упражнение не начато — записи в журнале не появилось.
        tapTab("Журнал")
        countTag(TAG_ROW, 1)
        tapTab("Тренировка")
    }

    /** h8. Лист выбора для шаблона: упражнения шаблона помечены «План». */
    @Test
    fun h8_planChipMarksTemplateExercises() {
        tapTag(TAG_TEMPLATES)
        tapTagIndex(TAG_TEMPLATE_ROW, 0)
        tapTag(TAG_EDITOR_ADD)
        // Чип «План» у упражнений шаблона: лист фильтруем поиском, чтобы строка стала видимой.
        typeInto(TAG_SEARCH, "Жим штанги лёжа")
        countText("План", 1)
        typeInto(TAG_SEARCH, "Подтягивания")
        countText("План", 1)
        tapTag(TAG_BACK)
        tapTag(TAG_EDITOR_BACK)
        tapTag(TAG_TEMPLATE_BACK)
    }

    /** i9. Переставляние ручкой «≡»: новый порядок строки и подзаголовок. */
    @Test
    fun i9_dragReordersRows() {
        tapTag(TAG_TEMPLATES)
        tapTagIndex(TAG_TEMPLATE_ROW, 0)
        nameAbove("Жим штанги лёжа", "Подтягивания")
        dragHandleDown(0)
        nameAbove("Подтягивания", "Жим штанги лёжа")
        tapTag(TAG_EDITOR_BACK)
        tapTag(TAG_TEMPLATE_BACK)
    }

    /** j10. Шаблон из тренировки: название — дата тренировки, состав из блоков. */
    @Test
    fun j10_templateFromWorkout() {
        startSessionPlain()
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Жим штанги лёжа")
        typeInto(TAG_WEIGHT, "60")
        typeInto(TAG_REPS, "8")
        tapTag(TAG_ADD_SET)
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Тяга горизонтального блока сидя")
        typeInto(TAG_WEIGHT, "40")
        typeInto(TAG_REPS, "10")
        tapTag(TAG_ADD_SET)
        tapTag(TAG_FINISH_EXERCISE)
        tapTag(TAG_FINISH_WORKOUT)
        tapTag(TAG_FINISH_CONFIRM)

        tapTab("Журнал")
        // В журнале две записи (f6 и эта тренировка): ждём обе, затем открываем свежую.
        countTag(TAG_ROW, 2)
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        tapTag(TAG_CREATE_TEMPLATE)
        // Сообщение без даты и сразу открытый редактор созданного шаблона.
        displayedInLabel("Шаблон создан")
        fieldHas(TAG_EDITOR_TITLE, todayFull())
        displayed("2 упражнения")
        tapTag(TAG_EDITOR_BACK)
        tapTag(TAG_JOURNAL_BACK)

        tapTab("Тренировка")
        counterValue(TAG_TEMPLATES, "2")
        tapTag(TAG_TEMPLATES)
        displayed(todayFull())
        countTag(TAG_TEMPLATE_ROW, 2)
        // Число упражнений в обеих строках: «2 упражнения» встречается дважды.
        countText("2 упражнения", 2)
        tapTag(TAG_TEMPLATE_BACK)
    }

    /** k11. Название правится прямо в редакторе: правка сохраняется сразу, кнопки «Сохранить» нет. */
    @Test
    fun k11_titleInEditor() {
        tapTag(TAG_TEMPLATES)
        // Строка списка открывает редактор; тап по первой строке — ряд одинаковых элементов.
        tapTagIndex(TAG_TEMPLATE_ROW, 0)
        typeInto(TAG_EDITOR_TITLE, "Ноги и пресс")
        fieldHas(TAG_EDITOR_TITLE, "Ноги и пресс")
        // Правка сохранена сразу: после возврата строка списка уже с новым именем.
        tapTag(TAG_EDITOR_BACK)
        displayedInLabel("Ноги и пресс")
        tapTag(TAG_TEMPLATE_BACK)
        counterValue(TAG_TEMPLATES, "2")
    }

    /** l12. «Без шаблона» закрывает лист: после завершения пустой тренировки лист не показывается. */
    @Test
    fun l12_plainStartClosesSheet() {
        tapTag(TAG_START)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_START_SHEET).fetchSemanticsNodes().isNotEmpty()
        }
        tapTag(TAG_START_PLAIN)
        compose.waitUntil(30_000) { compose.onNodeWithTag(TAG_REST_TIMER).isDisplayed() }

        // Пустая сессия: подтверждение не нужно, записи в журнале нет.
        tapTag(TAG_FINISH_WORKOUT)
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(TAG_REST_TIMER).fetchSemanticsNodes().isEmpty()
        }
        // Лист закрыт тапом «Без шаблона»: на A1 он не появляется снова.
        countTag(TAG_START_SHEET, 0)
        displayed("Начать тренировку")
    }

    /** m13. Тренировка без шаблона: строка планового добавления видна сразу,
     *  плановое можно начать; завершение показывает диалог о невыполненном. */
    @Test
    fun m13_plannedInPlainSession() {
        tapTab("Тренировка")
        tapTag(TAG_START)
        // Шаблоны есть — открывается лист старта; выбираем «Без шаблона».
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_START_SHEET).fetchSemanticsNodes().isNotEmpty()
        }
        tapTag(TAG_START_PLAIN)
        compose.waitUntil(30_000) { compose.onNodeWithTag(TAG_REST_TIMER).isDisplayed() }

        // Пустая сессия без шаблона: строка «+ Плановое упражнение» видна сразу.
        tapTag(TAG_PLANNED_ADD)
        pickExercise("Жим штанги лёжа")
        tapTag(TAG_PLANNED_ADD)
        pickExercise("Подтягивания")
        countTag(TAG_PLANNED_BLOCK, 2)

        // Фокус плановой строки: «Начать упражнение» делает блок активным.
        tapTagIndex(TAG_PLANNED_BLOCK, 0)
        unmergedVisible(TAG_PLANNED_START)
        tapTagUnmerged(TAG_PLANNED_START)
        unmergedVisible(TAG_ADD_SET)
        typeInto(TAG_WEIGHT, "70")
        typeInto(TAG_REPS, "6")
        tapTag(TAG_ADD_SET)
        displayed("6 × 70 кг")
        tapTag(TAG_FINISH_EXERCISE)

        // Завершение с невыполненным плановым: диалог со склонением числа.
        tapTag(TAG_FINISH_WORKOUT)
        tagHas(TAG_FINISH_MESSAGE, plannedFinishText(1))
        tapTag(TAG_FINISH_CONFIRM)

        // Журнал: записи предыдущих тестов плюс эта тренировка; плановое не попало.
        tapTab("Журнал")
        countTag(TAG_ROW, 3)
        compose.onAllNodesWithTag(TAG_ROW).get(0).performClick()
        displayedInLabel("1 упражнение")
        compose.waitUntil(30_000) {
            compose.onAllNodesWithText("Подтягивания").fetchSemanticsNodes().isEmpty()
        }
        tapTag(TAG_JOURNAL_BACK)
        tapTab("Тренировка")
    }

    /** Жест за ручку «≡»: от центра i-й ручки вниз за центр соседней строки. */
    private fun dragHandleDown(index: Int) {
        val density = InstrumentationRegistry.getInstrumentation().targetContext
            .resources.displayMetrics.density
        val handles = compose.onAllNodesWithTag(TAG_DRAG_HANDLE, useUnmergedTree = true)
        val from = handles.get(index).getBoundsInRoot()
        val to = handles.get(index + 1).getBoundsInRoot()
        // Пиксели: координаты дерева в dp, умножаем на плотность экрана.
        val x = (((from.left + from.right) / 2f).value * density).toInt()
        val y1 = (((from.top + from.bottom) / 2f).value * density).toInt()
        // Ниже центра соседней строки: смещение переводит строку за неё.
        val y2 = (((to.top + to.bottom) / 2f).value * density).toInt() + (36 * density).toInt()
        device.swipe(x, y1, x, y2, 30)
    }

    /** Первая строка редактора выше второй: порядок после переставляния. */
    private fun nameAbove(first: String, second: String) {
        // Строки в LazyColumn: прокручиваем обе в область просмотра, затем сравниваем позиции.
        compose.onNodeWithText(first, useUnmergedTree = true).performScrollTo()
        compose.onNodeWithText(second, useUnmergedTree = true).performScrollTo()
        compose.waitUntil(30_000) {
            try {
                val top = compose.onNodeWithText(first, useUnmergedTree = true).getBoundsInRoot()
                val bottom = compose.onNodeWithText(second, useUnmergedTree = true).getBoundsInRoot()
                top.top < bottom.top
            } catch (_: Throwable) {
                false
            }
        }
    }
}
