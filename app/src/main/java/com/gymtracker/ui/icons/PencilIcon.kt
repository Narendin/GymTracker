package com.gymtracker.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Контурный карандаш из мокапа (карточка упражнения, список шаблонов):
// пользовательский SVG, пересчитанный в viewport 24 (масштаб 24/192):
// корпус с пишущим концом и поперечная линия грифеля, обводка со
// скруглёнными концами и углами.
private const val PENCIL_BODY =
    "M3.28 16.45 L2.75 21.25 L7.55 20.72 L21.25 7.01 L21.25 5.39 L18.61 2.75 L16.99 2.75 Z"
private const val PENCIL_LINE = "M15.55 4.33 L19.51 8.29"
private const val PENCIL_TIP_LINE = "M14.72 9.24 L8.11 15.85"

fun pencilIcon(): ImageVector =
    ImageVector.Builder(
        name = "Pencil",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = PathParser().pathStringToNodes(PENCIL_BODY),
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            pathData = PathParser().pathStringToNodes(PENCIL_LINE),
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
        )
        addPath(
            pathData = PathParser().pathStringToNodes(PENCIL_TIP_LINE),
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
        )
    }.build()