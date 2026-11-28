package com.saff.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.saff.launcher.LauncherEvent

@Composable
fun AllAppsScreen(
    apps: List<AppEntry>,
    onEvent: (LauncherEvent) -> Unit,
    loadIcon: suspend (AppId) -> ImageBitmap?,
) {
    LazyColumn(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        items(apps, key = { it.id.toString() }) { app ->
            val icon = produceState<ImageBitmap?>(null, app.id) { value = loadIcon(app.id) }.value
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onEvent(LauncherEvent.AppClicked(app.id)) }
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) Image(icon, null, Modifier.size(40.dp)) else Spacer(Modifier.size(40.dp))
                Text(app.label, color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(start = 16.dp))
            }
        }
    }
}
