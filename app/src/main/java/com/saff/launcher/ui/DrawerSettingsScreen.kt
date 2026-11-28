package com.saff.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.saff.launcher.Dialog
import com.saff.launcher.DrawerContent
import com.saff.launcher.DrawerLayout
import com.saff.launcher.LauncherEvent

/** Full-screen settings of one drawer; the label and app list reuse the rename dialog and app picker. */
@Composable
fun DrawerSettingsScreen(drawer: DrawerContent, onEvent: (LauncherEvent) -> Unit) {
    Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().padding(24.dp)) {
        Text("‹ Back", color = Color.Gray, fontSize = 16.sp, modifier = Modifier.clickable { onEvent(LauncherEvent.BackPressed) }.padding(bottom = 16.dp))
        SettingsRow("Label", drawer.label) { onEvent(LauncherEvent.ShowDialog(Dialog.RenameDrawer(drawer.id))) }
        SettingsRow("Apps", "${drawer.apps.size} selected") { onEvent(LauncherEvent.ShowDialog(Dialog.Picker(drawer.id))) }
        Text("Layout", color = Color.Gray, fontSize = 14.sp, modifier = Modifier.padding(top = 16.dp))
        Row {
            for ((layout, name) in listOf(DrawerLayout.ROWS to "Rows", DrawerLayout.COLUMNS to "Columns")) {
                Row(Modifier.clickable { onEvent(LauncherEvent.LayoutChanged(drawer.id, layout)) }.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(drawer.layout == layout, null)
                    Text(name, color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(title: String, value: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp)) {
        Text(title, color = Color.Gray, fontSize = 14.sp)
        Text(value, color = Color.White, fontSize = 18.sp)
    }
}
