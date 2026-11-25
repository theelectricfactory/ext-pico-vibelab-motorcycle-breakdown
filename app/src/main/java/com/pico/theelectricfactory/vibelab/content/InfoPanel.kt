package com.pico.theelectricfactory.vibelab.content

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pico.theelectricfactory.vibelab.R

/**
 * The right panel: what the part up close does, what it is made of, a fun fact, and a two-option
 * quiz. With no part up close it only invites a pick.
 *
 * Content only — the look comes from `PanelStyle.kt`, and every word about a part comes from the
 * content files through [PartContent].
 *
 * A wrong answer can be retried; the right one locks the quiz (see [BreakdownState.answerQuiz]).
 */
@Composable
internal fun InfoPanel(
    part: MotorcyclePart?,
    quizAnswer: Int?,
    onAnswer: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassPanel(modifier = modifier) {
        if (part == null) {
            PanelTitle(localizedString(R.string.info_title))
            PanelBody(localizedString(R.string.info_empty))
            return@GlassPanel
        }
        val content = part.content
        if (content == null) {
            PanelTitle(part.title)
        } else {
            PanelTitle(eyebrow = content.eyebrow, text = content.name)
            PanelSection(heading = localizedString(R.string.info_what_it_does)) { PanelBody(content.whatItDoes) }
            SpecsCard(listOf(localizedString(R.string.info_made_of) to content.madeOf))
            HighlightCard(
                icon = R.drawable.ic_bulb,
                heading = localizedString(R.string.info_did_you_know),
                text = content.didYouKnow,
            )
            PanelGroup {
                PanelPrompt(heading = localizedString(R.string.quiz_title), prompt = content.quizQuestion)
                val settled = quizAnswer == content.quizAnswer
                content.quizOptions.forEachIndexed { index, option ->
                    AnswerOption(
                        text = "${'A' + index}) $option",
                        state =
                            when {
                                index != quizAnswer -> AnswerState.NEUTRAL
                                index == content.quizAnswer -> AnswerState.CORRECT
                                else -> AnswerState.INCORRECT
                            },
                        enabled = !settled,
                        onClick = { onAnswer(index) },
                    )
                }
                if (quizAnswer != null) {
                    val correct = quizAnswer == content.quizAnswer
                    if (correct) {
                        AnswerFeedback(correct = true, text = localizedString(R.string.quiz_correct))
                    } else {
                        AnswerFeedback(
                            correct = false,
                            text = localizedString(R.string.quiz_incorrect),
                            detail = content.ifWrong,
                        )
                    }
                }
            }
        }
    }
}
