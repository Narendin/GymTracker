package com.gymtracker.ui

import android.graphics.Rect
import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Клавиатура открыта: видимая область окна меньше высоты окна — её часть
 * закрыта клавиатурой. Состояние экрана, нужно для рядов над клавиатурой.
 */
@Composable
fun rememberImeVisible(): Boolean {
    val visible = remember { mutableStateOf(false) }
    val root = LocalView.current.rootView
    DisposableEffect(root) {
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            val frame = Rect()
            root.getWindowVisibleDisplayFrame(frame)
            val threshold = (150 * root.resources.displayMetrics.density).toInt()
            visible.value = root.height - frame.bottom > threshold
        }
        root.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose { root.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
    }
    return visible.value
}