package com.mobyle.abbay.presentation.booklist.widgets.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mobyle.abbay.R
import com.mobyle.abbay.presentation.common.theme.AbbayColors
import com.mobyle.abbay.presentation.common.widgets.AbbayAlertDialog
import com.mobyle.abbay.presentation.common.widgets.AbbayTextButton
import com.settings.ScreenLockMode

/** Asked the first time the player is locked: choosing locks it; closing it locks nothing, so the next lock asks again. */
@Composable
fun ScreenLockModeDialog(onChoose: (ScreenLockMode) -> Unit, onDismissRequest: () -> Unit) {
    AbbayAlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.screen_lock_mode_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(stringResource(R.string.screen_lock_mode_message), style = MaterialTheme.typography.bodyMedium)
                ScreenLockMode.entries.forEach { mode ->
                    LockModeOption(mode.icon(), stringResource(mode.labelResource())) { onChoose(mode) }
                }
                Text(
                    stringResource(R.string.screen_lock_mode_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = AbbayColors.content.copy(alpha = FOOTER_ALPHA),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            AbbayTextButton(onClick = onDismissRequest) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun LockModeOption(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = AbbayColors.content, modifier = Modifier.padding(end = 16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun ScreenLockMode.icon(): ImageVector = when (this) {
    ScreenLockMode.EVERYTHING -> Icons.Rounded.Lock
    ScreenLockMode.ALL_BUT_PLAY_PAUSE -> Icons.Rounded.PlayArrow
}

internal fun ScreenLockMode.labelResource(): Int = when (this) {
    ScreenLockMode.EVERYTHING -> R.string.screen_lock_mode_everything
    ScreenLockMode.ALL_BUT_PLAY_PAUSE -> R.string.screen_lock_mode_all_but_play_pause
}

private const val FOOTER_ALPHA = 0.7f
