package com.mobyle.abbay.presentation.playback.media

import android.app.Application
import android.app.Service
import android.content.Intent
import android.os.IBinder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PendingForegroundStartTest {
    private val scope = TestScope()
    private val service = Robolectric.buildService(EmptyService::class.java).create().get()
    private var hasMedia = false
    private val pending = PendingForegroundStart(service, scope) { hasMedia }

    @Test
    fun `goes into the foreground right away`() {
        pending.begin()

        assertNotNull(shadowOf(service).lastForegroundNotification)
        assertFalse(shadowOf(service).isForegroundStopped)
        assertTrue(pending.isPending)
    }

    @Test
    fun `nothing to resume leaves the foreground and stops`() {
        pending.begin()

        pending.abandon()

        assertTrue(shadowOf(service).isForegroundStopped)
        assertTrue(shadowOf(service).isStoppedBySelf)
        assertFalse(pending.isPending)
    }

    @Test
    fun `leaves the foreground when nothing got loaded in time`() {
        pending.begin()

        scope.advanceTimeBy(TIMEOUT_MS + 1)
        scope.runCurrent()

        assertTrue(shadowOf(service).isForegroundStopped)
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun `stays in the foreground once a book is loaded`() {
        pending.begin()
        hasMedia = true

        scope.advanceTimeBy(TIMEOUT_MS + 1)
        scope.runCurrent()

        assertFalse(shadowOf(service).isForegroundStopped)
        assertFalse(shadowOf(service).isStoppedBySelf)
        assertFalse(pending.isPending)
    }

    @Test
    fun `abandoning without a pending start does nothing`() {
        pending.abandon()

        assertFalse(shadowOf(service).isStoppedBySelf)
    }

    class EmptyService : Service() {
        override fun onBind(intent: Intent?): IBinder? = null
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
