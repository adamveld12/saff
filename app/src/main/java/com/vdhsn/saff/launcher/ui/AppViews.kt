package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.molecules.SAppCell
import com.vdhsn.saff.designsystem.molecules.SAppRow
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.AppEntry
import com.vdhsn.saff.launcher.AppId
import com.vdhsn.saff.launcher.WidgetProvider

/** The app's icon: the cached one at once if there is one, otherwise loaded and shown when ready. */
@Composable
private fun rememberIcon(id: AppId, loadIcon: suspend (AppId) -> ImageBitmap?): ImageBitmap? {
    val cached = LocalCachedIcon.current
    // Keyed on the app, so a slot reused for another app starts over instead of keeping the old icon.
    return key(id) { produceState(cached(id), id) { if (value == null) value = loadIcon(id) }.value }
}

/** Icon + name row; the caller supplies gestures and padding through [modifier]. */
@Composable
fun AppRow(app: AppEntry, loadIcon: suspend (AppId) -> ImageBitmap?, modifier: Modifier = Modifier, showLabel: Boolean = true) {
    val icon = rememberIcon(app.id, loadIcon)
    SAppRow(icon, app.label, modifier, showLabel)
}

/** A widget provider's label with its [app]'s icon and, when the name differs, the app's name below; the caller supplies gestures through [modifier]. */
@Composable
fun WidgetProviderRow(provider: WidgetProvider, app: AppEntry?, loadIcon: suspend (AppId) -> ImageBitmap?, modifier: Modifier = Modifier) {
    val icon = app?.let { rememberIcon(it.id, loadIcon) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        SAppRow(icon, "", showLabel = false)
        Column(Modifier.padding(start = Saffron.spacing.lg)) {
            SText(provider.label)
            if (app != null && !app.label.equals(provider.label, ignoreCase = true)) SText(app.label, style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
        }
    }
}

/** Icon with its name below, up to two lines; the caller supplies gestures and size through [modifier]. */
@Composable
fun AppCell(app: AppEntry, loadIcon: suspend (AppId) -> ImageBitmap?, modifier: Modifier = Modifier, showLabel: Boolean = true) {
    val icon = rememberIcon(app.id, loadIcon)
    SAppCell(icon, app.label, modifier.fillMaxSize(), showLabel)
}

/** Height of an [AppCell], as [SAppCell] lays it out: icon plus two label lines (none without labels), so it grows with the system font scale and all cells match. */
@Composable
fun appCellHeight(showLabel: Boolean = true): Dp = with(LocalDensity.current) {
    Saffron.spacing.xs * 2 + Saffron.sizes.appIcon + if (showLabel) Saffron.spacing.xs + Saffron.typography.appLabel.lineHeight.toDp() * 2 else 0.dp
}

/** Distance from the grid's outer edge to the first (and last) column's icon, which is centred in a cell of width / [cols]. */
@Composable
fun iconInset(width: Dp, cols: Int): Dp = (width / cols - Saffron.sizes.appIcon) / 2

/** A widget's host view, [rows] rows tall and as wide as its drawer; the widget is told its size once laid out. */
@Composable
fun WidgetView(id: Int, rows: Int) {
    val host = LocalWidgetHost.current
    val density = LocalDensity.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    AndroidView(
        { host.view(it, id) }, Modifier.fillMaxWidth().height(Saffron.sizes.widgetRow * rows).onSizeChanged { size = it },
        update = { with(density) { host.resize(it, size.width.toDp().value.toInt(), size.height.toDp().value.toInt()) } },
    )
}
