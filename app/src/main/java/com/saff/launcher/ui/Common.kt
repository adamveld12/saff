package com.saff.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saff.launcher.AppEntry
import com.saff.launcher.AppId
import com.saff.launcher.ICON_DP

/** Icon + name row; the caller supplies gestures and padding through [modifier]. */
@Composable
fun AppRow(app: AppEntry, loadIcon: suspend (AppId) -> ImageBitmap?, modifier: Modifier = Modifier) {
    val icon = produceState<ImageBitmap?>(null, app.id) { value = loadIcon(app.id) }.value
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Image(icon, null, Modifier.size(ICON_DP.dp)) else Spacer(Modifier.size(ICON_DP.dp))
        Text(app.label, color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(start = 16.dp))
    }
}
