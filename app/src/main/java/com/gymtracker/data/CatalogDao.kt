package com.gymtracker.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExercise(exercise: Exercise): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLink(link: ExerciseMuscleLink)

    @Update
    suspend fun updateExercise(exercise: Exercise)

    @Query("UPDATE exercise SET isDeleted = 1 WHERE id = :id")
    suspend fun softDeleteExercise(id: Long)

    @Query("SELECT id, imagePath FROM exercise WHERE imagePath IS NOT NULL")
    suspend fun photoRows(): List<PhotoPathRow>

    @Query("UPDATE exercise SET imagePath = :path WHERE id = :id")
    suspend fun setImagePath(id: Long, path: String)

    @Query("SELECT * FROM muscle_area ORDER BY id")
    fun areas(): Flow<List<MuscleArea>>

    @Query("SELECT * FROM muscle WHERE areaId = :areaId ORDER BY id")
    fun musclesForArea(areaId: Long): Flow<List<Muscle>>

    @Query("SELECT * FROM exercise WHERE isDeleted = 0 ORDER BY name COLLATE NOCASE")
    fun activeExercises(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercise WHERE id = :id")
    fun exerciseById(id: Long): Flow<Exercise?>

    @Query("SELECT * FROM exercise WHERE id = :id")
    suspend fun exerciseByIdOnce(id: Long): Exercise?

    /**
     * A4: список упражнений области; пустой запрос = вся область.
     * Поиск находит и по названию, и по мышце (основная или вторичная).
     * Скрытые упражнения экрана «Мышцы» в выбор не попадают; упражнение без
     * основной мышцы в выбор не попадает и по мышце не ищется.
     */
    @Transaction
    @Query(
        "SELECT DISTINCT e.* FROM exercise e " +
            "JOIN exercise_muscle em ON em.exerciseId = e.id " +
            "JOIN muscle m ON m.id = em.muscleId " +
            "JOIN muscle_area a ON a.id = m.areaId " +
            "WHERE e.isDeleted = 0 AND e.isHidden = 0 AND a.id = :areaId AND (" +
            ":query = '' OR e.name LIKE '%' || :query || '%' COLLATE NOCASE " +
            "OR m.name LIKE '%' || :query || '%' COLLATE NOCASE) AND (" +
            "EXISTS (SELECT 1 FROM exercise_muscle p WHERE p.exerciseId = e.id AND p.role = 'PRIMARY')) " +
            "ORDER BY e.name COLLATE NOCASE"
    )
    fun exercisesByArea(areaId: Long, query: String): Flow<List<Exercise>>

    /**
     * A4: фильтр «Все» — список всех упражнений без привязки к области;
     * тот же поиск по названию и по любой мышце; скрытые упражнения исключены;
     * упражнение без основной мышцы в выбор не попадает и по мышце не ищется.
     */
    @Transaction
    @Query(
        "SELECT DISTINCT e.* FROM exercise e " +
            "JOIN exercise_muscle em ON em.exerciseId = e.id " +
            "JOIN muscle m ON m.id = em.muscleId " +
            "WHERE e.isDeleted = 0 AND e.isHidden = 0 AND (" +
            ":query = '' OR e.name LIKE '%' || :query || '%' COLLATE NOCASE " +
            "OR m.name LIKE '%' || :query || '%' COLLATE NOCASE) AND (" +
            "EXISTS (SELECT 1 FROM exercise_muscle p WHERE p.exerciseId = e.id AND p.role = 'PRIMARY')) " +
            "ORDER BY e.name COLLATE NOCASE"
    )
    fun exercisesAll(query: String): Flow<List<Exercise>>

    /**
     * C1: упражнения без основной мышцы — для блока «Не задано». Скрытые
     * упражнения в блок тоже входят: иначе они не нашлись бы нигде.
     */
    @Query(
        "SELECT * FROM exercise WHERE isDeleted = 0 AND NOT EXISTS (" +
            "SELECT 1 FROM exercise_muscle em WHERE em.exerciseId = exercise.id AND em.role = 'PRIMARY') " +
            "ORDER BY name COLLATE NOCASE"
    )
    fun exercisesWithoutPrimary(): Flow<List<Exercise>>

    /** Подписи мышц для строк списка: первичные + вторичные. */
    @Transaction
    @Query(
        "SELECT em.exerciseId AS exerciseId, m.name AS muscle, em.role AS role " +
            "FROM exercise_muscle em JOIN muscle m ON m.id = em.muscleId " +
            "ORDER BY CASE em.role WHEN 'PRIMARY' THEN 0 ELSE 1 END, m.id"
    )
    fun muscleLabels(): Flow<List<MuscleLabel>>

    /**
     * C1: строки связей мышца→упражнение области (основная и вторичная роли).
     * Одно упражнение даёт несколько строк; уборка дублей, фильтр мышцы и
     * сортировка по алфавиту — на стороне Kotlin, там и покрываются тестами.
     */
    @Transaction
    @Query(
        "SELECT em.muscleId AS muscleId, e.id AS exerciseId, e.name AS name, " +
            "e.imagePath AS imagePath, e.isHidden AS isHidden " +
            "FROM exercise_muscle em JOIN exercise e ON e.id = em.exerciseId " +
            "JOIN muscle m ON m.id = em.muscleId " +
            "WHERE m.areaId = :areaId AND e.isDeleted = 0"
    )
    fun areaExerciseRows(areaId: Long): Flow<List<AreaExerciseRow>>

    /** Иконка глаза в строке упражнения: скрыть / вернуть. */
    @Query("UPDATE exercise SET isHidden = :hidden WHERE id = :id")
    suspend fun setExerciseHidden(id: Long, hidden: Boolean)

    @Transaction
    @Query("SELECT * FROM exercise_muscle WHERE exerciseId = :exerciseId")
    fun linksForExercise(exerciseId: Long): Flow<List<ExerciseMuscleLink>>

    @Query("DELETE FROM exercise_muscle WHERE exerciseId = :exerciseId")
    suspend fun deleteLinks(exerciseId: Long)

    @Query("SELECT * FROM muscle ORDER BY areaId, id")
    fun allMuscles(): Flow<List<Muscle>>

    /** Экспорт архива: полный снимок каталога одним запросом. */
    @Query("SELECT * FROM muscle_area ORDER BY id")
    suspend fun allAreasOnce(): List<MuscleArea>

    @Query("SELECT * FROM muscle ORDER BY id")
    suspend fun allMusclesOnce(): List<Muscle>

    @Query("SELECT * FROM exercise ORDER BY id")
    suspend fun allExercisesOnce(): List<Exercise>

    @Query("SELECT * FROM exercise_muscle ORDER BY exerciseId, muscleId")
    suspend fun allLinksOnce(): List<ExerciseMuscleLink>

    /** Импорт архива: вставка областей и мышц с id из архива. */
    @Insert
    suspend fun insertArea(area: MuscleArea): Long

    @Insert
    suspend fun insertMuscle(muscle: Muscle): Long

    /** Импорт архива: очистка каталога перед вставкой данных архива. */
    @Query("DELETE FROM exercise_muscle")
    suspend fun deleteAllLinks()

    @Query("DELETE FROM exercise")
    suspend fun deleteAllExercises()

    @Query("DELETE FROM muscle")
    suspend fun deleteAllMuscles()

    @Query("DELETE FROM muscle_area")
    suspend fun deleteAllAreas()

    /** Мышцы упражнения с названиями — для карточки и формы. */
    @Transaction
    @Query(
        "SELECT m.id AS muscleId, m.name AS name, em.role AS role " +
            "FROM exercise_muscle em JOIN muscle m ON m.id = em.muscleId " +
            "WHERE em.exerciseId = :exerciseId " +
            "ORDER BY CASE em.role WHEN 'PRIMARY' THEN 0 ELSE 1 END, m.id"
    )
    fun musclesForExercise(exerciseId: Long): Flow<List<MuscleWithRole>>
}

data class MuscleWithRole(val muscleId: Long, val name: String, val role: MuscleRole)

/** Строка связи мышцы области с упражнением — для фильтра «Все» и фильтра мышцы. */
data class AreaExerciseRow(
    val muscleId: Long,
    val exerciseId: Long,
    val name: String,
    val imagePath: String?,
    val isHidden: Boolean,
)

data class MuscleLabel(
    val exerciseId: Long,
    val muscle: String,
    val role: MuscleRole,
)
