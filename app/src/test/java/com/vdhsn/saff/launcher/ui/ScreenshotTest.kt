package com.vdhsn.saff.launcher.ui

import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import com.vdhsn.saff.designsystem.theme.SaffronTheme
import com.vdhsn.saff.launcher.AppEntry
import com.vdhsn.saff.launcher.AssistantBackend
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.CalendarInfo
import com.vdhsn.saff.launcher.ChatMessage
import com.vdhsn.saff.launcher.ChatSummary
import com.vdhsn.saff.launcher.HistoryLimit
import com.vdhsn.saff.launcher.SearchSettings
import com.vdhsn.saff.launcher.SearchTab
import com.vdhsn.saff.launcher.ChatState
import com.vdhsn.saff.launcher.EVAL_CASES
import com.vdhsn.saff.launcher.EvalState
import com.vdhsn.saff.launcher.Turn
import com.vdhsn.saff.launcher.scoreEval
import com.vdhsn.saff.launcher.DrawerAppsEvent
import com.vdhsn.saff.launcher.DrawerContent
import com.vdhsn.saff.launcher.DrawerLayout
import com.vdhsn.saff.launcher.DrawerWidget
import com.vdhsn.saff.launcher.WALKTHROUGH_TIPS
import com.vdhsn.saff.launcher.WidgetHostService
import com.vdhsn.saff.launcher.WidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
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
        SaffronTheme(content = content)
    }

    private fun capture(name: String, scrollTo: String? = null, toEnd: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent { Backdrop(content) }
        scrollTo?.let { rule.onNodeWithText(it).performScrollTo() }
        if (toEnd) rule.onRoot().performTouchInput { swipeUp() }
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

    private val chats = listOf(ChatSummary(3, 1764424000000, "Put Mail in my Work drawer", 4), ChatSummary(2, 1764330000000, "Turn on the torch", 2), ChatSummary(1, 1764250000000, "Which apps did I open today", 6))

    private fun assistantHome(name: String, chat: ChatState = ChatState(model = ModelStatus.Available), query: String = "", limit: HistoryLimit = HistoryLimit.Hundred) = capture(name) {
        SaffronTheme { SearchScreen(state(emptyList()).copy(searchOpen = true, searchFocus = false, searchTab = SearchTab.Assistant, chat = chat, history = chats, query = query, settings = SearchSettings(historyLimit = limit)), {}, { icon }, java.time.ZoneOffset.UTC) }
    }

    @Test fun assistantHistory() = assistantHome("assistant-history")
    @Test fun assistantNoMatches() = assistantHome("assistant-no-matches", query = "zebra")
    @Test fun assistantHistoryOff() = assistantHome("assistant-history-off", limit = HistoryLimit.None)
    @Test fun assistantDownloadNotice() = assistantHome("assistant-download-notice", chat = ChatState(model = ModelStatus.Downloadable))

    @Test fun search() = capture("search") {
        SaffronTheme { SearchScreen(state(emptyList()).copy(searchOpen = true, searchFocus = false, query = "app"), {}, { icon }, java.time.ZoneOffset.UTC) }
    }

    @Test fun searchSettings() = capture("search-settings") {
        SaffronTheme { SearchSettingsScreen(state(emptyList()).copy(chat = ChatState(model = ModelStatus.Available)), {}) }
    }

    private val availableState get() = state(emptyList()).copy(chat = ChatState(model = ModelStatus.Available))

    @Test @Config(qualifiers = "w411dp-h3100dp-xxhdpi") fun searchSettingsFull() = capture("search-settings-full") {
        SaffronTheme { SearchSettingsScreen(availableState, {}) }
    }

    @Test @Config(qualifiers = "w411dp-h1300dp-xxhdpi") fun assistantSettings() = capture("assistant-settings", scrollTo = "Developer") {
        SaffronTheme { SearchSettingsScreen(availableState, {}) }
    }

    private fun devSettings(backend: AssistantBackend) = availableState.copy(settings = SearchSettings(devMode = true, assistantBackend = backend))

    @Test @Config(qualifiers = "w411dp-h1500dp-xxhdpi") fun devSettingsAgent() = capture("dev-settings-agent", scrollTo = "Assistant backend", toEnd = true) {
        SaffronTheme { SearchSettingsScreen(devSettings(AssistantBackend.Agent), {}) }
    }

    @Test @Config(qualifiers = "w411dp-h1500dp-xxhdpi") fun devSettingsPrompt() = capture("dev-settings-prompt", scrollTo = "Assistant backend", toEnd = true) {
        SaffronTheme { SearchSettingsScreen(devSettings(AssistantBackend.Prompt), {}) }
    }

    @Test @Config(qualifiers = "w411dp-h2400dp-xxhdpi") fun assistantEval() = capture("assistant-eval", scrollTo = "Run assistant eval", toEnd = true) {
        fun call(name: String, vararg args: Pair<String, String>) = Turn.Call("c", name, args.toMap())
        val calls = listOf(
            call("deviceAction", "request" to "torch", "args" to "{\"on\":\"true\"}"), call("deviceAction", "request" to "torch", "args" to "{\"on\":\"false\"}"), call("deviceAction", "request" to "brightness"),
            call("deviceAction", "request" to "volume", "args" to "{\"level\":\"30\"}"), call("deviceAction", "request" to "ringer", "args" to "{\"mode\":\"silent\"}"), call("deviceAction", "request" to "do not disturb"),
            call("deviceAction", "request" to "navigate", "args" to "{\"destination\":\"home\"}"), null, call("deviceAction", "request" to "text", "args" to "{\"message\":\"I am late\"}"),
            call("deviceAction", "request" to "music", "args" to "{\"command\":\"pause\"}"), call("openApp", "app" to "Spotify"), call("openWebSearch", "query" to "who won the game last night"),
            call("searchTools", "query" to "timer"), call("searchTools", "query" to "events"), call("searchTools", "query" to "drawer"),
        )
        SaffronTheme { SearchSettingsScreen(devSettings(AssistantBackend.Prompt).copy(eval = EvalState(false, scoreEval(EVAL_CASES, calls), 410, 1650)), {}) }
    }

    @Test @Config(qualifiers = "w411dp-h1300dp-xxhdpi") fun calendarsGranted() = capture("calendars", scrollTo = "Developer") {
        val calendars = listOf(CalendarInfo(1, "Personal", "me@example.com"), CalendarInfo(2, "Work", "me@work.example"), CalendarInfo(3, "Birthdays", "Contacts"))
        SaffronTheme { SearchSettingsScreen(availableState.copy(device = availableState.device.copy(canReadCalendar = true), calendars = calendars, settings = SearchSettings(calendarIds = setOf(1L, 2L))), {}) }
    }

    @Test @Config(qualifiers = "w411dp-h1300dp-xxhdpi") fun calendarsEmpty() = capture("calendars-empty", scrollTo = "Developer") {
        SaffronTheme { SearchSettingsScreen(availableState.copy(device = availableState.device.copy(canReadCalendar = true), calendars = emptyList()), {}) }
    }

    private val clock = ComponentName("com.example.clock", "ClockWidget")
    private val weather = ComponentName("com.example.weather", "WeatherWidget")
    private val widgetProviders = listOf(WidgetProvider(clock, "Clock"), WidgetProvider(weather, "Weather"))
    private fun widgetDrawer() = drawer(1, DrawerLayout.COLUMNS).copy(widgets = listOf(DrawerWidget(1, clock, 2), DrawerWidget(2, weather, 1)))

    private val placeholderColors = listOf(0xCCFFC857.toInt(), 0xCC4ECDC4.toInt(), 0xCCFF6B6B.toInt())

    /** Robolectric can't render real widgets, so each one is a plain view, colored by its id. */
    private val placeholderHost = object : WidgetHostService {
        override fun providers() = widgetProviders
        override fun allocate() = null
        override fun delete(ids: List<Int>) = Unit
        override fun allocated() = emptyList<Int>()
        override fun bind(id: Int, provider: ComponentName) = false
        override fun bindIntent(id: Int, provider: ComponentName) = Intent()
        override fun configureIntent(id: Int): Intent? = null
        override fun view(context: Context, id: Int) = View(context).apply { setBackgroundColor(placeholderColors[id % placeholderColors.size]) }
        override fun resize(view: View, widthDp: Int, heightDp: Int) = Unit
        override fun startListening() = Unit
        override fun stopListening() = Unit
        override fun ownsProfile(userSerial: Long) = true
    }

    @Test @Config(qualifiers = "w411dp-h1500dp-xxhdpi") fun drawerSettings() = capture("drawer-settings") {
        val drawer = widgetDrawer()
        SaffronTheme { DrawerSettingsScreen(drawer, state(listOf(drawer)).copy(settingsDrawer = drawer.id, settingsLabel = drawer.label, widgetProviders = widgetProviders), {}, { icon }) }
    }

    @Test fun homeWidgets() = capture("home-widgets") {
        CompositionLocalProvider(LocalWidgetHost provides placeholderHost) {
            HomeScreen(state(listOf(widgetDrawer().copy(apps = apps.take(4).map { it.id }))), {}, { icon })
        }
    }

    @Test fun widgetPicker() = capture("widget-picker") {
        val widgetApps = listOf(AppEntry(AppId(ComponentName("com.example.clock", "Main"), 0), "Clock app"), AppEntry(AppId(ComponentName("com.example.weather", "Main"), 0), "Weather"))
        SaffronTheme { WidgetPickerScreen(1, state(emptyList()).copy(apps = widgetApps, widgetProviders = widgetProviders), {}, { icon }) }
    }

    @Test fun picker() = capture("picker") {
        val drawer = drawer(1, DrawerLayout.COLUMNS).copy(apps = apps.take(3).map { it.id })
        SaffronTheme { PickerScreen(drawer.apps.toSet(), { DrawerAppsEvent.Toggle(drawer.id, it) }, state(listOf(drawer)), {}, { icon }) }
    }

    @Test fun tips() = capture("tips") {
        SaffronTheme { TipsScreen {} }
    }

    @Test @Config(qualifiers = "w411dp-h3100dp-xxhdpi") fun tipsFull() = capture("tips-full") {
        SaffronTheme { TipsScreen {} }
    }

    @Test fun walkthroughFirst() = capture("walkthrough-first") {
        SaffronTheme { WalkthroughScreen(0) {} }
    }

    @Test fun walkthroughLast() = capture("walkthrough-last") {
        SaffronTheme { WalkthroughScreen(WALKTHROUGH_TIPS.lastIndex) {} }
    }
}
