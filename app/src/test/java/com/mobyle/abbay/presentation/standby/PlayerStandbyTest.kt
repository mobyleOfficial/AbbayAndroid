package com.mobyle.abbay.presentation.standby

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerStandbyTest {
    private val standby = PlayerStandby()

    private fun TestScope.watch() = backgroundScope.launch { standby.enterWhenIdle(IDLE_MS) }.also { runCurrent() }

    private fun TestScope.pass(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    @Test
    fun entersOnlyAfterTheIdleTime() = runTest {
        watch()
        pass(IDLE_MS - 1)
        assertFalse(standby.isActive.value)
        pass(1)
        assertTrue(standby.isActive.value)
    }

    @Test
    fun aTouchRestartsTheCountdown() = runTest {
        watch()
        pass(IDLE_MS - 1)
        assertFalse(standby.press())
        standby.release()
        runCurrent()
        pass(IDLE_MS - 1)
        assertFalse(standby.isActive.value)
        pass(1)
        assertTrue(standby.isActive.value)
    }

    @Test
    fun aFingerHeldDownNeverEntersStandby() = runTest {
        watch()
        standby.press()
        runCurrent()
        pass(IDLE_MS * 3)
        assertFalse(standby.isActive.value)
        standby.release()
        runCurrent()
        pass(IDLE_MS)
        assertTrue(standby.isActive.value)
    }

    @Test
    fun theWakingTouchIsReportedOnceSoItCanBeSwallowed() = runTest {
        watch()
        pass(IDLE_MS)
        assertTrue(standby.press())
        assertFalse(standby.isActive.value)
        standby.release()
        assertFalse(standby.press())
    }

    @Test
    fun leavingStartsCountingAgain() = runTest {
        watch()
        pass(IDLE_MS)
        standby.leave()
        runCurrent()
        assertFalse(standby.isActive.value)
        pass(IDLE_MS)
        assertTrue(standby.isActive.value)
    }

    @Test
    fun standbyEndsWhenItIsNoLongerAllowed() = runTest {
        val job = watch()
        pass(IDLE_MS)
        assertTrue(standby.isActive.value)
        job.cancel()
        runCurrent()
        assertFalse(standby.isActive.value)
    }

    private companion object {
        const val IDLE_MS = 30_000L
    }
}
