package com.pico.theelectricfactory.vibelab.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.theelectricfactory.vibelab.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The whole app: the motorcycle on a table-height spot, with the parts panel and the info panel
 * standing beside it on either side, turned in toward the user, the title above, a virtual backdrop
 * around everything that can be switched off to show the room, and music underneath. The user can
 * turn and scale the bike with gestures on it (see [BikeView]).
 *
 * This is the default Stage, so the app opens straight into full space. A Stage has no boundary,
 * and its origin is re-anchored every time it opens: the centre sits at the user's feet, +Y is up,
 * and **−Z is the direction the user was facing**. Every position below is in meters in the room.
 *
 * The panel pattern: `attachments` declares each panel with an `id`, `initial` looks the same `id`
 * back up as an entity, places it, and adds it to the scene. The `id` is the only link between the
 * two lambdas.
 *
 * What the user is looking at lives in [BreakdownState]; the panels read and write it, and
 * [PartMotionSystem] — registered here, for as long as the Stage lives — moves the parts to match.
 */
@Composable
fun MotorcycleStage() {
    var motorcycle by remember { mutableStateOf<Entity?>(null) }
    var completePanel by remember { mutableStateOf<Entity?>(null) }
    var onboardingPanel by remember { mutableStateOf<Entity?>(null) }

    val complete = BreakdownState.isComplete
    val onboarding = BreakdownState.isOnboarding
    EnabledWhileShown(completePanel, complete)
    EnabledWhileShown(onboardingPanel, onboarding)

    DisposableEffect(Unit) {
        System.register(BackdropSystem::class.java)
        System.register(BikeViewSystem::class.java)
        System.register(PartMotionSystem::class.java)
        System.register(TitleIdleSystem::class.java)
        onDispose {
            System.unregister(BackdropSystem::class.java)
            System.unregister(BikeViewSystem::class.java)
            System.unregister(PartMotionSystem::class.java)
            System.unregister(TitleIdleSystem::class.java)
        }
    }

    val context = LocalContext.current
    LaunchedEffect(Unit) { PartContentStore.load(context) }

    BackgroundMusic()
    SoundEffects()

    // The intro: the bike appears assembled and holds still long enough to take in, then explodes.
    // Restarting bumps the run, which plays it again. While the instructions show, it waits for them.
    LaunchedEffect(motorcycle, BreakdownState.run, onboarding) {
        if (motorcycle != null && !onboarding) {
            delay(INTRO_HOLD_MILLIS)
            BreakdownState.explode()
        }
    }

    val panelSize = panelAttachmentSize()

    SpatialView(
        // Nothing on the bike answers until the instructions are done.
        modifier =
            if (onboarding) Modifier
            else Modifier.focusPartOnTap().dragFocusedPart().scaleFocusedPart().rotateAndScaleBike(),
        initial = { content, attachments ->
            val backdrop = createBackdrop().also { content.addEntity(it) }

            loadMotorcycle().apply {
                attachBikeView(this, BIKE_POSITION, BIKE_SCALE)
                attachPartMotion(
                    this,
                    FOCUS_Z,
                    FOCUS_CLEARANCE,
                    SNAP_RADIUS / BIKE_SCALE,
                    MAX_SWEEP / BIKE_SCALE,
                )
                content.addEntity(this)
                motorcycle = this
            }

            // The pin's own root carries the rotation that stands it upright, so it is placed
            // through a parent rather than by overwriting that rotation.
            val title = Entity().apply {
                setName("Title")
                if (components[TransformComponent::class.java] == null) components.set(TransformComponent())
                components[TransformComponent::class.java]?.apply {
                    setPosition(TITLE_POSITION)
                    setEulerAngles(EulerAngles(TITLE_TILT_DEGREES, 0f, 0f))
                    setScaleVector(Vector3(TITLE_SCALE))
                }
                val glint =
                    createShineStreak(
                        TITLE_GLINT_FROM,
                        TITLE_GLINT_HEIGHT,
                        TITLE_GLINT_LIGHTS,
                        TITLE_GLINT_INTENSITY,
                        TITLE_GLINT_RADIUS,
                    )
                content.addEntity(glint)
                components.set(
                    TitleIdleComponent(TITLE_TILT_DEGREES, glint, TITLE_GLINT_FROM, TITLE_GLINT_TO)
                )
                addChild(loadTitle())
                content.addEntity(this)
            }
            // With the backdrop up, the metals reflect it rather than the room behind it.
            listOfNotNull(motorcycle, title)
                .let { attachBackdropReflections(backdrop, it) }
                ?.let { content.addEntity(it) }
            content.addEntity(createShineLight(TITLE_SHINE_POSITION, TITLE_SHINE_INTENSITY, TITLE_SHINE_RADIUS))
            content.addEntity(createShineLight(BIKE_SHINE_POSITION, BIKE_SHINE_INTENSITY, BIKE_SHINE_RADIUS))

            attachments.entity(id = PARTS_PANEL_ID)?.apply {
                components[TransformComponent::class.java]?.apply {
                    setPosition(Vector3(-PANEL_X, PANEL_TOP_Y, PANEL_Z))
                    setEulerAngles(EulerAngles(PANEL_TILT_DEGREES, PANEL_TURN_DEGREES, 0f))
                    setScaleVector(Vector3(PANEL_SCALE))
                }
                content.addEntity(this)
            }

            attachments.entity(id = INFO_PANEL_ID)?.apply {
                components[TransformComponent::class.java]?.apply {
                    setPosition(Vector3(PANEL_X, PANEL_TOP_Y, PANEL_Z))
                    setEulerAngles(EulerAngles(PANEL_TILT_DEGREES, -PANEL_TURN_DEGREES, 0f))
                    setScaleVector(Vector3(PANEL_SCALE))
                }
                content.addEntity(this)
            }

            attachments.entity(id = COMPLETE_PANEL_ID)?.apply {
                components[TransformComponent::class.java]?.apply {
                    setPosition(CENTRE_PANEL_TOP)
                    setEulerAngles(EulerAngles(PANEL_TILT_DEGREES, 0f, 0f))
                    setScaleVector(Vector3(CENTRE_PANEL_SCALE))
                }
                enabled = false
                content.addEntity(this)
                completePanel = this
            }

            attachments.entity(id = ONBOARDING_PANEL_ID)?.apply {
                components[TransformComponent::class.java]?.apply {
                    setPosition(CENTRE_PANEL_TOP)
                    setEulerAngles(EulerAngles(PANEL_TILT_DEGREES, 0f, 0f))
                    setScaleVector(Vector3(CENTRE_PANEL_SCALE))
                }
                enabled = BreakdownState.isOnboarding
                content.addEntity(this)
                onboardingPanel = this
            }
        },
        attachments = {
            // While exploring, the two side panels; while the instructions show, or once the
            // exploration is complete, they fade out and the instructions or the ending fade in on
            // their own, front and centre.
            val sidePanels = !BreakdownState.isComplete && !BreakdownState.isOnboarding
            AttachmentPanel(id = PARTS_PANEL_ID, size = panelSize, alignment = PANEL_ANCHOR) {
                var settingsOpen by remember { mutableStateOf(false) }
                // Quitting stands just below the parts panel, and stays in view while the panel is
                // hidden. The first tap asks for a second; that one closes the Stage, the app's only
                // container, which ends the app.
                val navigator = LocalSpatialNavigator.current
                val scope = rememberCoroutineScope()
                PanelWithDetachedAction(
                    icon = R.drawable.ic_quit,
                    text = localizedString(R.string.quit),
                    confirmText = localizedString(R.string.quit_confirm),
                    onConfirm = { scope.launch { navigator.closeStage() } },
                ) {
                    FadingPanel(visible = sidePanels) {
                        // The gear swaps the parts for the settings, and back, with a cross-fade.
                        FadingSwap(target = settingsOpen) { showSettings ->
                            if (showSettings) {
                                SettingsPanel(
                                    language = AppSettings.language,
                                    musicOn = AppSettings.musicOn,
                                    soundsOn = AppSettings.soundsOn,
                                    backgroundOn = AppSettings.backgroundOn,
                                    onSelectLanguage = AppSettings::selectLanguage,
                                    onMusicChange = AppSettings::setMusic,
                                    onSoundsChange = AppSettings::setSounds,
                                    onBackgroundChange = AppSettings::setBackground,
                                    onShowInstructions = {
                                        settingsOpen = false
                                        BreakdownState.startOnboarding()
                                    },
                                    onBack = { settingsOpen = false },
                                )
                            } else {
                                PartsPanel(
                                    openSystem = BreakdownState.openSystem,
                                    focusedPart = BreakdownState.focusedPart,
                                    exploredCount = BreakdownState.exploredCount,
                                    isExplored = BreakdownState::isExplored,
                                    exploded = BreakdownState.isExploded,
                                    onShowExploded = { if (it) BreakdownState.explode() else BreakdownState.assemble() },
                                    onToggleSystem = BreakdownState::toggleSystem,
                                    onSelectPart = BreakdownState::pick,
                                    onOpenSettings = { settingsOpen = true },
                                )
                            }
                        }
                    }
                }
            }
            AttachmentPanel(id = INFO_PANEL_ID, size = panelSize, alignment = PANEL_ANCHOR) {
                FadingPanel(visible = sidePanels) {
                    // Picking another part fades the old part's info out and the new one in.
                    FadingSwap(target = BreakdownState.focusedPart) { part ->
                        InfoPanel(
                            part = part,
                            quizAnswer = part?.let { BreakdownState.quizAnswers[it.nodeName] },
                            onAnswer = { option -> part?.let { BreakdownState.answerQuiz(it, option) } },
                        )
                    }
                }
            }
            AttachmentPanel(id = COMPLETE_PANEL_ID, size = panelSize, alignment = PANEL_ANCHOR) {
                val complete = BreakdownState.isComplete
                LaunchedEffect(complete) { if (complete) SoundPlayer.play(Sfx.CORRECT) }
                FadingPanel(visible = complete) { CompletePanel(onRestart = BreakdownState::restart) }
            }
            AttachmentPanel(id = ONBOARDING_PANEL_ID, size = panelSize, alignment = PANEL_ANCHOR) {
                val step = BreakdownState.onboardingStep
                // Keeps the last step on screen while the panel fades out.
                var shownStep by remember { mutableStateOf(step ?: 0) }
                if (step != null) shownStep = step
                FadingPanel(visible = step != null) {
                    FadingSwap(target = shownStep) { s ->
                        OnboardingPanel(
                            step = s,
                            onNext = { BreakdownState.nextOnboardingStep(ONBOARDING_STEP_COUNT) },
                            onSkip = BreakdownState::finishOnboarding,
                        )
                    }
                }
            }
        },
    )
}

/**
 * A panel in front of the bike — the instructions, the ending — stands between the user and the
 * parts up close, so while it is not [shown] its attachment is switched off, lest its empty area
 * catch the controller ray. It stays on through its fade out.
 */
@Composable
private fun EnabledWhileShown(panel: Entity?, shown: Boolean) {
    LaunchedEffect(panel, shown) {
        if (panel == null) return@LaunchedEffect
        if (shown) {
            panel.enabled = true
        } else {
            delay(PANEL_FADE_MILLIS.toLong())
            panel.enabled = false
        }
    }
}

/** How long the assembled bike holds before the intro explodes it. */
private const val INTRO_HOLD_MILLIS = 3_000L

/**
 * The bike is a tabletop model: 30% of life-size, so about 0.9 m long assembled and 1.2 m exploded.
 * The model's origin is at its floor, so [BIKE_POSITION] puts that floor at table height, 1 m in
 * front of the user.
 */
private const val BIKE_SCALE = 0.3f
private val BIKE_POSITION = Vector3(0f, 0.8f, -1f)

/**
 * Where a part floats up close, in model space (life-size meters; they shrink with the bike). The
 * part rises above the exploded bike — see [attachPartMotion] for why above — leaving [FOCUS_CLEARANCE]
 * between its lowest point and the bike's highest, and sits [FOCUS_Z] toward the user from the
 * bike's centre line.
 *
 * At [BIKE_SCALE] that lands every part at about eye height, some 0.85 m in front of the user. The
 * largest part, the frame, sweeps about 0.34 m around its centre as it spins, so its nearest edge
 * stays about 0.5 m away.
 */
private const val FOCUS_Z = 0.5f
private const val FOCUS_CLEARANCE = 0.1f

/**
 * The widest circle, in meters in the room, a part scaled up with both controllers may sweep as it
 * spins. The frame already sweeps 0.34 m at the bike's scale; this lets it grow about half again,
 * and keeps its nearest edge about 0.35 m from the user. Smaller parts may grow up to 3×.
 */
private const val MAX_SWEEP = 0.5f

/**
 * How close to its slot, in meters in the room, a released part has to be to snap back into the
 * bike. Generous on purpose: nobody lets go of a held object with precision. The ceiling is the
 * closest any part floats to its own slot when brought up close — the fuel tank, at 0.26 m — so that
 * grabbing a part and letting go in place does not send it back by accident. The tank's margin is
 * thin (1 cm); raise [FOCUS_CLEARANCE] before raising this.
 */
private const val SNAP_RADIUS = 0.25f

/**
 * The panels stand beside the bike, one on each side, level with it and clear of it, so no part of
 * the bike comes between them and the user, standing or seated. A panel is about 33 cm wide in the
 * room; at [PANEL_X] and [PANEL_TURN_DEGREES] its inner edge is about 72 cm from the centre line,
 * beyond the exploded bike's ±60 cm.
 *
 * Each is anchored by its top edge ([PANEL_ANCHOR]) at [PANEL_TOP_Y], so it grows downward as systems
 * open and parts are picked instead of shifting up and down. The top sits a little above a seated
 * user's eyes and the tallest panel ends near table height, so the panels read from a chair and
 * standing alike.
 */
private const val PANEL_X = 0.85f
private const val PANEL_TOP_Y = 1.55f
private const val PANEL_Z = -1.0f
private val PANEL_ANCHOR = AttachmentPanelComponent.Alignment.TOP_CENTER

/** How far each panel turns in toward the centre: enough to face the user from beside the bike. */
private const val PANEL_TURN_DEGREES = 40f

/** The panels sit just below eye height, so they tip back slightly to face the user. */
private const val PANEL_TILT_DEGREES = -5f

/**
 * The panels are about 1.3 m away. At this scale they look the same size they did life-size at
 * 3 m, so the text reads the same; 640 dp at half density come out about 33 cm wide. The compensation undoes the panels' reduced layout density (see
 * `PanelStyle.kt`), which would otherwise shrink them.
 */
private const val PANEL_SCALE = 0.65f * PANEL_SPACE_SCALE_COMPENSATION

/**
 * The title, the enamel pin, sits above everything, centred over the gap between the panels. Its
 * file makes it 6.1 cm wide; [TITLE_SCALE] makes it about 58 cm, so about 14 cm tall — large
 * enough that its thin outlines span several pixels and do not shimmer — and [TITLE_POSITION] puts
 * its lower edge about 16 cm above the panels' tops, low enough to sit in view with the bike.
 */
private const val TITLE_SCALE = 9.5f
private val TITLE_POSITION = Vector3(0f, 1.78f, -1.3f)

/** The title's highlight light, 12 cm in front of it (see `ShineLight.kt`). */
private val TITLE_SHINE_POSITION = Vector3(TITLE_POSITION.x, TITLE_POSITION.y, TITLE_POSITION.z + 0.12f)
private const val TITLE_SHINE_INTENSITY = 300f

/** Short, so it lights the title and nothing else. */
private const val TITLE_SHINE_RADIUS = 0.3f

/**
 * The title's moving reflection: a second light, closer and tighter than the still one so its
 * highlight is smaller and sharper, that [TitleIdleSystem] slides across the title's front between
 * these two ends (its 6.1 cm in the file, times [TITLE_SCALE], wide) as the title sways.
 */
private const val TITLE_GLINT_HALF_WIDTH = 0.061f * TITLE_SCALE / 2f
private val TITLE_GLINT_FROM =
    Vector3(TITLE_POSITION.x - TITLE_GLINT_HALF_WIDTH, TITLE_POSITION.y, TITLE_POSITION.z + 0.08f)
private val TITLE_GLINT_TO =
    Vector3(TITLE_POSITION.x + TITLE_GLINT_HALF_WIDTH, TITLE_POSITION.y, TITLE_POSITION.z + 0.08f)
/**
 * The moving reflection is a vertical streak, not a dot: [TITLE_GLINT_LIGHTS] lights stacked over
 * [TITLE_GLINT_HEIGHT], about the title's full 14 cm height.
 */
private const val TITLE_GLINT_HEIGHT = 0.12f
private const val TITLE_GLINT_LIGHTS = 3
private const val TITLE_GLINT_INTENSITY = 450f
private const val TITLE_GLINT_RADIUS = 0.2f

/**
 * The bike's highlight light: in front of it, above and a little to the right, so the brass frame,
 * the chrome and the gloss black catch a highlight on the side facing the user. Its reach covers the
 * whole exploded bike and the parts up close, and stops short of the title.
 */
private val BIKE_SHINE_POSITION = Vector3(0.25f, 1.5f, -0.6f)
private const val BIKE_SHINE_INTENSITY = 800f
private const val BIKE_SHINE_RADIUS = 1f

/** The title sits above eye height, so it tips forward to face the user. */
private const val TITLE_TILT_DEGREES = 10f

private const val PARTS_PANEL_ID = "parts_panel"
private const val INFO_PANEL_ID = "info_panel"
private const val COMPLETE_PANEL_ID = "complete_panel"
private const val ONBOARDING_PANEL_ID = "onboarding_panel"

/**
 * The instructions and the ending stand where the bike is, just in front of it, centred and anchored
 * by their top edge like the side panels, low enough to leave the title clear above them. They are about half as far away as the side panels, so
 * they are drawn at a little over half their scale to look about the same size.
 */
private val CENTRE_PANEL_TOP = Vector3(0f, 1.4f, -0.75f)
private const val CENTRE_PANEL_SCALE = PANEL_SCALE * 0.6f
