package com.saff.launcher

import android.content.Intent
import androidx.compose.ui.unit.IntRect
import java.time.LocalDateTime

data class LauncherState(
    /** Latest locale-aware label order (e.g. a Collator); keeps sorting pure. */
    val collator: Comparator<Any>,
    val apps: List<AppEntry> = emptyList(),
    val loading: Boolean = true,
    val allAppsOpen: Boolean = false,
    val now: LocalDateTime? = null,
    /** Bumped to request an app list reload. */
    val reloadRequests: Int = 0,
)

sealed interface LauncherEvent {
    data class AppsLoaded(val apps: List<AppEntry>) : LauncherEvent
    /** Locale changed: re-sort the current apps with an [order] built from the new locale. */
    data class LocaleChanged(val order: Comparator<Any>) : LauncherEvent
    data class Tick(val now: LocalDateTime) : LauncherEvent
    data object OpenAllApps : LauncherEvent
    data object CloseAllApps : LauncherEvent
    data object HomePressed : LauncherEvent
    data object BackPressed : LauncherEvent
    data class AppClicked(val id: AppId, val bounds: IntRect?) : LauncherEvent
    data object LaunchSucceeded : LauncherEvent
    data class LaunchFailed(val id: AppId) : LauncherEvent
}

fun reduce(state: LauncherState, event: LauncherEvent): LauncherState = when (event) {
    is LauncherEvent.AppsLoaded ->
        state.copy(apps = sortApps(event.apps, state.collator), loading = false)
    is LauncherEvent.LocaleChanged ->
        state.copy(collator = event.order, apps = sortApps(state.apps, event.order), reloadRequests = state.reloadRequests + 1)
    is LauncherEvent.Tick -> state.copy(now = event.now)
    LauncherEvent.OpenAllApps -> state.copy(allAppsOpen = true)
    LauncherEvent.CloseAllApps, LauncherEvent.HomePressed, LauncherEvent.BackPressed -> state.copy(allAppsOpen = false)
    is LauncherEvent.AppClicked -> state
    LauncherEvent.LaunchSucceeded -> state.copy(allAppsOpen = false)
    is LauncherEvent.LaunchFailed ->
        state.copy(apps = state.apps.filterNot { it.id == event.id }, reloadRequests = state.reloadRequests + 1)
}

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
