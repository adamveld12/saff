package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vdhsn.saff.designsystem.atoms.SButton
import com.vdhsn.saff.designsystem.atoms.SButtonVariant
import com.vdhsn.saff.designsystem.molecules.SBackButton
import com.vdhsn.saff.designsystem.molecules.SCard
import com.vdhsn.saff.designsystem.molecules.SSectionHeader
import com.vdhsn.saff.designsystem.molecules.SSettingControl
import com.vdhsn.saff.designsystem.molecules.SSettingRow
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.Dialog
import com.vdhsn.saff.launcher.HotBarEvent
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState

/** Full-screen settings of the home hot bar, built only from design system components. */
@Composable
fun HotBarSettingsScreen(state: LauncherState, onEvent: (LauncherEvent) -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        SBackButton({ onEvent(LauncherEvent.BackPressed) })
        SCard(Modifier.padding(horizontal = Saffron.spacing.xl)) {
            SSectionHeader("Hot bar")
            SSettingRow("Show add button & hint", SSettingControl.Toggle(state.settings.hotBarAdd) { onEvent(HotBarEvent.ShowAddChanged(it)) })
            SSettingRow("Most used", SSettingControl.Toggle(state.settings.hotBarMostUsed) { onEvent(HotBarEvent.MostUsedChanged(it)) })
            SButton("Edit apps", { onEvent(LauncherEvent.ShowDialog(Dialog.HotBarPicker)) }, variant = SButtonVariant.Ghost, enabled = !state.settings.hotBarMostUsed)
        }
    }
}
