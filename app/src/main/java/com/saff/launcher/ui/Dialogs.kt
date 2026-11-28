package com.saff.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.ImageBitmap
import com.saff.launcher.AppEntry
import com.saff.launcher.AppId
import com.saff.launcher.filterApps
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saff.launcher.Dialog
import com.saff.launcher.DrawerAppsEvent
import com.saff.launcher.LauncherEvent
import com.saff.launcher.LauncherState
import com.saff.launcher.MAX_LABEL
import com.saff.launcher.labelError

/** Renders [LauncherState.dialog]; every action is an event. */
@Composable
fun Dialogs(state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?) {
    when (val dialog = state.dialog) {
        is Dialog.NewDrawer -> LabelDialog("New drawer", state, { onEvent(LauncherEvent.NewDrawerConfirmed(it, dialog.app)) }, onEvent)
        is Dialog.RenameDrawer -> state.drawers.find { it.id == dialog.id }?.let { drawer ->
            LabelDialog("Rename drawer", state, { onEvent(LauncherEvent.RenameConfirmed(dialog.id, it)) }, onEvent)
        }
        is Dialog.DrawerMenu -> MenuDialog(
            listOf(
                "Add apps" to LauncherEvent.ShowDialog(Dialog.Picker(dialog.id)),
                "Rename" to LauncherEvent.ShowDialog(Dialog.RenameDrawer(dialog.id)),
                "Settings" to LauncherEvent.OpenSettings(dialog.id),
                "Delete" to LauncherEvent.ShowDialog(Dialog.ConfirmDelete(dialog.id)),
            ),
            onEvent,
        )
        is Dialog.ConfirmDelete -> state.drawers.find { it.id == dialog.id }?.let { drawer ->
            AlertDialog(
                onDismissRequest = { onEvent(LauncherEvent.DialogDismissed) },
                title = { Text("Delete drawer?") },
                text = { Text("\"${drawer.label}\" will be deleted. Its apps stay installed.") },
                confirmButton = { TextButton({ onEvent(LauncherEvent.DrawerDeleted(dialog.id)) }) { Text("Delete") } },
                dismissButton = { TextButton({ onEvent(LauncherEvent.DialogDismissed) }) { Text("Cancel") } },
            )
        }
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
        is Dialog.Picker -> state.drawers.find { it.id == dialog.drawerId }?.let { drawer ->
            PickerDialog(state.apps, drawer.apps.toSet(), state.input, { onEvent(DrawerAppsEvent.Toggle(drawer.id, it)) }, onEvent, loadIcon)
        }
        else -> Unit
    }
}

@Composable
private fun PickerDialog(
    apps: List<AppEntry>,
    selected: Set<AppId>,
    query: String,
    onToggle: (AppId) -> Unit,
    onEvent: (LauncherEvent) -> Unit,
    loadIcon: suspend (AppId) -> ImageBitmap?,
) {
    AlertDialog(
        onDismissRequest = { onEvent(LauncherEvent.DialogDismissed) },
        confirmButton = { TextButton({ onEvent(LauncherEvent.DialogDismissed) }) { Text("Done") } },
        text = {
            Column {
                OutlinedTextField(query, { onEvent(LauncherEvent.InputChanged(it)) }, singleLine = true, placeholder = { Text("Search") })
                val matches = filterApps(apps, query)
                if (matches.isEmpty()) Text("No matches", modifier = Modifier.padding(vertical = 12.dp))
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(matches, key = { it.id.toString() }) { app ->
                        Row(Modifier.fillMaxWidth().clickable { onToggle(app.id) }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(app.id in selected, null)
                            AppRow(app, loadIcon, Modifier.padding(vertical = 6.dp).padding(start = 8.dp))
                        }
                    }
                }
            }
        },
    )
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
private fun LabelDialog(title: String, state: LauncherState, onConfirm: (String) -> Unit, onEvent: (LauncherEvent) -> Unit) {
    val error = labelError(state)
    AlertDialog(
        onDismissRequest = { onEvent(LauncherEvent.DialogDismissed) },
        title = { Text(title) },
        text = {
            OutlinedTextField(
                state.input, { onEvent(LauncherEvent.InputChanged(it)) }, singleLine = true, isError = error != null,
                supportingText = (error ?: if (state.inputTruncated) "Max $MAX_LABEL characters" else null)?.let { { Text(it) } },
            )
        },
        confirmButton = { TextButton({ onConfirm(state.input.trim()) }, enabled = state.input.isNotBlank() && error == null) { Text("OK") } },
        dismissButton = { TextButton({ onEvent(LauncherEvent.DialogDismissed) }) { Text("Cancel") } },
    )
}
