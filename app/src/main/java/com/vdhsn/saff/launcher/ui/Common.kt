package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import com.vdhsn.saff.launcher.PhotoRequester
import com.vdhsn.saff.launcher.Swipe
import com.vdhsn.saff.launcher.WidgetHostService
import com.vdhsn.saff.launcher.classifySwipe
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.designsystem.theme.Saffron

/** Opens the camera or gallery for a chat photo; set by the activity. */
val LocalPhotoRequester = staticCompositionLocalOf<PhotoRequester> { object : PhotoRequester { override fun camera() = Unit; override fun gallery() = Unit } }

/** Icons already loaded, read synchronously so a cached icon shows in the first frame instead of popping in. */
val LocalCachedIcon = staticCompositionLocalOf<(AppId) -> ImageBitmap?> { { null } }

/** Makes and sizes the host views of widgets; their updates arrive while the activity is started. */
val LocalWidgetHost = staticCompositionLocalOf<WidgetHostService> { error("No widget host provided") }

/** The scrollable area that drags near its edges should scroll; [viewport] is in window coordinates. */
class AutoScroll(val state: ScrollState, var viewport: Rect = Rect.Zero)

val LocalAutoScroll = compositionLocalOf<AutoScroll?> { null }

/** Reports a swipe made of scroll the child could not consume (list at its edge, or not scrollable). */
@Composable
fun rememberOverscrollSwipe(onSwipe: (Swipe) -> Unit): NestedScrollConnection {
    val density = LocalDensity.current
    val sizes = Saffron.sizes
    val swipe by rememberUpdatedState(onSwipe)
    return remember {
        object : NestedScrollConnection {
            var pulled = 0f
            // The list itself scrolled during this gesture (or its fling): not a new swipe from the edge.
            var scrolled = false
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y != 0f) scrolled = true
                pulled = if (consumed.y != 0f) 0f else pulled + available.y
                return Offset.Zero
            }
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                swipe(if (scrolled) Swipe.None else with(density) { classifySwipe(0f, pulled, available.y, sizes.swipeDistance.toPx(), sizes.swipeSpeed.toPx()) })
                pulled = 0f
                scrolled = false
                return Velocity.Zero
            }
        }
    }
}
