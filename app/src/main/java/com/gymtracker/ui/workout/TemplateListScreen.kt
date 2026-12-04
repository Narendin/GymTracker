package com.gymtracker.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.gymtracker.ui.components.BackHeader
import com.gymtracker.ui.components.DangerSmallButton
import com.gymtracker.ui.components.OutlinedSmallButton
import com.gymtracker.ui.components.PrimaryButton
import com.gymtracker.ui.components.ScreenTitle
import com.gymtracker.ui.components.TextConfirmDialog
import com.gymtracker.ui.components.textKeyboardOptions
import com.gymtracker.ui.theme.LocalGymPalette

/** testTag для автотестов: строка списка, карандаш действий, лист, диалоги и кнопка создания. */
const val TAG_TEMPLATE_BACK = "template_back"
const val TAG_TEMPLATE_CREATE = "template_create"
const val TAG_TEMPLATE_ROW = "template_row"
const val TAG_TEMPLATE_ACTIONS = "template_actions"
const val TAG_ACTION_RENAME = "template_action_rename"
const val TAG_ACTION_COPY = "template_action_copy"
const val TAG_ACTION_DELETE = "template_action_delete"
const val TAG_RENAME_FIELD = "template_rename_field"
const val TAG_RENAME_SAVE = "template_rename_save"
const val TAG_RENAME_CANCEL = "template_rename_cancel"
const val TAG_TEMPLATE_DELETE_CONFIRM = "template_delete_confirm"
const val TAG_TEMPLATE_DELETE_CANCEL = "template_delete_cancel"

/**
 * A7 — список шаблонов (вложенный из A1): строки по алфавиту, число упражнений
 * и карандаш действий в строке; «Новый шаблон» создаёт пустой шаблон.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TemplateListScreen(
    vm: TemplatesViewModel,
    onBack: () -> Unit,
    onOpenEditor: (Long) -> Unit,
) {
    val state by vm.listState.collectAsState()
    val palette = LocalGymPalette.current

    Column(Modifier.fillMaxWidth()) {
        BackHeader("← Тренировка", onClick = onBack, modifier = Modifier.testTag(TAG_TEMPLATE_BACK))
        ScreenTitle("Шаблоны", Modifier.padding(top = 4.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryButton(
                "Новый шаблон",
                onClick = { vm.createTemplate(onOpenEditor) },
                modifier = Modifier
                    .testTag(TAG_TEMPLATE_CREATE)
                    .padding(top = 8.dp),
            )
            if (state.rows.isEmpty()) {
                Text(
                    "Пока нет ни одного шаблона.",
                    fontSize = 14.sp,
                    color = palette.muted,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            state.rows.forEach { row ->
                TemplateRowCard(
                    name = row.name,
                    count = row.exercisesLabel,
                    onOpen = { onOpenEditor(row.id) },
                    onActions = { vm.openActions(row.id) },
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    // A7a — лист действий шаблона.
    val actions = state.actions
    if (actions != null) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { vm.closeActions() },
            containerColor = palette.panel,
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    actions.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                SheetRow("Переименовать", onClick = { vm.openRename(actions.id) }, testTag = TAG_ACTION_RENAME)
                SheetRow("Копировать", onClick = { vm.copyTemplate(actions.id) }, testTag = TAG_ACTION_COPY)
                SheetRow("Удалить", onClick = { vm.requestDelete(actions.id) }, testTag = TAG_ACTION_DELETE)
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // A7b — диалог переименования.
    val rename = state.rename
    if (rename != null) {
        Dialog(onDismissRequest = { vm.cancelRename() }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.panel2)
                    .padding(16.dp),
            ) {
                Text(
                    "Переименовать шаблон",
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = palette.text,
                )
                BasicTextField(
                    value = state.renameText,
                    onValueChange = { vm.setRenameText(it) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 15.sp, color = palette.text),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = textKeyboardOptions(),
                    modifier = Modifier
                        .testTag(TAG_RENAME_FIELD)
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.field)
                        .border(1.dp, palette.line, RoundedCornerShape(9.dp))
                        .padding(10.dp),
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    "Сохранить",
                    onClick = { vm.saveRename() },
                    modifier = Modifier.testTag(TAG_RENAME_SAVE),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedSmallButton(
                    "Отмена",
                    onClick = { vm.cancelRename() },
                    modifier = Modifier.testTag(TAG_RENAME_CANCEL),
                )
            }
        }
    }

    // A7c — подтверждение удаления шаблона.
    val delete = state.deleteConfirm
    if (delete != null) {
        TextConfirmDialog(
            title = "Удалить шаблон?",
            message = delete.title,
            primaryText = "Удалить",
            secondaryText = "Отмена",
            onPrimary = { vm.confirmDelete() },
            onSecondary = { vm.cancelDelete() },
            primaryTag = TAG_TEMPLATE_DELETE_CONFIRM,
            secondaryTag = TAG_TEMPLATE_DELETE_CANCEL,
        )
    }
}

/** Строка списка шаблонов: название, число упражнений, карандаш действий справа. */
@Composable
private fun TemplateRowCard(
    name: String,
    count: String,
    onOpen: () -> Unit,
    onActions: () -> Unit,
) {
    val palette = LocalGymPalette.current
    Row(
        Modifier
            .testTag(TAG_TEMPLATE_ROW)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panel)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            name,
            fontSize = 15.sp,
            lineHeight = 19.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = palette.text,
            modifier = Modifier.weight(1f),
        )
        Text(count, fontSize = 13.sp, color = palette.muted)
        // Карандаш действий — тот же приём, что в карточке упражнения.
        Box(
            Modifier
                .testTag(TAG_TEMPLATE_ACTIONS)
                .size(38.dp)
                .clip(CircleShape)
                .border(1.dp, palette.accent, CircleShape)
                .clickable(onClick = onActions),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Edit,
                contentDescription = "Действия шаблона",
                tint = palette.accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Пункт листа действий шаблона (A7a). */
@Composable
private fun SheetRow(text: String, onClick: () -> Unit, testTag: String) {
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
