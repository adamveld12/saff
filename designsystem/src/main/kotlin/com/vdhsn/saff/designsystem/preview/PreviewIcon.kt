package com.vdhsn.saff.designsystem.preview

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Offset

/** A stand-in app icon: a flat disc, so previews need no real launcher icons. */
internal fun previewAppIcon(color: Color = Color(0xFF4CAF50)): ImageBitmap = ImageBitmap(96, 96).also {
    Canvas(it).drawCircle(Offset(48f, 48f), 44f, Paint().apply { this.color = color })
}
