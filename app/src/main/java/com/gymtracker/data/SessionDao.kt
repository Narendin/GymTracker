package com.gymtracker.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Insert
    suspend fun insertSession(session: WorkoutSession): Long

    @Update
    suspend fun updateSession(session: WorkoutSession)

    @Query("UPDATE workout_session SET finishedAtMillis = :ts WHERE id = :id")
    suspend fun finishSession(id: Long, ts: Long)

    @Query("UPDATE workout_session SET comment = :comment WHERE id = :id")
    suspend fun setSessionComment(id: Long, comment: String?)

    @Query("DELETE FROM workout_session WHERE id = :id")
    suspend fun deleteSessionById(id: Long)

    @Query("SELECT * FROM workout_session ORDER BY startMillis DESC LIMIT 1")
    fun lastSession(): Flow<WorkoutSession?>

    @Query("SELECT * FROM workout_session ORDER BY startMillis DESC LIMIT 1")
    suspend fun lastSessionOnce(): WorkoutSession?

    @Query("SELECT COUNT(*) FROM workout_session WHERE startMillis >= :since")
    fun countSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM workout_session")
    fun countAll(): Flow<Int>

    @Query("SELECT * FROM workout_session WHERE finishedAtMillis IS NULL ORDER BY startMillis DESC LIMIT 1")
    fun activeSession(): Flow<WorkoutSession?>

    @Query("SELECT * FROM workout_session WHERE finishedAtMillis IS NULL ORDER BY startMillis DESC LIMIT 1")
    suspend fun activeSessionOnce(): WorkoutSession?

    @Insert
    suspend fun insertBlock(block: WorkoutExercise): Long

    @Update
    suspend fun updateBlock(block: WorkoutExercise)

    @Query("UPDATE workout_exercise SET status = :status WHERE id = :id")
    suspend fun setBlockStatus(id: Long, status: BlockStatus)

    /** Активация блока: статус ACTIVE; время запуска ставится, только если его ещё нет, —
     *  при возобновлении завершённого упражнения сохраняется первый запуск. */
    @Query(
        "UPDATE workout_exercise SET status = 'ACTIVE', " +
            "startedAtMillis = COALESCE(startedAtMillis, :ts) WHERE id = :id"
    )
    suspend fun activateBlock(id: Long, ts: Long)

    @Query("UPDATE workout_exercise SET comment = :comment WHERE id = :id")
    suspend fun setExerciseComment(id: Long, comment: String?)

    @Query("DELETE FROM workout_exercise WHERE id = :id")
    suspend fun deleteBlock(id: Long)

    /** Подтверждение завершения тренировки: плановые блоки не попадают в запись журнала. */
    @Query("DELETE FROM workout_exercise WHERE sessionId = :sessionId AND status = 'PLANNED'")
    suspend fun deletePlannedBlocks(sessionId: Long)

    @Query("SELECT MAX(orderInSession) FROM workout_exercise WHERE sessionId = :sessionId")
    suspend fun maxBlockOrder(sessionId: Long): Int?

    /** Экспорт архива: полный снимок журнала одним запросом на таблицу. */
    @Query("SELECT * FROM workout_session ORDER BY id")
    suspend fun allSessionsOnce(): List<WorkoutSession>

    @Query("SELECT * FROM workout_exercise ORDER BY id")
    suspend fun allBlocksOnce(): List<WorkoutExercise>

    @Query("SELECT * FROM set_entry ORDER BY id")
    suspend fun allSetsOnce(): List<SetEntry>

    /** Импорт архива: очистка журнала перед вставкой данных архива. */
    @Query("DELETE FROM set_entry")
    suspend fun deleteAllSets()

    @Query("DELETE FROM workout_exercise")
    suspend fun deleteAllBlocks()

    @Query("DELETE FROM workout_session")
    suspend fun deleteAllSessions()

    @Insert
    suspend fun insertSet(set: SetEntry): Long

    @Query("UPDATE set_entry SET weightKg = :weightKg, reps = :reps, machineWeightKg = :machineWeightKg WHERE id = :id")
    suspend fun updateSet(id: Long, weightKg: Double, reps: Int, machineWeightKg: Double)

    @Query("DELETE FROM set_entry WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query("SELECT MAX(orderInExercise) FROM set_entry WHERE workoutExerciseId = :blockId")
    suspend fun maxSetOrder(blockId: Long): Int?

    /** Последний записанный подход упражнения: вес и записанный вес тренажёра
     *  (у старых подходов тренажёра 0, вес — полная сумма). */
    @Query(
        "SELECT se.weightKg AS weightKg, se.machineWeightKg AS machineWeightKg FROM set_entry se " +
            "JOIN workout_exercise we ON we.id = se.workoutExerciseId " +
            "WHERE we.exerciseId = :exerciseId AND se.reps > 0 " +
            "ORDER BY se.id DESC LIMIT 1"
    )
    suspend fun lastWeightForExercise(exerciseId: Long): LastSetRow?

    @Query(
        "SELECT se.reps FROM set_entry se " +
            "JOIN workout_exercise we ON we.id = se.workoutExerciseId " +
            "WHERE we.exerciseId = :exerciseId AND se.reps > 0 " +
            "ORDER BY se.id DESC LIMIT 1"
    )
    suspend fun lastRepsForExercise(exerciseId: Long): Int?

    @Transaction
    @Query("SELECT * FROM workout_exercise WHERE sessionId = :sessionId ORDER BY orderInSession, id")
    fun blocksForSession(sessionId: Long): Flow<List<BlockWithExercise>>

    /** Состав тренировки для создания шаблона: блоки в порядке сессии. */
    @Transaction
    @Query("SELECT * FROM workout_exercise WHERE sessionId = :sessionId ORDER BY orderInSession, id")
    suspend fun blocksForSessionOnce(sessionId: Long): List<BlockWithExercise>

    @Transaction
    @Query(
        "SELECT ws.*, " +
            "(SELECT COUNT(DISTINCT we.exerciseId) FROM workout_exercise we WHERE we.sessionId = ws.id) AS exerciseCount, " +
            "(SELECT SUM((se.weightKg + se.machineWeightKg) * se.reps) FROM set_entry se JOIN workout_exercise we ON we.id = se.workoutExerciseId WHERE we.sessionId = ws.id) AS tonnage " +
            "FROM workout_session ws WHERE ws.finishedAtMillis IS NOT NULL " +
            "ORDER BY ws.startMillis DESC"
    )
    fun finishedSessions(): Flow<List<SessionRow>>

    @Transaction
    @Query(
        "SELECT ws.*, " +
            "(SELECT COUNT(DISTINCT we.exerciseId) FROM workout_exercise we WHERE we.sessionId = ws.id) AS exerciseCount, " +
            "(SELECT SUM((se.weightKg + se.machineWeightKg) * se.reps) FROM set_entry se JOIN workout_exercise we ON we.id = se.workoutExerciseId WHERE we.sessionId = ws.id) AS tonnage " +
            "FROM workout_session ws WHERE ws.id = :sessionId"
    )
    fun sessionById(sessionId: Long): Flow<SessionRow>

    /**
     * Основные мышцы упражнений каждой завершённой тренировки — подписи строк журнала:
     * по ним видно, чем тренировались, без входа в детали.
     */
    @Transaction
    @Query(
        "SELECT DISTINCT we.sessionId AS sessionId, m.id AS muscleId, m.name AS name, m.areaId AS areaId " +
            "FROM workout_exercise we " +
            "JOIN exercise_muscle em ON em.exerciseId = we.exerciseId AND em.role = 'PRIMARY' " +
            "JOIN muscle m ON m.id = em.muscleId " +
            "JOIN workout_session ws ON ws.id = we.sessionId AND ws.finishedAtMillis IS NOT NULL"
    )
    fun sessionPrimaryMuscles(): Flow<List<SessionPrimaryMuscle>>

    /**
     * График карточки: все подходы упражнения в завершённых тренировках.
     * Метрики графика (максимум, сумма, средний вес, 1ПМ) считаются на клиенте
     * чистыми функциями по этим подходам.
     */
    @Query(
        "SELECT ws.id AS sessionId, ws.startMillis AS startMillis, " +
            "se.weightKg AS weightKg, se.reps AS reps, se.machineWeightKg AS machineWeightKg " +
            "FROM set_entry se JOIN workout_exercise we ON we.id = se.workoutExerciseId " +
            "JOIN workout_session ws ON ws.id = we.sessionId " +
            "WHERE we.exerciseId = :exerciseId AND ws.finishedAtMillis IS NOT NULL " +
            "ORDER BY ws.startMillis, se.orderInExercise"
    )
    fun exerciseChartSets(exerciseId: Long): Flow<List<ExerciseChartSet>>

    /** «История упражнения»: тренировки, содержащие это упражнение. */
    @Query(
        "SELECT ws.id AS sessionId, ws.startMillis AS startMillis " +
            "FROM workout_session ws JOIN workout_exercise we ON we.sessionId = ws.id " +
            "WHERE we.exerciseId = :exerciseId AND ws.finishedAtMillis IS NOT NULL " +
            "ORDER BY ws.startMillis DESC"
    )
    fun exerciseSessions(exerciseId: Long): Flow<List<ExerciseSessionRow>>

    /**
     * Последние 3 завершённые тренировки, содержавшие это упражнение: дата,
     * подходы упражнения и комментарий — одним потоком, свежая сверху.
     * Текущая (незавершённая) сессия в запрос не попадает.
     */
    @Query(
        "SELECT ws.id AS sessionId, ws.startMillis AS startMillis, " +
            "se.weightKg AS weightKg, se.reps AS reps, se.orderInExercise AS orderInExercise, " +
            "se.machineWeightKg AS machineWeightKg, " +
            "we.comment AS exerciseComment " +
            "FROM workout_exercise we " +
            "JOIN set_entry se ON se.workoutExerciseId = we.id " +
            "JOIN workout_session ws ON ws.id = we.sessionId " +
            "WHERE we.exerciseId = :exerciseId AND ws.finishedAtMillis IS NOT NULL " +
            "AND ws.id IN (SELECT DISTINCT ws2.id FROM workout_session ws2 " +
            "JOIN workout_exercise we2 ON we2.sessionId = ws2.id " +
            "WHERE we2.exerciseId = :exerciseId AND ws2.finishedAtMillis IS NOT NULL " +
            "ORDER BY ws2.startMillis DESC LIMIT 3) " +
            "ORDER BY ws.startMillis DESC, se.orderInExercise"
    )
    fun lastExerciseSessions(exerciseId: Long): Flow<List<ExerciseHistorySessionRow>>

    /** Подходы упражнения по сессиям — bubble-лента в истории карточки. */
    @Query(
        "SELECT ws.id AS sessionId, ws.startMillis AS startMillis, se.weightKg AS weightKg, " +
            "se.reps AS reps, se.orderInExercise AS orderInExercise, " +
            "se.machineWeightKg AS machineWeightKg " +
            "FROM set_entry se JOIN workout_exercise we ON we.id = se.workoutExerciseId " +
            "JOIN workout_session ws ON ws.id = we.sessionId " +
            "WHERE we.exerciseId = :exerciseId AND ws.finishedAtMillis IS NOT NULL " +
            "ORDER BY ws.startMillis DESC, se.orderInExercise"
    )
    fun exerciseHistorySets(exerciseId: Long): Flow<List<ExerciseHistorySet>>
}

data class ExerciseHistorySet(
    val sessionId: Long,
    val startMillis: Long,
    val weightKg: Double,
    val reps: Int,
    val orderInExercise: Int,
    /** Записанный в подход вес тренажёра; 0 — подхода тренажёра нет. */
    val machineWeightKg: Double = 0.0,
)

/** Подход упражнения в завершённой тренировке + комментарий упражнения блока. */
data class ExerciseHistorySessionRow(
    val sessionId: Long,
    val startMillis: Long,
    val weightKg: Double,
    val reps: Int,
    val orderInExercise: Int,
    /** Записанный в подход вес тренажёра; 0 — старый подход с полной суммой. */
    val machineWeightKg: Double = 0.0,
    val exerciseComment: String?,
)

/** Подход упражнения в завершённой тренировке — сырьё метрик графика карточки. */
data class ExerciseChartSet(
    val sessionId: Long,
    val startMillis: Long,
    val weightKg: Double,
    val reps: Int,
    /** Записанный в подход вес тренажёра; у старых подходов 0, вес — полная сумма. */
    val machineWeightKg: Double = 0.0,
)

/** Последний подход упражнения: вес и записанный вес тренажёра. */
data class LastSetRow(
    val weightKg: Double,
    val machineWeightKg: Double,
)

data class ExerciseSessionRow(val sessionId: Long, val startMillis: Long)

/** Основная мышца упражнения завершённой тренировки (для подписи строки журнала). */
data class SessionPrimaryMuscle(
    val sessionId: Long,
    val muscleId: Long,
    val name: String,
    val areaId: Long,
)

data class BlockWithExercise(
    @Embedded val block: WorkoutExercise,
    @Relation(parentColumn = "exerciseId", entityColumn = "id")
    val exercise: Exercise,
    @Relation(parentColumn = "id", entityColumn = "workoutExerciseId")
    val sets: List<SetEntry>,
)

data class SessionRow(
    @Embedded val session: WorkoutSession,
    val exerciseCount: Int,
    val tonnage: Double?,
)
