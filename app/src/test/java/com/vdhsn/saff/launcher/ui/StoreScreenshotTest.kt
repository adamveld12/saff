package com.vdhsn.saff.launcher.ui

import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.vdhsn.saff.designsystem.theme.SaffronTheme
import com.vdhsn.saff.launcher.AppEntry
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.ChatMessage
import com.vdhsn.saff.launcher.ChatState
import com.vdhsn.saff.launcher.DrawerContent
import com.vdhsn.saff.launcher.DrawerLayout
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.SearchTab
import com.vdhsn.saff.launcher.ToolCall
import java.time.LocalDateTime
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Raw phone screens for the Play Store listing; branding/play-store frames them. Stand-in apps and icons, no third-party marks. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class StoreScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val names = listOf(
        "Mail" to 0xFF4A8CFF, "Calendar" to 0xFFFF6B5A, "Docs" to 0xFF3BB273, "Chat" to 0xFF9B5CFF,
        "Camera" to 0xFF2E3440, "Photos" to 0xFFFFB238, "Maps" to 0xFF34C3A0, "Music" to 0xFFE8452A,
        "Podcasts" to 0xFFB05CE0, "News" to 0xFFFF4F7B, "Notes" to 0xFFF2C94C, "Fitness" to 0xFF20B2E8,
    )
    private val apps = names.map { (n, _) -> AppEntry(AppId(ComponentName("demo.${n.lowercase().replace(' ', '.')}", "Main"), 0), n) }
    private val icons = apps.zip(names).associate { (app, n) -> app.id to standIn(Color(n.second)) }

    private fun standIn(color: Color) = ImageBitmap(144, 144).also {
        val c = Canvas(it)
        c.drawRoundRect(0f, 0f, 144f, 144f, 40f, 40f, Paint().apply { this.color = color })
        c.drawCircle(Offset(72f, 72f), 30f, Paint().apply { this.color = Color.White.copy(alpha = 0.9f) })
    }

    private fun ids(vararg n: String) = n.map { name -> apps.first { it.label == name }.id }
    private val drawers = listOf(
        DrawerContent(1, "Work", ids("Mail", "Calendar", "Docs", "Chat"), DrawerLayout.COLUMNS, pinned = true),
        DrawerContent(2, "Media", ids("Camera", "Photos", "Music", "Podcasts"), DrawerLayout.ROWS, pinned = true),
        DrawerContent(3, "Daily", ids("Maps", "News", "Notes", "Fitness"), DrawerLayout.COLUMNS, pinned = true),
    )
    private val state = LauncherState(collator = compareBy { it.toString() }, apps = apps, drawers = drawers, now = LocalDateTime.of(2026, 12, 9, 9, 41))
    private val load: suspend (AppId) -> ImageBitmap? = { icons[it] }

    private fun capture(name: String, content: @Composable () -> Unit) {
        rule.setContent {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF0B1F38), Color(0xFF3C1A7B), Color(0xFF6B37A5))))) { SaffronTheme(content = content) }
        }
        rule.onRoot().captureRoboImage("../branding/play-store/raw/$name.png")
    }

    @Test fun home() = capture("1-home") { HomeScreen(state, {}, load) }

    @Test fun drawer() = capture("2-drawer") { HomeScreen(state.copy(drawers = drawers.map { it.copy(pinned = false) }, expandedDrawer = 2), {}, load) }

    @Test fun customize() = capture("3-customize") {
        SaffronTheme { DrawerSettingsScreen(drawers[0], state.copy(settingsDrawer = 1, settingsLabel = "Work"), {}, load) }
    }

    @Test fun assistant() = capture("4-assistant") {
        val add = { app: String -> ChatMessage(false, "", ToolCall("add_app_to_drawer", mapOf("drawer" to "Work", "app" to app), "Added $app to the Work drawer.")) }
        SaffronTheme {
            AssistantChat(ChatState(messages = listOf(ChatMessage(true, "Put Mail, Calendar and Docs in my Work drawer")) + listOf("Mail", "Calendar", "Docs").map(add) + ChatMessage(false, "Done, all three are in your Work drawer.")), {})
        }
    }

    @Test fun search() = capture("5-search") {
        SaffronTheme { SearchScreen(state.copy(searchOpen = true, searchFocus = false, query = "m", searchTab = SearchTab.Apps), {}, load, java.time.ZoneOffset.UTC) }
    }
}
