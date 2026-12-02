package com.gymtracker.ui.camera

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.gymtracker.camera.CameraPermissionGate
import com.gymtracker.camera.CameraPhase
import com.gymtracker.camera.CameraViewModel
import com.gymtracker.camera.SystemCameraPermissionGate
import com.gymtracker.ui.components.BackHeader
import com.gymtracker.ui.components.ConfirmDialog
import com.gymtracker.ui.components.ScreenTitle
import com.gymtracker.ui.theme.LocalGymPalette
import java.io.File

/** testTag для автотестов. */
const val TAG_CAMERA_BACK = "camera_back"
const val TAG_CAMERA_PREVIEW = "camera_preview"
const val TAG_CAMERA_SHUTTER = "camera_shutter"
const val TAG_CAMERA_SHOT = "camera_shot"
const val TAG_CAMERA_CONFIRM = "camera_confirm"
const val TAG_CAMERA_RETAKE = "camera_retake"
const val TAG_CAMERA_SETTINGS = "camera_settings"
const val TAG_CAMERA_CANCEL = "camera_cancel"

/**
 * Экран камеры внутри приложения: live-превью задней камеры, поверх превью белый
 * кружок съёмки (превью не обрезается снизу); после съёмки превью заменяется
 * снимком, над снимком галочка и крестик в кругах — галочка отдаёт файл
 * вызывающему экрану, крестик возвращает превью и снимок отбрасывается.
 * Разрешение снимка на экране не показывается.
 *
 * Экран открывается новой сессией: подтверждённый снимок прошлой сессии не
 * показывается, превью снимается заново.
 *
 * Съёмка идёт через движок [CameraViewModel] (абстракция камеры), прямых
 * вызовов CameraX здесь нет. Разрешение CAMERA запрашивается при первом
 * открытии; при отказе — диалог с переходом в настройки приложения, возврат
 * из настроек оставляет человека на этом экране.
 */
@Composable
fun CameraScreen(
    vm: CameraViewModel,
    onBack: () -> Unit,
    onConfirmed: (File) -> Unit,
    permissions: CameraPermissionGate = SystemCameraPermissionGate,
) {
    val state by vm.cameraState.collectAsState()
    val palette = LocalGymPalette.current
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var asked by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> vm.onPermissionResult(granted) }

    // Возврат из настроек: проверяем разрешение и открываем превью, экран тот же.
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        vm.onPermissionResult(permissions.isGranted(context))
    }

    LaunchedEffect(Unit) {
        vm.startSession()
        if (!asked) {
            asked = true
            if (permissions.isGranted(context)) {
                vm.onPermissionResult(true)
            } else {
                vm.requestPermission()
                permissions.request(context, permissionLauncher) { granted ->
                    vm.onPermissionResult(granted)
                }
            }
        }
    }

    // Камера отпускается при выходе из экрана.
    DisposableEffect(vm) {
        onDispose { vm.releaseCamera() }
    }

    Column(Modifier.fillMaxSize()) {
        BackHeader("← Форма", onClick = onBack, modifier = Modifier.testTag(TAG_CAMERA_BACK))
        ScreenTitle("Съёмка упражнения")

        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            when (state.phase) {
                CameraPhase.NO_PERMISSION -> Text(
                    "Нужен доступ к камере",
                    fontSize = 15.sp,
                    color = palette.muted,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                CameraPhase.REQUESTED -> Text(
                    "Ждём ответа на запрос доступа",
                    fontSize = 15.sp,
                    color = palette.muted,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                CameraPhase.PREVIEW -> AndroidView(
                    factory = { vm.preview(it, owner) },
                    modifier = Modifier.fillMaxSize().testTag(TAG_CAMERA_PREVIEW),
                )
                CameraPhase.SHOT, CameraPhase.CONFIRMED -> AsyncImage(
                    model = File(state.shotPath ?: ""),
                    contentDescription = "Снятый снимок",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().testTag(TAG_CAMERA_SHOT),
                )
            }

            // Кружок съёмки лежит поверх превью: превью не обрезается снизу.
            // Внутри — белое кольцо, прозрачный зазор и белый диск съёмки.
            if (state.phase == CameraPhase.PREVIEW) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                        .size(60.dp)
                        .testTag(TAG_CAMERA_SHUTTER)
                        .clickable { vm.capture() },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(60.dp).border(2.dp, Color.White, CircleShape))
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }
            }
            // На снимке — галочка и крестик в кругах у краёв экрана, текстовых кнопок нет.
            if (state.phase == CameraPhase.SHOT) {
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircleAction(
                        tag = TAG_CAMERA_RETAKE,
                        icon = Icons.Filled.Close,
                        description = "Переснять",
                        background = palette.panel2,
                        foreground = palette.text,
                        onClick = { vm.retake() },
                    )
                    CircleAction(
                        tag = TAG_CAMERA_CONFIRM,
                        icon = Icons.Filled.Check,
                        description = "Подтвердить снимок",
                        background = palette.accent,
                        foreground = palette.onAccent,
                        onClick = {
                            val file = vm.confirm()
                            if (file != null) onConfirmed(file)
                        },
                    )
                }
            }
        }
    }

    if (state.phase == CameraPhase.NO_PERMISSION && asked) {
        ConfirmDialog(
            title = "Нет доступа к камере",
            primaryText = "Открыть настройки",
            secondaryText = "Отмена",
            onPrimary = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                settingsLauncher.launch(intent)
            },
            onSecondary = onBack,
            primaryTag = TAG_CAMERA_SETTINGS,
            secondaryTag = TAG_CAMERA_CANCEL,
        )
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
