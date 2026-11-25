package com.pico.theelectricfactory.vibelab.content

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.haptic.controllerHapticFeedback
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.layout.offset
import com.pico.theelectricfactory.vibelab.R
import com.pico.theelectricfactory.vibelab.theme.BarlowFontFamily
import com.pico.theelectricfactory.vibelab.theme.NotoSansScFontFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The single place the panels' look is defined, taken from the app's design:
 * dark warm glass, gold accents, Barlow type.
 *
 * Nothing below is specific to one panel's content: every panel is a [GlassPanel] assembled from the
 * building blocks here, and they all read the tokens here. Change a value in this file and every panel
 * follows. Panel files hold content and nothing else.
 *
 * Sizes are the design's pixels as dp, text sizes as sp. The design's drop shadows are left out: the
 * panels float in a lit room, where a flat drop shadow under them reads as a smudge.
 */

// ---------------------------------------------------------------------------------------------
// Tokens
// ---------------------------------------------------------------------------------------------

/** Panels share one width so they line up when placed side by side. */
internal val PANEL_WIDTH = 640.dp

/**
 * The room each panel's attachment reserves. A panel's content grows as systems open and parts are
 * picked, and an attachment that wraps its first content does not grow with it, so the attachment is
 * sized for the tallest content instead: the parts list with its six-part system open (~1,120 dp),
 * or the info panel with a long description, the quiz feedback and the action (~1,250 dp). The glass
 * only covers the content; the rest of the area stays clear.
 */
private val PANEL_MAX_HEIGHT = 1400.dp

/**
 * Panels are laid out at this fraction of the display density.
 *
 * An attachment can be no taller than the Stage, 1,440 px, which at the display's 2x density is only
 * 720 dp — far short of [PANEL_MAX_HEIGHT]. Laid out at half density, the design's dp map to half as
 * many pixels and the tallest panel fits. Placement compensates by scaling the panels up by
 * [PANEL_SPACE_SCALE_COMPENSATION], so their size in the room is unchanged. The cost is resolution:
 * text is drawn with half the pixels.
 */
private const val PANEL_DENSITY_FACTOR = 0.5f

/** Multiply a panel's scale in space by this to undo [PANEL_DENSITY_FACTOR]. */
internal const val PANEL_SPACE_SCALE_COMPENSATION = 1f / PANEL_DENSITY_FACTOR

@Composable
private fun panelDensity(): Density {
    val display = LocalDensity.current
    return Density(display.density * PANEL_DENSITY_FACTOR, display.fontScale)
}

private val PANEL_CORNER_RADIUS = 40.dp
private val PANEL_PADDING = 48.dp
private val PANEL_SECTION_GAP = 32.dp

private val CARD_CORNER_RADIUS = 24.dp
private val PILL_CORNER_RADIUS = 40.dp

/** Interactive rows sit proud of the glass, for real depth under the controller ray. */
private val FLOATING_ROW_Z_OFFSET = 16.dp

private val Gold = Color(0xFFD9B670)

private val TEXT_PRIMARY = Color(0xFFF4EFE4)
private val TEXT_SECONDARY = Color(0xFFBDB4A2)
private val TEXT_BODY = Color(0xFFD9D2C4)
private val TEXT_FACT = Color(0xFFE3DACA)
private val TEXT_DETAIL = Color(0xFFE3D9C9)
private val TEXT_HEADING = Color(0xFFEED7A0)
private val TEXT_ACCENT = Gold
private val TEXT_LABEL = Color(0xFF8E8676)
private val TEXT_CORRECT = Color(0xFF9BE8B4)
private val TEXT_INCORRECT = Color(0xFFFFADA6)

private val PANEL_GRADIENT =
    Brush.verticalGradient(listOf(Color(46, 41, 34).copy(alpha = 0.78f), Color(21, 19, 15).copy(alpha = 0.82f)))

private val SURFACE_SUBTLE = Color.White.copy(alpha = 0.06f)
private val SURFACE_CARD = Color.White.copy(alpha = 0.07f)
private val SURFACE_OPTION = Color.White.copy(alpha = 0.08f)
private val SURFACE_INDICATOR = Color.White.copy(alpha = 0.14f)
private val SURFACE_TRACK = Color.White.copy(alpha = 0.10f)
private val SURFACE_SUNKEN = Color.Black.copy(alpha = 0.28f)
private val SURFACE_ICON_OPEN = Gold.copy(alpha = 0.18f)

private fun goldGradient(from: Float, to: Float) =
    Brush.horizontalGradient(listOf(Gold.copy(alpha = from), Gold.copy(alpha = to)))

private val OPEN_ROW_GRADIENT = goldGradient(0.24f, 0.10f)
private val SELECTED_ROW_GRADIENT = goldGradient(0.36f, 0.16f)
private val FACT_CARD_GRADIENT = goldGradient(0.20f, 0.07f)
private val PROGRESS_GRADIENT = Brush.horizontalGradient(listOf(Color(0xFFA9823F), Color(0xFFF3D894)))

private val CORRECT_SURFACE = Color(61, 190, 110).copy(alpha = 0.24f)
private val CORRECT_INDICATOR = Color(0xFF2FA65C)
private val INCORRECT_SURFACE = Color(229, 83, 75).copy(alpha = 0.24f)
private val INCORRECT_INDICATOR = Color(0xFFD2433B)

private fun barlow(
    weight: FontWeight,
    size: Float,
    lineHeight: Float = 1.2f,
    letterSpacing: TextUnit = TextUnit.Unspecified,
) =
    TextStyle(
        fontFamily = BarlowFontFamily,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = (size * lineHeight).sp,
        letterSpacing = letterSpacing,
    )

/*
 * Chinese text is set in Noto Sans SC instead of Barlow, at adjusted sizes, so it reads as well as the
 * English at the panels' half-density resolution:
 * - large sizes come down a little: a Chinese character fills its whole em square, where Latin letters
 *   fill about half of it, so at the same size a Chinese title looks much heavier;
 * - small sizes come up: a character packs many strokes into one em, and below [CHINESE_MIN_SIZE] at
 *   half density the dense ones (器, 薄, 镜) blur together;
 * - lines open up by [CHINESE_EXTRA_LINE_HEIGHT]: every character is full height, so lines set at the
 *   Latin spacing look crowded.
 * Chinese is also more compact than English, so nothing that fits in English overflows in Chinese.
 */
private const val CHINESE_LARGE_SIZE = 40f
private const val CHINESE_LARGE_FACTOR = 0.88f
private const val CHINESE_MIN_SIZE = 22f
private const val CHINESE_EXTRA_LINE_HEIGHT = 0.2f

/** [this] style, the design's English one, as text in [language] is set. */
private fun TextStyle.inLanguage(language: Language): TextStyle {
    if (language == Language.ENGLISH) return this
    val size = fontSize.value
    val chinese = if (size >= CHINESE_LARGE_SIZE) size * CHINESE_LARGE_FACTOR else maxOf(size, CHINESE_MIN_SIZE)
    val lineRatio = lineHeight.value / size + CHINESE_EXTRA_LINE_HEIGHT
    return copy(fontFamily = NotoSansScFontFamily, fontSize = chinese.sp, lineHeight = (chinese * lineRatio).sp)
}

/** All text on the panels goes through here, in [language]'s typeface and sizes. */
@Composable
private fun PanelText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    language: Language = AppSettings.language,
) {
    Text(text = text, style = style.inLanguage(language), color = color, modifier = modifier)
}

private val TitleStyle = barlow(FontWeight.SemiBold, 64f, lineHeight = 1.1f)
private val EyebrowStyle = barlow(FontWeight.SemiBold, 20f, letterSpacing = 2.4.sp)
private val HeadingStyle = barlow(FontWeight.SemiBold, 26f)
private val BodyStyle = barlow(FontWeight.Normal, 24f, lineHeight = 1.4f)
private val FactStyle = barlow(FontWeight.Normal, 22f, lineHeight = 1.4f)
private val CaptionStyle = barlow(FontWeight.Medium, 24f)
private val CaptionStrongStyle = barlow(FontWeight.SemiBold, 24f)
private val SpecLabelStyle = barlow(FontWeight.SemiBold, 18f, letterSpacing = 1.8.sp)
private val CategoryStyle = barlow(FontWeight.Medium, 28f)
private val ListItemStyle = barlow(FontWeight.Medium, 26f)

private fun TextStyle.strong() = copy(fontWeight = FontWeight.SemiBold)

// ---------------------------------------------------------------------------------------------
// Panel and text
// ---------------------------------------------------------------------------------------------

/**
 * The glass surface every panel is built on.
 *
 * Laid out at [PANEL_DENSITY_FACTOR] of the display density, so it fits its attachment.
 *
 * The recipe: `clip` first so the gradient follows the rounded corners, then the dark gradient, then
 * `padding` so the content clears the edge. There is no system `backgroundMaterial` under it: the
 * system glass lightens the panel to a flat grey, while the design is a dark warm gradient that is
 * nearly opaque anyway.
 */
@Composable
internal fun GlassPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalDensity provides panelDensity()) {
        Column(
            modifier =
                modifier
                    // The attachment reserves the tallest panel's height; hug the content instead.
                    .wrapContentHeight(Alignment.Top)
                    .width(PANEL_WIDTH)
                    .clip(RoundedCornerShape(PANEL_CORNER_RADIUS))
                    .background(PANEL_GRADIENT)
                    .padding(PANEL_PADDING),
            verticalArrangement = Arrangement.spacedBy(PANEL_SECTION_GAP),
            content = content,
        )
    }
}

/** How long every panel takes to fade in or out. */
internal const val PANEL_FADE_MILLIS = 400

/**
 * Every panel appears and disappears through this: a fade in when [visible] turns true — including
 * the first time, when the scene opens — and a fade out when it turns false. A hidden panel leaves
 * the composition, so nothing on it can be pressed.
 */
@Composable
internal fun FadingPanel(visible: Boolean, content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn(tween(PANEL_FADE_MILLIS)),
        exit = fadeOut(tween(PANEL_FADE_MILLIS)),
    ) {
        content()
    }
}

/** Swaps what a panel shows with a cross-fade whenever [target] changes. */
@Composable
internal fun <T> FadingSwap(target: T, content: @Composable (T) -> Unit) {
    Crossfade(targetState = target, animationSpec = tween(PANEL_FADE_MILLIS), label = "panel") { content(it) }
}

/** A panel's heading. */
@Composable
internal fun PanelTitle(text: String) {
    PanelText(text = text, style = TitleStyle, color = TEXT_PRIMARY)
}

/** A panel's heading with a round button before it, after it, or both — back, settings. */
@Composable
internal fun PanelTitle(
    text: String,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Box(modifier = Modifier.weight(1f)) { PanelTitle(text) }
        trailing?.invoke()
    }
}

/** A panel heading with a small gold category line above it. */
@Composable
internal fun PanelTitle(eyebrow: String, text: String) {
    Column(
        modifier = Modifier.padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PanelText(text = eyebrow.uppercase(), style = EyebrowStyle, color = TEXT_ACCENT)
        PanelTitle(text)
    }
}

/** Running text on a panel. */
@Composable
internal fun PanelBody(text: String) {
    PanelText(text = text, style = BodyStyle, color = TEXT_BODY)
}

/** A titled block of content: a gold heading, then whatever goes under it. */
@Composable
internal fun PanelSection(heading: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PanelText(text = heading, style = HeadingStyle, color = TEXT_HEADING)
        content()
    }
}

/** A heading with a short line under it, set tight — the quiz's title and question. */
@Composable
internal fun PanelPrompt(heading: String, prompt: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PanelText(text = heading, style = HeadingStyle, color = TEXT_HEADING)
        PanelText(text = prompt, style = CaptionStyle, color = TEXT_PRIMARY)
    }
}

/** A group of related blocks set closer together than the panel's sections. */
@Composable
internal fun PanelGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
}

// ---------------------------------------------------------------------------------------------
// Progress
// ---------------------------------------------------------------------------------------------

/**
 * A panel title over a progress line — "18 of 25 parts explored · 72%" — and a gold bar. [action], if
 * given, sits at the end of the title's line.
 */
@Composable
internal fun PanelProgressHeader(
    title: String,
    label: String,
    value: String,
    progress: Float,
    action: (@Composable () -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PanelTitle(title, trailing = action)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PanelText(text = label, style = CaptionStyle, color = TEXT_SECONDARY, modifier = Modifier.weight(1f))
            PanelText(text = value, style = CaptionStrongStyle, color = TEXT_ACCENT)
        }
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(SURFACE_TRACK)
        ) {
            Box(
                modifier =
                    Modifier.fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(PROGRESS_GRADIENT)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Cards
// ---------------------------------------------------------------------------------------------

/** A row of label/value pairs on a light card: "MADE OF · Aluminium", "SIZE · 38 × 30 cm". */
@Composable
internal fun SpecsCard(specs: List<Pair<String, String>>) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(CARD_CORNER_RADIUS))
                .background(SURFACE_CARD)
                .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        for ((label, value) in specs) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PanelText(text = label.uppercase(), style = SpecLabelStyle, color = TEXT_LABEL)
                PanelText(text = value, style = CaptionStyle, color = TEXT_PRIMARY)
            }
        }
    }
}

/** A gold-tinted card with an icon heading, for the fun fact. */
@Composable
internal fun HighlightCard(@DrawableRes icon: Int, heading: String, text: String) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(CARD_CORNER_RADIUS))
                .background(FACT_CARD_GRADIENT)
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            DesignIcon(icon, 28.dp)
            PanelText(text = heading, style = HeadingStyle, color = TEXT_HEADING)
        }
        PanelText(text = text, style = FactStyle, color = TEXT_FACT)
    }
}

// ---------------------------------------------------------------------------------------------
// Interactive rows
// ---------------------------------------------------------------------------------------------

/**
 * The surface every tappable thing on a panel repeats: depth, shape, fill, hover, press glow,
 * haptics. Callers add only their padding.
 *
 * Tap works with no input plumbing anywhere: PICO OS delivers controller/hand ray hits on the panel
 * as ordinary pointer events, and each `AttachmentPanel` is a real `ComposeView`, so from here on it
 * is plain Compose click handling. The spatial touches are [spatialHoverEffect] (the hover highlight,
 * composited by the OS for any interactor), `indication = LocalIndication.current` (SpatialUI's
 * press glow) and [controllerHapticFeedback] (controller rumble on press). Order matters: `clip`
 * first so the fill and the highlight follow the rounded corners, and [spatialHoverEffect] before
 * `clickable` so it covers the same area the click does.
 */
@Composable
private fun Modifier.tappableSurface(
    radius: Dp,
    fill: Brush?,
    onClick: () -> Unit,
    enabled: Boolean = true,
    fillWidth: Boolean = true,
    role: Role = Role.Button,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val sized = if (fillWidth) fillMaxWidth() else this
    val shaped = sized.offset(z = FLOATING_ROW_Z_OFFSET).clip(RoundedCornerShape(radius))
    val filled = if (fill != null) shaped.background(fill) else shaped
    // Disabled: the same shape and fill, but no hover, press or haptics, so it reads as inert.
    if (!enabled) return filled
    return filled
        .spatialHoverEffect()
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            role = role,
            onClick = onClick,
        )
        .controllerHapticFeedback(interactionSource = interactionSource)
}

private fun solid(color: Color) = Brush.linearGradient(listOf(color, color))

/**
 * A panel's main action: a full-width gold pill. It wears the selected row's gold, so it reads as
 * the one thing to press, with the same hover, press and haptics as every other row.
 */
@Composable
internal fun PanelAction(text: String, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier.tappableSurface(PILL_CORNER_RADIUS, SELECTED_ROW_GRADIENT, onClick)
                .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        PanelText(text = text, style = CategoryStyle.strong(), color = TEXT_PRIMARY)
    }
}

/**
 * A quieter action than [PanelAction], for the way out or a side door: the answer pills' plain fill.
 * As wide as [modifier] makes it: `fillMaxWidth()` on its own, a weight in a row.
 */
@Composable
internal fun PanelSecondaryAction(text: String, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier =
            modifier
                .tappableSurface(PILL_CORNER_RADIUS, solid(SURFACE_OPTION), onClick, fillWidth = false)
                .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        PanelText(text = text, style = CategoryStyle, color = TEXT_SECONDARY)
    }
}

/** A quiet action and the main one side by side, sharing the width: "Skip" and "Next". */
@Composable
internal fun PanelActionRow(secondary: String?, onSecondary: () -> Unit, primary: String, onPrimary: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (secondary != null) PanelSecondaryAction(secondary, onSecondary, Modifier.weight(1f))
        Box(
            modifier =
                Modifier.weight(1f)
                    .tappableSurface(PILL_CORNER_RADIUS, SELECTED_ROW_GRADIENT, onPrimary, fillWidth = false)
                    .padding(vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            PanelText(text = primary, style = CategoryStyle.strong(), color = TEXT_PRIMARY)
        }
    }
}

/** Which of [count] steps is showing: one dot each, the current one long and gold. */
@Composable
internal fun StepDots(count: Int, current: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        for (i in 0 until count) {
            Box(
                modifier =
                    Modifier.size(width = if (i == current) 32.dp else 10.dp, height = 10.dp)
                        .clip(CircleShape)
                        .background(if (i == current) Gold else SURFACE_INDICATOR)
            )
        }
    }
}

private val ILLUSTRATION_SIZE = 160.dp

/** One of the design's icons, large, on a soft gold disc: the picture at the head of a step. */
@Composable
internal fun PanelIllustration(@DrawableRes icon: Int) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier.size(ILLUSTRATION_SIZE).clip(CircleShape).background(SURFACE_ICON_OPEN),
            contentAlignment = Alignment.Center,
        ) {
            DesignIcon(icon, ILLUSTRATION_SIZE / 2)
        }
    }
}

private val ExplanationTitleStyle = barlow(FontWeight.SemiBold, 44f, lineHeight = 1.15f).copy(textAlign = TextAlign.Center)
private val ExplanationBodyStyle = BodyStyle.copy(textAlign = TextAlign.Center)

/** A short explanation, centred: a title and a few lines under it. */
@Composable
internal fun PanelExplanation(title: String, body: String) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PanelText(text = title, style = ExplanationTitleStyle, color = TEXT_PRIMARY, modifier = Modifier.fillMaxWidth())
        PanelText(text = body, style = ExplanationBodyStyle, color = TEXT_BODY, modifier = Modifier.fillMaxWidth())
    }
}

private val ICON_BUTTON_SIZE = 64.dp

/** A round button holding one of the design's icons, for a panel's title line: back, settings. */
@Composable
internal fun PanelIconButton(@DrawableRes icon: Int, contentDescription: String, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier.size(ICON_BUTTON_SIZE)
                .tappableSurface(ICON_BUTTON_SIZE / 2, solid(SURFACE_SUBTLE), onClick, fillWidth = false),
        contentAlignment = Alignment.Center,
    ) {
        DesignIcon(icon, 32.dp, contentDescription)
    }
}

private val SWITCH_WIDTH = 72.dp
private val SWITCH_HEIGHT = 40.dp
private val SWITCH_KNOB_SIZE = 32.dp

/** How long a switch's knob takes to slide across. */
private const val SWITCH_SLIDE_MILLIS = 200

/**
 * A setting that is on or off: a row with [label] and a switch at its end, and the whole row is
 * what the ray presses. On, the switch's track takes the progress bar's gold and the knob sits at
 * the end; off, a plain track with the knob at the start.
 */
@Composable
internal fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val knob by animateFloatAsState(if (checked) 1f else -1f, tween(SWITCH_SLIDE_MILLIS), label = "knob")
    Row(
        modifier =
            Modifier.tappableSurface(
                    CARD_CORNER_RADIUS,
                    solid(SURFACE_OPTION),
                    { onCheckedChange(!checked) },
                    role = Role.Switch,
                )
                .padding(start = 28.dp, end = 20.dp, top = 18.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PanelText(text = label, style = ListItemStyle, color = TEXT_PRIMARY, modifier = Modifier.weight(1f))
        Box(
            modifier =
                Modifier.size(SWITCH_WIDTH, SWITCH_HEIGHT)
                    .clip(CircleShape)
                    .background(if (checked) PROGRESS_GRADIENT else solid(SURFACE_INDICATOR))
                    .padding((SWITCH_HEIGHT - SWITCH_KNOB_SIZE) / 2),
            contentAlignment = BiasAlignment(knob, 0f),
        ) {
            Box(modifier = Modifier.size(SWITCH_KNOB_SIZE).clip(CircleShape).background(TEXT_PRIMARY))
        }
    }
}

/** A row of mutually exclusive [ChoiceOption]s that share its width. */
@Composable
internal fun ChoiceRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/**
 * One option in a [ChoiceRow]: a pill in the selected row's gold when chosen. [language] is the
 * language [text] is written in, so a language's own name is always set in its own typeface.
 */
@Composable
internal fun RowScope.ChoiceOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    language: Language = AppSettings.language,
) {
    Box(
        modifier =
            Modifier.weight(1f)
                .tappableSurface(
                    PILL_CORNER_RADIUS,
                    if (selected) SELECTED_ROW_GRADIENT else solid(SURFACE_OPTION),
                    onClick,
                    fillWidth = false,
                )
                .padding(vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        PanelText(
            text = text,
            style = if (selected) ListItemStyle.strong() else ListItemStyle,
            color = if (selected) TEXT_PRIMARY else TEXT_SECONDARY,
            language = language,
        )
    }
}

/** A stack of [CategoryRow]s and their open [SubItemList]. */
@Composable
internal fun CategoryList(content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** One accordion row: an icon tile, a label, and a chevron that points up while it is open. */
@Composable
internal fun CategoryRow(@DrawableRes icon: Int, label: String, open: Boolean, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.tappableSurface(CARD_CORNER_RADIUS, if (open) OPEN_ROW_GRADIENT else null, onClick)
                .padding(start = 16.dp, end = 24.dp, top = 14.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier.size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (open) SURFACE_ICON_OPEN else SURFACE_SUBTLE),
            contentAlignment = Alignment.Center,
        ) {
            DesignIcon(icon, 28.dp)
        }
        PanelText(
            text = label,
            style = if (open) CategoryStyle.strong() else CategoryStyle,
            color = TEXT_PRIMARY,
            modifier = Modifier.weight(1f),
        )
        DesignIcon(if (open) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down, 28.dp)
    }
}

/** The sunken tray an open [CategoryRow]'s items sit in. */
@Composable
internal fun SubItemList(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(CARD_CORNER_RADIUS))
                .background(SURFACE_SUNKEN)
                .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

/** One item in a [SubItemList], with a check once it has been [done]. */
@Composable
internal fun SubItem(label: String, selected: Boolean, done: Boolean, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.tappableSurface(18.dp, if (selected) SELECTED_ROW_GRADIENT else null, onClick)
                .padding(start = 72.dp, end = 24.dp, top = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PanelText(
            text = label,
            style = if (selected) ListItemStyle.strong() else ListItemStyle,
            color = if (selected) TEXT_PRIMARY else TEXT_SECONDARY,
            modifier = Modifier.weight(1f),
        )
        if (done) {
            DesignIcon(
                if (selected) R.drawable.ic_check_explored_selected else R.drawable.ic_check_explored,
                24.dp,
            )
        }
    }
}

/** How a quiz answer shows: not chosen, chosen and right, chosen and wrong. */
internal enum class AnswerState {
    NEUTRAL,
    CORRECT,
    INCORRECT,
}

/** How much a disabled answer fades: enough to read as out of play, still legible. */
private const val DISABLED_ALPHA = 0.4f

/**
 * One quiz answer: a pill with a round indicator that turns green with a check, or red with a cross.
 * Once the quiz is settled the answers are disabled: none reacts to the ray, and those not chosen
 * fade back.
 */
@Composable
internal fun AnswerOption(text: String, state: AnswerState, enabled: Boolean, onClick: () -> Unit) {
    val (fill, indicator, mark) =
        when (state) {
            AnswerState.NEUTRAL -> Triple(SURFACE_OPTION, SURFACE_INDICATOR, null)
            AnswerState.CORRECT -> Triple(CORRECT_SURFACE, CORRECT_INDICATOR, R.drawable.ic_quiz_check)
            AnswerState.INCORRECT -> Triple(INCORRECT_SURFACE, INCORRECT_INDICATOR, R.drawable.ic_quiz_x)
        }
    val faded = !enabled && state == AnswerState.NEUTRAL
    Row(
        modifier =
            Modifier.alpha(if (faded) DISABLED_ALPHA else 1f)
                .tappableSurface(PILL_CORNER_RADIUS, solid(fill), onClick, enabled)
                .padding(start = 24.dp, end = 28.dp, top = 20.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(indicator),
            contentAlignment = Alignment.Center,
        ) {
            if (mark != null) DesignIcon(mark, 18.dp)
        }
        PanelText(
            text = text,
            style = if (state == AnswerState.NEUTRAL) ListItemStyle else ListItemStyle.strong(),
            color = TEXT_PRIMARY,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * The block under the quiz answers: a green check or a red cross and a short verdict, with an
 * optional explanation under the verdict. With an explanation the mark aligns to the top line.
 */
@Composable
internal fun AnswerFeedback(correct: Boolean, text: String, detail: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = if (detail == null) Alignment.CenterVertically else Alignment.Top,
    ) {
        DesignIcon(if (correct) R.drawable.ic_feedback_check else R.drawable.ic_feedback_x, 24.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PanelText(
                text = text,
                style = CaptionStrongStyle,
                color = if (correct) TEXT_CORRECT else TEXT_INCORRECT,
            )
            if (detail != null) PanelText(text = detail, style = FactStyle, color = TEXT_DETAIL)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Images
// ---------------------------------------------------------------------------------------------

/**
 * One of the design's icons or images. Drawn with `tint = Color.Unspecified` because they carry
 * their own colors; tinting would flatten them to silhouettes.
 */
@Composable
private fun DesignIcon(@DrawableRes icon: Int, size: Dp, contentDescription: String? = null) {
    Icon(
        painter = painterResource(icon),
        contentDescription = contentDescription,
        modifier = Modifier.size(size),
        tint = Color.Unspecified,
    )
}

// ---------------------------------------------------------------------------------------------
// Celebration
// ---------------------------------------------------------------------------------------------

/**
 * The celebration card's proportions: the design's panel is 930 × 1,090, so at [PANEL_WIDTH] it is
 * about 750 dp tall, and the card fills it inside the panel's padding.
 */
private const val CELEBRATION_ASPECT = 544f / 654f

private val SPARKLE_GOLD = Color(0xFFFFD58C)
private val SPARKLE_LAVENDER = Color(0xFFE4DCFF)
private val SPARKLE_WHITE = Color(0xFFFFFFFF)
private val BURST_GOLD = Color(0xFFE9C27A)

/** One full twinkle of the sparkles, in milliseconds. */
private const val TWINKLE_MILLIS = 2_400

/**
 * A sparkle in the celebration: where its centre sits as fractions of the card, its radius as a
 * fraction of the card's width, its colour, and where in the twinkle it starts.
 */
private class Sparkle(val x: Float, val y: Float, val radius: Float, val color: Color, val phase: Float)

/** The design's four-point stars, read off its frame. */
private val SPARKLES =
    listOf(
        Sparkle(0.19f, 0.32f, 0.10f, SPARKLE_GOLD, 0f),
        Sparkle(0.79f, 0.33f, 0.045f, SPARKLE_LAVENDER, 0.35f),
        Sparkle(0.10f, 0.47f, 0.02f, SPARKLE_WHITE, 0.6f),
        Sparkle(0.90f, 0.47f, 0.02f, SPARKLE_WHITE, 0.15f),
    )

/** The design's sixteen-ray burst, lower right. */
private val BURST = Sparkle(0.76f, 0.72f, 0.18f, BURST_GOLD, 0.5f)

/**
 * The end-of-exploration card: [text] centred among the design's glowing sparkles. The sparkles are
 * drawn rather than imported, so they stay sharp at any size, and they twinkle gently — a small
 * swell in size and brightness, each at its own moment.
 */
@Composable
internal fun CelebrationCard(text: String) {
    val twinkle by
        rememberInfiniteTransition(label = "twinkle")
            .animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(TWINKLE_MILLIS, easing = LinearEasing)),
                label = "twinkle",
            )
    Box(
        modifier =
            Modifier.fillMaxWidth().aspectRatio(CELEBRATION_ASPECT).drawBehind {
                fun swell(phase: Float) = 1f + 0.08f * sin(2f * PI.toFloat() * (twinkle + phase))
                for (s in SPARKLES) {
                    drawStar(Offset(s.x * size.width, s.y * size.height), s.radius * size.width * swell(s.phase), s.color)
                }
                drawBurst(
                    Offset(BURST.x * size.width, BURST.y * size.height),
                    BURST.radius * size.width * swell(BURST.phase),
                    BURST.color,
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        PanelText(text = text, style = CelebrationStyle, color = TEXT_PRIMARY)
    }
}

private val CelebrationStyle = barlow(FontWeight.Medium, 66f, lineHeight = 1.15f).copy(textAlign = TextAlign.Center)

/** A four-point star with curved, pinched sides, a white-hot core and a soft glow of [color]. */
private fun DrawScope.drawStar(center: Offset, radius: Float, color: Color) {
    drawCircle(
        brush = Brush.radialGradient(listOf(color.copy(alpha = 0.45f), Color.Transparent), center, radius * 0.9f),
        radius = radius * 0.9f,
        center = center,
    )
    val pinch = radius * 0.12f
    val star =
        Path().apply {
            moveTo(center.x, center.y - radius)
            quadraticTo(center.x + pinch, center.y - pinch, center.x + radius, center.y)
            quadraticTo(center.x + pinch, center.y + pinch, center.x, center.y + radius)
            quadraticTo(center.x - pinch, center.y + pinch, center.x - radius, center.y)
            quadraticTo(center.x - pinch, center.y - pinch, center.x, center.y - radius)
            close()
        }
    drawPath(star, Brush.radialGradient(listOf(SPARKLE_WHITE, color), center, radius * 0.6f))
}

/** A sixteen-ray burst: tapering rays of alternating length, fading from a white core to [color]. */
private fun DrawScope.drawBurst(center: Offset, radius: Float, color: Color) {
    drawCircle(
        brush = Brush.radialGradient(listOf(SPARKLE_WHITE.copy(alpha = 0.55f), Color.Transparent), center, radius * 0.5f),
        radius = radius * 0.5f,
        center = center,
    )
    val rays = 16
    val halfBase = radius * 0.07f
    val burst = Path()
    for (i in 0 until rays) {
        val angle = 2f * PI.toFloat() * i / rays
        val length = if (i % 2 == 0) radius else radius * 0.82f
        val dx = cos(angle)
        val dy = sin(angle)
        burst.moveTo(center.x - dy * halfBase, center.y + dx * halfBase)
        burst.lineTo(center.x + dx * length, center.y + dy * length)
        burst.lineTo(center.x + dy * halfBase, center.y - dx * halfBase)
        burst.close()
    }
    drawPath(
        burst,
        Brush.radialGradient(
            0f to SPARKLE_WHITE,
            0.3f to SPARKLE_WHITE.copy(alpha = 0.95f),
            0.65f to color,
            1f to color.copy(alpha = 0f),
            center = center,
            radius = radius,
        ),
    )
}

/** The gap between a panel and the action standing apart below it. */
private val DETACHED_ACTION_GAP = 16.dp

/** How long the action waits for the second tap before it settles back. */
private const val DETACHED_ACTION_CONFIRM_MILLIS = 4_000L

/**
 * A side panel with an action of its own standing apart just below it, as wide as the panel: a
 * pill of the panels' glass holding an icon and a word — quitting. The action stays in view when
 * [panel] hides, and follows the panel's bottom edge, sliding, as the panel grows, shrinks or goes.
 *
 * The action asks before it acts: the first tap turns the pill gold and its word into
 * [confirmText]; a second tap within [DETACHED_ACTION_CONFIRM_MILLIS] runs [onConfirm]. Otherwise it
 * settles back on its own.
 */
@Composable
internal fun PanelWithDetachedAction(
    @DrawableRes icon: Int,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    panel: @Composable () -> Unit,
) {
    var asking by remember { mutableStateOf(false) }
    LaunchedEffect(asking) {
        if (asking) {
            delay(DETACHED_ACTION_CONFIRM_MILLIS)
            asking = false
        }
    }
    Column {
        // The panel sets its own density (see [GlassPanel]); only the action is laid out here.
        Box(modifier = Modifier.animateContentSize(tween(PANEL_FADE_MILLIS))) { panel() }
        CompositionLocalProvider(LocalDensity provides panelDensity()) {
            Spacer(modifier = Modifier.height(DETACHED_ACTION_GAP))
            Row(
                modifier =
                    Modifier.width(PANEL_WIDTH)
                        .tappableSurface(
                            PILL_CORNER_RADIUS,
                            if (asking) SELECTED_ROW_GRADIENT else PANEL_GRADIENT,
                            { if (asking) onConfirm() else asking = true },
                            fillWidth = false,
                        )
                        .padding(vertical = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            ) {
                DesignIcon(icon, 32.dp)
                FadingSwap(target = asking) { isAsking ->
                    PanelText(
                        text = if (isAsking) confirmText else text,
                        style = if (isAsking) CategoryStyle.strong() else CategoryStyle,
                        color = if (isAsking) TEXT_PRIMARY else TEXT_SECONDARY,
                    )
                }
            }
        }
    }
}

/** The size, in pixels, to reserve for a panel's attachment: see [PANEL_MAX_HEIGHT]. */
@Composable
internal fun panelAttachmentSize(): IntSize =
    with(panelDensity()) { IntSize(PANEL_WIDTH.roundToPx(), PANEL_MAX_HEIGHT.roundToPx()) }
