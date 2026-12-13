package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.vdhsn.saff.designsystem.molecules.SHotBar
import com.vdhsn.saff.launcher.AppEntry
import com.vdhsn.saff.launcher.HOT_BAR_MAX
import com.vdhsn.saff.launcher.HotBarEvent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.zIndex
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.scrollFade
import com.vdhsn.saff.designsystem.molecules.SSwipeHint
import com.vdhsn.saff.designsystem.organisms.SDrawerSection
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.designsystem.theme.SaffronTheme
import com.vdhsn.saff.designsystem.tokens.SaffronColors
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.Dialog
import com.vdhsn.saff.launcher.DrawerAppsEvent
import com.vdhsn.saff.launcher.DrawerLayout
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.Swipe
import com.vdhsn.saff.launcher.classifySwipe
import com.vdhsn.saff.launcher.SwipeTrack
import com.vdhsn.saff.launcher.drawerTapEvent
import com.vdhsn.saff.launcher.labelLaunchesQuickApp
import com.vdhsn.saff.launcher.trackSwipe
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.positionChange
import java.time.LocalDateTime
import com.vdhsn.saff.launcher.installedApps
import com.vdhsn.saff.launcher.hotBarApps
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM")

/** Time and date; the only part of home that reads the clock, so a minute tick recomposes just this. */
@Composable
private fun Clock(now: () -> LocalDateTime?, onEvent: (LauncherEvent) -> Unit) {
    now()?.let {
        SText(it.format(timeFormat), Modifier.clickable { onEvent(LauncherEvent.ClockClicked) }, style = Saffron.typography.display)
        SText(it.format(dateFormat), Modifier.clickable { onEvent(LauncherEvent.DateClicked) })
    }
}

/** Text straight on the wallpaper turns dark when the wallpaper is light. */
@Composable
private fun OnWallpaper(darkText: Boolean, content: @Composable () -> Unit) =
    SaffronTheme(colors = SaffronColors().let { if (darkText) it.onLightWallpaper() else it }, content = content)

@Composable
fun HomeScreen(state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?, now: () -> LocalDateTime? = { state.now }) {
    val scrollState = rememberScrollState()
    val sizes = Saffron.sizes
    val onSwipe: (Swipe) -> Unit = { when (it) { Swipe.Up -> onEvent(LauncherEvent.OpenAppsSearch); Swipe.Down -> onEvent(LauncherEvent.OpenAssistant()); else -> Unit } }
    val openOnPull = rememberOverscrollSwipe(onSwipe)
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
                        onSwipe(classifySwipe(dx, dy, tracker.calculateVelocity().y, sizes.swipeDistance.toPx(), sizes.swipeSpeed.toPx()))
                    },
                ) { change, amount ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    dx += amount.x
                    dy += amount.y
                }
            }
            .systemBarsPadding()
            .padding(Saffron.spacing.xl),
    ) {
        // Above the drawers, which scroll underneath it, so the bar always takes its own taps.
        Column(Modifier.align(Alignment.BottomCenter).zIndex(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!state.allAppsSeen) OnWallpaper(state.darkText) { SSwipeHint("Swipe up for all apps") }
            // Swipes on the bar reach the home gesture above; only taps are handled here.
            LauncherSearchBar(
                { onEvent(LauncherEvent.SearchSettingsRequested) }, { onEvent(LauncherEvent.MicClicked()) }.takeIf { state.voiceAvailable && state.device.canRecord }, null,
                Modifier.pointerInput(Unit) { detectTapGestures(onTap = { onEvent(LauncherEvent.OpenSearch()) }) },
            ) { SText("Search", color = Saffron.colors.textTertiary) }
        }
        // Stops above the search bar: drawers scroll up to it and fade out there instead of passing under it.
        OnWallpaper(state.darkText) {
        Column(Modifier.padding(bottom = sizes.searchBarHeight + Saffron.spacing.sm)) {
            Clock(now, onEvent)
            Spacer(Modifier.height(Saffron.spacing.md))
            val byUse = state.settings.hotBarMostUsed
            val hotApps = remember(state.apps, state.settings.hotBar, byUse, state.settings.halfLife, state.recents, state.recentsAt) {
                hotBarApps(state.apps, state.recents, state.recentsAt, state.settings)
            }
            SHotBar(
                hotApps.size, !byUse && state.settings.hotBarAdd && state.settings.hotBar.size < HOT_BAR_MAX, { onEvent(LauncherEvent.ShowDialog(Dialog.HotBarPicker)) },
            ) {
                ReorderableGrid(
                    hotApps.map { it.id },
                    onTap = { id, bounds -> onEvent(LauncherEvent.AppClicked(id, bounds)) },
                    onMenu = { onEvent(LauncherEvent.ShowDialog(Dialog.HotBarMenu(it))) },
                    onReorder = { onEvent(HotBarEvent.Reorder(it)) },
                    reorderable = !byUse,
                    showLabels = false,
                    columns = hotApps.size,
                ) { id, gestures -> AppCell(hotApps.first { it.id == id }, loadIcon, gestures, showLabel = false) }
            }
            Spacer(Modifier.height(Saffron.spacing.lg))
            val autoScroll = remember { AutoScroll(scrollState) }
            CompositionLocalProvider(LocalAutoScroll provides autoScroll) {
            Column(Modifier.fillMaxWidth().scrollFade(scrollState).onGloballyPositioned { autoScroll.viewport = it.boundsInWindow() }.verticalScroll(scrollState)) {
                val byId = remember(state.apps) { state.apps.associateBy { it.id } }
                ReorderableColumn(
                    keys = state.drawers.map { it.id },
                    onTap = { id, bounds -> onEvent(drawerTapEvent(state, id, byId.keys, bounds, onLabel = false)) },
                    onMenu = { onEvent(LauncherEvent.OpenSettings(it)) },
                    onReorder = { onEvent(LauncherEvent.DrawersReordered(it)) },
                ) { id, gestures ->
                    val drawer = state.drawers.first { it.id == id }
                    val apps = installedApps(drawer, byId).associateBy { it.id }
                    val settings = { onEvent(LauncherEvent.OpenSettings(drawer.id)) }
                    // The whole drawer, label and content, reacts to touch; apps inside handle their own presses first.
                    SDrawerSection(
                        drawer.label, drawer.pinned || drawer.id == state.expandedDrawer, apps.isEmpty() && drawer.widgets.isEmpty(),
                        // A horizontal swipe expands the drawer like a tap without a quick app; vertical drags stay with the list and the reorder.
                        // Nothing is consumed until the swipe is clearly horizontal and long enough, and a press held past the long-press timeout is a reorder.
                        gestures.pointerInput(drawer.id) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var track = SwipeTrack()
                                while (!track.ended) {
                                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                    val delta = change.positionChange()
                                    track = trackSwipe(
                                        track, delta.x, delta.y, change.uptimeMillis - down.uptimeMillis, change.isConsumed, !change.pressed,
                                        viewConfiguration.touchSlop, sizes.swipeDistance.toPx(), viewConfiguration.longPressTimeoutMillis,
                                    )
                                    if (track.claimed) change.consume()
                                    if (track.fire) onEvent(LauncherEvent.DrawerClicked(drawer.id))
                                }
                            }
                        },
                        Modifier
                            .pointerInput(drawer.id) { detectTapGestures(onLongPress = {}, onTap = { settings() }) }
                            .pointerInput(drawer.id) { detectDragGesturesAfterLongPress(onDragEnd = { settings() }, onDrag = { _, _ -> }) },
                        // Only on open drawers: a closed drawer's whole-section tap already launches the quick app with its bounds.
                        onLabelTap = if (labelLaunchesQuickApp(state, drawer.id, byId.keys)) { bounds -> onEvent(drawerTapEvent(state, drawer.id, byId.keys, bounds.roundToIntRect(), onLabel = true)) } else null,
                        labelTapDescription = "Open quick app",
                    ) {
                        val widgets: @Composable () -> Unit = { drawer.widgets.forEach { key(it.id) { WidgetView(it.id, it.rows) } } }
                        if (drawer.widgetsAbove) widgets()
                        val tap = { app: AppId, bounds: IntRect? -> onEvent(LauncherEvent.AppClicked(app, bounds)) }
                        val menu = { app: AppId -> onEvent(LauncherEvent.ShowDialog(Dialog.DrawerAppMenu(drawer.id, app))) }
                        val reorder = { ids: List<AppId> -> onEvent(DrawerAppsEvent.Reorder(drawer.id, ids)) }
                        if (drawer.layout == DrawerLayout.ROWS) {
                            ReorderableColumn(apps.keys.toList(), tap, menu, reorder) { app, appGestures ->
                                AppRow(apps.getValue(app), loadIcon, appGestures.fillMaxWidth().padding(start = Saffron.spacing.lg, top = Saffron.spacing.sm, bottom = Saffron.spacing.sm), drawer.showLabels)
                            }
                        } else {
                            ReorderableGrid(apps.keys.toList(), tap, menu, reorder, drawer.showLabels) { app, cellGestures ->
                                AppCell(apps.getValue(app), loadIcon, cellGestures, drawer.showLabels)
                            }
                        }
                        if (!drawer.widgetsAbove) widgets()
                    }
                }
                SText(
                    "+ New drawer",
                    Modifier.clickable { onEvent(LauncherEvent.ShowDialog(Dialog.NewDrawer(null))) }.padding(vertical = Saffron.spacing.md),
                    style = Saffron.typography.label, color = Saffron.colors.textSecondary,
                )
                // Lets the last drawer scroll clear of the fade.
                Spacer(Modifier.height(Saffron.effects.scrollFade))
            }
            }
        }
        }
    }
}
