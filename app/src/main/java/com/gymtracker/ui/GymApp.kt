package com.gymtracker.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.gymtracker.di.AppContainer
import com.gymtracker.ui.camera.CameraScreen
import com.gymtracker.ui.changes.ChangesScreen
import com.gymtracker.ui.crop.CropScreen
import java.io.File
import com.gymtracker.ui.exercise.ExerciseCardScreen
import com.gymtracker.ui.exercise.ExerciseFormScreen
import com.gymtracker.ui.history.HistoryScreen
import com.gymtracker.ui.icons.muscleIcon
import com.gymtracker.ui.muscles.MusclesScreen
import com.gymtracker.ui.settings.SettingsScreen
import com.gymtracker.ui.theme.LocalGymPalette
import com.gymtracker.ui.workout.ExercisePickerScreen
import com.gymtracker.ui.workout.TemplateEditorScreen
import com.gymtracker.ui.workout.TemplateListScreen
import com.gymtracker.ui.workout.WorkoutScreen

/** testTag для автотестов: табы — по порядку (0..4), порядок = AppTab. */
const val TAG_TAB = "tab"

/** Пять верхних экранов; пункты таб-панели — иконки без текста. */
enum class AppTab(val label: String) {
    WORKOUT("Тренировка"),
    HISTORY("Журнал"),
    MUSCLES("Мышцы"),
    CHANGES("Изменения"),
    SETTINGS("Настройки"),
}

/** Запись истории навигации: система окон работает как история браузера. */
private sealed class Nav {
    data class Tab(val tab: AppTab) : Nav()
    object Picker : Nav()
    object TemplateList : Nav()
    data class TemplateEditor(val id: Long) : Nav()
    data class Card(val id: Long, val backLabel: String) : Nav()
    object Form : Nav()
    object Camera : Nav()
    data class Crop(val sourcePath: String, val fromCamera: Boolean) : Nav()
    data class HistoryDetail(val sessionId: Long) : Nav()
}

/** Окно сворачивается вторым нажатием «Назад»; первое даёт предупреждение. */
private const val DOUBLE_BACK_WINDOW_MS = 2000L

@Composable
fun GymApp(container: AppContainer) {
    val nav = remember { mutableStateListOf<Nav>(Nav.Tab(AppTab.WORKOUT)) }
    val snackbar = remember { SnackbarHostState() }
    val scope = remember { CoroutineScope(Dispatchers.Main.immediate + SupervisorJob()) }
    val activity = LocalContext.current as? Activity

    val top = nav.last()
    val currentTab = (nav.lastOrNull { it is Nav.Tab } as Nav.Tab).tab
    val lowerScreen = top !is Nav.Tab
    var lastBackAt by remember { mutableStateOf(0L) }
    // Клавиатура открыта: нижняя панель и нижний отступ скрыты за ней — без
    // клавиатуры контент не оставляет под панелью пустую полосу (A3q).
    val imeOpen = rememberImeVisible()
    // При любом сокрытии клавиатуры снимаем фокус с поля ввода: иначе поле
    // держит фокус, и при возврате окна к нему (закрытие листа выбора, смена
    // экрана) клавиатура открывается снова без действия пользователя.
    // Сброс фокуса на уже скрытой клавиатуре не запускает новый цикл.
    val focusManager = LocalFocusManager.current
    var prevImeOpen by remember { mutableStateOf(false) }
    LaunchedEffect(imeOpen) {
        if (prevImeOpen && !imeOpen) focusManager.clearFocus()
        prevImeOpen = imeOpen
    }

    fun pushCard(id: Long, label: String) {
        nav.add(Nav.Card(id, label))
        container.exerciseVm.openCard(id, label)
    }

    fun openDetail(sessionId: Long) {
        nav.add(Nav.HistoryDetail(sessionId))
        container.historyVm.openDetail(sessionId)
    }

    /** Созданный шаблон открывается в редакторе сразу: сообщение подтверждает, что он уже создан. */
    fun openTemplateEditor(templateId: Long) {
        container.templatesVm.openEditor(templateId)
        nav.add(Nav.TemplateEditor(templateId))
        scope.launch { snackbar.showSnackbar("Шаблон создан") }
    }

    fun pop() {
        val top = nav.last()
        // Выход с кадрирования: сохранение идёт — выход блокируется, снимок
        // удаляется посреди расшифровки и вырез осиротел бы в каталоге фото.
        if (top is Nav.Crop && container.cropVm.isSaving()) {
            return
        }
        if (top is Nav.HistoryDetail) container.historyVm.closeDetail()
        if (top is Nav.TemplateEditor) container.templatesVm.closeEditor()
        if (top is Nav.Crop) {
            // Вырез сохранён и ещё не передан форме (экран снят сразу после
            // сохранения): путь передаётся здесь, иначе файл осиротеет в каталоге.
            val saved = container.cropVm.takeSaved()
            if (saved != null) container.exerciseVm.onFormCroppedPhoto(saved)
            // Выход с кадрирования без галочки: временный снимок отбрасывается.
            container.cropVm.cancelSource(top.sourcePath)
        }
        nav.removeLast()
    }

    BackHandler(enabled = true) {
        if (nav.size == 1) {
            val now = System.currentTimeMillis()
            if (now - lastBackAt < DOUBLE_BACK_WINDOW_MS) {
                activity?.moveTaskToBack(true)
            } else {
                lastBackAt = now
                scope.launch { snackbar.showSnackbar("Повторите действие для сворачивания приложения") }
            }
        } else {
            if (nav.last() is Nav.HistoryDetail) container.historyVm.closeDetail()
            // Форма с несохранёнными изменениями: вместо выхода — диалог подтверждения.
            if (nav.last() is Nav.Form && container.exerciseVm.requestLeave()) return@BackHandler
            pop()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (!lowerScreen && !imeOpen) {
                GymBottomBar(tab = currentTab, onSelect = { selected ->
                    // Таб — переход: добавляем в историю, а не заменяем текущий.
                    // Аккордеон «Мышцы» не сбрасываем: открытая область живёт всю сессию.
                    if (nav.last() != Nav.Tab(selected)) nav.add(Nav.Tab(selected))
                })
            }
        },
    ) { contentPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val boxPadding = if (imeOpen) {
            PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = 0.dp,
                start = contentPadding.calculateStartPadding(layoutDirection),
                end = contentPadding.calculateEndPadding(layoutDirection),
            )
        } else {
            contentPadding
        }
        Box(Modifier.padding(boxPadding)) {
            when (val entry = top) {
                is Nav.Form -> ExerciseFormScreen(
                    vm = container.exerciseVm,
                    onBack = ::pop,
                    onSaved = ::pop,
                    // Съёмка: экран камеры приложения, подтверждение снимка здесь.
                    onCamera = { nav.add(Nav.Camera) },
                    // Галерея: файл во временный каталог, тот же экран кадрирования;
                    // переход только если форма ещё на стеке (выбор приходит из кастинга).
                    onGallerySource = { path ->
                        if (nav.last() is Nav.Form) nav.add(Nav.Crop(path, fromCamera = false))
                        else File(path).delete()
                    },
                    // Битый URI галереи: сообщение в snackbar, кадрирование не открывается.
                    onGalleryFailure = { message -> scope.launch { snackbar.showSnackbar(message) } },
                    // Ошибка валидации формы (нет основной мышцы): сообщение в snackbar.
                    onValidationError = { message -> scope.launch { snackbar.showSnackbar(message) } },
                )
                is Nav.Camera -> CameraScreen(
                    vm = container.cameraVm,
                    permissions = container.cameraPermissions,
                    onBack = ::pop,
                    // Снятый файл сразу идёт на экран кадрирования, камера закрывается.
                    onCaptured = { file ->
                        pop()
                        nav.add(Nav.Crop(file.absolutePath, fromCamera = true))
                    },
                )
                is Nav.Crop -> CropScreen(
                    vm = container.cropVm,
                    sourcePath = entry.sourcePath,
                    // Крестик: снимок отбрасывается; из камеры — съёмка заново, из
                    // галереи — возврат в форму; галочка: вырез в форму.
                    onRetake = {
                        pop()
                        if (entry.fromCamera) nav.add(Nav.Camera)
                    },
                    onBack = ::pop,
                    onCropped = { path ->
                        container.exerciseVm.onFormCroppedPhoto(path)
                        pop()
                    },
                )
                is Nav.Card -> ExerciseCardScreen(
                    vm = container.exerciseVm,
                    onBack = ::pop,
                    // Карандаш: форма редактирования — тот же экран, что при создании.
                    onEdit = {
                        container.exerciseVm.openFormEdit(entry.id)
                        nav.add(Nav.Form)
                    },
                    // Удаление (мягкое): карточка закрывается, возврат на прежний экран.
                    onDeleted = ::pop,
                    onOpenSession = { sessionId ->
                        pop()
                        openDetail(sessionId)
                    },
                )
                is Nav.Picker -> ExercisePickerScreen(
                    vm = container.pickerVm,
                    onBack = ::pop,
                )
                is Nav.HistoryDetail -> HistoryScreen(
                    vm = container.historyVm,
                    onOpenExercise = { id -> pushCard(id, "← Детали тренировки") },
                    onCloseDetail = ::pop,
                    onDeleted = ::pop,
                    // «Создать шаблон из тренировки»: сразу редактор созданного шаблона.
                    onTemplateCreated = ::openTemplateEditor,
                )
                is Nav.TemplateList -> TemplateListScreen(
                    vm = container.templatesVm,
                    onBack = ::pop,
                    // Строка списка открывает редактор шаблона.
                    onOpenEditor = { id ->
                        container.templatesVm.openEditor(id)
                        nav.add(Nav.TemplateEditor(id))
                    },
                )
                is Nav.TemplateEditor -> TemplateEditorScreen(
                    vm = container.templatesVm,
                    onBack = {
                        container.templatesVm.closeEditor()
                        pop()
                    },
                    onOpenPicker = { nav.add(Nav.Picker) },
                )
                is Nav.Tab -> when (entry.tab) {
                    AppTab.WORKOUT -> WorkoutScreen(
                        vm = container.workoutsVm,
                        onOpenPicker = { nav.add(Nav.Picker) },
                        // Счётчики A1: таб «Журнал» добавляем в стек, фильтр выставляем до перехода,
                        // «Назад» возвращает на A1, состояние вкладки не сбрасывается.
                        onOpenLastWorkout = { sessionId ->
                            if (nav.last() != Nav.Tab(AppTab.HISTORY)) nav.add(Nav.Tab(AppTab.HISTORY))
                            openDetail(sessionId)
                        },
                        onOpenHistory = { filter ->
                            container.historyVm.setFilter(filter)
                            if (nav.last() != Nav.Tab(AppTab.HISTORY)) nav.add(Nav.Tab(AppTab.HISTORY))
                        },
                        // Строка «Шаблоны» — список шаблонов.
                        onOpenTemplates = { nav.add(Nav.TemplateList) },
                    )
                    AppTab.HISTORY -> HistoryScreen(
                        vm = container.historyVm,
                        onOpenExercise = { id -> pushCard(id, "← Детали тренировки") },
                        onOpenDetail = { sessionId -> nav.add(Nav.HistoryDetail(sessionId)) },
                        onCloseDetail = ::pop,
                        onTemplateCreated = ::openTemplateEditor,
                    )
                    AppTab.MUSCLES -> MusclesScreen(
                        vm = container.musclesVm,
                        onAddExercise = {
                            container.exerciseVm.openFormCreate(container.musclesVm.selectedMuscleId())
                            nav.add(Nav.Form)
                        },
                        onOpenExercise = { id -> pushCard(id, "← Мышцы") },
                    )
                    AppTab.CHANGES -> ChangesScreen(container.changesVm)
                    AppTab.SETTINGS -> SettingsScreen(
                        container.settings,
                        container.updateVm,
                        container.exportVm,
                        container.importVm,
                    )
                }
            }
        }
    }
}

/**
 * Таб-панель: индикатор активной вкладки — акцентная линия над иконкой.
 *
 * Панель занимает слот `bottomBar` без отступов, поэтому отступ системных
 * кнопок применяем здесь — `navigationBarsPadding()`. При 3-кнопочной
 * навигации панель встаёт над кнопками, при жестовой inset = 0 и панель
 * прижата к нижней границе. Фон Scaffold продолжается под бары.
 */
@Composable
fun GymBottomBar(tab: AppTab, onSelect: (AppTab) -> Unit) {
    val palette = LocalGymPalette.current
    val muscle = remember { muscleIcon() }
    val items = listOf(
        AppTab.WORKOUT to Icons.Outlined.FitnessCenter,
        AppTab.HISTORY to Icons.Outlined.CalendarMonth,
        AppTab.MUSCLES to muscle,
        AppTab.CHANGES to Icons.Outlined.Accessibility,
        AppTab.SETTINGS to Icons.Outlined.Settings,
    )
    Column(Modifier.navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
        Row(Modifier.fillMaxWidth().height(66.dp)) {
            items.forEach { (t, icon) ->
                val active = t == tab
                Box(
                    Modifier
                        .testTag(TAG_TAB)
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(t) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (active) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .height(2.dp)
                                .background(palette.accent),
                        )
                    }
                    Icon(
                        icon,
                        contentDescription = t.label,
                        tint = if (active) palette.accent else palette.muted,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}
