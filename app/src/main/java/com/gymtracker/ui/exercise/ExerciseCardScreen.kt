package com.gymtracker.ui.exercise

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.gymtracker.data.WeightPoint
import com.gymtracker.ui.components.DangerSmallButton
import com.gymtracker.ui.components.SetChip
import com.gymtracker.ui.components.TextConfirmDialog
import com.gymtracker.ui.components.photoFile
import com.gymtracker.ui.icons.pencilIcon
import com.gymtracker.ui.theme.LocalGymPalette
import com.gymtracker.util.formatDateFull
import com.gymtracker.util.formatWeight
import com.gymtracker.util.PHOTO_ASPECT_H
import com.gymtracker.util.PHOTO_ASPECT_W
import java.io.File
import kotlin.math.max

/** testTag для автотестов. */
const val TAG_EDIT = "exercise_edit"
/** Заголовок карточки — имя упражнения, читается тестом. */
const val TAG_CARD_NAME = "card_name"
const val TAG_CARD_HISTORY_ROW = "card_history_row"
const val TAG_DELETE = "exercise_delete"
/** Кнопки диалога подтверждения удаления упражнения. */
const val TAG_DELETE_CONFIRM = "exercise_delete_confirm"
const val TAG_DELETE_CANCEL = "exercise_delete_cancel"
const val TAG_CARD_BACK = "card_back"
/** Фото в карточке: read-only, тап открывает полноэкранный просмотр. */
const val TAG_CARD_PHOTO = "card_photo"
/** Полноэкранный просмотр фото (без правки). */
const val TAG_PHOTO_VIEWER = "card_photo_viewer"
/** Подписи настроек упражнения на карточке: вес тренажёра и «без дополнительного веса». */
const val TAG_CARD_MACHINE_WEIGHT = "card_machine_weight"
const val TAG_CARD_BODYWEIGHT = "card_bodyweight"
/** Строки листа источника фото (C3a) — лист открыт только в форме. */
const val TAG_SHEET_CAMERA = "sheet_camera"
const val TAG_SHEET_GALLERY = "sheet_gallery"
const val TAG_SHEET_DELETE_PHOTO = "sheet_delete_photo"

/** C3 — карточка упражнения: read-only фото, мышцы цветом, график, история, удаление. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseCardScreen(
    vm: ExerciseViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: () -> Unit,
    onOpenSession: (Long) -> Unit,
) {
    val state by vm.cardState.collectAsState()
    val palette = LocalGymPalette.current

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).testTag(TAG_CARD_BACK).clickable(onClick = onBack)) {
                Text(state.fromLabel, fontSize = 15.sp, color = palette.muted)
            }
            // Карандаш в правом верхнем углу — редактирование (C3c).
            Box(
                Modifier
                    .size(40.dp)
                    .testTag(TAG_EDIT)
                    .clip(CircleShape)
                    .border(1.dp, palette.accent, CircleShape)
                    .clickable(onClick = onEdit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    pencilIcon(),
                    contentDescription = "Редактировать упражнение",
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Text(
            state.name,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TAG_CARD_NAME)
                .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 4.dp),
        )

        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Фото read-only: правка только в форме; тап по снимку открывает полноэкранный
            // просмотр (без правки). Заглушка — без фото или при отсутствующем файле — не кликабельна.
            val photo = photoFile(state.imagePath)
            Box(
                Modifier
                    .fillMaxWidth()
                    // Одна пропорция фото во всех местах: ширина больше высоты.
                    .aspectRatio(PHOTO_ASPECT_W.toFloat() / PHOTO_ASPECT_H)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.photo)
                    .testTag(TAG_CARD_PHOTO)
                    .then(if (photo != null) Modifier.clickable { vm.openPhotoViewer() } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                if (photo != null) {
                    AsyncImage(
                        model = photo,
                        contentDescription = "Фото упражнения",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            // Под фото только подпись «Фото».
            Text("Фото", fontSize = 13.sp, color = palette.muted)

            // Настройки упражнения: вес тренажёра и признак «без дополнительного
            // веса» видны на карточке, чтобы схема подхода не требовала формы.
            if (state.isBodyweight || state.machineWeightKg > 0.0) {
                Column(Modifier.fillMaxWidth()) {
                    if (state.machineWeightKg > 0.0) {
                        Text(
                            "Вес тренажёра: ${formatWeight(state.machineWeightKg)} кг",
                            fontSize = 13.sp,
                            color = palette.muted,
                            modifier = Modifier.testTag(TAG_CARD_MACHINE_WEIGHT),
                        )
                    }
                    if (state.isBodyweight) {
                        Text(
                            "Без дополнительного веса",
                            fontSize = 13.sp,
                            color = palette.accent,
                            modifier = Modifier
                                .testTag(TAG_CARD_BODYWEIGHT)
                                .padding(top = if (state.machineWeightKg > 0.0) 2.dp else 0.dp),
                        )
                    }
                }
            }

            // Цветовая разметка мышц: основные акцентом, вторичные контуром, подписей нет.
            if (state.muscles.isNotEmpty()) {
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.muscles.forEach { muscle ->
                        val primary = muscle.role == "PRIMARY"
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (primary) palette.accent else Color.Transparent)
                                .border(1.dp, palette.accent, RoundedCornerShape(16.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                muscle.name,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (primary) palette.onAccent else palette.accent,
                            )
                        }
                    }
                }
            }

            WeightGraph(state.points, state.isBodyweight)

            Text("История упражнения", fontSize = 15.sp, color = palette.text, modifier = Modifier.padding(top = 4.dp))
            state.history.forEach { row ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .testTag(TAG_CARD_HISTORY_ROW)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.panel)
                        .clickable { onOpenSession(row.sessionId) }
                        .padding(12.dp),
                ) {
                    Text(row.dateLabel, fontSize = 15.sp, color = palette.text)
                    FlowRow(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        row.chips.forEach { chip -> SetChip(chip) }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            DangerSmallButton(
                "Удалить упражнение",
                onClick = { vm.requestDelete() },
                modifier = Modifier.testTag(TAG_DELETE),
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (state.showDeleteConfirm) {
        TextConfirmDialog(
            title = "Удалить упражнение?",
            message = "Записи тренировок, подходы, график и история сохранятся; упражнение скроется с интерфейса.",
            primaryText = "Удалить",
            secondaryText = "Отмена",
            onPrimary = {
                vm.confirmDelete()
                onDeleted()
            },
            onSecondary = { vm.cancelDelete() },
            primaryTag = TAG_DELETE_CONFIRM,
            secondaryTag = TAG_DELETE_CANCEL,
        )
    }

    // C3: полноэкранный просмотр снимка (без правки). Свайп вверх или «назад» закрывает.
    if (state.showPhotoViewer && photoFile(state.imagePath) != null) {
        var accUp by remember { mutableStateOf(0f) }
        Dialog(
            onDismissRequest = { vm.closePhotoViewer() },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag(TAG_PHOTO_VIEWER)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { accUp = 0f },
                            onVerticalDrag = { _, dy ->
                                accUp += dy
                                if (accUp < -300f) vm.closePhotoViewer()
                            },
                        )
                    },
            ) {
                AsyncImage(
                    model = File(state.imagePath),
                    contentDescription = "Просмотр фото",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * График максимального веса (или повторов) по датам: окно по умолчанию 20 точек, листается свайпом,
 * y-ось подстраивается под видимое окно, тап по точке показывает значение и дату.
 */
@Composable
private fun WeightGraph(points: List<WeightPoint>, isBodyweight: Boolean) {
    val palette = LocalGymPalette.current
    val window = 20
    var offset by remember(points) { mutableStateOf(0) }
    var selected by remember(points) { mutableStateOf<WeightPoint?>(null) }
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()

    val desc = points.reversed()
    val start = offset.coerceIn(0, max(0, desc.size - window))
    val visible = desc.subList(start, minOf(desc.size, start + window)).reversed()

    Column(Modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.panel)
                .padding(8.dp)
                .pointerInput(points, offset) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        offset = (offset + (-dragAmount / 40f).toInt()).coerceIn(0, max(0, desc.size - window))
                    }
                }
                .pointerInput(visible) {
                    detectTapGestures { tap ->
                        if (visible.size >= 2) {
                            val x = (tap.x / size.width) * (visible.size - 1)
                            selected = visible[x.toInt().coerceIn(0, visible.size - 1)]
                        }
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            if (visible.isEmpty()) {
                drawText(
                    textMeasurer = textMeasurer,
                    text = "Нет записанных тренировок",
                    style = TextStyle(fontSize = 13.sp, color = palette.muted),
                    topLeft = Offset(8.dp.toPx(), h / 2f - 8.dp.toPx()),
                )
                return@Canvas
            }
            val values = if (isBodyweight) visible.map { it.maxReps.toDouble() }
                else visible.map { it.maxWeight }
            val minW = values.min() * 0.92
            val maxW = values.max() * 1.08
            val spread = maxW - minW
            val stepX = if (visible.size > 1) w / (visible.size - 1) else w
            val pts = visible.mapIndexed { i, p ->
                val v = if (isBodyweight) p.maxReps.toDouble() else p.maxWeight
                Offset(
                    if (visible.size == 1) w / 2f else i * stepX,
                    h - ((v - minW) / spread).toFloat() * h,
                )
            }
            val line = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                pts.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(line, palette.accent, style = Stroke(width = 2.dp.toPx()))
            pts.forEach { p -> drawCircle(palette.accent, radius = 4.dp.toPx(), center = p) }
            if (selected != null) {
                val idx = visible.indexOf(selected)
                if (idx >= 0) {
                    drawCircle(palette.text, radius = 6.dp.toPx(), center = pts[idx], style = Stroke(width = 1.dp.toPx()))
                }
            }
            val topLabel = if (isBodyweight) "${maxW.toInt()} повт." else formatWeight(maxW)
            val botLabel = if (isBodyweight) "${minW.toInt()} повт." else formatWeight(minW)
            drawText(
                textMeasurer = textMeasurer,
                text = topLabel,
                style = TextStyle(fontSize = 11.sp, color = palette.muted),
                topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
            )
            drawText(
                textMeasurer = textMeasurer,
                text = botLabel,
                style = TextStyle(fontSize = 11.sp, color = palette.muted),
                topLeft = Offset(2.dp.toPx(), h - 14.dp.toPx()),
            )
        }
        val shown = selected
        if (shown != null) {
            val valueLabel = if (isBodyweight) "${shown.maxReps} повт."
                else "${formatWeight(shown.maxWeight)} кг"
            Text(
                "$valueLabel · ${formatDateFull(shown.dateMillis)}",
                fontSize = 13.sp,
                color = palette.text,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** C3a — нижний лист источника фото: камера / галерея / удаление. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PhotoSourceSheet(
    hasPhoto: Boolean,
    onCamera: () -> Unit,
    onPicked: (Uri) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalGymPalette.current

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri -> if (uri != null) onPicked(uri) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.panel) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            // Камера — экран приложения: подтверждение снимка с галочкой и
            // крестиком нужно здесь, системная камера его дать не может.
            SheetRow("Снять фото камерой", palette, modifier = Modifier.testTag(TAG_SHEET_CAMERA), onClick = onCamera)
            SheetRow("Выбрать из галереи", palette, modifier = Modifier.testTag(TAG_SHEET_GALLERY)) { galleryLauncher.launch("image/*") }
            if (hasPhoto) {
                SheetRow("Удалить фото", palette, danger = true, modifier = Modifier.testTag(TAG_SHEET_DELETE_PHOTO), onClick = { onDelete() })
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SheetRow(
    label: String,
    palette: com.gymtracker.ui.theme.GymPalette,
    danger: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (danger) palette.danger else palette.text,
        )
    }
}
