package com.gymtracker.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import com.gymtracker.crop.CropOutcome
import com.gymtracker.util.CropRect
import com.gymtracker.util.PHOTO_ASPECT_H
import com.gymtracker.util.PHOTO_ASPECT_W
import com.gymtracker.util.PHOTO_MAX_LONG_SIDE
import java.io.File

/** Назначение выбора упражнения в экране A4. */
enum class PickerTarget { SESSION, PLANNED, TEMPLATE }

class GymRepository(
    private val sessionDao: SessionDao,
    private val catalogDao: CatalogDao,
    private val changeDao: ChangeDao,
    private val templateDao: TemplateDao,
    private val photosDir: File,
    private val galleryCacheDir: File,
    private val photoWriter: PhotoWriter = FilePhotoWriter(),
    private val galleryReader: GalleryReader = ResolverGalleryReader(),
) {
    /** Результат выбора упражнения в экране A4: id выбранного упражнения. */
    val pickerResult = MutableStateFlow<Long?>(null)

    /** Куда уходит выбранный в A4 упражнение: активная сессия, плановый блок сессии или редактор шаблона. */
    val pickerTarget = MutableStateFlow(PickerTarget.SESSION)

    /** Шаблон, чьи упражнения помечаются «План» в A4; 0 — пометок нет. */
    val pickerPlanTemplateId = MutableStateFlow(0L)

    fun clearPickerResult() {
        pickerResult.value = null
    }

    // ——— Экран A1: счётчики ———
    fun lastSession(): Flow<WorkoutSession?> = sessionDao.lastSession()
    fun countSince(sinceMillis: Long): Flow<Int> = sessionDao.countSince(sinceMillis)
    fun countAll(): Flow<Int> = sessionDao.countAll()

    // ——— Сессия ———
    fun activeSession(): Flow<WorkoutSession?> = sessionDao.activeSession()
    fun blocksForSession(sessionId: Long): Flow<List<BlockWithExercise>> =
        sessionDao.blocksForSession(sessionId)

    /** Блоки сессии одним снимком: проверка, есть ли что записывать при завершении. */
    suspend fun blocksOnce(sessionId: Long): List<BlockWithExercise> =
        sessionDao.blocksForSessionOnce(sessionId)

    suspend fun startSession(): Long =
        sessionDao.insertSession(WorkoutSession(startMillis = System.currentTimeMillis()))

    suspend fun addExerciseToSession(sessionId: Long, exerciseId: Long): Long {
        val order = (sessionDao.maxBlockOrder(sessionId) ?: 0) + 1
        return sessionDao.insertBlock(
            WorkoutExercise(
                sessionId = sessionId,
                exerciseId = exerciseId,
                orderInSession = order,
                status = BlockStatus.ACTIVE,
                // Упражнение активировано сразу: время запуска — момент добавления.
                startedAtMillis = System.currentTimeMillis(),
            )
        )
    }

    /** Последний записанный подход упражнения: вес и записанный вес тренажёра. */
    suspend fun lastWeightForExercise(exerciseId: Long): LastSetRow? =
        sessionDao.lastWeightForExercise(exerciseId)

    suspend fun lastRepsForExercise(exerciseId: Long): Int? =
        sessionDao.lastRepsForExercise(exerciseId)

    /** Добавление подхода: вес упражнения и записанный вес тренажёра отдельно. */
    suspend fun addSet(blockId: Long, reps: Int, weightKg: Double, machineWeightKg: Double) {
        val order = (sessionDao.maxSetOrder(blockId) ?: 0) + 1
        sessionDao.insertSet(
            SetEntry(
                workoutExerciseId = blockId,
                orderInExercise = order,
                weightKg = weightKg,
                reps = reps,
                machineWeightKg = machineWeightKg,
            )
        )
    }

    /** Правка подхода в текущей сессии: вес упражнения и записанный тренажёр. */
    suspend fun editSet(setId: Long, weightKg: Double, reps: Int, machineWeightKg: Double) =
        sessionDao.updateSet(setId, weightKg, reps, machineWeightKg)

    /** Удаление подхода из текущей сессии. */
    suspend fun removeSet(setId: Long) = sessionDao.deleteSet(setId)

    suspend fun finishBlock(blockId: Long) =
        sessionDao.setBlockStatus(blockId, BlockStatus.DONE)

    /** Возобновление блока: статус ACTIVE; время запуска сохраняется, если уже стоит
     *  (первый запуск), ставится, если блока ещё не запускали (плановый блок). */
    suspend fun resumeBlock(blockId: Long) =
        sessionDao.activateBlock(blockId, System.currentTimeMillis())

    suspend fun deleteBlock(blockId: Long) = sessionDao.deleteBlock(blockId)

    suspend fun completeSession(sessionId: Long) =
        sessionDao.finishSession(sessionId, System.currentTimeMillis())

    /** Комментарий тренировки; null — комментария нет. */
    suspend fun setSessionComment(sessionId: Long, comment: String?) =
        sessionDao.setSessionComment(sessionId, comment)

    /** Комментарий упражнения блока; null — комментария нет. */
    suspend fun setExerciseComment(blockId: Long, comment: String?) =
        sessionDao.setExerciseComment(blockId, comment)

    suspend fun deleteSession(sessionId: Long) = sessionDao.deleteSessionById(sessionId)

    suspend fun activeSessionOnce(): WorkoutSession? = sessionDao.activeSessionOnce()

    /** Плановый блок из A3p: упражнение становится полупрозрачным блоком в конце списка. */
    suspend fun addPlannedExerciseToSession(sessionId: Long, exerciseId: Long): Long {
        val order = (sessionDao.maxBlockOrder(sessionId) ?: 0) + 1
        return sessionDao.insertBlock(
            WorkoutExercise(
                sessionId = sessionId,
                exerciseId = exerciseId,
                orderInSession = order,
                status = BlockStatus.PLANNED,
            )
        )
    }

    /** Шаблон из завершённой тренировки: состав и порядок берутся из блоков, название — дата тренировки. */
    suspend fun createTemplateFromSession(sessionId: Long, name: String): Long {
        val templateId = templateDao.insertTemplate(WorkoutTemplate(name = name))
        sessionDao.blocksForSessionOnce(sessionId).forEachIndexed { index, entry ->
            templateDao.insertRow(
                WorkoutTemplateExercise(
                    templateId = templateId,
                    exerciseId = entry.block.exerciseId,
                    orderInTemplate = index + 1,
                )
            )
        }
        return templateId
    }

    /** Новый порядок строк шаблона после перетаскивания: номера по позициям списка. */
    suspend fun applyTemplateOrder(templateId: Long, rowIds: List<Long>) {
        rowIds.forEachIndexed { index, id -> templateDao.setRowOrder(id, index + 1) }
    }

    // ——— Журнал ———
    fun finishedSessions(): Flow<List<SessionRow>> = sessionDao.finishedSessions()
    fun sessionById(sessionId: Long): Flow<SessionRow> = sessionDao.sessionById(sessionId)
    /** Основные мышцы каждой завершённой тренировки — подписи строк журнала. */
    fun sessionPrimaryMuscles(): Flow<List<SessionPrimaryMuscle>> = sessionDao.sessionPrimaryMuscles()

    // ——— Шаблоны тренировок ———
    fun templateRows(): Flow<List<TemplateRow>> = templateDao.templateRows()
    fun countTemplates(): Flow<Int> = templateDao.countTemplates()
    fun rowsForTemplate(templateId: Long): Flow<List<TemplateRowWithExercise>> =
        templateDao.rowsForTemplate(templateId)

    fun templateName(templateId: Long): Flow<String?> = templateDao.templateNameFlow(templateId)
    /** A4: упражнения текущего шаблона помечаются «План». */
    fun templateExerciseIds(templateId: Long): Flow<List<Long>> =
        templateDao.templateExerciseIds(templateId)

    suspend fun templateNameOnce(templateId: Long): String? =
        templateDao.templateByIdOnce(templateId)?.name

    suspend fun createTemplate(name: String): Long =
        templateDao.insertTemplate(WorkoutTemplate(name = name))

    suspend fun renameTemplate(templateId: Long, name: String) =
        templateDao.renameTemplate(templateId, name)

    suspend fun deleteTemplate(templateId: Long) = templateDao.deleteTemplate(templateId)

    /** Копия шаблона: название «Название Копия», тот же порядок упражнений. */
    suspend fun copyTemplate(templateId: Long): Long {
        val source = templateDao.templateByIdOnce(templateId) ?: return 0
        val copyId = templateDao.insertTemplate(WorkoutTemplate(name = source.name + " Копия"))
        templateDao.rowsForTemplateOnce(templateId).forEach { entry ->
            templateDao.insertRow(
                WorkoutTemplateExercise(
                    templateId = copyId,
                    exerciseId = entry.item.exerciseId,
                    orderInTemplate = entry.item.orderInTemplate,
                )
            )
        }
        return copyId
    }

    suspend fun addExerciseToTemplate(templateId: Long, exerciseId: Long): Long {
        val order = (templateDao.maxRowOrder(templateId) ?: 0) + 1
        return templateDao.insertRow(
            WorkoutTemplateExercise(
                templateId = templateId,
                exerciseId = exerciseId,
                orderInTemplate = order,
            )
        )
    }

    suspend fun removeTemplateRow(rowId: Long) = templateDao.deleteRow(rowId)

    /** Переставляние перетаскиванием: строке назначается новый порядковый номер. */
    suspend fun setTemplateRowOrder(rowId: Long, order: Int) =
        templateDao.setRowOrder(rowId, order)

    /** Запуск тренировки по шаблону: сессия с плановыми блоками по строкам шаблона. */
    suspend fun startSessionFromTemplate(templateId: Long) =
        templateDao.startSessionFromTemplate(templateId, System.currentTimeMillis())

    /** Подтверждение завершения: плановые блоки снимаются перед записью в журнал. */
    suspend fun removePlannedBlocks(sessionId: Long) = sessionDao.deletePlannedBlocks(sessionId)

    // ——— Каталог ———
    fun areas(): Flow<List<MuscleArea>> = catalogDao.areas()
    fun musclesForArea(areaId: Long): Flow<List<Muscle>> = catalogDao.musclesForArea(areaId)
    fun activeExercises(): Flow<List<Exercise>> = catalogDao.activeExercises()
    fun exercisesByArea(areaId: Long, query: String): Flow<List<Exercise>> =
        catalogDao.exercisesByArea(areaId, query)
    /** A4: фильтр «Все» — упражнения всех областей. */
    fun exercisesAll(query: String): Flow<List<Exercise>> = catalogDao.exercisesAll(query)
    /** C1: упражнения без основной мышцы — блок «Не задано». */
    fun exercisesWithoutPrimary(): Flow<List<Exercise>> = catalogDao.exercisesWithoutPrimary()
    fun muscleLabels(): Flow<List<MuscleLabel>> = catalogDao.muscleLabels()
    /** C1: строки связей мышца→упражнение области; фильтр и уборка дублей — на стороне ViewModel. */
    fun areaExerciseRows(areaId: Long): Flow<List<AreaExerciseRow>> =
        catalogDao.areaExerciseRows(areaId)

    /** Иконка глаза: скрыть упражнение или вернуть его в общий список. */
    suspend fun setExerciseHidden(id: Long, hidden: Boolean) =
        catalogDao.setExerciseHidden(id, hidden)
    fun exerciseById(id: Long): Flow<Exercise?> = catalogDao.exerciseById(id)
    suspend fun exerciseByIdOnce(id: Long): Exercise? = catalogDao.exerciseByIdOnce(id)

    suspend fun createExercise(
        name: String,
        primaryMuscleIds: List<Long>,
        secondaryMuscleIds: List<Long>,
        imagePath: String?,
        isBodyweight: Boolean = false,
        machineWeightKg: Double = 0.0,
    ): Long {
        val id = catalogDao.insertExercise(
            Exercise(
                name = name,
                type = ExerciseType.CUSTOM,
                imagePath = imagePath,
                isBodyweight = isBodyweight,
                machineWeightKg = machineWeightKg,
            )
        )
        primaryMuscleIds.forEach {
            catalogDao.insertLink(ExerciseMuscleLink(id, it, MuscleRole.PRIMARY))
        }
        secondaryMuscleIds.forEach {
            catalogDao.insertLink(ExerciseMuscleLink(id, it, MuscleRole.SECONDARY))
        }
        return id
    }

    /** C3c: форма редактирования — те же поля, что при создании. */
    suspend fun updateExercise(
        id: Long,
        name: String,
        primaryMuscleIds: List<Long>,
        secondaryMuscleIds: List<Long>,
        imagePath: String?,
        isBodyweight: Boolean,
        machineWeightKg: Double,
    ) {
        val current = catalogDao.exerciseByIdOnce(id) ?: return
        catalogDao.updateExercise(
            current.copy(
                name = name,
                imagePath = imagePath,
                isBodyweight = isBodyweight,
                machineWeightKg = machineWeightKg,
            )
        )
        catalogDao.deleteLinks(id)
        primaryMuscleIds.forEach {
            catalogDao.insertLink(ExerciseMuscleLink(id, it, MuscleRole.PRIMARY))
        }
        secondaryMuscleIds.forEach {
            catalogDao.insertLink(ExerciseMuscleLink(id, it, MuscleRole.SECONDARY))
        }
        // Замена фото: файл старого снимка убирается после успешного изменения строки.
        deleteIfReplaced(current.imagePath, imagePath)
    }

    suspend fun setExercisePhoto(id: Long, imagePath: String?) {
        val current = catalogDao.exerciseByIdOnce(id) ?: return
        catalogDao.updateExercise(current.copy(imagePath = imagePath))
        // «Удалить фото»: файл убирается после успешного изменения строки.
        deleteIfReplaced(current.imagePath, imagePath)
    }

    /** Удаление упражнения: файл фото убирается после успешного изменения строки. */
    suspend fun softDeleteExercise(id: Long) {
        val current = catalogDao.exerciseByIdOnce(id)
        catalogDao.softDeleteExercise(id)
        current?.imagePath?.let { File(it).delete() }
    }

    /** Старый файл фото удаляется, если путь сменился (замена фото или удаление). */
    private fun deleteIfReplaced(oldPath: String?, newPath: String?) {
        if (oldPath != null && oldPath != newPath) {
            File(oldPath).delete()
        }
    }

    fun allMuscles(): Flow<List<Muscle>> = catalogDao.allMuscles()
    fun musclesForExercise(exerciseId: Long): Flow<List<MuscleWithRole>> =
        catalogDao.musclesForExercise(exerciseId)
    fun linksForExercise(exerciseId: Long): Flow<List<ExerciseMuscleLink>> =
        catalogDao.linksForExercise(exerciseId)

    // ——— График и история упражнения (карточка C3) ———
    fun exerciseChartSets(exerciseId: Long): Flow<List<ExerciseChartSet>> =
        sessionDao.exerciseChartSets(exerciseId)

    fun exerciseSessions(exerciseId: Long): Flow<List<ExerciseSessionRow>> =
        sessionDao.exerciseSessions(exerciseId)

    fun exerciseHistorySets(exerciseId: Long): Flow<List<ExerciseHistorySet>> =
        sessionDao.exerciseHistorySets(exerciseId)

    /** Последние 3 завершённые тренировки с этим упражнением — лист «i» активного блока. */
    fun lastExerciseSessions(exerciseId: Long): Flow<List<ExerciseHistorySessionRow>> =
        sessionDao.lastExerciseSessions(exerciseId)

    // ——— Изменения ———
    fun changeGroups(): Flow<List<ChangeGroupRow>> = changeDao.groups()
    fun photosForGroup(groupId: Long): Flow<List<ChangePhoto>> = changeDao.photosForGroup(groupId)

    suspend fun createChangeGroup(name: String): Long =
        changeDao.insertGroup(
            ChangeGroup(name = name, createdAt = System.currentTimeMillis(), isPreset = false)
        )

    /** Путь уже лежит в каталоге приложения (файл создал [importPhoto]): копия не нужна. */
    suspend fun addChangePhoto(groupId: Long, photoPath: String): Long {
        return changeDao.insertPhoto(
            ChangePhoto(groupId = groupId, imagePath = photoPath, takenAt = System.currentTimeMillis())
        )
    }

    /** Удаление фото изменений: файл убирается после успешного удаления строки. */
    suspend fun deleteChangePhoto(id: Long) {
        val photo = changeDao.photoById(id) ?: return
        changeDao.deletePhoto(id)
        File(photo.imagePath).delete()
    }

    /**
     * Открытие группы (E2): строки фото, у которых файл отсутствует (файл
     * удалён вне приложения), удаляются — потоки `photosForGroup` и
     * `changeGroups` дают обновлённые числа.
     */
    suspend fun reconcileGroupPhotos(groupId: Long) {
        changeDao.photosForGroupOnce(groupId)
            .filter { !File(it.imagePath).exists() }
            .forEach { changeDao.deletePhoto(it.id) }
    }

    /**
     * Копирование снимка из галереи в каталог приложения (раздел «Изменения»):
     * побайтовая копия, формат и размер оригинала. Возвращает путь файла.
     */
    suspend fun importPhoto(resolver: android.content.ContentResolver, uri: android.net.Uri): String {
        val dir = changesDir(photosDir)
        dir.mkdirs()
        val target = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        resolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Не открыт поток для $uri" }
            target.outputStream().use { output -> input.copyTo(output) }
        }
        return target.absolutePath
    }

    /**
     * Снимок из галереи во временный каталог: он идёт на экран кадрирования,
     * файл удаляется после выреза или отмены. Возвращает путь файла.
     */
    suspend fun cacheGalleryPhoto(resolver: android.content.ContentResolver, uri: android.net.Uri): String {
        galleryCacheDir.mkdirs()
        val target = File(galleryCacheDir, "gallery_${System.currentTimeMillis()}.dat")
        try {
            target.outputStream().use { it.write(galleryReader.read(resolver, uri)) }
        } catch (e: java.io.IOException) {
            // Обрыв потока: обрубок файла кадрированию не отдаём.
            target.delete()
            throw IllegalStateException("Снимок $uri не скопирован", e)
        }
        return target.absolutePath
    }

    /**
     * Вырез из файла кадрирования (снимок камеры или выбранный из галереи): снимок
     * расшифровывается с уменьшением в степени двойка (длинная сторона
     * расшифрованного меньше двух пределов выреза), поворачивается на [degrees]
     * градусов и вырезается прямоугольником [rect] — координаты в пикселях
     * повёрнутого снимка целого размера. Целая единица 4:3 выреза ограничена
     * пределом длинной стороны и размерами расшифрованного снимка. Вырез
     * сохраняется в каталог фото приложения; результат — путь файла или причина
     * отказа.
     */
    suspend fun cropPhoto(
        source: File,
        rect: CropRect,
        rotatedWidth: Int,
        rotatedHeight: Int,
        degrees: Int,
    ): CropOutcome {
        var sample = 1
        while (maxOf(rotatedWidth, rotatedHeight) / (sample * 2) >= PHOTO_MAX_LONG_SIDE) {
            sample *= 2
        }
        val full = BitmapFactory.decodeFile(source.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return CropOutcome.DecodeFailed
        val rotated = rotateBitmap(full, degrees)
        if (rotated !== full) {
            full.recycle()
        }
        // Координаты выреза пересчитываются в размер расшифрованного снимка:
        // scale — доля расшифрованного снимка от полного, умножаем на неё.
        // Целая единица 4:3 берётся по меньшей из трёх сторон допуска: вырез в
        // полном разрешении, расшифрованный снимок и предел длинной стороны.
        val scale = rotated.width.toFloat() / rotatedWidth
        val unit = minOf(
            (rect.width * scale).toInt() / PHOTO_ASPECT_W,
            (rect.height * scale).toInt() / PHOTO_ASPECT_H,
            rotated.width / PHOTO_ASPECT_W,
            rotated.height / PHOTO_ASPECT_H,
            PHOTO_MAX_LONG_SIDE / PHOTO_ASPECT_W,
        )
        if (unit < 1) {
            // Вырез целиком меньше целой единицы 4:3 расшифрованного снимка.
            return CropOutcome.TooSmall
        }
        val width = unit * PHOTO_ASPECT_W
        val height = unit * PHOTO_ASPECT_H
        val x = (rect.x * scale).toInt().coerceIn(0, rotated.width - width)
        val y = (rect.y * scale).toInt().coerceIn(0, rotated.height - height)
        val crop = Bitmap.createBitmap(rotated, x, y, width, height)
        val dir = exercisesDir(photosDir)
        dir.mkdirs()
        val target = File(dir, "photo_${System.currentTimeMillis()}.webp")
        val saved = photoWriter.write(target, crop)
        if (rotated !== crop) {
            rotated.recycle()
        }
        crop.recycle()
        if (!saved) {
            // Недобитый файл не остаётся: он переживал бы обновления без ссылки в базе.
            target.delete()
            return CropOutcome.WriteFailed
        }
        return CropOutcome.Saved(target.absolutePath)
    }

    private fun rotateBitmap(src: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) {
            return src
        }
        val matrix = android.graphics.Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }
}
