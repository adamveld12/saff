package com.saff.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saff.launcher.R

val SEARCH_BAR_HEIGHT = 56.dp

/** Translucent pill in the current content color, so it blends with the wallpaper. */
@Composable
fun SearchPill(modifier: Modifier, content: @Composable RowScope.() -> Unit) =
    Row(
        modifier.fillMaxWidth().height(SEARCH_BAR_HEIGHT).background(LocalContentColor.current.copy(alpha = 0.18f), CircleShape).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )

/** Search icon, then [middle] filling the width, then the mic and web buttons; no web button without [onWeb]. */
@Composable
fun RowScope.SearchBarContents(onWeb: (() -> Unit)?, middle: @Composable () -> Unit) {
    Text("⌕", fontSize = 24.sp, style = textShadow)
    Box(Modifier.weight(1f).padding(start = 12.dp)) { middle() }
    Icon(painterResource(R.drawable.ic_mic), null, Modifier.padding(start = 12.dp).size(22.dp))
    if (onWeb != null) Icon(painterResource(R.drawable.ic_web), "Search the web", Modifier.padding(start = 4.dp).clickable(onClick = onWeb).padding(8.dp).size(22.dp))
}
