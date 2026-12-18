package com.mobyle.abbay.presentation.booklist.widgets

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.mobyle.abbay.presentation.booklist.widgets.player.LockPlayThrough
import com.mobyle.abbay.presentation.booklist.widgets.player.PlayButton
import com.mobyle.abbay.presentation.booklist.widgets.player.ScreenLockedAlert
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LockOverlay(
    isScreenLocked: Boolean,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
    playThrough: LockPlayThrough? = null,
) {
    var showUnlockDialog by remember { mutableStateOf(false) }
    if (showUnlockDialog) ScreenLockedAlert { showUnlockDialog = false }
    var overlayBounds by remember { mutableStateOf(Rect.Zero) }

    Box(modifier = modifier.onGloballyPositioned { overlayBounds = it.boundsInRoot() }) {
        if (isScreenLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .combinedClickable(onClick = { showUnlockDialog = true }, onDoubleClick = onUnlock),
            )
            playThrough?.takeUnless { it.boundsInRoot.isEmpty || overlayBounds.isEmpty }?.let { PlayThroughButton(it, overlayBounds) }
        }
    }
}

/** Over the overlay, where the player's own play button is: a tap there plays or pauses instead of hitting the lock. */
@Composable
private fun PlayThroughButton(playThrough: LockPlayThrough, overlayBounds: Rect) {
    val bounds = playThrough.boundsInRoot
    val size = with(LocalDensity.current) { bounds.width.toDp() }
    Box(
        modifier = Modifier.offset {
            IntOffset((bounds.left - overlayBounds.left).roundToInt(), (bounds.top - overlayBounds.top).roundToInt())
        },
    ) {
        PlayButton(playThrough.playerIcon, size = size, filled = true, onClick = playThrough.onClick)
    }
}
