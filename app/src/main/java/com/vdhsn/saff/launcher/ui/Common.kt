package com.vdhsn.saff.launcher.ui

import com.vdhsn.saff.designsystem.tokens.SaffronEffects
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import com.vdhsn.saff.launcher.Swipe
import com.vdhsn.saff.launcher.classifySwipe
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vdhsn.saff.launcher.AppEntry
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.ICON_DP

/** Soft shadow that keeps text readable over any wallpaper. */
val textShadow = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 2f), 6f))

/** Icons already loaded, read synchronously so a cached icon shows in the first frame instead of popping in. */
val LocalCachedIcon = staticCompositionLocalOf<(AppId) -> ImageBitmap?> { { null } }

/** The app's icon: the cached one at once if there is one, otherwise loaded and shown when ready. */
@Composable
private fun rememberIcon(id: AppId, loadIcon: suspend (AppId) -> ImageBitmap?): ImageBitmap? {
    val cached = LocalCachedIcon.current
    // Keyed on the app, so a slot reused for another app starts over instead of keeping the old icon.
    return key(id) { produceState(cached(id), id) { if (value == null) value = loadIcon(id) }.value }
}

/** Icon + name row; the caller supplies gestures and padding through [modifier]. */
@Composable
fun AppRow(app: AppEntry, loadIcon: suspend (AppId) -> ImageBitmap?, modifier: Modifier = Modifier, showLabel: Boolean = true) {
    val icon = rememberIcon(app.id, loadIcon)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Image(icon, null, Modifier.size(ICON_DP.dp)) else Spacer(Modifier.size(ICON_DP.dp))
        if (showLabel) Text(app.label, fontSize = 18.sp, style = textShadow, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 16.dp))
    }
}

/** The scrollable area that drags near its edges should scroll; [viewport] is in window coordinates. */
class AutoScroll(val state: ScrollState, var viewport: Rect = Rect.Zero)

val LocalAutoScroll = compositionLocalOf<AutoScroll?> { null }

/** Reports a swipe made of scroll the child could not consume (list at its edge, or not scrollable). */
@Composable
fun rememberOverscrollSwipe(onSwipe: (Swipe) -> Unit): NestedScrollConnection {
    val density = LocalDensity.current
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
                swipe(if (scrolled) Swipe.None else with(density) { classifySwipe(0f, pulled, available.y, 100.dp.toPx(), 800.dp.toPx()) })
                pulled = 0f
                scrolled = false
                return Velocity.Zero
            }
        }
    }
}

private val CELL_LABEL_SIZE = 12.sp
private val CELL_LABEL_LINE = 14.sp

/** Height of an [AppCell]: icon plus two label lines (none without labels), so it grows with the system font scale and all cells match. */
@Composable
fun appCellHeight(showLabel: Boolean = true): Dp = with(LocalDensity.current) { (12.dp + ICON_DP.dp + if (showLabel) CELL_LABEL_LINE.toDp() * 2 else 0.dp) }

/** Distance from the grid's outer edge to the first (and last) column's icon, which is centred in a cell of width / [cols]. */
fun iconInset(width: Dp, cols: Int): Dp = (width / cols - ICON_DP.dp) / 2

/** Icon with its name below, up to two lines; the caller supplies gestures and size through [modifier]. */
@Composable
fun AppCell(app: AppEntry, loadIcon: suspend (AppId) -> ImageBitmap?, modifier: Modifier = Modifier, showLabel: Boolean = true) {
    val icon = rememberIcon(app.id, loadIcon)
    Column(modifier.fillMaxSize().padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (icon != null) Image(icon, null, Modifier.size(ICON_DP.dp)) else Spacer(Modifier.size(ICON_DP.dp))
        if (showLabel) Text(app.label, style = textShadow, fontSize = CELL_LABEL_SIZE, lineHeight = CELL_LABEL_LINE, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Back button pinned above a settings page's scrolling content. */
@Composable
fun BackButton(color: Color, onBack: () -> Unit) =
    Text("‹ Back", color = color, fontSize = 16.sp, modifier = Modifier.clickable(onClick = onBack).padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 16.dp))

/** A settings section label: the full content color (no dimming), underlined, a step above body text. */
@Composable
fun SectionHeader(text: String) =
    Text(text, color = LocalContentColor.current, fontSize = 16.sp, textDecoration = TextDecoration.Underline, modifier = Modifier.padding(top = 16.dp))

/** How far a scrolling list fades out at an edge it can still scroll past. */
val SCROLL_FADE = SaffronEffects().scrollFade

/**
 * Fades the content to transparent over [SCROLL_FADE] at each edge it can scroll past, so it disappears there instead of being cut off.
 * An edge at the start or end of the content stays sharp.
 */
fun Modifier.scrollFade(state: ScrollableState) = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fade = SCROLL_FADE.toPx().coerceAtMost(size.height / 2)
        if (state.canScrollBackward) drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = fade), blendMode = BlendMode.DstIn)
        if (state.canScrollForward) drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - fade, endY = size.height), blendMode = BlendMode.DstIn)
    }
