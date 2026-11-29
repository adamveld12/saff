package com.vdhsn.saff.designsystem.atoms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.Preview
import com.airbnb.android.showkase.annotation.ShowkaseComposable
import com.vdhsn.saff.designsystem.preview.PreviewBackdrop
import com.vdhsn.saff.designsystem.theme.Saffron

/** An accent spinner; pass [progress] in 0..1 for a determinate ring. */
@Composable
fun SProgress(modifier: Modifier = Modifier, progress: Float? = null) {
    val size = Modifier.size(Saffron.sizes.icon).then(modifier)
    val c = Saffron.colors
    val stroke = Saffron.sizes.progressStroke
    if (progress == null) CircularProgressIndicator(size, c.accent, stroke, c.surfaceInset, StrokeCap.Round)
    else CircularProgressIndicator({ progress }, size, c.accent, stroke, c.surfaceInset, StrokeCap.Round)
}

@ShowkaseComposable(name = "SProgress", group = "Atoms")
@Preview(widthDp = 360)
@Composable
fun SProgressStates() = PreviewBackdrop {
    Row(horizontalArrangement = Arrangement.spacedBy(Saffron.spacing.lg)) {
        SProgress()
        SProgress(progress = 0.25f)
        SProgress(progress = 0.65f)
        SProgress(progress = 1f)
    }
}
