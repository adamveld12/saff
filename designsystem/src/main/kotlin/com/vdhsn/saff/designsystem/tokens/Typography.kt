package com.vdhsn.saff.designsystem.tokens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Keeps text readable over any wallpaper. */
private val textShadow = Shadow(SaffronColors().shadow, Offset(0f, 2f), 6f)

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = FontFamily.Default, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, shadow = textShadow)

/** One font family; the text shadow is part of every style. Colors come from [SaffronColors]. */
data class SaffronTypography(
    val display: TextStyle = style(48, 56, FontWeight.Light),
    val title: TextStyle = style(24, 32, FontWeight.Medium),
    val body: TextStyle = style(18, 24),
    val label: TextStyle = style(16, 22, FontWeight.Medium),
    val caption: TextStyle = style(14, 18),
    /** App names under grid icons; small enough that most fit in two lines. */
    val appLabel: TextStyle = style(12, 16),
    /** Tiny state labels, like the ON and OFF of a toggle. */
    val micro: TextStyle = style(11, 14, FontWeight.Bold),
)
