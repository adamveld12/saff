package com.vdhsn.saff.designsystem.molecules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SCheckbox
import com.vdhsn.saff.designsystem.atoms.SRadio
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.SToggle
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** What a [SSettingRow] shows at its end, and how the row reacts to a tap. */
sealed interface SSettingControl {
    data class Toggle(val checked: Boolean, val onChange: (Boolean) -> Unit) : SSettingControl
    data class Check(val checked: Boolean, val onChange: (Boolean) -> Unit) : SSettingControl
    data class Radio(val selected: Boolean, val onClick: () -> Unit) : SSettingControl
    data class Value(val text: String, val onClick: (() -> Unit)? = null) : SSettingControl
}

/** A label with a toggle, checkbox, radio or value at the end; the whole row is the tap target. */
@Composable
fun SSettingRow(label: String, control: SSettingControl, modifier: Modifier = Modifier) {
    val tap = when (control) {
        is SSettingControl.Toggle -> Modifier.toggleable(control.checked, role = Role.Switch, onValueChange = control.onChange)
        is SSettingControl.Check -> Modifier.toggleable(control.checked, role = Role.Checkbox, onValueChange = control.onChange)
        is SSettingControl.Radio -> Modifier.selectable(control.selected, role = Role.RadioButton, onClick = control.onClick)
        is SSettingControl.Value -> if (control.onClick != null) Modifier.clickable(role = Role.Button, onClick = control.onClick) else Modifier
    }
    Row(
        modifier.fillMaxWidth().then(tap).defaultMinSize(minHeight = Saffron.sizes.touchTarget).padding(vertical = Saffron.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.md),
    ) {
        if (control is SSettingControl.Radio) SRadio(control.selected, onClick = control.onClick)
        if (control is SSettingControl.Check) SCheckbox(control.checked, onCheckedChange = control.onChange)
        SText(label, Modifier.weight(1f))
        when (control) {
            is SSettingControl.Toggle -> SToggle(control.checked, onCheckedChange = control.onChange)
            is SSettingControl.Value -> SText(control.text, color = Saffron.colors.textSecondary)
            is SSettingControl.Radio, is SSettingControl.Check -> Unit
        }
    }
}

@ShowkaseComposable(name = "SSettingRow", group = "Molecules")
@Preview(widthDp = 360)
@Composable
fun SSettingRowStates() = PreviewBackdrop {
    Column {
        SSettingRow("Show labels", SSettingControl.Toggle(true) {})
        SSettingRow("Haptics", SSettingControl.Toggle(false) {})
        SSettingRow("Rows", SSettingControl.Radio(true) {})
        SSettingRow("Columns", SSettingControl.Radio(false) {})
        SSettingRow("Work", SSettingControl.Check(true) {})
        SSettingRow("Birthdays", SSettingControl.Check(false) {})
        SSettingRow("Columns per row", SSettingControl.Value("4") {})
        SSettingRow("Version", SSettingControl.Value("1.2.3"))
    }
}
