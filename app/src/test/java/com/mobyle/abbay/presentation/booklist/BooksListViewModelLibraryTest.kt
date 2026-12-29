package com.mobyle.abbay.presentation.booklist

import android.app.Application
import com.library.LibrarySortOrder
import com.library.LibraryTab
import com.mobyle.abbay.fakes.FakeLegacyMigrationRepository
import com.mobyle.abbay.fakes.FakeLibraryRepository
import com.mobyle.abbay.fakes.FakeSettingsRepository
import com.mobyle.abbay.fakes.SampleBooks
import com.mobyle.abbay.fakes.ViewModelFactory
import com.mobyle.abbay.presentation.booklist.BooksListViewModel.BooksListUiState
import com.model.BookState
import com.model.ChapterDownload
import com.model.ChapterDownloadStatus
import com.model.LibriVoxDownload
import com.model.MultipleBooks
import com.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BooksListViewModelLibraryTest {
    private val inProgressBook = SampleBooks.multipleFilesBook.copy(state = BookState.IN_PROGRESS, lastPlayedAt = 20L)
    private val newBook = SampleBooks.singleFileBook

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun factory(
        settings: AppSettings = AppSettings(),
        legacy: FakeLegacyMigrationRepository = FakeLegacyMigrationRepository(),
    ) = ViewModelFactory(
        libraryRepository = FakeLibraryRepository(listOf(newBook, inProgressBook)),
        settingsRepository = FakeSettingsRepository(settings),
        legacyRepository = legacy,
    )

    @Test
    fun `startup validates roots, runs a quick scan and imports legacy progress`() {
        val factory = factory()
        factory.booksListViewModel()

        assertEquals(listOf("validateRoots", "quickScan"), factory.libraryRepository.calls)
        assertEquals(1, factory.legacyRepository.importCalls)
    }

    @Test
    fun `default tab is In progress when a book is in progress`() {
        val viewModel = factory().booksListViewModel()

        assertEquals(LibraryTab.IN_PROGRESS, viewModel.libraryState.value.tab)
        assertEquals(listOf(inProgressBook.id), (viewModel.uiState.value as BooksListUiState.BookListSuccess).audiobookList.map { it.id })
    }

    @Test
    fun `hidden tabs are left out and never selected`() {
        val viewModel = factory(
            AppSettings(
                libraryTab = LibraryTab.IN_PROGRESS,
                libraryTabOrder = listOf(LibraryTab.ALL, LibraryTab.NEW, LibraryTab.FINISHED, LibraryTab.IN_PROGRESS),
                hiddenLibraryTabs = setOf(LibraryTab.IN_PROGRESS, LibraryTab.FINISHED),
            ),
        ).booksListViewModel()

        assertEquals(listOf(LibraryTab.ALL, LibraryTab.NEW), viewModel.libraryState.value.tabs)
        assertEquals(LibraryTab.ALL, viewModel.libraryState.value.tab)

        viewModel.selectTab(LibraryTab.FINISHED)
        assertEquals(LibraryTab.ALL, viewModel.libraryState.value.tab)
    }

    @Test
    fun `selecting a tab filters the list`() {
        val viewModel = factory().booksListViewModel()

        viewModel.selectTab(LibraryTab.ALL)

        assertEquals(2, (viewModel.uiState.value as BooksListUiState.BookListSuccess).audiobookList.size)
    }

    @Test
    fun `picking the current sort order flips the direction and a new order uses its default direction`() {
        val factory = factory()
        val viewModel = factory.booksListViewModel()

        viewModel.selectSortOrder(LibrarySortOrder.RECENTLY_PLAYED)
        assertTrue(factory.settingsRepository.settings.value.librarySortAscending)

        viewModel.selectSortOrder(LibrarySortOrder.TITLE)
        assertEquals(LibrarySortOrder.TITLE, factory.settingsRepository.settings.value.librarySortOrder)
        assertTrue(factory.settingsRepository.settings.value.librarySortAscending)
    }

    @Test
    fun `a renamed book is renamed in the player too, keeping its playback position`() {
        val factory = factory()
        val viewModel = factory.booksListViewModel()
        viewModel.selectBook(inProgressBook, 1)

        factory.libraryRepository.books.value = listOf(newBook, inProgressBook.copy(name = "Renamed"))

        val selected = viewModel.selectedBook.value as MultipleBooks
        assertEquals("Renamed", selected.name)
        assertEquals(1, selected.currentBookPosition)
    }

    @Test
    fun `an accessible legacy folder becomes a root without asking`() {
        val factory = factory(legacy = FakeLegacyMigrationRepository("content://legacy/tree", isStillAccessible = true))
        val viewModel = factory.booksListViewModel()

        assertTrue(factory.libraryRepository.calls.contains("addRoot(content://legacy/tree)"))
        assertTrue(factory.libraryRepository.calls.contains("requestFullScan"))
        assertTrue(factory.legacyRepository.migrated)
        assertFalse(viewModel.uiState.value is BooksListUiState.LegacyFolderMigration)
    }

    @Test
    fun `a legacy folder without permission shows the one-time migration screen`() {
        val factory = factory(legacy = FakeLegacyMigrationRepository("content://legacy/tree", isStillAccessible = false))
        val viewModel = factory.booksListViewModel()

        assertEquals(BooksListUiState.LegacyFolderMigration("content://legacy/tree"), viewModel.uiState.value)

        viewModel.completeLegacyMigration("content://picked/tree")

        assertTrue(factory.libraryRepository.calls.contains("addRoot(content://picked/tree)"))
        assertTrue(factory.legacyRepository.migrated)
        assertTrue(viewModel.uiState.value is BooksListUiState.BookListSuccess)
    }

    @Test
    fun `refresh explains itself the first time, then rescans`() {
        val factory = factory()
        val viewModel = factory.booksListViewModel()

        assertFalse(viewModel.onRefreshClicked())
        assertTrue(viewModel.showReloadGuide.value)
        assertFalse(factory.libraryRepository.calls.contains("requestFullScan"))

        viewModel.dismissReloadGuide()
        assertTrue(viewModel.onRefreshClicked())
        assertTrue(factory.libraryRepository.calls.contains("requestFullScan"))
    }

    @Test
    fun `the last played book is restored and its progress is saved with track and speed`() {
        val factory = factory(settings = AppSettings(lastBookId = inProgressBook.id))
        val viewModel = factory.booksListViewModel()

        assertEquals(inProgressBook.id, viewModel.selectedBook.value?.id)

        factory.playerController.mutableState.value =
            factory.playerController.mutableState.value.copy(bookId = inProgressBook.id, trackCount = 2)
        factory.playerController.trackIndex = 1
        factory.playerController.positionMs = 120_000L
        viewModel.persistProgress()

        assertTrue(factory.libraryRepository.calls.contains("saveListeningState(201, 1, 120000, 1.5)"))
    }

    @Test
    fun `removing a book hides it and marking a book changes its state`() {
        val factory = factory()
        val viewModel = factory.booksListViewModel()

        viewModel.removeBook(newBook)
        viewModel.markBook(inProgressBook, BookState.FINISHED)

        assertTrue(factory.libraryRepository.calls.contains("hideBook(101)"))
        assertTrue(factory.libraryRepository.calls.contains("setBookState(201, FINISHED)"))
    }

    @Test
    fun `removing a book with its files deletes it instead of hiding it`() {
        val factory = factory()
        val viewModel = factory.booksListViewModel()

        viewModel.removeBook(newBook, deleteFiles = true)

        assertTrue(factory.libraryRepository.calls.contains("deleteBook(101)"))
        assertFalse(factory.libraryRepository.calls.contains("hideBook(101)"))
    }

    @Test
    fun `only fully downloaded catalog books can be exported, to the folder the user picks`() {
        val factory = factory()
        val viewModel = factory.booksListViewModel()
        factory.libriVoxRepository.downloads.value = mapOf(
            "7" to LibriVoxDownload.of(listOf(ChapterDownload(ChapterDownloadStatus.DOWNLOADED, 1f)), listOf(1_000L)),
            "8" to LibriVoxDownload.of(listOf(ChapterDownload(ChapterDownloadStatus.DOWNLOADING, 0.5f)), listOf(1_000L)),
        )

        assertEquals(setOf("7"), viewModel.exportableBookIds.value)
        viewModel.exportBook("7", "content://tree/music")
        assertEquals(listOf("7" to "content://tree/music"), factory.libriVoxRepository.exported)
    }

    @Test
    fun `an empty library shows the empty state`() {
        val factory = ViewModelFactory()
        val viewModel = factory.booksListViewModel()

        assertEquals(BooksListUiState.NoBookSelected, viewModel.uiState.value)
    }

    @Test
    fun `a last book set later by the legacy import is restored`() {
        val factory = factory()
        val viewModel = factory.booksListViewModel()
        assertEquals(null, viewModel.selectedBook.value)

        factory.settingsRepository.settings.value = factory.settingsRepository.settings.value.copy(lastBookId = inProgressBook.id)

        assertEquals(inProgressBook.id, viewModel.selectedBook.value?.id)
    }
}
