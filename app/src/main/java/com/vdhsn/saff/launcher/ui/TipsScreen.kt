package com.vdhsn.saff.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.vdhsn.saff.designsystem.atoms.SButton
import com.vdhsn.saff.designsystem.atoms.SButtonVariant
import com.vdhsn.saff.designsystem.atoms.SText
import com.vdhsn.saff.designsystem.atoms.scrollFade
import com.vdhsn.saff.designsystem.molecules.SBackButton
import com.vdhsn.saff.designsystem.molecules.STipCard
import com.vdhsn.saff.designsystem.theme.Saffron
import com.vdhsn.saff.launcher.LauncherEvent
import com.vdhsn.saff.launcher.TIPS
import com.vdhsn.saff.launcher.Tip
import com.vdhsn.saff.launcher.WALKTHROUGH_TIPS

@Composable
private fun TipCard(tip: Tip) = STipCard(tip.title, tip.body, illustration = tip.illustration?.let { painterResource(it) })

/** Every tip in a scrolling list, with a way to replay the first-run walkthrough. */
@Composable
fun TipsScreen(onEvent: (LauncherEvent) -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        SBackButton({ onEvent(LauncherEvent.BackPressed) })
        val scroll = rememberScrollState()
        Column(
            Modifier.weight(1f).scrollFade(scroll).verticalScroll(scroll).padding(horizontal = Saffron.spacing.xl).padding(bottom = Saffron.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg),
        ) {
            SText("Tips", style = Saffron.typography.title)
            SButton("Replay walkthrough", { onEvent(LauncherEvent.WalkthroughStarted) }, variant = SButtonVariant.Ghost)
            TIPS.forEach { TipCard(it) }
        }
    }
}

/** The first-run walkthrough: one tip per page, with Next, Skip and Done. */
@Composable
fun WalkthroughScreen(page: Int, onEvent: (LauncherEvent) -> Unit) {
    val last = page == WALKTHROUGH_TIPS.lastIndex
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(Saffron.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Saffron.spacing.lg, Alignment.CenterVertically),
    ) {
        SText("${page + 1} of ${WALKTHROUGH_TIPS.size}", style = Saffron.typography.caption, color = Saffron.colors.textSecondary)
        TipCard(WALKTHROUGH_TIPS[page])
        SButton(if (last) "Done" else "Next", { onEvent(if (last) LauncherEvent.WalkthroughFinished else LauncherEvent.WalkthroughNext) }, Modifier.fillMaxWidth())
        if (!last) SButton("Skip", { onEvent(LauncherEvent.WalkthroughFinished) }, Modifier.fillMaxWidth(), variant = SButtonVariant.Ghost)
    }
}
