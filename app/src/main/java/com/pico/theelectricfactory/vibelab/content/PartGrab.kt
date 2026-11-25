package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialScaleGesture
import com.pico.spatial.ui.platform.HandController
import com.pico.spatial.ui.platform.HandControllerHapticType
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalHandControllerHaptic
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import kotlin.math.exp
import kotlin.math.sqrt

private const val TAG = "PartGrab"

/** The ghost's colour: the design's gold (#D9B670), the same over the room and over the backdrop. */
private val GHOST_COLOR = Color4(0.851f, 0.714f, 0.439f, 1f)

/** A part in the snap zone stays in it until it is this many snap radii from its slot. */
private const val SNAP_EXIT_FACTOR = 1.15f

/** How fast the ghost eases between its looks, per second. */
private const val GHOST_EASE_RATE = 10f

/**
 * The ghost's look in each state, as a steady scale and opacity:
 * - idle: the part is out but not held — faint, so the slot is findable;
 * - held: the user is carrying the part — a little brighter;
 * - near: the held part is inside the snap radius — larger and bright, "let go and it goes back".
 */
private class GhostLook(val scale: Float, val opacity: Float)

private val IDLE_LOOK = GhostLook(1.0f, 0.3f)
private val HELD_LOOK = GhostLook(1.0f, 0.45f)
private val NEAR_LOOK = GhostLook(1.2f, 0.8f)

/**
 * A translucent gold copy of a part that marks the part's slot while the part is out, and tells the
 * user what letting go will do: it holds still while the part is out, brightens while it is held,
 * and only swells once the held part is close enough to snap back.
 *
 * Unlit, so it reads the same in any room lighting, and without depth writes, so it never hides the
 * part being dropped onto it.
 */
internal class Ghost(private val entity: Entity, private val material: UnlitMaterial) {
    private var scale = 1f
    private var opacity = 0f

    /** Called every frame by [PartMotionSystem]; [home] is the part's slot in model space. */
    fun update(partIsOut: Boolean, home: Vector3, held: Boolean, near: Boolean, dt: Float) {
        entity.enabled = partIsOut
        if (!partIsOut) {
            scale = 1f
            opacity = 0f
            return
        }
        val look =
            when {
                near -> NEAR_LOOK
                held -> HELD_LOOK
                else -> IDLE_LOOK
            }
        val ease = 1f - exp(-GHOST_EASE_RATE * dt)
        scale += (look.scale - scale) * ease
        opacity += (look.opacity - opacity) * ease

        entity.components[TransformComponent::class.java]?.apply {
            position = home
            scaleVector = Vector3(scale)
        }
        material.setOpacity(opacity)
    }
}

/** Clones [part] into its hidden [Ghost], parented next to it. */
internal fun createGhost(part: Entity): Ghost? {
    val ghost = part.clone()
    val parent = part.getParent()
    val model = ghost?.components?.get(ModelComponent::class.java)
    if (ghost == null || parent == null || model == null) {
        Log.w(TAG, "No ghost for ${part.getName()}")
        return null
    }
    ghost.setName("${part.getName()}_Ghost")
    val material =
        UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
            setBaseColor(GHOST_COLOR)
            setOpacity(0f)
            setDepthWrite(false)
        }
    for (i in 0 until model.materials.size) model.materials[i] = material
    ghost.enabled = false
    parent.addChild(ghost)
    return Ghost(ghost, material)
}

/**
 * Holding the trigger on the part up close grabs it; moving the controller moves it; letting go
 * either snaps it back into the bike, when it is within its snap radius of its slot, or leaves it
 * floating where it was dropped. As the part enters the snap zone the ghost swells (see [Ghost]) and
 * both controllers buzz, since the drag does not say which one is holding it.
 *
 * The drag reports movement in pixels in the view's space, whose Y points down. Converted to meters,
 * it is a move in the room; the part's parent turns it into a move in model space, where the part
 * lives, however the user has turned and scaled the bike (see [BikeView]).
 */
@Composable
internal fun Modifier.dragFocusedPart(): Modifier {
    val context = LocalContext.current
    val density = LocalDensity.current
    val converter = LocalPhysicalLengthConverter.current
    val haptic = LocalHandControllerHaptic.current

    fun toMeters(px: Float): Float = with(density) { converter.dpToLength(px.toDp(), LengthUnit.Meters) }

    return pointerInput(Unit) {
        var inSnapZone = false

        // Decided by the same flag that swells the ghost, so a swollen ghost always means a snap.
        fun release(entity: Entity?) {
            val state = entity?.components?.get(MotorcyclePartComponent::class.java) ?: return
            val position = entity.components[TransformComponent::class.java]?.position ?: return
            val snap = state.nearHome
            state.held = false
            state.nearHome = false
            if (snap) {
                BreakdownState.sendBack()
            } else {
                state.dropPosition = position
            }
        }

        detectSpatialDragGesture(
            context = context,
            targetedToEntity = TargetEntity.any { it.getName() == BreakdownState.focusedPart?.nodeName },
            onDragStart = { _, value ->
                value.targetEntity?.components?.get(MotorcyclePartComponent::class.java)?.held = true
                inSnapZone = false
            },
            onDragEnd = { value -> release(value.targetEntity) },
            onDragCancel = { value -> release(value.targetEntity) },
        ) { value ->
            val entity = value.targetEntity ?: return@detectSpatialDragGesture
            val state = entity.components[MotorcyclePartComponent::class.java] ?: return@detectSpatialDragGesture
            val transform = entity.components[TransformComponent::class.java] ?: return@detectSpatialDragGesture
            val part = partNamed(state.nodeName) ?: return@detectSpatialDragGesture

            val parent = entity.getParent() ?: return@detectSpatialDragGesture
            val from = parent.convertPositionTo(transform.position, null)
            val to =
                Vector3(
                    from.x + toMeters(value.dragAmount.x),
                    from.y - toMeters(value.dragAmount.y),
                    from.z + toMeters(value.dragAmount.z),
                )
            val moved = parent.convertPositionFrom(to, null)
            transform.position = moved

            // Entering takes the snap radius; leaving takes a little more, so a hand hovering on the
            // edge does not flicker the ghost — or the outcome of letting go — in and out.
            val radius = if (inSnapZone) state.snapRadius * SNAP_EXIT_FACTOR else state.snapRadius
            val near = distance(moved, state.home(part)) <= radius
            if (near && !inSnapZone) {
                SoundPlayer.play(Sfx.SNAP_READY)
                haptic.feedback(type = HandControllerHapticType.Press, handController = HandController.Left)
                haptic.feedback(type = HandControllerHapticType.Press, handController = HandController.Right)
            }
            inSnapZone = near
            state.nearHome = near
        }
    }
}

/**
 * Holding the trigger on the part up close with both controllers and moving them apart or together
 * scales it. The system eases the part to the new size and keeps it within its limits (see
 * [attachPartMotion]); the size lasts until the part goes back into the bike.
 */
@Composable
internal fun Modifier.scaleFocusedPart(): Modifier {
    val context = LocalContext.current
    return pointerInput(Unit) {
        detectSpatialScaleGesture(
            context = context,
            targetedToEntity = TargetEntity.any { it.getName() == BreakdownState.focusedPart?.nodeName },
        ) { value ->
            value.targetEntity?.components?.get(MotorcyclePartComponent::class.java)?.scaleBy(value.scaleValue)
        }
    }
}

private fun distance(a: Vector3, b: Vector3): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    val dz = a.z - b.z
    return sqrt(dx * dx + dy * dy + dz * dz)
}
