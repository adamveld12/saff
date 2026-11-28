package com.saff.launcher.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.saff.launcher.Dialog
import com.saff.launcher.LauncherEvent
import com.saff.launcher.LauncherState

/** Renders [LauncherState.dialog]; every action is an event. */
@Composable
fun Dialogs(state: LauncherState, onEvent: (LauncherEvent) -> Unit) {
    when (val dialog = state.dialog) {
        is Dialog.NewDrawer -> LabelDialog("New drawer", "", { onEvent(LauncherEvent.NewDrawerConfirmed(it, dialog.app)) }, onEvent)
        else -> Unit
    }
}

@Composable
private fun LabelDialog(title: String, initial: String, onConfirm: (String) -> Unit, onEvent: (LauncherEvent) -> Unit) {
    var label by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = { onEvent(LauncherEvent.DialogDismissed) },
        title = { Text(title) },
        text = { OutlinedTextField(label, { label = it }, singleLine = true) },
        confirmButton = { TextButton({ onConfirm(label.trim()) }, enabled = label.isNotBlank()) { Text("OK") } },
        dismissButton = { TextButton({ onEvent(LauncherEvent.DialogDismissed) }) { Text("Cancel") } },
    )
}
