package com.gymtracker.ui.exercise

import android.content.ContentResolver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.gymtracker.data.GymRepository
import com.gymtracker.data.Muscle
import com.gymtracker.util.formatDateFull
import com.gymtracker.util.formatSetChip
import com.gymtracker.util.formatWeight
import com.gymtracker.util.russianAlphaKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExerciseMuscleUi(val muscleId: Long, val name: String, val role: String)

data class HistoryRowUi(val sessionId: Long, val dateLabel: String, val chips: List<String>)

data class ExerciseCardUiState(
    val exerciseId: Long = 0,
    val fromLabel: String = "← Мышцы",
    val name: String = "",
    val imagePath: String? = null,
    val muscles: List<ExerciseMuscleUi> = emptyList(),
    /** Точки графика: метрики за каждую завершённую тренировку с упражнением. */
    val points: List<ExerciseChartPoint> = emptyList(),
    val history: List<HistoryRowUi> = emptyList(),
    val isBodyweight: Boolean = false,
    /** Вес тренажёра упражнения в кг; 0 — веса тренажёра нет. */
    val machineWeightKg: Double = 0.0,
    val showDeleteConfirm: Boolean = false,
    val showPhotoViewer: Boolean = false,
)

data class ExerciseFormUiState(
    val open: Boolean = false,
    val editingId: Long? = null,
    val name: String = "",
    val photoPath: String? = null,
    val primaryIds: List<Long> = emptyList(),
    val secondaryIds: List<Long> = emptyList(),
    val allMuscles: List<Muscle> = emptyList(),
    val isBodyweight: Boolean = false,
    /** Вес тренажёра (кг) текстом; пустая строка — 0. */
    val machineWeightText: String = "",
    /** Диалог выхода с несохранёнными изменениями открыт. */
    val showLeaveDialog: Boolean = false,
)

/**
 * Валидация обязательных полей формы: название и хотя бы одна основная мышца.
 * Возвращает сообщение об ошибке или null, если форма валидна.
 */
fun formValidationError(name: String, primaryIds: List<Long>): String? {
    if (name.trim().isEmpty()) return "Введите название"
    if (primaryIds.isEmpty()) return "Выберите хотя бы одну основную мышцу"
    return null
}

/** C3 — карточка упражнения; C2/C3c — форма создания/редактирования; лист фото (C3a) — в форме. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ExerciseViewModel(private val repo: GymRepository) : ViewModel() {

    private val card = MutableStateFlow(ExerciseCardUiState())
    private val form = MutableStateFlow(ExerciseFormUiState())

    /** Снимок формы при открытии: сравнение с ним определяет несохранённые изменения. */
    private var formBaseline: ExerciseFormUiState? = null

    val cardState: StateFlow<ExerciseCardUiState> = card
        .flatMapLatest { state ->
            if (state.exerciseId == 0L) {
                kotlinx.coroutines.flow.flow { emit(state) }
            } else {
                combine(
                    repo.exerciseById(state.exerciseId),
                    repo.musclesForExercise(state.exerciseId),
                    repo.exerciseChartSets(state.exerciseId),
                    repo.exerciseHistorySets(state.exerciseId),
                ) { exercise, muscles, chartSets, sets ->
                    val bw = exercise?.isBodyweight ?: false
                    val machine = exercise?.machineWeightKg ?: 0.0
                    state.copy(
                        name = exercise?.name ?: state.name,
                        imagePath = exercise?.imagePath,
                        isBodyweight = bw,
                        machineWeightKg = machine,
                        muscles = muscles.map { ExerciseMuscleUi(it.muscleId, it.name, it.role.name) },
                        points = buildChartPoints(chartSets),
                        history = sets
                            .groupBy { it.sessionId }
                            .entries
                            .sortedByDescending { (id, rows) -> rows.first().startMillis }
                            .map { (sessionId, rows) ->
                                HistoryRowUi(
                                    sessionId = sessionId,
                                    dateLabel = formatDateFull(rows.first().startMillis),
                                    chips = rows
                                        .sortedBy { it.orderInExercise }
                                        .map { formatSetChip(it.weightKg, it.reps, bw, machine, it.machineWeightKg) },
                                )
                            },
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ExerciseCardUiState())

    val formState: StateFlow<ExerciseFormUiState> = form
        .stateIn(viewModelScope, SharingStarted.Eagerly, ExerciseFormUiState())

    fun openCard(exerciseId: Long, fromLabel: String) {
        card.value = card.value.copy(exerciseId = exerciseId, fromLabel = fromLabel)
    }

    fun closeCard() {
        card.value = card.value.copy(exerciseId = 0L, showDeleteConfirm = false, showPhotoViewer = false)
    }

    // ——— C3: полноэкранный просмотр фото (без правки) ———
    /** Открыть просмотр. Снимок в объединённом состоянии UI приходит из Room, поэтому
     * доступность снимка проверяет экран (тап кликабелен при снимке, диалог открыт
     * при showPhotoViewer и снимке); здесь флаг поднимается безусловно. */
    fun openPhotoViewer() {
        card.value = card.value.copy(showPhotoViewer = true)
    }

    /** Свайп вверх или «назад» закрывает просмотр. */
    fun closePhotoViewer() {
        card.value = card.value.copy(showPhotoViewer = false)
    }

    // ——— C3b: удаление (мягкое) ———
    fun requestDelete() {
        card.value = card.value.copy(showDeleteConfirm = true)
    }

    fun cancelDelete() {
        card.value = card.value.copy(showDeleteConfirm = false)
    }

    fun confirmDelete() {
        val id = card.value.exerciseId
        if (id == 0L) return
        viewModelScope.launch {
            repo.softDeleteExercise(id)
            card.value = card.value.copy(showDeleteConfirm = false, exerciseId = 0L)
        }
    }

    // ——— C2/C3c: форма ———
    /** Выбор из галереи в форме: файл во временный каталог на фоновом потоке, затем
     * кадрирование; переход и сообщение — на главном потоке. */
    fun onFormPickedPhoto(resolver: ContentResolver, uri: Uri, onSource: (String) -> Unit, onFailure: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val path = try {
                repo.cacheGalleryPhoto(resolver, uri)
            } catch (e: Exception) {
                // Битый или оборванный URI: кадрирование не открывается, файл-обрубок удалён в репозитории.
                withContext(Dispatchers.Main) { onFailure("Снимок из галереи не скопирован") }
                return@launch
            }
            withContext(Dispatchers.Main) { onSource(path) }
        }
    }

    /** Вырез с экрана кадрирования: файл уже сохранён в каталоге фото приложения. */
    fun onFormCroppedPhoto(path: String) {
        form.value = form.value.copy(photoPath = path)
    }

    fun deleteFormPhoto() {
        form.value = form.value.copy(photoPath = null)
    }

    /** initialMuscleId — основная мышца из экрана «Мышцы»; null, если область не открыта. */
    fun openFormCreate(initialMuscleId: Long?) {
        viewModelScope.launch {
            // Порядок для формы — по алфавиту; порядок каталога остаётся на экране мышц.
            val muscles = repo.allMuscles().first().sortedBy { russianAlphaKey(it.name) }
            val state = ExerciseFormUiState(
                open = true,
                editingId = null,
                primaryIds = listOfNotNull(initialMuscleId),
                allMuscles = muscles,
            )
            form.value = state
            formBaseline = state
        }
    }

    fun openFormEdit(exerciseId: Long) {
        viewModelScope.launch {
            val exercise = repo.exerciseByIdOnce(exerciseId)
            val muscles = repo.allMuscles().first().sortedBy { russianAlphaKey(it.name) }
            val links = repo.linksForExercise(exerciseId).first()
            val state = ExerciseFormUiState(
                open = true,
                editingId = exerciseId,
                name = exercise?.name ?: "",
                photoPath = exercise?.imagePath,
                primaryIds = links.filter { it.role.name == "PRIMARY" }.map { it.muscleId },
                secondaryIds = links.filter { it.role.name == "SECONDARY" }.map { it.muscleId },
                allMuscles = muscles,
                isBodyweight = exercise?.isBodyweight ?: false,
                // Вес тренажёра 0 остаётся пустым полем: поле задаёт добавку к весу подхода.
                machineWeightText = exercise?.machineWeightKg
                    ?.takeIf { it > 0.0 }
                    ?.let { formatWeight(it) }
                    ?: "",
            )
            form.value = state
            formBaseline = state
        }
    }

    fun closeForm() {
        form.value = form.value.copy(open = false, showLeaveDialog = false)
        formBaseline = null
    }

    /**
     * Выход из формы: если есть несохранённые изменения — открыть диалог
     * подтверждения и вернуть true (выход не выполнен), иначе false.
     */
    fun requestLeave(): Boolean {
        if (!hasUnsavedChanges()) return false
        form.value = form.value.copy(showLeaveDialog = true)
        return true
    }

    fun cancelLeave() {
        form.value = form.value.copy(showLeaveDialog = false)
    }

    /** «Выйти без сохранения»: изменения отбрасываются, форма закрывается. */
    fun discardLeave() {
        closeForm()
    }

    /** Форма изменена относительно снимка при открытии; мышцы сравниваются как множества. */
    private fun hasUnsavedChanges(): Boolean {
        val base = formBaseline ?: return false
        val current = form.value
        return current.name != base.name ||
            current.photoPath != base.photoPath ||
            current.primaryIds.toSet() != base.primaryIds.toSet() ||
            current.secondaryIds.toSet() != base.secondaryIds.toSet() ||
            current.isBodyweight != base.isBodyweight ||
            current.machineWeightText != base.machineWeightText
    }

    fun setFormName(value: String) {
        form.value = form.value.copy(name = value)
    }

    fun togglePrimary(muscleId: Long) {
        val list = form.value.primaryIds
        form.value = form.value.copy(
            primaryIds = if (muscleId in list) list - muscleId else list + muscleId,
            secondaryIds = form.value.secondaryIds - muscleId,
        )
    }

    fun toggleSecondary(muscleId: Long) {
        val list = form.value.secondaryIds
        form.value = form.value.copy(
            secondaryIds = if (muscleId in list) list - muscleId else list + muscleId,
            primaryIds = form.value.primaryIds - muscleId,
        )
    }

    fun setFormBodyweight(value: Boolean) {
        form.value = form.value.copy(isBodyweight = value)
    }

    fun setFormMachineWeight(value: String) {
        form.value = form.value.copy(machineWeightText = value)
    }

    /**
     * Сохранение формы. Возвращает сообщение об ошибке валидации или null,
     * если сохранение запущено (пустое название и отсутствие основной мышцы
     * отклоняются: exercise без основной мышцы теряется — не находится ни на
     * экране мышц, ни в выборе тренировки).
     */
    fun saveForm(): String? {
        val state = form.value
        formValidationError(state.name, state.primaryIds)?.let { return it }
        val name = state.name.trim()
        // Пустое или нечисловое значение — вес тренажёра 0.
        val machine = state.machineWeightText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        viewModelScope.launch {
            val id = state.editingId
            if (id == null) {
                repo.createExercise(name, state.primaryIds, state.secondaryIds, state.photoPath, state.isBodyweight, machine)
            } else {
                repo.updateExercise(id, name, state.primaryIds, state.secondaryIds, state.photoPath, state.isBodyweight, machine)
            }
            formBaseline = null
            form.value = form.value.copy(open = false, showLeaveDialog = false)
        }
        return null
    }
}
