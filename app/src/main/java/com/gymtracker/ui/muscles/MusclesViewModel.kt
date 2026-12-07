package com.gymtracker.ui.muscles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymtracker.data.AreaExerciseRow
import com.gymtracker.data.GymRepository
import com.gymtracker.data.Muscle
import com.gymtracker.data.MuscleArea
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MuscleChipUi(val id: Long, val name: String, val selected: Boolean)

data class AreaUi(
    val id: Long,
    val name: String,
    val open: Boolean,
    /** Фильтр «Все»: чип первый в ряду, выбран по умолчанию при раскрытии области. */
    val allSelected: Boolean,
    val muscles: List<MuscleChipUi>,
)

data class MuscleRowUi(val id: Long, val name: String, val imagePath: String?, val hidden: Boolean)

data class MusclesUiState(
    val areas: List<AreaUi> = emptyList(),
    /** Видимые упражнения фильтра («Все» — вся область), по алфавиту, без дублей. */
    val exercises: List<MuscleRowUi> = emptyList(),
    /** Скрытые упражнения фильтра, тоже по алфавиту; заголовок считает по фильтру. */
    val hiddenExercises: List<MuscleRowUi> = emptyList(),
    /** Блок «Скрытое»: по умолчанию свёрнут. */
    val hiddenExpanded: Boolean = false,
    /** Упражнения без основной мышцы — блок «Не задано» под всеми группами. */
    val noMuscleExercises: List<MuscleRowUi> = emptyList(),
    /** Блок «Не задано»: по умолчанию свёрнут. */
    val noMuscleExpanded: Boolean = false,
)

/** Промежуточный срез состояния, чтобы у combine() осталось пять потоков. */
private data class Selection(
    val areas: List<MuscleArea>,
    val open: Long?,
    val muscles: List<Muscle>,
    val sel: MuscleSelection?,
    val visible: List<AreaExerciseRow>,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MusclesViewModel(private val repo: GymRepository) : ViewModel() {

    /** null — все аккордеоны свернуты: так экран открывается при запуске приложения. */
    private val openArea = MutableStateFlow<Long?>(null)
    private val selectedMuscle = MutableStateFlow<MuscleSelection?>(null)
    private val hiddenExpanded = MutableStateFlow(false)
    private val noMuscleExpanded = MutableStateFlow(false)

    /** Упражнения без основной мышцы — независимы от открытой области. */
    private val noPrimaryFlow = repo.exercisesWithoutPrimary()

    private val musclesFlow: Flow<List<Muscle>> = openArea.flatMapLatest { area ->
        if (area == null) flowOf(emptyList()) else repo.musclesForArea(area)
    }

    /** Эффективный фильтр: сохранённая мышца, если она в открытой области, иначе «Все». */
    private val selFlow: StateFlow<MuscleSelection?> = combine(openArea, musclesFlow, selectedMuscle) { area, muscles, sel ->
        if (area == null) {
            null
        } else if (sel is MuscleSelection.Muscle && sel.id in muscles.map(Muscle::id)) {
            sel
        } else {
            MuscleSelection.All
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Строки связей мышца→упражнение открытой области (основная и вторичная роли). */
    private val rowsFlow: Flow<List<AreaExerciseRow>> = openArea.flatMapLatest { area ->
        if (area == null) flowOf(emptyList()) else repo.areaExerciseRows(area)
    }

    private val visibleFlow: Flow<List<AreaExerciseRow>> =
        combine(selFlow, rowsFlow) { sel, rows -> filteredAreaRows(rows, sel, hidden = false) }

    private val hiddenFlow: Flow<List<AreaExerciseRow>> =
        combine(selFlow, rowsFlow) { sel, rows -> filteredAreaRows(rows, sel, hidden = true) }

    init {
        // Блок «Скрытое» по умолчанию свёрнут. Если скрытых упражнений не осталось
        // (последнее вернули в общий список), состояние сбрасываем: следующее скрытое
        // упражнение появится в уже свёрнутом блоке, а не сразу раскрытым.
        viewModelScope.launch {
            combine(hiddenFlow, hiddenExpanded) { hidden, expanded -> hidden.isEmpty() }
                .collect { isEmpty -> if (isEmpty) hiddenExpanded.value = false }
        }
        // То же для блока «Не задано»: без упражнений без основной мышцы раскрытие сбрасывается.
        viewModelScope.launch {
            noPrimaryFlow
                .collect { exercises -> if (exercises.isEmpty()) noMuscleExpanded.value = false }
        }
    }

    val uiState: StateFlow<MusclesUiState> = combine(
        combine(
            repo.areas(),
            openArea,
            musclesFlow,
            selFlow,
            visibleFlow,
        ) { areas, open, muscles, sel, visible ->
            Selection(areas, open, muscles, sel, visible)
        },
        hiddenFlow,
        hiddenExpanded,
        noPrimaryFlow,
        noMuscleExpanded,
    ) { selection, hidden, expanded, noPrimary, noMuscleExpanded ->
        MusclesUiState(
            areas = selection.areas.map { a ->
                AreaUi(
                    id = a.id,
                    name = a.name,
                    open = a.id == selection.open,
                    allSelected = a.id == selection.open && selection.sel == MuscleSelection.All,
                    muscles = if (a.id == selection.open) {
                        selection.muscles.map {
                            MuscleChipUi(
                                it.id,
                                it.name,
                                selection.sel is MuscleSelection.Muscle && it.id == (selection.sel as MuscleSelection.Muscle).id,
                            )
                        }
                    } else {
                        emptyList()
                    },
                )
            },
            exercises = selection.visible.map { MuscleRowUi(it.exerciseId, it.name, it.imagePath, hidden = false) },
            hiddenExercises = hidden.map { MuscleRowUi(it.exerciseId, it.name, it.imagePath, hidden = true) },
            hiddenExpanded = expanded,
            // Сортировка по алфавиту уже на стороне запроса блока «Не задано».
            noMuscleExercises = noPrimary.map { MuscleRowUi(it.id, it.name, it.imagePath, hidden = it.isHidden) },
            noMuscleExpanded = noMuscleExpanded,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MusclesUiState())

    /**
     * Аккордеон: повторное нажатие на заголовок сворачивает область.
     * Открытая область и выбранный фильтр живут всю сессию приложения —
     * возврат из вложенных экранов («Мышцы» → карточка/форма) их не сбрасывает,
     * пользователь видит, где произошло изменение.
     */
    fun openArea(id: Long) {
        val opening = openArea.value != id
        openArea.value = if (opening) id else null
        // При сворачивании выбор сбрасывается, чтобы при повторном открытии
        // активным стал фильтр «Все». При открытии новой области сохранённая
        // мышца старой области не подходит — эффективный выбор тоже «Все».
        if (!opening) selectedMuscle.value = null
        // Блок «Скрытое» снова свёрнут: он свёрнут по умолчанию.
        hiddenExpanded.value = false
    }

    fun selectMuscle(id: Long) {
        selectedMuscle.value = MuscleSelection.Muscle(id)
    }

    /** Чип «Все»: упражнения всей области по основной и вторичной мышце. */
    fun selectAll() {
        selectedMuscle.value = MuscleSelection.All
    }

    /** Слово «Скрытое»: раскрыть/свернуть блок скрытых упражнений. */
    fun toggleHiddenSection() {
        hiddenExpanded.value = !hiddenExpanded.value
    }

    /** Слово «Не задано»: раскрыть/свернуть блок упражнений без основной мышцы. */
    fun toggleNoMuscleSection() {
        noMuscleExpanded.value = !noMuscleExpanded.value
    }

    /** Иконка глаза: скрыть упражнение или вернуть его в общий список. */
    fun toggleExerciseHidden(id: Long) {
        viewModelScope.launch {
            val current = repo.exerciseByIdOnce(id) ?: return@launch
            repo.setExerciseHidden(id, !current.isHidden)
        }
    }

    /** Форма создания открывается с уже выбранной основной мышью; в режиме «Все» мышцы нет. */
    fun selectedMuscleId(): Long? = (selFlow.value as? MuscleSelection.Muscle)?.id
}
