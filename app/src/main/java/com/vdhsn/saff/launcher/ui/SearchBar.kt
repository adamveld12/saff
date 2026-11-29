package com.vdhsn.saff.launcher.ui

import com.vdhsn.saff.designsystem.tokens.SaffronSizes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vdhsn.saff.designsystem.R

val SEARCH_BAR_HEIGHT = SaffronSizes().searchBarHeight

/** Calls [onLongPress] when a press stays down for the long-press timeout, anywhere on the element and its children; watches before the children and consumes nothing. */
private fun Modifier.longPressAnywhere(onLongPress: () -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(pass = PointerEventPass.Initial)
        if (withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation(PointerEventPass.Initial) } == null) onLongPress()
    }
}

/** Translucent pill in the current content color, so it blends with the wallpaper; a long press anywhere on it calls [onLongPress]. */
@Composable
fun SearchPill(modifier: Modifier, onLongPress: () -> Unit, content: @Composable RowScope.() -> Unit) =
    Row(
        modifier.longPressAnywhere(onLongPress).fillMaxWidth().height(SEARCH_BAR_HEIGHT).background(LocalContentColor.current.copy(alpha = 0.18f), CircleShape).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )

/** Search icon (a brain when [assistant]), then [middle] filling the width, then the new chat and mic buttons, each left out without its callback. [level] reads the loudness while listening, else null; only the pulse reads it, so loudness changes redraw just that. */
@Composable
fun RowScope.SearchBarContents(onMic: (() -> Unit)?, level: (() -> Float)?, assistant: Boolean = false, onNewChat: (() -> Unit)? = null, middle: @Composable () -> Unit) {
    if (assistant) Icon(painterResource(R.drawable.saffron_ic_brain), "Assistant", Modifier.size(24.dp)) else Text("⌕", fontSize = 24.sp, style = textShadow)
    Box(Modifier.weight(1f).padding(start = 12.dp)) { middle() }
    if (onNewChat != null) Box(Modifier.padding(start = 4.dp).clickable(onClick = onNewChat).padding(8.dp)) {
        Icon(painterResource(R.drawable.saffron_ic_new_chat), "New chat", Modifier.size(22.dp))
    }
    if (onMic != null) {
        Box(Modifier.padding(start = 4.dp).clickable(onClick = onMic).padding(8.dp), contentAlignment = Alignment.Center) {
            if (level != null) MicPulse(level)
            Icon(painterResource(R.drawable.saffron_ic_mic), "Voice search", Modifier.size(22.dp))
        }
    }
}

/** The circle behind the mic that grows with [level]; read only here and in its draw, so loudness updates skip the rest of the bar. */
@Composable
private fun MicPulse(level: () -> Float) {
    val pulse = animateFloatAsState(level(), tween(120))
    Box(
        Modifier.size(22.dp).graphicsLayer { scaleX = 1f + pulse.value; scaleY = 1f + pulse.value }
            .background(LocalContentColor.current.copy(alpha = 0.25f), CircleShape),
    )
}
