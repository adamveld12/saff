package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.DrawerAppsEvent
import com.vdhsn.saff.launcher.DrawerContent
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.filterApps

/** Full-screen app picker for [drawer]: Done and the search pill stay pinned above a scrolling grid; tapping a cell toggles it. */
@Composable
fun PickerScreen(drawer: DrawerContent, state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?) {
    val selected = drawer.apps.toSet()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().imePadding().padding(horizontal = 24.dp)) {
        TextButton({ onEvent(LauncherEvent.DialogDismissed) }) { Text("Done", fontSize = 16.sp) }
        SearchPill(Modifier, {}) {
            SearchBarContents(null, null) {
                BasicTextField(
                    state.input, { onEvent(LauncherEvent.InputChanged(it)) }, Modifier.fillMaxSize(),
                    textStyle = TextStyle(color = LocalContentColor.current, fontSize = 16.sp),
                    cursorBrush = SolidColor(LocalContentColor.current),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    decorationBox = { field ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (state.input.isEmpty()) Text("Search", fontSize = 16.sp, color = LocalContentColor.current.copy(alpha = 0.7f))
                            field()
                        }
                    },
                )
            }
        }
        val matches = remember(state.apps, state.input) { filterApps(state.apps, state.input) }
        if (matches.isEmpty()) Text("No matches", modifier = Modifier.padding(vertical = 12.dp))
        val grid = rememberLazyGridState()
        LazyVerticalGrid(GridCells.Adaptive(72.dp), Modifier.padding(top = 8.dp).scrollFade(grid), grid) {
            items(matches, key = { it.id.toString() }) { app ->
                Box(Modifier.height(appCellHeight()).clickable { onEvent(DrawerAppsEvent.Toggle(drawer.id, app.id)) }) {
                    AppCell(app, loadIcon)
                    if (app.id in selected) Box(
                        Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 6.dp).size(20.dp).background(Color.White, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(painterResource(R.drawable.saffron_ic_check), null, Modifier.size(14.dp), tint = Color.Black) }
                }
            }
        }
    }
}
