package com.saff.launcher

import android.content.Intent
import androidx.compose.ui.unit.IntRect
import java.time.LocalDateTime

data class LauncherState(
    val apps: List<AppEntry> = emptyList(),
    val loading: Boolean = true,
    val allAppsOpen: Boolean = false,
    val now: LocalDateTime? = null,
)

sealed interface LauncherEvent {
    /** [order] compares labels (e.g. a Collator) so sorting stays pure and locale-aware. */
    data class AppsLoaded(val apps: List<AppEntry>, val order: Comparator<Any>) : LauncherEvent
    data class Tick(val now: LocalDateTime) : LauncherEvent
    data object OpenAllApps : LauncherEvent
    data object CloseAllApps : LauncherEvent
    data object HomePressed : LauncherEvent
    data object BackPressed : LauncherEvent
    data class AppClicked(val id: AppId, val bounds: IntRect?) : LauncherEvent
}

fun reduce(state: LauncherState, event: LauncherEvent): LauncherState = when (event) {
    is LauncherEvent.AppsLoaded ->
        state.copy(apps = event.apps.sortedWith(compareBy(event.order) { it.label }), loading = false)
    is LauncherEvent.Tick -> state.copy(now = event.now)
    LauncherEvent.OpenAllApps -> state.copy(allAppsOpen = true)
    LauncherEvent.CloseAllApps, LauncherEvent.HomePressed, LauncherEvent.BackPressed -> state.copy(allAppsOpen = false)
    is LauncherEvent.AppClicked -> state.copy(allAppsOpen = false)
}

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
