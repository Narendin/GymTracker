package com.gymtracker.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TemplateDao {
    @Insert
    suspend fun insertTemplate(template: WorkoutTemplate): Long

    @Query("SELECT * FROM workout_template WHERE id = :id")
    suspend fun templateByIdOnce(id: Long): WorkoutTemplate?

    @Query("SELECT name FROM workout_template WHERE id = :id")
    fun templateNameFlow(id: Long): Flow<String?>

    @Query("UPDATE workout_template SET name = :name WHERE id = :id")
    suspend fun renameTemplate(id: Long, name: String)

    @Query("DELETE FROM workout_template WHERE id = :id")
    suspend fun deleteTemplate(id: Long)

    /** Строки списка шаблонов; число упражнений считает строки с живым упражнением. */
    @Query(
        "SELECT wt.id AS id, wt.name AS name, " +
            "(SELECT COUNT(*) FROM workout_template_exercise wte " +
            "JOIN exercise e ON e.id = wte.exerciseId " +
            "WHERE wte.templateId = wt.id AND e.isDeleted = 0) AS exerciseCount " +
            "FROM workout_template wt ORDER BY wt.name"
    )
    fun templateRows(): Flow<List<TemplateRow>>

    /** A1: число шаблонов справа от строки «Шаблоны». */
    @Query("SELECT COUNT(*) FROM workout_template")
    fun countTemplates(): Flow<Int>

    /** Экспорт архива: полный снимок шаблонов одним запросом на таблицу. */
    @Query("SELECT * FROM workout_template ORDER BY id")
    suspend fun allTemplatesOnce(): List<WorkoutTemplate>

    @Query("SELECT * FROM workout_template_exercise ORDER BY id")
    suspend fun allTemplateRowsOnce(): List<WorkoutTemplateExercise>

    /** Импорт архива: очистка шаблонов перед вставкой данных архива. */
    @Query("DELETE FROM workout_template_exercise")
    suspend fun deleteAllTemplateRows()

    @Query("DELETE FROM workout_template")
    suspend fun deleteAllTemplates()

    @Insert
    suspend fun insertRow(row: WorkoutTemplateExercise): Long

    @Query("DELETE FROM workout_template_exercise WHERE id = :id")
    suspend fun deleteRow(id: Long)

    @Query("UPDATE workout_template_exercise SET orderInTemplate = :order WHERE id = :id")
    suspend fun setRowOrder(id: Long, order: Int)

    @Query("SELECT MAX(orderInTemplate) FROM workout_template_exercise WHERE templateId = :templateId")
    suspend fun maxRowOrder(templateId: Long): Int?

    /** Редактор шаблона: строки в порядке шаблона вместе с упражнением. */
    @Transaction
    @Query("SELECT * FROM workout_template_exercise WHERE templateId = :templateId ORDER BY orderInTemplate, id")
    fun rowsForTemplate(templateId: Long): Flow<List<TemplateRowWithExercise>>

    @Transaction
    @Query("SELECT * FROM workout_template_exercise WHERE templateId = :templateId ORDER BY orderInTemplate, id")
    suspend fun rowsForTemplateOnce(templateId: Long): List<TemplateRowWithExercise>

    /** A4: упражнения текущего шаблона помечаются «План». */
    @Query("SELECT exerciseId FROM workout_template_exercise WHERE templateId = :templateId")
    fun templateExerciseIds(templateId: Long): Flow<List<Long>>

    /**
     * Запуск тренировки по шаблону: сессия и плановые блоки по строкам шаблона.
     * Строка на удалённое мягко упражнение плановым блоком не становится.
     */
    @Transaction
    suspend fun startSessionFromTemplate(templateId: Long, startMillis: Long) {
        val sessionId = insertSession(
            WorkoutSession(startMillis = startMillis, templateId = templateId)
        )
        rowsForTemplateOnce(templateId).forEach { entry ->
            if (!entry.exercise.isDeleted) {
                insertBlock(
                    WorkoutExercise(
                        sessionId = sessionId,
                        exerciseId = entry.item.exerciseId,
                        orderInSession = entry.item.orderInTemplate,
                        status = BlockStatus.PLANNED,
                    )
                )
            }
        }
    }

    @Insert
    suspend fun insertSession(session: WorkoutSession): Long

    @Insert
    suspend fun insertBlock(block: WorkoutExercise): Long
}

/** Строка списка шаблонов: название и число живых упражнений. */
data class TemplateRow(
    val id: Long,
    val name: String,
    val exerciseCount: Int,
)

/** Строка шаблона вместе с упражнением: она показывает удалённое мягко упражнение. */
data class TemplateRowWithExercise(
    @Embedded val item: WorkoutTemplateExercise,
    @Relation(parentColumn = "exerciseId", entityColumn = "id")
    val exercise: Exercise,
)
