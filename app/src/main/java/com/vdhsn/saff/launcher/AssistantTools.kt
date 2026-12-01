package com.vdhsn.saff.launcher

import android.provider.AlarmClock
import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionAccessLevel
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import androidx.appfunctions.ExperimentalAppFunctionsApi
import androidx.appfunctions.metadata.AppFunctionMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.ZoneId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The assistant's tools: thin calls into the launcher's services. Drawers and apps are named by their label. */
@OptIn(ExperimentalAppFunctionsApi::class)
@RequiresApi(36)
@AppFunctionServiceEntryPoint(serviceName = "SaffAppFunctionService", appFunctionXmlFileName = "saff_app_functions")
abstract class AssistantTools : AppFunctionService() {
    private val app get() = application as SaffApp

    /** Runs [action] only once the user agrees, when the approval setting asks for [tool]. */
    private suspend fun confirmed(tool: String, args: Map<String, String>, renames: List<Pair<String, String>> = emptyList(), tier: ApprovalTier = toolTier(tool), action: suspend () -> String) =
        if (needsConfirmation(tool, app.searchSettings.settings().assistantApproval, tier) &&
            !app.confirmations.confirm(Confirmation(tool, args, renames))
        ) "Cancelled by the user" else action()

    // The agent can run several calls at once, and each read-modify-write of a drawer would overwrite the others.
    // [hotBar] also finds the home hot bar, which only the tools about a drawer's apps accept.
    private suspend fun drawer(label: String, hotBar: Boolean = false, then: suspend (DrawerContent) -> String) = drawerWrites.withLock { drawerUnlocked(label, hotBar, then) }

    /** For callers that already hold [drawerWrites]. */
    private suspend fun drawerUnlocked(label: String, hotBar: Boolean = false, then: suspend (DrawerContent) -> String): String {
        if (!hotBar && isHotBar(label)) return HOT_BAR_REFUSAL
        val all = app.drawers.current().orEmpty()
        return drawerNamed(if (hotBar) withHotBar(all, app.searchSettings.settings(), app.apps.cached(), app.searchSettings.recents(), app.clock.nowMillis()) else all, label)?.let { then(it) } ?: "No drawer named $label"
    }

    /** Stores [apps] as the apps of [d]: the hot bar lives in the search settings, a drawer in its own store. */
    private suspend fun saveApps(d: DrawerContent, apps: List<AppId>) =
        if (d.id == HOT_BAR_ID && app.searchSettings.settings().hotBarMostUsed) HOT_BAR_MOST_USED_REFUSAL
        else if (d.id == HOT_BAR_ID) { app.searchSettings.save(app.searchSettings.settings().copy(hotBar = apps)); describeWrite(true) }
        else describeWrite(app.drawers.setApps(d.id, apps))

    private suspend fun renamed(d: DrawerContent, name: String) = if (alreadyNamed(d, name)) "Already named ${d.label}" else named(name) { describeSave(app.drawers.rename(d.id, it)) }

    private suspend fun named(name: String, then: suspend (String) -> String) =
        if (isHotBar(name)) "$HOT_BAR_LABEL is reserved for the hot bar" else name.trim().take(MAX_LABEL).ifEmpty { null }?.let { then(it) } ?: "Name can't be empty"

    private suspend fun drawerApp(label: String, name: String, then: suspend (DrawerContent, AppEntry) -> String) =
        drawer(label, hotBar = true) { d -> appNamed(app.apps.cached(), name)?.let { then(d, it) } ?: "No installed app named $name" }

    /** Lists every drawer with how many apps it holds. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun listDrawers(): String = withHotBar(app.drawers.current().orEmpty(), app.searchSettings.settings(), app.apps.cached(), app.searchSettings.recents(), app.clock.nowMillis()).joinToString("\n") { "${it.label}: ${it.apps.size} apps${pinnedNote(it)}" }.ifEmpty { "No drawers" }

    /**
     * Shows one drawer: its layout and its apps in order.
     *
     * @param drawer The drawer's name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun getDrawer(drawer: String): String = drawer(drawer, hotBar = true) { describeDrawer(it, app.apps.cached()) }

    /**
     * Creates an empty drawer at the end of the list.
     *
     * @param name The new drawer's name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun createDrawer(name: String): String = confirmed("createDrawer", mapOf("name" to name)) { named(name) { drawerWrites.withLock { describeSave(app.drawers.create(it, emptyList())) } } }

    /**
     * Renames a drawer.
     *
     * @param drawer The drawer's current name
     * @param name The new name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun renameDrawer(drawer: String, name: String): String = renameDrawers(listOf(drawer), listOf(name))

    /**
     * Renames several drawers at once, asking the user once. Prefer this over repeated renameDrawer calls.
     *
     * @param drawers The drawers' current names
     * @param names The new names, in the same order as drawers
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun renameDrawers(drawers: List<String>, names: List<String>): String {
        if (drawers.size != names.size) return "drawers and names must have the same length"
        val all = app.drawers.current().orEmpty()
        val (same, changes) = drawers.zip(names).partition { (label, name) -> alreadyNamed(drawerNamed(all, label), name) }
        val done = if (changes.isEmpty()) emptyList() else listOf(confirmed("renameDrawers", emptyMap(), changes.map { (label, name) -> label to name.trim() }) {
            drawerWrites.withLock { changes.map { (label, name) -> "$label: " + drawerUnlocked(label) { renamed(it, name) } }.joinToString("\n") }
        })
        return (same.map { (_, name) -> "Already named ${name.trim()}" } + done).joinToString("\n")
    }

    /**
     * Sets how a drawer shows its apps.
     *
     * @param drawer The drawer's name
     * @param layout Either ROWS or COLUMNS
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun setDrawerLayout(drawer: String, layout: String): String = confirmed("setDrawerLayout", mapOf("drawer" to drawer, "layout" to layout)) {
        drawer(drawer) { d -> enumNamed<DrawerLayout>(layout)?.let { describeWrite(app.drawers.setLayout(d.id, it)) } ?: "Layout must be ROWS or COLUMNS" }
    }

    /**
     * Pins a drawer open on the home screen, or unpins it.
     *
     * @param drawer The drawer's name
     * @param pinned True to pin it open, false to unpin it
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun setDrawerPinned(drawer: String, pinned: Boolean): String =
        confirmed("setDrawerPinned", mapOf("drawer" to drawer, "pinned" to pinned.toString())) { drawer(drawer) { describeWrite(app.drawers.setPinned(it.id, pinned)) } }

    /**
     * Shows or hides the app names under the icons in a drawer on the home screen.
     *
     * @param drawer The drawer's name
     * @param show True to show the app names, false to hide them
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun setDrawerLabels(drawer: String, show: Boolean): String =
        confirmed("setDrawerLabels", mapOf("drawer" to drawer, "show labels" to show.toString())) { drawer(drawer) { describeWrite(app.drawers.setShowLabels(it.id, show)) } }

    /**
     * Deletes a drawer; the apps stay installed.
     *
     * @param drawer The drawer's name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun deleteDrawer(drawer: String): String =
        confirmed("deleteDrawer", mapOf("drawer" to drawer)) { drawer(drawer) { describeWrite(app.drawers.delete(it.id)) } }

    /**
     * Adds an installed app to the end of a drawer, or to the Hot bar (at most 5 apps).
     *
     * @param drawer The drawer's name
     * @param app The app's name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun addAppToDrawer(drawer: String, app: String): String = addAppsToDrawer(drawer, listOf(app))

    /**
     * Adds several installed apps to the end of a drawer or the Hot bar (at most 5 apps) at once. Prefer this over repeated addAppToDrawer calls.
     *
     * @param drawer The drawer's name
     * @param apps The apps' names
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun addAppsToDrawer(drawer: String, apps: List<String>): String = confirmed("addAppsToDrawer", mapOf("drawer" to drawer, "apps" to apps.joinToString())) {
        drawer(drawer, hotBar = true) { d ->
            val found = apps.associateWith { appNamed(app.apps.cached(), it) }
            val added = found.values.filterNotNull().fold(d.apps) { all, a -> if (d.id == HOT_BAR_ID) newHotBar(all, HotBarEvent.Add(a.id)) else newApps(all, DrawerAppsEvent.Add(d.id, a.id)) }
            val saved = saveApps(d, added)
            found.entries.joinToString("\n") { (name, a) ->
                "$name: " + when { a == null -> "No installed app named $name"; a.id in d.apps -> "Already in ${d.label}"; a.id !in added -> "${d.label} is full (max $HOT_BAR_MAX apps)"; else -> saved }
            }
        }
    }

    /**
     * Removes an app from a drawer or the Hot bar; the app stays installed.
     *
     * @param drawer The drawer's name
     * @param app The app's name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun removeAppFromDrawer(drawer: String, app: String): String = confirmed("removeAppFromDrawer", mapOf("drawer" to drawer, "app" to app)) {
        drawerApp(drawer, app) { d, a -> saveApps(d, newApps(d.apps, DrawerAppsEvent.Remove(d.id, a.id))) }
    }

    /** Lists the names of all installed apps. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun listInstalledApps(): String = app.apps.cached().joinToString { it.label }

    /**
     * Puts the drawers in a new order; drawers not named keep their order after the named ones.
     *
     * @param drawers Drawer names, first to last
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun reorderDrawers(drawers: List<String>): String = confirmed("reorderDrawers", mapOf("order" to drawers.joinToString())) { drawerWrites.withLock {
        val all = app.drawers.current().orEmpty()
        val named = drawers.mapNotNull { drawerNamed(all, it) }.distinct()
        describeWrite(app.drawers.setOrder(reordered(named, all).map { it.id }))
    } }

    /**
     * Puts the apps of a drawer in a new order; apps not named keep their order after the named ones.
     *
     * @param drawer The drawer's name
     * @param apps App names, first to last
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun reorderAppsInDrawer(drawer: String, apps: List<String>): String = confirmed("reorderAppsInDrawer", mapOf("drawer" to drawer, "order" to apps.joinToString())) { drawer(drawer, hotBar = true) { d ->
        val installed = app.apps.cached()
        saveApps(d, newApps(d.apps, DrawerAppsEvent.Reorder(d.id, apps.mapNotNull { appNamed(installed, it)?.id }.distinct())))
    } }

    /** Shows each app's usage score (recent launches count most) and when it was last launched, most used first. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun getAppUsage(): String = describeUsage(app.searchSettings.recents(), app.apps.cached(), app.clock.nowMillis(), app.searchSettings.settings().halfLife)

    /** Gives the current local date and time. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun getDatetime(): String = app.clock.ticks().first().toString()

    /** Shows the launcher's search settings. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun getSearchSettings(): String = describeSettings(app.searchSettings.settings())

    /**
     * Changes one search setting.
     *
     * @param name One of engine, apps, actions, web, defaultTab, halfLife, hotBarMostUsed, appLayout, historyLimit, chatResume, multiTurnOnly or focusOnSwipe
     * @param value For engine: Google, DuckDuckGo, Bing, Brave or Perplexity. For apps, actions and web: true or false. For halfLife: ThreeDays, Week or Month (how fast old launches stop counting toward app ranking). For hotBarMostUsed: true or false (fill the home hot bar with the most used apps instead of the picked ones). For defaultTab: All, Apps, Actions or Assistant. For appLayout: ROWS or COLUMNS. For historyLimit: None, Thirty, Hundred or All (how many past chats to keep; None turns the chat list off). For chatResume: Always, After30s, After1m, After5m or Never (when reopening search starts a new chat). For multiTurnOnly: true or false (only keep chats with at least two questions). For focusOnSwipe: true or false (show the keyboard when search is opened by swiping up)
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun setSearchSetting(name: String, value: String): String = confirmed("setSearchSetting", mapOf("name" to name, "value" to value)) {
        applySetting(app.searchSettings.settings(), name, value).fold({ app.searchSettings.save(it); "Done" }, { it.message.orEmpty() })
    }

    /**
     * Looks up apps, actions and the web search link inside the launcher, like the search bar. Opens nothing; use openWebSearch for that.
     *
     * @param query The text to search for
     * @param tab One of All, Apps or Actions
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun search(query: String, tab: String): String = describeSearch(query, tab, app.apps.cached(), availableActions(app.actions.deviceState().first(), withInput = true), app.searchSettings.recents(), app.clock.nowMillis(), app.searchSettings.settings())

    /**
     * Finds device actions by keywords, like the search bar does, such as torch, brightness, map, call, text or music. Gives up to 5 as "id: label (now state, for toggles and sliders); parameter: description", required parameters starred. Run one with runAction.
     *
     * @param query A few words, such as torch or navigate home
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun findActions(query: String): String {
        val device = app.actions.deviceState().first()
        return describeActions(rankedActions(availableActions(device, withInput = true), query).take(MAX_FOUND_ACTIONS).map { it.second }, device)
    }

    /**
     * Runs a device action found with findActions: toggles the torch, sets brightness, opens maps, the dialer, a text or email draft, or the share sheet, or controls music.
     *
     * @param id The action's id, as findActions shows it
     * @param args The action's parameters as a JSON object of text values, for example {"query": "coffee near me"}; {} when it has none
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun runAction(id: String, args: String): String {
        val device = app.actions.deviceState().first()
        val action = availableActions(device, withInput = true).find { it.id == id.trim() } ?: return "No action with id $id"
        val parsed = parseArgs(args) ?: return "args must be a JSON object of text values"
        val effect = actionEffect(action, parsed, device).getOrElse { return it.message.orEmpty() }
        return confirmed("runAction", mapOf("action" to action.label) + parsed, tier = action.tier) {
            if (effect is ActionEffect.Open || effect is ActionEffect.StartIntent) handoff()
            actionOutcome(action, parsed, effect, device, app.actions.perform(effect))
        }
    }

    /**
     * Opens an installed app.
     *
     * @param app The app's name, as listInstalledApps shows it
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun openApp(app: String): String {
        val entry = appNamed(this.app.apps.cached(), app) ?: return "No installed app named $app"
        handoff()
        if (!this.app.apps.launch(entry.id, null)) return "Couldn't open ${entry.label}"
        this.app.searchSettings.recordLaunch(entry.id, this.app.clock.nowMillis())
        return "Opened ${entry.label}"
    }

    /**
     * Opens a web search for the query in the browser, using the search engine set in Search settings.
     *
     * @param query What to search the web for
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun openWebSearch(query: String): String =
        webSearchUrl(app.searchSettings.settings(), query)?.let { handoff(); if (app.systemApps.openUrl(it)) "Opened $it" else "No browser found" }
            ?: "Web search is off in Search settings"

    /** Notes that the tool about to run starts another app, so the launcher pausing is expected. */
    private fun handoff() = app.turnLog.handoff(app.clock.nowMillis())

    private suspend fun clock(request: Result<ClockRequest>, done: String) =
        request.fold({ handoff(); if (app.systemApps.clock(it)) done else "No clock app can handle this" }, { it.message.orEmpty() })

    /** Refuses a call identical to one already sent this turn; [call] is its tool and arguments. */
    private suspend fun oncePerTurn(call: String, action: suspend () -> String) = if (app.turnLog.seen(call)) "Already sent that this turn" else action()

    /**
     * Starts a countdown timer in the clock app, without opening it.
     *
     * @param seconds How long the timer runs, in seconds (1 to 86400)
     * @param label What the timer is for; may be empty
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun setTimer(seconds: Int, label: String): String =
        oncePerTurn("setTimer $seconds $label") {
            confirmed("setTimer", mapOf("seconds" to seconds.toString(), "label" to label)) { clock(timerRequest(seconds, label), "Sent the $seconds second timer to the clock app").also { app.turnLog.record("setTimer $seconds $label") } }
        }

    /**
     * Sets an alarm in the clock app, without opening it.
     *
     * @param hour The hour in 24 hour time (0 to 23)
     * @param minute The minute (0 to 59)
     * @param label What the alarm is for; may be empty
     * @param days Comma separated days to repeat on: full names (Monday), 3 letter abbreviations (Mon) or weekdays, weekends, daily; empty rings once
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun setAlarm(hour: Int, minute: Int, label: String, days: String): String =
        oncePerTurn("setAlarm $hour $minute $label $days") {
            confirmed("setAlarm", mapOf("time" to "%02d:%02d".format(hour, minute), "label" to label, "days" to days)) { clock(alarmRequest(hour, minute, label, days), "Sent the %02d:%02d alarm to the clock app".format(hour, minute)).also { app.turnLog.record("setAlarm $hour $minute $label $days") } }
        }

    /** Opens the clock app on its timers, to see or cancel them; they can't be listed or cancelled from here. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun showTimers(): String = clock(Result.success(ClockRequest(AlarmClock.ACTION_SHOW_TIMERS)), "Opened the clock app's timers")

    /** Opens the clock app on its alarms, to see or cancel them; they can't be listed or cancelled from here. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun showAlarms(): String = clock(Result.success(ClockRequest(AlarmClock.ACTION_SHOW_ALARMS)), "Opened the clock app's alarms")

    /** Runs [read] with the calendars the user enabled, off the main thread; says so when calendar access is off. */
    private suspend fun calendarRead(read: (Set<Long>?) -> String) =
        try { withContext(Dispatchers.IO) { read(app.searchSettings.settings().calendarIds) } } catch (_: SecurityException) { CALENDAR_OFF }

    /**
     * Lists the calendar events between two times, soonest first, with the number in brackets that getEvent takes.
     *
     * @param from Start, an ISO-8601 local date-time like 2026-12-01T09:00, or a date
     * @param to End, in the same form; a date alone includes that whole day
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun listEvents(from: String, to: String): String {
        val zone = ZoneId.systemDefault()
        return timeRange(from, to, zone)?.let { (start, end) -> calendarRead { describeEvents(app.calendar.instances(start, end, it), zone) } } ?: BAD_TIME
    }

    /**
     * Finds calendar events whose title, location or description contains some text.
     *
     * @param query The text to look for
     * @param from Start of the search, in the form listEvents takes; empty for now
     * @param to End of the search, in the same form; empty for 90 days after the start
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun findEvents(query: String, from: String, to: String): String {
        val zone = ZoneId.systemDefault()
        return searchRange(from, to, zone, app.clock.nowMillis())?.let { (start, end) -> calendarRead { describeEvents(matching(app.calendar.instances(start, end, it), query), zone) } } ?: BAD_TIME
    }

    /**
     * Shows one calendar event: its time, place, notes, video call link and calendar.
     *
     * @param id The event's number, as listEvents and findEvents show it in brackets
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun getEvent(id: Long): String {
        val now = app.clock.nowMillis()
        return calendarRead { ids ->
            occurrence(app.calendar.instances(now - GET_EVENT_DAYS * DAY_MILLIS, now + GET_EVENT_DAYS * DAY_MILLIS, ids, id), now)?.let { describeEvent(it, ZoneId.systemDefault()) } ?: "No event with number $id"
        }
    }

    /**
     * Opens the calendar app with a new event filled in; the user taps Save to add it. Nothing is added until then.
     *
     * @param title The event's title
     * @param start Start, an ISO-8601 local date-time like 2026-12-01T09:00; for an all-day event a date like 2026-12-01
     * @param end End, in the same form
     * @param allDay True for an all-day event; start and end are then the first and last day
     * @param location Where it happens; may be empty
     * @param notes Notes for the event; may be empty
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun createEvent(title: String, start: String, end: String, allDay: Boolean, location: String, notes: String): String =
        eventExtras(title, start, end, allDay, location, notes, ZoneId.systemDefault()).fold(
            { handoff(); app.systemApps.insertEvent(it).fold({ "Opened the calendar app with the event filled in; tap Save to add it." }, { e -> if (e is SecurityException) "The calendar app refused to open the event" else "No calendar app found" }) },
            { it.message.orEmpty() },
        )

    private companion object {
        val drawerWrites = Mutex()
        const val MAX_FOUND_ACTIONS = 5
    }
}
