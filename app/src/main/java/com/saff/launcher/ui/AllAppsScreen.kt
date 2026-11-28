package com.saff.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    // Swipe down while already at the top closes the screen.
    val closeOnPull = remember {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                pulled = if (consumed.y != 0f) 0f else pulled + available.y
                return Offset.Zero
            }
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val swipe = with(density) { classifySwipe(0f, pulled, available.y, 100.dp.toPx(), 800.dp.toPx()) }
                pulled = 0f
                if (swipe == Swipe.Down) onEvent(LauncherEvent.CloseAllApps)
                return Velocity.Zero
            }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        LazyColumn(Modifier.fillMaxSize().nestedScroll(closeOnPull), state = listState) {
            items(apps, key = { it.id.toString() }) { app ->
                var coords: LayoutCoordinates? = null
                AppRow(
                    app, loadIcon,
                    Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords = it }
                        .combinedClickable(
                            onLongClick = { onEvent(LauncherEvent.ShowDialog(Dialog.AllAppsMenu(app.id))) },
                            onClick = {
                                val bounds: IntRect? = coords?.takeIf { it.isAttached }?.boundsInWindow()?.roundToIntRect()
                                onEvent(LauncherEvent.AppClicked(app.id, bounds))
                            },
                        )
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                )
            }
        }
        if (apps.isEmpty()) {
            Text(if (loading) "Loading…" else "No apps", color = Color.Gray, fontSize = 18.sp, modifier = Modifier.align(Alignment.Center))
        }
    }
}
