package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import com.vdhsn.saff.designsystem.atoms.SChip
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.scrollFade
import com.vdhsn.saff.designsystem.organisms.SApprovalCard
import com.vdhsn.saff.designsystem.organisms.SChatMessage
import com.vdhsn.saff.designsystem.organisms.SStreamingMessage
import com.vdhsn.saff.designsystem.organisms.SToolCard
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.ChatEvent
import com.vdhsn.saff.launcher.ChatItem
import com.vdhsn.saff.launcher.ChatState
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.canRetry
import com.vdhsn.saff.launcher.chatRows
import com.vdhsn.saff.launcher.collapsible
import com.vdhsn.saff.launcher.confirmationLines
import com.vdhsn.saff.launcher.groupedArgs
import com.vdhsn.saff.launcher.groupedResult
import com.vdhsn.saff.launcher.humanTool
import com.vdhsn.saff.launcher.markdown
import com.vdhsn.saff.launcher.modelStatusText
import com.vdhsn.saff.launcher.stoppedText
import com.vdhsn.saff.launcher.visibleItems
import com.vdhsn.saff.launcher.replying
import com.vdhsn.saff.launcher.thinking

/** The assistant transcript: the question and reply texts, then a confirm or cancel chip while a tool waits, then any error. */
/** One stable LazyColumn key for the thinking row and the live reply, so the same bubble persists across the cross-fade. */
private const val StreamingKey = "streaming"

@Composable
fun AssistantChat(chat: ChatState, onEvent: (LauncherEvent) -> Unit, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    // A new row animates into view; a reply growing token by token just stays in view, without restarting an animation per token.
    val rows = chatRows(chat)
    LaunchedEffect(rows) { if (rows > 0) list.animateScrollToItem(rows - 1) }
    val replyLength = chat.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(replyLength) { if (rows > 0 && !list.isScrollInProgress) list.scrollToItem(rows - 1) }
    val stop = { onEvent(LauncherEvent.Chat(ChatEvent.Stop)) }
    LazyColumn(
        modifier.scrollFade(list), list, PaddingValues(horizontal = Saffron.spacing.xl, vertical = Saffron.spacing.sm), verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm),
    ) {
        modelStatusText(chat)?.let { status -> item { SText(status, style = Saffron.typography.caption) } }
        val items = visibleItems(chat)
        itemsIndexed(items, key = { index, _ -> if (index == items.lastIndex && replying(chat)) StreamingKey else index }, contentType = { _, item -> item::class }) { index, item ->
            when (item) {
                is ChatItem.Tools -> SToolCard(
                    humanTool(item.name) + if (item.calls.size > 1) " ×${item.calls.size}" else "", groupedArgs(item.calls), groupedResult(item.calls).let { it },
                    collapsible(groupedResult(item.calls)), index in chat.expanded, { onEvent(LauncherEvent.Chat(ChatEvent.ToolToggled(index))) },
                )
                is ChatItem.Message -> {
                    // Parsed once per text, not again for every message each time a token arrives.
                    val text = remember(item.text, item.fromUser) { if (item.fromUser) AnnotatedString(item.text) else markdown(item.text) }
                    if (index == items.lastIndex && replying(chat)) SStreamingMessage(text, "Thinking", "Stop", stop)
                    else SChatMessage(text, item.fromUser)
                }
            }
        }
        if (thinking(chat)) item(key = StreamingKey, contentType = ChatItem.Message::class) { SStreamingMessage(null, "Thinking", "Stop", stop) }
        chat.pendingConfirmation?.let { ask ->
            item { SApprovalCard(humanTool(ask.tool) + "?", confirmationLines(ask), { onEvent(LauncherEvent.Chat(ChatEvent.Confirmed)) }, { onEvent(LauncherEvent.Chat(ChatEvent.Rejected)) }) }
        }
        stoppedText(chat)?.let { stopped ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
                    SText(stopped, style = Saffron.typography.caption)
                    SChip("Continue", { onEvent(LauncherEvent.Chat(ChatEvent.Submit("continue"))) })
                }
            }
        }
        chat.error?.let { error ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
                    SText(error, style = Saffron.typography.caption, color = Saffron.colors.danger)
                    if (canRetry(chat)) SChip("Retry", { onEvent(LauncherEvent.Chat(ChatEvent.Retry)) })
                }
            }
        }
    }
}
