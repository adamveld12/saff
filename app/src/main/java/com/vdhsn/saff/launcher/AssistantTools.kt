package com.vdhsn.saff.launcher

import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionAccessLevel
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import androidx.appfunctions.ExperimentalAppFunctionsApi
import androidx.appfunctions.metadata.AppFunctionMetadata

/** The assistant's tools as app functions, which the agent API discovers; each runs [AssistantToolbox]. */
@OptIn(ExperimentalAppFunctionsApi::class)
@RequiresApi(36)
@AppFunctionServiceEntryPoint(serviceName = "SaffAppFunctionService", appFunctionXmlFileName = "saff_app_functions")
abstract class AssistantTools : AppFunctionService() {
    private val box by lazy { AssistantToolbox(application as SaffApp) }

    /** Lists every drawer with how many apps it holds. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun listDrawers(): String = box.listDrawers()

    /**
     * Shows one drawer: its layout and its apps in order.
     *
     * @param drawer The drawer's name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun getDrawer(drawer: String): String = box.getDrawer(drawer)

    /**
     * Creates an empty drawer at the end of the list.
     *
     * @param name The new drawer's name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun createDrawer(name: String): String = box.createDrawer(name)

    /**
     * Renames a drawer.
     *
     * @param drawer The drawer's current name
     * @param name The new name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun renameDrawer(drawer: String, name: String): String = box.renameDrawer(drawer, name)

    /**
     * Renames several drawers at once, asking the user once. Prefer this over repeated renameDrawer calls.
     *
     * @param drawers The drawers' current names
     * @param names The new names, in the same order as drawers
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun renameDrawers(drawers: List<String>, names: List<String>): String = box.renameDrawers(drawers, names)

    /**
     * Sets how a drawer shows its apps.
     *
     * @param drawer The drawer's name
     * @param layout Either ROWS or COLUMNS
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun setDrawerLayout(drawer: String, layout: String): String = box.setDrawerLayout(drawer, layout)

    /**
     * Pins a drawer open on the home screen, or unpins it.
     *
     * @param drawer The drawer's name
     * @param pinned True to pin it open, false to unpin it
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun setDrawerPinned(drawer: String, pinned: Boolean): String = box.setDrawerPinned(drawer, pinned)

    /**
     * Shows or hides the app names under the icons in a drawer on the home screen.
     *
     * @param drawer The drawer's name
     * @param show True to show the app names, false to hide them
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun setDrawerLabels(drawer: String, show: Boolean): String = box.setDrawerLabels(drawer, show)

    /**
     * Deletes a drawer; the apps stay installed.
     *
     * @param drawer The drawer's name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun deleteDrawer(drawer: String): String = box.deleteDrawer(drawer)

    /**
     * Adds an installed app to the end of a drawer, or to the Hot bar (at most 5 apps).
     *
     * @param drawer The drawer's name
     * @param app The app's name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun addAppToDrawer(drawer: String, app: String): String = box.addAppToDrawer(drawer, app)

    /**
     * Adds several installed apps to the end of a drawer or the Hot bar (at most 5 apps) at once. Prefer this over repeated addAppToDrawer calls.
     *
     * @param drawer The drawer's name
     * @param apps The apps' names
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun addAppsToDrawer(drawer: String, apps: List<String>): String = box.addAppsToDrawer(drawer, apps)

    /**
     * Removes an app from a drawer or the Hot bar; the app stays installed.
     *
     * @param drawer The drawer's name
     * @param app The app's name
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun removeAppFromDrawer(drawer: String, app: String): String = box.removeAppFromDrawer(drawer, app)

    /** Lists the names of all installed apps. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun listInstalledApps(): String = box.listInstalledApps()

    /**
     * Puts the drawers in a new order; drawers not named keep their order after the named ones.
     *
     * @param drawers Drawer names, first to last
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun reorderDrawers(drawers: List<String>): String = box.reorderDrawers(drawers)

    /**
     * Puts the apps of a drawer in a new order; apps not named keep their order after the named ones.
     *
     * @param drawer The drawer's name
     * @param apps App names, first to last
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun reorderAppsInDrawer(drawer: String, apps: List<String>): String = box.reorderAppsInDrawer(drawer, apps)

    /** Shows each app's usage score (recent launches count most) and when it was last launched, most used first. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun getAppUsage(): String = box.getAppUsage()

    /** Gives the current local date and time. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun getDatetime(): String = box.getDatetime()

    /** Lists tips on how to use the launcher: gestures, search, drawers and the assistant. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun getLauncherTips(): String = box.getLauncherTips()

    /** Shows the launcher's search settings. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun getSearchSettings(): String = box.getSearchSettings()

    /**
     * Changes one search setting.
     *
     * @param name One of engine, apps, actions, web, defaultTab, halfLife, hotBarMostUsed, appLayout, historyLimit, chatResume, multiTurnOnly, focusOnSwipe or swipeDownAssistant
     * @param value For engine: Google, DuckDuckGo, Bing, Brave or Perplexity. For apps, actions and web: true or false. For halfLife: ThreeDays, Week or Month (how fast old launches stop counting toward app ranking). For hotBarMostUsed: true or false (fill the home hot bar with the most used apps instead of the picked ones). For defaultTab: All, Apps, Actions or Assistant. For appLayout: ROWS or COLUMNS. For historyLimit: None, Thirty, Hundred or All (how many past chats to keep; None turns the chat list off). For chatResume: Always, After30s, After1m, After5m or Never (when reopening search starts a new chat). For multiTurnOnly: true or false (only keep chats with at least two questions). For focusOnSwipe: true or false (show the keyboard when search is opened by swiping up or down). For swipeDownAssistant: true or false (swiping down on the home screen opens the assistant)
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun setSearchSetting(name: String, value: String): String = box.setSearchSetting(name, value)

    /**
     * Looks up apps and actions inside the launcher, like the search bar. Opens nothing; use openWebSearch for that.
     *
     * @param query The text to search for
     * @param tab One of All, Apps or Actions
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun search(query: String, tab: String): String = box.search(query, tab)

    /**
     * Finds device actions by keywords, like the search bar does, such as torch, brightness, map, call, text or music. Gives up to 5 as "id: label (now state, for toggles and sliders); parameter: description", required parameters starred. Run one with runAction.
     *
     * @param query A few words, such as torch or navigate home
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun findActions(query: String): String = box.findActions(query)

    /**
     * Runs a device action found with findActions: toggles the torch, sets brightness, opens maps, the dialer, a text or email draft, or the share sheet, or controls music.
     *
     * @param id The action's id, as findActions shows it
     * @param args The action's parameters as a JSON object of text values, for example {"query": "coffee near me"}; {} when it has none
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun runAction(id: String, args: String): String = box.runAction(id, args)

    /**
     * Opens an installed app.
     *
     * @param app The app's name, as listInstalledApps shows it
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun openApp(app: String): String = box.openApp(app)

    /**
     * Opens a web search for the query in the browser, using the search engine set in Search settings.
     *
     * @param query What to search the web for
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun openWebSearch(query: String): String = box.openWebSearch(query)

    /**
     * Starts a countdown timer in the clock app, without opening it.
     *
     * @param seconds How long the timer runs, in seconds (1 to 86400)
     * @param label What the timer is for; may be empty
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun setTimer(seconds: Int, label: String): String = box.setTimer(seconds, label)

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
    suspend fun setAlarm(hour: Int, minute: Int, label: String, days: String): String = box.setAlarm(hour, minute, label, days)

    /** Opens the clock app on its timers, to see or cancel them; they can't be listed or cancelled from here. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun showTimers(): String = box.showTimers()

    /** Opens the clock app on its alarms, to see or cancel them; they can't be listed or cancelled from here. */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun showAlarms(): String = box.showAlarms()

    /**
     * Lists the calendar events between two times, soonest first, with the number in brackets that getEvent takes.
     *
     * @param from Start, an ISO-8601 local date-time like 2026-12-01T09:00, or a date
     * @param to End, in the same form; a date alone includes that whole day
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun listEvents(from: String, to: String): String = box.listEvents(from, to)

    /**
     * Finds calendar events whose title, location or description contains some text.
     *
     * @param query The text to look for
     * @param from Start of the search, in the form listEvents takes; empty for now
     * @param to End of the search, in the same form; empty for 90 days after the start
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun findEvents(query: String, from: String, to: String): String = box.findEvents(query, from, to)

    /**
     * Shows one calendar event: its time, place, notes, video call link and calendar.
     *
     * @param id The event's number, as listEvents and findEvents show it in brackets
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    @AppFunctionAccessLevel(level = AppFunctionMetadata.ACCESS_LEVEL_SELF, isCompatEnforcementEnabled = true)
    suspend fun getEvent(id: Long): String = box.getEvent(id)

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
    suspend fun createEvent(title: String, start: String, end: String, allDay: Boolean, location: String, notes: String): String = box.createEvent(title, start, end, allDay, location, notes)
}
