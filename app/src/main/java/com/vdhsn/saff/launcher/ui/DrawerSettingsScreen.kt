package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.vdhsn.saff.launcher.DrawerAppsEvent
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.vdhsn.saff.designsystem.R
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.ImageBitmap
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.Dialog
import com.vdhsn.saff.launcher.installedApps
import com.vdhsn.saff.launcher.DrawerContent
import com.vdhsn.saff.launcher.DrawerLayout
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.ImeAction
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.MAX_LABEL
import com.vdhsn.saff.launcher.settingsLabelError

/** Full-screen settings of one drawer; apps are edited in the full-screen picker. */
@Composable
fun DrawerSettingsScreen(drawer: DrawerContent, state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?) {
    val scrollState = rememberScrollState()
    val autoScroll = remember { AutoScroll(scrollState) }
    CompositionLocalProvider(LocalAutoScroll provides autoScroll) {
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
    BackButton(Color.White) { onEvent(LauncherEvent.BackPressed) }
    Column(
        Modifier.weight(1f)
            .scrollFade(scrollState).onGloballyPositioned { autoScroll.viewport = it.boundsInWindow() }.verticalScroll(scrollState).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
    ) {
        val error = settingsLabelError(state)
        val save = { if (state.settingsLabel.isNotBlank() && error == null) onEvent(LauncherEvent.SettingsLabelSaved(drawer.id, state.settingsLabel.trim())) }
        OutlinedTextField(
            state.settingsLabel, { onEvent(LauncherEvent.SettingsLabelChanged(it)) }, Modifier.fillMaxWidth(), label = { Text("Label") },
            singleLine = true, isError = error != null,
            supportingText = (error ?: if (state.settingsLabelTruncated) "Max $MAX_LABEL characters" else null)?.let { { Text(it) } },
            trailingIcon = {
                IconButton(save, enabled = state.settingsLabel.isNotBlank() && error == null && state.settingsLabel.trim() != drawer.label) {
                    Icon(painterResource(R.drawable.saffron_ic_check), null)
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { save() }),
        )
        SectionHeader("Layout")
        Row {
            for ((layout, name) in listOf(DrawerLayout.ROWS to "Rows", DrawerLayout.COLUMNS to "Columns")) {
                Row(Modifier.clickable { onEvent(LauncherEvent.LayoutChanged(drawer.id, layout)) }.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(drawer.layout == layout, null)
                    Text(name, color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Pin open", color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
            Switch(drawer.pinned, { onEvent(LauncherEvent.PinnedChanged(drawer.id, it)) })
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Show app labels", color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
            Switch(drawer.showLabels, { onEvent(LauncherEvent.ShowLabelsChanged(drawer.id, it)) })
        }
        SectionHeader("Apps")
        val installed = installedApps(drawer, state.apps).associateBy { it.id }
        ReorderableGrid(installed.keys.toList(), { _, _ -> }, {}, { onEvent(DrawerAppsEvent.Reorder(drawer.id, it)) }) { id, gestures ->
            Box {
                AppCell(installed.getValue(id), loadIcon, gestures)
                Text("×", color = Color.White, fontSize = 20.sp, modifier = Modifier.align(Alignment.TopEnd).clickable { onEvent(DrawerAppsEvent.Remove(drawer.id, id)) }.padding(horizontal = 8.dp))
            }
        }
        TextButton({ onEvent(LauncherEvent.ShowDialog(Dialog.Picker(drawer.id))) }) { Text("Add apps") }
        TextButton({ onEvent(LauncherEvent.ShowDialog(Dialog.ConfirmDelete(drawer.id))) }) { Text("Delete drawer", color = Color.Red) }
    }
    }
    }
}
