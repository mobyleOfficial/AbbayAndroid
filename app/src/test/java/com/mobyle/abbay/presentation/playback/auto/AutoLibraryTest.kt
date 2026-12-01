package com.mobyle.abbay.presentation.playback.auto

import android.app.Application
import androidx.media3.common.MediaItem
import androidx.test.core.app.ApplicationProvider
import com.mobyle.abbay.fakes.FakeLibraryRepository
import com.mobyle.abbay.fakes.FakeListeningRepository
import com.mobyle.abbay.fakes.FakeSettingsRepository
import com.mobyle.abbay.fakes.SampleBooks
import com.settings.AppSettings
import com.usecase.GetLastBook
import com.usecase.ObserveBookmarks
import com.usecase.ObserveBooks
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class AutoLibraryTest {
    private val fastBook = SampleBooks.multipleFilesBook.copy(speed = 1.75f)
    private val library = FakeLibraryRepository(listOf(SampleBooks.singleFileBook, fastBook))
    private val settings = FakeSettingsRepository(AppSettings(lastBookId = fastBook.id))
    private val autoLibrary = AutoLibrary(
        ApplicationProvider.getApplicationContext(),
        ObserveBooks(library),
        ObserveBookmarks(FakeListeningRepository()),
        GetLastBook(settings, library),
    )

    @Test
    fun `a book picked in the car comes with its saved speed`() = runTest {
        val resolved = autoLibrary.resolve(MediaItem.Builder().setMediaId("book/${fastBook.id}").build())!!

        assertEquals(fastBook.id, resolved.book.id)
        assertEquals(1.75f, resolved.book.speed)
        assertEquals(fastBook.currentBookPosition, resolved.items.startIndex)
        assertEquals(fastBook.progress, resolved.items.startPositionMs)
    }

    @Test
    fun `a play request without a book resumes the last one with its saved speed`() = runTest {
        val resolved = autoLibrary.resolve(MediaItem.Builder().setMediaId("").build())!!

        assertEquals(fastBook.id, resolved.book.id)
        assertEquals(1.75f, resolved.book.speed)
    }
}
