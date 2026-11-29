package com.vdhsn.saff.designsystem.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.designsystem.theme.SaffronTheme

/** Glass tokens are translucent, so previews sit on a wallpaper-like backdrop. */
@Composable
internal fun PreviewBackdrop(content: @Composable () -> Unit) = SaffronTheme {
    Box(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF1B3A6B), Color(0xFF8A3D6E)))).padding(Saffron.spacing.lg)) { content() }
}
