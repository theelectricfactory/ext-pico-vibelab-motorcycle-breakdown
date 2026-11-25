package com.pico.theelectricfactory.vibelab.content

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pico.theelectricfactory.vibelab.R

/**
 * The left panel: how much of the bike has been explored, then the bike's systems as an accordion,
 * with the open system's parts under it. Between them, a switch between the exploded bike and the
 * whole bike put together. The gear in its title opens the [SettingsPanel] in its place.
 *
 * Content only — the look comes from `PanelStyle.kt`. Stateless: everything it shows comes in as
 * arguments and every tap goes out as a callback; [MotorcycleStage] wires both to [BreakdownState].
 */
@Composable
internal fun PartsPanel(
    openSystem: MotorcycleSystem?,
    focusedPart: MotorcyclePart?,
    exploredCount: Int,
    isExplored: (MotorcyclePart) -> Boolean,
    exploded: Boolean,
    onShowExploded: (Boolean) -> Unit,
    onToggleSystem: (MotorcycleSystem) -> Unit,
    onSelectPart: (MotorcyclePart) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = MOTORCYCLE_PARTS.size
    GlassPanel(modifier = modifier) {
        PanelProgressHeader(
            title = localizedString(R.string.parts_title),
            label = localizedString(R.string.parts_progress, exploredCount, total),
            value = "${exploredCount * 100 / total}%",
            progress = exploredCount.toFloat() / total,
            action = {
                PanelIconButton(
                    icon = R.drawable.ic_settings,
                    contentDescription = localizedString(R.string.settings_open),
                    onClick = onOpenSettings,
                )
            },
        )
        ChoiceRow {
            ChoiceOption(
                text = localizedString(R.string.view_exploded),
                selected = exploded,
                onClick = { onShowExploded(true) },
            )
            ChoiceOption(
                text = localizedString(R.string.view_assembled),
                selected = !exploded,
                onClick = { onShowExploded(false) },
            )
        }
        CategoryList {
            for (system in MotorcycleSystem.entries) {
                val isOpen = system == openSystem
                CategoryRow(
                    icon = system.icon,
                    label = localizedString(system.label),
                    open = isOpen,
                    onClick = { onToggleSystem(system) },
                )
                if (isOpen) {
                    SubItemList {
                        for (part in partsOf(system)) {
                            SubItem(
                                label = part.title,
                                selected = part == focusedPart,
                                done = isExplored(part),
                                onClick = { onSelectPart(part) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private val MotorcycleSystem.icon: Int
    @DrawableRes
    get() =
        when (this) {
            MotorcycleSystem.BODY -> R.drawable.ic_body
            MotorcycleSystem.FRAME_SUSPENSION -> R.drawable.ic_frame
            MotorcycleSystem.ENGINE_DRIVE -> R.drawable.ic_engine
            MotorcycleSystem.WHEELS_BRAKES -> R.drawable.ic_wheel
            MotorcycleSystem.CONTROLS_LIGHTS -> R.drawable.ic_controls
        }
