package com.vdhsn.saff.launcher.ui

import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.vdhsn.saff.launcher.ModelStatus
import com.vdhsn.saff.launcher.ToolCall
import java.time.LocalDateTime
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val apps = (1..8).map { AppEntry(AppId(ComponentName("pkg$it", "Main"), 0), "App $it") }
    private fun state(drawers: List<DrawerContent>, expanded: Long? = null) = LauncherState(
        collator = compareBy { it.toString() }, apps = apps, drawers = drawers, expandedDrawer = expanded,
        now = LocalDateTime.of(2026, 11, 29, 9, 41),
    )
    private fun drawer(id: Long, layout: DrawerLayout, pinned: Boolean = true) =
        DrawerContent(id, "Drawer $id", apps.map { it.id }, layout, pinned)

    @Composable
    private fun Backdrop(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1B3A6B), Color(0xFF8A3D6E))))) {
        CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        rule.setContent { Backdrop(content) }
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test fun homeOverflow() = capture("home-overflow") {
        HomeScreen(state((1L..6L).map { drawer(it, if (it % 2 == 0L) DrawerLayout.ROWS else DrawerLayout.COLUMNS) }), {}, { null })
    }

    @Test fun homeFew() = capture("home-few") {
        HomeScreen(state(listOf(drawer(1, DrawerLayout.COLUMNS), drawer(2, DrawerLayout.ROWS, pinned = false)), expanded = null), {}, { null })
    }

    private val icon = ImageBitmap(96, 96).also { Canvas(it).drawCircle(Offset(48f, 48f), 44f, Paint().apply { color = Color(0xFFFFC857) }) }

    @Test fun homeLabels() = capture("home-labels") {
        HomeScreen(state(listOf(drawer(1, DrawerLayout.COLUMNS).copy(showLabels = false), drawer(2, DrawerLayout.COLUMNS))), {}, { icon })
    }

    @Test fun assistantChat() = capture("assistant-chat") {
        val add = { app: String -> ChatMessage(false, "", ToolCall("add_app_to_drawer", mapOf("drawer" to "Work", "app" to app), "Added $app to the Work drawer. The drawer now holds its apps in the order they were added.")) }
        AssistantChat(
            ChatState(messages = listOf(ChatMessage(true, "Put Mail, Calendar and Docs in my Work drawer")) + listOf("Mail", "Calendar", "Docs").map(add) + ChatMessage(false, "Done, all three apps are now in your Work drawer.")),
            {},
        )
    }

    @Test fun search() = capture("search") {
        SaffronTheme { SearchScreen(state(emptyList()).copy(searchOpen = true, searchFocus = false, query = "app"), {}, { icon }) }
    }

    @Test fun searchSettings() = capture("search-settings") {
        SaffronTheme { SearchSettingsScreen(state(emptyList()).copy(chat = ChatState(model = ModelStatus.Available)), {}) }
    }

    @Test fun drawerSettings() = capture("drawer-settings") {
        val drawer = drawer(1, DrawerLayout.COLUMNS)
        SaffronTheme { DrawerSettingsScreen(drawer, state(listOf(drawer)).copy(settingsDrawer = drawer.id, settingsLabel = drawer.label), {}, { icon }) }
    }

    @Test fun picker() = capture("picker") {
        val drawer = drawer(1, DrawerLayout.COLUMNS).copy(apps = apps.take(3).map { it.id })
        SaffronTheme { PickerScreen(drawer, state(listOf(drawer)), {}, { icon }) }
    }
}
