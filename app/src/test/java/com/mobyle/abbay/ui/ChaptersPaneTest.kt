package com.mobyle.abbay.ui

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.mobyle.abbay.presentation.booklist.widgets.player.ChaptersPane
import com.mobyle.abbay.presentation.booklist.widgets.player.PlayerPosition
import com.model.Chapter
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class ChaptersPaneTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val chapters = listOf(
        Chapter(index = 0, title = "Opening", startMs = 0L, endMs = 65 * MINUTE),
        Chapter(index = 1, title = "Middle", startMs = 65 * MINUTE, endMs = 85 * MINUTE),
        Chapter(index = 2, title = "Ending", startMs = 85 * MINUTE, endMs = 115 * MINUTE),
    )
    private val selected = mutableListOf<Int>()

    @Before
    fun setPane() {
        composeTestRule.setContent {
            ChaptersPane(
                chapters = chapters,
                position = PlayerPosition(bookPositionMs = 70 * MINUTE, chapter = chapters[1], chapterCount = chapters.size),
                bookTimeLeft = "",
                onSelect = { selected += it.index },
                onClose = {},
                modifier = Modifier.size(width = 300.dp, height = 400.dp),
            )
        }
    }

    @Test
    fun finishedChapterShowsOnlyTheCheckByDefault() {
        composeTestRule.onNodeWithContentDescription("Finished").assertIsDisplayed()
        composeTestRule.onNodeWithText(FINISHED_LENGTH).assertDoesNotExist()
        composeTestRule.onNodeWithText("30 min", substring = true).assertIsDisplayed()
    }

    @Test
    fun tappingTheCheckTogglesTheLengthWithoutPlaying() {
        composeTestRule.onNodeWithContentDescription("Finished").performClick()
        composeTestRule.onNodeWithText(FINISHED_LENGTH).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Finished").performClick()
        composeTestRule.onNodeWithText(FINISHED_LENGTH).assertDoesNotExist()
        assertEquals(emptyList<Int>(), selected)
    }

    @Test
    fun tappingBesideTheCheckStillTogglesTheLength() {
        composeTestRule.onNodeWithContentDescription("Finished").performTouchInput { click(Offset(-8.dp.toPx(), centerY)) }
        composeTestRule.onNodeWithText(FINISHED_LENGTH).assertIsDisplayed()
        assertEquals(emptyList<Int>(), selected)
    }

    @Test
    fun tappingTheTitleStillPlaysTheChapter() {
        composeTestRule.onNodeWithText("Opening", substring = true).performTouchInput { click(centerLeft + Offset(60.dp.toPx(), 0f)) }
        composeTestRule.waitForIdle()
        assertEquals(listOf(0), selected)
    }

    private companion object {
        const val MINUTE = 60_000L
        const val FINISHED_LENGTH = "1 h 05 min"
    }
}
