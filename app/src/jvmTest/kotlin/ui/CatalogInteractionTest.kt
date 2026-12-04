package ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import di.ApplicationContainer
import domain.Book
import domain.LibraryBranch
import domain.Librarian
import domain.Reader
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import persistence.buildDatabase
import persistence.databaseBuilder
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CatalogInteractionTest {
    @get:Rule val compose = createComposeRule()
    private val parent = File(System.getenv("TMPDIR") ?: "build/tmp").apply { mkdirs() }
    private val directory = Files.createTempDirectory(parent.toPath(), "library-ui-").toFile()
    private val container = ApplicationContainer(buildDatabase(databaseBuilder(File(directory, "library.db"))))

    @After fun close() { container.close(); directory.deleteRecursively() }

    @Test fun `primary action gets the specified darker hover state`() {
        compose.setContent { App(container) }
        val button = compose.onNodeWithText("Добавить читателя")
        button.performMouseInput { enter(center) }
        compose.waitForIdle()
        val pixels = button.captureToImage().toPixelMap()
        assertEquals(0xFF101018.toInt(), pixels[10, pixels.height / 2].toArgb())
    }

    @Test fun `search has an accessible name and clears its query`() {
        compose.setContent { App(container) }
        compose.onNodeWithContentDescription("Поиск по имени").performTextInput("несуществующий читатель")
        compose.onNodeWithText("Ничего не найдено").assertIsDisplayed()
        snapshot("search-no-results")
        compose.onNodeWithContentDescription("Очистить поиск").performClick()
        compose.onNodeWithText("Читателей пока нет").assertIsDisplayed()
    }

    @Test fun `print list is disabled for empty catalogues`() {
        compose.setContent { App(container) }
        compose.onNodeWithText("Печать списка").assertIsNotEnabled()
        tab("Издания")
        compose.onNodeWithText("Печать списка").assertIsNotEnabled()
        tab("Выдачи")
        compose.onNodeWithText("Печать списка").assertIsNotEnabled()
    }

    @Test fun `printing sends only filtered books and a single selected loan`() = runBlocking {
        container.service.seedDemo()
        val sent = mutableListOf<CataloguePrint>()
        compose.setContent { CompositionLocalProvider(LocalCataloguePrint provides { sent += it }) { App(container) } }
        tab("Издания")
        field("Поиск по названию или автору", "Библиотечное дело")
        compose.waitUntil(5000) { compose.onAllNodesWithText("Библиотечное дело").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Печать списка").performClick()
        compose.runOnIdle {
            assertEquals("Каталог изданий", sent.single().title)
            assertEquals(1, sent.single().entries.size)
            assertTrue(sent.single().entries.single().startsWith("Библиотечное дело"))
        }
        compose.onNodeWithText("Печать карточки").performClick()
        compose.runOnIdle { assertEquals("Карточка издания", sent.last().title) }
        tab("Выдачи")
        compose.onNodeWithText("Печать выдачи").performClick()
        compose.runOnIdle {
            assertEquals("Карточка выдачи", sent.last().title)
            assertTrue(sent.last().entries.single().contains("Вернуть до:"))
            assertTrue(sent.last().entries.single().contains("Возвращено:"))
        }
        snapshot("loan-print-actions")
        Unit
    }

    @Test fun `reader catalogue opens editor only after add action`() {
        compose.setContent { App(container) }
        compose.onNodeWithText("Новый читатель").assertDoesNotExist()
        compose.onNodeWithText("Добавить читателя").performClick()
        compose.onNodeWithText("Новый читатель").assertIsDisplayed()
        snapshot("reader-form-empty", compose.onNode(isDialog()))
        field("Полное имя", "Ирина Иванова")
        field("Год рождения", "1997")
        field("Адрес", "Санкт-Петербург")
        field("Организация", "ГУАП")
        snapshot("reader-form-filled", compose.onNode(isDialog()))
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Новый читатель").assertDoesNotExist()
    }

    @Test fun `cancelling reader editor discards its error before reopening`() {
        compose.setContent { App(container) }
        val error = "Введите имя, корректный год рождения, адрес и организацию"
        compose.onNodeWithText("Добавить читателя").performClick()
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText(error).assertIsDisplayed()
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Добавить читателя").performClick()
        compose.onNodeWithText("Новый читатель").assertIsDisplayed()
        compose.onNodeWithText(error).assertDoesNotExist()
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText(error).assertIsDisplayed()
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText(error).assertDoesNotExist()
    }

    @Test fun `cancelling publication editor discards its error before reopening`() = runBlocking {
        container.repositories.branches.save(LibraryBranch("qa-branch", "Учебный филиал", "Санкт-Петербург"))
        compose.setContent { App(container) }
        tab("Издания")
        val error = "Введите название, авторов, издателя, год, число экземпляров и филиал"
        compose.onNodeWithText("Добавить издание").performClick()
        compose.onNodeWithText("Выберите: филиал").performScrollTo().performClick()
        compose.onNodeWithText("Учебный филиал").performClick()
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText(error).assertExists()
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Добавить издание").performClick()
        compose.onNodeWithText("Новое издание").assertIsDisplayed()
        compose.onNodeWithText(error).assertDoesNotExist()
    }

    @Test fun `cancelling loan editor discards its error before reopening`() = runBlocking {
        container.repositories.branches.save(LibraryBranch("qa-branch", "Учебный филиал", "Санкт-Петербург"))
        container.repositories.readers.save(Reader("qa-reader", "Ирина Иванова", 1997, "Санкт-Петербург", "ГУАП"))
        container.repositories.publications.save(Book("qa-book", "Учебная книга", "Иван Иванов", "ГУАП", 2026, 1, 1, "qa-branch", null))
        compose.setContent { App(container) }
        tab("Выдачи")
        val error = "Зарегистрируйте библиотекаря перед выдачей"
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Оформить выдачу") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Оформить выдачу").performClick()
        compose.onNodeWithText("Выберите: читатель").performClick()
        compose.onNodeWithText("Ирина Иванова").performClick()
        compose.onNodeWithText("Выберите: издание").performClick()
        compose.onNodeWithText("Учебная книга").performClick()
        compose.onNodeWithText("Выдать").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(error).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(hasText("Отмена") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Оформить выдачу").performClick()
        compose.onNodeWithText("Новая выдача").assertIsDisplayed()
        compose.onNodeWithText(error).assertDoesNotExist()
    }

    @Test fun `loan editor finds a reader by organization and a book by undashed ISBN`() = runBlocking {
        container.repositories.branches.save(LibraryBranch("find-branch", "Учебный филиал", "Петербург"))
        container.repositories.readers.save(Reader("find-reader", "Ирина Иванова", 1997, "Петербург", "ГУАП"))
        container.repositories.readers.save(Reader("other-reader", "Пётр Петров", 1992, "Петербург", "Другая организация"))
        container.repositories.publications.save(Book("find-book", "Учебная книга", "Автор", "Издательство", 2026, 2, 2, "find-branch", "978-5-00000-001-1"))
        container.repositories.publications.save(Book("other-book", "Другая книга", "Другой автор", "Издательство", 2026, 1, 1, "find-branch", null))
        compose.setContent { App(container) }
        tab("Выдачи")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Оформить выдачу") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Оформить выдачу").performClick()
        compose.onNodeWithContentDescription("Поиск читателя").performTextInput("гуап")
        compose.onNodeWithText("Выберите: читатель").performClick()
        compose.onNodeWithText("Пётр Петров").assertDoesNotExist()
        compose.onNodeWithText("Ирина Иванова").performClick()
        compose.onNodeWithContentDescription("Поиск издания").performTextInput("9785000000011")
        compose.onNodeWithText("Выберите: издание").performClick()
        compose.onNodeWithText("Другая книга").assertDoesNotExist()
        compose.onNodeWithText("Учебная книга").performClick()
        compose.onNodeWithText("Выдать").assertIsEnabled()
        compose.onNodeWithContentDescription("Поиск издания").performTextReplacement("нет такого издания")
        compose.onNodeWithText("Учебная книга").assertIsDisplayed()
        compose.onNodeWithText("Выдать").assertIsEnabled()
        Unit
    }

    @Test fun `wide reader editor places name and year on one row`() {
        compose.setContent { App(container) }
        compose.onNodeWithText("Добавить читателя").performClick()
        val name = compose.onNodeWithContentDescription("Полное имя").getUnclippedBoundsInRoot()
        val year = compose.onNodeWithContentDescription("Год рождения").getUnclippedBoundsInRoot()
        assertEquals(name.top, year.top)
    }

    @Test fun `reader added after the empty catalogue settles appears without another UI action`() = runBlocking {
        compose.setContent { App(container) }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Читателей пока нет").fetchSemanticsNodes().isNotEmpty() }
        container.repositories.readers.save(Reader("external-reader", "Читатель после загрузки", 1997, "Учебный адрес", "Учебная организация"))
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Читатель после загрузки").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Читателей пока нет").assertDoesNotExist()
    }

    @Test fun `invalid reader keeps the form and entered name then saves once after correction`() {
        compose.setContent { App(container) }
        compose.onNodeWithText("Добавить читателя").performClick()
        field("Полное имя", "Ирина Иванова")
        field("Год рождения", "не-год")
        field("Адрес", "Санкт-Петербург")
        field("Организация", "ГУАП")
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Введите имя, корректный год рождения, адрес и организацию").assertIsDisplayed()
        compose.onNodeWithContentDescription("Полное имя").assertTextContains("Ирина Иванова")
        assertTrue(runBlocking { container.repositories.readers.readersOnce().isEmpty() })
        snapshot("reader-error", compose.onNode(isDialog()))
        compose.onNodeWithContentDescription("Год рождения").performTextReplacement("1997")
        compose.onNodeWithText("Сохранить").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Новый читатель").fetchSemanticsNodes().isEmpty() }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Ирина Иванова").fetchSemanticsNodes().isNotEmpty() }
        val saved = runBlocking { container.repositories.readers.readersOnce() }.single()
        assertEquals("Ирина Иванова", saved.fullName)
        assertEquals(1997, saved.birthYear)
        snapshot("readers")
        compose.onNodeWithContentDescription("Удалить читателя Ирина Иванова").performClick()
        compose.onNodeWithText("Удалить читателя?").assertIsDisplayed()
        snapshot("confirm-reader", compose.onNode(isDialog()))
        compose.onNodeWithText("Отмена").performClick()
        assertEquals(1, runBlocking { container.repositories.readers.readersOnce() }.size)
        compose.onNodeWithContentDescription("Удалить читателя Ирина Иванова").performClick()
        compose.onNode(hasText("Удалить") and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Ирина Иванова").fetchSemanticsNodes().isEmpty() }
        assertTrue(runBlocking { container.repositories.readers.readersOnce().isEmpty() })
    }

    @Test fun `clear confirmation cancel preserves rows and confirmed clear updates the database`() = runBlocking {
        container.repositories.readers.save(Reader("qa-clear", "Читатель для проверки очистки", 1997, "Санкт-Петербург", "ГУАП"))
        compose.setContent { App(container) }
        tab("Настройки")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Очистить данные"))
        compose.onNodeWithText("Очистить данные").performClick()
        compose.onNodeWithText("Очистить базу?").assertIsDisplayed()
        snapshot("confirm-clear", compose.onNode(isDialog()))
        compose.onNodeWithText("Отмена").performClick()
        assertEquals(1, container.repositories.readers.readersOnce().size)
        compose.onNodeWithText("Очистить данные").performClick()
        compose.onNodeWithText("Очистить").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Удалено записей: 1").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(container.repositories.readers.readersOnce().isEmpty())
        snapshot("cleared-database")
    }

    @Test fun `book form offers local cover selection`() = runBlocking {
        container.repositories.branches.save(LibraryBranch("qa-branch", "Учебный филиал", "Санкт-Петербург"))
        compose.setContent { App(container) }
        tab("Издания")
        compose.onNodeWithText("Добавить издание").performClick()
        compose.onNodeWithText("Выбрать обложку").performScrollTo().assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText("Периодика").performScrollTo().performClick()
        compose.onNodeWithText("Выбрать обложку").assertDoesNotExist()
    }

    @Test fun `selected local image shows in the catalogue after reopening the database`() = runBlocking {
        val image = File(directory, "cover.png")
        val pixels = BufferedImage(40, 60, BufferedImage.TYPE_INT_RGB)
        pixels.createGraphics().let { g ->
            try { g.color = java.awt.Color.RED; g.fillRect(0, 0, 40, 60) } finally { g.dispose() }
        }
        assertTrue(ImageIO.write(pixels, "png", image))
        container.repositories.branches.save(LibraryBranch("qa-branch", "Учебный филиал", "Санкт-Петербург"))
        val pick: suspend () -> domain.BookCover? = { importBookCover(image) }
        compose.setContent { CompositionLocalProvider(LocalBookCoverPicker provides pick) { App(container) } }
        tab("Издания")
        compose.onNodeWithText("Добавить издание").performClick()
        field("Название", "Своя обложка")
        field("Авторы", "Иван Иванов")
        field("Издательство", "ГУАП")
        field("Год издания", "2026")
        field("Экземпляры", "2")
        compose.onNodeWithText("Выберите: филиал").performScrollTo().performClick()
        compose.onNodeWithText("Учебный филиал").performClick()
        compose.onNodeWithText("Выбрать обложку").performScrollTo().performClick()
        val preview = compose.onNodeWithContentDescription("Предпросмотр обложки")
        preview.performScrollTo().assertIsDisplayed()
        val sample = preview.captureToImage().toPixelMap()
        val red = sample[sample.width / 2, sample.height / 2]
        assertTrue(red.red > 0.8f && red.green < 0.2f && red.blue < 0.2f)
        assertTrue(image.delete())
        compose.onNodeWithText("Сохранить").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Обложка: Своя обложка").fetchSemanticsNodes().isNotEmpty() }
        val stored = (container.repositories.publications.publicationsOnce().single() as Book).cover
        kotlin.test.assertNotNull(stored)
        tab("Читатели")
        container.close()
        val db = buildDatabase(databaseBuilder(File(directory, "library.db")))
        try {
            val reloaded = persistence.RoomRepositoryBundle(db).publications.publicationsOnce().single() as Book
            assertEquals(stored, reloaded.cover)
        } finally {
            db.close()
        }
    }

    @Test fun `catalogue can set and remove a cover on an existing book`() = runBlocking {
        val image = File(directory, "cover.png")
        assertTrue(ImageIO.write(BufferedImage(40, 60, BufferedImage.TYPE_INT_RGB), "png", image))
        container.repositories.branches.save(LibraryBranch("qa-branch", "Учебный филиал", "Санкт-Петербург"))
        val book = Book("existing", "Уже в каталоге", "Иван Иванов", "ГУАП", 2026, 3, 3, "qa-branch", null)
        container.repositories.publications.save(book)
        val pick: suspend () -> domain.BookCover? = { importBookCover(image) }
        compose.setContent { CompositionLocalProvider(LocalBookCoverPicker provides pick) { App(container) } }
        tab("Издания")
        compose.onNodeWithText("Обложка").assertDoesNotExist()
        val edit = compose.onNodeWithContentDescription("Редактировать: Уже в каталоге")
        edit.performClick()
        compose.onNodeWithContentDescription("Авторы").assertTextContains(book.authors)
        compose.onNodeWithContentDescription("Авторы").performTextReplacement("Новый автор")
        compose.onNodeWithText("Выбрать обложку").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Предпросмотр обложки").performScrollTo().assertIsDisplayed()
        snapshot("edit-book-cover", compose.onNode(isDialog()))
        compose.onNodeWithText("Сохранить").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Обложка: Уже в каталоге").fetchSemanticsNodes().isNotEmpty() }
        val changed = container.repositories.publications.findById(book.id) as Book
        kotlin.test.assertNotNull(changed.cover)
        assertEquals(book.copy(authors = "Новый автор"), changed.copy(cover = null))
        edit.performClick()
        compose.onNodeWithText("Убрать обложку").performScrollTo().performClick()
        compose.onNodeWithText("Сохранить").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Обложка недоступна: Уже в каталоге").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(book.copy(authors = "Новый автор"), container.repositories.publications.findById(book.id))
    }

    @Test fun `book and periodical forms persist actual records and a loan returns only once`() = runBlocking {
        container.repositories.branches.save(LibraryBranch("qa-branch", "Учебный филиал", "Санкт-Петербург"))
        container.repositories.librarians.save(Librarian("qa-librarian", "Библиотекарь для проверки", "Библиотекарь", "qa-branch"))
        container.repositories.readers.save(Reader("qa-reader", "Ирина Иванова", 1997, "Санкт-Петербург", "ГУАП"))
        compose.setContent { App(container) }
        tab("Издания")
        compose.onNodeWithText("Добавить издание").performClick()
        snapshot("book-form-empty", compose.onNode(isDialog()))
        field("Название", "Основы объектно-ориентированного программирования и проектирования библиотечных систем")
        field("Авторы", "Иван Иванов")
        field("Издательство", "ГУАП")
        field("Год издания", "2026")
        field("Экземпляры", "2")
        field("ISBN (необязательно)", "978-5-00000-000-0")
        compose.onNodeWithText("Выберите: филиал").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithText("Учебный филиал").performClick()
        snapshot("book-form", compose.onNode(isDialog()))
        compose.onNodeWithText("Сохранить").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Новое издание").fetchSemanticsNodes().isEmpty() }
        assertEquals(1, container.repositories.publications.publicationsOnce().size)
        compose.onNodeWithText("Добавить издание").performClick()
        compose.onNodeWithText("Периодика").performClick()
        snapshot("periodical-form-empty", compose.onNode(isDialog()))
        field("Название", "Учебная периодика")
        field("Редакторы", "Иван Иванов")
        field("Издательство", "ГУАП")
        field("Год издания", "2026")
        field("Экземпляры", "1")
        compose.onNodeWithContentDescription("Номер выпуска").performTextReplacement("3")
        compose.onNodeWithText("Выберите: филиал").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithText("Учебный филиал").performClick()
        snapshot("periodical-form-filled", compose.onNode(isDialog()))
        compose.onNodeWithText("Сохранить").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Новое издание").fetchSemanticsNodes().isEmpty() }
        assertEquals(2, container.repositories.publications.publicationsOnce().size)
        compose.onNodeWithText("Учебный филиал · Свободно 2 из 2").assertIsDisplayed()
        compose.onNodeWithText("ISBN 978-5-00000-000-0").assertIsDisplayed()
        compose.onNodeWithText("Периодика № 3 · ГУАП · 2026").assertIsDisplayed()
        snapshot("publications")
        // Search in a catalogue must not restrict the independent issuing selector.
        compose.onNodeWithContentDescription("Поиск по названию или автору").performTextInput("нет такого издания")
        tab("Выдачи")
        compose.onNodeWithText("Оформить выдачу").performClick()
        compose.onNodeWithText("Выдать").assertIsNotEnabled()
        snapshot("loan-form-empty", compose.onNode(isDialog()))
        field("Поиск читателя", "ГУАП")
        compose.onNodeWithText("Выберите: читатель").performClick()
        compose.onNodeWithText("Ирина Иванова").performClick()
        field("Поиск издания", "периодика")
        compose.onNodeWithText("Выберите: издание").performClick()
        compose.onNodeWithText("Учебная периодика").performClick()
        snapshot("loan-form", compose.onNode(isDialog()))
        compose.onNodeWithText("Выдать").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Новая выдача").fetchSemanticsNodes().isEmpty() }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("На руках").fetchSemanticsNodes().isNotEmpty() }
        snapshot("loans")
        compose.onNodeWithText("Вернуть").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Возвращено").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Вернуть").assertIsNotEnabled()
        snapshot("loans-returned")
        assertEquals(1, container.repositories.publications.publicationsOnce().first { it.title == "Учебная периодика" }.availableCopies)
    }

    @Test fun `narrow increased-font editor keeps all fields and stacks them vertically`() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.25f)) {
                Box(Modifier.size(800.dp, 680.dp)) { App(container) }
            }
        }
        for (label in listOf("Библиотека", "Настройки")) {
            compose.onNodeWithText(label).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { action ->
                val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                assertTrue(action(results))
                assertEquals(1, results.single().lineCount, "Navigation label must not break a word: $label")
            }
        }
        compose.onNodeWithText("Добавить читателя").assertIsDisplayed().performClick()
        val name = compose.onNodeWithContentDescription("Полное имя").getUnclippedBoundsInRoot()
        val year = compose.onNodeWithContentDescription("Год рождения").getUnclippedBoundsInRoot()
        assertTrue(year.top >= name.bottom)
        compose.onNodeWithContentDescription("Адрес").assertExists()
        compose.onNodeWithContentDescription("Организация").assertExists()
        compose.onNodeWithText("Отмена").assertIsDisplayed()
        snapshot("reader-form-narrow", compose.onNode(isDialog()))
        compose.onNodeWithText("Отмена").performClick()
        snapshot("readers-narrow")
    }

    @Test fun `selected navigation labels remain on one line in the default viewport`() {
        compose.setContent { App(container) }
        for (label in LibraryDesign.navigationLabels) {
            tab(label)
            compose.onNode(hasText(label) and hasClickAction()).performSemanticsAction(
                androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult,
            ) { action ->
                val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                assertTrue(action(results))
                assertEquals(1, results.single().lineCount, "Selected navigation label must not wrap: $label")
            }
        }
    }

    @Test fun `database read failure stays inside the catalogue as a readable error`() {
        runBlocking { container.repositories.readers.readersOnce() }
        container.repositories.database.close()
        compose.setContent { App(container) }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Не удалось загрузить читателей").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Не удалось загрузить читателей").assertIsDisplayed()
        compose.onNodeWithText("Добавить читателя").assertIsDisplayed()
    }

    @Test fun `all sections render without implicit editors or database writes`() {
        compose.setContent { App(container) }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Читателей пока нет").fetchSemanticsNodes().isNotEmpty() }
        snapshot("readers-empty")
        tab("Издания")
        compose.onNodeWithText("Добавить издание").assertIsDisplayed()
        compose.onNodeWithText("Новое издание").assertDoesNotExist()
        snapshot("publications-empty")
        tab("Выдачи")
        compose.onNodeWithText("Оформить выдачу").assertIsDisplayed()
        snapshot("loans-empty")
        tab("Настройки")
        compose.onNodeWithText("Добавить демоданные").assertIsDisplayed()
        listOf("Основные объекты", "Разделение обязанностей", "Данные на компьютере", "Архитектура").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        snapshot("settings")
        tab("Справочники")
        compose.onNodeWithContentDescription("Название записи").assertIsDisplayed()
        snapshot("directory-empty")
        assertTrue(runBlocking { container.repositories.readers.readersOnce().isEmpty() })
    }

    @Test fun `periodical edit honours outstanding copies and cancellation`() = runBlocking {
        container.repositories.branches.save(LibraryBranch("b", "Филиал", "СПб"))
        val mag = domain.Periodical("p", "Журнал", "Редактор", "ГУАП", 2025, 4, 2, "b", 1)
        container.repositories.publications.save(mag)
        compose.setContent { App(container) }; tab("Издания")
        val edit = compose.onNodeWithContentDescription("Редактировать: Журнал")
        edit.performClick()
        compose.onNodeWithContentDescription("Номер выпуска").performTextReplacement("9")
        compose.onNodeWithText("Отмена").performClick()
        assertEquals(mag, container.repositories.publications.findById("p"))
        edit.performClick()
        compose.onNodeWithText("Выбрать обложку").assertDoesNotExist()
        compose.onNodeWithContentDescription("Экземпляры").performTextReplacement("1")
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithText("Число экземпляров меньше числа выданных").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Экземпляры").performTextReplacement("5")
        compose.onNodeWithContentDescription("Номер выпуска").performTextReplacement("2")
        compose.onNodeWithText("Сохранить").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertEquals(mag.copy(issueNumber = 2, totalCopies = 5, availableCopies = 3), container.repositories.publications.findById("p"))
    }

    @Test fun `classification table filtering and dated loan work through visible controls`() = runBlocking {
        container.service.seedDemo()
        compose.setContent { App(container) }
        tab("Справочники")
        field("Название записи", "Фантастика")
        compose.onNodeWithText("Добавить запись").performClick()
        compose.onNodeWithText("Выберите: запись").performClick()
        compose.onNodeWithText("Фантастика").performClick()
        compose.onNodeWithText("Выберите: издание").performClick()
        compose.onNodeWithText("Библиотечное дело").performClick()
        compose.onNodeWithText("Привязать").performClick()
        compose.onNodeWithText("Отвязать").assertIsDisplayed()
        snapshot("catalogue-directory")
        tab("Издания")
        compose.onNodeWithText("Фильтры").performClick()
        compose.onNodeWithText("Выберите: жанр").performClick()
        compose.onNodeWithText("Фантастика").performClick()
        compose.onNodeWithText("Фильтры").performClick()
        compose.onNodeWithText("Таблица").performClick()
        compose.onNodeWithText("Библиотечное дело").assertIsDisplayed()
        snapshot("publications-table-filtered")
        compose.onNodeWithText("Объектно-ориентированное программирование").assertDoesNotExist()
        tab("Выдачи")
        compose.onNodeWithText("Таблица").performClick()
        compose.onNodeWithText("Дата выдачи").assertIsDisplayed()
        compose.onNodeWithText("Оформить выдачу").performClick()
        compose.onNodeWithText("Выберите: читатель").performClick(); compose.onNodeWithText("Алексей Петров").performClick()
        compose.onNodeWithText("Выберите: издание").performClick(); compose.onNode(hasText("Библиотечное дело") and hasClickAction()).performClick()
        val date = compose.onNodeWithContentDescription("Дата выдачи (дд.мм.гггг)"); date.performTextReplacement("31.02.2024")
        compose.onNodeWithText("Выдать").performClick(); compose.onNodeWithText("Введите дату в формате дд.мм.гггг").performScrollTo().assertIsDisplayed()
        date.performTextReplacement("01.02.2024"); compose.onNodeWithText("Вернуть до 08.02.2024").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Выдать").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("01.02.2024").fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(3000) { compose.onAllNodesWithText("Просрочено").fetchSemanticsNodes().size == 2 }
        snapshot("loans-table-dated")
        Unit
    }

    private fun field(label: String, value: String) = compose.onNodeWithContentDescription(label).performTextInput(value)
    private fun tab(label: String) = compose.onNode(hasText(label) and hasClickAction()).performClick()
    private fun snapshot(name: String, node: SemanticsNodeInteraction = compose.onRoot()) {
        val pixels = node.captureToImage().toPixelMap()
        val image = BufferedImage(pixels.width, pixels.height, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until pixels.height) for (x in 0 until pixels.width) image.setRGB(x, y, pixels[x, y].toArgb())
        val output = File("build/reports/ui-design/$name.png")
        output.parentFile.mkdirs()
        check(ImageIO.write(image, "png", output))
    }
}
