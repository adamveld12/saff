package com.vdhsn.saff.launcher

import android.app.Application

/** Process-wide services, shared by the activity and the assistant's tools so both see the same data. */
class SaffApp : Application() {
    val apps by lazy { LauncherAppsService(this) }
    private val database by lazy { saffDatabase(this) }
    val drawers by lazy { RoomDrawersService(database) }
    val history: ChatHistoryService by lazy { RoomChatHistoryService(database) }
    val widgets: WidgetHostService by lazy { AppWidgetHostService(this) }
    val searchSettings by lazy { PrefsSearchSettingsService(this) }
    val actions by lazy { SystemActionsService(this) }
    val clock by lazy { SystemClockService(this) }
    val systemApps: SystemAppsService by lazy { IntentSystemAppsService(this) }
    val turnLog: TurnLogService by lazy { MemoryTurnLogService() }
    val calendar: CalendarService by lazy { ContentCalendarService(this) }
    val images: ImageService by lazy { ContentImageService(this) }
    val confirmations: ConfirmationService by lazy { ChatConfirmationService() }
}
