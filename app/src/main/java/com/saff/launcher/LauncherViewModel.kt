package com.saff.launcher

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Wires events and services to the pure reducer; holds no logic of its own. */
class LauncherViewModel(
    private val apps: AppsService,
    private val clock: ClockService,
) : ViewModel() {
    private val _state = MutableStateFlow(LauncherState())
    val state: StateFlow<LauncherState> = _state.asStateFlow()

    init {
        viewModelScope.launch { send(LauncherEvent.AppsLoaded(apps.list())) }
        viewModelScope.launch {
            while (true) {
                val now = clock.now()
                send(LauncherEvent.Tick(now))
                delay(60_000L - now.second * 1000L)
            }
        }
    }

    fun send(event: LauncherEvent) {
        _state.update { reduce(it, event) }
        if (event is LauncherEvent.AppClicked) apps.launch(event.id)
    }

    suspend fun icon(id: AppId): ImageBitmap? = apps.icon(id)
}
