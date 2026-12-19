package com.mobyle.abbay.presentation.booklist.widgets.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mobyle.abbay.R
import com.mobyle.abbay.presentation.common.theme.AbbayColors
import com.mobyle.abbay.presentation.common.widgets.ProgressCapsule
import com.mobyle.abbay.presentation.utils.debounceClick
import com.model.Chapter
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChaptersSheet(
    chapters: List<Chapter>,
    position: PlayerPosition,
    bookTimeLeft: String,
    onSelect: (Chapter) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        ChaptersHeader(bookTimeLeft, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
        ChaptersList(chapters, position, onSelect)
    }
}

/** The chapters as a pane beside the player, in browsing's place: a chapter tap plays it and keeps the pane. */
@Composable
fun ChaptersPane(
    chapters: List<Chapter>,
    position: PlayerPosition,
    bookTimeLeft: String,
    onSelect: (Chapter) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.background(MaterialTheme.colorScheme.surface)) {
        ChaptersHeader(bookTimeLeft, modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.player_close_chapters), tint = AbbayColors.content)
            }
        }
        ChaptersList(chapters, position, onSelect, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ChaptersHeader(bookTimeLeft: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.player_chapters),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = AbbayColors.content,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        Text(bookTimeLeft, style = MaterialTheme.typography.bodySmall, color = AbbayColors.content.copy(alpha = SECONDARY_ALPHA))
        trailing()
    }
}

@Composable
private fun ChaptersList(chapters: List<Chapter>, position: PlayerPosition, onSelect: (Chapter) -> Unit, modifier: Modifier = Modifier) {
    val currentIndex = position.chapter?.index ?: 0
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { listState.scrollToItem((currentIndex - 1).coerceAtLeast(0)) }
    LazyColumn(state = listState, modifier = modifier.fillMaxWidth()) {
        itemsIndexed(chapters, key = { _, chapter -> chapter.index }) { index, chapter ->
            ChapterPanelRow(
                chapter = chapter,
                state = when {
                    index < currentIndex -> ChapterRowState.FINISHED
                    index == currentIndex -> ChapterRowState.CURRENT
                    else -> ChapterRowState.UPCOMING
                },
                currentProgress = position.chapterElapsedMs.toFloat() / position.chapterDurationMs,
                onClick = { onSelect(chapter) },
            )
            HorizontalDivider(
                thickness = 0.5.dp,
                color = AbbayColors.content.copy(alpha = DIVIDER_ALPHA),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

private enum class ChapterRowState { FINISHED, CURRENT, UPCOMING }

@Composable
private fun ChapterPanelRow(chapter: Chapter, state: ChapterRowState, currentProgress: Float, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.tertiary
    val content = AbbayColors.content
    val isCurrent = state == ChapterRowState.CURRENT
    val title = chapterTitle(chapter)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isCurrent) accent.copy(alpha = CURRENT_FILL_ALPHA) else Color.Transparent)
            .debounceClick { onClick() }
            .semantics(mergeDescendants = true) { selected = isCurrent }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChapterLeadingMark(chapter, isCurrent)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal),
                color = when (state) {
                    ChapterRowState.FINISHED -> content.copy(alpha = DIMMED_ALPHA)
                    ChapterRowState.CURRENT -> accent
                    ChapterRowState.UPCOMING -> content
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (isCurrent) ProgressCapsule(fraction = currentProgress, fill = accent)
        }
        ChapterTrailing(chapter, state, currentProgress)
    }
}

@Composable
private fun ChapterLeadingMark(chapter: Chapter, isCurrent: Boolean) {
    Box(modifier = Modifier.width(NUMBER_WIDTH)) {
        if (isCurrent) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.player_chapter_current),
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp),
            )
        } else {
            Text(
                "${chapter.index + 1}",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                color = AbbayColors.content.copy(alpha = SECONDARY_ALPHA),
            )
        }
    }
}

@Composable
private fun ChapterTrailing(chapter: Chapter, state: ChapterRowState, currentProgress: Float) {
    val length = chapter.endMs - chapter.startMs
    when (state) {
        ChapterRowState.FINISHED -> FinishedChapterTrailing(length)
        ChapterRowState.CURRENT -> Text(
            stringResource(R.string.player_time_left, chapterLengthText((length * (1f - currentProgress.coerceIn(0f, 1f))).toLong())),
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.tertiary,
            maxLines = 1,
        )
        ChapterRowState.UPCOMING -> ChapterLength(length)
    }
}

@Composable
private fun FinishedChapterTrailing(length: Long) {
    var showsLength by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier.clickable(
            onClickLabel = stringResource(if (showsLength) R.string.player_chapter_hide_length else R.string.player_chapter_show_length),
            role = Role.Button,
        ) { showsLength = !showsLength },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showsLength) ChapterLength(length)
        Icon(
            Icons.Outlined.CheckCircle,
            contentDescription = stringResource(R.string.player_chapter_finished),
            tint = AbbayColors.content.copy(alpha = DIMMED_ALPHA),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ChapterLength(length: Long) {
    Text(
        chapterLengthText(length),
        style = MaterialTheme.typography.bodySmall,
        color = AbbayColors.content.copy(alpha = SECONDARY_ALPHA),
        maxLines = 1,
    )
}

@Composable
private fun chapterLengthText(durationMs: Long): String {
    val totalMinutes = ceil(durationMs.coerceAtLeast(0L) / MILLIS_PER_MINUTE).toInt()
    val hours = totalMinutes / MINUTES_PER_HOUR
    return if (hours > 0) {
        stringResource(R.string.player_hours_minutes, hours, totalMinutes % MINUTES_PER_HOUR)
    } else {
        stringResource(R.string.player_minutes, totalMinutes)
    }
}

private val NUMBER_WIDTH = 28.dp

private const val SECONDARY_ALPHA = 0.7f
private const val DIMMED_ALPHA = 0.65f
private const val DIVIDER_ALPHA = 0.08f
private const val CURRENT_FILL_ALPHA = 0.12f
private const val MILLIS_PER_MINUTE = 60_000.0
private const val MINUTES_PER_HOUR = 60
