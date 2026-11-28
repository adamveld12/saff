package com.saff.launcher

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Collator

/** Wires events and services to the pure reducer; holds no logic of its own. */
class LauncherViewModel(
    private val apps: AppsService,
    private val clock: ClockService,
    /** Built per load so it reflects the current configuration locale. */
    private val collator: () -> Collator,
) : ViewModel() {
    private val _state = MutableStateFlow(LauncherState())
    val state: StateFlow<LauncherState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            merge(apps.changes(), _state.map { it.reloadRequests }.distinctUntilChanged()).collectLatest {
                send(LauncherEvent.AppsLoaded(apps.list(), collator()))
            }
        }
        viewModelScope.launch { clock.ticks().collect { send(LauncherEvent.Tick(it)) } }
    }

    fun send(event: LauncherEvent) {
        _state.update { reduce(it, event) }
        if (event is LauncherEvent.AppClicked) {
            send(if (apps.launch(event.id, event.bounds)) LauncherEvent.LaunchSucceeded else LauncherEvent.LaunchFailed(event.id))
        }
    }

    suspend fun icon(id: AppId): ImageBitmap? = apps.icon(id)
}
