package com.pico.theelectricfactory.vibelab.content

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pico.theelectricfactory.vibelab.R

/**
 * The settings, shown in the parts panel's place when its gear is pressed: the interface language,
 * whether the music and the sound effects play, whether the virtual background hides the room, and
 * a way back to the instructions.
 * Each language is listed by its own name, so whoever needs it can find it.
 *
 * Content only — the look comes from `PanelStyle.kt`. Every change takes effect at once and is saved
 * (see [AppSettings]).
 */
@Composable
internal fun SettingsPanel(
    language: Language,
    musicOn: Boolean,
    soundsOn: Boolean,
    backgroundOn: Boolean,
    onSelectLanguage: (Language) -> Unit,
    onMusicChange: (Boolean) -> Unit,
    onSoundsChange: (Boolean) -> Unit,
    onBackgroundChange: (Boolean) -> Unit,
    onShowInstructions: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassPanel(modifier = modifier) {
        PanelTitle(
            text = localizedString(R.string.settings_title),
            leading = {
                PanelIconButton(
                    icon = R.drawable.ic_back,
                    contentDescription = localizedString(R.string.settings_back),
                    onClick = onBack,
                )
            },
        )
        PanelSection(heading = localizedString(R.string.settings_language)) {
            ChoiceRow {
                for (option in Language.entries) {
                    ChoiceOption(
                        text = option.nativeName,
                        selected = option == language,
                        onClick = { onSelectLanguage(option) },
                        language = option,
                    )
                }
            }
        }
        PanelSection(heading = localizedString(R.string.settings_sound)) {
            ToggleRow(localizedString(R.string.settings_music), musicOn, onMusicChange)
            ToggleRow(localizedString(R.string.settings_sound_effects), soundsOn, onSoundsChange)
        }
        PanelSection(heading = localizedString(R.string.settings_view)) {
            ToggleRow(localizedString(R.string.settings_background), backgroundOn, onBackgroundChange)
        }
        PanelSection(heading = localizedString(R.string.settings_help)) {
            PanelSecondaryAction(
                text = localizedString(R.string.settings_instructions),
                onClick = onShowInstructions,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
