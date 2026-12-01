package com.vdhsn.saff.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.zIndex
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.edgeScroll
import com.vdhsn.saff.launcher.gridDropIndex
import com.vdhsn.saff.launcher.moved
import com.vdhsn.saff.launcher.slotAfter
import kotlin.math.roundToInt

/** Grid counterpart of [ReorderableColumn]: adaptive columns of about `Saffron.sizes.gridCellWidth` that wrap, or exactly [columns] when given; same gestures. */
@Composable
fun <K : Any> ReorderableGrid(
    keys: List<K>,
    onTap: (K, IntRect?) -> Unit,
    onMenu: (K) -> Unit,
    onReorder: (List<K>) -> Unit,
    showLabels: Boolean = true,
    columns: Int? = null,
    reorderable: Boolean = true,
    item: @Composable (K, Modifier) -> Unit,
) {
    val coordsByKey = remember { HashMap<K, LayoutCoordinates>() }
    var dragged by remember { mutableStateOf<K?>(null) }
    var dx by remember { mutableFloatStateOf(0f) }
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
            if (speed != 0f) dy += autoScroll.state.scrollBy(speed)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cellHeight = appCellHeight(showLabels)
        val cols = columns ?: maxOf(1, (maxWidth / tokens.gridCellWidth).toInt())
        val cellW = maxWidth / cols
        val cellWPx = with(density) { cellW.toPx() }
        val cellHPx = with(density) { cellHeight.toPx() }
        fun slot(index: Int) = IntOffset((index % cols * cellWPx).roundToInt(), (index / cols * cellHPx).roundToInt())
        val from = dragged?.let { keys.indexOf(it) } ?: -1
        // Read through derived state, so the grid recomposes when the drop slot changes, not on every pixel of the drag.
        val to by remember(cols, cellWPx, cellHPx, keys.size, from) { derivedStateOf { if (from >= 0) gridDropIndex(cols, cellWPx, cellHPx, keys.size, from, dx, dy) else -1 } }
        Box(Modifier.fillMaxWidth().height(cellHeight * ((keys.size + cols - 1) / cols))) {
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
                                    dx = 0f
                                    dy = 0f
                                },
                                onDrag = { change, amount -> change.consume(); if (reorderable) { dx += amount.x; dy += amount.y } },
                                onDragEnd = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val start = currentKeys.indexOf(itemKey)
                                    val end = gridDropIndex(cols, cellWPx, cellHPx, currentKeys.size, start, dx, dy)
                                    if (end == start) menu(itemKey) else reorder(moved(currentKeys, start, end))
                                    dragged = null
                                    dx = 0f
                                    dy = 0f
                                },
                                onDragCancel = { dragged = null; dx = 0f; dy = 0f },
                            )
                        }
                    val isDragged = dragged == itemKey
                    val target = slot(if (from >= 0 && !isDragged) slotAfter(from, to, index) else index)
                    val own = slot(index)
                    val shiftX by animateFloatAsState((target.x - own.x).toFloat())
                    val shiftY by animateFloatAsState((target.y - own.y).toFloat())
                    Box(
                        Modifier
                            .size(cellW, cellHeight)
                            .offset { own }
                            .zIndex(if (isDragged) 1f else 0f)
                            .graphicsLayer {
                                translationX = if (isDragged) dx else shiftX
                                translationY = if (isDragged) dy else shiftY
                            },
                    ) { item(itemKey, gestures) }
                }
            }
        }
    }
}
