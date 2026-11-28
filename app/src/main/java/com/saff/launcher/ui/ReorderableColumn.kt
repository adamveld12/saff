package com.saff.launcher.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.zIndex
import com.saff.launcher.dropIndex
import com.saff.launcher.moved

/**
 * Column whose items can be tapped, long-pressed and dragged to reorder. Releasing a long press
 * without moving to another slot calls [onMenu]. [item] must apply the gesture modifier it is given
 * to the part of the item that reacts to touch.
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
    var dragged by remember { mutableStateOf<K?>(null) }
    var dy by remember { mutableFloatStateOf(0f) }
    val currentKeys by rememberUpdatedState(keys)
    val tap by rememberUpdatedState(onTap)
    val menu by rememberUpdatedState(onMenu)
    val reorder by rememberUpdatedState(onReorder)
    Column {
        for (itemKey in keys) key(itemKey) {
            var coords: LayoutCoordinates? = null
            val gestures = Modifier
                .onGloballyPositioned { coords = it }
                .pointerInput(itemKey) {
                    detectTapGestures(
                        onLongPress = {},
                        onTap = { tap(itemKey, coords?.takeIf { it.isAttached }?.boundsInWindow()?.roundToIntRect()) },
                    )
                }
                .pointerInput(itemKey) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { dragged = itemKey; dy = 0f },
                        onDrag = { change, amount -> change.consume(); dy += amount.y },
                        onDragEnd = {
                            val from = currentKeys.indexOf(itemKey)
                            val to = dropIndex(currentKeys.map { heights[it] ?: 0 }, from, dy)
                            if (to == from) menu(itemKey) else reorder(moved(currentKeys, from, to))
                            dragged = null
                            dy = 0f
                        },
                        onDragCancel = { dragged = null; dy = 0f },
                    )
                }
            Box(
                Modifier
                    .onSizeChanged { heights[itemKey] = it.height }
                    .zIndex(if (dragged == itemKey) 1f else 0f)
                    .graphicsLayer { translationY = if (dragged == itemKey) dy else 0f },
            ) { item(itemKey, gestures) }
        }
    }
}
