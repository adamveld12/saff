package com.saff.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.roundToIntRect
import com.saff.launcher.AppId
import com.saff.launcher.Dialog
import com.saff.launcher.installedApps
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saff.launcher.LauncherEvent
import com.saff.launcher.LauncherState
import com.saff.launcher.Swipe
import com.saff.launcher.classifySwipe
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM")

@Composable
private fun DrawerHeader(label: String, modifier: Modifier) {
    Text(label, color = Color.White, fontSize = 24.sp, modifier = modifier.fillMaxWidth().padding(vertical = 12.dp))
}

@Composable
fun HomeScreen(state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?) {
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                var dx = 0f
                var dy = 0f
                detectDragGestures(
                    onDragStart = { tracker.resetTracking(); dx = 0f; dy = 0f },
                    onDragEnd = {
                        val swipe = classifySwipe(dx, dy, tracker.calculateVelocity().y, 100.dp.toPx(), 800.dp.toPx())
                        if (swipe == Swipe.Up) onEvent(LauncherEvent.OpenAllApps)
                    },
                ) { change, amount ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    dx += amount.x
                    dy += amount.y
                }
            }
            .systemBarsPadding()
            .padding(24.dp),
    ) {
        Column {
            state.now?.let {
                Text(it.format(timeFormat), color = Color.White, fontSize = 48.sp)
                Text(it.format(dateFormat), color = Color.White, fontSize = 18.sp)
            }
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                for (drawer in state.drawers) {
                    DrawerHeader(
                        drawer.label,
                        Modifier.combinedClickable(
                            onLongClick = { onEvent(LauncherEvent.ShowDialog(Dialog.DrawerMenu(drawer.id))) },
                            onClick = { onEvent(LauncherEvent.DrawerClicked(drawer.id)) },
                        ),
                    )
                    AnimatedVisibility(drawer.id == state.expandedDrawer) {
                        Column {
                            for (app in installedApps(drawer, state.apps)) {
                                var coords: LayoutCoordinates? = null
                                AppRow(
                                    app, loadIcon,
                                    Modifier
                                        .fillMaxWidth()
                                        .onGloballyPositioned { coords = it }
                                        .combinedClickable(
                                            onLongClick = { onEvent(LauncherEvent.ShowDialog(Dialog.DrawerAppMenu(drawer.id, app.id))) },
                                            onClick = {
                                                val bounds = coords?.takeIf { it.isAttached }?.boundsInWindow()?.roundToIntRect()
                                                onEvent(LauncherEvent.AppClicked(app.id, bounds))
                                            },
                                        )
                                        .padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
                                )
                            }
                        }
                    }
                }
                Text(
                    "+ New drawer", color = Color.Gray, fontSize = 16.sp,
                    modifier = Modifier
                        .clickable { onEvent(LauncherEvent.ShowDialog(Dialog.NewDrawer(null))) }
                        .padding(vertical = 12.dp),
                )
            }
        }
    }
}
