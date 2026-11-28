package com.saff.launcher.ui

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saff.launcher.LauncherEvent
import com.saff.launcher.LauncherState
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM")

@Composable
fun HomeScreen(state: LauncherState, onEvent: (LauncherEvent) -> Unit) {
    var drag by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = { if (drag < -150f) onEvent(LauncherEvent.OpenAllApps) },
                ) { _, delta -> drag += delta }
            }
            .systemBarsPadding()
            .padding(24.dp),
    ) {
        Column {
            state.now?.let {
                Text(it.format(timeFormat), color = Color.White, fontSize = 48.sp)
                Text(it.format(dateFormat), color = Color.White, fontSize = 18.sp)
            }
            // Drawers go here (step 2).
        }
    }
}
