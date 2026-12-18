package com.mobyle.abbay.presentation.booklist

import android.app.Application
import com.mobyle.abbay.fakes.FakeSettingsRepository
import com.mobyle.abbay.fakes.ViewModelFactory
import com.settings.AppSettings
import com.settings.ScreenLockMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BooksListViewModelScreenLockTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the first lock asks how it should work instead of locking`() {
        val viewModel = ViewModelFactory().booksListViewModel()

        viewModel.toggleScreenLock(true)

        assertTrue(viewModel.showScreenLockChoice.value)
        assertFalse(viewModel.isScreenLocked.value)
    }

    @Test
    fun `choosing a mode locks the screen and remembers the choice`() {
        val factory = ViewModelFactory()
        val viewModel = factory.booksListViewModel()
        viewModel.toggleScreenLock(true)

        viewModel.chooseScreenLockMode(ScreenLockMode.ALL_BUT_PLAY_PAUSE)

        assertFalse(viewModel.showScreenLockChoice.value)
        assertTrue(viewModel.isScreenLocked.value)
        assertEquals(ScreenLockMode.ALL_BUT_PLAY_PAUSE, factory.settingsRepository.settings.value.screenLockMode)
    }

    @Test
    fun `once chosen, locking never asks again`() {
        val factory = ViewModelFactory(settingsRepository = FakeSettingsRepository(AppSettings(screenLockMode = ScreenLockMode.EVERYTHING)))
        val viewModel = factory.booksListViewModel()

        viewModel.toggleScreenLock(true)
        assertTrue(viewModel.isScreenLocked.value)
        assertFalse(viewModel.showScreenLockChoice.value)

        viewModel.toggleScreenLock(false)
        assertFalse(viewModel.isScreenLocked.value)
    }

    @Test
    fun `closing the question locks nothing and saves nothing, so the next lock asks again`() {
        val factory = ViewModelFactory()
        val viewModel = factory.booksListViewModel()
        viewModel.toggleScreenLock(true)

        viewModel.dismissScreenLockChoice()

        assertFalse(viewModel.isScreenLocked.value)
        assertNull(factory.settingsRepository.settings.value.screenLockMode)
        viewModel.toggleScreenLock(true)
        assertTrue(viewModel.showScreenLockChoice.value)
    }
}
