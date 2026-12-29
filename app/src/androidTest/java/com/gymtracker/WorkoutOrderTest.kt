package com.gymtracker

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gymtracker.ui.workout.TAG_ADD_EXERCISE
import com.gymtracker.ui.workout.TAG_ADD_SET
import com.gymtracker.ui.workout.TAG_BLOCK_ROW
import com.gymtracker.ui.workout.TAG_EDITOR_ADD
import com.gymtracker.ui.workout.TAG_EDITOR_BACK
import com.gymtracker.ui.workout.TAG_EDITOR_TITLE
import com.gymtracker.ui.workout.TAG_FINISH_CONFIRM
import com.gymtracker.ui.workout.TAG_FINISH_EXERCISE
import com.gymtracker.ui.workout.TAG_FINISH_MESSAGE
import com.gymtracker.ui.workout.TAG_FINISH_WORKOUT
import com.gymtracker.ui.workout.TAG_PLANNED_BLOCK
import com.gymtracker.ui.workout.TAG_PLANNED_START
import com.gymtracker.ui.workout.TAG_START
import com.gymtracker.ui.workout.TAG_START_SHEET
import com.gymtracker.ui.workout.TAG_START_TEMPLATE
import com.gymtracker.ui.workout.TAG_TEMPLATE_BACK
import com.gymtracker.ui.workout.TAG_TEMPLATE_CREATE
import com.gymtracker.ui.workout.TAG_TEMPLATES
import com.gymtracker.ui.workout.TAG_WEIGHT
import com.gymtracker.util.plannedFinishText
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Порядок блоков экрана тренировки: начатые и завершённые стоят в порядке
 * времени запуска, вручную добавленное упражнение занимает место своего запуска,
 * незапущенные плановые блоки — в конце по порядку шаблона.
 *
 * Файл самодостаточен: база очищается перед классом, шаблон создаётся внутри
 * файла, методы идут по нарастанию имён.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class WorkoutOrderTest : FlowTestBase() {

    /** a1. Шаблон сценария: два упражнения — Жим штанги лёжа и Подтягивания. */
    @Test
    fun a1_templateForOrderScenario() {
        counterValue(TAG_TEMPLATES, "0")
        tapTag(TAG_TEMPLATES)
        tapTag(TAG_TEMPLATE_CREATE)
        fieldHas(TAG_EDITOR_TITLE, "Новый шаблон")
        tapTag(TAG_EDITOR_ADD)
        pickExercise("Жим штанги лёжа")
        tapTag(TAG_EDITOR_ADD)
        pickExercise("Подтягивания")
        displayed("2 упражнения")
        tapTag(TAG_EDITOR_BACK)
        tapTag(TAG_TEMPLATE_BACK)
        counterValue(TAG_TEMPLATES, "1")
    }

    /** b2. Порядок по времени запуска: вручную добавленное упражнение, запущенное
     *  раньше планового, стоит над ним; незапущенный плановый блок — в конце. */
    @Test
    fun b2_blocksInStartOrder() {
        // Тренировка по шаблону: плановые — Жим штанги лёжа и Подтягивания.
        tapTag(TAG_START)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_START_SHEET).fetchSemanticsNodes().isNotEmpty()
        }
        tapTagIndex(TAG_START_TEMPLATE, 0)
        countTag(TAG_PLANNED_BLOCK, 2)

        // Вручную добавленные приседания: активны сразу — время запуска момент добавления.
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Приседания со штангой")
        typeInto(TAG_WEIGHT, "60")
        tapTag(TAG_ADD_SET)
        tapTag(TAG_FINISH_EXERCISE)

        // Плановый жим: «Начать упражнение» — запуск позже приседаний.
        tapTagIndex(TAG_PLANNED_BLOCK, 0)
        tapTagUnmerged(TAG_PLANNED_START)
        typeInto(TAG_WEIGHT, "50")
        tapTag(TAG_ADD_SET)
        tapTag(TAG_FINISH_EXERCISE)

        // Ещё одно ручное — тяга горизонтального блока: запуск самое позднее.
        tapTag(TAG_ADD_EXERCISE)
        pickExercise("Тяга горизонтального блока сидя")
        typeInto(TAG_WEIGHT, "40")
        tapTag(TAG_ADD_SET)
        tapTag(TAG_FINISH_EXERCISE)

        // Порядок начатых — по времени запуска: приседания, жим, тяга;
        // незапущенный плановый подтягивания — под ними.
        countTag(TAG_BLOCK_ROW, 3)
        countTag(TAG_PLANNED_BLOCK, 1)
        compose.waitUntil(30_000) {
            try {
                compose.onAllNodesWithTag(TAG_BLOCK_ROW).get(0).assertTextContains("Приседания со штангой")
                compose.onAllNodesWithTag(TAG_BLOCK_ROW).get(1).assertTextContains("Жим штанги лёжа")
                compose.onAllNodesWithTag(TAG_BLOCK_ROW).get(2).assertTextContains("Тяга горизонтального блока сидя")
                true
            } catch (_: Throwable) {
                false
            }
        }

        // Завершение с невыполненным плановым: диалог со склонением числа,
        // плановый блок в запись не попадает.
        tapTag(TAG_FINISH_WORKOUT)
        tagHas(TAG_FINISH_MESSAGE, plannedFinishText(1))
        tapTag(TAG_FINISH_CONFIRM)
    }
}