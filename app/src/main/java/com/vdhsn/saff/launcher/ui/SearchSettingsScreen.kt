package com.vdhsn.saff.launcher.ui

import com.vdhsn.saff.designsystem.atoms.scrollFade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vdhsn.saff.designsystem.atoms.SButton
import com.vdhsn.saff.designsystem.atoms.SButtonVariant
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.STextField
import com.vdhsn.saff.designsystem.molecules.SBackButton
import com.vdhsn.saff.designsystem.molecules.SCard
import com.vdhsn.saff.designsystem.molecules.SSectionHeader
import com.vdhsn.saff.designsystem.molecules.SSegmentedControl
import com.vdhsn.saff.designsystem.molecules.SSettingControl
import com.vdhsn.saff.designsystem.molecules.SSettingRow
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.ActionPermission
import com.vdhsn.saff.launcher.AssistantApproval
import com.vdhsn.saff.launcher.BuildConfig
import com.vdhsn.saff.launcher.ChatResume
import com.vdhsn.saff.launcher.Dialog
import com.vdhsn.saff.launcher.DrawerLayout
import com.vdhsn.saff.launcher.HalfLife
import com.vdhsn.saff.launcher.HistoryLimit
import com.vdhsn.saff.launcher.HotBarEvent
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.ModelSpeed
import com.vdhsn.saff.launcher.speedNotice
import com.vdhsn.saff.launcher.AssistantBackend
import com.vdhsn.saff.launcher.SearchSettings
import com.vdhsn.saff.launcher.SearchTab
import com.vdhsn.saff.launcher.WebEngine
import com.vdhsn.saff.launcher.visibleTabs
import com.vdhsn.saff.launcher.granted
import com.vdhsn.saff.launcher.nextPermission
import com.vdhsn.saff.launcher.permissionLabel
import com.vdhsn.saff.launcher.calendarsEnabled
import com.vdhsn.saff.launcher.toggledCalendars
import com.vdhsn.saff.launcher.rawCountsText
import com.vdhsn.saff.launcher.describeCall

/** Full-screen search preferences, built only from design system components. */
@Composable
fun SearchSettingsScreen(state: LauncherState, onEvent: (LauncherEvent) -> Unit) {
    val s = state.settings
    val change = { new: SearchSettings -> onEvent(LauncherEvent.SearchSettingsChanged(new)) }
    @Composable fun toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) = SSettingRow(label, SSettingControl.Toggle(checked, onChange))
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        SBackButton({ onEvent(LauncherEvent.BackPressed) })
        val scroll = rememberScrollState()
        Column(
            Modifier.weight(1f).scrollFade(scroll).verticalScroll(scroll).padding(horizontal = Saffron.spacing.xl).padding(bottom = Saffron.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg),
        ) {
            SCard {
                SSectionHeader("Web search engine")
                WebEngine.entries.chunked(3).forEach { row -> SSegmentedControl(row.map { it.label }, row.indexOf(s.engine), { change(s.copy(engine = row[it])) }) }
                if (s.engine == WebEngine.Custom) {
                    STextField(s.customUrl, { change(s.copy(customUrl = it)) }, placeholder = "URL with %s for the query", error = !s.customUrl.contains("%s"))
                }
            }
            SCard {
                SSectionHeader("Result types")
                toggle("Apps", s.apps) { change(s.copy(apps = it)) }
                toggle("Actions", s.actions) { change(s.copy(actions = it)) }
                toggle("Web", s.web) { change(s.copy(web = it)) }
            }
            SCard {
                SSectionHeader("App layout")
                val layouts = DrawerLayout.entries
                SSegmentedControl(layouts.map { it.name.lowercase().replaceFirstChar(Char::uppercase) }, layouts.indexOf(s.appLayout), { change(s.copy(appLayout = layouts[it])) })
            }
            SCard {
                SSectionHeader("Default tab")
                val tabs = visibleTabs(state.assistantAvailable)
                SSegmentedControl(tabs.map { it.name }, tabs.indexOf(s.defaultTab.takeIf { it in tabs } ?: SearchTab.All), { change(s.copy(defaultTab = tabs[it])) })
            }
            SCard {
                SSectionHeader("Keyboard")
                toggle("Show keyboard when opened by swiping", s.focusOnSwipe) { change(s.copy(focusOnSwipe = it)) }
            }
            if (state.assistantAvailable) {
                SCard {
                    SSectionHeader("Gestures")
                    toggle("Swipe down for assistant", s.swipeDownAssistant) { change(s.copy(swipeDownAssistant = it)) }
                }
            }
            SCard {
                SSectionHeader("Recents")
                SText("Recent launches count half as much after", style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
                val halfLives = HalfLife.entries
                SSegmentedControl(halfLives.map { it.label }, halfLives.indexOf(s.halfLife), { change(s.copy(halfLife = halfLives[it])) })
                SButton("Clear recent apps", { onEvent(LauncherEvent.RecentsCleared) }, variant = SButtonVariant.Ghost, enabled = state.recents.isNotEmpty())
            }
            SCard {
                SSectionHeader("Hot bar")
                toggle("Show add button & hint", state.settings.hotBarAdd) { onEvent(HotBarEvent.ShowAddChanged(it)) }
                toggle("Most used", state.settings.hotBarMostUsed) { onEvent(HotBarEvent.MostUsedChanged(it)) }
                SButton("Edit apps", { onEvent(LauncherEvent.ShowDialog(Dialog.HotBarPicker)) }, variant = SButtonVariant.Ghost, enabled = !state.settings.hotBarMostUsed)
            }
            if (state.assistantAvailable) {
                SCard {
                    SSectionHeader("Assistant")
                    SText("Approvals", style = Saffron.typography.label)
                    SSegmentedControl(AssistantApproval.entries.map { it.short }, AssistantApproval.entries.indexOf(s.assistantApproval), { change(s.copy(assistantApproval = AssistantApproval.entries[it])) })
                    SText(s.assistantApproval.label, style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
                    SText("Gemini Nano 4", style = Saffron.typography.label)
                    SSegmentedControl(ModelSpeed.entries.map { it.name }, ModelSpeed.entries.indexOf(s.modelSpeed), { change(s.copy(modelSpeed = ModelSpeed.entries[it])) })
                    SText(if (s.modelSpeed == ModelSpeed.Flash) "Quicker, less battery usage" else "Smarter, slower, uses more memory and battery", style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
                    speedNotice(s.modelSpeed, state.chat.modelSpeed)?.let { SText(it, style = Saffron.typography.caption, color = Saffron.colors.textSecondary) }
                    SText("System prompt", style = Saffron.typography.label)
                    STextField(s.assistantPrompt, { change(s.copy(assistantPrompt = it)) }, placeholder = "Extra instructions for the assistant", singleLine = false, minLines = 6)
                    SText("Applies to new chats", style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
                    SText("Chat history", style = Saffron.typography.label)
                    SSegmentedControl(HistoryLimit.entries.map { it.label }, HistoryLimit.entries.indexOf(s.historyLimit), { change(s.copy(historyLimit = HistoryLimit.entries[it])) })
                    SText("Resume chat", style = Saffron.typography.label)
                    SSegmentedControl(ChatResume.entries.map { it.short }, ChatResume.entries.indexOf(s.chatResume), { change(s.copy(chatResume = ChatResume.entries[it])) })
                    SText(s.chatResume.label, style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
                    toggle("Retain multi-turn chats only", s.multiTurnOnly) { change(s.copy(multiTurnOnly = it)) }
                    SButton("Wipe history", { onEvent(LauncherEvent.ShowDialog(Dialog.ConfirmWipeHistory)) }, variant = SButtonVariant.Danger)
                }
                SCard {
                    SSectionHeader("Calendar")
                    if (!state.device.canReadCalendar) SButton("Allow calendar access", { onEvent(LauncherEvent.CalendarAccessRequested) }, variant = SButtonVariant.Ghost)
                    else {
                        val enabled = calendarsEnabled(state.calendars, s.calendarIds)
                        if (state.calendars.isEmpty()) SText("No calendars found", style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
                        state.calendars.forEach { c ->
                            SSettingRow(listOf(c.name, c.account).filter { it.isNotBlank() }.joinToString(" \u2014 "), SSettingControl.Check(c.id in enabled) {
                                change(s.copy(calendarIds = toggledCalendars(state.calendars, s.calendarIds, c.id, it)))
                            })
                        }
                    }
                    SText("Calendars the assistant can read", style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
                }
            }
            SCard {
                SSectionHeader("Help")
                SButton("Tips", { onEvent(LauncherEvent.TipsRequested) }, variant = SButtonVariant.Ghost)
            }
            SCard {
                SSectionHeader("Developer")
                toggle("Enable dev mode", s.devMode) { change(s.copy(devMode = it)) }
                if (s.devMode) {
                    SText("Assistant status: ${state.chat.model} \u2014 ${state.chat.modelReason}")
                    SText(state.chat.tools)
                    SText(rawCountsText(state.chat))
                    state.chat.error?.let { SText("Last error: $it") }
                    SButton("Check again", { onEvent(LauncherEvent.ModelCheckRequested) }, variant = SButtonVariant.Ghost)
                    SButton("Component catalog", { onEvent(LauncherEvent.CatalogRequested) }, variant = SButtonVariant.Ghost)
                    SText("Assistant backend", style = Saffron.typography.label)
                    SSegmentedControl(AssistantBackend.entries.map { it.name }, AssistantBackend.entries.indexOf(s.assistantBackend), { change(s.copy(assistantBackend = AssistantBackend.entries[it])) })
                    SText(if (s.assistantBackend == AssistantBackend.Agent) "Agent runner (ML Kit agent API)" else "Prompt API (own chat loop, can continue saved chats)", style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
                    if (s.assistantBackend == AssistantBackend.Prompt) {
                        toggle("Pick tools before each question", s.toolPicker) { change(s.copy(toolPicker = it)) }
                        SText("Uses the on-device Decisions API to load the likely tools and suggest the first one. Downloads its model the first time.", style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
                    }
                    if (state.assistantAvailable) {
                        SButton(if (state.eval.running) "Running eval\u2026" else "Run assistant eval", { onEvent(LauncherEvent.EvalRequested) }, variant = SButtonVariant.Ghost, enabled = !state.eval.running)
                        if (state.eval.results.isNotEmpty()) {
                            SText("Passed ${state.eval.results.count { it.passed }} of ${state.eval.results.size}; system prompt ${state.eval.promptWords} words, ${state.eval.promptTokens} tokens with tools", style = Saffron.typography.label)
                            state.eval.results.forEach {
                                SSettingRow(it.case.request, SSettingControl.Value(if (it.passed) "Pass" else "Fail", null))
                                SText(describeCall(it.call), style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
                            }
                        }
                    }
                }
            }
            SCard {
                SSectionHeader("Permissions")
                ActionPermission.entries.forEach {
                    val missing = !granted(it, state.device)
                    SSettingRow(permissionLabel(it), SSettingControl.Value(if (missing) "Not granted" else "Granted", if (missing) ({ onEvent(LauncherEvent.PermissionRequested(it)) }) else null))
                }
                SButton("Grant permissions", { onEvent(LauncherEvent.GrantPermissionsRequested) }, variant = SButtonVariant.Ghost, enabled = nextPermission(state.device) != null)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
                SText("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = Saffron.typography.caption, color = Saffron.colors.textTertiary)
                SText("Website", Modifier.clickable { onEvent(LauncherEvent.WebsiteRequested) }, style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
            }
        }
    }
}
