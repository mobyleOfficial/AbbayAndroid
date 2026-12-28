package com.mobyle.abbay.presentation.standby

import android.app.Activity
import android.os.Build
import android.view.View
import android.view.Window
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.mobyle.abbay.R
import com.mobyle.abbay.presentation.booklist.BooksListViewModel
import com.mobyle.abbay.presentation.readalong.rememberIsTouchExplorationOn
import kotlinx.coroutines.flow.StateFlow

@Composable
fun StandbyOverlay(standby: PlayerStandby, viewModel: BooksListViewModel, isKeepingScreenOn: StateFlow<Boolean>) {
    val isActive by standby.isActive.collectAsState()
    val settings by viewModel.appSettings.collectAsState()
    val book by viewModel.selectedBook.collectAsState()
    val isScreenKeptOn by isKeepingScreenOn.collectAsState()
    val isWalkthroughShown by viewModel.showWalkthrough.collectAsState()
    val isUnobstructed = LocalWindowInfo.current.isWindowFocused && !isWalkthroughShown && !rememberIsTouchExplorationOn()
    val isAllowed = settings.standbyEnabled && isScreenKeptOn && standby.isPlayerShown && book != null && isUnobstructed

    LaunchedEffect(standby, isAllowed, settings.standbyDelaySeconds) {
        if (isAllowed) standby.enterWhenIdle(settings.standbyDelaySeconds * MILLIS_PER_SECOND)
    }
    if (isActive) {
        HiddenSystemBars()
        BackHandler(onBack = standby::leave)
    }

    AnimatedVisibility(visible = isActive, enter = fadeIn(tween(FADE_IN_MS)), exit = fadeOut(tween(FADE_OUT_MS))) {
        Box(
            modifier = Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.standby_leave),
                onClick = standby::leave,
            ),
        ) {
            book?.let { StandbyDisplay(it, viewModel, isDimmed = settings.standbyDim, shiftsContent = settings.standbyShiftContent) }
        }
    }
}

@Composable
private fun HiddenSystemBars() {
    val window = (LocalContext.current as? Activity)?.window ?: return
    DisposableEffect(window) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        window.keepFirstTouchOnAndroid11(true)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            window.keepFirstTouchOnAndroid11(false)
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Suppress("DEPRECATION")
private fun Window.keepFirstTouchOnAndroid11(isKept: Boolean) {
    if (Build.VERSION.SDK_INT != Build.VERSION_CODES.R) return
    val flag = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    val current = decorView.systemUiVisibility
    decorView.systemUiVisibility = if (isKept) current or flag else current and flag.inv()
}

private const val MILLIS_PER_SECOND = 1_000L
private const val FADE_IN_MS = 900
private const val FADE_OUT_MS = 250
