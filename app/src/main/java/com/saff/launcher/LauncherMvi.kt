package com.saff.launcher

import java.time.LocalDateTime

data class LauncherState(
    val apps: List<AppEntry> = emptyList(),
    val allAppsOpen: Boolean = false,
    val now: LocalDateTime? = null,
)

sealed interface LauncherEvent {
    data class AppsLoaded(val apps: List<AppEntry>) : LauncherEvent
    data class Tick(val now: LocalDateTime) : LauncherEvent
    data object OpenAllApps : LauncherEvent
    data object CloseAllApps : LauncherEvent
    data class AppClicked(val id: AppId) : LauncherEvent
}

fun reduce(state: LauncherState, event: LauncherEvent): LauncherState = when (event) {
    is LauncherEvent.AppsLoaded -> state.copy(apps = event.apps.sortedBy { it.label.lowercase() })
    is LauncherEvent.Tick -> state.copy(now = event.now)
    LauncherEvent.OpenAllApps -> state.copy(allAppsOpen = true)
    LauncherEvent.CloseAllApps -> state.copy(allAppsOpen = false)
    is LauncherEvent.AppClicked -> state.copy(allAppsOpen = false)
}
