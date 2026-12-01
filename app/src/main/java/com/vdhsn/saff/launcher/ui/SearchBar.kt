package com.vdhsn.saff.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SIcon
import com.vdhsn.saff.designsystem.atoms.SIconButton
import com.vdhsn.saff.designsystem.molecules.SSearchBar
import com.vdhsn.saff.designsystem.theme.Saffron
import kotlinx.coroutines.withTimeoutOrNull

/** Calls [onLongPress] when a press stays down and in place for the long-press timeout, anywhere on the element and its children; watches before the children and consumes nothing; a swipe doesn't count. */
private fun Modifier.longPressAnywhere(onLongPress: () -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(pass = PointerEventPass.Initial)
        val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            do {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.first()
            } while (change.pressed && (change.position - down.position).getDistance() <= viewConfiguration.touchSlop)
        }
        if (ended == null) onLongPress()
    }
}

/** The mic button; while listening it lights up and a disc behind the icon swells with the voice [level]. */
@Composable
private fun MicButton(onClick: () -> Unit, level: (() -> Float)?, flat: Boolean, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        SIconButton(painterResource(R.drawable.saffron_ic_mic), "Voice search", onClick, active = level != null, bare = flat)
        if (level != null) MicPulse(level)
    }
}

/** The disc behind the mic that grows with [level]; read only here and in its draw, so loudness updates skip the rest of the bar. */
@Composable
private fun MicPulse(level: () -> Float) {
    val pulse = animateFloatAsState(level(), tween(Saffron.motion.shortMillis))
    Box(
        Modifier.size(Saffron.sizes.iconSm).graphicsLayer { scaleX = 1f + pulse.value; scaleY = 1f + pulse.value }
            .background(Saffron.colors.accentGlow, Saffron.shapes.pill),
    )
}

/**
 * Search icon (a brain when [assistant]), then [middle] filling the width, then the add photo, new chat and mic buttons, each left out without its callback.
 * [level] reads the loudness while listening, else null; only the mic pulse reads it, so loudness changes redraw just that. A long press anywhere on the bar calls [onLongPress], when there is one. [flat] draws the see-through underlined style.
 */
@Composable
fun LauncherSearchBar(
    onLongPress: (() -> Unit)?,
    onMic: (() -> Unit)?,
    level: (() -> Float)?,
    modifier: Modifier = Modifier,
    assistant: Boolean = false,
    onNewChat: (() -> Unit)? = null,
    onAttach: (() -> Unit)? = null,
    flat: Boolean = false,
    middle: @Composable () -> Unit,
) = SSearchBar(
    if (onLongPress == null) modifier else modifier.longPressAnywhere(onLongPress),
    leading = { SIcon(painterResource(if (assistant) R.drawable.saffron_ic_brain else R.drawable.saffron_ic_search), if (assistant) "Assistant" else null) },
    trailing = {
        if (onAttach != null) SIconButton(painterResource(R.drawable.saffron_ic_add), "Add photo", onAttach, Modifier.padding(start = Saffron.spacing.xs), bare = flat)
        if (onNewChat != null) SIconButton(painterResource(R.drawable.saffron_ic_new_chat), "New chat", onNewChat, Modifier.padding(start = Saffron.spacing.xs), bare = flat)
        if (onMic != null) MicButton(onMic, level, flat, Modifier.padding(start = Saffron.spacing.xs))
    },
    flat = flat,
    middle = middle,
)
