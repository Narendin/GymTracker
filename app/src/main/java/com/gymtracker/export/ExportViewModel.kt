package com.gymtracker.export

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Состояние экспорта архива: от строки настроек до результата записи. */
sealed class ExportState {
    /** Строка не тронута: подписи нет. */
    object Idle : ExportState()

    /** Архив пишется: [done] готовых записей из [total]. */
    data class Working(val done: Int, val total: Int) : ExportState()

    /** Архив записан: подпись строки «архив сохранён». */
    object Done : ExportState()

    /** Запись не удалась: диалог с «Повторить». */
    object Failed : ExportState()
}

data class ExportUiState(
    val state: ExportState = ExportState.Idle,
    val dialogOpen: Boolean = false,
)

/**
 * Экспорт архива из настроек: выбор места — системный выбор (SAF),
 * запись — фоновая задача с отменой. Последний URI хранится для повтора
 * после ошибки.
 */
class ExportViewModel(
    private val exporter: ArchiveExporter,
    private val openOutput: (Uri) -> OutputStream?,
) : ViewModel() {

    private val _ui = MutableStateFlow(ExportUiState())
    val ui: StateFlow<ExportUiState> = _ui.asStateFlow()

    private var lastUri: Uri? = null
    private var job: Job? = null

    /** Записать архив в файл, выбранный пользователем; отменить — [cancel]. */
    fun export(uri: Uri) {
        lastUri = uri
        job?.cancel()
        _ui.value = ExportUiState(ExportState.Working(0, 0), dialogOpen = true)
        job = viewModelScope.launch {
            try {
                val archive = exporter.buildArchive(System.currentTimeMillis())
                val out = withContext(Dispatchers.IO) { openOutput(uri) }
                if (out == null) {
                    _ui.value = ExportUiState(ExportState.Failed, dialogOpen = true)
                    return@launch
                }
                withContext(Dispatchers.IO) {
                    exporter.writeArchive(archive, out) { done, total ->
                        _ui.value = ExportUiState(ExportState.Working(done, total), dialogOpen = true)
                    }
                }
                _ui.value = ExportUiState(ExportState.Done, dialogOpen = false)
            } catch (e: CancellationException) {
                // Отмена пользователем: состояние сбрасывается в cancel().
                throw e
            } catch (e: Exception) {
                _ui.value = ExportUiState(ExportState.Failed, dialogOpen = true)
            }
        }
    }

    /** Повторить запись в последний выбранный файл. */
    fun retry() {
        val uri = lastUri ?: return
        export(uri)
    }

    /** Отменить запись: состояние возвращается к строке без подписи. */
    fun cancel() {
        job?.cancel()
        job = null
        _ui.value = ExportUiState(ExportState.Idle, dialogOpen = false)
    }

    /** Закрыть диалог ошибки: подпись строки остаётся «не удалось». */
    fun dismiss() {
        _ui.value = _ui.value.copy(dialogOpen = false)
    }
}

/** Подпись строки «Экспорт» по состоянию. */
fun exportRowLabel(state: ExportState): String = when (state) {
    ExportState.Idle -> ""
    is ExportState.Working -> "экспорт…"
    ExportState.Done -> "архив сохранён"
    ExportState.Failed -> "не удалось"
}