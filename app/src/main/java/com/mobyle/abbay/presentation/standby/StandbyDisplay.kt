package com.mobyle.abbay.presentation.standby

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.mobyle.abbay.R
import com.mobyle.abbay.presentation.booklist.BooksListViewModel
import com.mobyle.abbay.presentation.booklist.widgets.player.PlayerPosition
import com.mobyle.abbay.presentation.booklist.widgets.player.chapterTitle
import com.mobyle.abbay.presentation.booklist.widgets.player.progressFraction
import com.mobyle.abbay.presentation.booklist.widgets.player.timeLeftLabel
import com.mobyle.abbay.presentation.common.theme.CoverTint
import com.mobyle.abbay.presentation.common.theme.rememberCoverAverage
import com.mobyle.abbay.presentation.common.widgets.BookThumbnail
import com.mobyle.abbay.presentation.common.widgets.ProgressCapsule
import com.model.Book
import kotlinx.coroutines.delay

@Composable
internal fun StandbyDisplay(book: Book, viewModel: BooksListViewModel, isDimmed: Boolean, shiftsContent: Boolean) {
    val playerState by viewModel.playerState.collectAsState()
    val shift by rememberContentShift(shiftsContent)
    Box(modifier = Modifier.fillMaxSize().background(Color.Black).coverGlow(book.thumbnail)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .offset { shift }
                .padding(CONTENT_PADDING),
            contentAlignment = Alignment.Center,
        ) {
            if (maxWidth > maxHeight) {
                val coverSide = minOf(maxHeight * LANDSCAPE_COVER_HEIGHT, maxWidth * LANDSCAPE_COVER_WIDTH)
                Row(horizontalArrangement = Arrangement.spacedBy(CONTENT_SPACING), verticalAlignment = Alignment.CenterVertically) {
                    StandbyCover(book.thumbnail, coverSide, playerState.isPlaying)
                    StandbyInfo(book, TextAlign.Start, Modifier.weight(1f, fill = false).widthIn(max = INFO_MAX_WIDTH))
                }
            } else {
                val coverSide = minOf(maxWidth * PORTRAIT_COVER_WIDTH, maxHeight * PORTRAIT_COVER_HEIGHT)
                Column(verticalArrangement = Arrangement.spacedBy(CONTENT_SPACING), horizontalAlignment = Alignment.CenterHorizontally) {
                    StandbyCover(book.thumbnail, coverSide, playerState.isPlaying)
                    StandbyInfo(book, TextAlign.Center, Modifier.widthIn(max = INFO_MAX_WIDTH))
                }
            }
        }
        if (isDimmed) Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = DIM_ALPHA)))
    }
}

@Composable
private fun StandbyCover(thumbnail: String?, side: Dp, isPlaying: Boolean) {
    val pulse = rememberInfiniteTransition(label = "standbyPulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(PULSE_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "standbyPulse",
    )
    val strength = animateFloatAsState(if (isPlaying) 1f else 0f, tween(PULSE_MS), label = "standbyPulseStrength")
    BookThumbnail(
        thumbnail,
        modifier = Modifier.size(side).graphicsLayer {
            val scale = 1f + PULSE_SCALE * pulse.value * strength.value
            scaleX = scale
            scaleY = scale
        },
        shadow = true,
        requestSizePx = with(LocalDensity.current) { side.roundToPx() },
    )
}

@Composable
private fun StandbyInfo(book: Book, textAlign: TextAlign, modifier: Modifier) {
    val position = PlayerPosition.of(book)
    val fraction = progressFraction(position.bookPositionMs, book.duration)
    val secondaryColor = Color.White.copy(alpha = SECONDARY_ALPHA)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(TEXT_SPACING)) {
        Text(
            book.name,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            textAlign = textAlign,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        val chapter = chapterTitle(position.chapter).takeIf { position.chapterCount > 1 }
        listOfNotNull(book.author, chapter).filter(String::isNotBlank).forEach { line ->
            Text(
                line,
                style = MaterialTheme.typography.bodyLarge,
                color = secondaryColor,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        ProgressCapsule(
            fraction = fraction,
            modifier = Modifier.padding(top = PROGRESS_TOP_PADDING),
            height = PROGRESS_HEIGHT,
            fill = Color.White.copy(alpha = PROGRESS_ALPHA),
            track = Color.White.copy(alpha = TRACK_ALPHA),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val style = MaterialTheme.typography.bodyMedium
            Text(timeLeftLabel(book.duration - position.bookPositionMs, book.speed), style = style, color = secondaryColor)
            Text(stringResource(R.string.player_percent, (fraction * PERCENT).toInt()), style = style, color = secondaryColor)
        }
    }
}

@Composable
private fun Modifier.coverGlow(thumbnail: String?): Modifier {
    val average = rememberCoverAverage(thumbnail)
    val color by animateColorAsState(
        average?.let(CoverTint::darkenedForWhiteText) ?: DEFAULT_GLOW,
        tween(GLOW_COLOR_MS),
        label = "standbyGlowColor",
    )
    val drift = rememberInfiniteTransition(label = "standbyGlow").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(GLOW_DRIFT_MS, easing = LinearEasing), RepeatMode.Reverse),
        label = "standbyGlow",
    )
    return drawBehind {
        val radius = size.maxDimension * GLOW_RADIUS
        val top = Offset(size.width * drift.value, size.height * GLOW_INSET)
        val bottom = Offset(size.width * (1f - drift.value), size.height * (1f - GLOW_INSET))
        drawRect(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center = top, radius = radius))
        val faded = color.copy(alpha = GLOW_SECOND_ALPHA)
        drawRect(Brush.radialGradient(listOf(faded, color.copy(alpha = 0f)), center = bottom, radius = radius))
    }
}

@Composable
private fun rememberContentShift(isEnabled: Boolean): State<IntOffset> {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(isEnabled) {
        step = 0
        while (isEnabled) {
            delay(SHIFT_INTERVAL_MS)
            step = (step + 1) % SHIFTS.size
        }
    }
    val (x, y) = SHIFTS[step]
    val target = with(LocalDensity.current) { IntOffset(x.dp.roundToPx(), y.dp.roundToPx()) }
    return animateIntOffsetAsState(target, tween(SHIFT_MS, easing = FastOutSlowInEasing), label = "standbyShift")
}

private val SHIFTS = listOf(0 to 0, 14 to -18, -14 to 18, 14 to 18, -14 to -18, 0 to 22, 0 to -22)
private const val SHIFT_INTERVAL_MS = 60_000L
private const val SHIFT_MS = 4_000

private val CONTENT_PADDING = 32.dp
private val CONTENT_SPACING = 32.dp
private val TEXT_SPACING = 6.dp
private val INFO_MAX_WIDTH = 480.dp
private const val LANDSCAPE_COVER_HEIGHT = 0.85f
private const val LANDSCAPE_COVER_WIDTH = 0.42f
private const val PORTRAIT_COVER_WIDTH = 0.95f
private const val PORTRAIT_COVER_HEIGHT = 0.6f

private val PROGRESS_TOP_PADDING = 12.dp
private val PROGRESS_HEIGHT = 4.dp
private const val PROGRESS_ALPHA = 0.9f
private const val TRACK_ALPHA = 0.2f
private const val SECONDARY_ALPHA = 0.75f
private const val PERCENT = 100

private const val PULSE_MS = 4_000
private const val PULSE_SCALE = 0.025f
private const val DIM_ALPHA = 0.6f

private val DEFAULT_GLOW = Color(0xFF2A2F3A)
private const val GLOW_COLOR_MS = 1_200
private const val GLOW_DRIFT_MS = 24_000
private const val GLOW_RADIUS = 0.75f
private const val GLOW_INSET = 0.15f
private const val GLOW_SECOND_ALPHA = 0.6f
