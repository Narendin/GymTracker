package com.gymtracker.export

import kotlinx.serialization.Serializable

/**
 * Номер версии формата архива. Поднимается, только когда структура JSON
 * действительно изменилась (переименование поля, смена типа, разделение
 * таблицы): в старом архиве поля новой структуры нет, импорт подставляет
 * значение по умолчанию. Добавление новой сущности или поля версию не
 * поднимает: у старых архивов таких полей нет, и они читаются с дефолтами.
 */
const val ARCHIVE_SCHEMA_VERSION = 1

/** Фото внутри архива: путь в ZIP относительно корня архива. */
const val ARCHIVE_PHOTOS_ROOT = "photos"

/** Верхний уровень архива: версия формата, время выгрузки и данные базы. */
@Serializable
data class ArchiveDto(
    val schemaVersion: Int = ARCHIVE_SCHEMA_VERSION,
    val exportedAt: Long,
    val data: ArchiveDataDto,
)

/**
 * Снимок базы для архива. Все списки по умолчанию пусты: архив более старой
 * версии без новой сущности читается без миграций формата.
 */
@Serializable
data class ArchiveDataDto(
    /** Тема приложения по имени; null — настройка ещё не менялась. */
    val themeMode: String? = null,
    val muscleAreas: List<AreaDto> = emptyList(),
    val muscles: List<MuscleDto> = emptyList(),
    val exercises: List<ExerciseDto> = emptyList(),
    val exerciseMuscles: List<ExerciseMuscleDto> = emptyList(),
    val sessions: List<SessionDto> = emptyList(),
    val sessionExercises: List<SessionExerciseDto> = emptyList(),
    val sets: List<SetDto> = emptyList(),
    val templates: List<TemplateDto> = emptyList(),
    val templateExercises: List<TemplateExerciseDto> = emptyList(),
    val changeGroups: List<ChangeGroupDto> = emptyList(),
    val changePhotos: List<ChangePhotoDto> = emptyList(),
)

@Serializable
data class AreaDto(val id: Long, val name: String)

@Serializable
data class MuscleDto(val id: Long, val name: String, val areaId: Long)

/**
 * Упражнение архива. [imagePath] — путь фото внутри архива
 * (`photos/Exercises/имя`) либо null, если файла нет; абсолютный путь
 * устройства в архив не попадает.
 */
@Serializable
data class ExerciseDto(
    val id: Long,
    val name: String,
    val type: String,
    val imagePath: String? = null,
    val isDeleted: Boolean,
    val isHidden: Boolean,
    val isBodyweight: Boolean,
    val machineWeightKg: Double,
)

@Serializable
data class ExerciseMuscleDto(
    val exerciseId: Long,
    val muscleId: Long,
    val role: String,
)

@Serializable
data class SessionDto(
    val id: Long,
    val startMillis: Long,
    val finishedAtMillis: Long? = null,
    val comment: String? = null,
    val templateId: Long? = null,
)

@Serializable
data class SessionExerciseDto(
    val id: Long,
    val sessionId: Long,
    val exerciseId: Long,
    val orderInSession: Int,
    val status: String,
    val comment: String? = null,
)

@Serializable
data class SetDto(
    val id: Long,
    val workoutExerciseId: Long,
    val orderInExercise: Int,
    val weightKg: Double,
    val reps: Int,
    /** Записанный в подход вес тренажёра; старые архивы читаются с дефолтом 0. */
    val machineWeightKg: Double = 0.0,
)

@Serializable
data class TemplateDto(val id: Long, val name: String)

@Serializable
data class TemplateExerciseDto(
    val id: Long,
    val templateId: Long,
    val exerciseId: Long,
    val orderInTemplate: Int,
)

@Serializable
data class ChangeGroupDto(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val isPreset: Boolean,
)

/** Снимок раздела «Изменения»; [imagePath] — путь фото внутри архива. */
@Serializable
data class ChangePhotoDto(
    val id: Long,
    val groupId: Long,
    val imagePath: String,
    val takenAt: Long,
)