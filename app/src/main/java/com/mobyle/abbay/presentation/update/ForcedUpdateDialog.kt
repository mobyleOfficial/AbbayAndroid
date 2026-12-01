package com.mobyle.abbay.presentation.update

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import com.mobyle.abbay.R
import com.mobyle.abbay.presentation.common.widgets.AbbayAlertDialog
import com.mobyle.abbay.presentation.common.widgets.AbbayTextButton

/** Cannot be dismissed: the only way past it is updating. */
@Composable
fun ForcedUpdateDialog(onUpdate: () -> Unit) {
    AbbayAlertDialog(
        onDismissRequest = {},
        icon = { Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
        title = { Text(stringResource(R.string.forced_update_title), style = MaterialTheme.typography.titleLarge) },
        text = { Text(stringResource(R.string.forced_update_body), style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            AbbayTextButton(onClick = onUpdate) { Text(stringResource(R.string.forced_update_action)) }
        },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    )
}
