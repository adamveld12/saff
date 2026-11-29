package com.vdhsn.saff.launcher.ui

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntRect
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.DrawerLayout
import com.vdhsn.saff.launcher.Dialog
import com.vdhsn.saff.launcher.DrawerAppsEvent
import com.vdhsn.saff.launcher.installedApps
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.vdhsn.saff.launcher.R
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.Swipe
import com.vdhsn.saff.launcher.classifySwipe
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM")

private val LABEL_SIZE = 24.sp
private val LABEL_LINE = 32.sp

@Composable
private fun DrawerHeader(label: String, modifier: Modifier) {
    Text(label, fontSize = LABEL_SIZE, lineHeight = LABEL_LINE, style = textShadow, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier.fillMaxWidth().padding(vertical = 12.dp))
}

@Composable
fun HomeScreen(state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?) {
    val scrollState = rememberScrollState()
    val openOnPull = rememberOverscrollSwipe { if (it == Swipe.Up) onEvent(LauncherEvent.OpenAppsSearch) }
    Box(
        Modifier
            .fillMaxSize()
            .nestedScroll(openOnPull)
            // Presses that a drawer, app or the clock handles are already consumed, so this is empty space only.
            .pointerInput(Unit) { detectTapGestures(onLongPress = { onEvent(LauncherEvent.WallpaperPickerRequested) }) }
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                var dx = 0f
                var dy = 0f
                detectDragGestures(
                    onDragStart = { tracker.resetTracking(); dx = 0f; dy = 0f },
                    onDragEnd = {
                        val swipe = classifySwipe(dx, dy, tracker.calculateVelocity().y, 100.dp.toPx(), 800.dp.toPx())
                        if (swipe == Swipe.Up) onEvent(LauncherEvent.OpenAppsSearch)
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
        // Above the drawers, which scroll underneath it, so the bar always takes its own taps.
        Column(Modifier.align(Alignment.BottomCenter).zIndex(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!state.allAppsSeen) {
                Box {
                    Icon(painterResource(R.drawable.ic_chevron_up), null, Modifier.offset(y = 1.dp).blur(3.dp), tint = Color.Black.copy(alpha = 0.5f))
                    Icon(painterResource(R.drawable.ic_chevron_up), null)
                }
                Text("Swipe up for all apps", fontSize = 14.sp, style = textShadow)
            }
            // Swipes on the bar reach the home gesture above; only taps are handled here.
            SearchPill(Modifier.pointerInput(Unit) { detectTapGestures(onTap = { onEvent(LauncherEvent.OpenSearch) }) }, { onEvent(LauncherEvent.SearchSettingsRequested) }) {
                SearchBarContents({ onEvent(LauncherEvent.MicClicked) }.takeIf { state.voiceAvailable && state.device.canRecord }, null) { Text("Search", fontSize = 16.sp, color = LocalContentColor.current.copy(alpha = 0.7f)) }
            }
        }
        // Stops above the search bar: drawers scroll up to it and fade out there instead of passing under it.
        Column(Modifier.padding(bottom = SEARCH_BAR_HEIGHT + 8.dp)) {
            state.now?.let {
                Text(it.format(timeFormat), fontSize = 48.sp, style = textShadow, modifier = Modifier.clickable { onEvent(LauncherEvent.ClockClicked) })
                Text(it.format(dateFormat), fontSize = 18.sp, style = textShadow, modifier = Modifier.clickable { onEvent(LauncherEvent.DateClicked) })
            }
            Spacer(Modifier.height(with(LocalDensity.current) { (LABEL_LINE * 2).toDp() }))
            val autoScroll = remember { AutoScroll(scrollState) }
            CompositionLocalProvider(LocalAutoScroll provides autoScroll) {
            Column(Modifier.fillMaxWidth().fadeBottom(FADE).onGloballyPositioned { autoScroll.viewport = it.boundsInWindow() }.verticalScroll(scrollState)) {
                ReorderableColumn(
                    keys = state.drawers.map { it.id },
                    onTap = { id, _ -> onEvent(LauncherEvent.DrawerClicked(id)) },
                    onMenu = { onEvent(LauncherEvent.OpenSettings(it)) },
                    onReorder = { onEvent(LauncherEvent.DrawersReordered(it)) },
                ) { id, gestures ->
                    val drawer = state.drawers.first { it.id == id }
                    val apps = installedApps(drawer, state.apps).associateBy { it.id }
                    // The whole drawer, label and content, reacts to touch; apps inside handle their own presses first.
                    Column(gestures) {
                        DrawerHeader(drawer.label, Modifier)
                        AnimatedVisibility(drawer.pinned || drawer.id == state.expandedDrawer) {
                            if (apps.isEmpty()) {
                                val settings = { onEvent(LauncherEvent.OpenSettings(drawer.id)) }
                                Text(
                                    "No apps — tap to add", color = LocalContentColor.current.copy(alpha = 0.7f), fontSize = 16.sp, style = textShadow,
                                    modifier = Modifier.fillMaxWidth()
                                        .pointerInput(drawer.id) { detectTapGestures(onLongPress = {}, onTap = { settings() }) }
                                        .pointerInput(drawer.id) { detectDragGesturesAfterLongPress(onDragEnd = { settings() }, onDrag = { _, _ -> }) }
                                        .padding(start = 16.dp, top = 8.dp, bottom = 16.dp),
                                )
                            }
                            val tap = { app: AppId, bounds: IntRect? -> onEvent(LauncherEvent.AppClicked(app, bounds)) }
                            val menu = { app: AppId -> onEvent(LauncherEvent.ShowDialog(Dialog.DrawerAppMenu(drawer.id, app))) }
                            val reorder = { ids: List<AppId> -> onEvent(DrawerAppsEvent.Reorder(drawer.id, ids)) }
                            if (drawer.layout == DrawerLayout.ROWS) {
                                ReorderableColumn(apps.keys.toList(), tap, menu, reorder) { app, appGestures ->
                                    AppRow(apps.getValue(app), loadIcon, appGestures.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp))
                                }
                            } else {
                                ReorderableGrid(apps.keys.toList(), tap, menu, reorder) { app, cellGestures ->
                                    AppCell(apps.getValue(app), loadIcon, cellGestures)
                                }
                            }
                        }
                    }
                }
                Text(
                    "+ New drawer", color = LocalContentColor.current.copy(alpha = 0.7f), fontSize = 16.sp, style = textShadow,
                    modifier = Modifier
                        .clickable { onEvent(LauncherEvent.ShowDialog(Dialog.NewDrawer(null))) }
                        .padding(vertical = 12.dp),
                )
                // Lets the last drawer scroll clear of the fade.
                Spacer(Modifier.height(FADE))
            }
            }
        }
    }
}

private val FADE = 24.dp

/** Fades the bottom [height] of the content to transparent, so it disappears instead of being cut off. */
private fun Modifier.fadeBottom(height: androidx.compose.ui.unit.Dp) = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fade = height.toPx()
        drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - fade, endY = size.height), blendMode = BlendMode.DstIn)
    }
