package com.pico.theelectricfactory.vibelab.content

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialScaleGesture
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import kotlin.math.abs
import kotlin.math.exp

/** The smallest and largest the user may make the bike, relative to its starting size. */
private const val MIN_BIKE_ZOOM = 0.6f
private const val MAX_BIKE_ZOOM = 1.3f

/** How far the bike turns for each meter the controller's ray moves sideways across it. */
private const val TURN_DEGREES_PER_METER = 300f

/** How fast the bike follows the user's hands, per second: eased, so it does not shake with them. */
private const val VIEW_EASE_RATE = 12f

/**
 * How the user is looking at the whole bike: turned about its vertical axis and scaled about its base,
 * by gestures on the bike itself (see [rotateAndScaleBike]).
 *
 * [yaw] and [zoom] are where the gestures want the bike; [BikeViewSystem] eases the bike there each
 * frame and records how far it has got in [shownZoom]. The part up close and the panels do not turn
 * or grow with it: see [focusSpotInRoom].
 *
 * Main thread only, like the ECS APIs that read it.
 */
internal object BikeView {
    var yaw = 0f
        private set

    var zoom = 1f
        private set

    /** The zoom on screen this frame, a little behind [zoom] while it eases. */
    var shownZoom = 1f
        internal set

    fun rotateBy(degrees: Float) {
        yaw += degrees
    }

    fun zoomBy(factor: Float) {
        zoom = (zoom * factor).coerceIn(MIN_BIKE_ZOOM, MAX_BIKE_ZOOM)
    }

    /** Back to facing the user at its starting size. */
    fun reset() {
        yaw = 0f
        zoom = 1f
    }
}

/**
 * Marks the bike's root for [BikeViewSystem]: where its base stands in the room and its scale before
 * any zoom. Defaults exist only for the no-argument constructor the ECS expects.
 */
internal class BikeViewComponent(
    var basePosition: Vector3 = Vector3(0f),
    var baseScale: Float = 1f,
) : Component() {
    var shownYaw = 0f

    override fun clone(): Component = BikeViewComponent(basePosition, baseScale).also { it.shownYaw = shownYaw }
}

/** Eases the bike's root toward [BikeView]'s turn and zoom. */
internal class BikeViewSystem : System() {
    override fun update(context: SceneUpdateContext) {
        val step = 1f - exp(-VIEW_EASE_RATE * context.deltaTime)
        val bikes = context.scene.queryEntity(EntityQueryCondition.hasComponent(BikeViewComponent::class.java))
        for (entity in bikes) {
            val view = entity.components[BikeViewComponent::class.java] ?: continue
            val transform = entity.components[TransformComponent::class.java] ?: continue
            view.shownYaw = settle(view.shownYaw, BikeView.yaw, step)
            BikeView.shownZoom = settle(BikeView.shownZoom, BikeView.zoom, step)
            transform.eulerAngles = EulerAngles(0f, view.shownYaw, 0f)
            transform.scaleVector = Vector3(view.baseScale * BikeView.shownZoom)
        }
    }

    private fun settle(from: Float, to: Float, step: Float): Float {
        val eased = from + (to - from) * step
        return if (abs(to - eased) < 0.001f) to else eased
    }
}

/**
 * Where [modelPoint] would be in the room if the bike were zoomed but not turned: the spot up close
 * stays in front of the user however the bike is turned, and rises with the bike as it grows, so the
 * part up close still clears it. `null` until the bike is in the scene.
 */
internal fun focusSpotInRoom(modelPoint: Vector3): Vector3? {
    val view = bikeRoot?.components?.get(BikeViewComponent::class.java) ?: return null
    val scale = view.baseScale * BikeView.shownZoom
    val base = view.basePosition
    return Vector3(base.x + modelPoint.x * scale, base.y + modelPoint.y * scale, base.z + modelPoint.z * scale)
}

/** The bike's root, once [attachBikeView] has run. */
private var bikeRoot: Entity? = null

/** Makes [motorcycle] turnable and scalable, standing at [position] at [scale] before any zoom. */
internal fun attachBikeView(motorcycle: Entity, position: Vector3, scale: Float) {
    motorcycle.components[TransformComponent::class.java]?.apply {
        setPosition(position)
        setScaleVector(Vector3(scale))
    }
    motorcycle.components.set(BikeViewComponent(position, scale))
    bikeRoot = motorcycle
}

/**
 * Gestures on the bike as a whole, on any part except the one up close (which has its own, see
 * `PartGrab.kt`): holding the trigger and sweeping sideways turns the bike like a turntable; holding
 * with both controllers and moving them apart or together scales it.
 */
@Composable
internal fun Modifier.rotateAndScaleBike(): Modifier {
    val context = LocalContext.current
    val density = LocalDensity.current
    val converter = LocalPhysicalLengthConverter.current
    val onBike = TargetEntity.any { entity ->
        partNamed(entity.getName()) != null && entity.getName() != BreakdownState.focusedPart?.nodeName
    }
    return pointerInput(Unit) {
            detectSpatialDragGesture(context = context, targetedToEntity = onBike) { value ->
                val meters = with(density) { converter.dpToLength(value.dragAmount.x.toDp(), LengthUnit.Meters) }
                BikeView.rotateBy(meters * TURN_DEGREES_PER_METER)
            }
        }
        .pointerInput(Unit) {
            detectSpatialScaleGesture(context = context, targetedToEntity = onBike) { value ->
                BikeView.zoomBy(value.scaleValue)
            }
        }
}
