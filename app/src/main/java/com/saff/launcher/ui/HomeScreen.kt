package com.saff.launcher.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saff.launcher.LauncherEvent
import com.saff.launcher.LauncherState
import com.saff.launcher.Swipe
import com.saff.launcher.classifySwipe
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM")

@Composable
fun HomeScreen(state: LauncherState, onEvent: (LauncherEvent) -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                var dx = 0f
                var dy = 0f
                detectDragGestures(
                    onDragStart = { tracker.resetTracking(); dx = 0f; dy = 0f },
                    onDragEnd = {
                        val swipe = classifySwipe(dx, dy, tracker.calculateVelocity().y, 100.dp.toPx(), 800.dp.toPx())
                        if (swipe == Swipe.Up) onEvent(LauncherEvent.OpenAllApps)
                    },
                ) { change, amount ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    dx += amount.x
                    dy += amount.y
                }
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
