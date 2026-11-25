package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

private const val TAG = "PartMotionSystem"

/** How fast a part closes the gap to its target, per second. Higher is snappier. */
private const val APPROACH_RATE = 4f

/**
 * How fast a part's size follows the user's hands, per second: quick, so the scale feels attached
 * to them, but eased, so it does not shake with them.
 */
private const val SCALE_RATE = 15f

/** The smallest a part may be scaled to, relative to the bike's scale. */
private const val MIN_PART_SCALE = 0.5f

/** The largest a part may be scaled to, before [attachPartMotion]'s per-part limit. */
private const val MAX_PART_SCALE = 3f

/** Turntable speed of a part held up close, in degrees per second. */
private const val SPIN_DEGREES_PER_SECOND = 30f

/**
 * Within this distance of its spot up close (model space, so 6 cm in the room), a part's spin
 * builds up to full speed; farther out it does not spin.
 */
private const val SPIN_GATE = 0.2f

/**
 * How close (model space, so 7.5 cm in the room) a part must get on the first leg of a trip before
 * the second leg starts; see [travel].
 */
private const val TRAVEL_GATE = 0.25f

/**
 * Marks an entity as a part of the bike and holds what [PartMotionSystem] needs to move it.
 *
 * All positions are in the part's parent space, which is model space: the system nodes above every
 * part carry an identity transform. Defaults exist only so the component has the no-argument
 * constructor the ECS expects.
 */
internal class MotorcyclePartComponent(
    var nodeName: String = "",
    var restPosition: Vector3 = Vector3(0f),
    var focusPosition: Vector3 = Vector3(0f),
    /** How close to [home] a released part has to be to snap back into the bike. */
    var snapRadius: Float = 0f,
    /** The largest [scale] the user may give the part; see [attachPartMotion]. */
    var maxScale: Float = 1f,
    /** How far the part's lowest point sits below its origin, at scale 1. */
    var depthBelowOrigin: Float = 0f,
) : Component() {
    /**
     * The size the user gave the part with both controllers, relative to its size in the bike before
     * any zoom. Up close only: it goes back to 1 when the part leaves focus.
     */
    var scale = 1f

    /** Current turntable angle in degrees; eased back to 0 when the part leaves focus. */
    var yaw = 0f

    /** True while the user holds the part: the controller moves it, and it stops spinning. */
    var held = false

    /** Where the user let go of the part away from its slot; it floats there until sent back. */
    var dropPosition: Vector3? = null

    /** True while the held part is inside [snapRadius] of [home]: letting go now sends it back. */
    var nearHome = false

    /** The silhouette marking the part's slot while the part is out; see [Ghost]. */
    var ghost: Ghost? = null

    /** The white glow around the part while it is focused; see [Halo]. */
    var halo: Halo? = null

    /**
     * Where the part belongs right now: its layer once the bike is exploded or its system open — but
     * back in the assembled bike once the exploration is complete.
     */
    fun home(part: MotorcyclePart): Vector3 =
        when {
            BreakdownState.isComplete -> restPosition
            BreakdownState.isExploded || part.system == BreakdownState.openSystem -> part.layerPosition
            else -> restPosition
        }

    /**
     * The part's scale within the bike while it is up close: the size the user gave it, divided by the
     * bike's zoom, so a part up close stays the same size in the room however large the bike is made.
     */
    fun focusedScale(): Float = scale / BikeView.shownZoom

    /**
     * Where the part floats up close at its [focusedScale], in model space as if the bike were not
     * turned: a scaled-up part grows downward from its centre too, so the spot rises by just as much,
     * keeping the same clearance above the bike.
     */
    fun scaledFocusPosition(): Vector3 =
        Vector3(focusPosition.x, focusPosition.y + (focusedScale() - 1f) * depthBelowOrigin, focusPosition.z)

    override fun clone(): Component =
        MotorcyclePartComponent(nodeName, restPosition, focusPosition, snapRadius, maxScale, depthBelowOrigin)
            .also {
                it.yaw = yaw
                it.scale = scale
            }
}

/**
 * Moves every part toward where [BreakdownState] says it belongs:
 * - up close and spinning, when it is the focused part — where the user dropped it, if they did;
 * - lifted into its layer, when the intro has exploded the bike or its system is open;
 * - in the bike otherwise.
 *
 * A part the user is holding is left alone: the drag gesture moves it (see [dragFocusedPart]). While
 * a part is out, its ghost marks its slot.
 *
 * Each frame closes a fixed fraction of the remaining gap, so every move — the intro explosion, a
 * system opening, a part flying out or back — is the same ease-out with no timeline to manage. Each
 * trip goes up before across and across before down (see [travel]), and a part only starts spinning
 * once it reaches its spot up close.
 */
internal class PartMotionSystem : System() {
    override fun update(context: SceneUpdateContext) {
        val dt = context.deltaTime
        val step = 1f - exp(-APPROACH_RATE * dt)
        val scaleStep = 1f - exp(-SCALE_RATE * dt)
        val focused = BreakdownState.focusedPart
        // While the instructions show, the bike is to look at, not to touch: no ray hits, no highlight.
        // Assembled, it is turned and scaled as a whole, so its parts take the ray but do not light up
        // one by one.
        val interactive = !BreakdownState.isOnboarding
        val highlighted = interactive && BreakdownState.isExploded

        val parts =
            context.scene.queryEntity(
                EntityQueryCondition.hasComponent(MotorcyclePartComponent::class.java)
            )
        for (entity in parts) {
            val state = entity.components[MotorcyclePartComponent::class.java] ?: continue
            val transform = entity.components[TransformComponent::class.java] ?: continue
            val part = partNamed(state.nodeName) ?: continue
            setInteractive(entity, interactive, highlighted)

            val isFocused = part == focused
            val home = state.home(part)
            state.ghost?.update(isFocused, home, state.held, state.nearHome, dt)
            state.halo?.update(isFocused, dt)
            if (!isFocused) {
                state.dropPosition = null
                state.scale = 1f
            }
            val targetScale = if (isFocused) state.focusedScale() else 1f
            val currentScale = transform.scaleVector.x
            if (currentScale != targetScale) {
                val eased = currentScale + (targetScale - currentScale) * scaleStep
                transform.scaleVector =
                    Vector3(if (abs(targetScale - eased) < 0.001f) targetScale else eased)
            }
            if (state.held) continue

            val target = if (isFocused) state.dropPosition ?: focusTarget(entity, state) else home

            val from = transform.position
            val moved = travel(from, target, step)

            state.yaw =
                if (isFocused) {
                    // The spin only builds up as the part arrives, so it never turns on the way.
                    val arrival = 1f - (distance(moved, target) / SPIN_GATE).coerceAtMost(1f)
                    (state.yaw + SPIN_DEGREES_PER_SECOND * arrival * dt) % 360f
                } else {
                    // Take the short way back to the part's original orientation.
                    val wrapped = if (state.yaw > 180f) state.yaw - 360f else state.yaw
                    wrapped * (1f - step)
                }

            transform.position = moved
            transform.eulerAngles = EulerAngles(0f, state.yaw, 0f)
        }
    }
}

/**
 * The part's spot up close in its parent's space: worked out in the room, where it stays in front of
 * the user, then brought into the bike, however the user has turned it (see [focusSpotInRoom]).
 */
private fun focusTarget(entity: Entity, state: MotorcyclePartComponent): Vector3 {
    val spot = state.scaledFocusPosition()
    val room = focusSpotInRoom(spot) ?: return spot
    return entity.getParent()?.convertPositionFrom(room, null) ?: spot
}

/**
 * One frame of a part's trip from [from] to [to], always travelling at the higher of the two
 * heights so it never cuts through the bike: going up, it rises first and only then moves across;
 * coming down, it moves across first and only then descends. The second leg fades in over the last
 * [TRAVEL_GATE] of the first, so the corner is rounded rather than a stop.
 */
private fun travel(from: Vector3, to: Vector3, step: Float): Vector3 {
    val dy = to.y - from.y
    val dx = to.x - from.x
    val dz = to.z - from.z
    val across = sqrt(dx * dx + dz * dz)
    val verticalStep: Float
    val acrossStep: Float
    if (dy > 0f) {
        verticalStep = step
        acrossStep = step * (1f - dy / TRAVEL_GATE).coerceIn(0f, 1f)
    } else {
        acrossStep = step
        verticalStep = step * (1f - across / TRAVEL_GATE).coerceIn(0f, 1f)
    }
    return Vector3(from.x + dx * acrossStep, from.y + dy * verticalStep, from.z + dz * acrossStep)
}

private fun distance(a: Vector3, b: Vector3): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    val dz = a.z - b.z
    return sqrt(dx * dx + dy * dy + dz * dz)
}

/**
 * Hands the motorcycle's parts to [PartMotionSystem] and makes each one tappable.
 *
 * Each part starts where the model has it, in the assembled bike; [BreakdownState.explode] later
 * sends them all to their layers.
 *
 * Up close, a part keeps the bike's scale and spins on the spot, so where it floats has to keep the
 * whole turn clear of the bike. Each part's origin is the centre of its bounds, so a spinning part
 * sweeps a cylinder around that origin as tall as the part. Floating in front of the bike, the
 * largest parts would have to come uncomfortably close to the user to clear it; floating *above* it,
 * nothing can touch whatever its size. So each part gets its own focus spot: at [focusZ] (model
 * space, toward the user), with its lowest point [clearance] above the highest point the bike
 * reaches in any state — every part, assembled or lifted into its layer.
 *
 * A part is tappable once it has a collider, an [InteractableComponent] to accept ray hits, and a
 * [HoverEffectComponent] for the highlight. The collider is the convex hull of the part's own mesh:
 * it follows the part wherever it moves, and needs no offset even where the node's origin is not the
 * centre of its bounds.
 *
 * [snapRadius] is in model space: how close to its slot a released part must be to snap back.
 *
 * The user may scale a part up close (see [scaleFocusedPart]). Scaled up, it still clears the bike,
 * because its focus spot rises with its size (see [MotorcyclePartComponent.scaledFocusPosition]).
 * What would grow is the circle it sweeps as it spins, toward the user, so each part's largest scale
 * keeps that circle within [maxSweep] (model space): small parts may grow a lot, the frame barely.
 */
internal fun attachPartMotion(
    motorcycle: Entity,
    focusZ: Float,
    clearance: Float,
    snapRadius: Float,
    maxSweep: Float,
) {
    val found =
        MOTORCYCLE_PARTS.mapNotNull { part ->
            val entity = motorcycle.findEntity(part.nodeName)
            val transform = entity?.components?.get(TransformComponent::class.java)
            if (entity == null || transform == null) {
                Log.w(TAG, "Part ${part.nodeName} not found in the model")
                null
            } else {
                // Bounds in the part's own space: the box it spins inside.
                PlacedPart(part, entity, transform.position, entity.getVisualBounds(relativeTo = entity))
            }
        }

    val bikeTop =
        found.maxOfOrNull { maxOf(it.restPosition.y, it.part.layerPosition.y) + it.bounds.max.y } ?: 0f

    for ((part, entity, restPosition, bounds) in found) {
        // Cloned before any component below is added, so the ghost carries the look but none of the
        // behaviour: it cannot be tapped or moved.
        val ghost = createGhost(entity)
        val halo = createHalo(entity)
        entity.components.set(
            MotorcyclePartComponent(
                nodeName = part.nodeName,
                restPosition = restPosition,
                focusPosition = Vector3(0f, bikeTop + clearance - bounds.min.y, focusZ),
                snapRadius = snapRadius,
                maxScale = (maxSweep / bounds.sweepRadius()).coerceIn(1f, MAX_PART_SCALE),
                depthBelowOrigin = -bounds.min.y,
            ).also {
                it.ghost = ghost
                it.halo = halo
            }
        )

        val mesh = entity.components[ModelComponent::class.java]?.mesh
        if (mesh == null) {
            Log.w(TAG, "Part ${part.nodeName} has no mesh; it cannot be tapped")
            continue
        }
        entity.components.set(
            CollisionComponent(
                collisionShape = listOf(ShapeResource.createConvexMesh(mesh)),
                physicsMaterial = PhysicsMaterialResource(),
            )
        )
        entity.components.set(InteractableComponent())
        entity.components.set(HoverEffectComponent())
    }
}

/**
 * Lets a part take ray hits or not, and show the hover highlight or not. Only parts with a collider
 * were ever tappable (see [attachPartMotion]); the others are left alone.
 */
private fun setInteractive(entity: Entity, interactive: Boolean, highlighted: Boolean) {
    if (entity.components[CollisionComponent::class.java] == null) return
    if ((entity.components[InteractableComponent::class.java] != null) != interactive) {
        if (interactive) entity.components.set(InteractableComponent())
        else entity.components.remove(InteractableComponent::class.java)
    }
    if ((entity.components[HoverEffectComponent::class.java] != null) != highlighted) {
        if (highlighted) entity.components.set(HoverEffectComponent())
        else entity.components.remove(HoverEffectComponent::class.java)
    }
}

/** The radius of the circle a part sweeps as it spins about its vertical axis, at scale 1. */
private fun BoundingBox.sweepRadius(): Float {
    val x = max(abs(min.x), abs(max.x))
    val z = max(abs(min.z), abs(max.z))
    return sqrt(x * x + z * z)
}

/** Multiplies the part's [MotorcyclePartComponent.scale] by [factor], within its limits, as seen in the room. */
internal fun MotorcyclePartComponent.scaleBy(factor: Float) {
    scale = (scale * factor).coerceIn(MIN_PART_SCALE, maxScale)
}

private data class PlacedPart(
    val part: MotorcyclePart,
    val entity: Entity,
    val restPosition: Vector3,
    val bounds: BoundingBox,
)

/**
 * Brings a part up close when the user taps it on the exploded bike (see [BreakdownState.focus]).
 * Only the parts' own entities are targets, so a tap that misses them does nothing.
 */
@Composable
internal fun Modifier.focusPartOnTap(): Modifier {
    val context = LocalContext.current
    return pointerInput(Unit) {
        detectSpatialTapGesture(
            context = context,
            targetedToEntity = TargetEntity.any { partNamed(it.getName()) != null },
        ) { tap ->
            tap.targetEntity?.let { partNamed(it.getName()) }?.let(BreakdownState::focus)
        }
    }
}
