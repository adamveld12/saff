package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.scrollFade
import com.vdhsn.saff.designsystem.molecules.SBackButton
import com.vdhsn.saff.designsystem.molecules.SCard
import com.vdhsn.saff.designsystem.molecules.SSectionHeader
import com.vdhsn.saff.designsystem.molecules.SSettingControl
import com.vdhsn.saff.designsystem.molecules.SSettingRow
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.calendarsEnabled
import com.vdhsn.saff.launcher.toggledCalendars

/** Full-screen list of the calendars the assistant may read, built only from design system components. */
@Composable
fun CalendarsScreen(state: LauncherState, onEvent: (LauncherEvent) -> Unit) {
    val enabled = calendarsEnabled(state.calendars, state.settings.calendarIds)
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        SBackButton({ onEvent(LauncherEvent.BackPressed) })
        SCard(Modifier.scrollFade(scroll).verticalScroll(scroll).padding(horizontal = Saffron.spacing.xl)) {
            SSectionHeader("Calendars the assistant can read")
            if (state.calendars.isEmpty()) SText("No calendars found", color = Saffron.colors.textSecondary)
            state.calendars.forEach { c ->
                SSettingRow(listOf(c.name, c.account).filter { it.isNotBlank() }.joinToString(" \u2014 "), SSettingControl.Check(c.id in enabled) {
                    onEvent(LauncherEvent.SearchSettingsChanged(state.settings.copy(calendarIds = toggledCalendars(state.calendars, state.settings.calendarIds, c.id, it))))
                })
            }
        }
    }
}
