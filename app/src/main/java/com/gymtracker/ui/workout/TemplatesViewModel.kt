package com.gymtracker.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymtracker.data.GymRepository
import com.gymtracker.data.PickerTarget
import com.gymtracker.util.exercisesLabel
import com.gymtracker.util.russianAlphaKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Строка списка шаблонов: название и число живых упражнений. */
data class TemplateRowUi(
    val id: Long,
    val name: String,
    val exercisesLabel: String,
)

/** Диалог/лист действия над шаблоном: id шаблона и заголовок «Название · N упражнений». */
data class TemplateActionUi(
    val id: Long,
    val title: String,
)

/** Состояние списка шаблонов (A7) с листом действий, диалогом переименования и подтверждением удаления. */
data class TemplatesUiState(
    val rows: List<TemplateRowUi> = emptyList(),
    val actions: TemplateActionUi? = null,
    val rename: TemplateActionUi? = null,
    val renameText: String = "",
    val deleteConfirm: TemplateActionUi? = null,
)

/** Строка редактора шаблона (A8): упражнение, его мышцы и состояние строки. */
data class EditorRowUi(
    val rowId: Long,
    val exerciseId: Long,
    val name: String,
    /** Мышцы строкой под названием: «спина · бицепс»; у удалённого упражнения пусто. */
    val caption: String,
    /** Упражнение мягко удалено: строка серая с пометкой «Упражнение удалено». */
    val isDeleted: Boolean,
    val imagePath: String?,
    val isFocused: Boolean,
)

/** Состояние редактора шаблона. */
data class EditorUiState(
    val templateId: Long = 0L,
    val title: String = "",
    val titleText: String = "",
    val sub: String = "",
    val rows: List<EditorRowUi> = emptyList(),
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TemplatesViewModel(private val repo: GymRepository) : ViewModel() {

    // Открытый в редакторе шаблон; 0 — редактор закрыт.
    private val editorId = MutableStateFlow(0L)
    // Текст названия в поле редактора (A8): правка сохраняется сразу.
    private val editorTitleText = MutableStateFlow("")
    // Строка редактора в фокусе (A8f); 0 — фокуса нет. Живое состояние экрана, в базу не пишется.
    private val focusRowId = MutableStateFlow(0L)
    // Шаблон, для которого открыт лист действий (A7a); 0 — лист закрыт.
    private val actionId = MutableStateFlow(0L)
    // Шаблон, открытый для переименования (A7b), и набранный в диалоге текст.
    private val renameId = MutableStateFlow(0L)
    private val renameText = MutableStateFlow("")
    // Шаблон, удаление которого подтверждается (A7c); 0 — диалога нет.
    private val deleteId = MutableStateFlow(0L)

    /** Строки списка по русскому алфавиту: порядок считает Kotlin, SQLite кириллицу не сортирует. */
    private val sortedRows: Flow<List<TemplateRowUi>> = repo.templateRows().map { rows ->
        rows.map { TemplateRowUi(it.id, it.name, exercisesLabel(it.exerciseCount)) }
            .sortedBy { russianAlphaKey(it.name) }
    }

    val listState: StateFlow<TemplatesUiState> = combine(
        sortedRows,
        combine(actionId, renameId, deleteId, renameText) { action, rename, delete, text ->
            action to Triple(rename, delete, text)
        },
    ) { rows, dialog ->
        val action = dialog.first
        val rename = dialog.second.first
        val delete = dialog.second.second
        val text = dialog.second.third
        TemplatesUiState(
            rows = rows,
            actions = rows.actionTitle(action),
            rename = rows.actionTitle(rename),
            renameText = if (rename != 0L) text else "",
            deleteConfirm = rows.actionTitle(delete),
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        TemplatesUiState(),
    )

    val editorState: StateFlow<EditorUiState> = editorId.flatMapLatest { id ->
        if (id == 0L) {
            flowOf(EditorUiState())
        } else {
            combine(
                repo.templateName(id),
                repo.rowsForTemplate(id),
                repo.muscleLabels(),
                focusRowId,
                editorTitleText,
            ) { name, rows, labels, focus, titleText ->
                val byId = labels.groupBy { it.exerciseId }
                val liveCount = rows.count { !it.exercise.isDeleted }
                EditorUiState(
                    templateId = id,
                    title = name ?: "",
                    titleText = titleText,
                    sub = exercisesLabel(liveCount),
                    rows = rows.map { entry ->
                        EditorRowUi(
                            rowId = entry.item.id,
                            exerciseId = entry.item.exerciseId,
                            name = entry.exercise.name,
                            caption = byId[entry.item.exerciseId]
                                ?.joinToString(" · ") { it.muscle.lowercase() } ?: "",
                            isDeleted = entry.exercise.isDeleted,
                            imagePath = entry.exercise.imagePath,
                            isFocused = focus == entry.item.id,
                        )
                    },
                )
            }
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        EditorUiState(),
    )

    private fun List<TemplateRowUi>.actionTitle(id: Long): TemplateActionUi? =
        firstOrNull { it.id == id }?.let { TemplateActionUi(it.id, "${it.name} · ${it.exercisesLabel}") }

    /** Открыть редактор шаблона; фокус строки сбрасывается, поле названия заполняется текущим именем. */
    fun openEditor(templateId: Long) {
        editorId.value = templateId
        focusRowId.value = 0L
        viewModelScope.launch {
            editorTitleText.value = repo.templateNameOnce(templateId) ?: ""
        }
    }

    /** Правка названия в поле редактора: сохраняется сразу, пустое поле не пишется. */
    fun setEditorTitle(text: String) {
        editorTitleText.value = text
        val id = editorId.value
        val name = text.trim()
        if (id != 0L && name.isNotEmpty()) {
            viewModelScope.launch { repo.renameTemplate(id, name) }
        }
    }

    fun closeEditor() {
        editorId.value = 0L
    }

    /** Пустой шаблон «Новый шаблон» с переходом в редактор. */
    fun createTemplate(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            onCreated(repo.createTemplate("Новый шаблон"))
        }
    }

    /** «Добавить упражнение» в редакторе: выбор уходит в строку этого шаблона. */
    fun openPicker() {
        repo.pickerTarget.value = PickerTarget.TEMPLATE
        repo.pickerPlanTemplateId.value = editorId.value
    }

    /** Тап по строке редактора даёт фокус, повторный тап по той же строке снимает его. */
    fun focusRow(rowId: Long) {
        focusRowId.value = if (focusRowId.value == rowId) 0L else rowId
    }

    /** «Удалить» в строке редактора: строка убирается из шаблона сразу, подтверждения нет. */
    fun deleteRow(rowId: Long) {
        viewModelScope.launch { repo.removeTemplateRow(rowId) }
        focusRowId.value = 0L
    }

    /** Новый порядок строк после перетаскивания ручки «≡». */
    fun applyOrder(rowIds: List<Long>) {
        val templateId = editorId.value
        viewModelScope.launch { repo.applyTemplateOrder(templateId, rowIds) }
    }

    /** Карандаш в строке списка: лист действий (A7a). */
    fun openActions(templateId: Long) {
        actionId.value = templateId
    }

    fun closeActions() {
        actionId.value = 0L
    }

    /** «Копировать»: строка «Название Копия» с тем же порядком упражнений. */
    fun copyTemplate(templateId: Long) {
        viewModelScope.launch {
            repo.copyTemplate(templateId)
            actionId.value = 0L
        }
    }

    /** «Переименовать» из листа: поле с текущим названием. */
    fun openRename(templateId: Long) {
        renameId.value = templateId
        renameText.value = listState.value.rows.firstOrNull { it.id == templateId }?.name ?: ""
        actionId.value = 0L
    }

    fun setRenameText(text: String) {
        renameText.value = text
    }

    /** «Сохранить»: пустое поле не сохраняется. */
    fun saveRename() {
        val id = renameId.value
        val name = renameText.value.trim()
        if (id == 0L || name.isEmpty()) {
            renameId.value = 0L
            return
        }
        viewModelScope.launch {
            repo.renameTemplate(id, name)
            renameId.value = 0L
        }
    }

    fun cancelRename() {
        renameId.value = 0L
    }

    /** «Удалить» из листа: подтверждение (A7c). */
    fun requestDelete(templateId: Long) {
        deleteId.value = templateId
        actionId.value = 0L
    }

    fun confirmDelete() {
        val id = deleteId.value
        deleteId.value = 0L
        if (id == 0L) return
        viewModelScope.launch {
            repo.deleteTemplate(id)
            if (editorId.value == id) editorId.value = 0L
        }
    }

    fun cancelDelete() {
        deleteId.value = 0L
    }
}
