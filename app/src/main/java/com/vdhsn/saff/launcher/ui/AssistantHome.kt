package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.scrollFade
import com.vdhsn.saff.designsystem.organisms.SHistoryItem
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.AssistantBackend
import com.vdhsn.saff.launcher.ChatEvent
import com.vdhsn.saff.launcher.HistoryLimit
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.historyDetail
import com.vdhsn.saff.launcher.modelStatusText
import com.vdhsn.saff.launcher.visibleHistory
import java.time.ZoneId

/** The Assistant tab before a chat starts: the saved chats the search text filters, or a hint; a saved chat opened read-only under a note that starts a new chat. Long-press deletes a chat. */
@Composable
fun AssistantHome(state: LauncherState, onEvent: (LauncherEvent) -> Unit, zone: ZoneId, modifier: Modifier = Modifier) = Column(modifier) {
    modelStatusText(state.chat)?.let { SText(it, Modifier.padding(horizontal = Saffron.spacing.xl, vertical = Saffron.spacing.sm), style = Saffron.typography.caption) }
    AssistantSaved(state, onEvent, zone, Modifier.weight(1f).fillMaxWidth())
}

@Composable
private fun AssistantSaved(state: LauncherState, onEvent: (LauncherEvent) -> Unit, zone: ZoneId, modifier: Modifier) {
    val viewed = state.viewed
    val historyList = rememberLazyListState()
    val historyOn = state.settings.historyLimit != HistoryLimit.None
    val saved = visibleHistory(state.history, state.settings.historyLimit)
    val chats = visibleHistory(state.history, state.settings.historyLimit, state.query)
    if (viewed != null) Column(modifier) {
        Row(Modifier.padding(horizontal = Saffron.spacing.xl, vertical = Saffron.spacing.sm)) {
            SText(if (state.settings.assistantBackend == AssistantBackend.Prompt) "Ask to continue \u00b7 " else "Read-only \u00b7 ", style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
            SText("Start a new chat", Modifier.clickable { onEvent(LauncherEvent.Chat(ChatEvent.NewChat)) }, style = Saffron.typography.caption, color = Saffron.colors.accent)
        }
        AssistantChat(viewed, onEvent, Modifier.weight(1f))
    } else if (!historyOn || saved.isEmpty() || chats.isEmpty()) Box(modifier.padding(top = Saffron.spacing.xl), Alignment.TopCenter) {
        SText(if (historyOn && saved.isNotEmpty()) "Press enter to ask" else "Send a prompt to begin", style = Saffron.typography.caption)
    } else LazyColumn(
        modifier.scrollFade(historyList), historyList, PaddingValues(horizontal = Saffron.spacing.xl, vertical = Saffron.spacing.sm), verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm),
    ) {
        items(chats, key = { it.id }) { chat ->
            SHistoryItem(chat.title, historyDetail(chat, zone), { onEvent(LauncherEvent.ChatOpened(chat.id)) }, { onEvent(LauncherEvent.ChatDeleted(chat.id)) })
        }
    }
}
