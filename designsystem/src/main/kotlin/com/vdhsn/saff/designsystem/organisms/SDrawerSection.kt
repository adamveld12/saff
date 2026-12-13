package com.vdhsn.saff.designsystem.organisms

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.withTimeoutOrNull
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.molecules.SAppRow
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.preview.previewAppIcon
import com.vdhsn.saff.designsystem.theme.Saffron

/**
 * A titled group of apps that [expanded] shows or hides. With no apps, [empty] shows a hint in place of [content];
 * the caller supplies the hint's gestures through [emptyModifier] and the section's through [modifier].
 * A quick tap on the label calls [onLabelTap] with the label's window bounds (announced as [labelTapDescription] to screen readers) and keeps it from reaching [modifier]'s gestures; longer presses and drags still do.
 */
@Composable
fun SDrawerSection(
    label: String,
    expanded: Boolean,
    empty: Boolean,
    modifier: Modifier = Modifier,
    emptyModifier: Modifier = Modifier,
    onLabelTap: ((Rect) -> Unit)? = null,
    labelTapDescription: String? = null,
    content: @Composable () -> Unit,
) = Column(modifier) {
    val tap by rememberUpdatedState(onLabelTap)
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val tapLabel = { coords?.takeIf { it.isAttached }?.let { c -> tap?.invoke(c.boundsInWindow()) } }
    val labelTap = if (onLabelTap == null) Modifier else Modifier
        .onGloballyPositioned { coords = it }
        .pointerInput(Unit) { tapOnLabel { tapLabel() } }
        .semantics { role = Role.Button; onClick(labelTapDescription) { tapLabel(); true } }
    SText(label, Modifier.fillMaxWidth().then(labelTap).padding(vertical = Saffron.spacing.md), style = Saffron.typography.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    AnimatedVisibility(expanded) {
        Column {
            if (empty) {
                SText(
                    "No apps — tap to add", emptyModifier.fillMaxWidth().padding(start = Saffron.spacing.lg, top = Saffron.spacing.sm, bottom = Saffron.spacing.lg),
                    style = Saffron.typography.label, color = Saffron.colors.textSecondary,
                )
            }
            content()
        }
    }
}

/** Calls [onTap] for a press released within the long-press time and touch slop, and consumes that release so a parent's tap gesture skips it; the press itself stays unconsumed, so a parent's long-press and drags still work. A flick or a release others consumed is left to the parent. */
private suspend fun PointerInputScope.tapOnLabel(onTap: () -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() } ?: return@awaitEachGesture
    if (up.isConsumed || (up.position - down.position).getDistance() > viewConfiguration.touchSlop) return@awaitEachGesture
    up.consume()
    onTap()
}

@ShowkaseComposable(name = "SDrawerSection", group = "Organisms")
@Preview(widthDp = 360)
@Composable
fun SDrawerSectionStates() = PreviewBackdrop {
    Column(verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        val icon = previewAppIcon()
        SDrawerSection("Work", expanded = true, empty = false) {
            Column(Modifier.padding(start = Saffron.spacing.lg), verticalArrangement = Arrangement.spacedBy(Saffron.spacing.sm)) {
                SAppRow(icon, "Mail")
                SAppRow(icon, "Calendar")
            }
        }
        SDrawerSection("Empty", expanded = true, empty = true) {}
        SDrawerSection("Collapsed", expanded = false, empty = false) { SAppRow(icon, "Hidden") }
    }
}
