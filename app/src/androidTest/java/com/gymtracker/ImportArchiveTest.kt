package com.gymtracker

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymtracker.di.AppContainer
import com.gymtracker.settings.ThemeMode
import com.gymtracker.ui.GymApp
import com.gymtracker.ui.settings.TAG_IMPORT_CANCEL_CONFIRM
import com.gymtracker.ui.settings.TAG_IMPORT_CLOSE
import com.gymtracker.ui.settings.TAG_IMPORT_CONFIRM
import com.gymtracker.ui.settings.TAG_IMPORT_ROW
import com.gymtracker.ui.theme.GymTrackerTheme
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Автотесты импорта архива из настроек D1.
 *
 * Выбор файла — системный экран вне приложения, поэтому читаемый файл
 * архива подменяется швом контейнера: импорт вызывается напрямую по
 * тестовому URI. Проверяются активность строки, полная замена базы по
 * подтверждению, отмена без изменений и отказ на повреждённом архиве.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class ImportArchiveTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private fun startWith(
        exportOutput: (Uri) -> OutputStream? = { null },
        importArchive: (Uri) -> File? = { null },
    ): AppContainer {
        val container = AppContainer(context, exportOutput = exportOutput, importArchive = importArchive)
        compose.setContent {
            GymTrackerTheme(ThemeMode.SYSTEM) {
                GymApp(container)
            }
        }
        return container
    }

    private fun openSettings() {
        compose.onNodeWithContentDescription("Настройки").performClick()
        compose.waitUntil(30_000) { compose.onNodeWithText("Настройки").isDisplayed() }
    }

    private fun displayed(text: String) {
        compose.waitUntil(30_000) { compose.onNodeWithText(text).isDisplayed() }
    }

    private fun tapTag(tag: String) {
        compose.waitUntil(30_000) { compose.onNodeWithTag(tag).isDisplayed() }
        compose.onNodeWithTag(tag).performClick()
    }

    /** s1. Строка «Импорт архива» активна: видна и кликабельна. */
    @Test
    fun s1_importRowIsActive() {
        startWith()
        openSettings()

        compose.onNodeWithTag(TAG_IMPORT_ROW).assertIsDisplayed()
        compose.onNodeWithTag(TAG_IMPORT_ROW).assert(hasClickAction())
    }

    /** s2. Импорт заменяет базу: после подтверждения данные архива на месте. */
    @Test
    fun s2_importReplacesBase() {
        val archiveFile = File(context.cacheDir, "import-source.zip")
        archiveFile.delete()
        val container = startWith(
            exportOutput = { FileOutputStream(archiveFile) },
            importArchive = { archiveFile },
        )
        openSettings()

        // Тренировка попадает в архив; затем удаляется, и до импорта
        // в базе нет данных архива.
        val sessionId = runBlocking { container.repository.startSession() }
        container.exportVm.export(Uri.parse("content://test"))
        displayed("архив сохранён")
        runBlocking { container.repository.deleteSession(sessionId) }
        assertEquals(0, runBlocking { container.repository.countAll().first() })

        container.importVm.select(Uri.parse("content://test"))
        displayed("Заменить данные?")
        tapTag(TAG_IMPORT_CONFIRM)

        displayed("данные восстановлены")
        assertEquals(1, runBlocking { container.repository.countAll().first() })
    }

    /** s3. Повреждённый архив: диалог ошибки с причиной; данные не изменены. */
    @Test
    fun s3_corruptedArchiveShowsError() {
        val bad = File(context.cacheDir, "import-bad.zip")
        bad.writeText("не архив")
        val container = startWith(importArchive = { bad })
        openSettings()

        val before = runBlocking { container.repository.countAll().first() }
        container.importVm.select(Uri.parse("content://test"))

        displayed("Импорт не удался")
        tapTag(TAG_IMPORT_CLOSE)
        displayed("не удалось")
        assertEquals(before, runBlocking { container.repository.countAll().first() })
    }

    /** s4. Отмена подтверждения: данные не изменены, диалог закрыт. */
    @Test
    fun s4_confirmCancelKeepsData() {
        val archiveFile = File(context.cacheDir, "import-cancel-source.zip")
        archiveFile.delete()
        val container = startWith(
            exportOutput = { FileOutputStream(archiveFile) },
            importArchive = { archiveFile },
        )
        openSettings()

        container.exportVm.export(Uri.parse("content://test"))
        displayed("архив сохранён")
        val before = runBlocking { container.repository.countAll().first() }

        container.importVm.select(Uri.parse("content://test"))
        displayed("Заменить данные?")
        tapTag(TAG_IMPORT_CANCEL_CONFIRM)

        compose.onNodeWithText("Заменить данные?").assertDoesNotExist()
        assertEquals(before, runBlocking { container.repository.countAll().first() })
    }
}