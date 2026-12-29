package com.mobyle.abbay.presentation.booklist.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mobyle.abbay.R
import com.mobyle.abbay.presentation.common.widgets.AbbayAlertDialog
import com.mobyle.abbay.presentation.common.widgets.AbbayTextButton
import com.mobyle.abbay.presentation.common.widgets.abbayTextButtonColors

/** Removes a book from the library and, when [canDeleteFiles] and the person asks for it, its files from the device too. */
@Composable
fun RemoveBookDialog(canDeleteFiles: Boolean, onDismiss: () -> Unit, onRemove: (deleteFiles: Boolean) -> Unit) {
    var deleteFiles by rememberSaveable { mutableStateOf(false) }
    AbbayAlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(stringResource(R.string.delete_book_dialog_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.delete_book_dialog_body), style = MaterialTheme.typography.bodyLarge)
                if (canDeleteFiles) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(value = deleteFiles, role = Role.Checkbox, onValueChange = { deleteFiles = it }),
                    ) {
                        Checkbox(checked = deleteFiles, onCheckedChange = null)
                        Text(stringResource(R.string.delete_book_files))
                    }
                }
            }
        },
        confirmButton = {
            AbbayTextButton(onClick = { onRemove(canDeleteFiles && deleteFiles) }, colors = abbayTextButtonColors(isDestructive = true)) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = { AbbayTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
