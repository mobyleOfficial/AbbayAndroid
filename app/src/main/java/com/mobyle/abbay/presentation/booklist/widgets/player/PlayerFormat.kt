package com.mobyle.abbay.presentation.booklist.widgets.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mobyle.abbay.R
import com.model.Chapter
import com.settings.ProgressLabels
import java.text.NumberFormat
import java.util.concurrent.TimeUnit

fun formatSpeed(speed: Float): String {
    val format = NumberFormat.getNumberInstance().apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 2
    }
    return format.format(speed) + "×"
}

@Composable
fun chapterTitle(chapter: Chapter?): String = when {
    chapter == null -> ""
    chapter.title.isNotBlank() -> chapter.title
    else -> stringResource(R.string.player_chapter_untitled, chapter.index + 1)
}

@Composable
fun timeLeftLabel(remainingBookMs: Long, speed: Float): String =
    stringResource(R.string.player_time_left, durationLabel(wallClockMs(remainingBookMs, speed)))

/** The whole-book line: time left, or time listened over the total, as the progress labels setting asks. */
@Composable
fun bookTimeLabel(bookPositionMs: Long, durationMs: Long, speed: Float, labels: ProgressLabels): String = when (labels) {
    ProgressLabels.ELAPSED_AND_REMAINING -> timeLeftLabel(durationMs - bookPositionMs, speed)
    ProgressLabels.ELAPSED_AND_TOTAL -> stringResource(
        R.string.player_time_of_total,
        durationLabel(wallClockMs(bookPositionMs, speed)),
        durationLabel(wallClockMs(durationMs, speed)),
    )
}

/** Book time as it passes at [speed]: an hour of audio at 2× takes half an hour. */
fun wallClockMs(bookMs: Long, speed: Float): Long =
    (bookMs / speed.coerceAtLeast(MINIMUM_SPEED)).toLong().coerceAtLeast(0L)

@Composable
private fun durationLabel(wallClockMs: Long): String {
    val hours = TimeUnit.MILLISECONDS.toHours(wallClockMs).toInt()
    val minutes = (TimeUnit.MILLISECONDS.toMinutes(wallClockMs) % MINUTES_PER_HOUR).toInt()
    return if (hours > 0) {
        stringResource(R.string.player_hours_minutes, hours, minutes)
    } else {
        stringResource(R.string.player_minutes, minutes)
    }
}

private const val MINIMUM_SPEED = 0.5f
private const val MINUTES_PER_HOUR = 60
