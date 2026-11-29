package com.vdhsn.saff.launcher.ui

import com.vdhsn.saff.designsystem.atoms.scrollFade
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vdhsn.saff.launcher.ChatEvent
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.LauncherState
import com.vdhsn.saff.launcher.historyDetail
import java.time.ZoneId

/** The History tab: the saved chats, or one of them read-only under a note that starts a new chat. Long-press deletes a chat. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryView(state: LauncherState, onEvent: (LauncherEvent) -> Unit, modifier: Modifier = Modifier) {
    val viewed = state.viewed
    val historyList = rememberLazyListState()
    if (viewed != null) Column(modifier) {
        Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text("Read-only · ", fontSize = 14.sp, style = textShadow)
            Text("Start a new chat", fontSize = 14.sp, style = textShadow, modifier = Modifier.clickable { onEvent(LauncherEvent.Chat(ChatEvent.NewChat)) })
        }
        AssistantChat(viewed, onEvent, Modifier.weight(1f))
    } else LazyColumn(modifier.scrollFade(historyList), historyList) {
        if (state.history.isEmpty()) item { Text("No saved chats yet", fontSize = 14.sp, style = textShadow, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) }
        items(state.history, key = { it.id }) { chat ->
            Column(
                Modifier.fillMaxWidth()
                    .combinedClickable(onLongClick = { onEvent(LauncherEvent.ChatDeleted(chat.id)) }, onClick = { onEvent(LauncherEvent.ChatOpened(chat.id)) })
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(chat.title, fontSize = 18.sp, style = textShadow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(historyDetail(chat, ZoneId.systemDefault()), fontSize = 14.sp, style = textShadow, color = LocalContentColor.current.copy(alpha = 0.7f))
            }
        }
    }
}
