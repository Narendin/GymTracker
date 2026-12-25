package com.gymtracker

import androidx.compose.ui.test.assert
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.graphics.Rect
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import com.gymtracker.ui.exercise.TAG_CARD_PHOTO
import com.gymtracker.ui.exercise.TAG_PHOTO_VIEWER
import com.gymtracker.ui.history.TAG_ROW_DATE
import com.gymtracker.ui.muscles.TAG_AREA
import com.gymtracker.ui.muscles.TAG_MUSCLE
import com.gymtracker.ui.workout.TAG_PICK_ROW
import com.gymtracker.ui.workout.TAG_REST_TIMER
import com.gymtracker.ui.workout.TAG_SEARCH
import com.gymtracker.ui.workout.TAG_START
import com.gymtracker.ui.workout.TAG_START_PLAIN
import com.gymtracker.ui.workout.TAG_START_SHEET
import com.gymtracker.util.formatDateFull
import com.gymtracker.util.formatDateShort
import org.junit.Assert.fail
import org.junit.Rule

/**
 * Общая основа функциональных автотестов: один файл = функциональная область,
 * каждый файл самодостаточен.
 *
 * Данные приложения очищаются параметром прогона `clearPackageData=true`
 * перед стартом инстументации: первый метод прогона стартует с чистой базы,
 * и порядок методов задаёт накапливающееся состояние внутри файла. Поэтому
 * методы одного файла завязаны только на свои результаты, а файлы между
 * собой не связаны и запускаются по отдельности. Очищать данные внутри теста
 * (`pm clear`) нельзя — инстументация живёт в процессе приложения, и
 * очистка убивает прогон.
 *
 * Элементы находятся по тексту, `testTag` и `contentDescription`, координаты не
 * используются. Экраны прокручиваются (`performScrollTo`): элемент под сгибом
 * экрана не считается видимым. Лист (`ModalBottomSheet`) не прокручивается,
 * поэтому тап берут по элементу из его видимой части. Состояние ViewModel
 * асинхронно (Room на фоновом потоке) и живёт между методами, поэтому шаги
 * ждут появления элемента (30 секунд) и явно выставляют нужное состояние.
 */
abstract class FlowTestBase(
    // Правило по умолчанию — экран приложения; файл, который строит приложение
    // сам (подставляя швы контейнера), передаёт своё правило.
    private val initialComposeRule: ComposeContentTestRule = createAndroidComposeRule<MainActivity>(),
) {

    @get:Rule(order = 1)
    val cameraGrant = GrantPermissionRule.grant(android.Manifest.permission.CAMERA)

    @get:Rule(order = 2)
    val compose: ComposeContentTestRule = initialComposeRule

    protected val device: UiDevice =
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    /** Пакет приложения — из целевого контекста, id задаёт secrets.properties. */
    protected val appPackage: String =
        InstrumentationRegistry.getInstrumentation().targetContext.packageName

    /**
     * Пересоздать окно приложения: состояние ViewModel и стек навигации
     * переживают восстановление экрана. Требует экран приложения, созданный
     * правилом по умолчанию.
     */
    @Suppress("UNCHECKED_CAST")
    protected fun recreateActivity() {
        val rule = initialComposeRule
            as? AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
        if (rule == null) fail("Экран приложения не создавался правилом по умолчанию")
        rule!!.activityRule.scenario.onActivity { activity -> activity.recreate() }
    }

    /**
     * Клавиатура сейчас открыта: видимая область окна меньше высоты окна — её
     * часть закрыта клавиатурой (та же проверка, что у rememberImeVisible в коде
     * приложения). Нужна сценариям поведения клавиатуры и фокуса.
     */
    @Suppress("UNCHECKED_CAST")
    protected fun imeOpen(): Boolean {
        var open = false
        val rule = initialComposeRule
            as? AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
        if (rule == null) fail("Экран приложения не создавался правилом по умолчанию")
        rule!!.activityRule.scenario.onActivity { activity ->
            val root = activity.window.decorView.rootView
            val frame = Rect()
            root.getWindowVisibleDisplayFrame(frame)
            open = root.height - frame.bottom > (150 * root.resources.displayMetrics.density).toInt()
        }
        return open
    }

    /** Старт сессии: тап по кнопке (testTag), затем ждём экран с секундомером отдыха. */
    protected fun startSession() {
        tapTag(TAG_START)
        compose.waitUntil(30_000) { compose.onNodeWithTag(TAG_REST_TIMER).isDisplayed() }
    }

    /** Секундомер отдыха показывает значение с таким префиксом («00:0x.x» — меньше десяти секунд). */
    protected fun timerHas(prefix: String): Boolean =
        compose.onAllNodesWithTag(TAG_REST_TIMER)
            .filter(hasText(prefix, substring = true))
            .fetchSemanticsNodes().isNotEmpty()

    /** Целые секунды на секундомере отдыха (формат «мм:сс.д»). */
    protected fun timerSeconds(): Int {
        val text = compose.onNodeWithTag(TAG_REST_TIMER)
            .fetchSemanticsNode().config[SemanticsProperties.Text].joinToString()
        return text.substring(0, 2).toInt() * 60 + text.substring(3, 5).toInt()
    }

    /** Есть ли элемент в дереве (не обязательно виден). */
    protected fun exists(text: String): Boolean =
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    /** Число элементов с тегом: ждём, пока состояние придёт из ViewModel. */
    protected fun countTag(tag: String, n: Int) {
        compose.waitUntil(30_000) {
            try {
                compose.onAllNodesWithTag(tag).assertCountEquals(n)
                true
            } catch (_: Throwable) {
                false
            }
        }
        compose.onAllNodesWithTag(tag).assertCountEquals(n)
    }

    /** Число текстовых узлов: ждём, пока состояние придёт из ViewModel. */
    protected fun countText(text: String, n: Int) {
        compose.waitUntil(30_000) {
            try {
                compose.onAllNodesWithText(text).assertCountEquals(n)
                true
            } catch (_: Throwable) {
                false
            }
        }
        compose.onAllNodesWithText(text).assertCountEquals(n)
    }

    /** Тап по элементу с тегом по порядку (ряд одинаковых элементов). */
    protected fun tapTagIndex(tag: String, index: Int) {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size > index
        }
        val node = compose.onAllNodesWithTag(tag).get(index)
        try {
            node.performScrollTo()
        } catch (_: Throwable) {
            // Прокрутка не нужна: элемент вне прокручиваемого контейнера.
        }
        node.performClick()
    }

    /** Старт сессии, когда шаблоны есть: лист A9 → пункт «Без шаблона», ждём секундомер. */
    protected fun startSessionPlain() {
        tapTag(TAG_START)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_START_SHEET).fetchSemanticsNodes().isNotEmpty()
        }
        tapTag(TAG_START_PLAIN)
        compose.waitUntil(30_000) { compose.onNodeWithTag(TAG_REST_TIMER).isDisplayed() }
    }

    /**
     * Тап по узлу с тегом в неразбитом дереве: кнопки внутри кликабельной
     * карточки в слитом дереве сливаются с самой карточкой.
     */
    protected fun tapTagUnmerged(tag: String, index: Int = 0) {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size > index
        }
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).get(index).performClick()
    }

    /** Кнопка внутри кликабельной карточки видна (неразбитое дерево, ждёт). */
    protected fun unmergedVisible(tag: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onNodeWithTag(tag, useUnmergedTree = true).isDisplayed()
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Кнопка внутри карточки скрыта (фокус снят, строка не в фокусе). */
    protected fun unmergedGone(tag: String) {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
        }
    }

    /** Строка длиной n знаков для проверки лимита комментария. */
    protected fun longText(n: Int): String = "0123456789".repeat(30).substring(0, n)

    /**
     * Строка с тегом показывает текст (ждёт: состояние приходит из Room). Дерево
     * берётся неразбитым: строка комментария в журнале лежит внутри кликабельной
     * карточки и в слитом дереве сливается с ней.
     */
    protected fun tagHas(tag: String, text: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onNodeWithTag(tag, useUnmergedTree = true).assert(hasText(text))
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Строка с тегом исчезла из дерева (блок свёрнут, комментария нет). */
    protected fun tagGone(tag: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onAllNodesWithTag(tag, useUnmergedTree = true).assertCountEquals(0)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /**
     * Строка с тегом содержит одно из времени «чч:мм» (подстрока). Дерево берётся
     * неразбитым: дата строки журнала лежит внутри кликабельной карточки. Время
     * действия лежит между минутами, снятыми до и после него, поэтому допускается
     * любое из снятых.
     */
    protected fun tagHasTime(tag: String, times: List<String>) {
        compose.waitUntil(30_000) {
            try {
                val node = compose.onNodeWithTag(tag, useUnmergedTree = true)
                times.any { t ->
                    try {
                        node.assert(hasText(t, substring = true))
                        true
                    } catch (_: Throwable) {
                        false
                    }
                }
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Дата строки журнала с индексом i содержит одно из времён начала. */
    protected fun rowHasTime(index: Int, times: List<String>) {
        compose.waitUntil(30_000) {
            try {
                val node = compose.onAllNodesWithTag(TAG_ROW_DATE, useUnmergedTree = true).get(index)
                times.any { t ->
                    try {
                        node.assert(hasText(t, substring = true))
                        true
                    } catch (_: Throwable) {
                        false
                    }
                }
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Значение счётчика: проверка внутри строки с тегом, а не по всей экрану. */
    protected fun counterValue(tag: String, value: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onNodeWithTag(tag).assert(hasText(value))
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Поле ввода содержит значение: ждём, пока значение придёт из ViewModel. */
    protected fun fieldHas(tag: String, value: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onNodeWithTag(tag).assertTextEquals(value)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Поле ввода исчезло (блок свёрнут). */
    protected fun fieldGone(tag: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onNodeWithTag(tag).assertDoesNotExist()
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Текст исчез из дерева (свернутый блок, закрытый диалог): ждёт, а не проверяет мгновенно. */
    protected fun textGone(text: String) {
        try {
            compose.waitUntil(30_000) { !exists(text) }
        } catch (e: Throwable) {
            fail("Текст «$text» не исчез; теги: ${tagsInTree()}")
        }
    }

    /** Текст отсутствует в дереве: мгновенная проверка, лист открывается синхронно с тапом. */
    protected fun absent(text: String) {
        compose.onAllNodes(hasText(text)).assertCountEquals(0)
    }

    /**
     * Текст на экране как часть подписи: `hasText` требует точного совпадения,
     * а тоннаж в деталях тренировки идёт в одной строке с числом упражнений
     * («1 упражнение · 480 кг»), поэтому здесь ищем подстроку.
     */
    protected fun displayedInLabel(text: String) {
        compose.waitUntil(30_000) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Элемент на экране: при необходимости прокручиваем список до него. */
    protected fun displayed(text: String) {
        compose.waitUntil(30_000) { exists(text) }
        val node = compose.onNodeWithText(text)
        try {
            node.performScrollTo()
        } catch (_: Throwable) {
            // Прокрутка не нужна: элемент вне прокручиваемого контейнера.
        }
        compose.waitUntil(30_000) { node.isDisplayed() }
        node.assertIsDisplayed()
    }

    /**
     * Открыть область аккордеона «Мышцы». Открытая область и выбранная мышца
     * живут всю сессию приложения (ViewModel), поэтому первый тап может
     * свернуть уже открытую область — тогда открываем повторно.
     */
    protected fun openArea(name: String) {
        tapText(name)
        val chips = { compose.onAllNodesWithTag(TAG_MUSCLE).fetchSemanticsNodes().isNotEmpty() }
        try {
            compose.waitUntil(5_000) { chips() }
        } catch (_: Throwable) {
            tapText(name)
            compose.waitUntil(30_000) { chips() }
        }
    }

    /**
     * Открыть область по заголовку-testTag: имена областей совпадают с
     * именами одноимённых мышц («Грудь»), текст двусмысленен.
     */
    protected fun openAreaHeader(index: Int) {
        tapTagIndex(TAG_AREA, index)
        val chips = { compose.onAllNodesWithTag(TAG_MUSCLE).fetchSemanticsNodes().isNotEmpty() }
        try {
            compose.waitUntil(5_000) { chips() }
        } catch (_: Throwable) {
            tapTagIndex(TAG_AREA, index)
            compose.waitUntil(30_000) { chips() }
        }
    }

    /** Тап по табу таб-панели: у иконки есть подпись-описание, узел с описанием кликабелен. */
    protected fun tapTab(label: String) {
        compose.waitUntil(30_000) { compose.onNodeWithContentDescription(label).isDisplayed() }
        compose.onNodeWithContentDescription(label).performClick()
    }

    /** Поиск по названию и тап по первой строке списка выбора (A4). */
    protected fun pickExercise(name: String) {
        // Запрос в ViewModel живёт между заходами в выбор: поле очищаем перед вводом.
        compose.onNodeWithTag(TAG_SEARCH).performTextClearance()
        compose.onNodeWithTag(TAG_SEARCH).performTextInput(name)
        compose.waitUntil(30_000) { compose.onAllNodesWithTag(TAG_PICK_ROW).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithTag(TAG_PICK_ROW).get(0).performClick()
        displayed(name)
    }

    /** Ввод в числовое поле: поле очищается, затем вводится значение. */
    protected fun typeInto(tag: String, text: String) {
        compose.onNodeWithTag(tag).performTextClearance()
        compose.onNodeWithTag(tag).performTextInput(text)
    }

    /** Ввод в числовое поле блока по порядку: у нескольких активных блоков
     *  поля свои, узлы с одинаковым тегом идут по порядку блоков. */
    protected fun typeInto(tag: String, text: String, index: Int) {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size > index
        }
        val node = compose.onAllNodesWithTag(tag).get(index)
        try {
            node.performScrollTo()
        } catch (_: Throwable) {
            // Прокрутка не нужна: элемент вне прокручиваемого контейнера.
        }
        node.performTextClearance()
        node.performTextInput(text)
    }

    protected fun tapText(text: String) {
        compose.waitUntil(30_000) { exists(text) }
        val node = compose.onNodeWithText(text)
        try {
            node.performScrollTo()
        } catch (_: Throwable) {
            // Прокрутка не нужна: элемент вне прокручиваемого контейнера.
        }
        compose.waitUntil(30_000) { node.isDisplayed() }
        node.performClick()
    }

    /** Теги всех узлов дерева: диагностика упавшего тапа. */
    /** Все тексты дерева: диагностика, когда нужной подписи не находится. */
    protected fun textsInTree(): String =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
            .fetchSemanticsNodes()
            .joinToString(" | ") { node -> node.config[SemanticsProperties.Text].joinToString("/") }

    protected fun tagsInTree(): String {
        val nodes = compose.onAllNodes(SemanticsMatcher("hasTestTag") {
            it.config.contains(SemanticsProperties.TestTag)
        })
        return nodes.fetchSemanticsNodes().joinToString(",") {
            it.config[SemanticsProperties.TestTag] as String
        }
    }

    /**
     * Тап в геометрический центр узла с тегом. Границы узла в dp, тап на
     * устройстве — в пикселях: координаты переводятся через плотность экрана.
     */
    protected fun tapTagCenter(tag: String) {
        val bounds = compose.onNodeWithTag(tag).getBoundsInRoot()
        val density = InstrumentationRegistry.getInstrumentation().targetContext
            .resources.displayMetrics.density
        device.click(
            ((bounds.left + bounds.right).value / 2f * density).toInt(),
            ((bounds.top + bounds.bottom).value / 2f * density).toInt(),
        )
    }

    protected fun tapTag(tag: String) {
        // Ждём появления в дереве: узел под сгибом экрана не «displayed»,
        // поэтому сначала доскроллить, затем клик.
        try {
            compose.waitUntil(30_000) {
                compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: Throwable) {
            fail("Нет узла с тегом $tag; дерево: ${tagsInTree()}")
        }
        val node = compose.onNodeWithTag(tag)
        try {
            node.performScrollTo()
        } catch (_: Throwable) {
            // Прокрутка не нужна: элемент вне прокручиваемого контейнера.
        }
        compose.waitUntil(30_000) { node.isDisplayed() }
        node.performClick()
    }

    /**
     * Снимок на экране: узел фото с описанием виден (ждём, пока Coil загрузит файл).
     */
    protected fun photoPresent() {
        try {
            compose.waitUntil(30_000) {
                try {
                    compose.onNodeWithContentDescription("Фото упражнения").assertIsDisplayed()
                    true
                } catch (_: Throwable) {
                    false
                }
            }
        } catch (e: Throwable) {
            fail("Фото не видно; теги: ${tagsInTree()}")
        }
    }

    /** Снимка нет: узел фото с описания отсутствует в дереве (заглушка без фото). */
    protected fun photoAbsent() {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithContentDescription("Фото упражнения").fetchSemanticsNodes().isEmpty()
        }
    }

    /** Снимок, добавленный pickFromGallery: запись в галерее, удаляется после импорта. */
    private var lastGalleryUri: Uri? = null

    /**
     * Выбор снимка из галереи после тапа по строке листа: добавляем свой файл
     * в MediaStore, ждём открытия системного выборщика, тапаем самый свежий
     * снимок (в сетке выборщика он сверху) и подтверждаем кнопкой Done.
     * Снимок ищется по описанию сетки выборщика (английская локаль эмулятора);
     * выборщик — внешний процесс, testTag здесь недоступен.
     */
    protected fun pickFromGallery(fileName: String, width: Int = 90, height: Int = 60) {
        addGalleryPhoto(fileName, valid = true, width = width, height = height)
        selectNewestGalleryItem()
    }

    /** Выбор файла без разметки снимка: приложение его не расшифровывает. */
    protected fun pickBrokenGalleryPhoto(fileName: String) {
        addGalleryPhoto(fileName, valid = false)
        selectNewestGalleryItem()
    }

    private fun addGalleryPhoto(fileName: String, valid: Boolean, width: Int = 90, height: Int = 60) {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures")
            put(MediaStore.Images.Media.DATE_ADDED, System.currentTimeMillis() / 1000)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) fail("Не удалось добавить снимок $fileName в галерею")
        ctx.contentResolver.openOutputStream(uri!!)!!.use { out ->
            if (valid) {
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    .compress(Bitmap.CompressFormat.PNG, 100, out)
            } else {
                out.write("не снимок".toByteArray())
            }
        }
        lastGalleryUri = uri
    }

    private fun selectNewestGalleryItem() {
        // Снимок в сетке выборщика подписан «Photo taken on …»; ждём открытия выборщика.
        val item = pollUntil(10_000) { device.findObjects(By.descContains("Photo taken")).firstOrNull() }
        if (item == null) fail("Снимок не появился в выборщике галереи")
        item!!.click()
        val done = pollUntil(10_000) { device.findObject(By.text("Done")) }
        if (done == null) fail("Кнопка подтверждения выбора не появилась")
        done!!.click()
    }

    /**
     * Удаление снимка из галереи после импорта приложением: вызывать после
     * photoPresent (файл скопирован в каталог приложения), иначе приложение
     * читает удалённый URI и падает. Прогоны не накапливают файлы в Pictures.
     */
    protected fun deletePickedPhoto() {
        val uri = lastGalleryUri ?: return
        InstrumentationRegistry.getInstrumentation().targetContext
            .contentResolver.delete(uri, null, null)
        lastGalleryUri = null
    }

    /** Опрос внешнего окна: раз в 200 мс до таймаута, значение или null. */
    protected fun <T> pollUntil(ms: Long, find: () -> T?): T? {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            val v = find()
            if (v != null) return v
            Thread.sleep(200)
        }
        return null
    }

    /**
     * Полноэкранный просмотр открыт: окно Dialog с тегом просмотра видно
     * Compose-правилу (Dialog доступен правилу как окно того же процесса).
     */
    protected fun viewerShown() {
        try {
            compose.waitUntil(10_000) {
                compose.onAllNodesWithTag(TAG_PHOTO_VIEWER).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: Throwable) {
            fail("Полноэкранный просмотр не открылся; теги: ${tagsInTree()}")
        }
    }

    /** Просмотр закрыт: узел с тегом просмотра пропал. */
    protected fun viewerGone() {
        try {
            compose.waitUntil(30_000) {
                compose.onAllNodesWithTag(TAG_PHOTO_VIEWER).fetchSemanticsNodes().isEmpty()
            }
        } catch (e: Throwable) {
            fail("Просмотр не закрылся; теги: ${tagsInTree()}")
        }
    }

    /** Свайп вверх по центру экрана — жест закрытия полноэкранного просмотра. */
    protected fun swipeUp() {
        val h = device.displayHeight
        val x = device.displayWidth / 2
        device.swipe(x, h * 3 / 4, x, h / 4, 10)
    }

    protected fun todayFull(): String = formatDateFull(System.currentTimeMillis())

    protected fun todayShort(): String = formatDateShort(System.currentTimeMillis())
}
