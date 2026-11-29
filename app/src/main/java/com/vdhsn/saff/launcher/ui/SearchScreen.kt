package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.sp
import com.vdhsn.saff.launcher.ActionKind
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.ICON_DP
import com.vdhsn.saff.launcher.R
import com.vdhsn.saff.launcher.ChatEvent
import com.vdhsn.saff.launcher.Dialog
import com.vdhsn.saff.launcher.DrawerLayout
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.SearchResult
import com.vdhsn.saff.launcher.SearchTab
import com.vdhsn.saff.launcher.Swipe
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.vdhsn.saff.launcher.actionTitle
import com.vdhsn.saff.launcher.assistantPillLabel
import com.vdhsn.saff.launcher.availableActions
import com.vdhsn.saff.launcher.columnsOrder
import com.vdhsn.saff.launcher.search
import com.vdhsn.saff.launcher.visibleTabs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?, voiceLevel: () -> Float = { state.voiceLevel }) {
    // Only recomputed when an input changes, not on every animation frame or streamed chat token.
    val actions = remember(state.device) { availableActions(state.device) }
    val results = remember(state.query, state.searchTab, state.apps, actions, state.recents, state.settings, state.assistantAvailable) {
        search(state.query, state.searchTab, state.apps, actions, state.recents, state.settings, state.assistantAvailable)
    }
    val ask = { query: String -> onEvent(LauncherEvent.SearchTabSelected(SearchTab.Assistant)); onEvent(LauncherEvent.Chat(ChatEvent.Submit(query))) }
    val chatTab = state.searchTab == SearchTab.Assistant || state.searchTab == SearchTab.History
    val focus = remember { FocusRequester() }
    val cells = remember { HashMap<AppId, LayoutCoordinates>() }
    // Null when the row is scrolled out of view.
    val boundsOf = { id: AppId -> cells[id]?.takeIf { it.isAttached }?.boundsInWindow()?.roundToIntRect() }
    val cellHeight = appCellHeight()
    val columns = state.settings.appLayout == DrawerLayout.COLUMNS
    val keyboard = LocalSoftwareKeyboardController.current
    var shown by remember { mutableStateOf(false) }
    // 0 is the bar at the bottom of home, 1 is the bar at the top with results below.
    val t by animateFloatAsState(if (shown) 1f else 0f, tween(250))
    LaunchedEffect(Unit) { shown = true; if (state.searchFocus) focus.requestFocus() }
    val closeOnPull = rememberOverscrollSwipe { if (it == Swipe.Down) onEvent(LauncherEvent.CloseSearch) }
    // Covers launching and every way search closes.
    DisposableEffect(Unit) { onDispose { keyboard?.hide() } }
    // Only the results make room for the keyboard: the bar's start position, taken from this box, must not move while the keyboard rises.
    BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
        val cols = maxOf(1, (maxWidth / CELL_WIDTH).toInt())
        // Rows without an icon start and end where the app icons do.
        val inset = if (columns) iconInset(maxWidth, cols) else 24.dp
        Column(Modifier.fillMaxSize().imePadding().graphicsLayer { alpha = t; clip = t < 1f }.padding(top = SEARCH_BAR_HEIGHT + 24.dp)) {
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                visibleTabs(state.assistantAvailable).forEach { tab ->
                    val selected = tab == state.searchTab
                    Text(
                        if (tab == SearchTab.Assistant) assistantPillLabel(state.chat) else tab.name, fontSize = 14.sp, style = textShadow.copy(fontFeatureSettings = "tnum"),
                        color = LocalContentColor.current.copy(alpha = if (selected) 1f else 0.6f),
                        modifier = Modifier
                            .background(LocalContentColor.current.copy(alpha = if (selected) 0.18f else 0f), CircleShape)
                            .clickable { onEvent(LauncherEvent.SearchTabSelected(tab)) }
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
            val grid = rememberLazyGridState()
            val blank = state.query.isBlank()
            val ordered = remember(results, columns, state.searchTab, cols, blank) {
                (if (columns) columnsOrder(results, state.searchTab, cols, blank) else results).distinctBy(::resultKey)
            }
            if (state.searchTab == SearchTab.Assistant) AssistantChat(state.chat, onEvent, Modifier.fillMaxSize().nestedScroll(closeOnPull))
            else if (state.searchTab == SearchTab.History) HistoryView(state, onEvent, Modifier.fillMaxSize().nestedScroll(closeOnPull))
            else LazyVerticalGrid(
                GridCells.Fixed(if (columns) cols else 1), Modifier.fillMaxSize().nestedScroll(closeOnPull).scrollFade(grid), grid,
            ) {
                items(ordered, key = ::resultKey, contentType = ::resultType, span = { GridItemSpan(if (columns && it is SearchResult.App) 1 else maxLineSpan) }) { result ->
                    when (result) {
                        is SearchResult.App -> {
                            val gestures = Modifier
                                .onGloballyPositioned { cells[result.app.id] = it }
                                .combinedClickable(
                                    onLongClick = { onEvent(LauncherEvent.ShowDialog(Dialog.AppMenu(result.app.id))) },
                                    onClick = { onEvent(LauncherEvent.AppClicked(result.app.id, boundsOf(result.app.id))) },
                                )
                            if (columns) AppCell(result.app, loadIcon, Modifier.height(cellHeight).then(gestures))
                            else AppRow(result.app, loadIcon, Modifier.fillMaxWidth().then(gestures).padding(horizontal = 24.dp, vertical = 8.dp))
                        }
                        is SearchResult.Action -> Column(
                            Modifier.fillMaxWidth()
                                .clickable { onEvent(LauncherEvent.ActionClicked(result.action.id)) }
                                .padding(horizontal = inset, vertical = 12.dp),
                        ) {
                            Text(actionTitle(result.action, state.device), fontSize = 18.sp, style = textShadow)
                            if (result.action.id == "flashlight" && state.device.torchMax > 1) {
                                Slider(state.device.torchLevel / state.device.torchMax.toFloat(), { onEvent(LauncherEvent.TorchStrengthChanged(it)) })
                            }
                            if (result.action.kind == ActionKind.Slider && state.device.canWriteSettings) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Slider(state.device.brightness, { onEvent(LauncherEvent.BrightnessChanged(it)) }, Modifier.weight(1f))
                                    Text("Auto", fontSize = 14.sp, style = textShadow, modifier = Modifier.padding(horizontal = 8.dp))
                                    Switch(state.device.autoBrightness, { onEvent(LauncherEvent.AutoBrightnessChanged(it)) })
                                }
                            }
                        }
                        is SearchResult.Web -> Row(
                            Modifier.fillMaxWidth()
                                .clickable { onEvent(LauncherEvent.WebSearchRequested(result.query)) }
                                .padding(horizontal = inset, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(painterResource(R.drawable.ic_web), null, Modifier.size(ICON_DP.dp).padding(8.dp))
                            Text("Search the web for \"${result.query}\"", fontSize = 18.sp, style = textShadow, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 16.dp))
                        }
                        is SearchResult.Assistant -> Row(
                            Modifier.fillMaxWidth()
                                .clickable { ask(result.query) }
                                .padding(horizontal = inset, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(painterResource(R.drawable.ic_brain), null, Modifier.size(ICON_DP.dp).padding(8.dp))
                            Text("Ask the assistant: \"${result.query}\"", fontSize = 18.sp, style = textShadow, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }
            }
        }
        SearchPill(Modifier.padding(horizontal = 24.dp).offset { IntOffset(0, lerp(maxHeight - SEARCH_BAR_HEIGHT - 24.dp, 8.dp, t).roundToPx()) }, { onEvent(LauncherEvent.SearchSettingsRequested) }) {
            SearchBarContents({ onEvent(LauncherEvent.MicClicked) }.takeIf { state.voiceAvailable && state.device.canRecord }, voiceLevel.takeIf { state.listening }, chatTab,
                { onEvent(LauncherEvent.Chat(ChatEvent.NewChat)) }.takeIf { chatTab }) {
                BasicTextField(
                    state.query, { onEvent(LauncherEvent.QueryChanged(it)) },
                    Modifier.fillMaxWidth().focusRequester(focus),
                    textStyle = TextStyle(color = LocalContentColor.current, fontSize = 16.sp),
                    cursorBrush = SolidColor(LocalContentColor.current),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        if (state.query.isBlank()) return@KeyboardActions
                        if (state.searchTab == SearchTab.Assistant) return@KeyboardActions onEvent(LauncherEvent.Chat(ChatEvent.Submit(state.query)))
                        when (val first = results.firstOrNull()) {
                            is SearchResult.App -> onEvent(LauncherEvent.AppClicked(first.app.id, boundsOf(first.app.id)))
                            is SearchResult.Action -> onEvent(LauncherEvent.ActionClicked(first.action.id))
                            is SearchResult.Assistant -> ask(first.query)
                            is SearchResult.Web, null -> onEvent(LauncherEvent.WebSearchRequested(state.query))
                        }
                    }),
                    decorationBox = { field ->
                        Box {
                            if (state.query.isEmpty()) Text(if (state.listening) "Listening…" else if (chatTab) "Ask the assistant" else "Search", fontSize = 16.sp, color = LocalContentColor.current.copy(alpha = 0.7f))
                            field()
                        }
                    },
                )
            }
        }
    }
}

/** A stable, Bundle-safe key per result, so the grid keeps item state and skips unchanged rows as results change. */
private fun resultKey(result: SearchResult): String = when (result) {
    is SearchResult.App -> "app:${result.app.id.component.flattenToShortString()}:${result.app.id.userSerial}"
    is SearchResult.Action -> "action:${result.action.id}"
    is SearchResult.Web -> "web"
    is SearchResult.Assistant -> "assistant"
}

private fun resultType(result: SearchResult): Int = when (result) {
    is SearchResult.App -> 0
    is SearchResult.Action -> 1
    is SearchResult.Web -> 2
    is SearchResult.Assistant -> 3
}
