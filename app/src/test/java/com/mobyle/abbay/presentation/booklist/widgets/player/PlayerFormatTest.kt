package com.mobyle.abbay.presentation.booklist.widgets.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerFormatTest {

    @Test
    fun `book time at normal speed is unchanged`() {
        assertEquals(HOUR, wallClockMs(HOUR, speed = 1f))
    }

    @Test
    fun `book time at double speed takes half as long`() {
        assertEquals(HOUR / 2, wallClockMs(HOUR, speed = 2f))
    }

    @Test
    fun `speeds below the minimum count as the minimum`() {
        assertEquals(HOUR * 2, wallClockMs(HOUR, speed = 0.1f))
    }

    @Test
    fun `negative book time is zero`() {
        assertEquals(0L, wallClockMs(-HOUR, speed = 1f))
    }

    private companion object {
        const val HOUR = 3_600_000L
    }
}
