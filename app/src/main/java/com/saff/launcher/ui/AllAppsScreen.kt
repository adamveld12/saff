package com.saff.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import com.saff.launcher.filterApps
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saff.launcher.AppEntry
import com.saff.launcher.AppId
import com.saff.launcher.Dialog
import com.saff.launcher.LauncherEvent
import com.saff.launcher.Swipe

@Composable
fun AllAppsScreen(
    apps: List<AppEntry>,
    loading: Boolean,
    query: String,
    onEvent: (LauncherEvent) -> Unit,
    loadIcon: suspend (AppId) -> ImageBitmap?,
) {
    val gridState = rememberLazyGridState()
    val closeOnPull = rememberOverscrollSwipe { if (it == Swipe.Down) onEvent(LauncherEvent.CloseAllApps) }
    val matches = filterApps(apps, query)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    // Covers launching and every way All apps closes.
    DisposableEffect(Unit) { onDispose { keyboard?.hide() } }
    Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().imePadding()) {
        OutlinedTextField(
            query, { onEvent(LauncherEvent.QueryChanged(it)) },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
            placeholder = { Text("Search apps") }, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { matches.firstOrNull()?.let { onEvent(LauncherEvent.AppClicked(it.id, null)) } }),
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyVerticalGrid(GridCells.Adaptive(72.dp), Modifier.fillMaxSize().nestedScroll(closeOnPull), state = gridState) {
            items(matches, key = { it.id.toString() }) { app ->
                var coords: LayoutCoordinates? = null
                AppCell(
                    app, loadIcon,
                    Modifier
                        .height(appCellHeight())
                        .onGloballyPositioned { coords = it }
                        .combinedClickable(
                            onLongClick = { keyboard?.hide(); onEvent(LauncherEvent.ShowDialog(Dialog.AllAppsMenu(app.id))) },
                            onClick = {
                                val bounds: IntRect? = coords?.takeIf { it.isAttached }?.boundsInWindow()?.roundToIntRect()
                                onEvent(LauncherEvent.AppClicked(app.id, bounds))
                            },
                        ),
                )
            }
        }
        if (matches.isEmpty()) {
            Text(if (loading) "Loading…" else if (apps.isEmpty()) "No apps" else "No matches", color = Color.Gray, fontSize = 18.sp, modifier = Modifier.align(Alignment.Center))
        }
        }
    }
}
