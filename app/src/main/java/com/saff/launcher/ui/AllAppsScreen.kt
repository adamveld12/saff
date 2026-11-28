package com.saff.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saff.launcher.AppEntry
import com.saff.launcher.AppId
import com.saff.launcher.Dialog
import com.saff.launcher.LauncherEvent
import com.saff.launcher.Swipe
import com.saff.launcher.classifySwipe

@Composable
fun AllAppsScreen(
    apps: List<AppEntry>,
    loading: Boolean,
    onEvent: (LauncherEvent) -> Unit,
    loadIcon: suspend (AppId) -> ImageBitmap?,
) {
    val gridState = rememberLazyGridState()
    val closeOnPull = rememberOverscrollSwipe { if (it == Swipe.Down) onEvent(LauncherEvent.CloseAllApps) }
    Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        LazyVerticalGrid(GridCells.Adaptive(72.dp), Modifier.fillMaxSize().nestedScroll(closeOnPull), state = gridState) {
            items(apps, key = { it.id.toString() }) { app ->
                var coords: LayoutCoordinates? = null
                AppCell(
                    app, loadIcon,
                    Modifier
                        .height(appCellHeight())
                        .onGloballyPositioned { coords = it }
                        .combinedClickable(
                            onLongClick = { onEvent(LauncherEvent.ShowDialog(Dialog.AllAppsMenu(app.id))) },
                            onClick = {
                                val bounds: IntRect? = coords?.takeIf { it.isAttached }?.boundsInWindow()?.roundToIntRect()
                                onEvent(LauncherEvent.AppClicked(app.id, bounds))
                            },
                        ),
                )
            }
        }
        if (apps.isEmpty()) {
            Text(if (loading) "Loading…" else "No apps", color = Color.Gray, fontSize = 18.sp, modifier = Modifier.align(Alignment.Center))
        }
    }
}
