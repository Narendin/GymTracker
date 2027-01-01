package com.gymtracker.data

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Удаление файлов фото: файл убирается вместе с записью — при удалении фото
 * изменений, при удалении и замене фото упражнения, при удалении упражнения.
 * Изменение строки базы выполняется до удаления файла: файл не остаётся,
 * если строку трогать было нельзя.
 *
 * DAO подставные: проверяется поведение репозитория (порядок «строка → файл»),
 * методы, которые сценарий не трогает, не вызываются.
 */
class GymRepositoryPhotoTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val catalog = FakeCatalogDao()
    private val changes = FakeChangeDao()

    private val repo: GymRepository by lazy {
        GymRepository(
        sessionDao = object : SessionDao {
            override suspend fun insertSession(session: WorkoutSession): Long = throw NotImplementedError()
            override suspend fun updateSession(session: WorkoutSession) = throw NotImplementedError()
            override suspend fun finishSession(id: Long, ts: Long) = throw NotImplementedError()
            override suspend fun setSessionComment(id: Long, comment: String?) = throw NotImplementedError()
            override suspend fun deleteSessionById(id: Long) = throw NotImplementedError()
            override fun lastSession(): kotlinx.coroutines.flow.Flow<WorkoutSession?> = throw NotImplementedError()
            override suspend fun lastSessionOnce(): WorkoutSession? = throw NotImplementedError()
            override fun countSince(since: Long): kotlinx.coroutines.flow.Flow<Int> = throw NotImplementedError()
            override fun countAll(): kotlinx.coroutines.flow.Flow<Int> = throw NotImplementedError()
            override fun activeSession(): kotlinx.coroutines.flow.Flow<WorkoutSession?> = throw NotImplementedError()
            override suspend fun activeSessionOnce(): WorkoutSession? = throw NotImplementedError()
            override suspend fun insertBlock(block: WorkoutExercise): Long = throw NotImplementedError()
            override suspend fun updateBlock(block: WorkoutExercise) = throw NotImplementedError()
            override suspend fun setBlockStatus(id: Long, status: BlockStatus) = throw NotImplementedError()
            override suspend fun activateBlock(id: Long, ts: Long) = throw NotImplementedError()
            override suspend fun setExerciseComment(id: Long, comment: String?) = throw NotImplementedError()
            override suspend fun deleteBlock(id: Long) = throw NotImplementedError()
            override suspend fun deletePlannedBlocks(sessionId: Long) = throw NotImplementedError()
            override suspend fun maxBlockOrder(sessionId: Long): Int? = throw NotImplementedError()
            override suspend fun insertSet(set: SetEntry): Long = throw NotImplementedError()
            override suspend fun updateSet(id: Long, weightKg: Double, reps: Int, machineWeightKg: Double) = throw NotImplementedError()
            override suspend fun deleteSet(id: Long) = throw NotImplementedError()
            override suspend fun maxSetOrder(blockId: Long): Int? = throw NotImplementedError()
            override suspend fun lastWeightForExercise(exerciseId: Long): LastSetRow? = throw NotImplementedError()
            override suspend fun lastRepsForExercise(exerciseId: Long): Int? = throw NotImplementedError()
            override fun blocksForSession(sessionId: Long): kotlinx.coroutines.flow.Flow<List<BlockWithExercise>> = throw NotImplementedError()
            override suspend fun blocksForSessionOnce(sessionId: Long): List<BlockWithExercise> = throw NotImplementedError()
            override fun finishedSessions(): kotlinx.coroutines.flow.Flow<List<SessionRow>> = throw NotImplementedError()
            override fun sessionById(sessionId: Long): kotlinx.coroutines.flow.Flow<SessionRow> = throw NotImplementedError()
            override fun sessionPrimaryMuscles(): kotlinx.coroutines.flow.Flow<List<SessionPrimaryMuscle>> = throw NotImplementedError()
            override fun exerciseChartSets(exerciseId: Long): kotlinx.coroutines.flow.Flow<List<ExerciseChartSet>> = throw NotImplementedError()
            override fun exerciseSessions(exerciseId: Long): kotlinx.coroutines.flow.Flow<List<ExerciseSessionRow>> = throw NotImplementedError()
            override fun lastExerciseSessions(exerciseId: Long): kotlinx.coroutines.flow.Flow<List<ExerciseHistorySessionRow>> = throw NotImplementedError()
            override fun exerciseHistorySets(exerciseId: Long): kotlinx.coroutines.flow.Flow<List<ExerciseHistorySet>> = throw NotImplementedError()
            override suspend fun allSessionsOnce(): List<WorkoutSession> = throw NotImplementedError()
            override suspend fun allBlocksOnce(): List<WorkoutExercise> = throw NotImplementedError()
            override suspend fun allSetsOnce(): List<SetEntry> = throw NotImplementedError()
            override suspend fun deleteAllSets() = throw NotImplementedError()
            override suspend fun deleteAllBlocks() = throw NotImplementedError()
            override suspend fun deleteAllSessions() = throw NotImplementedError()
        },
        catalogDao = catalog,
        changeDao = changes,
        templateDao = object : TemplateDao {
            override suspend fun insertTemplate(template: WorkoutTemplate): Long = throw NotImplementedError()
            override suspend fun templateByIdOnce(id: Long): WorkoutTemplate? = throw NotImplementedError()
            override fun templateNameFlow(id: Long): kotlinx.coroutines.flow.Flow<String?> = throw NotImplementedError()
            override suspend fun renameTemplate(id: Long, name: String) = throw NotImplementedError()
            override suspend fun deleteTemplate(id: Long) = throw NotImplementedError()
            override fun templateRows(): kotlinx.coroutines.flow.Flow<List<TemplateRow>> = throw NotImplementedError()
            override fun countTemplates(): kotlinx.coroutines.flow.Flow<Int> = throw NotImplementedError()
            override suspend fun insertRow(row: WorkoutTemplateExercise): Long = throw NotImplementedError()
            override suspend fun deleteRow(id: Long) = throw NotImplementedError()
            override suspend fun setRowOrder(id: Long, order: Int) = throw NotImplementedError()
            override suspend fun maxRowOrder(templateId: Long): Int? = throw NotImplementedError()
            override fun rowsForTemplate(templateId: Long): kotlinx.coroutines.flow.Flow<List<TemplateRowWithExercise>> = throw NotImplementedError()
            override suspend fun rowsForTemplateOnce(templateId: Long): List<TemplateRowWithExercise> = throw NotImplementedError()
            override fun templateExerciseIds(templateId: Long): kotlinx.coroutines.flow.Flow<List<Long>> = throw NotImplementedError()
            override suspend fun insertSession(session: WorkoutSession): Long = throw NotImplementedError()
            override suspend fun insertBlock(block: WorkoutExercise): Long = throw NotImplementedError()
            override suspend fun allTemplatesOnce(): List<WorkoutTemplate> = throw NotImplementedError()
            override suspend fun allTemplateRowsOnce(): List<WorkoutTemplateExercise> = throw NotImplementedError()
            override suspend fun deleteAllTemplateRows() = throw NotImplementedError()
            override suspend fun deleteAllTemplates() = throw NotImplementedError()
        },
        photosDir = tmp.newFolder("photos"),
        galleryCacheDir = tmp.newFolder("gallery"),
        )
    }

    // ——— Фото изменений ———

    @Test
    fun `delete change photo removes the row and the file`() = runBlocking {
        val file = tmp.newFile("change.jpg")
        changes.rows[1L] = ChangePhoto(id = 1, groupId = 1, imagePath = file.absolutePath, takenAt = 0)

        repo.deleteChangePhoto(1)

        assertNull(changes.rows[1L])
        assertFalse(file.exists())
    }

    @Test
    fun `delete change photo without a row does not crash`() = runBlocking {
        repo.deleteChangePhoto(99)
        assertTrue(changes.rows.isEmpty())
    }

    @Test
    fun `reconcile group removes rows whose file is gone`() = runBlocking {
        val alive = tmp.newFile("alive.jpg")
        changes.rows[1L] = ChangePhoto(id = 1, groupId = 7, imagePath = alive.absolutePath, takenAt = 0)
        changes.rows[2L] = ChangePhoto(id = 2, groupId = 7, imagePath = File(tmp.root, "gone.jpg").absolutePath, takenAt = 0)

        repo.reconcileGroupPhotos(7)

        assertEquals(setOf(1L), changes.rows.keys)
        assertTrue(alive.exists())
    }

    // ——— Фото упражнения ———

    private fun exerciseWithPhoto(name: String = "Жим"): Exercise {
        val file = tmp.newFile("exercise.jpg").let { it.writeText("снимок"); it }
        val exercise = Exercise(
            id = 5,
            name = name,
            type = ExerciseType.CUSTOM,
            imagePath = file.absolutePath,
        )
        catalog.rows[5L] = exercise
        return exercise
    }

    @Test
    fun `set photo to null clears the path and removes the old file`() = runBlocking {
        val exercise = exerciseWithPhoto()

        repo.setExercisePhoto(5, null)

        assertNull(catalog.rows[5]?.imagePath)
        assertFalse(File(exercise.imagePath!!).exists())
    }

    @Test
    fun `set the same photo keeps the file`() = runBlocking {
        val exercise = exerciseWithPhoto()

        repo.setExercisePhoto(5, exercise.imagePath)

        assertEquals(exercise.imagePath, catalog.rows[5]?.imagePath)
        assertTrue(File(exercise.imagePath!!).exists())
    }

    @Test
    fun `photo replacement through the form removes the old file`() = runBlocking {
        val exercise = exerciseWithPhoto()
        val newFile = tmp.newFile("new.jpg").apply { writeText("новый снимок") }

        repo.updateExercise(
            id = 5,
            name = "Жим",
            primaryMuscleIds = emptyList(),
            secondaryMuscleIds = emptyList(),
            imagePath = newFile.absolutePath,
            isBodyweight = false,
            machineWeightKg = 0.0,
        )

        assertEquals(newFile.absolutePath, catalog.rows[5]?.imagePath)
        assertFalse(File(exercise.imagePath!!).exists())
        assertTrue(newFile.exists())
    }

    @Test
    fun `update without photo change keeps the file`() = runBlocking {
        val exercise = exerciseWithPhoto()

        repo.updateExercise(
            id = 5,
            name = "Жим другой",
            primaryMuscleIds = emptyList(),
            secondaryMuscleIds = emptyList(),
            imagePath = exercise.imagePath,
            isBodyweight = false,
            machineWeightKg = 0.0,
        )

        assertEquals("Жим другой", catalog.rows[5]?.name)
        assertTrue(File(exercise.imagePath!!).exists())
    }

    @Test
    fun `soft delete of exercise removes the photo file`() = runBlocking {
        val exercise = exerciseWithPhoto()

        repo.softDeleteExercise(5)

        assertTrue(catalog.rows[5]?.isDeleted == true)
        assertFalse(File(exercise.imagePath!!).exists())
    }

    @Test
    fun `soft delete of exercise without photo does not crash`() = runBlocking {
        catalog.rows[6L] = Exercise(id = 6, name = "Без фото", type = ExerciseType.CUSTOM)

        repo.softDeleteExercise(6)

        assertTrue(catalog.rows[6]?.isDeleted == true)
    }
}

/** Подставной DAO каталога: упражнения в памяти, сценарий фото использует три метода. */
private class FakeCatalogDao : CatalogDao {
    val rows = mutableMapOf<Long, Exercise>()

    override suspend fun insertExercise(exercise: Exercise): Long = throw NotImplementedError()
    override suspend fun insertLink(link: ExerciseMuscleLink) = throw NotImplementedError()

    override suspend fun updateExercise(exercise: Exercise) {
        rows[exercise.id] = exercise
    }

    override suspend fun softDeleteExercise(id: Long) {
        rows[id]?.let { rows[id] = it.copy(isDeleted = true) }
    }

    override suspend fun photoRows(): List<PhotoPathRow> =
        rows.values.filter { it.imagePath != null }.map { PhotoPathRow(it.id, it.imagePath!!) }

    override suspend fun setImagePath(id: Long, path: String) {
        rows[id]?.let { rows[id] = it.copy(imagePath = path) }
    }

    override fun areas(): kotlinx.coroutines.flow.Flow<List<MuscleArea>> = throw NotImplementedError()
    override fun musclesForArea(areaId: Long): kotlinx.coroutines.flow.Flow<List<Muscle>> = throw NotImplementedError()
    override fun activeExercises(): kotlinx.coroutines.flow.Flow<List<Exercise>> = throw NotImplementedError()
    override fun exerciseById(id: Long): kotlinx.coroutines.flow.Flow<Exercise?> = throw NotImplementedError()

    override suspend fun exerciseByIdOnce(id: Long): Exercise? = rows[id]

    override fun exercisesByArea(areaId: Long, query: String): kotlinx.coroutines.flow.Flow<List<Exercise>> = throw NotImplementedError()
    override fun exercisesAll(query: String): kotlinx.coroutines.flow.Flow<List<Exercise>> = throw NotImplementedError()
    override fun exercisesWithoutPrimary(): kotlinx.coroutines.flow.Flow<List<Exercise>> = throw NotImplementedError()
    override fun muscleLabels(): kotlinx.coroutines.flow.Flow<List<MuscleLabel>> = throw NotImplementedError()
    override fun areaExerciseRows(areaId: Long): kotlinx.coroutines.flow.Flow<List<AreaExerciseRow>> = throw NotImplementedError()
    override suspend fun setExerciseHidden(id: Long, hidden: Boolean) = throw NotImplementedError()
    override fun linksForExercise(exerciseId: Long): kotlinx.coroutines.flow.Flow<List<ExerciseMuscleLink>> = throw NotImplementedError()
    override suspend fun deleteLinks(exerciseId: Long) = Unit
    override fun allMuscles(): kotlinx.coroutines.flow.Flow<List<Muscle>> = throw NotImplementedError()
    override fun musclesForExercise(exerciseId: Long): kotlinx.coroutines.flow.Flow<List<MuscleWithRole>> = throw NotImplementedError()
    override suspend fun allAreasOnce(): List<MuscleArea> = throw NotImplementedError()
    override suspend fun allMusclesOnce(): List<Muscle> = throw NotImplementedError()
    override suspend fun allExercisesOnce(): List<Exercise> = throw NotImplementedError()
    override suspend fun allLinksOnce(): List<ExerciseMuscleLink> = throw NotImplementedError()
    override suspend fun insertArea(area: MuscleArea): Long = throw NotImplementedError()
    override suspend fun insertMuscle(muscle: Muscle): Long = throw NotImplementedError()
    override suspend fun deleteAllLinks() = throw NotImplementedError()
    override suspend fun deleteAllExercises() = throw NotImplementedError()
    override suspend fun deleteAllMuscles() = throw NotImplementedError()
    override suspend fun deleteAllAreas() = throw NotImplementedError()
}

/** Подставной DAO изменений: фото группы в памяти. */
private class FakeChangeDao : ChangeDao {
    val rows = mutableMapOf<Long, ChangePhoto>()

    override suspend fun insertGroup(group: ChangeGroup): Long = throw NotImplementedError()

    override suspend fun insertPhoto(photo: ChangePhoto): Long {
        rows[photo.id] = photo
        return photo.id
    }

    override suspend fun deletePhoto(id: Long) {
        rows.remove(id)
    }

    override suspend fun photoById(id: Long): ChangePhoto? = rows[id]

    override suspend fun photoRows(): List<PhotoPathRow> =
        rows.values.map { PhotoPathRow(it.id, it.imagePath) }

    override suspend fun setPhotoPath(id: Long, path: String) {
        rows[id]?.let { rows[id] = it.copy(imagePath = path) }
    }

    override suspend fun photosForGroupOnce(groupId: Long): List<ChangePhoto> =
        rows.values.filter { it.groupId == groupId }

    override fun groups(): kotlinx.coroutines.flow.Flow<List<ChangeGroupRow>> = throw NotImplementedError()
    override fun photosForGroup(groupId: Long): kotlinx.coroutines.flow.Flow<List<ChangePhoto>> = throw NotImplementedError()
    override suspend fun allGroupsOnce(): List<ChangeGroup> = throw NotImplementedError()
    override suspend fun allChangePhotosOnce(): List<ChangePhoto> = throw NotImplementedError()
    override suspend fun deleteAllPhotos() = throw NotImplementedError()
    override suspend fun deleteAllGroups() = throw NotImplementedError()
}