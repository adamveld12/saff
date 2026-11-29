package com.vdhsn.saff.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.zIndex
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.dropIndex
import com.vdhsn.saff.launcher.edgeScroll
import com.vdhsn.saff.launcher.moved
import com.vdhsn.saff.launcher.shiftOf

/**
 * Column whose items can be tapped, long-pressed and dragged to reorder. Other items shift to make
 * room while dragging and the surrounding [LocalAutoScroll] scrolls near its edges. Releasing a long
 * press without moving to another slot calls [onMenu]. [item] must apply the gesture modifier it is
 * given to the part of the item that reacts to touch.
 */
@Composable
fun <K : Any> ReorderableColumn(
    keys: List<K>,
    onTap: (K, IntRect?) -> Unit,
    onMenu: (K) -> Unit,
    onReorder: (List<K>) -> Unit,
    item: @Composable (K, Modifier) -> Unit,
) {
    val heights = remember { mutableStateMapOf<K, Int>() }
    val coordsByKey = remember { HashMap<K, LayoutCoordinates>() }
    var dragged by remember { mutableStateOf<K?>(null) }
    var dy by remember { mutableFloatStateOf(0f) }
    val currentKeys by rememberUpdatedState(keys)
    val tap by rememberUpdatedState(onTap)
    val menu by rememberUpdatedState(onMenu)
    val reorder by rememberUpdatedState(onReorder)
    val haptic = LocalHapticFeedback.current
    val autoScroll = LocalAutoScroll.current
    val density = LocalDensity.current
    val tokens = Saffron.sizes
    LaunchedEffect(dragged) {
        val key = dragged ?: return@LaunchedEffect
        val zone = with(density) { tokens.dragEdgeZone.toPx() }
        val maxSpeed = with(density) { tokens.dragEdgeSpeed.toPx() }
        while (true) {
            withFrameNanos { }
            val bounds = coordsByKey[key]?.takeIf { it.isAttached }?.boundsInWindow()
            if (autoScroll == null || bounds == null) continue
            val speed = edgeScroll(bounds.top, bounds.bottom, autoScroll.viewport.top, autoScroll.viewport.bottom, zone, maxSpeed)
            // The item stays under the finger: scrolling moves its layout, so the drag offset compensates.
            if (speed != 0f) dy += autoScroll.state.scrollBy(speed)
        }
    }
    val from = dragged?.let { keys.indexOf(it) } ?: -1
    val sizes = keys.map { heights[it] ?: 0 }
    // Read through derived state, so the column recomposes when the drop slot changes, not on every pixel of the drag.
    val to by remember(sizes, from) { derivedStateOf { if (from >= 0) dropIndex(sizes, from, dy) else -1 } }
    Column {
        keys.forEachIndexed { index, itemKey ->
            key(itemKey) {
                val gestures = Modifier
                    .onGloballyPositioned { coordsByKey[itemKey] = it }
                    .pointerInput(itemKey) {
                        detectTapGestures(
                            onLongPress = {},
                            onTap = { tap(itemKey, coordsByKey[itemKey]?.takeIf { it.isAttached }?.boundsInWindow()?.roundToIntRect()) },
                        )
                    }
                    .pointerInput(itemKey) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                dragged = itemKey
                                dy = 0f
                            },
                            onDrag = { change, amount -> change.consume(); dy += amount.y },
                            onDragEnd = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val start = currentKeys.indexOf(itemKey)
                                val end = dropIndex(currentKeys.map { heights[it] ?: 0 }, start, dy)
                                if (end == start) menu(itemKey) else reorder(moved(currentKeys, start, end))
                                dragged = null
                                dy = 0f
                            },
                            onDragCancel = { dragged = null; dy = 0f },
                        )
                    }
                val isDragged = dragged == itemKey
                val shift by animateFloatAsState(
                    if (from >= 0 && !isDragged) shiftOf(sizes, from, to, index).toFloat() else 0f,
                )
                Box(
                    Modifier
                        .onSizeChanged { heights[itemKey] = it.height }
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer { translationY = if (isDragged) dy else shift },
                ) { item(itemKey, gestures) }
            }
        }
    }
}
