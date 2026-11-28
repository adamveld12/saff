package com.saff.launcher

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Collator

/** Wires events and services to the pure reducer; holds no logic of its own. */
class LauncherViewModel(
    private val apps: AppsService,
    private val clock: ClockService,
) : ViewModel() {
    private val _state = MutableStateFlow(LauncherState())
    val state: StateFlow<LauncherState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            apps.changes().onStart { emit(Unit) }.collectLatest {
                send(LauncherEvent.AppsLoaded(apps.list(), Collator.getInstance()))
            }
        }
        viewModelScope.launch { clock.ticks().collect { send(LauncherEvent.Tick(it)) } }
    }

    fun send(event: LauncherEvent) {
        _state.update { reduce(it, event) }
        if (event is LauncherEvent.AppClicked) apps.launch(event.id, event.bounds)
    }

    suspend fun icon(id: AppId): ImageBitmap? = apps.icon(id)
}
