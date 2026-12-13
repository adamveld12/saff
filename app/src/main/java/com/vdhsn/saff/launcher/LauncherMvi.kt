package com.vdhsn.saff.launcher

import android.content.ComponentName
import android.content.Intent
import androidx.compose.ui.unit.IntRect
import java.text.Normalizer
import java.time.LocalDateTime

data class LauncherState(
    /** Latest locale-aware label order (e.g. a Collator); keeps sorting pure. */
    val collator: Comparator<Any>,
    val apps: List<AppEntry> = emptyList(),
    /** Search has been opened at least once; true until the stored flag loads so the first-run hint never flashes. */
    val allAppsSeen: Boolean = true,
    val searchOpen: Boolean = false,
    /** Search opens with the keyboard up. */
    val searchFocus: Boolean = true,
    val searchTab: SearchTab = SearchTab.All,
    val settings: SearchSettings = SearchSettings(),
    val chat: ChatState = ChatState(),
    /** Saved chats, newest first. */
    val history: List<ChatSummary> = emptyList(),
    /** A saved chat open on the Assistant tab, read-only; null shows the live chat, or the saved chats while it is empty. */
    val viewed: ChatState? = null,
    /** Each app's latest launch times, oldest first. */
    val recents: Map<AppId, List<Long>> = emptyMap(),
    /** The time (epoch ms) [recents] are ranked at; moves on when they change. */
    val recentsAt: Long = 0,
    /** The microphone is listening; partial text fills [query] and [voiceLevel] is its loudness, 0..1. */
    val listening: Boolean = false,
    val voiceLevel: Float = 0f,
    /** The device has a speech recognizer. */
    val voiceAvailable: Boolean = false,
    /** The permission being asked for now; fulfilled outside the reducer, null when none. */
    val permissionAsk: ActionPermission? = null,
    /** The visible calendars, listed in the Calendar card of Search settings. */
    val calendars: List<CalendarInfo> = emptyList(),
    /** Bumped on every ask, so asking for the same permission again still fires. */
    val permissionAsks: Int = 0,
    /** After a grant, go on to the next missing permission. */
    val walkThrough: Boolean = false,
    /** Runtime permissions whose dialog can't show any more; the app's own settings page grants them. */
    val blockedPermissions: Set<ActionPermission> = emptySet(),
    /** The app resumed while asking; the next device state says whether [permissionAsk] was granted. */
    val resumeCheck: Boolean = false,
    /** The Search settings page is open. */
    val searchSettingsOpen: Boolean = false,
    /** The Tips page is open. */
    val tipsOpen: Boolean = false,
    /** The walkthrough page showing, an index into [WALKTHROUGH_TIPS]; null when it is closed. */
    val walkthroughPage: Int? = null,
    /** Dev mode: the assistant eval and its last results. */
    val eval: EvalState = EvalState(),
    /** Text typed in the search bar; cleared whenever search closes. */
    val query: String = "",
    val device: DeviceState = DeviceState(),
    /** Bumped each time the activity resumes, so permissions granted in Settings are re-read. */
    val resumes: Int = 0,
    /** The launcher is in front; system listeners run only while it is. */
    val visible: Boolean = false,
    val now: LocalDateTime? = null,
    /** Bumped to request an app list reload. */
    val reloadRequests: Int = 0,
    val drawers: List<DrawerContent> = emptyList(),
    /** The single open drawer (accordion). */
    val expandedDrawer: Long? = null,
    /** The drawer whose full-screen settings page is open. */
    val settingsDrawer: Long? = null,
    /** Label being edited on the settings page, and its flags like [inputTruncated] and [rejectedLabel]. */
    val settingsLabel: String = "",
    val settingsLabelTruncated: Boolean = false,
    val settingsRejected: String? = null,
    /** The open drawer's stored label as last seen; edits are unsaved while [settingsLabel] differs. */
    val settingsStored: String = "",
    /** The next [LauncherEvent.DrawersLoaded] resets the field to the stored label. */
    val settingsResync: Boolean = false,
    /** Widgets the personal profile's apps offer, for the widget picker and labels. */
    val widgetProviders: List<WidgetProvider> = emptyList(),
    /** The bind or setup screen being asked for now; shown outside the reducer, null when none. */
    val widgetAsk: WidgetAsk? = null,
    /** Bumped on every ask, so a second ask still fires. */
    val widgetAsks: Int = 0,
    /** The ask count already shown, so a recreated activity doesn't show the same ask twice. */
    val widgetLaunched: Int = 0,
    /** The wallpaper wants dark text on home. */
    val darkText: Boolean = false,
    val dialog: Dialog? = null,
    /** Text typed in the open dialog (drawer label or picker search). */
    val input: String = "",
    /** The last input was cut to [MAX_LABEL] characters. */
    val inputTruncated: Boolean = false,
    /** A label the database refused; the open dialog flags it until reopened. */
    val rejectedLabel: String? = null,
    /** Brief notice, e.g. a failed save; cleared by [LauncherEvent.MessageCleared]. */
    val message: String? = null,
) {
    /** The assistant tab shows once its model is, or can become, ready. */
    val assistantAvailable get() = chat.model != ModelStatus.Unavailable
}

sealed interface Dialog {
    /** Label prompt for a new drawer, optionally seeded with [app]. */
    data class NewDrawer(val app: AppId?) : Dialog
    data class ConfirmDelete(val id: Long) : Dialog
    data object ConfirmWipeHistory : Dialog
    data class DrawerAppMenu(val drawerId: Long, val app: AppId) : Dialog
    data class AppMenu(val app: AppId) : Dialog
    data class ChooseDrawer(val app: AppId) : Dialog
    /** Full-screen app picker for the drawer. */
    data class Picker(val drawerId: Long) : Dialog
    /** Full-screen widget picker for the drawer. */
    data class WidgetPicker(val drawerId: Long) : Dialog
    data class HotBarMenu(val app: AppId) : Dialog
    /** Full-screen app picker for the hot bar. */
    data object HotBarPicker : Dialog
    /** Camera or gallery, for the chat's photo. */
    data object PhotoMenu : Dialog
}

/** A step of adding a widget that the system answers: allowing the bind, then the provider's setup screen. */
sealed interface WidgetAsk {
    val drawerId: Long
    val id: Int
    val provider: ComponentName
    data class Bind(override val drawerId: Long, override val id: Int, override val provider: ComponentName) : WidgetAsk
    data class Configure(override val drawerId: Long, override val id: Int, override val provider: ComponentName) : WidgetAsk
}

/** Events that change one drawer's widget list. */
sealed interface DrawerWidgetsEvent : LauncherEvent {
    val drawerId: Long
    data class Add(override val drawerId: Long, val id: Int, val provider: ComponentName) : DrawerWidgetsEvent
    data class Remove(override val drawerId: Long, val id: Int) : DrawerWidgetsEvent
    data class SetRows(override val drawerId: Long, val id: Int, val rows: Int) : DrawerWidgetsEvent
    data class Reorder(override val drawerId: Long, val ids: List<Int>) : DrawerWidgetsEvent
}

/** Events that change one drawer's app list. */
sealed interface DrawerAppsEvent : LauncherEvent {
    val drawerId: Long
    data class Add(override val drawerId: Long, val app: AppId) : DrawerAppsEvent
    data class Remove(override val drawerId: Long, val app: AppId) : DrawerAppsEvent
    data class Toggle(override val drawerId: Long, val app: AppId) : DrawerAppsEvent
    data class Reorder(override val drawerId: Long, val apps: List<AppId>) : DrawerAppsEvent
}

/** Events that change the hot bar. */
sealed interface HotBarEvent : LauncherEvent {
    data class Add(val app: AppId) : HotBarEvent
    data class Remove(val app: AppId) : HotBarEvent
    data class Toggle(val app: AppId) : HotBarEvent
    data class Reorder(val apps: List<AppId>) : HotBarEvent
    data class ShowAddChanged(val show: Boolean) : HotBarEvent
    data class MostUsedChanged(val on: Boolean) : HotBarEvent
}

sealed interface LauncherEvent {
    data class AppsLoaded(val apps: List<AppEntry>) : LauncherEvent
    /** Locale changed: re-sort the current apps with an [order] built from the new locale. */
    data class LocaleChanged(val order: Comparator<Any>) : LauncherEvent
    data class Tick(val now: LocalDateTime) : LauncherEvent
    /** A second of the track passed; [nowMillis] is elapsed-realtime millis. */
    data class PositionTick(val nowMillis: Long) : LauncherEvent
    /** Swipe up on home: search opens on the Apps tab without the keyboard. */
    data object OpenAppsSearch : LauncherEvent
    /** Swipe down on home: search opens on the Assistant tab; [now] is stamped on as it is sent. */
    data class OpenAssistant(val now: Long = 0) : LauncherEvent
    /** Swipe down at the top of the results. */
    data object CloseSearch : LauncherEvent
    data class AllAppsSeenLoaded(val seen: Boolean) : LauncherEvent
    /** The search bar was tapped. */
    /** [now] is the time it happened, stamped on as it is sent. */
    data class OpenSearch(val now: Long = 0) : LauncherEvent
    /** A photo at [uri] was shared in from another app; it is copied into the app before it is attached. */
    data class PhotoShared(val uri: String) : LauncherEvent
    /** The shared photo was copied to the app's own [uri]: the Assistant tab opens with it attached. */
    data class PhotoImported(val uri: String, val now: Long = 0) : LauncherEvent
    data class QueryChanged(val text: String) : LauncherEvent
    data class SearchTabSelected(val tab: SearchTab) : LauncherEvent
    data class Chat(val event: ChatEvent) : LauncherEvent
    data class HistoryLoaded(val chats: List<ChatSummary>) : LauncherEvent
    data class ChatOpened(val id: Long) : LauncherEvent
    data class ChatLoaded(val id: Long, val messages: List<ChatMessage>) : LauncherEvent
    /** The newest saved chat, loaded as the active chat when the launcher starts; [at] is when it began. */
    data class ChatRestored(val id: Long, val messages: List<ChatMessage>, val at: Long) : LauncherEvent
    data class ChatDeleted(val id: Long) : LauncherEvent
    data class ActionClicked(val id: String) : LauncherEvent
    data class WebSearchRequested(val query: String) : LauncherEvent
    /** A result opened another screen or app, so search closes. */
    data object ResultOpened : LauncherEvent
    data object Resumed : LauncherEvent
    data object Paused : LauncherEvent
    data class DeviceStateChanged(val device: DeviceState) : LauncherEvent
    /** The control [key] of the action [actionId] was set to [value]. */
    data class ControlChanged(val actionId: String, val key: String, val value: ControlValue) : LauncherEvent
    /** The search bar was long-pressed. */
    data object SearchSettingsRequested : LauncherEvent
    data object TipsRequested : LauncherEvent
    /** The walkthrough opens, from the first run or a replay. */
    data object WalkthroughStarted : LauncherEvent
    data object WalkthroughNext : LauncherEvent
    /** Done or Skip: the walkthrough closes and is not shown on launch again. */
    data object WalkthroughFinished : LauncherEvent
    /** Dev mode: look at the assistant model again. */
    data object ModelCheckRequested : LauncherEvent
    data object CatalogRequested : LauncherEvent
    /** Dev mode: run the assistant eval; [EvalFinished] brings the calls it recorded. */
    data object EvalRequested : LauncherEvent
    data class EvalFinished(val run: EvalRun) : LauncherEvent
    data object WebsiteRequested : LauncherEvent
    data class SearchSettingsChanged(val settings: SearchSettings) : LauncherEvent
    /** The stored settings changed elsewhere, e.g. by the assistant; nothing to store. */
    data class SearchSettingsLoaded(val settings: SearchSettings) : LauncherEvent
    data class RecentsChanged(val recents: Map<AppId, List<Long>>, val at: Long) : LauncherEvent
    data object RecentsCleared : LauncherEvent
    /** The bar's mic was tapped. */
    data class MicClicked(val now: Long = 0) : LauncherEvent
    data class VoiceHeard(val voice: VoiceEvent) : LauncherEvent
    /** Starts walking through the missing permissions. */
    data object GrantPermissionsRequested : LauncherEvent
    /** Asks for just [permission]. */
    data class PermissionRequested(val permission: ActionPermission) : LauncherEvent
    /** Asks for the calendar permission from the Calendar card in Search settings. */
    data object CalendarAccessRequested : LauncherEvent
    /** The runtime permission dialog for [permission] answered; [blocked]: denied for good, so the dialog can't show again. */
    data class PermissionResult(val permission: ActionPermission, val granted: Boolean, val blocked: Boolean) : LauncherEvent
    data class CalendarsLoaded(val calendars: List<CalendarInfo>) : LauncherEvent
    data object HomePressed : LauncherEvent
    data object BackPressed : LauncherEvent
    data class AppClicked(val id: AppId, val bounds: IntRect?) : LauncherEvent
    data object LaunchSucceeded : LauncherEvent
    data class LaunchFailed(val id: AppId) : LauncherEvent
    data class DrawersLoaded(val drawers: List<DrawerContent>) : LauncherEvent
    data class DrawerClicked(val id: Long) : LauncherEvent
    data class OpenSettings(val id: Long) : LauncherEvent
    data class SettingsLabelChanged(val text: String) : LauncherEvent
    data class SettingsLabelSaved(val id: Long, val label: String) : LauncherEvent
    /** The database refused [label] for the settings page. */
    data class SettingsLabelRejected(val id: Long, val label: String) : LauncherEvent
    /** Storing the settings label failed; the field resets to what is stored. */
    data object SettingsLabelSaveFailed : LauncherEvent
    data class LayoutChanged(val id: Long, val layout: DrawerLayout) : LauncherEvent
    data class PinnedChanged(val id: Long, val pinned: Boolean) : LauncherEvent
    data class QuickAppChanged(val id: Long, val app: AppId?) : LauncherEvent
    data class ShowLabelsChanged(val id: Long, val show: Boolean) : LauncherEvent
    data class WidgetsAboveChanged(val id: Long, val above: Boolean) : LauncherEvent
    data class WidgetProvidersLoaded(val providers: List<WidgetProvider>) : LauncherEvent
    /** A provider was chosen in the widget picker. */
    data class WidgetPicked(val drawerId: Long, val provider: ComponentName) : LauncherEvent
    data class WidgetBindRequested(val drawerId: Long, val id: Int, val provider: ComponentName) : LauncherEvent
    data class WidgetConfigureRequested(val drawerId: Long, val id: Int, val provider: ComponentName) : LauncherEvent
    data object WidgetAskLaunched : LauncherEvent
    /** The system answered the current [LauncherState.widgetAsk]. */
    data class WidgetResult(val ok: Boolean) : LauncherEvent
    data class ShowDialog(val dialog: Dialog) : LauncherEvent
    data object SaveFailed : LauncherEvent
    data class WallpaperColorsChanged(val darkText: Boolean) : LauncherEvent
    data object WallpaperPickerRequested : LauncherEvent
    data object ClockClicked : LauncherEvent
    data object DateClicked : LauncherEvent
    /** A requested action could not run; [message] is shown briefly. */
    data class ActionFailed(val message: String) : LauncherEvent
    data object MessageCleared : LauncherEvent
    /** The database refused [label] for [dialog]. */
    data class LabelRejected(val dialog: Dialog, val label: String) : LauncherEvent
    data class InputChanged(val text: String) : LauncherEvent
    data object DialogDismissed : LauncherEvent
    data class NewDrawerConfirmed(val label: String, val app: AppId?) : LauncherEvent
    data class DrawerDeleted(val id: Long) : LauncherEvent
    /** Every saved chat is deleted, and the live chat is reset. */
    data object HistoryWiped : LauncherEvent
    data class DrawersReordered(val ids: List<Long>) : LauncherEvent
    data class PackageRemoved(val packageName: String, val userSerial: Long) : LauncherEvent
    data class AppInfoRequested(val id: AppId) : LauncherEvent
    data class UninstallRequested(val id: AppId) : LauncherEvent
}

const val MAX_LABEL = 40

const val HOT_BAR_MAX = 5

/** All apps and drawer settings cover home, so they keep light content. */
fun overlayOpen(state: LauncherState) = state.searchOpen || state.searchSettingsOpen || state.tipsOpen || state.walkthroughPage != null || state.settingsDrawer != null

/** Dark status and navigation bar icons, for dark wallpaper text. */
fun lightBars(state: LauncherState) = state.darkText && !overlayOpen(state)

private fun ask(state: LauncherState, permission: ActionPermission?, walk: Boolean) =
    state.copy(permissionAsk = permission, permissionAsks = state.permissionAsks + 1, walkThrough = walk && permission != null, resumeCheck = false)

/** An ask ended: the walk-through goes on to the next missing permission, a single ask just ends. */
private fun askDone(state: LauncherState) = if (state.walkThrough) ask(state, nextPermission(state.device), true) else ask(state, null, false)

private fun closeSearch(state: LauncherState) = state.copy(searchOpen = false, query = "", listening = false, voiceLevel = 0f)

/** The chat after [event]. A question asked while a saved chat is open carries that chat on, when the assistant does not keep the conversation itself. */
private fun reducedChat(state: LauncherState, event: ChatEvent): ChatState {
    val saved = state.viewed?.takeIf { event is ChatEvent.Submit && state.chat.messages.isEmpty() && state.settings.assistantBackend == AssistantBackend.Prompt }
    return saved?.let { reduceChat(state.chat.copy(id = it.id, messages = it.messages), event) }?.takeIf { it.streaming } ?: reduceChat(state.chat, event)
}

/** [state] with [settings]; with no history kept, any saved chat open is gone. */
private fun withSettings(state: LauncherState, settings: SearchSettings) = state.copy(
    settings = settings,
    viewed = state.viewed.takeIf { settings.historyLimit != HistoryLimit.None },
)

/** [event] with the time [at] it was sent put on the events that carry one. */
fun stamped(event: LauncherEvent, at: Long) = when {
    event is LauncherEvent.OpenSearch -> event.copy(now = at)
    event is LauncherEvent.OpenAssistant -> event.copy(now = at)
    event is LauncherEvent.PhotoImported -> event.copy(now = at)
    event is LauncherEvent.MicClicked -> event.copy(now = at)
    event is LauncherEvent.Chat -> LauncherEvent.Chat(
        when (val chat = event.event) {
            is ChatEvent.Submit -> chat.copy(at = at)
            is ChatEvent.Token -> chat.copy(at = at)
            is ChatEvent.FinalText -> chat.copy(at = at)
            is ChatEvent.ToolCalled -> chat.copy(at = at)
            else -> chat
        },
    )
    else -> event
}

fun reduce(state: LauncherState, event: LauncherEvent): LauncherState = when (event) {
    is LauncherEvent.AppsLoaded ->
        state.copy(apps = sortApps(event.apps, state.collator))
    is LauncherEvent.LocaleChanged ->
        state.copy(collator = event.order, apps = sortApps(state.apps, event.order), reloadRequests = state.reloadRequests + 1)
    is LauncherEvent.WallpaperColorsChanged -> state.copy(darkText = event.darkText)
    is LauncherEvent.Tick -> state.copy(now = event.now)
    is LauncherEvent.PositionTick -> state.copy(device = state.device.copy(nowMillis = event.nowMillis))
    LauncherEvent.OpenAppsSearch -> state.copy(searchOpen = true, searchFocus = state.settings.focusOnSwipe, searchTab = SearchTab.Apps, query = "", allAppsSeen = true)
    is LauncherEvent.OpenAssistant ->
        if (state.settings.swipeDownAssistant && state.assistantAvailable) reduce(state, LauncherEvent.OpenSearch(event.now)).copy(searchFocus = state.settings.focusOnSwipe, searchTab = SearchTab.Assistant, searchSettingsOpen = false, viewed = null)
        else state
    LauncherEvent.CloseSearch -> closeSearch(state)
    is LauncherEvent.AllAppsSeenLoaded -> state.copy(allAppsSeen = event.seen)
    is LauncherEvent.OpenSearch -> (if (resumeExpired(state.chat, state.settings.chatResume, event.now)) reduce(state, LauncherEvent.Chat(ChatEvent.NewChat)) else state).copy(searchOpen = true, searchFocus = true, searchTab = state.settings.defaultTab.takeIf { it in visibleTabs(state.assistantAvailable) } ?: SearchTab.All, query = "")
    is LauncherEvent.PhotoShared -> state
    is LauncherEvent.PhotoImported -> reduce(reduce(state, LauncherEvent.OpenSearch(event.now)).copy(searchTab = SearchTab.Assistant, searchSettingsOpen = false, viewed = null), LauncherEvent.Chat(ChatEvent.Attach(event.uri)))
    LauncherEvent.GrantPermissionsRequested -> ask(state, nextPermission(state.device), true)
    is LauncherEvent.PermissionRequested -> ask(state, event.permission, false)
    LauncherEvent.CalendarAccessRequested -> ask(state, ActionPermission.Calendar, false)
    is LauncherEvent.CalendarsLoaded -> state.copy(calendars = event.calendars, settings = state.settings.copy(calendarIds = prunedCalendars(event.calendars, state.settings.calendarIds)))
    is LauncherEvent.PermissionResult -> state.copy(
        device = when (event.permission) {
            ActionPermission.Calendar -> state.device.copy(canReadCalendar = event.granted)
            ActionPermission.Bluetooth -> state.device.copy(canBluetooth = event.granted)
            else -> state.device.copy(canRecord = event.granted)
        },
        blockedPermissions = if (event.blocked) state.blockedPermissions + event.permission else state.blockedPermissions - event.permission,
    ).let {
        if (event.granted) askDone(it) else ask(it, null, false)
    }
    is LauncherEvent.WebSearchRequested, LauncherEvent.ModelCheckRequested, LauncherEvent.CatalogRequested, LauncherEvent.WebsiteRequested -> state
    LauncherEvent.EvalRequested -> state.copy(eval = state.eval.copy(running = true))
    is LauncherEvent.EvalFinished -> state.copy(eval = EvalState(false, scoreEval(EVAL_CASES, event.run.calls), wordCount(PROMPT_INSTRUCTIONS), event.run.promptTokens))
    LauncherEvent.SearchSettingsRequested -> state.copy(searchSettingsOpen = true)
    LauncherEvent.TipsRequested -> state.copy(tipsOpen = true)
    LauncherEvent.WalkthroughStarted -> if (WALKTHROUGH_TIPS.isEmpty()) state else state.copy(walkthroughPage = 0)
    LauncherEvent.WalkthroughNext -> state.walkthroughPage?.plus(1)?.let { next ->
        if (next < WALKTHROUGH_TIPS.size) state.copy(walkthroughPage = next) else reduce(state, LauncherEvent.WalkthroughFinished)
    } ?: state
    LauncherEvent.WalkthroughFinished -> state.copy(walkthroughPage = null, settings = state.settings.copy(walkthroughSeen = true))
    is LauncherEvent.SearchSettingsChanged -> withSettings(state, event.settings)
    is LauncherEvent.SearchSettingsLoaded -> withSettings(state, event.settings)
    is LauncherEvent.RecentsChanged -> state.copy(recents = event.recents, recentsAt = event.at)
    LauncherEvent.RecentsCleared -> state.copy(recents = emptyMap())
    // An action that needs input hands over to the assistant, with its label ready to be completed.
    is LauncherEvent.ActionClicked -> SEARCH_ACTIONS.find { it.id == event.id && needsInput(it) }?.let { state.copy(searchTab = SearchTab.Assistant, query = "${it.label}: ", viewed = null) } ?: state
    LauncherEvent.ResultOpened -> closeSearch(state)
    // The mic button only shows once the microphone permission is granted.
    is LauncherEvent.MicClicked -> when {
        state.listening -> state.copy(listening = false, voiceLevel = 0f)
        else -> (if (state.searchOpen) state else reduce(state, LauncherEvent.OpenSearch(event.now))).copy(listening = true)
    }
    is LauncherEvent.VoiceHeard -> when (val voice = event.voice) {
        is VoiceEvent.Partial -> state.copy(query = voice.text)
        is VoiceEvent.Final -> state.copy(query = voice.text, listening = false, voiceLevel = 0f)
        is VoiceEvent.Level -> state.copy(voiceLevel = voice.level)
        VoiceEvent.Failed -> state.copy(listening = false, voiceLevel = 0f)
    }
    is LauncherEvent.QueryChanged -> state.copy(query = event.text, viewed = null)
    LauncherEvent.Resumed -> state.copy(resumes = state.resumes + 1, visible = true, resumeCheck = state.permissionAsk != null)
    LauncherEvent.Paused -> state.copy(visible = false, listening = false, voiceLevel = 0f)
    // After a resume while asking: granted ends the ask (the walk-through goes on), anything else ends it all.
    // A drag in progress outlives a device read.
    is LauncherEvent.DeviceStateChanged -> state.copy(device = event.device.copy(seeking = state.device.seeking), calendars = state.calendars.takeIf { event.device.canReadCalendar } ?: emptyList()).let {
        when {
            !it.resumeCheck -> it
            it.permissionAsk?.let { ask -> granted(ask, event.device) } == true -> askDone(it)
            else -> ask(it, null, false)
        }
    }
    is LauncherEvent.ControlChanged -> SEARCH_ACTIONS.find { it.id == event.actionId }?.let { it.onControl(event.key, event.value, state.device).getOrNull() }
        ?.let { state.copy(device = withEffect(state.device, it)) } ?: state
    is LauncherEvent.SearchTabSelected -> state.copy(searchTab = event.tab, viewed = null)
    is LauncherEvent.HistoryLoaded -> state.copy(history = event.chats)
    is LauncherEvent.ChatOpened -> state
    is LauncherEvent.ChatLoaded -> if (state.chat.messages.isNotEmpty()) state else state.copy(viewed = ChatState(id = event.id, messages = event.messages))
    is LauncherEvent.ChatRestored -> if (state.chat.messages.isNotEmpty()) state else state.copy(chat = state.chat.copy(id = event.id, messages = event.messages, lastMessageAt = event.at))
    is LauncherEvent.ChatDeleted -> state.copy(history = state.history.filter { it.id != event.id })
    // A submitted question leaves the bar.
    // A new chat opens on the Assistant tab, and so does a question; tool cards of a saved chat toggle in it.
    is LauncherEvent.Chat -> when {
        event.event is ChatEvent.ToolToggled && state.viewed != null -> state.copy(viewed = reduceChat(state.viewed, event.event))
        else -> reducedChat(state, event.event).let { chat ->
            state.copy(chat = chat, settings = photoSettings(state, event.event), query = if (event.event is ChatEvent.Submit && accepted(state.chat, chat)) "" else state.query)
                .let { if (event.event == ChatEvent.NewChat || event.event is ChatEvent.Submit && accepted(state.chat, chat)) it.copy(searchTab = SearchTab.Assistant, viewed = null) else it }
        }
    }
    LauncherEvent.HomePressed -> state.copy(searchOpen = false, searchSettingsOpen = false, tipsOpen = false, listening = false, query = "", expandedDrawer = null, settingsDrawer = null, dialog = null, input = "")
    LauncherEvent.BackPressed -> when {
        state.dialog is Dialog.Picker || state.dialog is Dialog.WidgetPicker || state.dialog is Dialog.HotBarPicker -> state.copy(dialog = null, input = "")
        state.walkthroughPage != null -> reduce(state, LauncherEvent.WalkthroughFinished)
        state.tipsOpen -> state.copy(tipsOpen = false)
        state.searchSettingsOpen -> state.copy(searchSettingsOpen = false)
        state.viewed != null -> state.copy(viewed = null)
        state.settingsDrawer != null -> state.copy(settingsDrawer = null)
        state.searchOpen -> closeSearch(state)
        else -> state.copy(expandedDrawer = null)
    }
    is LauncherEvent.OpenSettings -> state.copy(
        settingsDrawer = event.id, dialog = null, input = "",
        settingsLabel = state.drawers.find { it.id == event.id }?.label.orEmpty(), settingsLabelTruncated = false, settingsRejected = null,
        settingsStored = state.drawers.find { it.id == event.id }?.label.orEmpty(), settingsResync = false,
    )
    is LauncherEvent.SettingsLabelChanged -> state.copy(
        settingsLabel = event.text.take(MAX_LABEL), settingsLabelTruncated = event.text.length > MAX_LABEL, settingsRejected = null,
    )
    // The renamed drawer arrives through DrawersLoaded once stored.
    is LauncherEvent.SettingsLabelSaved -> state.copy(settingsLabel = event.label, settingsLabelTruncated = false)
    is LauncherEvent.SettingsLabelRejected ->
        if (state.settingsDrawer == event.id) state.copy(settingsLabel = event.label, settingsRejected = event.label) else state
    is LauncherEvent.LayoutChanged ->
        state.copy(drawers = state.drawers.map { if (it.id == event.id) it.copy(layout = event.layout) else it })
    is LauncherEvent.PinnedChanged ->
        state.copy(drawers = state.drawers.map { if (it.id == event.id) it.copy(pinned = event.pinned) else it })
    is LauncherEvent.QuickAppChanged ->
        state.copy(drawers = state.drawers.map { if (it.id == event.id) it.copy(quickApp = event.app) else it })
    is LauncherEvent.ShowLabelsChanged ->
        state.copy(drawers = state.drawers.map { if (it.id == event.id) it.copy(showLabels = event.show) else it })
    is LauncherEvent.WidgetsAboveChanged ->
        state.copy(drawers = state.drawers.map { if (it.id == event.id) it.copy(widgetsAbove = event.above) else it })
    is LauncherEvent.WidgetProvidersLoaded -> state.copy(widgetProviders = event.providers)
    is LauncherEvent.WidgetPicked -> state.copy(dialog = null)
    is LauncherEvent.WidgetBindRequested -> state.copy(widgetAsk = WidgetAsk.Bind(event.drawerId, event.id, event.provider), widgetAsks = state.widgetAsks + 1)
    is LauncherEvent.WidgetConfigureRequested -> state.copy(widgetAsk = WidgetAsk.Configure(event.drawerId, event.id, event.provider), widgetAsks = state.widgetAsks + 1)
    LauncherEvent.WidgetAskLaunched -> state.copy(widgetLaunched = state.widgetAsks)
    is LauncherEvent.WidgetResult -> state.copy(widgetAsk = null)
    is DrawerWidgetsEvent -> state.copy(
        drawers = state.drawers.map { if (it.id == event.drawerId) it.copy(widgets = newWidgets(it.widgets, event), ) else it },
        widgetAsk = null,
    )
    is LauncherEvent.AppClicked -> state
    LauncherEvent.LaunchSucceeded -> closeSearch(state)
    is LauncherEvent.LaunchFailed ->
        state.copy(apps = state.apps.filterNot { it.id == event.id }, reloadRequests = state.reloadRequests + 1)
    is LauncherEvent.DrawersLoaded -> {
        val stored = event.drawers.find { it.id == state.settingsDrawer }?.label
        val reset = stored != null && (state.settingsResync || (stored != state.settingsStored && state.settingsLabel == state.settingsStored))
        state.copy(
            drawers = event.drawers, settingsResync = false, settingsStored = stored ?: state.settingsStored,
            settingsLabel = if (reset) stored!! else state.settingsLabel,
            settingsLabelTruncated = state.settingsLabelTruncated && !reset,
            settingsRejected = state.settingsRejected.takeUnless { reset },
        )
    }
    is LauncherEvent.DrawerClicked ->
        if (state.drawers.find { it.id == event.id }?.pinned == true) state
        else state.copy(expandedDrawer = if (state.expandedDrawer == event.id) null else event.id)
    is LauncherEvent.ShowDialog -> state.copy(dialog = event.dialog, input = "", inputTruncated = false, rejectedLabel = null)
    LauncherEvent.SaveFailed -> state.copy(message = "Couldn't save changes")
    LauncherEvent.SettingsLabelSaveFailed -> state.copy(message = "Couldn't save changes", settingsResync = true)
    LauncherEvent.ClockClicked, LauncherEvent.DateClicked, LauncherEvent.WallpaperPickerRequested -> state
    is LauncherEvent.ActionFailed -> state.copy(message = event.message)
    LauncherEvent.MessageCleared -> state.copy(message = null)
    is LauncherEvent.LabelRejected ->
        state.copy(dialog = event.dialog, input = event.label, inputTruncated = false, rejectedLabel = event.label)
    is LauncherEvent.InputChanged -> {
        val isLabel = state.dialog is Dialog.NewDrawer
        state.copy(input = if (isLabel) event.text.take(MAX_LABEL) else event.text, inputTruncated = isLabel && event.text.length > MAX_LABEL)
    }
    LauncherEvent.DialogDismissed -> state.copy(dialog = null, input = "", rejectedLabel = null)
    // The new drawer arrives through DrawersLoaded once stored.
    is LauncherEvent.NewDrawerConfirmed -> state.copy(dialog = null, input = "")
    LauncherEvent.HistoryWiped -> state.copy(dialog = null, history = emptyList(), viewed = null, chat = reduceChat(state.chat, ChatEvent.NewChat))
    is LauncherEvent.DrawerDeleted -> state.copy(
        drawers = state.drawers.filterNot { it.id == event.id },
        expandedDrawer = state.expandedDrawer.takeUnless { it == event.id },
        settingsDrawer = state.settingsDrawer.takeUnless { it == event.id },
        dialog = null,
        input = "",
    )
    is LauncherEvent.DrawersReordered ->
        state.copy(drawers = event.ids.mapNotNull { id -> state.drawers.find { it.id == id } })
    // Drawers update through DrawersLoaded once stored.
    is LauncherEvent.PackageRemoved -> state.copy(
        settings = state.settings.copy(hotBar = state.settings.hotBar.filterNot { it.component.packageName == event.packageName && it.userSerial == event.userSerial }),
    )
    is LauncherEvent.AppInfoRequested, is LauncherEvent.UninstallRequested -> state.copy(dialog = null, input = "")
    // The hot bar is not editable while Most used is on.
    is HotBarEvent -> if (state.settings.hotBarMostUsed && event !is HotBarEvent.ShowAddChanged && event !is HotBarEvent.MostUsedChanged) state else state.copy(
        settings = state.settings.copy(hotBar = newHotBar(state.settings.hotBar, event), hotBarAdd = (event as? HotBarEvent.ShowAddChanged)?.show ?: state.settings.hotBarAdd, hotBarMostUsed = (event as? HotBarEvent.MostUsedChanged)?.on ?: state.settings.hotBarMostUsed),
        dialog = if (event is HotBarEvent.Add || event is HotBarEvent.Remove) null else state.dialog,
    )
    is DrawerAppsEvent -> state.copy(
        drawers = state.drawers.map { if (it.id == event.drawerId) newApps(it.apps, event).let { apps -> it.copy(apps = apps, quickApp = it.quickApp?.takeIf { q -> q in apps }) } else it },
        dialog = if (event is DrawerAppsEvent.Toggle || event is DrawerAppsEvent.Reorder) state.dialog else null,
        input = if (event is DrawerAppsEvent.Toggle || event is DrawerAppsEvent.Reorder) state.input else "",
    )
}

/** Why the label in the open dialog cannot be used, or null. */
fun labelError(state: LauncherState): String? {
    val taken = state.drawers.any { it.label.trim().equals(state.input.trim(), ignoreCase = true) } ||
        state.rejectedLabel?.equals(state.input.trim(), ignoreCase = true) == true
    return if (taken) "A drawer with this name exists" else null
}

/** Why the label typed on the settings page cannot be used, or null. */
fun settingsLabelError(state: LauncherState): String? {
    val typed = state.settingsLabel.trim()
    val taken = state.drawers.any { it.id != state.settingsDrawer && it.label.trim().equals(typed, ignoreCase = true) } ||
        state.settingsRejected?.equals(typed, ignoreCase = true) == true
    return if (taken) "A drawer with this name exists" else null
}

fun newApps(apps: List<AppId>, event: DrawerAppsEvent): List<AppId> = when (event) {
    is DrawerAppsEvent.Add -> if (event.app in apps) apps else apps + event.app
    is DrawerAppsEvent.Remove -> apps - event.app
    is DrawerAppsEvent.Toggle -> if (event.app in apps) apps - event.app else apps + event.app
    // Reorders the installed apps only; the rest keep their place after them.
    is DrawerAppsEvent.Reorder -> reordered(event.apps, apps)
}

fun newHotBar(apps: List<AppId>, event: HotBarEvent): List<AppId> = when (event) {
    is HotBarEvent.Add -> if (event.app in apps || apps.size >= HOT_BAR_MAX) apps else apps + event.app
    is HotBarEvent.Remove -> apps - event.app
    is HotBarEvent.Toggle -> if (event.app in apps) apps - event.app else newHotBar(apps, HotBarEvent.Add(event.app))
    // Reorders the installed apps only; the rest keep their place after them.
    is HotBarEvent.Reorder -> reordered(event.apps, apps)
    is HotBarEvent.ShowAddChanged, is HotBarEvent.MostUsedChanged -> apps
}

fun newWidgets(widgets: List<DrawerWidget>, event: DrawerWidgetsEvent): List<DrawerWidget> = when (event) {
    is DrawerWidgetsEvent.Add -> widgets + DrawerWidget(event.id, event.provider)
    is DrawerWidgetsEvent.Remove -> widgets.filterNot { it.id == event.id }
    is DrawerWidgetsEvent.SetRows -> widgets.map { if (it.id == event.id) it.copy(rows = event.rows) else it }
    is DrawerWidgetsEvent.Reorder -> event.ids.mapNotNull { id -> widgets.find { it.id == id } }
}

/** Host widget ids no drawer stores, e.g. left by a crash between allocating and storing. */
fun orphanedWidgets(allocated: List<Int>, drawers: List<DrawerContent>): List<Int> =
    allocated - drawers.flatMap { d -> d.widgets.map { it.id } }.toSet()

/** The widget picker's rows: each provider with its app when that has a launcher entry, grouped by app name. */
fun pickerProviders(state: LauncherState): List<Pair<WidgetProvider, AppEntry?>> =
    state.widgetProviders
        .map { provider -> provider to state.apps.find { it.id.component.packageName == provider.component.packageName } }
        .sortedWith(compareBy({ (provider, app) -> (app?.label ?: provider.component.packageName).lowercase() }, { it.first.label.lowercase() }))

/** A widget's provider label, or its package while the provider is unknown. */
fun widgetLabel(state: LauncherState, widget: DrawerWidget) =
    state.widgetProviders.find { it.component == widget.provider }?.label ?: widget.provider.packageName

/** [state] without the fields that change many times a minute (the clock and mic loudness), so screens that don't show them skip those updates. */
fun withoutTicking(state: LauncherState): LauncherState =
    if (state.now == null && state.voiceLevel == 0f) state else state.copy(now = null, voiceLevel = 0f)

/** The drawer's installed apps, in drawer order; uninstalled ones are skipped. */
fun installedApps(drawer: DrawerContent, apps: List<AppEntry>): List<AppEntry> = installedApps(drawer, apps.associateBy { it.id })

/** [installedApps] with the apps already indexed, for callers that look up many drawers. */
fun installedApps(drawer: DrawerContent, byId: Map<AppId, AppEntry>): List<AppEntry> = drawer.apps.mapNotNull { byId[it] }

private val combiningMarks = Regex("\\p{M}+")

/** Lowercased text without accents, so "Café" and "cafe" compare equal. */
fun fold(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD).replace(combiningMarks, "").lowercase()

private val commonSegments = setOf("com", "org", "net", "android", "google")

/** Apps matching [query] ignoring case and accents: label matches first, then package-only matches on a segment prefix; each group keeps the input order. */
fun filterApps(apps: List<AppEntry>, query: String): List<AppEntry> {
    val needle = fold(query.trim())
    val (byLabel, rest) = apps.partition { needle in it.folded }
    val byPackage = rest.filter { app ->
        app.id.component.packageName.lowercase().split('.').any { it !in commonSegments && it.startsWith(needle) }
    }
    return byLabel + byPackage
}

/** Index where a dragged item lands: [from]'s center moved by [dy] among items of the given [heights]. */
fun dropIndex(heights: List<Int>, from: Int, dy: Float): Int {
    var top = 0
    val center = heights.take(from).sum() + heights[from] / 2f + dy
    heights.forEachIndexed { index, h ->
        if (center < top + h) return index
        top += h
    }
    return heights.lastIndex
}

/** Index where a dragged grid cell lands: [from]'s center moved by ([dx], [dy]) in a grid of [cols] equal cells. */
fun gridDropIndex(cols: Int, cellW: Float, cellH: Float, count: Int, from: Int, dx: Float, dy: Float): Int {
    val col = (((from % cols) + 0.5f) * cellW + dx).div(cellW).toInt().coerceIn(0, cols - 1)
    val row = (((from / cols) + 0.5f) * cellH + dy).div(cellH).toInt()
    return (row * cols + col).coerceIn(0, count - 1)
}

/** Slot of the non-dragged item at [index] while item [from] hovers over slot [to]. */
fun slotAfter(from: Int, to: Int, index: Int): Int = when (index) {
    in (from + 1)..to -> index - 1
    in to until from -> index + 1
    else -> index
}

/** Vertical shift of the non-dragged item at [index] while item [from] hovers over slot [to]. */
fun shiftOf(heights: List<Int>, from: Int, to: Int, index: Int): Int = when (index) {
    in (from + 1)..to -> -heights[from]
    in to until from -> heights[from]
    else -> 0
}

/** Scroll speed (px per frame) for a dragged item spanning [top]..[bottom] in a viewport; negative is up. Grows quadratically with depth into the edge [zone]. */
fun edgeScroll(top: Float, bottom: Float, viewTop: Float, viewBottom: Float, zone: Float, maxSpeed: Float): Float {
    fun speed(depth: Float) = maxSpeed * (0.1f + 0.9f * depth.coerceIn(0f, 1f).let { it * it })
    return when {
        top < viewTop + zone -> -speed((viewTop + zone - top) / zone)
        bottom > viewBottom - zone -> speed((bottom - (viewBottom - zone)) / zone)
        else -> 0f
    }
}

/** [named] first, then the rest of [all] in their order. */
fun <T> reordered(named: List<T>, all: List<T>): List<T> = named + (all - named.toSet())

fun <T> moved(list: List<T>, from: Int, to: Int): List<T> =
    list.toMutableList().apply { add(to, removeAt(from)) }

private fun sortApps(apps: List<AppEntry>, order: Comparator<Any>) = apps.sortedWith(compareBy(order) { it.label })

fun isHomeIntent(action: String?, categories: Set<String>?): Boolean =
    action == Intent.ACTION_MAIN && categories?.contains(Intent.CATEGORY_HOME) == true

enum class Swipe { Up, Down, None }

/** Vertical-dominant swipe by distance or fling velocity (px, px/s); negative dy/vy is up. */
fun classifySwipe(dx: Float, dy: Float, vy: Float, minDistance: Float, minVelocity: Float): Swipe = when {
    kotlin.math.abs(dy) < 2 * kotlin.math.abs(dx) -> Swipe.None
    dy < -minDistance || vy < -minVelocity -> Swipe.Up
    dy > minDistance || vy > minVelocity -> Swipe.Down
    else -> Swipe.None
}

/** Whether a drag of ([dx], [dy]) px is clearly horizontal: at least [minDistance] across and twice as far as it is tall. */
fun isHorizontalSwipe(dx: Float, dy: Float, minDistance: Float): Boolean =
    kotlin.math.abs(dx) >= minDistance && kotlin.math.abs(dx) >= 2 * kotlin.math.abs(dy)

/** A tap on a closed drawer, or on any drawer's label ([onLabel]), launches its installed quick app; elsewhere on an open drawer it stays a [LauncherEvent.DrawerClicked]. */
fun drawerTapEvent(state: LauncherState, id: Long, installed: Set<AppId>, bounds: IntRect?, onLabel: Boolean): LauncherEvent {
    val quick = launchableQuickApp(state, id, installed)
    return if (quick != null && (onLabel || !isDrawerOpen(state, id))) LauncherEvent.AppClicked(quick, bounds) else LauncherEvent.DrawerClicked(id)
}

/** The drawer's quick app if it can launch: set, installed and still in the drawer. */
fun launchableQuickApp(state: LauncherState, id: Long, installed: Set<AppId>): AppId? =
    state.drawers.find { it.id == id }?.let { d -> d.quickApp?.takeIf { it in installed && it in d.apps } }

fun isDrawerOpen(state: LauncherState, id: Long) = state.drawers.any { it.id == id && (it.pinned || state.expandedDrawer == id) }

/** Whether the drawer's name is its own tap target: an open drawer with a launchable quick app (a closed drawer launches it from anywhere). */
fun labelLaunchesQuickApp(state: LauncherState, id: Long, installed: Set<AppId>) =
    isDrawerOpen(state, id) && launchableQuickApp(state, id, installed) != null

/** Progress of a press on a drawer: the summed motion, whether the press has turned into a horizontal swipe (claimed: the change is then consumed, so taps stay quiet, even if it ends short), and whether tracking is over ([fire]: open or close it). */
data class SwipeTrack(val dx: Float = 0f, val dy: Float = 0f, val claimed: Boolean = false, val ended: Boolean = false, val fire: Boolean = false)

/** Next step of [track] for one pointer event moving by ([ddx], [ddy]) px; the release step's own movement counts. Claims once horizontal motion passes [touchSlop], fires only at [minDistance]; until claimed it gives up on consumed, vertical-dominant or long presses. */
fun trackSwipe(
    track: SwipeTrack, ddx: Float, ddy: Float, elapsedMs: Long, consumed: Boolean, released: Boolean,
    touchSlop: Float, minDistance: Float, longPressTimeoutMs: Long,
): SwipeTrack {
    if (!track.claimed && (consumed || elapsedMs > longPressTimeoutMs)) return track.copy(ended = true)
    val dx = track.dx + ddx
    val dy = track.dy + ddy
    if (!track.claimed && kotlin.math.abs(dy) >= touchSlop && kotlin.math.abs(dy) * 2 > kotlin.math.abs(dx)) return track.copy(dx = dx, dy = dy, ended = true)
    val claimed = track.claimed || isHorizontalSwipe(dx, dy, touchSlop)
    return SwipeTrack(dx, dy, claimed, released, released && claimed && isHorizontalSwipe(dx, dy, minDistance))
}

/** A refusal turns photos off for the model version that refused; a new version turns them back on. */
private fun photoSettings(state: LauncherState, event: ChatEvent) = when {
    event == ChatEvent.ImagesUnsupported -> state.settings.copy(imagesSupported = false, imagesModel = state.chat.modelVersion)
    event is ChatEvent.ModelChecked && event.check.version != null && state.settings.imagesModel != null && event.check.version != state.settings.imagesModel -> state.settings.copy(imagesSupported = true)
    else -> state.settings
}
