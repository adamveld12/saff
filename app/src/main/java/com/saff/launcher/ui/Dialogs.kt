package com.saff.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saff.launcher.Dialog
import com.saff.launcher.DrawerAppsEvent
import com.saff.launcher.LauncherEvent
import com.saff.launcher.LauncherState

/** Renders [LauncherState.dialog]; every action is an event. */
@Composable
fun Dialogs(state: LauncherState, onEvent: (LauncherEvent) -> Unit) {
    when (val dialog = state.dialog) {
        is Dialog.NewDrawer -> LabelDialog("New drawer", "", { onEvent(LauncherEvent.NewDrawerConfirmed(it, dialog.app)) }, onEvent)
        is Dialog.RenameDrawer -> state.drawers.find { it.id == dialog.id }?.let { drawer ->
            LabelDialog("Rename drawer", drawer.label, { onEvent(LauncherEvent.RenameConfirmed(dialog.id, it)) }, onEvent)
        }
        is Dialog.DrawerMenu -> MenuDialog(
            listOf(
                "Rename" to LauncherEvent.ShowDialog(Dialog.RenameDrawer(dialog.id)),
                "Delete" to LauncherEvent.DrawerDeleted(dialog.id),
            ),
            onEvent,
        )
        is Dialog.DrawerAppMenu -> MenuDialog(
            listOf(
                "Remove from drawer" to DrawerAppsEvent.Remove(dialog.drawerId, dialog.app),
                "App info" to LauncherEvent.AppInfoRequested(dialog.app),
            ),
            onEvent,
        )
        is Dialog.AllAppsMenu -> MenuDialog(
            buildList {
                add("New drawer with this app" to LauncherEvent.ShowDialog(Dialog.NewDrawer(dialog.app)))
                if (state.drawers.isNotEmpty()) add("Add to drawer…" to LauncherEvent.ShowDialog(Dialog.ChooseDrawer(dialog.app)))
            },
            onEvent,
        )
        is Dialog.ChooseDrawer -> MenuDialog(
            state.drawers.map { it.label to DrawerAppsEvent.Add(it.id, dialog.app) },
            onEvent,
        )
        else -> Unit
    }
}

@Composable
private fun MenuDialog(items: List<Pair<String, LauncherEvent>>, onEvent: (LauncherEvent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onEvent(LauncherEvent.DialogDismissed) },
        confirmButton = {},
        text = {
            Column {
                for ((label, event) in items) {
                    Text(label, fontSize = 18.sp, modifier = Modifier.fillMaxWidth().clickable { onEvent(event) }.padding(vertical = 12.dp))
                }
            }
        },
    )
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
