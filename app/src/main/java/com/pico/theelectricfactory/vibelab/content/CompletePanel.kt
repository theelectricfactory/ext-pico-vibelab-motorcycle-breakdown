package com.pico.theelectricfactory.vibelab.content

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pico.theelectricfactory.vibelab.R

/**
 * The end of the exploration: shown in front of the bike once every part has been brought up
 * close and the last one is back in the bike (see [BreakdownState.isComplete]), with a way to start
 * over.
 *
 * Content only — the look comes from `PanelStyle.kt`.
 */
@Composable
internal fun CompletePanel(onRestart: () -> Unit, modifier: Modifier = Modifier) {
    GlassPanel(modifier = modifier) {
        CelebrationCard(localizedString(R.string.complete_title))
        PanelAction(text = localizedString(R.string.complete_restart), onClick = onRestart)
    }
}
