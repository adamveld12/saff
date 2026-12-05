package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SButtonVariant
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.STextField
import com.vdhsn.saff.designsystem.molecules.SDialog
import com.vdhsn.saff.designsystem.molecules.SMenu
import com.vdhsn.saff.designsystem.molecules.SMenuItem
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.Dialog
import com.vdhsn.saff.launcher.DrawerAppsEvent
import com.vdhsn.saff.launcher.HOT_BAR_MAX
import com.vdhsn.saff.launcher.HotBarEvent
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.MAX_LABEL
import com.vdhsn.saff.launcher.labelError

/** Renders [LauncherState.dialog]; every action is an event. */
@Composable
fun Dialogs(state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?) {
    when (val dialog = state.dialog) {
        is Dialog.NewDrawer -> LabelDialog("New drawer", state, { onEvent(LauncherEvent.NewDrawerConfirmed(it, dialog.app)) }, onEvent)
        is Dialog.ConfirmDelete -> state.drawers.find { it.id == dialog.id }?.let { drawer ->
            SDialog(
                "Delete drawer?", "Delete", { onEvent(LauncherEvent.DrawerDeleted(dialog.id)) }, { onEvent(LauncherEvent.DialogDismissed) },
                dismissText = "Cancel", confirmVariant = SButtonVariant.Danger,
            ) { SText("\"${drawer.label}\" will be deleted. Its apps stay installed.", color = Saffron.colors.textSecondary) }
        }
        Dialog.ConfirmWipeHistory -> SDialog(
            "Wipe history?", "Wipe", { onEvent(LauncherEvent.HistoryWiped) }, { onEvent(LauncherEvent.DialogDismissed) },
            dismissText = "Cancel", confirmVariant = SButtonVariant.Danger,
        ) { SText("All saved chats and the current chat will be deleted.", color = Saffron.colors.textSecondary) }
        is Dialog.DrawerAppMenu -> MenuDialog(
            buildList {
                add("Remove from drawer" to DrawerAppsEvent.Remove(dialog.drawerId, dialog.app))
                if (!state.settings.hotBarMostUsed && dialog.app !in state.settings.hotBar) add("Add to hot bar" to HotBarEvent.Add(dialog.app))
                addAll(appActions(dialog.app, state))
            },
            onEvent,
            disabled = state.settings.hotBar.size >= HOT_BAR_MAX,
        )
        is Dialog.HotBarMenu -> MenuDialog(
            buildList {
                if (!state.settings.hotBarMostUsed) add("Remove from hot bar" to HotBarEvent.Remove(dialog.app))
                addAll(appActions(dialog.app, state))
            },
            onEvent,
        )
        is Dialog.AppMenu -> MenuDialog(
            buildList {
                add("New drawer with this app" to LauncherEvent.ShowDialog(Dialog.NewDrawer(dialog.app)))
                if (state.drawers.isNotEmpty()) add("Add to drawer…" to LauncherEvent.ShowDialog(Dialog.ChooseDrawer(dialog.app)))
                addAll(appActions(dialog.app, state))
            },
            onEvent,
        )
        is Dialog.ChooseDrawer -> MenuDialog(
            state.drawers.map { it.label to DrawerAppsEvent.Add(it.id, dialog.app) },
            onEvent,
        )
        is Dialog.Picker -> state.drawers.find { it.id == dialog.drawerId }?.let { drawer ->
            PickerScreen(drawer.apps.toSet(), { DrawerAppsEvent.Toggle(drawer.id, it) }, state, onEvent, loadIcon)
        }
        Dialog.HotBarPicker -> PickerScreen(state.settings.hotBar.toSet(), { HotBarEvent.Toggle(it) }, state, onEvent, loadIcon, state.settings.hotBar.size < HOT_BAR_MAX)
        Dialog.PhotoMenu -> PhotoMenu(onEvent)
        is Dialog.WidgetPicker -> WidgetPickerScreen(dialog.drawerId, state, onEvent, loadIcon)
        else -> Unit
    }
}

private fun appActions(app: AppId, state: LauncherState) = buildList {
    add("App info" to LauncherEvent.AppInfoRequested(app))
    if (state.apps.find { it.id == app }?.system != true) add("Uninstall" to LauncherEvent.UninstallRequested(app))
}

/** Camera or gallery for the chat's photo; picking one closes the menu and hands over to the system. */
@Composable
private fun PhotoMenu(onEvent: (LauncherEvent) -> Unit) {
    val photos = LocalPhotoRequester.current
    val close = { onEvent(LauncherEvent.DialogDismissed) }
    SMenu(
        listOf(
            SMenuItem("Camera", { close(); photos.camera() }, icon = R.drawable.saffron_ic_camera),
            SMenuItem("Gallery", { close(); photos.gallery() }, icon = R.drawable.saffron_ic_image),
        ),
        close, title = "Add a photo",
    )
}

@Composable
private fun MenuDialog(items: List<Pair<String, LauncherEvent>>, onEvent: (LauncherEvent) -> Unit, disabled: Boolean = false) =
    SMenu(items.map { (label, event) -> SMenuItem(label, { onEvent(event) }, enabled = !disabled || event !is HotBarEvent.Add) }, { onEvent(LauncherEvent.DialogDismissed) })

@Composable
private fun LabelDialog(title: String, state: LauncherState, onConfirm: (String) -> Unit, onEvent: (LauncherEvent) -> Unit) {
    val error = labelError(state)
    SDialog(
        title, "OK", { onConfirm(state.input.trim()) }, { onEvent(LauncherEvent.DialogDismissed) },
        dismissText = "Cancel", confirmEnabled = state.input.isNotBlank() && error == null,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
            STextField(state.input, { onEvent(LauncherEvent.InputChanged(it)) }, error = error != null)
            (error ?: if (state.inputTruncated) "Max $MAX_LABEL characters" else null)?.let {
                SText(it, style = Saffron.typography.caption, color = if (error != null) Saffron.colors.danger else Saffron.colors.textSecondary)
            }
        }
    }
}
