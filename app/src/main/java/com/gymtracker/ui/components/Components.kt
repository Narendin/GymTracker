package com.gymtracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.gymtracker.ui.theme.LocalGymPalette
import com.gymtracker.util.PHOTO_ASPECT_H
import com.gymtracker.util.PHOTO_ASPECT_W
import kotlinx.coroutines.delay
import java.io.File

/**
 * Строка счётчика A1: label + значение справа, акцент, высота 56.
 * С [onClick] — кнопка перехода: строка кликабельна, стрелки нет.
 */
@Composable
fun StatRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val palette = LocalGymPalette.current
    val clickable = onClick != null && enabled
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panel)
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 17.sp, color = palette.text)
        Spacer(Modifier.weight(1f))
        Text(
            value,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.accent,
        )
    }
}

/** Длительность вспышки после тапа, мс: заметна глазу, интерфейс не замедляет. */
const val PRESS_FLASH_MS = 150L

/** Прозрачность оверлея нажатия: усиленный оверлей поверх фона кнопки. */
const val PRESS_OVERLAY_ALPHA = 0.5f

/**
 * testTag оверлея индикации нажатия: существует, пока кнопка нажата или
 * вспышка после тапа не закончилась; автотесты проверяют его наличие.
 */
const val TAG_PRESS_INDICATION = "press_indication"

/** Состояние индикации нажатия кнопки: оверлей и вспышка после тапа. */
class PressIndication internal constructor(
    /** Источник нажатий для clickable: оверлей реагирует на зажатие пальцем. */
    val interactionSource: MutableInteractionSource,
    /** Кнопка зажата: показывается оверлей. */
    val pressed: Boolean,
    /** Идёт вспышка после тапа: оверлей в полном цвете индикации. */
    val flashing: Boolean,
    /** Обработчик тапа: запускает вспышку и вызывает действие кнопки. */
    val click: () -> Unit,
)

/**
 * Индикация нажатия основных кнопок: оверлей цвета индикации во время
 * нажатия и короткая вспышка после тапа. Повторный тап перезапускает вспышку.
 */
@Composable
fun rememberPressIndication(onClick: () -> Unit): PressIndication {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    // Номер вспышки, а не флаг: повторный тап перезапускает таймер вспышки.
    var flashNonce by remember { mutableStateOf(0) }
    LaunchedEffect(flashNonce) {
        if (flashNonce != 0) {
            delay(PRESS_FLASH_MS)
            flashNonce = 0
        }
    }
    return PressIndication(
        interactionSource = interactionSource,
        pressed = pressed,
        flashing = flashNonce != 0,
        click = {
            flashNonce++
            onClick()
        },
    )
}

/**
 * Оверлей индикации нажатия: полупрозрачный во время нажатия, полный цвет
 * индикации во время вспышки. Узел с TAG_PRESS_INDICATION — для автотестов.
 * Лежит под текстом кнопки, текст остаётся читаемым (цвет текста во время
 * вспышки переключает вызывающая кнопка).
 */
@Composable
fun BoxScope.PressIndicationOverlay(press: PressIndication, color: Color) {
    if (press.pressed || press.flashing) {
        Box(
            Modifier
                .matchParentSize()
                .testTag(TAG_PRESS_INDICATION)
                .background(if (press.flashing) color else color.copy(alpha = PRESS_OVERLAY_ALPHA)),
        )
    }
}

/** Акцентная кнопка основного действия, высота 52. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val palette = LocalGymPalette.current
    val press = rememberPressIndication(onClick)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (enabled) palette.accent else palette.panel2)
            .clickable(interactionSource = press.interactionSource, indication = null, enabled = enabled, onClick = press.click),
        contentAlignment = Alignment.Center,
    ) {
        // На акцентной кнопке индикация затемняет её: вспышка в цвете текста.
        if (enabled) PressIndicationOverlay(press, palette.onAccent)
        Text(
            text,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = when {
                !enabled -> palette.muted
                press.flashing -> palette.accent
                else -> palette.onAccent
            },
        )
    }
}

/** Контурная кнопка второстепенного действия, высота 52. */
@Composable
fun OutlinedButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val palette = LocalGymPalette.current
    val press = rememberPressIndication(onClick)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(11.dp))
            .border(1.dp, if (enabled) palette.accent else palette.line, RoundedCornerShape(11.dp))
            .clickable(interactionSource = press.interactionSource, indication = null, enabled = enabled, onClick = press.click),
        contentAlignment = Alignment.Center,
    ) {
        if (enabled) PressIndicationOverlay(press, palette.indication)
        Text(
            text,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = when {
                !enabled -> palette.muted
                press.flashing -> palette.indicationText
                else -> palette.accent
            },
        )
    }
}

/** Малая контурная кнопка, высота 44 («Завершить упражнение», «Отмена»). */
@Composable
fun OutlinedSmallButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalGymPalette.current
    val press = rememberPressIndication(onClick)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, palette.accent, RoundedCornerShape(10.dp))
            .clickable(interactionSource = press.interactionSource, indication = null, onClick = press.click),
        contentAlignment = Alignment.Center,
    ) {
        PressIndicationOverlay(press, palette.indication)
        Text(
            text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (press.flashing) palette.indicationText else palette.accent,
        )
    }
}

/** Малая контурная кнопка удаления («Удалить тренировку»). */
@Composable
fun DangerSmallButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalGymPalette.current
    val press = rememberPressIndication(onClick)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, palette.dangerBorder, RoundedCornerShape(10.dp))
            .clickable(interactionSource = press.interactionSource, indication = null, onClick = press.click),
        contentAlignment = Alignment.Center,
    ) {
        PressIndicationOverlay(press, palette.indication)
        Text(
            text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (press.flashing) palette.indicationText else palette.danger,
        )
    }
}

/** bubble-подход: «5 × 85 кг». */
@Composable
fun SetChip(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val palette = LocalGymPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.field)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = palette.text)
    }
}

/** testTag миниатюры: автотест проверяет пропорцию фото в списках. */
const val TAG_EXERCISE_THUMB = "exercise_thumb"

/**
 * Файл фото по пути: null, если файл отсутствует (удалён вне приложения) —
 * вместо снимка показывается заглушка, путь в базе сохраняется.
 */
fun photoFile(path: String?): File? = path?.let { File(it) }?.takeIf { it.exists() }

/** Миниатюра фото упражнения; placeholder — панель цвета фото мокапа. */
@Composable
fun ExerciseThumb(imagePath: String?, modifier: Modifier = Modifier) {
    val palette = LocalGymPalette.current
    Box(
        modifier = modifier
            // Одна пропорция фото во всех местах: ширина больше высоты.
            .height(39.dp)
            .aspectRatio(PHOTO_ASPECT_W.toFloat() / PHOTO_ASPECT_H)
            .testTag(TAG_EXERCISE_THUMB)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.photo),
        contentAlignment = Alignment.Center,
    ) {
        photoFile(imagePath)?.let { file ->
            AsyncImage(
                model = file,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Заголовок верхнего экрана. */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    val palette = LocalGymPalette.current
    Text(
        text,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        fontSize = 19.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.text,
    )
}

/** Подзаголовок: дата и число упражнений. */
@Composable
fun ScreenSub(text: String, modifier: Modifier = Modifier) {
    val palette = LocalGymPalette.current
    Text(
        text,
        modifier = modifier.padding(start = 16.dp, end = 16.dp),
        fontSize = 13.sp,
        color = palette.muted,
    )
}

/** Заголовок возврата во вложенном экране («← Журнал»). */
@Composable
fun BackHeader(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalGymPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp)
            .clickable(onClick = onClick),
    ) {
        Text(text, fontSize = 15.sp, color = palette.muted)
    }
}

/**
 * Диалог A5/A6: заголовок по центру, акцентная кнопка, контурная — без поясняющего текста.
 * primaryTag/secondaryTag — testTag кнопок для автотестов; пустая строка — тег не присваивается.
 */
@Composable
fun ConfirmDialog(
    title: String,
    primaryText: String,
    secondaryText: String,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
    primaryTag: String = "",
    secondaryTag: String = "",
) {
    val palette = LocalGymPalette.current
    androidx.compose.ui.window.Dialog(onDismissRequest = onSecondary) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.panel2)
                .padding(16.dp),
        ) {
            Text(
                title,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = palette.text,
            )
            PrimaryButton(
                primaryText,
                onClick = onPrimary,
                modifier = if (primaryTag.isNotEmpty()) Modifier.testTag(primaryTag) else Modifier,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedSmallButton(
                secondaryText,
                onClick = onSecondary,
                modifier = if (secondaryTag.isNotEmpty()) Modifier.testTag(secondaryTag) else Modifier,
            )
        }
    }
}

/**
 * Диалог подтверждения с текстом (удаление).
 * primaryTag/secondaryTag — testTag кнопок для автотестов; пустая строка — тег не присваивается.
 */
@Composable
fun TextConfirmDialog(
    title: String,
    message: String,
    primaryText: String,
    secondaryText: String,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
    primaryTag: String = "",
    secondaryTag: String = "",
    messageTag: String = "",
) {
    val palette = LocalGymPalette.current
    androidx.compose.ui.window.Dialog(onDismissRequest = onSecondary) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                // Текст диалога под тегом: автотест проверяет его целиком, а не подстрокой.
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .then(if (messageTag.isNotEmpty()) Modifier.testTag(messageTag) else Modifier),
                fontSize = 14.sp,
                color = palette.muted,
            )
            PrimaryButton(
                primaryText,
                onClick = onPrimary,
                modifier = if (primaryTag.isNotEmpty()) Modifier.testTag(primaryTag) else Modifier,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedSmallButton(
                secondaryText,
                onClick = onSecondary,
                modifier = if (secondaryTag.isNotEmpty()) Modifier.testTag(secondaryTag) else Modifier,
            )
        }
    }
}

/** Круглая иконка-кнопка («↻», плюс в круге). */
@Composable
fun RoundIconButton(symbol: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalGymPalette.current
    val press = rememberPressIndication(onClick)
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .border(1.dp, palette.accent, androidx.compose.foundation.shape.CircleShape)
            .clickable(interactionSource = press.interactionSource, indication = null, onClick = press.click),
        contentAlignment = Alignment.Center,
    ) {
        PressIndicationOverlay(press, palette.indication)
        Text(
            symbol,
            fontSize = 18.sp,
            color = if (press.flashing) palette.indicationText else palette.accent,
        )
    }
}

/** Лимит комментария: поле диалога принимает не больше этого числа знаков. */
const val COMMENT_LIMIT = 250

/** Состояние диалога комментария: тренировка (blockId = null) или блок упражнения. */
data class CommentUi(
    val isSession: Boolean,
    val blockId: Long?,
    val text: String,
)

/** testTag поля, счётчика и кнопок диалога комментария. */
const val TAG_COMMENT_FIELD = "comment_input"
const val TAG_COMMENT_COUNTER = "comment_counter"
const val TAG_COMMENT_SAVE = "comment_save"
const val TAG_COMMENT_DELETE = "comment_delete"
const val TAG_COMMENT_CANCEL = "comment_cancel"

/** Число знаков комментария: эмодзи (суррогатная пара) считается одним знаком. */
fun commentLength(text: String): Int = text.codePointCount(0, text.length)

/**
 * Строка комментария: написанный комментарий виден без диалога, пустый — подсказ
 * «Добавить комментарий» (текста комментария строка не показывает). Тап по строке
 * открывает диалог правки; пустой комментарий не скрывает строку, иначе первую
 * запись добавить нечем.
 */
@Composable
fun CommentRow(
    text: String?,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGymPalette.current
    Text(
        text ?: "Добавить комментарий",
        fontSize = 14.sp,
        lineHeight = 19.sp,
        color = if (text != null) palette.text else palette.muted,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .testTag(testTag)
            .fillMaxWidth()
            .clickable(onClick = onClick),
    )
}

/**
 * Опции клавиатуры текстового поля: тип «Text», режим заглавного символа
 * предложения. При фокусе на пустом поле первый введённый знак — заглавный;
 * для заполненного поля клавиатура решает сама. Одинаковые настройки для
 * всех текстовых полей: название упражнения, комментарий, название группы.
 */
fun textKeyboardOptions(): KeyboardOptions =
    KeyboardOptions(
        keyboardType = KeyboardType.Text,
        capitalization = KeyboardCapitalization.Sentences,
    )

/**
 * Диалог комментария: поле, счётчик «N / 250», «Сохранить», «Удалить», «Отмена».
 * Состояние приходит параметром из наблюдаемого `collectAsState()` экрана, как в
 * диалоге правки подхода: поле должно показывать набранный текст.
 */
@Composable
fun CommentDialog(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    onCancel: () -> Unit,
    canDelete: Boolean,
) {
    val palette = LocalGymPalette.current
    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.panel2)
                .padding(16.dp),
        ) {
            Text(
                title,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = palette.text,
            )
            // Поле с прокруткой: 250 знаков — 8-10 строк, без прокрутки хвост
            // текста не виден и не доступен правке.
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = TextStyle(fontSize = 15.sp, color = palette.text),
                cursorBrush = SolidColor(palette.accent),
                keyboardOptions = textKeyboardOptions(),
                modifier = Modifier
                    .testTag(TAG_COMMENT_FIELD)
                    .fillMaxWidth()
                    .heightIn(min = 100.dp, max = 220.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.field)
                    .border(1.dp, palette.line, RoundedCornerShape(9.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
            )
            Text(
                "${commentLength(value)} / $COMMENT_LIMIT",
                fontSize = 12.sp,
                color = palette.muted,
                modifier = Modifier
                    .testTag(TAG_COMMENT_COUNTER)
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton("Сохранить", onClick = onSave, modifier = Modifier.testTag(TAG_COMMENT_SAVE))
            if (canDelete) {
                Spacer(Modifier.height(8.dp))
                DangerSmallButton("Удалить", onClick = onClear, modifier = Modifier.testTag(TAG_COMMENT_DELETE))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedSmallButton("Отмена", onClick = onCancel, modifier = Modifier.testTag(TAG_COMMENT_CANCEL))
        }
    }
}
