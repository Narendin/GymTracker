package com.gymtracker.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymtracker.data.BlockStatus
import com.gymtracker.data.BlockWithExercise
import com.gymtracker.data.ExerciseHistorySessionRow
import com.gymtracker.data.GymRepository
import com.gymtracker.data.PickerTarget
import com.gymtracker.data.SetEntry
import com.gymtracker.data.WorkoutSession
import com.gymtracker.ui.components.CommentUi
import com.gymtracker.ui.components.COMMENT_LIMIT
import com.gymtracker.ui.components.commentLength
import com.gymtracker.util.additionalWeight
import com.gymtracker.util.exercisesLabel
import com.gymtracker.util.formatDateFull
import com.gymtracker.util.formatDateShort
import com.gymtracker.util.formatWeight
import com.gymtracker.util.plannedFinishText
import com.gymtracker.util.russianAlphaKey
import com.gymtracker.util.sumWeight
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.temporal.ChronoUnit

data class BlockUi(
    val blockId: Long,
    val exerciseId: Long,
    val name: String,
    val imagePath: String?,
    val sets: List<com.gymtracker.data.SetEntry>,
    val isActive: Boolean,
    /** «↻» видна только на последнем завершённом блоке при отсутствии активного упражнения (A3a). */
    val showResume: Boolean,
    val isBodyweight: Boolean,
    /** Вес тренажёра упражнения в кг; 0 — веса тренажёра нет. */
    val machineWeightKg: Double,
    /** Блок раскрыт: подходы, поля и кнопки видны; свёрнутый — одна строка. Активный раскрыт по умолчанию, завершённый свёрнут. */
    val isExpanded: Boolean,
    /** Комментарий упражнения; null — комментария нет, строка показывает подсказ. */
    val comment: String?,
    /** Плановый блок: полупрозрачная однострочная запись без подходов; добавляется
     *  шаблоном при старте или строкой «+ Плановое упражнение» в любой сессии. */
    val isPlanned: Boolean,
    /** Плановый блок в фокусе (A3f): в строке кнопки «Начать упражнение» и «Удалить». */
    val isFocused: Boolean,
)

data class SessionUi(
    val sessionId: Long,
    /** Время старта сессии: подзаголовок экрана строится из него, а не из текущей даты. */
    val startMillis: Long,
    /** Число начатых и завершённых упражнений; плановые подзаголовок не считает. */
    val exerciseCount: Int,
    /** Невыполненные плановые блоки, снятые при подтверждении завершения. */
    val plannedCount: Int,
    /** Шаблон, по которому запущена сессия; null — тренировка без шаблона. */
    val templateId: Long? = null,
    val activeBlockId: Long?,
    val blocks: List<BlockUi>,
    val repsInput: String,
    val weightInput: String,
    /** Подставленное значение (вес из прошлого подхода) — акцентная рамка поля. */
    val weightPrefilled: Boolean,
    /** Комментарий тренировки; null — комментария нет, строка показывает подсказ. */
    val comment: String?,
    /** Точка отсчёта секундомера отдыха: время последнего добавленного подхода,
     * подходов нет — время старта сессии. Живое состояние, в базе не хранится. */
    val restAnchorMillis: Long,
)

/** Пункт листа старта (A9): шаблон и его число упражнений. */
data class TemplateStartUi(
    val id: Long,
    val label: String,
)

/** Строка листа «i»: дата завершённой тренировки, подходы упражнения, его комментарий. */
data class InfoSessionUi(
    val startMillis: Long,
    val sets: List<SetEntry>,
    val comment: String?,
)

/** Состояние листа истории упражнения в активном блоке. */
data class InfoUi(
    val blockId: Long,
    val exerciseName: String,
    val isBodyweight: Boolean,
    /** Вес тренажёра упражнения в кг для подписей чипов истории. */
    val machineWeightKg: Double,
    val sessions: List<InfoSessionUi>,
)

/** Состояние диалога комментария вынесено в ui.components.CommentUi. */
data class WorkoutUiState(
    val todayLabel: String,
    val lastWorkoutLabel: String? = null,
    /** id последней завершённой тренировки — счётчик A1 ведёт в её детали (B2). */
    val lastSessionId: Long? = null,
    val count30: Int = 0,
    val totalCount: Int = 0,
    /** Число шаблонов: строка «Шаблоны» на A1 и лист старта (A9). */
    val templateCount: Int = 0,
    /** Лист выбора шаблона при старте (A9); открыт только когда шаблоны есть. */
    val showStartSheet: Boolean = false,
    /** Пункты листа старта по алфавиту названий. */
    val startSheet: List<TemplateStartUi> = emptyList(),
    val session: SessionUi? = null,
    val showFinishConfirm: Boolean = false,
    /** Пояснение диалога завершения о плановых блоках; null — плановых нет (A5). */
    val finishPlannedText: String? = null,
    val noSetsBlockId: Long? = null,
    /** Диалог правки подхода. */
    val editSetBlockId: Long? = null,
    val editSetId: Long? = null,
    val editWeight: String = "",
    val editReps: String = "",
    val editIsBodyweight: Boolean = false,
    /** Вес тренажёра правимого подхода: подпись поля «Вес 45 кг +» и сумма при сохранении. */
    val editMachineWeight: Double = 0.0,
    /** Диалог комментария (тренировка или блок упражнения). */
    val commentDialog: CommentUi? = null,
    /** Лист истории упражнения, открытый иконкой «i» в раскрытом активном блоке. */
    val infoSheet: InfoUi? = null,
)

private data class Base(
    val last: WorkoutSession?,
    val c30: Int,
    val total: Int,
    val session: WorkoutSession?,
    /** Время последнего добавленного подхода текущей сессии; подходов нет — null. */
    val lastSetMillis: Long?,
)

private data class Sext(
    val blocks: List<BlockWithExercise>,
    val blockId: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val isBodyweight: Boolean,
    /** Вес тренажёра активного упражнения в кг. */
    val machineWeight: Double,
    val reps: String,
    val weight: String,
    val prefilled: Boolean,
    val confirm: Boolean,
    val toggled: Set<Long>,
    /** Плановый блок в фокусе (A3f); 0 — фокуса нет. */
    val focus: Long,
)

private data class EditState(
    val blockId: Long?,
    val setId: Long?,
    val weight: String,
    val reps: String,
    val isBodyweight: Boolean,
    /** Вес тренажёра подхода: подпись поля и сумма при сохранении. */
    val machineKg: Double,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class WorkoutsViewModel(private val repo: GymRepository) : ViewModel() {

    private val repsInput = MutableStateFlow("")
    private val weightInput = MutableStateFlow("")
    private val weightPrefilled = MutableStateFlow(true)
    private val finishConfirm = MutableStateFlow(false)
    private val noSetsBlockId = MutableStateFlow<Long?>(null)
    // id блоков, чьё раскрытие переключил пользователь (тап по строке): у активного блока
    // состояние обратное (по умолчанию раскрыт), у завершённого — прямое (по умолчанию свёрнут).
    // Живое, сбрасывается между сессиями.
    private val toggledBlocks = MutableStateFlow<Set<Long>>(emptySet())
    // Состояние диалога правки подхода.
    private val editBlockId = MutableStateFlow<Long?>(null)
    private val editSetId = MutableStateFlow<Long?>(null)
    private val editWeight = MutableStateFlow("")
    private val editReps = MutableStateFlow("")
    private val editIsBodyweight = MutableStateFlow(false)
    // Вес тренажёра правимого подхода: поле показывает добавочный вес, сохраняется сумма.
    private val editMachineKg = MutableStateFlow(0.0)
    // Состояние диалога комментария: поле живёт в состоянии экрана, как поля диалога
    // правки подхода, — набранный текст должен появляться в поле.
    private val commentDialog = MutableStateFlow<CommentUi?>(null)
    // Активный блок, для которого открыт лист истории упражнения (иконка «i»);
    // 0 — лист закрыт. Лист закрывается вместе с активным блоком (упражнение завершено).
    private val infoBlockId = MutableStateFlow(0L)
    // Секундомер отдыха: время последнего добавленного подхода текущей сессии.
    // Подходов нет — точка отсчёта берётся из старта сессии. Значение живёт только
    // здесь, в базе время создания подхода не хранится; сбрасывается между сессиями.
    private val lastSetMillis = MutableStateFlow<Long?>(null)
    // Открытый лист выбора шаблона при старте (A9).
    private val showStartSheet = MutableStateFlow(false)
    // Плановый блок в фокусе (A3f); 0 — фокуса нет. Живое состояние экрана, в базу не пишется.
    private val plannedFocusBlockId = MutableStateFlow(0L)

    /** Тик секундомера отдыха: реальное время, обновление каждые 100 мс, пока экран активен.
     * Тикает только пока секундомер собран: на других экранах и в фоне поток останавливается. */
    val restTick: StateFlow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(100)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), System.currentTimeMillis())

    private val bound30 = Instant.now().minus(30, ChronoUnit.DAYS).toEpochMilli()

    init {
        viewModelScope.launch {
            // A4: выбранное упражнение уходит туда, откуда открыт лист — в сессию,
            // в плановый блок сессии или в строку редактора шаблона.
            combine(repo.pickerResult, repo.pickerTarget) { picked, target -> picked to target }
                .collect { (picked, target) ->
                if (picked == null) return@collect
                when (target) {
                    PickerTarget.SESSION -> {
                        val session = repo.activeSessionOnce()
                        if (session != null) {
                            val newBlockId = repo.addExerciseToSession(session.id, picked)
                            // Новый активный блок раскрыт по умолчанию.
                            toggledBlocks.value = toggledBlocks.value - newBlockId
                            val exercise = repo.exerciseByIdOnce(picked)
                            prefillFor(
                                picked,
                                exercise?.isBodyweight ?: false,
                                exercise?.machineWeightKg ?: 0.0,
                            )
                        }
                    }
                    PickerTarget.PLANNED -> {
                        val session = repo.activeSessionOnce()
                        if (session != null) {
                            repo.addPlannedExerciseToSession(session.id, picked)
                        }
                    }
                    PickerTarget.TEMPLATE ->
                        repo.addExerciseToTemplate(repo.pickerPlanTemplateId.value, picked)
                }
                repo.clearPickerResult()
            }
        }
    }

    private suspend fun prefillFor(exerciseId: Long, isBodyweight: Boolean, machineKg: Double = 0.0) {
        if (isBodyweight) {
            val lastR = repo.lastRepsForExercise(exerciseId)
            weightInput.value = ""
            repsInput.value = lastR?.toString() ?: "10"
            weightPrefilled.value = false
        } else {
            val lastW = repo.lastWeightForExercise(exerciseId)
            val lastR = repo.lastRepsForExercise(exerciseId)
            // Поле — добавочный вес: из хранимой суммы вычитается вес тренажёра.
            weightInput.value = lastW?.let { formatWeight(additionalWeight(it, machineKg)) } ?: ""
            repsInput.value = lastR?.toString() ?: "10"
            weightPrefilled.value = true
        }
    }

    /** Пункты листа старта (A9) по русскому алфавиту: порядок считает Kotlin. */
    private val startRows: Flow<List<TemplateStartUi>> = repo.templateRows().map { rows ->
        rows.map { TemplateStartUi(it.id, "${it.name} · ${exercisesLabel(it.exerciseCount)}") }
            .sortedBy { russianAlphaKey(it.label) }
    }

    val uiState: StateFlow<WorkoutUiState> = combine(
        repo.lastSession(),
        repo.countSince(bound30),
        repo.countAll(),
        repo.activeSession(),
        lastSetMillis,
    ) { last, c30, total, session, lastSet -> Base(last, c30, total, session, lastSet) }
        .flatMapLatest { base ->
            val session = base.session
            val today = formatDateFull(System.currentTimeMillis())
            val lastLabel = base.last?.let { formatDateShort(it.startMillis) }
            if (session == null) {
                // A1: число шаблонов и лист старта (A9).
                combine(
                    flow { emit(base) },
                    combine(showStartSheet, startRows, repo.countTemplates()) { show, rows, count ->
                        Triple(show, rows, count)
                    },
                ) { _, sheet ->
                    WorkoutUiState(
                        todayLabel = today,
                        lastWorkoutLabel = lastLabel,
                        lastSessionId = base.last?.id,
                        count30 = base.c30,
                        totalCount = base.total,
                        templateCount = sheet.third,
                        showStartSheet = sheet.first,
                        startSheet = sheet.second,
                        session = null,
                    )
                }
            } else {
                val queries = combine(
                    combine(
                        repo.blocksForSession(session.id),
                        repsInput,
                        weightInput,
                        weightPrefilled,
                        finishConfirm,
                    ) { blocks, reps, weight, prefilled, confirm ->
                        val active = blocks.firstOrNull { it.block.status == BlockStatus.ACTIVE }
                        Sext(
                            blocks = blocks,
                            blockId = active?.block?.id ?: 0L,
                            exerciseId = active?.block?.exerciseId ?: 0L,
                            exerciseName = active?.exercise?.name ?: "",
                            isBodyweight = active?.exercise?.isBodyweight ?: false,
                            machineWeight = active?.exercise?.machineWeightKg ?: 0.0,
                            reps = reps,
                            weight = weight,
                            prefilled = prefilled,
                            confirm = confirm,
                            toggled = emptySet(),
                            focus = 0L,
                        )
                    },
                    combine(toggledBlocks, plannedFocusBlockId) { toggled, focus -> toggled to focus },
                ) { s, (toggled, focus) -> s.copy(toggled = toggled, focus = focus) }
                combine(
                    queries,
                    noSetsBlockId,
                    combine(
                        combine(editBlockId, editSetId, editWeight, editReps, editIsBodyweight) { b, s, w, r, bw ->
                            EditState(b, s, w, r, bw, 0.0)
                        },
                        editMachineKg,
                    ) { state, m -> state.copy(machineKg = m) },
                    combine(commentDialog, infoBlockId) { comment, infoId -> comment to infoId },
                    infoRows(queries),
                ) { q, noSets, edit, commentAndInfo, rows ->
                    val (comment, infoId) = commentAndInfo
                    val sessionUi = buildSessionUi(
                        session,
                        q.blocks,
                        q.reps,
                        q.weight,
                        q.prefilled,
                        q.toggled,
                        base.lastSetMillis,
                        q.focus,
                    )
                    WorkoutUiState(
                        todayLabel = today,
                        lastWorkoutLabel = lastLabel,
                        count30 = base.c30,
                        totalCount = base.total,
                        session = sessionUi,
                        showFinishConfirm = q.confirm,
                        finishPlannedText = sessionUi.plannedCount
                            .takeIf { it > 0 }
                            ?.let { plannedFinishText(it) },
                        noSetsBlockId = noSets,
                        editSetBlockId = edit.blockId,
                        editSetId = edit.setId,
                        editWeight = edit.weight,
                        editReps = edit.reps,
                        editIsBodyweight = edit.isBodyweight,
                        editMachineWeight = edit.machineKg,
                        commentDialog = comment,
                        infoSheet = buildInfoUi(q, infoId, rows),
                    )
                }
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            WorkoutUiState(todayLabel = formatDateFull(System.currentTimeMillis())),
        )

    /**
     * Лист истории упражнения: строки запроса группируются по тренировке
     * (запрос уже отсортирован: свежая сверху, подходы по порядку), берутся
     * первые 3 тренировки. Лист открыт, пока его блок — активный блок сессии.
     */
    private fun buildInfoUi(q: Sext, infoId: Long, rows: List<ExerciseHistorySessionRow>): InfoUi? {
        if (infoId == 0L || infoId != q.blockId) return null
        val sessions = rows.groupBy { it.sessionId }.values.take(3).map { list ->
            InfoSessionUi(
                startMillis = list.first().startMillis,
                sets = list.sortedBy { it.orderInExercise }.map {
                    SetEntry(
                        workoutExerciseId = 0L,
                        orderInExercise = it.orderInExercise,
                        weightKg = it.weightKg,
                        reps = it.reps,
                    )
                },
                comment = list.firstNotNullOfOrNull { it.exerciseComment },
            )
        }
        return InfoUi(
            blockId = q.blockId,
            exerciseName = q.exerciseName,
            isBodyweight = q.isBodyweight,
            machineWeightKg = q.machineWeight,
            sessions = sessions,
        )
    }

    /**
     * Строки истории активного упражнения: id упражнения берётся из состояния
     * блоков, поток переподписывается на запрос при его смене, пока лист открыт
     * (infoBlockId = 0 — лист закрыт).
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun infoRows(queries: Flow<Sext>): Flow<List<ExerciseHistorySessionRow>> =
        combine(queries, infoBlockId) { q, infoId ->
            if (infoId == 0L) 0L else q.exerciseId
        }.distinctUntilChanged().flatMapLatest { exId ->
            if (exId == 0L) flowOf(emptyList())
            else repo.lastExerciseSessions(exId)
        }

    private fun buildSessionUi(
        session: WorkoutSession,
        blocks: List<BlockWithExercise>,
        reps: String,
        weight: String,
        prefilled: Boolean,
        toggled: Set<Long>,
        lastSetMillis: Long?,
        focus: Long,
    ): SessionUi {
        // Начатые и завершённые блоки идут по порядку добавления, плановые — после них,
        // по порядку добавления (шаблонные при старте и добавленные вручную).
        val started = blocks.filter { it.block.status != BlockStatus.PLANNED }
        val planned = blocks.filter { it.block.status == BlockStatus.PLANNED }
        val activeId = started.firstOrNull { it.block.status == BlockStatus.ACTIVE }?.block?.id
        val lastDoneId = started.filter { it.block.status == BlockStatus.DONE }.maxOfOrNull { it.block.id }
        val blocksUi = (started + planned).map { b ->
            val isActive = b.block.status == BlockStatus.ACTIVE
            val isPlanned = b.block.status == BlockStatus.PLANNED
            BlockUi(
                blockId = b.block.id,
                exerciseId = b.block.exerciseId,
                name = b.exercise.name,
                imagePath = b.exercise.imagePath,
                sets = b.sets.sortedBy { it.orderInExercise },
                isActive = isActive,
                // A3a: «↻» только на последнем завершённом блоке и только когда
                // активного упражнения нет — иначе возобновление даёт два активных блока.
                showResume = activeId == null &&
                    b.block.status == BlockStatus.DONE && b.block.id == lastDoneId,
                isBodyweight = b.exercise.isBodyweight,
                machineWeightKg = b.exercise.machineWeightKg,
                // Активный раскрыт по умолчанию (и после восстановления сессии),
                // завершённый — свёрнут; переключение пользователя инвертирует дефолт.
                // Плановый блок не раскрывается: подходов у него нет.
                isExpanded = !isPlanned && (if (isActive) b.block.id !in toggled else b.block.id in toggled),
                comment = b.block.comment,
                isPlanned = isPlanned,
                isFocused = isPlanned && focus == b.block.id,
            )
        }
        return SessionUi(
            sessionId = session.id,
            startMillis = session.startMillis,
            exerciseCount = started.size,
            plannedCount = planned.size,
            templateId = session.templateId,
            activeBlockId = blocksUi.firstOrNull { it.isActive }?.blockId,
            blocks = blocksUi,
            repsInput = reps,
            weightInput = weight,
            weightPrefilled = prefilled,
            comment = session.comment,
            restAnchorMillis = lastSetMillis ?: session.startMillis,
        )
    }

    fun startSession() {
        viewModelScope.launch {
            repo.startSession()
            // Новая сессия: подходов нет, секундомер отдыха считает от её старта.
            lastSetMillis.value = null
            toggledBlocks.value = emptySet()
            infoBlockId.value = 0L
            plannedFocusBlockId.value = 0L
        }
    }

    /**
     * Тап «Начать тренировку» на A1: шаблонов нет — сессия начинается сразу,
     * шаблоны есть — открывается лист выбора (A9).
     */
    fun openStartWorkout() {
        if (uiState.value.templateCount == 0) {
            startSession()
        } else {
            showStartSheet.value = true
        }
    }

    /** Лист закрыт свайпом, тапом вне листа или «Назад»: тренировка не начинается. */
    fun closeStartSheet() {
        showStartSheet.value = false
    }

    /** Пункт «Без шаблона»: сессия стартует без плановых блоков, плановые можно
     *  добавить строкой «+ Плановое упражнение»; лист закрывается сразу,
     *  иначе флаг переживает завершение тренировки и лист появляется на A1. */
    fun startPlainSession() {
        showStartSheet.value = false
        startSession()
    }

    /** Пункт листа старта: сессия с плановыми блоками по строкам шаблона. */
    fun startFromTemplate(templateId: Long) {
        showStartSheet.value = false
        viewModelScope.launch {
            repo.startSessionFromTemplate(templateId)
            lastSetMillis.value = null
            toggledBlocks.value = emptySet()
            infoBlockId.value = 0L
            plannedFocusBlockId.value = 0L
        }
    }

    /** A2/A3: лист A4, выбранный exercise становится активным блоком.
     *  Чип «План» в A4 не показывается: плановый шаблон сбрасывается. */
    fun openPickerTarget() {
        repo.pickerTarget.value = PickerTarget.SESSION
        repo.pickerPlanTemplateId.value = 0L
    }

    /** Пунктирная строка A3p: лист A4, выбранный exercise становится плановым блоком в конце списка. */
    fun openPlannedPicker() {
        repo.pickerTarget.value = PickerTarget.PLANNED
        repo.pickerPlanTemplateId.value = uiState.value.session?.templateId ?: 0L
    }

    /** Тап по плановой строке даёт фокус, повторный тап по той же строке снимает его. */
    fun focusPlanned(blockId: Long) {
        plannedFocusBlockId.value = if (plannedFocusBlockId.value == blockId) 0L else blockId
    }

    /** «Начать упражнение» в фокусе: плановый блок становится активным. */
    fun startPlanned(blockId: Long) {
        plannedFocusBlockId.value = 0L
        viewModelScope.launch {
            val session = uiState.value.session ?: return@launch
            val block = session.blocks.firstOrNull { it.blockId == blockId } ?: return@launch
            repo.resumeBlock(blockId)
            prefillFor(block.exerciseId, block.isBodyweight, block.machineWeightKg)
            // Начатый блок активен и раскрыт: поля и кнопки нужны сразу.
            toggledBlocks.value = toggledBlocks.value - blockId
        }
    }

    /** «Удалить» в фокусе: упражнение убирается из текущей сессии, шаблон не меняется. */
    fun removePlanned(blockId: Long) {
        plannedFocusBlockId.value = 0L
        viewModelScope.launch { repo.deleteBlock(blockId) }
    }

    /** Тап по строке блока: раскрыть/свернуть. Работает и на активном блоке, поля при сворачивании сохраняются. */
    fun toggleExpand(blockId: Long) {
        val block = uiState.value.session?.blocks?.firstOrNull { it.blockId == blockId }
        if (block?.isPlanned == true) return
        toggledBlocks.value =
            if (blockId in toggledBlocks.value) toggledBlocks.value - blockId
            else toggledBlocks.value + blockId
    }

    fun setRepsInput(text: String) {
        repsInput.value = text
    }

    fun setWeightInput(text: String) {
        weightInput.value = text
        weightPrefilled.value = false
    }

    fun addSet() {
        val session = uiState.value.session ?: return
        val active = session.activeBlockId ?: return
        val block = session.blocks.firstOrNull { it.blockId == active } ?: return
        val reps = repsInput.value.toIntOrNull() ?: 10
        if (reps <= 0) return
        val additional = weightInput.value.replace(',', '.').toDoubleOrNull() ?: 0.0
        // В подход пишется сумма: вес тренажёра плюс добавочный вес; у упражнения
        // без дополнительного веса вес подхода равен весу тренажёра.
        val stored = if (block.isBodyweight) {
            block.machineWeightKg
        } else {
            sumWeight(additional, block.machineWeightKg)
        }
        // Момент добавления подхода — новая точка отсчёта секундомера отдыха.
        lastSetMillis.value = System.currentTimeMillis()
        viewModelScope.launch {
            repo.addSet(active, reps, stored)
            // Следующий подход подставляет добавочный вес этого подхода;
            // раскрытие блока не меняем.
            if (!block.isBodyweight) {
                weightInput.value = formatWeight(additional)
            }
            weightPrefilled.value = true
            repsInput.value = reps.toString()
        }
    }

    fun finishExercise(blockId: Long) {
        viewModelScope.launch {
            val session = uiState.value.session ?: return@launch
            val block = session.blocks.firstOrNull { it.blockId == blockId } ?: return@launch
            if (block.sets.isEmpty()) {
                noSetsBlockId.value = blockId
            } else {
                repo.finishBlock(blockId)
                // Завершённый блок свёрнут по умолчанию: снимаем переключение раскрытия.
                toggledBlocks.value = toggledBlocks.value - blockId
            }
        }
    }

    /** A6: «Завершить без записи» — упражнение в сессию не попадает. */
    fun confirmNoSets() {
        val blockId = noSetsBlockId.value ?: return
        viewModelScope.launch {
            repo.deleteBlock(blockId)
            noSetsBlockId.value = null
            toggledBlocks.value = toggledBlocks.value - blockId
            if (infoBlockId.value == blockId) infoBlockId.value = 0L
        }
    }

    fun continueExercise() {
        val blockId = noSetsBlockId.value
        noSetsBlockId.value = null
        if (blockId != null) {
            // «Продолжить» — блок остаётся активным и раскрывается: кнопки нужны сразу.
            toggledBlocks.value = toggledBlocks.value - blockId
        }
    }

    fun resumeBlock(blockId: Long) {
        viewModelScope.launch {
            val session = uiState.value.session ?: return@launch
            val block = session.blocks.firstOrNull { it.blockId == blockId } ?: return@launch
            repo.resumeBlock(blockId)
            prefillFor(block.exerciseId, block.isBodyweight, block.machineWeightKg)
            // Возобновлённый блок активен и раскрыт: поля и кнопки нужны сразу.
            toggledBlocks.value = toggledBlocks.value - blockId
        }
    }

    /** A5: подтверждение только при наличии упражнений; пустая сессия не порождает запись. */
    fun completeWorkout() {
        viewModelScope.launch {
            val session = uiState.value.session ?: return@launch
            if (session.blocks.isEmpty()) {
                repo.deleteSession(session.sessionId)
            } else {
                finishConfirm.value = true
            }
        }
    }

    fun confirmComplete() {
        val sessionId = uiState.value.session?.sessionId ?: return
        viewModelScope.launch {
            // Плановые блоки снимаются перед записью: в журнал попадают только записанные упражнения.
            repo.removePlannedBlocks(sessionId)
            // Ни одно упражнение не записано — пустая сессия не попадает в журнал.
            if (repo.blocksOnce(sessionId).isEmpty()) {
                repo.deleteSession(sessionId)
            } else {
                repo.completeSession(sessionId)
            }
            finishConfirm.value = false
            toggledBlocks.value = emptySet()
            commentDialog.value = null
            infoBlockId.value = 0L
            lastSetMillis.value = null
            plannedFocusBlockId.value = 0L
        }
    }

    fun cancelComplete() {
        finishConfirm.value = false
    }

    // ——— Правка и удаление подхода ———

    /** Открыть диалог правки: подставить текущие значения подхода.
     *  Показывает добавочный вес — хранимая сумма минус вес тренажёра. */
    fun openEditSet(
        blockId: Long,
        setId: Long,
        weightKg: Double,
        reps: Int,
        isBodyweight: Boolean,
        machineKg: Double,
    ) {
        editBlockId.value = blockId
        editSetId.value = setId
        editWeight.value = if (isBodyweight) "" else formatWeight(additionalWeight(weightKg, machineKg))
        editReps.value = reps.toString()
        editIsBodyweight.value = isBodyweight
        editMachineKg.value = machineKg
    }

    fun setEditWeight(text: String) {
        editWeight.value = text
    }

    fun setEditReps(text: String) {
        editReps.value = text
    }

    /** «Сохранить»: обновить подход; пустые значения не сохраняются.
     *  В базу пишется сумма: добавочный вес плюс вес тренажёра. */
    fun saveEditSet() {
        val setId = editSetId.value ?: return
        val reps = editReps.value.toIntOrNull() ?: return
        val weight = if (editIsBodyweight.value) editMachineKg.value
        else sumWeight(editWeight.value.replace(',', '.').toDoubleOrNull() ?: return, editMachineKg.value)
        if (reps <= 0) return
        viewModelScope.launch {
            repo.editSet(setId, weight, reps)
            closeEditDialog()
        }
    }

    /** «Удалить»: убрать подход; если блок остался без подходов — A6. */
    fun deleteSet() {
        val setId = editSetId.value ?: return
        val blockId = editBlockId.value ?: return
        viewModelScope.launch {
            repo.removeSet(setId)
            closeEditDialog()
            // Если удалён последний подход блока — показать A6.
            val session = uiState.value.session ?: return@launch
            val block = session.blocks.firstOrNull { it.blockId == blockId }
            if (block != null && block.sets.size == 1) {
                noSetsBlockId.value = blockId
            }
        }
    }

    fun cancelEditSet() {
        closeEditDialog()
    }

    private fun closeEditDialog() {
        editBlockId.value = null
        editSetId.value = null
        editWeight.value = ""
        editReps.value = ""
        editIsBodyweight.value = false
        editMachineKg.value = 0.0
    }

    // ——— Комментарии тренировки и упражнения ———

    /** Открыть диалог комментария: blockId = null — комментарий тренировки. */
    fun openComment(blockId: Long?) {
        val session = uiState.value.session ?: return
        val text = if (blockId == null) {
            session.comment
        } else {
            session.blocks.firstOrNull { it.blockId == blockId }?.comment
        }
        commentDialog.value = CommentUi(isSession = blockId == null, blockId = blockId, text = text ?: "")
    }

    /** Ввод поля диалога: изменение, выходящее за лимит, отклоняется — поле не
     * меняется, знак, набитый после 250-го, не попадает в комментарий. */
    fun setCommentText(text: String) {
        val dialog = commentDialog.value ?: return
        if (commentLength(text) > COMMENT_LIMIT) return
        commentDialog.value = dialog.copy(text = text)
    }

    /** «Сохранить»: пустое поле записывает отсутствие комментария. */
    fun saveComment() {
        val dialog = commentDialog.value ?: return
        val value = dialog.text.trim().ifEmpty { null }
        viewModelScope.launch {
            if (dialog.isSession) {
                val sessionId = uiState.value.session?.sessionId ?: return@launch
                repo.setSessionComment(sessionId, value)
            } else {
                val blockId = dialog.blockId ?: return@launch
                repo.setExerciseComment(blockId, value)
            }
            commentDialog.value = null
        }
    }

    /** «Удалить»: очищает комментарий; строка остаётся с подсказом. */
    fun clearComment() {
        val dialog = commentDialog.value ?: return
        viewModelScope.launch {
            if (dialog.isSession) {
                val sessionId = uiState.value.session?.sessionId ?: return@launch
                repo.setSessionComment(sessionId, null)
            } else {
                val blockId = dialog.blockId ?: return@launch
                repo.setExerciseComment(blockId, null)
            }
            commentDialog.value = null
        }
    }

    fun cancelComment() {
        commentDialog.value = null
    }

    // ——— Лист истории упражнения (иконка «i») ———

    /** Открыть лист истории: только для активного блока, иконка в раскрытом блоке. */
    fun openInfo(blockId: Long) {
        val session = uiState.value.session ?: return
        if (session.activeBlockId == blockId) {
            infoBlockId.value = blockId
        }
    }

    /** Закрыть лист (свайп, тап вне листа, «Назад»). */
    fun closeInfo() {
        infoBlockId.value = 0L
    }
}
