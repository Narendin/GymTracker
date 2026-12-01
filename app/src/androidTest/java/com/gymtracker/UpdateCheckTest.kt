package com.gymtracker

import android.content.Context
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymtracker.di.AppContainer
import com.gymtracker.settings.ThemeMode
import com.gymtracker.ui.GymApp
import com.gymtracker.ui.settings.TAG_UPDATE_PRIMARY_BUTTON
import com.gymtracker.ui.settings.TAG_UPDATE_ROW
import com.gymtracker.ui.settings.TAG_UPDATE_SECONDARY_BUTTON
import com.gymtracker.ui.theme.GymTrackerTheme
import com.gymtracker.update.ApkDownloader
import com.gymtracker.update.ApkInstaller
import com.gymtracker.update.Release
import com.gymtracker.update.UpdateChecker
import com.gymtracker.update.UpdateResult
import java.io.File
import org.junit.FixMethodOrder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Автотесты строки «Проверка обновлений» в настройках D1.
 *
 * Ответ релизной стороны подменяется: приложение в тесте не выходит в сеть,
 * а состояния «есть версия», «актуальна» и «сеть недоступна» задаются
 * фиксированным сценарием. Контейнер собирается на целевом контексте,
 * экран рисуется напрямую — проверка обновлений не зависит от данных журнала.
 *
 * Скачивание и передачу установщику в тесте подменяют фиксированные
 * downloader и installer: они записывают вызовы, не трогая сеть и не
 * открывая системный установщик. Сам экран установщика автотест не проверяет —
 * он вне приложения, проверяется вручную на телефоне.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class UpdateCheckTest {

    @get:Rule
    val compose = createComposeRule()

    /** Фиксированный ответ проверки: сеть в тесте недоступна. */
    private class FakeChecker(private val result: UpdateResult) : UpdateChecker {
        override suspend fun check(currentVersion: String): UpdateResult = result
    }

    /** Фиксированное скачивание: пишет файл в кэш, сеть не трогает. */
    private class FakeDownloader(dir: File) : ApkDownloader(dir) {
        private val dir = dir
        var downloads = 0
        override fun download(release: Release): File {
            downloads++
            dir.mkdirs()
            val target = File(dir, "update-${release.tag}.apk")
            target.writeBytes(ByteArray(1024))
            return target
        }
    }

    /** Фиксированный установщик: записывает вызовы, системные намерения не шлёт. */
    private class RecordingInstaller(
        context: Context,
        var granted: Boolean,
        var accepted: Boolean = true,
    ) : ApkInstaller(context) {
        val installs = mutableListOf<String>()
        var permissionScreenOpened = 0
        override fun canInstall(): Boolean = granted
        override fun install(file: File): Boolean {
            installs += file.name
            // accepted = false: система не приняла передачу, установщик не открылся.
            return accepted
        }

        override fun openPermissionSettings(): Boolean {
            permissionScreenOpened++
            // Пользователь включает разрешение в системных настройках.
            granted = true
            return true
        }
    }

    private val context: Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private val updatesDir = File(context.cacheDir, "updates")

    /** Релиз для сценариев скачивания: ссылка не используется, сеть фиксирована. */
    private val release = Release(
        tag = "v9.9.9",
        publishedAt = "2026-11-27T10:00:00Z",
        notes = "Тестовый релиз.",
        downloadUrl = "https://example.invalid/app.apk",
    )

    /** Запустить приложение с заданным ответом проверки обновлений. */
    private fun startWith(
        result: UpdateResult,
        downloader: ApkDownloader = ApkDownloader(updatesDir),
        installer: ApkInstaller = ApkInstaller(context),
        isDebug: Boolean = false,
    ) {
        val container = AppContainer(context, FakeChecker(result), downloader, installer, isDebug)
        compose.setContent {
            GymTrackerTheme(ThemeMode.SYSTEM) {
                GymApp(container)
            }
        }
    }

    /** Перейти на экран настроек. */
    private fun openSettings() {
        compose.onNodeWithContentDescription("Настройки").performClick()
        displayed("Настройки")
    }

    private fun displayed(text: String) {
        compose.waitUntil(30_000) { compose.onNodeWithText(text).isDisplayed() }
    }

    /** Текст как подстрока: сообщение диалога целиком длиннее ожидаемой строки. */
    private fun displayedIn(text: String) {
        compose.waitUntil(30_000) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Тап по кнопке диалога по тегу. */
    private fun tapTag(tag: String) {
        compose.waitUntil(30_000) { compose.onNodeWithTag(tag).isDisplayed() }
        compose.onNodeWithTag(tag).performClick()
    }

    /** Доскроллить элемент с тегом до видимости: содержимое диалога прокручивается. */
    private fun scrollToTag(tag: String) {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag).performScrollTo()
        compose.onNodeWithTag(tag).assertIsDisplayed()
    }

    /** Текущая версия установленного приложения. */
    private val appVersion: String =
        InstrumentationRegistry.getInstrumentation().targetContext.packageManager
            .getPackageInfo(
                InstrumentationRegistry.getInstrumentation().targetContext.packageName, 0,
            ).versionName!!

    /** s1. Строка активна и показывает текущую версию до проверки. */
    @Test
    fun s1_rowShowsCurrentVersionAndIsClickable() {
        startWith(UpdateResult.UpToDate)
        openSettings()

        compose.onNodeWithTag(TAG_UPDATE_ROW).assertIsDisplayed()
        compose.onNodeWithTag(TAG_UPDATE_ROW).assert(hasClickAction())
        // Текущая версия стоит в строке проверки и в строке «Версия».
        compose.onAllNodesWithText(appVersion).assertCountEquals(2)
    }

    /** s2. Сеть недоступна: диалог с повтором, строка показывает отказ. */
    @Test
    fun s2_networkUnavailableState() {
        startWith(UpdateResult.NetworkError)
        openSettings()

        compose.onNodeWithTag(TAG_UPDATE_ROW).performClick()
        displayed("Сеть недоступна")
        tapTag(TAG_UPDATE_SECONDARY_BUTTON)
        displayed("сеть недоступна")
    }

    /** s3. Версия актуальна: диалог подтверждает, строка показывает «актуальна». */
    @Test
    fun s3_upToDateState() {
        startWith(UpdateResult.UpToDate)
        openSettings()

        compose.onNodeWithTag(TAG_UPDATE_ROW).performClick()
        displayed("Версия актуальна")
        tapTag(TAG_UPDATE_SECONDARY_BUTTON)
        displayed("актуальна")
    }

    /**
     * s4. Есть версия новее: диалог показывает номер, дату и описание релиза;
     * отладочная сборка предупреждает, что релизная её не обновит.
     */
    @Test
    fun s4_newVersionShowsReleaseNotes() {
        startWith(
            UpdateResult.NewVersion(
                Release(
                    tag = "v1.0.3",
                    publishedAt = "2026-11-23T22:12:41Z",
                    notes = "Новые возможности проверки обновлений.",
                    downloadUrl = "https://example.invalid/app.apk",
                ),
            ),
        )
        openSettings()

        compose.onNodeWithTag(TAG_UPDATE_ROW).performClick()
        displayed("Есть версия v1.0.3")
        displayedIn("Новые возможности проверки обновлений.")
        displayed("Скачать и установить")
        // Отладочная сборка: установка невозможна, предупреждение обязано быть.
        displayedIn("ключи подписи разные")

        tapTag(TAG_UPDATE_SECONDARY_BUTTON)
        displayed("v1.0.3")
    }

    /** s5. Ответ не читается: диалог сообщает о нечитаемом ответе. */
    @Test
    fun s5_unreadableResponseState() {
        startWith(UpdateResult.UnreadableResponse)
        openSettings()

        compose.onNodeWithTag(TAG_UPDATE_ROW).performClick()
        displayed("Ответ не читается")
        tapTag(TAG_UPDATE_SECONDARY_BUTTON)
        displayed("нет ответа")
    }

    /**
     * s6. Скачивание и передача установщику: состояние «APK скачан»,
     * установка запущена один раз по скачанному файлу, строка «готов».
     */
    @Test
    fun s6_downloadThenInstallOnce() {
        val installer = RecordingInstaller(context, granted = true)
        val downloader = FakeDownloader(updatesDir)
        startWith(UpdateResult.NewVersion(release), downloader, installer, isDebug = false)
        openSettings()

        compose.onNodeWithTag(TAG_UPDATE_ROW).performClick()
        tapTag(TAG_UPDATE_PRIMARY_BUTTON)
        displayed("APK скачан")
        displayedIn("Открыт системный установщик")
        assertEquals(listOf("update-v9.9.9.apk"), installer.installs)
        assertEquals(1, downloader.downloads)

        tapTag(TAG_UPDATE_SECONDARY_BUTTON)
        displayed("готов")
    }

    /**
     * s7. Разрешения нет: диалог ведёт в системные настройки; после
     * включения разрешения установка повторяется по уже скачанному файлу,
     * повторного скачивания нет.
     */
    @Test
    fun s7_permissionThenRetryFromDownloadedFile() {
        val installer = RecordingInstaller(context, granted = false)
        val downloader = FakeDownloader(updatesDir)
        startWith(UpdateResult.NewVersion(release), downloader, installer, isDebug = false)
        openSettings()

        compose.onNodeWithTag(TAG_UPDATE_ROW).performClick()
        tapTag(TAG_UPDATE_PRIMARY_BUTTON)
        displayed("APK скачан")
        displayedIn("Нужно разрешение на установку")
        tapTag(TAG_UPDATE_PRIMARY_BUTTON)
        assertEquals(1, installer.permissionScreenOpened)

        // Повтор по скачанному файлу — вторичная кнопка диалога; разрешение
        // уже включено, установщик открывается.
        tapTag(TAG_UPDATE_SECONDARY_BUTTON)
        displayedIn("Открыт системный установщик")
        assertEquals(listOf("update-v9.9.9.apk"), installer.installs)
        assertEquals(1, downloader.downloads)
    }

    /**
     * s8. Длинное описание релиза: диалог ограничен по высоте и прокручивается,
     * кнопка «Скачать и установить» достижима и запускает скачивание.
     */
    @Test
    fun s8_longNotesDialogScrollsToDownload() {
        val longNotes = (1..40).joinToString("\n") { "Строка описания релиза номер $it." }
        val installer = RecordingInstaller(context, granted = true)
        val downloader = FakeDownloader(updatesDir)
        startWith(
            UpdateResult.NewVersion(release.copy(notes = longNotes)),
            downloader,
            installer,
            isDebug = false,
        )
        openSettings()

        compose.onNodeWithTag(TAG_UPDATE_ROW).performClick()
        displayed("Есть версия v9.9.9")
        scrollToTag(TAG_UPDATE_PRIMARY_BUTTON)
        tapTag(TAG_UPDATE_PRIMARY_BUTTON)
        displayed("APK скачан")
        assertEquals(listOf("update-v9.9.9.apk"), installer.installs)
        assertEquals(1, downloader.downloads)
    }

    /**
     * s9. Система не приняла передачу: диалог «Установка не удалась», строка
     * «не установилось», повтор по скачанному файлу без повторного скачивания.
     */
    @Test
    fun s9_installRejectedShowsFailureState() {
        val installer = RecordingInstaller(context, granted = true, accepted = false)
        val downloader = FakeDownloader(updatesDir)
        startWith(UpdateResult.NewVersion(release), downloader, installer, isDebug = false)
        openSettings()

        compose.onNodeWithTag(TAG_UPDATE_ROW).performClick()
        tapTag(TAG_UPDATE_PRIMARY_BUTTON)
        displayed("Установка не удалась")
        scrollToTag(TAG_UPDATE_PRIMARY_BUTTON)
        tapTag(TAG_UPDATE_PRIMARY_BUTTON)
        // Повтор передаёт тот же файл, скачивания второго нет. Передача
        // асинхронная: ждём второго вызова, а не читаем список сразу.
        compose.waitUntil(30_000) { installer.installs.size == 2 }
        assertEquals(listOf("update-v9.9.9.apk", "update-v9.9.9.apk"), installer.installs)
        assertEquals(1, downloader.downloads)

        tapTag(TAG_UPDATE_SECONDARY_BUTTON)
        displayed("не установилось")
    }

    /**
     * s10. Настоящий установщик виден приложению: проверка обработчика
     * намерения на реальном устройстве. Без объявленной видимости система
     * скрывает установщик, передача файла уходит в запасной путь сессии и
     * экран установщика не показывается.
     */
    @Test
    fun s10_systemInstallerIsVisibleToApp() {
        val file = File(updatesDir, "visible-check.apk").apply {
            updatesDir.mkdirs()
            writeBytes(ByteArray(1024))
        }
        val installer = ApkInstaller(context)
        assert(installer.canViewApk(file))
    }
}
