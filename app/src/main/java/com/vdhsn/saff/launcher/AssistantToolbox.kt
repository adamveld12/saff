package com.vdhsn.saff.launcher

import android.provider.AlarmClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.ZoneId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The assistant's tools: thin calls into the launcher's services, shared by the app functions and the prompt API chat. Drawers and apps are named by their label. */
class AssistantToolbox(private val app: SaffApp) {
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

    suspend fun listDrawers(): String = withHotBar(app.drawers.current().orEmpty(), app.searchSettings.settings(), app.apps.cached(), app.searchSettings.recents(), app.clock.nowMillis()).joinToString("\n") { "${it.label}: ${it.apps.size} apps${pinnedNote(it)}" }.ifEmpty { "No drawers" }

    suspend fun getDrawer(drawer: String): String = drawer(drawer, hotBar = true) { describeDrawer(it, app.apps.cached()) }

    /** Creates a drawer holding the installed ones of [apps]; any name that matches no installed app is reported. */
    suspend fun createDrawer(name: String, apps: List<String> = emptyList()): String =
        confirmed("createDrawer", mapOf("name" to name) + (if (apps.isEmpty()) emptyMap() else mapOf("apps" to apps.joinToString()))) {
            named(name) { label ->
                val found = apps.associateWith { appNamed(app.apps.cached(), it) }
                val saved = drawerWrites.withLock { describeSave(app.drawers.create(label, found.values.filterNotNull().map { it.id }.distinct())) }
                (listOf(saved) + found.filterValues { it == null }.keys.map { "No installed app named $it" }).joinToString("\n")
            }
        }

    suspend fun renameDrawer(drawer: String, name: String): String = renameDrawers(listOf(drawer), listOf(name))

    suspend fun renameDrawers(drawers: List<String>, names: List<String>): String {
        if (drawers.size != names.size) return "drawers and names must have the same length"
        val all = app.drawers.current().orEmpty()
        val (same, changes) = drawers.zip(names).partition { (label, name) -> alreadyNamed(drawerNamed(all, label), name) }
        val done = if (changes.isEmpty()) emptyList() else listOf(confirmed("renameDrawers", emptyMap(), changes.map { (label, name) -> label to name.trim() }) {
            drawerWrites.withLock { changes.map { (label, name) -> "$label: " + drawerUnlocked(label) { renamed(it, name) } }.joinToString("\n") }
        })
        return (same.map { (_, name) -> "Already named ${name.trim()}" } + done).joinToString("\n")
    }

    suspend fun setDrawerLayout(drawer: String, layout: String): String = confirmed("setDrawerLayout", mapOf("drawer" to drawer, "layout" to layout)) {
        drawer(drawer) { d -> enumNamed<DrawerLayout>(layout)?.let { describeWrite(app.drawers.setLayout(d.id, it)) } ?: "Layout must be ROWS or COLUMNS" }
    }

    suspend fun setDrawerPinned(drawer: String, pinned: Boolean): String =
        confirmed("setDrawerPinned", mapOf("drawer" to drawer, "pinned" to pinned.toString())) { drawer(drawer) { describeWrite(app.drawers.setPinned(it.id, pinned)) } }

    suspend fun setDrawerLabels(drawer: String, show: Boolean): String =
        confirmed("setDrawerLabels", mapOf("drawer" to drawer, "show labels" to show.toString())) { drawer(drawer) { describeWrite(app.drawers.setShowLabels(it.id, show)) } }

    suspend fun deleteDrawer(drawer: String): String =
        confirmed("deleteDrawer", mapOf("drawer" to drawer)) { drawer(drawer) { describeWrite(app.drawers.delete(it.id)) } }

    suspend fun addAppToDrawer(drawer: String, app: String): String = addAppsToDrawer(drawer, listOf(app))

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

    suspend fun removeAppFromDrawer(drawer: String, app: String): String = confirmed("removeAppFromDrawer", mapOf("drawer" to drawer, "app" to app)) {
        drawerApp(drawer, app) { d, a -> saveApps(d, newApps(d.apps, DrawerAppsEvent.Remove(d.id, a.id))) }
    }

    suspend fun listInstalledApps(): String = app.apps.cached().joinToString { it.label }

    suspend fun reorderDrawers(drawers: List<String>): String = confirmed("reorderDrawers", mapOf("order" to drawers.joinToString())) { drawerWrites.withLock {
        val all = app.drawers.current().orEmpty()
        val named = drawers.mapNotNull { drawerNamed(all, it) }.distinct()
        describeWrite(app.drawers.setOrder(reordered(named, all).map { it.id }))
    } }

    suspend fun reorderAppsInDrawer(drawer: String, apps: List<String>): String = confirmed("reorderAppsInDrawer", mapOf("drawer" to drawer, "order" to apps.joinToString())) { drawer(drawer, hotBar = true) { d ->
        val installed = app.apps.cached()
        saveApps(d, newApps(d.apps, DrawerAppsEvent.Reorder(d.id, apps.mapNotNull { appNamed(installed, it)?.id }.distinct())))
    } }

    suspend fun getAppUsage(): String = describeUsage(app.searchSettings.recents(), app.apps.cached(), app.clock.nowMillis(), app.searchSettings.settings().halfLife)

    suspend fun getDatetime(): String = app.clock.ticks().first().toString()

    suspend fun getLauncherTips(): String = describeTips(TIPS)

    suspend fun getSearchSettings(): String = describeSettings(app.searchSettings.settings())

    suspend fun setSearchSetting(name: String, value: String): String = confirmed("setSearchSetting", mapOf("name" to name, "value" to value)) {
        applySetting(app.searchSettings.settings(), name, value).fold({ app.searchSettings.save(it); "Done" }, { it.message.orEmpty() })
    }

    /** Lists what the launcher search finds; with [run] and an action on top, runs that action first (setting `on` when the query says on or off, else toggling) and gives its outcome before the other results. */
    suspend fun search(query: String, tab: String, run: Boolean = false): String {
        val results = search(query, enumNamed<SearchTab>(tab) ?: SearchTab.All, app.apps.cached(), availableActions(app.actions.deviceState().first(), withInput = true), app.searchSettings.recents(), app.clock.nowMillis(), app.searchSettings.settings())
        val top = (results.firstOrNull() as? SearchResult.Action)?.action?.takeIf { run }
        return if (top == null) describeSearch(results) else "${top.label}: ${runAction(top.id, onOffArgs(top, query))}\n" + describeSearch(results.drop(1))
    }

    suspend fun findActions(query: String): String {
        val device = app.actions.deviceState().first()
        return describeActions(rankedActions(availableActions(device, withInput = true), query).take(MAX_FOUND_ACTIONS).map { it.second }, device)
    }

    /** One step for a device action: without [args] only shows what [request] matches with the current state; with [args] runs the one clear match and says what the state is now. */
    suspend fun deviceAction(request: String, args: String): String {
        val device = app.actions.deviceState().first()
        val ranked = rankedActions(availableActions(device, withInput = true), request)
        val match = ranked.firstOrNull()?.takeIf { args.isNotBlank() && (ranked.size == 1 || it.first < ranked[1].first) }?.second
            ?: return describeActions(ranked.take(MAX_FOUND_ACTIONS).map { it.second }, device) + if (ranked.isEmpty()) "" else "\nTo run one, call deviceAction again with args."
        val outcome = runAction(match.id, args)
        val effect = actionEffect(match, parseArgs(args).orEmpty(), device).getOrNull()
        return if (outcome == "Done" && effect != null) stateOf(match, withEffect(device, effect))?.let { "Done; now $it" } ?: outcome else outcome
    }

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

    suspend fun openApp(app: String): String {
        val entry = appNamed(this.app.apps.cached(), app) ?: return "No installed app named $app"
        handoff()
        if (!this.app.apps.launch(entry.id, null)) return "Couldn't open ${entry.label}"
        this.app.searchSettings.recordLaunch(entry.id, this.app.clock.nowMillis())
        return "Opened ${entry.label}"
    }

    suspend fun openWebSearch(query: String): String =
        webSearchUrl(app.searchSettings.settings(), query)?.let { handoff(); if (app.systemApps.openUrl(it)) "Opened $it" else "No browser found" }
            ?: "Web search is off in Search settings"

    /** Notes that the tool about to run starts another app, so the launcher pausing is expected. */
    private fun handoff() = app.turnLog.handoff(app.clock.nowMillis())

    private suspend fun clock(request: Result<ClockRequest>, done: String) =
        request.fold({ handoff(); if (app.systemApps.clock(it)) done else "No clock app can handle this" }, { it.message.orEmpty() })

    /** Refuses a call identical to one already sent this turn; [call] is its tool and arguments. */
    private suspend fun oncePerTurn(call: String, action: suspend () -> String) = if (app.turnLog.seen(call)) "Already sent that this turn" else action()

    suspend fun setTimer(seconds: Int, label: String): String =
        oncePerTurn("setTimer $seconds $label") {
            confirmed("setTimer", mapOf("seconds" to seconds.toString(), "label" to label)) { clock(timerRequest(seconds, label), "Sent the $seconds second timer to the clock app").also { app.turnLog.record("setTimer $seconds $label") } }
        }

    suspend fun setAlarm(hour: Int, minute: Int, label: String, days: String): String =
        oncePerTurn("setAlarm $hour $minute $label $days") {
            confirmed("setAlarm", mapOf("time" to "%02d:%02d".format(hour, minute), "label" to label, "days" to days)) { clock(alarmRequest(hour, minute, label, days), "Sent the %02d:%02d alarm to the clock app".format(hour, minute)).also { app.turnLog.record("setAlarm $hour $minute $label $days") } }
        }

    suspend fun showTimers(): String = clock(Result.success(ClockRequest(AlarmClock.ACTION_SHOW_TIMERS)), "Opened the clock app's timers")

    suspend fun showAlarms(): String = clock(Result.success(ClockRequest(AlarmClock.ACTION_SHOW_ALARMS)), "Opened the clock app's alarms")

    /** Runs [read] with the calendars the user enabled, off the main thread; says so when calendar access is off. */
    private suspend fun calendarRead(read: (Set<Long>?) -> String) =
        try { withContext(Dispatchers.IO) { read(app.searchSettings.settings().calendarIds) } } catch (_: SecurityException) { CALENDAR_OFF }

    suspend fun listEvents(from: String, to: String): String {
        val zone = ZoneId.systemDefault()
        return timeRange(from, to, zone)?.let { (start, end) -> calendarRead { describeEvents(app.calendar.instances(start, end, it), zone) } } ?: BAD_TIME
    }

    suspend fun findEvents(query: String, from: String, to: String): String {
        val zone = ZoneId.systemDefault()
        return searchRange(from, to, zone, app.clock.nowMillis())?.let { (start, end) -> calendarRead { describeEvents(matching(app.calendar.instances(start, end, it), query), zone) } } ?: BAD_TIME
    }

    suspend fun getEvent(id: Long): String {
        val now = app.clock.nowMillis()
        return calendarRead { ids ->
            occurrence(app.calendar.instances(now - GET_EVENT_DAYS * DAY_MILLIS, now + GET_EVENT_DAYS * DAY_MILLIS, ids, id), now)?.let { describeEvent(it, ZoneId.systemDefault()) } ?: "No event with number $id"
        }
    }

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
