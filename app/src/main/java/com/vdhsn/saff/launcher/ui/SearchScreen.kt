package com.vdhsn.saff.launcher.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.roundToIntRect
import com.vdhsn.saff.designsystem.R
import com.vdhsn.saff.designsystem.atoms.SChip
import com.vdhsn.saff.designsystem.atoms.SIcon
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.scrollFade
import com.vdhsn.saff.designsystem.molecules.InlineButton
import com.vdhsn.saff.designsystem.molecules.InlineArt
import com.vdhsn.saff.designsystem.molecules.InlineControl
import com.vdhsn.saff.designsystem.molecules.InlineIcon
import com.vdhsn.saff.designsystem.molecules.SAttachmentChip
import com.vdhsn.saff.designsystem.molecules.SInlineControls
import com.vdhsn.saff.designsystem.molecules.SRowTitle
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.ChatEvent
import com.vdhsn.saff.launcher.Dialog
import com.vdhsn.saff.launcher.DrawerLayout
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.SearchResult
import com.vdhsn.saff.launcher.SearchTab
import com.vdhsn.saff.launcher.Swipe
import com.vdhsn.saff.launcher.Artwork
import com.vdhsn.saff.launcher.ControlPart
import com.vdhsn.saff.launcher.ControlValue
import com.vdhsn.saff.launcher.assistantPillLabel
import com.vdhsn.saff.launcher.availableActions
import com.vdhsn.saff.launcher.canAttach
import com.vdhsn.saff.launcher.columnsOrder
import com.vdhsn.saff.launcher.search
import com.vdhsn.saff.launcher.visibleTabs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(state: LauncherState, onEvent: (LauncherEvent) -> Unit, loadIcon: suspend (AppId) -> ImageBitmap?, zone: java.time.ZoneId, voiceLevel: () -> Float = { state.voiceLevel }) {
    // Only recomputed when an input changes, not on every animation frame or streamed chat token.
    val actions = remember(state.device, state.assistantAvailable) { availableActions(state.device, state.assistantAvailable) }
    val results = remember(state.query, state.searchTab, state.apps, actions, state.recents, state.recentsAt, state.settings, state.assistantAvailable) {
        search(state.query, state.searchTab, state.apps, actions, state.recents, state.recentsAt, state.settings, state.assistantAvailable)
    }
    val ask = { query: String -> onEvent(LauncherEvent.SearchTabSelected(SearchTab.Assistant)); onEvent(LauncherEvent.Chat(ChatEvent.Submit(query))) }
    val chatTab = state.searchTab == SearchTab.Assistant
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
    val glass = Saffron.colors.surfaceGlassStrong
    BoxWithConstraints(Modifier.fillMaxSize().drawBehind { drawRect(glass.copy(alpha = glass.alpha * t)) }.systemBarsPadding()) {
        // Columns keep clear of the screen edge.
        val edge = if (columns) Saffron.spacing.lg else 0.dp
        val cols = maxOf(1, ((maxWidth - edge * 2) / Saffron.sizes.gridCellWidth).toInt())
        // Rows without an icon start and end where the app icons do.
        val inset = if (columns) iconInset(maxWidth - edge * 2, cols) else Saffron.spacing.xl
        Column(Modifier.fillMaxSize().imePadding().graphicsLayer { alpha = t; clip = t < 1f }.padding(top = Saffron.sizes.searchBarHeight + Saffron.spacing.xl)) {
            Row(Modifier.padding(horizontal = Saffron.spacing.xl, vertical = Saffron.spacing.sm), Arrangement.spacedBy(Saffron.spacing.xs)) {
                visibleTabs(state.assistantAvailable).forEach { tab ->
                    SChip(if (tab == SearchTab.Assistant) assistantPillLabel(state.chat) else tab.name, { onEvent(LauncherEvent.SearchTabSelected(tab)) }, selected = tab == state.searchTab)
                }
            }
            if (chatTab) state.chat.image?.let { Row(Modifier.padding(horizontal = Saffron.spacing.xl)) { SAttachmentChip("Photo", { onEvent(LauncherEvent.Chat(ChatEvent.Detach)) }) } }
            val grid = rememberLazyGridState()
            val blank = state.query.isBlank()
            val ordered = remember(results, columns, state.searchTab, cols, blank) {
                (if (columns) columnsOrder(results, state.searchTab, cols, blank) else results).distinctBy(::resultKey)
            }
            // Apps sit as far below the pills as actions do; only the first row of apps gets the gap.
            val firstApp = ordered.indexOfFirst { it is SearchResult.App }
            if (state.searchTab == SearchTab.Assistant) {
                if (state.chat.messages.isEmpty()) AssistantHome(state, onEvent, zone, Modifier.fillMaxSize().nestedScroll(closeOnPull))
                else AssistantChat(state.chat, onEvent, Modifier.fillMaxSize().nestedScroll(closeOnPull))
            } else LazyVerticalGrid(
                GridCells.Fixed(if (columns) cols else 1), Modifier.fillMaxSize().nestedScroll(closeOnPull).scrollFade(grid).padding(horizontal = edge), grid,
            ) {
                itemsIndexed(ordered, key = { _, it -> resultKey(it) }, contentType = { _, it -> resultType(it) }, span = { _, it -> GridItemSpan(if (columns && it is SearchResult.App) 1 else maxLineSpan) }) { index, result ->
                    when (result) {
                        is SearchResult.App -> {
                            val gestures = Modifier
                                .onGloballyPositioned { cells[result.app.id] = it }
                                .combinedClickable(
                                    onLongClick = { onEvent(LauncherEvent.ShowDialog(Dialog.AppMenu(result.app.id))) },
                                    onClick = { onEvent(LauncherEvent.AppClicked(result.app.id, boundsOf(result.app.id))) },
                                )
                            val top = if (index - firstApp < (if (columns) cols else 1)) Saffron.spacing.md else 0.dp
                            if (columns) AppCell(result.app, loadIcon, Modifier.padding(top = top).height(cellHeight).then(gestures))
                            else AppRow(result.app, loadIcon, Modifier.fillMaxWidth().then(gestures).padding(start = Saffron.spacing.xl, end = Saffron.spacing.xl, top = top.takeIf { it > 0.dp } ?: Saffron.spacing.sm, bottom = Saffron.spacing.sm))
                        }
                        is SearchResult.Action -> Column(
                            Modifier.fillMaxWidth()
                                .clickable { onEvent(LauncherEvent.ActionClicked(result.action.id)) }
                                .padding(horizontal = inset, vertical = Saffron.spacing.md),
                        ) {
                            val parts = result.action.control(state.device)
                            SRowTitle(result.action.label, parts.firstNotNullOfOrNull { (it.value as? ControlValue.Status)?.text })
                            parts.mapNotNull(::inlineControl).takeIf { it.isNotEmpty() }?.let { controls ->
                                SInlineControls(
                                    controls, { key, on -> onEvent(LauncherEvent.ControlChanged(result.action.id, key, ControlValue.Switch(on))) },
                                    { key, fraction -> onEvent(LauncherEvent.ControlChanged(result.action.id, key, ControlValue.Slider(fraction))) },
                                    { key, index -> (parts.first { it.key == key }.value as? ControlValue.Picker)?.let { onEvent(LauncherEvent.ControlChanged(result.action.id, key, it.copy(selected = index))) } },
                                    { key, id -> onEvent(LauncherEvent.ControlChanged(result.action.id, key, ControlValue.Press(id))) },
                                    Modifier.padding(top = Saffron.spacing.sm),
                                    parts.firstNotNullOfOrNull { (it.value as? ControlValue.Art)?.art }?.let(::inlineArt),
                                )
                            }
                        }
                        is SearchResult.Web -> QueryRow(R.drawable.saffron_ic_web, "Search the web for \"${result.query}\"", inset) { onEvent(LauncherEvent.WebSearchRequested(result.query)) }
                        is SearchResult.Assistant -> QueryRow(R.drawable.saffron_ic_brain, "Ask the assistant: \"${result.query}\"", inset) { ask(result.query) }
                    }
                }
            }
        }
        val barStart = maxHeight - Saffron.sizes.searchBarHeight - Saffron.spacing.xl
        LauncherSearchBar(
            null, { onEvent(LauncherEvent.MicClicked()) }.takeIf { state.voiceAvailable && state.device.canRecord }, voiceLevel.takeIf { state.listening },
            Modifier.offset { IntOffset(0, (barStart * (1f - t)).roundToPx()) },
            chatTab, { onEvent(LauncherEvent.Chat(ChatEvent.NewChat)) }.takeIf { chatTab },
            { onEvent(LauncherEvent.ShowDialog(Dialog.PhotoMenu)) }.takeIf { chatTab && canAttach(state) }, flat = true,
        ) {
            BasicTextField(
                state.query, { onEvent(LauncherEvent.QueryChanged(it)) },
                Modifier.fillMaxWidth().focusRequester(focus),
                textStyle = Saffron.typography.body.copy(color = Saffron.colors.textPrimary),
                cursorBrush = SolidColor(Saffron.colors.accent),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    if (state.query.isBlank() && !(state.searchTab == SearchTab.Assistant && state.chat.image != null)) return@KeyboardActions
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
                        if (state.query.isEmpty()) SText(if (state.listening) "Listening…" else if (chatTab) "Ask the assistant" else "Search", color = Saffron.colors.textTertiary)
                        field()
                    }
                },
            )
        }
    }
}

/** A stable, Bundle-safe key per result, so the grid keeps item state and skips unchanged rows as results change. */
private fun resultKey(result: SearchResult): String = when (result) {
    is SearchResult.App -> "app:${result.app.id}"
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

/** A result row that runs [text] as a query: a glyph, then the query line. */
@Composable
private fun QueryRow(@DrawableRes icon: Int, text: String, inset: Dp, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = inset, vertical = Saffron.spacing.md),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.size(Saffron.sizes.appIcon), contentAlignment = Alignment.Center) { SIcon(painterResource(icon), null) }
    SText(text, Modifier.padding(start = Saffron.spacing.lg), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** A status is not a control: it sits beside the title. */
private fun inlineArt(art: Artwork) = when (art) {
    is Artwork.Pixels -> InlineArt.Pixels(art.bitmap)
    is Artwork.Link -> InlineArt.Link(art.uri)
}

private fun inlineControl(part: ControlPart) = when (val value = part.value) {
    is ControlValue.Switch -> InlineControl.Switch(part.key, value.checked, part.label)
    is ControlValue.Slider -> InlineControl.Slider(part.key, value.fraction, part.label)
    is ControlValue.Status, is ControlValue.Art -> null
    is ControlValue.Picker -> InlineControl.Picker(part.key, value.options, value.selected, part.label)
    is ControlValue.Text -> InlineControl.Text(part.key, value.text, part.label)
    is ControlValue.Buttons -> InlineControl.Buttons(part.key, value.buttons.map { InlineButton(it.id, InlineIcon.valueOf(it.icon.name), it.description) }, part.label)
    is ControlValue.Press -> error("A press is only ever sent, not shown")
}
