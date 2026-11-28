package com.saff.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.saff.launcher.DrawerAppsEvent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.ImageBitmap
import com.saff.launcher.AppId
import com.saff.launcher.Dialog
import com.saff.launcher.installedApps
import com.saff.launcher.DrawerContent
import com.saff.launcher.DrawerLayout
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.ImeAction
import com.saff.launcher.LauncherEvent
import com.saff.launcher.LauncherState
import com.saff.launcher.MAX_LABEL
import com.saff.launcher.settingsLabelError

/** Full-screen settings of one drawer; the app list reuses the app picker. */
@Composable
fun DrawerSettingsScreen(drawer: DrawerContent, state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?) {
    val scrollState = rememberScrollState()
    val autoScroll = remember { AutoScroll(scrollState) }
    CompositionLocalProvider(LocalAutoScroll provides autoScroll) {
    Column(
        Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()
            .onGloballyPositioned { autoScroll.viewport = it.boundsInWindow() }.verticalScroll(scrollState).padding(24.dp),
    ) {
        Text("‹ Back", color = Color.Gray, fontSize = 16.sp, modifier = Modifier.clickable { onEvent(LauncherEvent.BackPressed) }.padding(bottom = 16.dp))
        val error = settingsLabelError(state)
        val save = { if (state.settingsLabel.isNotBlank() && error == null) onEvent(LauncherEvent.SettingsLabelSaved(drawer.id, state.settingsLabel.trim())) }
        Row(verticalAlignment = Alignment.Top) {
            OutlinedTextField(
                state.settingsLabel, { onEvent(LauncherEvent.SettingsLabelChanged(it)) }, Modifier.weight(1f), label = { Text("Label") },
                singleLine = true, isError = error != null,
                supportingText = (error ?: if (state.settingsLabelTruncated) "Max $MAX_LABEL characters" else null)?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { save() }),
            )
            TextButton(save, enabled = state.settingsLabel.isNotBlank() && error == null && state.settingsLabel.trim() != drawer.label) { Text("Save") }
        }
        Text("Layout", color = Color.Gray, fontSize = 14.sp, modifier = Modifier.padding(top = 16.dp))
        Row {
            for ((layout, name) in listOf(DrawerLayout.ROWS to "Rows", DrawerLayout.COLUMNS to "Columns")) {
                Row(Modifier.clickable { onEvent(LauncherEvent.LayoutChanged(drawer.id, layout)) }.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(drawer.layout == layout, null)
                    Text(name, color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        Text("Apps", color = Color.Gray, fontSize = 14.sp, modifier = Modifier.padding(top = 16.dp))
        val installed = installedApps(drawer, state.apps).associateBy { it.id }
        ReorderableColumn(installed.keys.toList(), { _, _ -> }, {}, { onEvent(DrawerAppsEvent.Reorder(drawer.id, it)) }) { id, gestures ->
            Row(gestures.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AppRow(installed.getValue(id), loadIcon, Modifier.weight(1f).padding(vertical = 8.dp))
                Text("×", color = Color.Gray, fontSize = 24.sp, modifier = Modifier.clickable { onEvent(DrawerAppsEvent.Remove(drawer.id, id)) }.padding(horizontal = 16.dp, vertical = 4.dp))
            }
        }
        TextButton({ onEvent(LauncherEvent.ShowDialog(Dialog.Picker(drawer.id))) }) { Text("Add apps") }
        TextButton({ onEvent(LauncherEvent.ShowDialog(Dialog.ConfirmDelete(drawer.id))) }) { Text("Delete drawer", color = Color.Red) }
    }
    }
}
