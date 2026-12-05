package com.gymtracker.ui.crop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.gymtracker.crop.CropCorner
import com.gymtracker.crop.CropPhase
import com.gymtracker.crop.CropViewModel
import com.gymtracker.crop.frameHeight
import com.gymtracker.crop.frameWidth
import com.gymtracker.ui.components.BackHeader
import com.gymtracker.ui.components.ScreenTitle
import com.gymtracker.ui.theme.LocalGymPalette
import com.gymtracker.util.CropFrame
import com.gymtracker.util.PHOTO_ASPECT_H
import com.gymtracker.util.PHOTO_ASPECT_W
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

/** testTag для автотестов. */
const val TAG_CROP_BACK = "crop_back"
const val TAG_CROP_IMAGE = "crop_image"
const val TAG_CROP_FRAME = "crop_frame"
const val TAG_CROP_HANDLE_TOP_LEFT = "crop_handle_top_left"
const val TAG_CROP_HANDLE_TOP_RIGHT = "crop_handle_top_right"
const val TAG_CROP_HANDLE_BOTTOM_LEFT = "crop_handle_bottom_left"
const val TAG_CROP_HANDLE_BOTTOM_RIGHT = "crop_handle_bottom_right"
const val TAG_CROP_CONFIRM = "crop_confirm"
const val TAG_CROP_RETAKE = "crop_retake"

/** Зона захвата угла рамки: касание вокруг угла тянет рамку за этот угол. */
private val CORNER_TOUCH = 24.dp

/**
 * Экран кадрирования: снимок показан целиком, поверх — рамка 4:3 с сеткой;
 * вне рамки приглушённый серый, кадрирование оставляет только зону рамки.
 * Рамка перемещается перетаскиванием тела, тянется за любой угол
 * (противоположный угол стоит, пропорция 4:3 сохраняется) и масштабируется
 * щипком. Показ снимка при жесте не двигается, поэтому палец считается в
 * долях показа.
 *
 * Галочка вырезает прямоугольник рамки и сохраняет его в каталог фото
 * приложения; крестик отбрасывает снимок и возвращает съёмку.
 */
@Composable
fun CropScreen(
    vm: CropViewModel,
    sourcePath: String,
    onBack: () -> Unit,
    onRetake: () -> Unit,
    onCropped: (String) -> Unit,
) {
    val state by vm.cropState.collectAsState()
    val palette = LocalGymPalette.current
    val density = LocalDensity.current
    var boxWidth by remember { mutableIntStateOf(0) }
    var boxHeight by remember { mutableIntStateOf(0) }
    var areaWidth by remember { mutableIntStateOf(0) }
    var areaHeight by remember { mutableIntStateOf(0) }
    // Рамка читается на каждый жест: она меняется во время перетаскивания.
    val frame by rememberUpdatedState(state.frame)
    val cornerTouchPx = with(density) { CORNER_TOUCH.toPx() }

    LaunchedEffect(sourcePath) { vm.open(sourcePath) }
    LaunchedEffect(state.savedPath) {
        val path = state.savedPath
        if (path != null) {
            onCropped(path)
            vm.consumeSaved()
        }
    }

    Column(Modifier.fillMaxSize()) {
        // «← Форма» не работает во время сохранения: выход удалил бы снимок
        // посреди расшифровки, а вырез осиротел бы в каталоге фото.
        BackHeader(
            "← Форма",
            onClick = { if (state.phase != CropPhase.SAVING) onBack() },
            modifier = Modifier.testTag(TAG_CROP_BACK),
        )
        ScreenTitle("Кадрирование")

        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
                .onSizeChanged {
                    areaWidth = it.width
                    areaHeight = it.height
                },
            contentAlignment = Alignment.Center,
        ) {
            if (state.phase == CropPhase.FAILED) {
                Text(state.failure ?: "Снимок не найден", fontSize = 15.sp, color = palette.muted)
            }
            // Снимок читается один раз: состояние меняется во время жеста.
            val shotPath = state.sourcePath
            if (shotPath != null && state.rotatedWidth > 0 && state.rotatedHeight > 0) {
                val ratio = state.rotatedWidth.toFloat() / state.rotatedHeight.toFloat()
                // Бокс задаем явно в пропорции снимка: максимальный размер
                // пропорции снимка внутри области; снимок заполняет бокс целиком.
                // Доли рамки = доли снимка, вырез считается по пикселям снимка
                // на любом экране — область вокруг бокса остаётся фоном.
                val boxW = minOf(areaWidth, (areaHeight * ratio).toInt())
                val boxH = if (boxW > 0) (boxW / ratio).toInt() else 0
                Box(
                    Modifier
                        .size(with(density) { boxW.toDp() }, with(density) { boxH.toDp() })
                        .align(Alignment.Center)
                        .testTag(TAG_CROP_IMAGE)
                        .onSizeChanged {
                            boxWidth = it.width
                            boxHeight = it.height
                            vm.boxSize(it.width, it.height)
                        }
                        // Жест рамки: перетаскивание тела, растягивание за угол
                        // и щипок. Палец считается в долях показа снимка.
                        .pointerInput(boxWidth, boxHeight) {
                            awaitEachGesture {
                                if (boxWidth <= 0 || boxHeight <= 0) {
                                    return@awaitEachGesture
                                }
                                val down = awaitFirstDown(requireUnconsumed = true)
                                val corner = cornerAt(
                                    frame,
                                    down.position.x / boxWidth,
                                    down.position.y / boxHeight,
                                    cornerTouchPx / boxWidth,
                                    cornerTouchPx / boxHeight,
                                )
                                var pointer = down.position
                                var pinchDistance = 0f
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) {
                                        break
                                    }
                                    var dx = 0f
                                    var dy = 0f
                                    for (change in pressed) {
                                        dx += change.position.x - change.previousPosition.x
                                        dy += change.position.y - change.previousPosition.y
                                        change.consume()
                                    }
                                    pointer += Offset(dx, dy)
                                    if (pressed.size >= 2) {
                                        // Щипок: рамка масштабируется вокруг центра
                                        // по изменению расстояния между пальцами.
                                        val distance = hypot(
                                            pressed[0].position.x - pressed[1].position.x,
                                            pressed[0].position.y - pressed[1].position.y,
                                        )
                                        if (pinchDistance > 0f && distance > 0f) {
                                            vm.zoom(distance / pinchDistance)
                                        }
                                        pinchDistance = distance
                                    } else {
                                        pinchDistance = 0f
                                        if (corner != null) {
                                            vm.resize(corner, pointer.x / boxWidth, pointer.y / boxHeight)
                                        } else {
                                            vm.move(dx / boxWidth, dy / boxHeight)
                                        }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.TopStart,
                ) {
                    AsyncImage(
                        model = File(shotPath),
                        contentDescription = "Снимок для кадрирования",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Вне рамки — приглушённый серый: видно, что вырезается.
                    Canvas(Modifier.fillMaxSize()) {
                        val left = state.frame.left * size.width
                        val top = state.frame.top * size.height
                        val right = state.frame.right * size.width
                        val bottom = state.frame.bottom * size.height
                        val dim = Color(0xB0505050)
                        drawRect(dim, Offset.Zero, Size(size.width, top))
                        drawRect(dim, Offset(0f, bottom), Size(size.width, size.height - bottom))
                        drawRect(dim, Offset(0f, top), Size(left, bottom - top))
                        drawRect(dim, Offset(right, top), Size(size.width - right, bottom - top))
                    }

                    val frameLeftPx = (state.frame.left * boxWidth).toInt()
                    val frameTopPx = (state.frame.top * boxHeight).toInt()
                    val frameWidthPx = (state.frame.frameWidth * boxWidth).toInt()
                    val frameHeightPx = (state.frame.frameHeight * boxHeight).toInt()

                    // Рамка 4:3: белая граница и сетка.
                    Box(
                        Modifier
                            .offset { IntOffset(frameLeftPx, frameTopPx) }
                            .size(with(density) { frameWidthPx.toDp() }, with(density) { frameHeightPx.toDp() })
                            .testTag(TAG_CROP_FRAME),
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val line = Color.White
                            val border = 1.dp.toPx()
                            drawRect(line, style = Stroke(width = border))
                            for (column in 1 until PHOTO_ASPECT_W) {
                                val x = size.width * column / PHOTO_ASPECT_W
                                drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = border)
                            }
                            for (row in 1 until PHOTO_ASPECT_H) {
                                val y = size.height * row / PHOTO_ASPECT_H
                                drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = border)
                            }
                        }
                    }

                    // Углы рамки: белый кружок с чёрной точкой, за них тянут.
                    CropHandle(frameLeftPx, frameTopPx, TAG_CROP_HANDLE_TOP_LEFT, density)
                    CropHandle(frameLeftPx + frameWidthPx, frameTopPx, TAG_CROP_HANDLE_TOP_RIGHT, density)
                    CropHandle(frameLeftPx, frameTopPx + frameHeightPx, TAG_CROP_HANDLE_BOTTOM_LEFT, density)
                    CropHandle(frameLeftPx + frameWidthPx, frameTopPx + frameHeightPx, TAG_CROP_HANDLE_BOTTOM_RIGHT, density)
                }
            }
        }

        // Кнопки только в фазе правки: во время сохранения «Переснять» не должен
        // удалить снимок посреди расшифровки.
        if (state.phase == CropPhase.EDIT) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleAction(
                    tag = TAG_CROP_RETAKE,
                    icon = Icons.Filled.Close,
                    description = "Переснять",
                    background = palette.panel2,
                    foreground = palette.text,
                    onClick = onRetake,
                )
                CircleAction(
                    tag = TAG_CROP_CONFIRM,
                    icon = Icons.Filled.Check,
                    description = "Сохранить вырез",
                    background = palette.accent,
                    foreground = palette.onAccent,
                    onClick = { vm.confirm() },
                )
            }
        }
    }
}

/** Угол рамки, в зону которого попало касание; null, если касание не на угле. */
private fun cornerAt(
    frame: CropFrame,
    x: Float,
    y: Float,
    toleranceX: Float,
    toleranceY: Float,
): CropCorner? {
    val corners = listOf(
        CropCorner.TOP_LEFT to (frame.left to frame.top),
        CropCorner.TOP_RIGHT to (frame.right to frame.top),
        CropCorner.BOTTOM_LEFT to (frame.left to frame.bottom),
        CropCorner.BOTTOM_RIGHT to (frame.right to frame.bottom),
    )
    return corners.firstOrNull { (_, point) ->
        abs(x - point.first) <= toleranceX && abs(y - point.second) <= toleranceY
    }?.first
}

/** Угол рамки: белый кружок с чёрной точкой; сам жест снимается по показу. */
@Composable
private fun CropHandle(cornerX: Int, cornerY: Int, tag: String, density: Density) {
    val sizeDp = 24.dp
    val offsetPx = with(density) { sizeDp.toPx() }.toInt() / 2
    Box(
        Modifier
            .offset { IntOffset(cornerX - offsetPx, cornerY - offsetPx) }
            .size(sizeDp)
            .clip(CircleShape)
            .background(Color.White)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(Color.Black))
    }
}

/** Круглая кнопка действия над снимком: иконка в круге, без текста. */
@Composable
private fun CircleAction(
    tag: String,
    icon: ImageVector,
    description: String,
    background: Color,
    foreground: Color,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(background)
            .testTag(tag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = foreground)
    }
}
