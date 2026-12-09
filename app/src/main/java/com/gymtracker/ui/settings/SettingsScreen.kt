package com.gymtracker.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.gymtracker.BuildConfig
import com.gymtracker.export.ExportState
import com.gymtracker.export.ExportViewModel
import com.gymtracker.export.archiveFileName
import com.gymtracker.export.exportRowLabel
import com.gymtracker.importer.ImportState
import com.gymtracker.importer.ImportViewModel
import com.gymtracker.importer.importRowLabel
import com.gymtracker.settings.SettingsStore
import com.gymtracker.settings.ThemeMode
import com.gymtracker.ui.components.OutlinedSmallButton
import com.gymtracker.ui.components.PrimaryButton
import com.gymtracker.ui.components.ScreenTitle
import com.gymtracker.ui.theme.LocalGymPalette
import com.gymtracker.update.UpdateState
import com.gymtracker.update.UpdateViewModel
import com.gymtracker.update.formatReleaseDate
import com.gymtracker.update.updateRowLabel

/** testTag для автотестов. */
const val TAG_EXPORT_ROW = "export_row"
const val TAG_EXPORT_PROGRESS = "export_progress"
const val TAG_EXPORT_CANCEL = "export_cancel_button"
const val TAG_EXPORT_RETRY = "export_retry_button"
const val TAG_EXPORT_CLOSE = "export_close_button"
const val TAG_IMPORT_ROW = "import_row"
const val TAG_IMPORT_CONFIRM = "import_confirm_button"
const val TAG_IMPORT_CANCEL_CONFIRM = "import_cancel_confirm_button"
const val TAG_IMPORT_PROGRESS = "import_progress"
const val TAG_IMPORT_CANCEL = "import_cancel_button"
const val TAG_IMPORT_RETRY = "import_retry_button"
const val TAG_IMPORT_CLOSE = "import_close_button"
const val TAG_THEME_DARK = "theme_dark"
const val TAG_THEME_LIGHT = "theme_light"
const val TAG_THEME_SYSTEM = "theme_system"
const val TAG_UPDATE_ROW = "update_row"
const val TAG_UPDATE_PRIMARY_BUTTON = "update_primary_button"
const val TAG_UPDATE_SECONDARY_BUTTON = "update_secondary_button"

/** D1. Настройки: тема, экспорт архива, проверка обновлений, о приложении. */
@Composable
fun SettingsScreen(
    settings: SettingsStore,
    updateVm: UpdateViewModel,
    exportVm: ExportViewModel,
    importVm: ImportViewModel,
) {
    val palette = LocalGymPalette.current
    val mode = settings.themeMode.collectAsState()
    val ui = updateVm.ui.collectAsState()
    val exportUi = exportVm.ui.collectAsState()
    val importUi = importVm.ui.collectAsState()
    // Системный выбор места: файл создаётся на стороне пользователя,
    // разрешение на хранилище не нужно.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> uri?.let(exportVm::export) }
    // Системный выбор файла архива: читается приложением, разрешение не нужно.
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(importVm::select) }

    // Экран прокручивается, как все остальные: содержимое может быть выше экрана.
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenTitle("Настройки")
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            SectionLabel("Тема")
            ThemeOption("Тёмная", ThemeMode.DARK, mode.value, settings, Modifier.testTag(TAG_THEME_DARK))
            ThemeOption("Светлая", ThemeMode.LIGHT, mode.value, settings, Modifier.testTag(TAG_THEME_LIGHT))
            ThemeOption("Как в системе", ThemeMode.SYSTEM, mode.value, settings, Modifier.testTag(TAG_THEME_SYSTEM))

            SectionLabel("Данные")
            SettingsRow(
                "Экспорт",
                exportRowLabel(exportUi.value.state),
                enabled = true,
                onClick = { exportLauncher.launch(archiveFileName(System.currentTimeMillis())) },
                modifier = Modifier.testTag(TAG_EXPORT_ROW),
            )
            SettingsRow(
                "Импорт архива",
                importRowLabel(importUi.value.state),
                enabled = true,
                onClick = { importLauncher.launch(arrayOf("*/*")) },
                modifier = Modifier.testTag(TAG_IMPORT_ROW),
            )
            SettingsRow(
                "Проверка обновлений",
                updateRowLabel(ui.value.state, BuildConfig.VERSION_NAME),
                enabled = true,
                onClick = { updateVm.check() },
                modifier = Modifier.testTag(TAG_UPDATE_ROW),
            )

            SectionLabel("О приложении")
            SettingsRow("Версия", BuildConfig.VERSION_NAME, enabled = true)
            Spacer(Modifier.height(16.dp))
        }
    }

    if (ui.value.dialogOpen) {
        UpdateDialog(ui.value.state, BuildConfig.DEBUG, updateVm)
    }

    if (exportUi.value.dialogOpen) {
        ExportDialog(exportUi.value.state, exportVm)
    }

    if (importUi.value.dialogOpen) {
        ImportDialog(importUi.value.state, importVm)
    }
}

/**
 * Диалог экспорта: прогресс записи («Экспортируем…») либо ошибка записи
 * («Экспорт не удался») с повтором. Успех закрывает диалог: подпись
 * «архив сохранён» остаётся в строке настроек.
 */
@Composable
private fun ExportDialog(state: ExportState, vm: ExportViewModel) {
    val palette = LocalGymPalette.current
    // «Назад» при записи отменяет её; при ошибке просто закрывает диалог,
    // подпись строки «не удалось» остаётся.
    val dismissOnBack: () -> Unit = {
        if (state is ExportState.Working) vm.cancel() else vm.dismiss()
    }
    Dialog(onDismissRequest = dismissOnBack) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.panel2)
                .padding(16.dp),
        ) {
            when (state) {
                is ExportState.Working -> {
                    Text(
                        "Экспортируем",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text,
                    )
                    Text(
                        "Пишем архив: данные и фото…",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        fontSize = 14.sp,
                        color = palette.muted,
                    )
                    LinearProgressIndicator(
                        progress = {
                            if (state.total > 0) state.done.toFloat() / state.total else 0f
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag(TAG_EXPORT_PROGRESS),
                        color = palette.accent,
                        trackColor = palette.panel,
                    )
                    PrimaryButton("Отмена", onClick = { vm.cancel() }, modifier = Modifier.testTag(TAG_EXPORT_CANCEL))
                }
                ExportState.Failed -> {
                    Text(
                        "Экспорт не удался",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text,
                    )
                    Text(
                        "Не удалось записать архив. Проверьте выбранное место и повторите.",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        fontSize = 14.sp,
                        color = palette.muted,
                    )
                    PrimaryButton("Повторить", onClick = { vm.retry() }, modifier = Modifier.testTag(TAG_EXPORT_RETRY))
                    Spacer(Modifier.height(8.dp))
                    OutlinedSmallButton("Закрыть", onClick = { vm.dismiss() }, modifier = Modifier.testTag(TAG_EXPORT_CLOSE))
                }
                else -> Unit
            }
        }
    }
}

/**
 * Диалог импорта: подтверждение замены («Заменить данные?»), прогресс
 * («Импортируем…») либо ошибка («Импорт не удался») с повтором. Успех
 * закрывает диалог: подпись «данные восстановлены» остаётся в строке.
 */
@Composable
private fun ImportDialog(state: ImportState, vm: ImportViewModel) {
    val palette = LocalGymPalette.current
    // «Назад» во время импорта отменяет его; иначе просто закрывает диалог.
    val dismissOnBack: () -> Unit = {
        if (state is ImportState.Working) vm.cancel() else vm.dismiss()
    }
    Dialog(onDismissRequest = dismissOnBack) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.panel2)
                .padding(16.dp),
        ) {
            when (state) {
                ImportState.ReadyToConfirm -> {
                    Text(
                        "Заменить данные?",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text,
                    )
                    Text(
                        "Все текущие данные будут заменены данными архива.",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        fontSize = 14.sp,
                        color = palette.danger,
                    )
                    PrimaryButton("Заменить", onClick = { vm.confirm() }, modifier = Modifier.testTag(TAG_IMPORT_CONFIRM))
                    Spacer(Modifier.height(8.dp))
                    OutlinedSmallButton("Отмена", onClick = { vm.cancel() }, modifier = Modifier.testTag(TAG_IMPORT_CANCEL_CONFIRM))
                }
                is ImportState.Working -> {
                    Text(
                        "Импортируем",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text,
                    )
                    Text(
                        "Восстанавливаем данные и фото…",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        fontSize = 14.sp,
                        color = palette.muted,
                    )
                    LinearProgressIndicator(
                        progress = {
                            if (state.total > 0) state.done.toFloat() / state.total else 0f
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag(TAG_IMPORT_PROGRESS),
                        color = palette.accent,
                        trackColor = palette.panel,
                    )
                    PrimaryButton("Отмена", onClick = { vm.cancel() }, modifier = Modifier.testTag(TAG_IMPORT_CANCEL))
                }
                is ImportState.Failed -> {
                    Text(
                        "Импорт не удался",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text,
                    )
                    Text(
                        state.message,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        fontSize = 14.sp,
                        color = palette.muted,
                    )
                    PrimaryButton("Повторить", onClick = { vm.retry() }, modifier = Modifier.testTag(TAG_IMPORT_RETRY))
                    Spacer(Modifier.height(8.dp))
                    OutlinedSmallButton("Закрыть", onClick = { vm.dismiss() }, modifier = Modifier.testTag(TAG_IMPORT_CLOSE))
                }
                else -> Unit
            }
        }
    }
}

/**
 * Диалог результата проверки: состояние, описание релиза и действие.
 *
 * Кнопка меняет смысл по состоянию: повторить запрос, скачать APK, открыть
 * системные настройки разрешения или повторить установку после настроек.
 */
@Composable
private fun UpdateDialog(state: UpdateState, isDebug: Boolean, vm: UpdateViewModel) {
    val palette = LocalGymPalette.current

    val title: String
    val message: String
    val primaryText: String?
    val primaryAction: (() -> Unit)?
    val secondaryText: String
    val secondaryAction: () -> Unit
    val showDebugWarning: Boolean

    val dismiss: () -> Unit = { vm.dismiss() }
    val check: () -> Unit = { vm.check() }
    val download: () -> Unit = { vm.downloadAndInstall() }
    val openSettings: () -> Unit = { vm.openPermissionSettings() }
    val retry: () -> Unit = { vm.retryInstall() }

    when (state) {
        UpdateState.Checking -> {
            title = "Проверка обновлений"
            message = "Обращаемся к релизам…"
            primaryText = null
            primaryAction = null
            secondaryText = "Отмена"
            secondaryAction = dismiss
            showDebugWarning = false
        }
        UpdateState.UpToDate -> {
            title = "Версия актуальна"
            message = "Установлена последняя версия ${BuildConfig.VERSION_NAME}."
            primaryText = null
            primaryAction = null
            secondaryText = "Закрыть"
            secondaryAction = dismiss
            showDebugWarning = false
        }
        UpdateState.NetworkUnavailable -> {
            title = "Сеть недоступна"
            message = "Не удалось обратиться к релизам. Проверьте соединение."
            primaryText = "Повторить"
            primaryAction = check
            secondaryText = "Закрыть"
            secondaryAction = dismiss
            showDebugWarning = false
        }
        UpdateState.UnreadableResponse -> {
            title = "Ответ не читается"
            message = "Ответ релизной стороны не содержит номера версии и ссылки на APK."
            primaryText = "Повторить"
            primaryAction = check
            secondaryText = "Закрыть"
            secondaryAction = dismiss
            showDebugWarning = false
        }
        is UpdateState.NewVersion -> {
            title = "Есть версия ${state.release.tag}"
            val date = formatReleaseDate(state.release.publishedAt)
            message = if (date.isNotBlank()) "Опубликовано $date.\n\n${state.release.notes}" else state.release.notes
            primaryText = "Скачать и установить"
            primaryAction = download
            secondaryText = "Позже"
            secondaryAction = dismiss
            showDebugWarning = isDebug
        }
        UpdateState.Downloading -> {
            title = "Скачивание"
            message = "Скачиваем APK во внутренний каталог приложения…"
            primaryText = null
            primaryAction = null
            secondaryText = "Отмена"
            secondaryAction = dismiss
            showDebugWarning = false
        }
        UpdateState.DownloadFailed -> {
            title = "Скачивание не удалось"
            message = "Файл не скачался. Проверьте соединение и повторите."
            primaryText = "Повторить"
            primaryAction = download
            secondaryText = "Закрыть"
            secondaryAction = dismiss
            showDebugWarning = false
        }
        UpdateState.InstallFailed -> {
            // Ни основной путь, ни запасной не сработали: установщик не
            // открылся, повтор по скачанному файлу доступен.
            title = "Установка не удалась"
            message = "Система не приняла передачу APK установщику. Проверьте " +
                "разрешение на установку из приложения и повторите."
            primaryText = "Повторить установку"
            primaryAction = retry
            secondaryText = "Закрыть"
            secondaryAction = dismiss
            showDebugWarning = false
        }
        is UpdateState.ReadyToInstall -> {
            // Разрешения нет: установка невозможна, ведём человека в настройки.
            val needPermission = !state.canInstall && !state.blockedByDebug
            title = "APK скачан"
            message = when {
                state.blockedByDebug ->
                    "Отладочную сборку релизная версия не обновит: ключи подписи разные. " +
                        "Скачанный APK не устанавливается, установите его из GitHub Releases вручную."
                state.canInstall ->
                    "Открыт системный установщик. Подтвердите установку — журнал и настройки сохранятся."
                else ->
                    "Нужно разрешение на установку из приложения. Откройте системные настройки, " +
                        "включите его и повторите установку."
            }
            primaryText = if (needPermission) "Открыть настройки" else null
            primaryAction = if (needPermission) openSettings else null
            secondaryText = if (needPermission) "Повторить установку" else "Закрыть"
            secondaryAction = if (needPermission) retry else dismiss
            showDebugWarning = isDebug && !state.blockedByDebug
        }
        UpdateState.Idle -> {
            title = ""
            message = ""
            primaryText = null
            primaryAction = null
            secondaryText = "Закрыть"
            secondaryAction = dismiss
            showDebugWarning = false
        }
    }

    Dialog(onDismissRequest = dismiss) {
        // Диалог ограничен по высоте и прокручивается: длинное описание релиза
        // не выносит кнопки за экран, до них можно доскроллить.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .clip(RoundedCornerShape(16.dp))
                .background(palette.panel2)
                .padding(16.dp),
        ) {
            Text(
                title,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.text,
            )
            Text(
                message,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                fontSize = 14.sp,
                color = palette.muted,
            )
            if (showDebugWarning) {
                Text(
                    "Отладочную сборку релизная версия не обновит: ключи подписи разные.",
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    fontSize = 14.sp,
                    color = palette.danger,
                )
            }
            if (primaryText != null && primaryAction != null) {
                PrimaryButton(primaryText, onClick = primaryAction, modifier = Modifier.testTag(TAG_UPDATE_PRIMARY_BUTTON))
                Spacer(Modifier.height(8.dp))
            }
            OutlinedSmallButton(secondaryText, onClick = secondaryAction, modifier = Modifier.testTag(TAG_UPDATE_SECONDARY_BUTTON))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalGymPalette.current
    Text(
        text,
        fontSize = 13.sp,
        color = palette.muted,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun ThemeOption(
    label: String,
    mode: ThemeMode,
    current: ThemeMode,
    settings: SettingsStore,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGymPalette.current
    val selected = mode == current
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panel)
            .clickable { settings.setThemeMode(mode) }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 17.sp, color = palette.text)
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (selected) palette.accent else palette.panel2),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(palette.onAccent))
            }
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    value: String,
    enabled: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGymPalette.current
    val clickable = onClick != null && enabled
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panel)
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = 17.sp,
            color = if (enabled) palette.text else palette.muted,
        )
        Spacer(Modifier.weight(1f))
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal,
            color = if (enabled) palette.accent else palette.muted,
        )
    }
}
