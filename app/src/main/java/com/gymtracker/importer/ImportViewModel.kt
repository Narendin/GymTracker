package com.gymtracker.importer

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Состояние импорта архива: от строки настроек до результата замены. */
sealed class ImportState {
    /** Строка не тронута: подписи нет. */
    object Idle : ImportState()

    /** Архив проверен: открыт диалог подтверждения замены данных. */
    object ReadyToConfirm : ImportState()

    /** Импорт идёт: [done] готовых файлов фото из [total]. */
    data class Working(val done: Int, val total: Int) : ImportState()

    /** База заменена: подпись строки «данные восстановлены». */
    object Done : ImportState()

    /** Импорт не удался: диалог с [message], данные не изменены. */
    data class Failed(val message: String) : ImportState()
}

data class ImportUiState(
    val state: ImportState = ImportState.Idle,
    val dialogOpen: Boolean = false,
)

/**
 * Импорт архива из настроек: выбор файла — системный выбор (SAF), затем
 * подтверждение замены и применение архива фоновой задачей с откатом.
 * Последний URI хранится для повтора после ошибки.
 */
class ImportViewModel(
    private val importer: ArchiveImporter,
    /** Читаемый файл архива по URI выбора; автотест подставляет свой файл. */
    private val archiveFile: (Uri) -> File?,
) : ViewModel() {

    private val _ui = MutableStateFlow(ImportUiState())
    val ui: StateFlow<ImportUiState> = _ui.asStateFlow()

    private var lastUri: Uri? = null
    private var lastFile: File? = null
    private var job: Job? = null

    /** Проверить выбранный архив и показать диалог подтверждения замены. */
    fun select(uri: Uri) {
        lastUri = uri
        lastFile = null
        job?.cancel()
        job = viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) { archiveFile(uri) }
                if (file == null) {
                    fail("Не удалось прочитать выбранный файл.")
                    return@launch
                }
                withContext(Dispatchers.IO) { readCheckedArchive(file) }
                lastFile = file
                _ui.value = ImportUiState(ImportState.ReadyToConfirm, dialogOpen = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ArchiveInvalidException) {
                fail(e.message ?: BROKEN_MESSAGE)
            } catch (e: Exception) {
                fail("Не удалось прочитать выбранный файл.")
            }
        }
    }

    /** Подтвердить замену: применить архив одной транзакцией с откатом. */
    fun confirm() {
        val file = lastFile ?: return
        _ui.value = ImportUiState(ImportState.Working(0, 0), dialogOpen = true)
        job = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    importer.applyImport(file) { done, total ->
                        _ui.value = ImportUiState(ImportState.Working(done, total), dialogOpen = true)
                    }
                }
                _ui.value = ImportUiState(ImportState.Done, dialogOpen = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ArchiveInvalidException) {
                fail(e.message ?: BROKEN_MESSAGE)
            } catch (e: Exception) {
                fail("Импорт не удался. Данные не изменены.")
            }
        }
    }

    /** Повторить импорт последнего выбранного файла. */
    fun retry() {
        val uri = lastUri ?: return
        select(uri)
    }

    /** Отменить подтверждение или импорт: состояние возвращается к строке. */
    fun cancel() {
        job?.cancel()
        job = null
        _ui.value = ImportUiState(ImportState.Idle, dialogOpen = false)
    }

    /** Закрыть диалог ошибки: подпись строки «не удалось» остаётся. */
    fun dismiss() {
        _ui.value = _ui.value.copy(dialogOpen = false)
    }

    private fun fail(message: String) {
        _ui.value = ImportUiState(ImportState.Failed(message), dialogOpen = true)
    }
}

/** Подпись строки «Импорт архива» по состоянию. */
fun importRowLabel(state: ImportState): String = when (state) {
    ImportState.Idle, ImportState.ReadyToConfirm -> ""
    is ImportState.Working -> "импорт…"
    ImportState.Done -> "данные восстановлены"
    is ImportState.Failed -> "не удалось"
}