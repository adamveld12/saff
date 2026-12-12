package com.vdhsn.saff.launcher

import android.content.ComponentName
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import java.text.Collator
import java.time.LocalDateTime

/** Wires events and services to the pure reducer; holds no logic of its own. */
class LauncherViewModel(
    private val apps: AppsService,
    private val drawers: DrawersService,
    private val widgets: WidgetHostService,
    private val clock: ClockService,
    private val systemApps: SystemAppsService,
    private val hints: HintService,
    private val actions: ActionsService,
    private val searchSettings: SearchSettingsService,
    private val voice: VoiceService,
    private val assistant: AssistantService,
    private val history: ChatHistoryService,
    private val catalog: CatalogService,
    private val eval: EvalService,
    private val images: ImageService,
    private val calendar: CalendarService,
    wallpaper: WallpaperService,
    initialCollator: Collator,
) : ViewModel() {
    private val _state = MutableStateFlow(initialState(initialCollator))
    private fun initialState(collator: Collator): LauncherState {
        val initial = LauncherState(collator, settings = searchSettings.settings(), recents = searchSettings.recents(), recentsAt = clock.nowMillis(), voiceAvailable = voice.available())
        return if (initial.settings.walkthroughSeen) initial else reduce(initial, LauncherEvent.WalkthroughStarted)
    }
    /** [state] without the clock and mic loudness, which change often and are read by the few composables that show them. */
    val screen: StateFlow<LauncherState> = _state.map(::withoutTicking).distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, withoutTicking(_state.value))
    val now: StateFlow<LocalDateTime?> = _state.map { it.now }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, _state.value.now)
    val voiceLevel: StateFlow<Float> = _state.map { it.voiceLevel }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, _state.value.voiceLevel)

    init {
        viewModelScope.launch {
            // While hidden, package changes are not followed; coming back to the front reloads once.
            // An install or update sends a burst of callbacks; one rescan after the burst covers them all.
            whileVisible { merge(packageChanges(), _state.map { it.reloadRequests }.distinctUntilChanged()) }.collectLatest {
                send(LauncherEvent.AppsLoaded(apps.list()))
            }
        }
        viewModelScope.launch { apps.removedPackages().collect { send(LauncherEvent.PackageRemoved(it.packageName, it.userSerial)) } }
        viewModelScope.launch { drawers.drawers().collect { send(LauncherEvent.DrawersLoaded(it)) } }
        launchIo { drawers.current()?.let { widgets.delete(orphanedWidgets(widgets.allocated(), it)) } }
        viewModelScope.launch { history.chats().collect { send(LauncherEvent.HistoryLoaded(it)) } }
        viewModelScope.launch { whileVisible { wallpaper.darkText() }.collect { send(LauncherEvent.WallpaperColorsChanged(it)) } }
        // Restarting on each resume re-reads permissions the user changed in Settings.
        viewModelScope.launch { whileVisible { actions.deviceState() }.collect { send(LauncherEvent.DeviceStateChanged(it)) } }
        // Search needs fresh resolvable and music state as the query changes, not only on resume.
        viewModelScope.launch { queryChanges().collectLatest { send(LauncherEvent.DeviceStateChanged(actions.deviceState().first())) } }
        viewModelScope.launch {
            _state.map { it.listening }.distinctUntilChanged().collectLatest { listening ->
                if (listening) voice.listen().collect { send(LauncherEvent.VoiceHeard(it)) }
            }
        }
        viewModelScope.launch {
            _state.map { it.permissionAsks to it.permissionAsk?.let { ask -> permissionPages(ask, it.blockedPermissions) } }.distinctUntilChanged().collectLatest { (_, pages) ->
                // Just after a resume, the activity start is dropped if it comes too soon.
                if (!pages.isNullOrEmpty()) delay(PAGE_DELAY_MS)
                if (!pages.isNullOrEmpty() && !actions.open(pages)) send(LauncherEvent.ActionFailed("Couldn't open settings"))
            }
        }
        checkModel()
        // Only an assistant that is handed its history can carry on a chat after the process died.
        launchIo {
            if (searchSettings.settings().assistantBackend == AssistantBackend.Prompt) history.chats().first().firstOrNull()?.let { chat ->
                history.load(chat.id)?.let { send(LauncherEvent.ChatRestored(chat.id, it, chat.lastMessageAt)) }
            }
        }
        launchIo { images.sweep() }
        viewModelScope.launch { searchSettings.changes().collect { send(LauncherEvent.SearchSettingsLoaded(it)) } }
        viewModelScope.launch { searchSettings.recentsChanges().collect { send(LauncherEvent.RecentsChanged(it, clock.nowMillis())) } }
        viewModelScope.launch { assistant.confirmations().collect { send(LauncherEvent.Chat(ChatEvent.ConfirmRequested(it))) } }
        send(LauncherEvent.AllAppsSeenLoaded(hints.allAppsOpened()))
        viewModelScope.launch { whileVisible { clock.ticks() }.collect { send(LauncherEvent.Tick(it)) } }
        // The seek bar moves a second at a time, only while searching with a track playing.
        viewModelScope.launch {
            _state.map { it.searchOpen && it.device.nowPlaying?.let { track -> track.playing && track.durationMs > 0 } == true }.distinctUntilChanged().collectLatest { moving ->
                if (moving) whileVisible { clock.seconds() }.collect { send(LauncherEvent.PositionTick(it)) }
            }
        }
    }

    private var chatJob: Job? = null
    private var graceJob: Job? = null

    private fun endReply() { chatJob?.cancel(); send(LauncherEvent.Chat(ChatEvent.Interrupted)) }
    private var downloadJob: Job? = null
    private var downloadFailures = 0

    /** Runs [flow] from each resume until the next pause. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> whileVisible(flow: () -> Flow<T>): Flow<T> =
        _state.map { it.visible to it.resumes }.distinctUntilChanged().flatMapLatest { (visible, _) -> if (visible) flow() else emptyFlow() }

    @OptIn(FlowPreview::class)
    private fun queryChanges() = _state.map { it.query }.distinctUntilChanged().debounce(QUERY_REFRESH_MS)

    @OptIn(FlowPreview::class)
    private fun packageChanges() = apps.changes().debounce(PACKAGE_DEBOUNCE_MS)

    override fun onCleared() = assistant.close()

    fun send(sent: LauncherEvent) {
        val event = stamped(sent, clock.nowMillis())
        var before = _state.value
        val state = _state.updateAndGet { before = it; reduce(it, event) }
        persist(event, before, state)
        if (event is LauncherEvent.AppClicked) {
            if (apps.launch(event.id, event.bounds)) {
                send(LauncherEvent.LaunchSucceeded)
                searchSettings.recordLaunch(event.id, clock.nowMillis())
            } else {
                send(LauncherEvent.LaunchFailed(event.id))
            }
        }
    }

    /** Stores the effect of [event]; [before] and [state] are the states around reducing it. */
    private fun persist(event: LauncherEvent, before: LauncherState, state: LauncherState) {
        if (!before.settings.walkthroughSeen && state.settings.walkthroughSeen) searchSettings.markWalkthroughSeen()
        when (event) {
            is LauncherEvent.NewDrawerConfirmed -> launchIo {
                reportLabel(drawers.create(event.label, listOfNotNull(event.app)), Dialog.NewDrawer(event.app), event.label)
            }
            is LauncherEvent.LayoutChanged -> launchSave { drawers.setLayout(event.id, event.layout) }
            is LauncherEvent.PinnedChanged -> launchSave { drawers.setPinned(event.id, event.pinned) }
            is LauncherEvent.QuickAppChanged -> launchSave { drawers.setQuickApp(event.id, event.app) }
            is LauncherEvent.ShowLabelsChanged -> launchSave { drawers.setShowLabels(event.id, event.show) }
            is LauncherEvent.SettingsLabelSaved -> launchIo {
                when (drawers.rename(event.id, event.label)) {
                    SaveResult.Saved -> Unit
                    SaveResult.Conflict -> send(LauncherEvent.SettingsLabelRejected(event.id, event.label))
                    SaveResult.Failed -> send(LauncherEvent.SettingsLabelSaveFailed)
                }
            }
            is LauncherEvent.DrawerDeleted -> {
                before.drawers.find { it.id == event.id }?.let { widgets.delete(it.widgets.map { w -> w.id }) }
                launchSave { drawers.delete(event.id) }
            }
            is LauncherEvent.WidgetsAboveChanged -> launchSave { drawers.setWidgetsAbove(event.id, event.above) }
            is LauncherEvent.OpenSettings -> launchIo { send(LauncherEvent.WidgetProvidersLoaded(widgets.providers())) }
            is LauncherEvent.WidgetPicked -> launchIo {
                val id = widgets.allocate()
                if (id == null) send(LauncherEvent.ActionFailed("Couldn't add widget"))
                else if (widgets.bind(id, event.provider)) widgetBound(event.drawerId, id, event.provider) else send(LauncherEvent.WidgetBindRequested(event.drawerId, id, event.provider))
            }
            is LauncherEvent.WidgetResult -> before.widgetAsk?.let { ask ->
                when {
                    !event.ok -> {
                        widgets.delete(listOf(ask.id))
                        send(LauncherEvent.ActionFailed("Widget not added"))
                    }
                    ask is WidgetAsk.Bind -> widgetBound(ask.drawerId, ask.id, ask.provider)
                    else -> send(DrawerWidgetsEvent.Add(ask.drawerId, ask.id, ask.provider))
                }
            }
            is DrawerWidgetsEvent -> {
                if (event is DrawerWidgetsEvent.Remove) widgets.delete(listOf(event.id))
                state.drawers.find { it.id == event.drawerId }?.let { d -> launchSave { drawers.setWidgets(d.id, d.widgets) } }
            }
            is LauncherEvent.DrawersReordered -> launchSave { drawers.setOrder(event.ids) }
            is HotBarEvent -> searchSettings.save(state.settings)
            is DrawerAppsEvent -> state.drawers.find { it.id == event.drawerId }?.let { d -> launchSave { drawers.setApps(d.id, d.apps) } }
            is LauncherEvent.PackageRemoved -> {
                if (widgets.ownsProfile(event.userSerial)) launchIo { drawers.removeWidgetsOf(event.packageName)?.let(widgets::delete) }
                launchSave { drawers.removePackage(event.packageName, event.userSerial) }
                if (before.settings.hotBar != state.settings.hotBar) searchSettings.save(state.settings)
            }
            LauncherEvent.OpenAppsSearch -> hints.markAllAppsOpened()
            is LauncherEvent.WebSearchRequested -> webSearchUrl(state.settings, event.query)?.let {
                if (systemApps.openUrl(it)) send(LauncherEvent.ResultOpened) else send(LauncherEvent.ActionFailed("No browser found"))
            }
            LauncherEvent.ClockClicked -> if (!systemApps.openClock()) send(LauncherEvent.ActionFailed("No clock app found"))
            LauncherEvent.WallpaperPickerRequested -> if (!systemApps.openWallpaperPicker()) send(LauncherEvent.ActionFailed("No wallpaper app found"))
            LauncherEvent.DateClicked -> if (!systemApps.openCalendar()) send(LauncherEvent.ActionFailed("No calendar app found"))
            is LauncherEvent.ActionClicked -> SEARCH_ACTIONS.find { it.id == event.id && !needsInput(it) }?.let { action ->
                actionEffect(action, emptyMap(), state.device).fold({ effect ->
                    if (!actions.perform(effect)) send(LauncherEvent.ActionFailed("Couldn't run ${action.label}"))
                    else if (effect is ActionEffect.Open || effect is ActionEffect.StartIntent) send(LauncherEvent.ResultOpened)
                }, { send(LauncherEvent.ActionFailed(it.message.orEmpty())) })
            }
            is LauncherEvent.VoiceHeard -> if (event.voice == VoiceEvent.Failed) send(LauncherEvent.ActionFailed("Didn't catch that"))
            is LauncherEvent.SearchSettingsChanged -> {
                searchSettings.save(event.settings)
                if (modelChanged(before.settings, event.settings)) checkModel()
            }
            // Frees the on-device model while hidden; it reopens on the next question or check.
            // ML Kit refuses to generate in the background, so stop the reply before it fails.
            LauncherEvent.Paused -> when {
                before.chat.streaming && expectedHandoff(assistant.lastHandoff(), clock.nowMillis()) -> graceJob = viewModelScope.launch {
                    // A tool started another app: give the user time to come back before ending the reply on the tool's result.
                    delay(HANDOFF_GRACE_MS)
                    endReply()
                }
                before.chat.streaming -> endReply()
                canRelease(state.chat, chatJob?.isActive == true, downloadJob?.isActive == true) -> assistant.close()
            }
            LauncherEvent.Resumed -> graceJob?.cancel()
            LauncherEvent.RecentsCleared -> searchSettings.clearRecents()
            is LauncherEvent.ControlChanged -> SEARCH_ACTIONS.find { it.id == event.actionId }?.let { action ->
                // A release means nothing to a control that does not wait for one, so it is not an error there.
                action.onControl(event.key, event.value, before.device).fold({ if (!actions.perform(it)) send(LauncherEvent.ActionFailed("Couldn't run ${action.label}")) }, { if (event.value != ControlValue.Release) send(LauncherEvent.ActionFailed(it.message.orEmpty())) })
            }
            is LauncherEvent.ActionFailed -> viewModelScope.launch { delay(3000); send(LauncherEvent.MessageCleared) }
            LauncherEvent.SaveFailed, LauncherEvent.SettingsLabelSaveFailed -> {
                // Show what is actually stored, undoing optimistic changes.
                launchIo { drawers.current()?.let { send(LauncherEvent.DrawersLoaded(it)) } }
                viewModelScope.launch { delay(3000); send(LauncherEvent.MessageCleared) }
            }
            is LauncherEvent.AppInfoRequested -> apps.openAppInfo(event.id)
            is LauncherEvent.UninstallRequested -> launchIo {
                when (apps.uninstall(event.id)) {
                    UninstallResult.Done -> Unit
                    UninstallResult.Cancelled -> send(LauncherEvent.ActionFailed("Uninstall cancelled"))
                    UninstallResult.Failed -> send(LauncherEvent.ActionFailed("Couldn't uninstall ${state.apps.find { it.id == event.id }?.label ?: "the app"}"))
                }
            }
            is LauncherEvent.SearchTabSelected -> ensureModel(state)
            is LauncherEvent.ChatOpened -> launchIo { history.load(event.id)?.let { send(LauncherEvent.ChatLoaded(event.id, it)) } }
            is LauncherEvent.ChatDeleted -> launchSave { history.delete(event.id) }
            LauncherEvent.HistoryWiped -> launchSave { history.clear() }
            is LauncherEvent.PhotoShared -> launchIo {
                when {
                    !state.settings.imagesSupported -> send(LauncherEvent.ActionFailed(PHOTOS_UNSUPPORTED))
                    assistant.availability().status == ModelStatus.Unavailable -> send(LauncherEvent.ActionFailed("The assistant isn't available, so it can't read the photo"))
                    else -> images.import(event.uri)?.let { send(LauncherEvent.PhotoImported(it)) } ?: send(LauncherEvent.ActionFailed("Couldn't read that photo, or it is over 20 MB"))
                }
            }
            // Swipe-down shows nothing when the setting is off or the assistant is unavailable, but still looks again for the model.
            is LauncherEvent.OpenSearch, is LauncherEvent.PhotoImported, is LauncherEvent.OpenAssistant -> {
                val swipe = event is LauncherEvent.OpenAssistant
                if (state.chat.model == ModelStatus.Unavailable && (!swipe || state.settings.swipeDownAssistant)) checkModel()
                if (!swipe || before != state) ensureModel(state)
            }
            // AICore may not have been ready when the launcher started, so look again.
            LauncherEvent.ModelCheckRequested -> checkModel()
            is LauncherEvent.PermissionResult -> if (event.permission == ActionPermission.Calendar && event.granted) loadCalendars()
            is LauncherEvent.CalendarsLoaded -> if (before.settings != state.settings) searchSettings.save(state.settings)
            // Calendar access can be changed in system settings, and calendars added or removed, while we were away.
            LauncherEvent.Resumed -> if (state.searchSettingsOpen) launchIo {
                val device = actions.deviceState().first()
                send(LauncherEvent.DeviceStateChanged(device))
                if (device.canReadCalendar) loadCalendars()
            }
            LauncherEvent.CatalogRequested -> catalog.open()
            LauncherEvent.EvalRequested -> if (!before.eval.running) viewModelScope.launch { send(LauncherEvent.EvalFinished(eval.run(EVAL_CASES.map { it.request }))) }
            LauncherEvent.WebsiteRequested -> if (!systemApps.openUrl(WEBSITE_URL)) send(LauncherEvent.ActionFailed("No browser found"))
            LauncherEvent.SearchSettingsRequested -> {
                if (state.chat.model == ModelStatus.Unavailable) checkModel()
                discoverTools()
                if (state.device.canReadCalendar) loadCalendars()
            }
            is LauncherEvent.Chat -> when (val chat = event.event) {
                is ChatEvent.Submit, ChatEvent.Retry -> if (accepted(before.chat, state.chat)) {
                    if (startedChat(before.chat, state.chat)) send(LauncherEvent.Chat(ChatEvent.Started(clock.nowMillis())))
                    val photo = state.chat.sentImage
                    chatJob = viewModelScope.launch {
                        try {
                            assistant.ask(questionText(state.chat.messages.last { it.fromUser }.text), photo, state.chat.messages.dropLast(1)).collect { send(LauncherEvent.Chat(chatEventOf(it))) }
                            // Kept until the answer is done, so Retry after an interruption can still read it.
                            photo?.let(images::discard)
                            send(LauncherEvent.Chat(ChatEvent.Done))
                        } catch (e: CancellationException) {
                            // A tool may be waiting for the user.
                            assistant.answer(false)
                            throw e
                        } catch (e: Throwable) {
                            // Throwable, not Exception: a preview SDK can throw Errors (e.g. NoSuchMethodError) that would crash the launcher.
                            android.util.Log.e("SaffAssistant", "Assistant reply failed", e)
                            // ML Kit refuses to generate in the background: during the handoff grace that is the expected end.
                            if (graceJob?.isActive == true) send(LauncherEvent.Chat(ChatEvent.Interrupted))
                            else send(LauncherEvent.Chat(ChatEvent.Failed("${e::class.java.simpleName}: ${e.message}")))
                        }
                    }
                }
                is ChatEvent.ModelChecked -> { if (state.settings != before.settings) searchSettings.save(state.settings); ensureModel(state) }
                ChatEvent.ImagesUnsupported -> searchSettings.save(state.settings)
                ChatEvent.Done, is ChatEvent.TurnsExhausted -> saveChat(state.chat)
                ChatEvent.Confirmed -> assistant.answer(true)
                ChatEvent.Rejected -> assistant.answer(false)
                // Cancelling also answers no to a tool waiting for the user.
                ChatEvent.Stop -> if (before.chat.streaming) { chatJob?.cancel(); saveChat(state.chat) }
                else -> Unit
            }
            else -> Unit
        }
        // A photo that was detached or replaced is no longer needed; a sent one moves to sentImage.
        before.chat.image?.takeIf { it != state.chat.image && it != state.chat.sentImage }?.let(images::discard)
        // A sent photo is dropped by a new chat, a stop, or a question that replaces it.
        before.chat.sentImage?.takeIf { it != state.chat.sentImage && it != state.chat.image }?.let(images::discard)
        if (chatEnded(before.chat, state.chat)) {
            chatJob?.cancel()
            assistant.newChat()
            // A wipe resets the chat without keeping it.
            if (event != LauncherEvent.HistoryWiped) saveChat(before.chat)
        }
    }

    private fun saveChat(chat: ChatState) = _state.value.settings.let { settings ->
        savedChat(chat)?.takeIf { shouldSave(it.messages, settings) }?.let { saved -> launchSave { history.save(saved, settings.historyLimit.max) } }
    }

    private fun checkModel() {
        viewModelScope.launch {
            send(LauncherEvent.Chat(ChatEvent.ModelChecked(assistant.availability())))
        }
    }

    private fun loadCalendars() = launchIo { send(LauncherEvent.CalendarsLoaded(calendar.calendars())) }

    /** Looks up the assistant's tools for the settings screen, the only place that shows them; not at start. */
    private fun discoverTools() {
        viewModelScope.launch {
            val tools = try { describeTools(assistant.toolNames()) } catch (e: CancellationException) { throw e } catch (e: Exception) { "Tools: ${e::class.java.name}: ${e.message}" }
            send(LauncherEvent.Chat(ChatEvent.ToolsDiscovered(tools)))
        }
    }

    /** Follows a download already under way, or starts one once the Assistant tab is open, and shows its progress. */
    private fun ensureModel(state: LauncherState) {
        if (!shouldDownload(state) || downloadJob?.isActive == true) return
        downloadJob = viewModelScope.launch {
            try {
                assistant.download().collect { send(LauncherEvent.Chat(ChatEvent.DownloadProgressed(it))) }
                downloadFailures = 0
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                send(LauncherEvent.Chat(ChatEvent.Failed(e.message ?: "The model download failed")))
                // Not a hot loop: the next check retries after a pause.
                delay(retryDelayMs(downloadFailures++))
            }
            downloadJob = null
            send(LauncherEvent.Chat(ChatEvent.ModelChecked(assistant.availability())))
        }
    }

    private fun reportLabel(result: SaveResult, dialog: Dialog, label: String) = when (result) {
        SaveResult.Saved -> Unit
        SaveResult.Conflict -> send(LauncherEvent.LabelRejected(dialog, label))
        SaveResult.Failed -> send(LauncherEvent.SaveFailed)
    }

    /** Runs a write; its failure shows the save-failed notice. */
    /** A bound widget goes on to its setup screen if it has one, else into the drawer. */
    private fun widgetBound(drawerId: Long, id: Int, provider: ComponentName) =
        send(if (widgets.configureIntent(id) != null) LauncherEvent.WidgetConfigureRequested(drawerId, id, provider) else DrawerWidgetsEvent.Add(drawerId, id, provider))

    private fun launchSave(block: suspend () -> Boolean) = launchIo { if (!block()) send(LauncherEvent.SaveFailed) }

    private fun launchIo(block: suspend () -> Unit) { viewModelScope.launch { block() } }

    suspend fun icon(id: AppId): ImageBitmap? = apps.icon(id)

    fun cachedIcon(id: AppId): ImageBitmap? = apps.cachedIcon(id)
}

/** Quiet time after the last package change before the apps are rescanned. */
private const val PACKAGE_DEBOUNCE_MS = 500L
private const val QUERY_REFRESH_MS = 300L

/** How long after an ask the Settings page opens. */
private const val PAGE_DELAY_MS = 300L

/** Pause before a failed model download is tried again: 10 s, doubling per failure, at most 15 min. */
fun retryDelayMs(failures: Int) = minOf(10_000L shl minOf(failures, 7), 15 * 60_000L)

/** The model can be closed: no conversation to keep, no reply or download running. */
fun canRelease(chat: ChatState, replying: Boolean, downloading: Boolean) = chat.messages.isEmpty() && !replying && !downloading

private const val WEBSITE_URL = "https://adamveld12.github.io/saff/"
