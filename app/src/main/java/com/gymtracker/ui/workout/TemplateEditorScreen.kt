package com.gymtracker.ui.workout

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gymtracker.ui.components.BackHeader
import com.gymtracker.ui.components.DangerSmallButton
import com.gymtracker.ui.components.ExerciseThumb
import com.gymtracker.ui.components.PrimaryButton
import com.gymtracker.ui.components.ScreenSub
import com.gymtracker.ui.components.textKeyboardOptions
import com.gymtracker.ui.theme.LocalGymPalette
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** testTag для автотестов редактора шаблона: строка, удаление строки, ручка перетаскивания, кнопка добавления. */
const val TAG_EDITOR_BACK = "editor_back"
const val TAG_EDITOR_ADD = "editor_add_exercise"
const val TAG_EDITOR_ROW = "editor_row"
const val TAG_EDITOR_ROW_DELETE = "editor_row_delete"
const val TAG_DRAG_HANDLE = "drag_handle"
const val TAG_EDITOR_TITLE = "editor_title"

/**
 * A8 — редактор шаблона: поле «Название» с правкой, которая сохраняется сразу;
 * строки в порядке шаблона (миниатюра, название, мышцы отдельной строкой, справа
 * ручка «≡»). Тап по строке даёт фокус и кнопку «Удалить»; переставляние — только
 * жест за ручку, новый порядок пишется сразу, соседние строки сдвигаются на позицию.
 */
@Composable
fun TemplateEditorScreen(
    vm: TemplatesViewModel,
    onBack: () -> Unit,
    onOpenPicker: () -> Unit,
) {
    val state by vm.editorState.collectAsState()
    val palette = LocalGymPalette.current

    // Локальный порядок строк на время жеста: в базу новый порядок пишется по завершении перетаскивания.
    val rows = remember(state.rows) { state.rows.toMutableStateList() }
    val lazyListState = rememberLazyListState()
    // Библиотека переставляния: строка едет за пальцем, соседние плавно сдвигаются
    // на позицию, у края экрана список прокручивается, поэтому строка не прячется за границей.
    // Список меняется внутри onMove: порядок в базу пишется по концу жеста.
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        rows.add(to.index, rows.removeAt(from.index))
    }

    Column(Modifier.fillMaxWidth()) {
        BackHeader("← Шаблоны", onClick = onBack, modifier = Modifier.testTag(TAG_EDITOR_BACK))
        Text(
            "Название",
            fontSize = 12.sp,
            color = palette.muted,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        )
        // Название правится прямо здесь и сохраняется сразу: кнопки «Сохранить» нет.
        BasicTextField(
            value = state.titleText,
            onValueChange = { vm.setEditorTitle(it) },
            singleLine = true,
            textStyle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = palette.text),
            cursorBrush = SolidColor(palette.accent),
            keyboardOptions = textKeyboardOptions(),
            modifier = Modifier
                .testTag(TAG_EDITOR_TITLE)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 2.dp)
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(palette.field)
                .border(1.dp, palette.line, RoundedCornerShape(9.dp))
                .padding(10.dp),
        )
        ScreenSub(state.sub, Modifier.padding(top = 4.dp))
        PrimaryButton(
            "Добавить упражнение",
            onClick = {
                vm.openPicker()
                onOpenPicker()
            },
            modifier = Modifier
                .testTag(TAG_EDITOR_ADD)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp),
        )
        // Список занимает всю оставшуюся высоту: перетаскиваемая строка не уходит за границу.
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(rows, key = { it.rowId }) { row ->
                ReorderableItem(reorderableState, key = row.rowId) { isDragging ->
                    val shadow = animateDpAsState(if (isDragging) 8.dp else 0.dp, label = "drag shadow")
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .shadow(shadow.value, RoundedCornerShape(12.dp)),
                    ) {
                        EditorRowCard(
                            row = row,
                            onFocus = { vm.focusRow(row.rowId) },
                            onDelete = { vm.deleteRow(row.rowId) },
                            // Жест за ручку: порядок пишется в базу по завершении перетаскивания.
                            handleModifier = Modifier.draggableHandle(
                                onDragStopped = { vm.applyOrder(rows.map { it.rowId }) },
                            ).testTag(TAG_DRAG_HANDLE),
                        )
                    }
                }
            }
        }
    }
}

/** Строка редактора: миниатюра, название, мышцы отдельной строкой, ручка «≡» справа; в фокусе — кнопка «Удалить». */
@Composable
private fun EditorRowCard(
    row: EditorRowUi,
    onFocus: () -> Unit,
    onDelete: () -> Unit,
    handleModifier: Modifier,
) {
    val palette = LocalGymPalette.current
    Row(
        Modifier
            .testTag(TAG_EDITOR_ROW)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panel)
            .then(
                if (row.isFocused) Modifier.border(1.dp, palette.accent, RoundedCornerShape(12.dp))
                else Modifier
            )
            .clickable(onClick = onFocus)
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ExerciseThumb(row.imagePath)
        Column(Modifier.weight(1f)) {
            if (row.isDeleted) {
                // Строка мягко удалённого упражнения: пометка вместо названия, строки мышц нет.
                Text("Упражнение удалено", fontSize = 15.sp, lineHeight = 19.sp, color = palette.muted)
            } else {
                Text(
                    row.name,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = palette.text,
                )
                Text(row.caption, fontSize = 12.sp, color = palette.muted)
            }
        }
        if (row.isFocused) {
            DangerSmallButton(
                "Удалить",
                onClick = onDelete,
                modifier = Modifier
                    .testTag(TAG_EDITOR_ROW_DELETE)
                    .weight(1f),
            )
        }
        Box(
            handleModifier
                .testTag(TAG_DRAG_HANDLE)
                .size(38.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("≡", fontSize = 20.sp, color = palette.muted)
        }
    }
}
