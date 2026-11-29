package com.vdhsn.saff.launcher.ui

import com.vdhsn.saff.launcher.BuildConfig
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vdhsn.saff.launcher.ActionPermission
import com.vdhsn.saff.launcher.AssistantApproval
import com.vdhsn.saff.launcher.DrawerLayout
import com.vdhsn.saff.launcher.ModelSpeed
import com.vdhsn.saff.launcher.rawCountsText
import com.vdhsn.saff.launcher.ModelStage
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.SearchSettings
import com.vdhsn.saff.launcher.SearchTab
import com.vdhsn.saff.launcher.WebEngine
import com.vdhsn.saff.launcher.granted
import com.vdhsn.saff.launcher.nextPermission
import com.vdhsn.saff.launcher.defaultTabs
import com.vdhsn.saff.launcher.permissionLabel

/** Full-screen search preferences, styled like the drawer settings page. */
@Composable
fun SearchSettingsScreen(state: LauncherState, onEvent: (LauncherEvent) -> Unit) {
    val s = state.settings
    val change = { new: SearchSettings -> onEvent(LauncherEvent.SearchSettingsChanged(new)) }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
    BackButton(Color.White) { onEvent(LauncherEvent.BackPressed) }
    val scroll = rememberScrollState()
    Column(Modifier.weight(1f).scrollFade(scroll).verticalScroll(scroll).padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
        SectionHeader("Web search engine")
        WebEngine.entries.forEach { OptionRow(it.label, s.engine == it) { change(s.copy(engine = it)) } }
        if (s.engine == WebEngine.Custom) {
            OutlinedTextField(
                s.customUrl, { change(s.copy(customUrl = it)) }, Modifier.fillMaxWidth(), label = { Text("URL with %s for the query") },
                singleLine = true, isError = !s.customUrl.contains("%s"),
            )
        }
        SectionHeader("Result types")
        SwitchRow("Apps", s.apps) { change(s.copy(apps = it)) }
        SwitchRow("Actions", s.actions) { change(s.copy(actions = it)) }
        SwitchRow("Web", s.web) { change(s.copy(web = it)) }
        SectionHeader("App layout")
        DrawerLayout.entries.forEach { OptionRow(it.name.lowercase().replaceFirstChar(Char::uppercase), s.appLayout == it) { change(s.copy(appLayout = it)) } }
        SectionHeader("Default tab")
        val tabs = defaultTabs(state.assistantAvailable)
        tabs.forEach { OptionRow(it.name, (s.defaultTab.takeIf { tab -> tab in tabs } ?: SearchTab.All) == it) { change(s.copy(defaultTab = it)) } }
        SectionHeader("Recents")
        SwitchRow("Track recent apps", s.recents) { change(s.copy(recents = it)) }
        TextButton({ onEvent(LauncherEvent.RecentsCleared) }, enabled = state.recents.isNotEmpty()) { Text("Clear recent apps") }
        if (state.assistantAvailable) {
            SectionHeader("Assistant")
            Text("Approvals", color = Color.White, fontSize = 16.sp)
            AssistantApproval.entries.forEach { OptionRow(it.label, s.assistantApproval == it) { change(s.copy(assistantApproval = it)) } }
            OutlinedTextField(
                s.assistantPrompt, { change(s.copy(assistantPrompt = it)) }, Modifier.fillMaxWidth().padding(top = 8.dp),
                label = { Text("System prompt") }, placeholder = { Text("Extra instructions for the assistant") },
                supportingText = { Text("Applies to new chats") }, minLines = 3,
            )
        }
        SectionHeader("Developer")
        SwitchRow("Enable dev mode", s.devMode) { change(s.copy(devMode = it)) }
        if (s.devMode) {
            Text("Assistant status: ${state.chat.model} \u2014 ${state.chat.modelReason}", color = Color.White, fontSize = 16.sp)
            Text(state.chat.tools, color = Color.White, fontSize = 16.sp)
            Text(rawCountsText(state.chat), color = Color.White, fontSize = 16.sp)
            state.chat.error?.let { Text("Last error: $it", color = Color.White, fontSize = 16.sp) }
            TextButton({ onEvent(LauncherEvent.ModelCheckRequested) }) { Text("Check again") }
            if (state.catalogAvailable) TextButton({ onEvent(LauncherEvent.CatalogRequested) }) { Text("Component catalog") }
            // Shown even when the assistant is unavailable, so a model that doesn't work here can be swapped out.
            Text("Assistant model", color = Color.White, fontSize = 16.sp)
            ModelStage.entries.forEach { OptionRow(it.name, s.modelStage == it) { change(s.copy(modelStage = it)) } }
            OptionRow("Fast (quicker, lighter)", s.modelSpeed == ModelSpeed.Fast) { change(s.copy(modelSpeed = ModelSpeed.Fast)) }
            OptionRow("Full (smarter, slower, more memory)", s.modelSpeed == ModelSpeed.Full) { change(s.copy(modelSpeed = ModelSpeed.Full)) }
        }
        SectionHeader("Permissions")
        ActionPermission.entries.forEach {
            val missing = !granted(it, state.device)
            Row(Modifier.fillMaxWidth().clickable(enabled = missing) { onEvent(LauncherEvent.PermissionRequested(it)) }.padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(permissionLabel(it), color = Color.White, fontSize = 18.sp)
                Text(if (missing) "Not granted" else "Granted", color = Color.Gray, fontSize = 16.sp)
            }
        }
        TextButton({ onEvent(LauncherEvent.GrantPermissionsRequested) }, enabled = nextPermission(state.device) != null) { Text("Grant permissions") }
        Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = Color.Gray, fontSize = 14.sp, modifier = Modifier.padding(top = 24.dp))
    }
    }
}

@Composable
private fun OptionRow(label: String, selected: Boolean, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, null)
        Text(label, color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(start = 8.dp))
    }

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
        Switch(checked, onChange)
    }
