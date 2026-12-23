package com.gymtracker.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import com.gymtracker.ui.components.ConfirmDialog
import com.gymtracker.ui.components.CommentDialog
import com.gymtracker.ui.components.CommentRow
import com.gymtracker.ui.components.DangerSmallButton
import com.gymtracker.ui.components.ExerciseThumb
import com.gymtracker.ui.components.OutlinedButton
import com.gymtracker.ui.components.OutlinedSmallButton
import com.gymtracker.ui.components.PrimaryButton
import com.gymtracker.ui.components.RoundIconButton
import com.gymtracker.ui.components.ScreenSub
import com.gymtracker.ui.components.ScreenTitle
import com.gymtracker.ui.components.SetChip
import com.gymtracker.ui.components.StatRow
import com.gymtracker.ui.components.TextConfirmDialog
import com.gymtracker.ui.history.PeriodFilter
import com.gymtracker.ui.theme.LocalGymPalette
import com.gymtracker.ui.rememberImeVisible
import com.gymtracker.util.exercisesLabel
import com.gymtracker.util.formatDateFull
import com.gymtracker.util.formatDateWithTime
import com.gymtracker.util.formatDuration
import com.gymtracker.util.formatSetChip
import com.gymtracker.util.weightLabel
import com.gymtracker.util.workoutsLabel

/**
 * testTag для автотестов: элементы находятся по тегу и тексту,
 * координаты не используются. Теги — часть основного кода.
 */
const val TAG_LAST = "last_workout"
const val TAG_MONTH = "count_30"
const val TAG_TOTAL = "total_workouts"
const val TAG_REPS = "reps_input"
const val TAG_WEIGHT = "weight_input"
const val TAG_EDIT_WEIGHT = "edit_weight"
const val TAG_EDIT_REPS = "edit_reps"
const val TAG_BLOCK_ROW = "block_row"
/** Строка комментария тренировки (над блоками) и строка комментария блока упражнения. */
const val TAG_WORKOUT_COMMENT = "workout_comment"
const val TAG_BLOCK_COMMENT = "block_comment"
/** Иконка «i» в раскрытом активном блоке и лист истории упражнения. */
const val TAG_INFO = "exercise_info"
const val TAG_INFO_SHEET = "exercise_info_sheet"
const val TAG_INFO_SESSION = "info_session"
const val TAG_INFO_CHIP = "info_chip"
const val TAG_INFO_COMMENT = "info_comment"
/** Секундомер отдыха в правом верхнем углу экрана тренировки. */
const val TAG_REST_TIMER = "rest_timer"
/** Подзаголовок экрана тренировки: дата, при активной сессии — с временем начала. */
const val TAG_WORKOUT_SUB = "workout_sub"
/** Кнопки экрана: старт сессии, добавление упражнения, завершение тренировки. */
const val TAG_START = "start_workout"
/** Строка «Шаблоны» на A1 и лист выбора шаблона при старте (A9). */
const val TAG_TEMPLATES = "templates_row"
const val TAG_START_SHEET = "start_sheet"
const val TAG_START_PLAIN = "start_plain"
const val TAG_START_TEMPLATE = "start_template"
/** Плановые блоки: пунктирная строка добавления и кнопки плановой строки в фокусе. */
const val TAG_PLANNED_ADD = "planned_add"
const val TAG_PLANNED_BLOCK = "planned_block"
const val TAG_PLANNED_START = "planned_start"
const val TAG_PLANNED_DELETE = "planned_delete"
const val TAG_ADD_EXERCISE = "workout_add_exercise"
const val TAG_FINISH_WORKOUT = "finish_workout"
/** Кнопки активного блока: добавление подхода, завершение упражнения, возобновление блока. */
const val TAG_ADD_SET = "add_set"
const val TAG_FINISH_EXERCISE = "finish_exercise"
const val TAG_RESUME_BLOCK = "resume_block"
/** Чип подхода в раскрытом блоке: тап открывает диалог правки. */
const val TAG_SET_CHIP = "set_chip"
/** Кнопки диалога правки подхода. */
const val TAG_EDIT_SAVE = "edit_save"
const val TAG_EDIT_DELETE = "edit_delete"
const val TAG_EDIT_CANCEL = "edit_cancel"
/** Кнопки диалога подтверждения завершения тренировки. */
const val TAG_FINISH_CONFIRM = "workout_finish_confirm"
const val TAG_FINISH_CANCEL = "workout_finish_cancel"
const val TAG_FINISH_MESSAGE = "finish_message"
/** Кнопки диалога «Подходов нет». */
const val TAG_NOSETS_FINISH = "nosets_finish"
const val TAG_NOSETS_CONTINUE = "nosets_continue"
/** A3q — ряд подсказок веса и повторов над клавиатурой: ряд и чип значения. */
const val TAG_SUGGEST_ROW = "suggest_row"
const val TAG_SUGGEST_CHIP = "suggest_chip"

/** Экран «Тренировка»: A1 — нет активной сессии; A2/A3/A3a — сессия. */
@Composable
fun WorkoutScreen(
    vm: WorkoutsViewModel,
    onOpenPicker: () -> Unit,
    /** Счётчики A1 — переходы в Журнал: детали последней тренировки и фильтр периода. */
    onOpenLastWorkout: (Long) -> Unit = { },
    onOpenHistory: (PeriodFilter) -> Unit = { },
    /** Строка «Шаблоны» на A1 — переход в список шаблонов. */
    onOpenTemplates: () -> Unit = { },
) {
    val state by vm.uiState.collectAsState()
    val palette = LocalGymPalette.current

    val session = state.session
    val imeOpen = rememberImeVisible()
    Column(Modifier.fillMaxWidth().fillMaxHeight()) {
        // Заголовок; справа — секундомер отдыха: виден при активной сессии (A2, A3).
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            ScreenTitle("Тренировка", modifier = Modifier.weight(1f))
            if (session != null) {
                RestTimer(vm, session.restAnchorMillis)
            }
        }
        // Подзаголовок: при активной сессии — дата и время начала из startMillis,
        // а не текущая дата; на A1 (сессии нет) — дата сегодня.
        val sub = if (session == null) {
            state.todayLabel
        } else {
            val startLabel = formatDateWithTime(session.startMillis)
            if (session.blocks.isEmpty()) startLabel
            else "$startLabel · ${exercisesLabel(session.exerciseCount)}"
        }
        ScreenSub(sub, Modifier.testTag(TAG_WORKOUT_SUB))

        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (session == null) {
                // A1. Нет активной сессии: счётчики, которые реально меняются, и кнопка старта.
                // Счётчики — кнопки перехода в Журнал; без тренировок «Последняя тренировка» неактивна.
                Spacer(Modifier.height(6.dp))
                val lastId = state.lastSessionId
                StatRow(
                    "Последняя тренировка",
                    state.lastWorkoutLabel ?: "—",
                    modifier = Modifier.testTag(TAG_LAST),
                    onClick = lastId?.let { id -> { onOpenLastWorkout(id) } },
                )
                StatRow(
                    "За 30 дней",
                    workoutsLabel(state.count30),
                    modifier = Modifier.testTag(TAG_MONTH),
                    onClick = { onOpenHistory(PeriodFilter.MONTH) },
                )
                StatRow(
                    "Всего тренировок",
                    state.totalCount.toString(),
                    modifier = Modifier.testTag(TAG_TOTAL),
                    onClick = { onOpenHistory(PeriodFilter.ALL) },
                )
                // Строка «Шаблоны» кликабельна всегда: при числе 0 открывает пустой
                // список, где «Новый шаблон» создаёт первый шаблон.
                StatRow(
                    "Шаблоны",
                    state.templateCount.toString(),
                    modifier = Modifier.testTag(TAG_TEMPLATES),
                    onClick = { onOpenTemplates() },
                )
                Spacer(Modifier.height(6.dp))
                PrimaryButton(
                    "Начать тренировку",
                    onClick = { vm.openStartWorkout() },
                    modifier = Modifier.testTag(TAG_START),
                )
            } else if (session.blocks.isEmpty()) {
                // A2. Сессия начата, упражнений нет: обе кнопки доступны.
                Text(
                    "Пока пусто. Добавьте первое упражнение.",
                    fontSize = 15.sp,
                    color = palette.text,
                    modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                )
                PrimaryButton(
                    "Добавить упражнение",
                    onClick = {
                        vm.openPickerTarget()
                        onOpenPicker()
                    },
                    modifier = Modifier.testTag(TAG_ADD_EXERCISE),
                )
                OutlinedButton(
                    "Завершить тренировку",
                    onClick = { vm.completeWorkout() },
                    modifier = Modifier.testTag(TAG_FINISH_WORKOUT),
                )
                // A3p: в сессии без шаблона пунктирная строка видна и до первого
                // упражнения — это единственный способ добавить плановое.
                if (session.templateId == null) {
                    PlannedAddRow(vm, onOpenPicker)
                }
            } else {
                // A3/A3a. Блоки в порядке добавления; раскрытие переключает тап по
                // строке блока, активный блок по умолчанию раскрыт. Комментарий
                // тренировки — над блоками.
                CommentRow(
                    text = session.comment,
                    onClick = { vm.openComment(null) },
                    testTag = TAG_WORKOUT_COMMENT,
                )
                session.blocks.forEach { block ->
                    ExerciseBlockCard(
                        block = block,
                        session = session,
                        vm = vm,
                    )
                }
                // A3n: «Добавить упражнение» работает и при активных блоках —
                // выбранное упражнение становится дополнительным активным,
                // остальные активные не меняются.
                PrimaryButton(
                    "Добавить упражнение",
                    onClick = {
                        vm.openPickerTarget()
                        onOpenPicker()
                    },
                    modifier = Modifier.testTag(TAG_ADD_EXERCISE),
                )
                if (session.activeBlockIds.isEmpty()) {
                    // A3a: нет активного упражнения — завершение тренировки доступно.
                    OutlinedButton(
                        "Завершить тренировку",
                        onClick = { vm.completeWorkout() },
                        modifier = Modifier.testTag(TAG_FINISH_WORKOUT),
                    )
                }
                // A3p: под блоками пунктирная строка добавления планового упражнения.
                // В сессии без шаблона строка видна всегда — это единственный способ
                // добавить плановое упражнение; в сессии по шаблону — пока есть плановые.
                if (session.plannedCount > 0 || session.templateId == null) {
                    PlannedAddRow(vm, onOpenPicker)
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // A3q: ряд подсказок над клавиатурой — когда поле в фокусе, клавиатура
        // открыта и диалог правки не открыт (у диалога свой ряд).
        val suggestions = state.suggestions
        if (suggestions != null && state.editSetId == null && imeOpen) {
            SuggestionRow(
                values = suggestions.values,
                current = blockInputsOf(state, suggestions.blockId)
                    ?.let { inputs ->
                        if (suggestions.kind == SuggestionKind.REPS) inputs.reps else inputs.weight
                    },
                onPick = { vm.applyBlockSuggestion(suggestions.blockId, suggestions.kind, it) },
                modifier = Modifier.imePadding(),
            )
        }
    }

    // Лист истории упражнения, открытый иконкой «i» в раскрытом активном блоке.
    val info = state.infoSheet
    if (info != null) {
        ExerciseInfoSheet(
            info = info,
            onDismiss = { vm.closeInfo() },
        )
    }

    // A9 — лист выбора шаблона при старте: открыт только когда шаблоны есть.
    if (state.showStartSheet) {
        StartSheet(state, vm)
    }

    // A5/A5p: подтверждение завершения — только при наличии упражнений;
    // при плановых блоках текст диалога говорит, сколько из них будет снято.
    if (state.showFinishConfirm) {
        val planned = state.finishPlannedText
        if (planned != null) {
            TextConfirmDialog(
                title = "Завершить тренировку?",
                message = planned,
                primaryText = "Завершить",
                secondaryText = "Отмена",
                onPrimary = { vm.confirmComplete() },
                onSecondary = { vm.cancelComplete() },
                primaryTag = TAG_FINISH_CONFIRM,
                secondaryTag = TAG_FINISH_CANCEL,
                messageTag = TAG_FINISH_MESSAGE,
            )
        } else {
            ConfirmDialog(
                title = "Завершить тренировку?",
                primaryText = "Завершить",
                secondaryText = "Отмена",
                onPrimary = { vm.confirmComplete() },
                onSecondary = { vm.cancelComplete() },
                primaryTag = TAG_FINISH_CONFIRM,
                secondaryTag = TAG_FINISH_CANCEL,
            )
        }
    }
    // A6: «Подходов нет».
    if (state.noSetsBlockId != null) {
        ConfirmDialog(
            title = "Подходов нет",
            primaryText = "Завершить без записи",
            secondaryText = "Продолжить упражнение",
            onPrimary = { vm.confirmNoSets() },
            onSecondary = { vm.continueExercise() },
            primaryTag = TAG_NOSETS_FINISH,
            secondaryTag = TAG_NOSETS_CONTINUE,
        )
    }
    // Диалог правки подхода.
    if (state.editSetId != null) {
        EditSetDialog(vm, state)
    }
    // Диалог комментария: тренировка или блок упражнения.
    val comment = state.commentDialog
    if (comment != null) {
        // Строка читает наблюдаемое состояние экрана, как диалог правки подхода.
        val sessionState = state.session
        val saved = if (comment.isSession) {
            sessionState?.comment
        } else {
            sessionState?.blocks?.firstOrNull { it.blockId == comment.blockId }?.comment
        }
        CommentDialog(
            title = if (comment.isSession) "Комментарий тренировки" else "Комментарий упражнения",
            value = comment.text,
            onValueChange = { vm.setCommentText(it) },
            onSave = { vm.saveComment() },
            onClear = { vm.clearComment() },
            onCancel = { vm.cancelComment() },
            canDelete = saved != null,
        )
    }
}

/**
 * Секундомер отдыха: время с последнего добавленного подхода, подходов нет —
 * с начала сессии. Правый край заголовка, второстепенный muted-текст с
 * моноширинными цифрами; формат «mm:ss.f», обновление каждые 100 мс.
 */
@Composable
private fun RestTimer(vm: WorkoutsViewModel, anchorMillis: Long) {
    val tick by vm.restTick.collectAsState()
    Text(
        formatDuration(tick - anchorMillis),
        fontSize = 19.sp,
        fontWeight = FontWeight.SemiBold,
        color = LocalGymPalette.current.muted,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .padding(end = 24.dp, top = 16.dp, bottom = 4.dp)
            .testTag(TAG_REST_TIMER),
    )
}

/**
 * A3p — плановый блок из шаблона: полупрозрачная однострочная запись без подходов.
 * Тап по строке даёт фокус (A3f) с кнопками «Начать упражнение» и «Удалить»;
 * повторный тап по той же строке снимает фокус.
 */
@Composable
private fun PlannedBlockCard(block: BlockUi, vm: WorkoutsViewModel) {
    val palette = LocalGymPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .testTag(TAG_PLANNED_BLOCK)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.panel.copy(alpha = 0.45f))
            // Плановый блок отличается от записанного пунктирной рамкой: серой, в фокусе — акцентной.
            .drawBehind {
                drawRoundRect(
                    color = if (block.isFocused) palette.accent else palette.muted,
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                    ),
                )
            }
            .clickable { vm.focusPlanned(block.blockId) }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExerciseThumb(block.imagePath)
            Text(
                block.name,
                fontSize = 15.sp,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = palette.text,
                modifier = Modifier.weight(1f),
            )
        }
        if (block.isFocused) {
            OutlinedSmallButton(
                "Начать упражнение",
                onClick = { vm.startPlanned(block.blockId) },
                modifier = Modifier.testTag(TAG_PLANNED_START),
            )
            DangerSmallButton(
                "Удалить",
                onClick = { vm.removePlanned(block.blockId) },
                modifier = Modifier.testTag(TAG_PLANNED_DELETE),
            )
        }
    }
}

/**
 * A3p — пунктирная строка «+ Плановое упражнение» под блоками: тап открывает A4,
 * выбранное упражнение становится плановым блоком в конце списка.
 */
@Composable
private fun PlannedAddRow(vm: WorkoutsViewModel, onOpenPicker: () -> Unit) {
    val palette = LocalGymPalette.current
    val density = LocalDensity.current
    val stroke = Stroke(width = with(density) { 1.dp.toPx() }, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .drawBehind { drawRoundRect(color = palette.muted, style = stroke) }
            .testTag(TAG_PLANNED_ADD)
            .clickable {
                vm.openPlannedPicker()
                onOpenPicker()
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("+", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.muted)
        Text("Плановое упражнение", fontSize = 14.sp, color = palette.muted)
    }
}

/**
 * A9 — лист выбора шаблона при старте: первый пункт «Без шаблона» (пустая сессия),
 * далее шаблоны по алфавиту с числом упражнений.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun StartSheet(state: WorkoutUiState, vm: WorkoutsViewModel) {
    val palette = LocalGymPalette.current
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = { vm.closeStartSheet() },
        containerColor = palette.panel,
    ) {
        Column(
            Modifier
                .testTag(TAG_START_SHEET)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                "Начать тренировку",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.text,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            SheetLine(
                text = "Без шаблона",
                onClick = { vm.startPlainSession() },
                testTag = TAG_START_PLAIN,
            )
            state.startSheet.forEach { row ->
                SheetLine(
                    text = row.label,
                    onClick = { vm.startFromTemplate(row.id) },
                    testTag = TAG_START_TEMPLATE,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Пункт листа старта (A9). */
@Composable
private fun SheetLine(text: String, onClick: () -> Unit, testTag: String) {
    val palette = LocalGymPalette.current
    Box(
        Modifier
            .testTag(testTag)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        Text(text, fontSize = 15.sp, color = palette.text)
    }
}

/**
 * Карточка блока тренировки: свёрнутый — одна строка (миниатюра, название),
 * у активного блока строка с акцентной рамкой; в раскрытом активном блоке
 * на правом краю строки иконка «i». Раскрытый блок показывает подходы,
 * у активного ещё поля «Повторы»/«Вес» и кнопки.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseBlockCard(
    block: BlockUi,
    session: SessionUi,
    vm: WorkoutsViewModel,
) {
    val palette = LocalGymPalette.current
    val expanded = block.isExpanded

    if (block.isPlanned) {
        // Плановый блок: полупрозрачная однострочная запись; тап даёт фокус с кнопками (A3f).
        PlannedBlockCard(block, vm)
        return
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.panel)
            .then(
                if (block.isActive) Modifier.border(1.dp, palette.accent, RoundedCornerShape(14.dp))
                else Modifier
            )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 10.dp)
                .testTag(TAG_BLOCK_ROW)
                .clickable {
                    // Строка блока переключает раскрытие — одинаково для
                    // активного и завершённого блока; подход тап по строке не добавляет.
                    vm.toggleExpand(block.blockId)
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExerciseThumb(block.imagePath)
            Text(
                block.name,
                fontSize = 15.sp,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = palette.text,
                modifier = Modifier.weight(1f),
            )
            // Иконка «i» — только в раскрытом активном блоке: тап открывает лист
            // прошлых тренировок этого упражнения. Оранжевый контур и оранжевая «i»,
            // правый край строки; в свёрнутом строке её нет.
            if (block.isActive && expanded) {
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .testTag(TAG_INFO)
                        .size(32.dp)
                        .clip(CircleShape)
                        .border(1.dp, palette.info, CircleShape)
                        .clickable { vm.openInfo(block.blockId) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "i",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.info,
                    )
                }
            }
        }

        if (expanded) {
            if (block.sets.isNotEmpty()) {
                FlowRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    block.sets.forEach { set ->
                        val chipLabel = formatSetChip(set.weightKg, set.reps, block.isBodyweight, block.machineWeightKg, set.machineWeightKg)
                        SetChip(
                            chipLabel,
                            onClick = {
                                vm.openEditSet(
                                    block.blockId, set.id, set.weightKg, set.reps,
                                    block.isBodyweight, block.machineWeightKg, set.machineWeightKg,
                                )
                            },
                            modifier = Modifier.testTag(TAG_SET_CHIP),
                        )
                    }
                }
            }
            // Комментарий упражнения — под чипами; в свёрнутом блока его нет,
            // тап по строке открывает диалог правки.
            CommentRow(
                text = block.comment,
                onClick = { vm.openComment(block.blockId) },
                testTag = TAG_BLOCK_COMMENT,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            )
            if (block.showResume) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                ) {
                    RoundIconButton(
                        "↻",
                        onClick = { vm.resumeBlock(block.blockId) },
                        modifier = Modifier.testTag(TAG_RESUME_BLOCK),
                    )
                }
            }
        }

        if (block.isActive && expanded) {
            // Раскрытый активный блок: поля ввода и кнопки. В свёрнутом они скрыты,
            // введенные значения при этом остаются в состоянии.
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
            ) {
                if (block.isBodyweight) {
                    NumericField(
                        label = "Повторы",
                        value = block.inputs.reps,
                        onValueChange = { vm.setRepsInput(block.blockId, it) },
                        accentBorder = false,
                        testTag = TAG_REPS,
                        onFocusChanged = { focused ->
                            if (focused) vm.focusSuggestionField(block.blockId, SuggestionKind.REPS, false)
                            else vm.blurSuggestionField(block.blockId, SuggestionKind.REPS, false)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NumericField(
                            label = "Повторы",
                            value = block.inputs.reps,
                            onValueChange = { vm.setRepsInput(block.blockId, it) },
                            accentBorder = false,
                            testTag = TAG_REPS,
                            onFocusChanged = { focused ->
                                if (focused) vm.focusSuggestionField(block.blockId, SuggestionKind.REPS, false)
                                else vm.blurSuggestionField(block.blockId, SuggestionKind.REPS, false)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        NumericField(
                            // С весом тренажёра поле — добавочный вес: «Вес 45 кг +».
                            label = weightLabel(block.machineWeightKg),
                            value = block.inputs.weight,
                            onValueChange = { vm.setWeightInput(block.blockId, it) },
                            accentBorder = block.inputs.prefilled,
                            testTag = TAG_WEIGHT,
                            onFocusChanged = { focused ->
                                if (focused) vm.focusSuggestionField(block.blockId, SuggestionKind.WEIGHT, false)
                                else vm.blurSuggestionField(block.blockId, SuggestionKind.WEIGHT, false)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    "Добавить подход",
                    onClick = { vm.addSet(block.blockId) },
                    modifier = Modifier.testTag(TAG_ADD_SET),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedSmallButton(
                    "Завершить упражнение",
                    onClick = { vm.finishExercise(block.blockId) },
                    modifier = Modifier.testTag(TAG_FINISH_EXERCISE),
                )
            }
        }
    }
}

/**
 * Диалог правки подхода: поля «Вес» и «Повторы», кнопки «Сохранить»,
 * «Удалить», «Отмена».
 *
 * Состояние приходит параметром из наблюдаемого `collectAsState()` экрана.
 * Читать `vm.uiState.value` внутри диалога нельзя: composable с неизменным
 * `vm` не пересобирается, поле ввода получает старое значение и набитый текст
 * исчезает (на клавиатуру «не реагирует»).
 */
@Composable
private fun EditSetDialog(vm: WorkoutsViewModel, state: WorkoutUiState) {
    val palette = LocalGymPalette.current
    val editBlockId = state.editSetBlockId ?: 0L
    val density = LocalDensity.current
    // Окно диалога не меняет размер вместе с клавиатурой, и обход разметки
    // приходит лишь в середине её анимации; видимая область окна поэтому
    // опрашивается циклом — ряд чипов садится на край клавиатуры.
    val dialogView = LocalView.current
    val imeHeightPx = remember { mutableIntStateOf(0) }
    LaunchedEffect(dialogView) {
        val root = dialogView.rootView
        val frame = android.graphics.Rect()
        while (true) {
            root.getWindowVisibleDisplayFrame(frame)
            imeHeightPx.value = (root.height - frame.bottom).coerceAtLeast(0)
            delay(120)
        }
    }
    Dialog(
        onDismissRequest = { vm.cancelEditSet() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // Содержимое окна поднимается на высоту клавиатуры с запасом: карточка
        // центрируется в области над клавиатурой, ряд чипов садится на его
        // нижний край и не перекрывает кнопки карточки.
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = with(density) { imeHeightPx.value.toDp() } + 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.panel2)
                    .padding(16.dp),
            ) {
                Text(
                    "Правка подхода",
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = palette.text,
                )
                if (state.editIsBodyweight) {
                    NumericField(
                        label = "Повторы",
                        value = state.editReps,
                        onValueChange = { vm.setEditReps(it) },
                        accentBorder = false,
                        testTag = TAG_EDIT_REPS,
                        onFocusChanged = { focused ->
                            if (focused) vm.focusSuggestionField(editBlockId, SuggestionKind.REPS, true)
                            else vm.blurSuggestionField(editBlockId, SuggestionKind.REPS, true)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Порядок полей как при создании подхода (A3): «Повторы», «Вес».
                        NumericField(
                            label = "Повторы",
                            value = state.editReps,
                            onValueChange = { vm.setEditReps(it) },
                            accentBorder = false,
                            testTag = TAG_EDIT_REPS,
                            onFocusChanged = { focused ->
                                if (focused) vm.focusSuggestionField(editBlockId, SuggestionKind.REPS, true)
                                else vm.blurSuggestionField(editBlockId, SuggestionKind.REPS, true)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        NumericField(
                            label = weightLabel(state.editMachineWeight),
                            value = state.editWeight,
                            onValueChange = { vm.setEditWeight(it) },
                            accentBorder = false,
                            testTag = TAG_EDIT_WEIGHT,
                            onFocusChanged = { focused ->
                                if (focused) vm.focusSuggestionField(editBlockId, SuggestionKind.WEIGHT, true)
                                else vm.blurSuggestionField(editBlockId, SuggestionKind.WEIGHT, true)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    "Сохранить",
                    onClick = { vm.saveEditSet() },
                    modifier = Modifier.testTag(TAG_EDIT_SAVE),
                )
                Spacer(Modifier.height(8.dp))
                DangerSmallButton(
                    "Удалить",
                    onClick = { vm.deleteSet() },
                    modifier = Modifier.testTag(TAG_EDIT_DELETE),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedSmallButton(
                    "Отмена",
                    onClick = { vm.cancelEditSet() },
                    modifier = Modifier.testTag(TAG_EDIT_CANCEL),
                )
            }
            // A3q: ряд подсказок — на нижнем крае поднятого содержимого окна:
            // садится на край клавиатуры, кнопки карточки не перекрывает.
            // Показывается, когда поле в фокусе.
            val suggestions = state.suggestions
            if (suggestions != null) {
                SuggestionRow(
                    values = suggestions.values,
                    current = if (suggestions.kind == SuggestionKind.REPS) state.editReps else state.editWeight,
                    onPick = { vm.applyEditSuggestion(suggestions.kind, it) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

/**
 * A3l — нижний лист истории упражнения: последние 3 завершённые тренировки,
 * содержавшие это упражнение (текущая сессия не показывается). Дата, bubble-подходы,
 * комментарий упражнения под чипами; нет истории — текст пустого состояния.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseInfoSheet(
    info: InfoUi,
    onDismiss: () -> Unit,
) {
    val palette = LocalGymPalette.current
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.panel,
    ) {
        Column(
            Modifier
                .testTag(TAG_INFO_SHEET)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "История упражнения",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.text,
            )
            if (info.sessions.isEmpty()) {
                Text(
                    "Данных о прошлых тренировках нет",
                    fontSize = 14.sp,
                    color = palette.muted,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            info.sessions.forEach { row ->
                Column(
                    Modifier
                        .testTag(TAG_INFO_SESSION)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.panel2)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        formatDateFull(row.startMillis),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text,
                    )
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        row.sets.forEach { set ->
                            SetChip(
                                formatSetChip(set.weightKg, set.reps, info.isBodyweight, info.machineWeightKg, set.machineWeightKg),
                                modifier = Modifier.testTag(TAG_INFO_CHIP),
                            )
                        }
                    }
                    // Комментарий упражнения — под чипами; у тренировки без комментария строки нет.
                    if (row.comment != null) {
                        Text(
                            row.comment,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            color = palette.text,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .testTag(TAG_INFO_COMMENT)
                                .fillMaxWidth(),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Поле ввода: равной шириной, вся строка, высота 54; подставленный вес — акцентная рамка. */
@Composable
private fun NumericField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    accentBorder: Boolean,
    testTag: String,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGymPalette.current
    // Слушатель стабилен между перерисовками: onFocusEvent иначе повторно
    // отправляет текущее состояние на каждой перерисовке и сбрасывает ряд
    // подсказок «фантомным» уходом фокуса.
    val currentFocusChanged = rememberUpdatedState(onFocusChanged)
    val focusListener = remember {
        { state: FocusState ->
            val handler = currentFocusChanged.value
            if (handler != null) handler(state.isFocused)
        }
    }
    Column(modifier) {
        Text(
            label,
            fontSize = 12.sp,
            color = palette.muted,
            modifier = Modifier.padding(bottom = 3.dp),
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
            ),
            textStyle = TextStyle(
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.text,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(palette.accent),
            modifier = Modifier
                .testTag(testTag)
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(palette.field)
                .border(
                    1.dp,
                    if (accentBorder) palette.accent else palette.line,
                    RoundedCornerShape(9.dp),
                )
                .onFocusEvent(focusListener),
            decorationBox = { inner ->
                Box(Modifier.fillMaxSize().padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    inner()
                }
            },
        )
    }
}

/**
 * A3q — ряд подсказок веса и повторов прямо над клавиатурой: чипы уникальных
 * значений из последних трёх завершённых тренировок упражнения. Чипы всегда
 * одной строкой и делят ширину экрана поровну; тап по чипу заменяет значение
 * поля, фокус и клавиатура остаются открытыми. Чип, совпадающий с введённым
 * значением поля, подсвечен акцентом.
 */
@Composable
private fun SuggestionRow(
    values: List<String>,
    current: String?,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGymPalette.current
    val currentValue = current?.toDoubleOrNull()
    Row(
        modifier
            .testTag(TAG_SUGGEST_ROW)
            .fillMaxWidth()
            .background(palette.panel)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        values.forEach { value ->
            val matched = currentValue != null && value.toDoubleOrNull() == currentValue
            Box(
                Modifier
                    .testTag(TAG_SUGGEST_CHIP)
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(if (matched) palette.accent else palette.panel2)
                    .semantics { selected = matched }
                    // Чип не забирает фокус у поля: клавиатура и фокус остаются.
                    .clickable { onPick(value) }
                    .focusable(false),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    value,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (matched) palette.onAccent else palette.text,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Поля ввода активного блока по id блока: текущие значения для подсветки чипа. */
private fun blockInputsOf(state: WorkoutUiState, blockId: Long): BlockInputs? =
    state.session?.blocks?.firstOrNull { it.blockId == blockId }?.inputs
