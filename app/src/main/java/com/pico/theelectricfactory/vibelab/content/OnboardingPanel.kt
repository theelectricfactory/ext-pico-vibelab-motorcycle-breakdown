package com.pico.theelectricfactory.vibelab.content

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pico.theelectricfactory.vibelab.R

/** One step of the instructions: a picture, a title and a line or two. */
private class OnboardingStep(@DrawableRes val icon: Int, @StringRes val title: Int, @StringRes val body: Int)

/** The instructions, in the order they come up: the part up close first, then the bike as a whole. */
private val ONBOARDING_STEPS =
    listOf(
        OnboardingStep(R.drawable.ic_onboarding_point, R.string.onboarding_pick_title, R.string.onboarding_pick_body),
        OnboardingStep(R.drawable.ic_onboarding_grab, R.string.onboarding_grab_title, R.string.onboarding_grab_body),
        OnboardingStep(R.drawable.ic_onboarding_scale, R.string.onboarding_scale_title, R.string.onboarding_scale_body),
        OnboardingStep(R.drawable.ic_onboarding_rotate, R.string.onboarding_bike_title, R.string.onboarding_bike_body),
    )

internal val ONBOARDING_STEP_COUNT = ONBOARDING_STEPS.size

/**
 * The instructions, one step at a time, in the ending's place in front of the bike (see
 * [BreakdownState.onboardingStep]). Every step but the last can be skipped; the last starts the
 * exploration.
 *
 * Content only — the look comes from `PanelStyle.kt`.
 */
@Composable
internal fun OnboardingPanel(step: Int, onNext: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    val content = ONBOARDING_STEPS[step.coerceIn(ONBOARDING_STEPS.indices)]
    val last = step >= ONBOARDING_STEPS.lastIndex
    GlassPanel(modifier = modifier) {
        StepDots(count = ONBOARDING_STEPS.size, current = step)
        PanelIllustration(content.icon)
        PanelExplanation(title = localizedString(content.title), body = localizedString(content.body))
        PanelActionRow(
            secondary = if (last) null else localizedString(R.string.onboarding_skip),
            onSecondary = onSkip,
            primary = localizedString(if (last) R.string.onboarding_start else R.string.onboarding_next),
            onPrimary = onNext,
        )
    }
}
