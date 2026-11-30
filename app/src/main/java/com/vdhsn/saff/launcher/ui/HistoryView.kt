package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.scrollFade
import com.vdhsn.saff.designsystem.organisms.SHistoryItem
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.ChatEvent
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.historyDetail
import com.vdhsn.saff.launcher.visibleHistory
import java.time.ZoneId

/** The History tab: the saved chats, or one of them read-only under a note that starts a new chat. Long-press deletes a chat. */
@Composable
fun HistoryView(state: LauncherState, onEvent: (LauncherEvent) -> Unit, modifier: Modifier = Modifier) {
    val viewed = state.viewed
    val historyList = rememberLazyListState()
    if (viewed != null) Column(modifier) {
        Row(Modifier.padding(horizontal = Saffron.spacing.xl, vertical = Saffron.spacing.sm)) {
            SText("Read-only · ", style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
            SText("Start a new chat", Modifier.clickable { onEvent(LauncherEvent.Chat(ChatEvent.NewChat)) }, style = Saffron.typography.caption, color = Saffron.colors.accent)
        }
        AssistantChat(viewed, onEvent, Modifier.weight(1f))
    } else LazyColumn(
        modifier.scrollFade(historyList), historyList, PaddingValues(horizontal = Saffron.spacing.xl, vertical = Saffron.spacing.sm), verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm),
    ) {
        val chats = visibleHistory(state.history, state.settings.historyLimit)
        if (chats.isEmpty()) item { SText("No saved chats yet", style = Saffron.typography.caption) }
        items(chats, key = { it.id }) { chat ->
            SHistoryItem(chat.title, historyDetail(chat, ZoneId.systemDefault()), { onEvent(LauncherEvent.ChatOpened(chat.id)) }, { onEvent(LauncherEvent.ChatDeleted(chat.id)) })
        }
    }
}
