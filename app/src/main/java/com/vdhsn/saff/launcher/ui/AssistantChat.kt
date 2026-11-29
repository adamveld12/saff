package com.vdhsn.saff.launcher.ui

import com.vdhsn.saff.designsystem.atoms.scrollFade
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vdhsn.saff.launcher.ChatEvent
import com.vdhsn.saff.launcher.ChatState
import com.vdhsn.saff.launcher.Confirmation
import com.vdhsn.saff.launcher.confirmationLines
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.ToolCall
import com.vdhsn.saff.launcher.chatRows
import com.vdhsn.saff.launcher.humanTool
import com.vdhsn.saff.launcher.markdown
import com.vdhsn.saff.launcher.modelStatusText
import com.vdhsn.saff.launcher.ChatItem
import com.vdhsn.saff.launcher.visibleItems
import com.vdhsn.saff.launcher.collapsible
import com.vdhsn.saff.launcher.groupedArgs
import com.vdhsn.saff.launcher.groupedResult
import com.vdhsn.saff.launcher.stoppedText
import com.vdhsn.saff.launcher.working

/** The assistant transcript: the question and reply texts, then a confirm or cancel chip while a tool waits, then any error. */
@Composable
fun AssistantChat(chat: ChatState, onEvent: (LauncherEvent) -> Unit, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    // A new row animates into view; a reply growing token by token just stays in view, without restarting an animation per token.
    val rows = chatRows(chat)
    LaunchedEffect(rows) { if (rows > 0) list.animateScrollToItem(rows - 1) }
    val replyLength = chat.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(replyLength) { if (rows > 0 && !list.isScrollInProgress) list.scrollToItem(rows - 1) }
    LazyColumn(modifier.scrollFade(list), list) {
        modelStatusText(chat)?.let { status -> item { Text(status, fontSize = 14.sp, style = textShadow, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) } }
        itemsIndexed(visibleItems(chat), contentType = { _, item -> item::class }) { index, item ->
            when (item) {
                is ChatItem.Tools -> ToolCard(item.name, item.calls, index in chat.expanded) { onEvent(LauncherEvent.Chat(ChatEvent.ToolToggled(index))) }
                is ChatItem.Message -> Text(
                    // Parsed once per text, not again for every message each time a token arrives.
                    remember(item.text, item.fromUser) { if (item.fromUser) AnnotatedString(item.text) else markdown(item.text) }, fontSize = 16.sp, style = textShadow,
                    color = LocalContentColor.current.copy(alpha = if (item.fromUser) 0.7f else 1f),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
        }
        if (working(chat)) item {
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), LocalContentColor.current, strokeWidth = 2.dp)
                Chip("Stop") { onEvent(LauncherEvent.Chat(ChatEvent.Stop)) }
            }
        }
        chat.pendingConfirmation?.let { ask ->
            item {
                ApprovalCard(ask, { onEvent(LauncherEvent.Chat(ChatEvent.Confirmed)) }) { onEvent(LauncherEvent.Chat(ChatEvent.Rejected)) }
            }
        }
        stoppedText(chat)?.let { stopped ->
            item {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    Text(stopped, fontSize = 14.sp, style = textShadow)
                    Chip("Continue") { onEvent(LauncherEvent.Chat(ChatEvent.Submit("continue"))) }
                }
            }
        }
        chat.error?.let { error ->
            item {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    Text(error, fontSize = 14.sp, style = textShadow)
                    if (chat.interrupted != null) Chip("Retry") { onEvent(LauncherEvent.Chat(ChatEvent.Retry)) }
                }
            }
        }
    }
}

@Composable
private fun ToolCard(name: String, calls: List<ToolCall>, expanded: Boolean, onToggle: () -> Unit) {
    val result = groupedResult(calls)
    val long = collapsible(result)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).background(LocalContentColor.current.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .clickable(enabled = long, onClick = onToggle).padding(12.dp),
    ) {
        Text(humanTool(name) + if (calls.size > 1) " \u00d7${calls.size}" else "", fontSize = 16.sp, style = textShadow)
        groupedArgs(calls).forEach { (key, value) -> Text("$key: $value", fontSize = 14.sp, style = textShadow, color = LocalContentColor.current.copy(alpha = 0.7f), maxLines = 3, overflow = TextOverflow.Ellipsis) }
        // Long results start as one line; tapping the card shows them in full.
        Text(
            result, fontSize = 14.sp, style = textShadow, color = LocalContentColor.current.copy(alpha = 0.7f),
            maxLines = if (long && !expanded) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
        )
        if (long) Text(if (expanded) "Show less" else "Show more", fontSize = 13.sp, style = textShadow, color = LocalContentColor.current.copy(alpha = 0.5f))
    }
}

@Composable
private fun ApprovalCard(ask: Confirmation, onAllow: () -> Unit, onCancel: () -> Unit) {
    val ink = LocalContentColor.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).background(ink.copy(alpha = 0.28f), RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text(humanTool(ask.tool) + "?", fontSize = 16.sp, style = textShadow)
        confirmationLines(ask).forEach { Text(it, fontSize = 14.sp, style = textShadow, color = ink.copy(alpha = 0.85f), maxLines = 3, overflow = TextOverflow.Ellipsis) }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onAllow, Modifier.weight(1f).height(48.dp)) { Text("Allow") }
            OutlinedButton(onCancel, Modifier.weight(1f).height(48.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = ink), border = BorderStroke(1.dp, ink.copy(alpha = 0.6f))) { Text("Cancel") }
        }
    }
}

@Composable
private fun Chip(text: String, onClick: () -> Unit) =
    Text(
        text, fontSize = 14.sp, style = textShadow,
        modifier = Modifier.background(LocalContentColor.current.copy(alpha = 0.18f), CircleShape).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
    )
