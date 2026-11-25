package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.sin

/** How far the title turns to each side, in degrees. */
private const val SWAY_DEGREES = 6f

/** How long one full sway, left and back to the right, takes, in seconds. */
private const val SWAY_PERIOD_SECONDS = 8f

/** How much of the title's half-width the moving glint covers at the ends of the sway. */
private const val GLINT_TRAVEL = 0.9f

/**
 * Marks the title for [TitleIdleSystem]. [tiltDegrees] is the title's fixed forward tilt, which the
 * sway keeps. [glint] is a light that slides across the front of the title as it turns, over
 * [glintFrom] to [glintTo] (meters in the room) — see [TitleIdleSystem]. The defaults exist only for
 * the no-argument constructor the ECS expects.
 */
internal class TitleIdleComponent(
    var tiltDegrees: Float = 0f,
    var glint: Entity? = null,
    var glintFrom: Vector3 = Vector3(0f),
    var glintTo: Vector3 = Vector3(0f),
) : Component() {
    var clock = 0f

    override fun clone(): Component =
        TitleIdleComponent(tiltDegrees, glint, glintFrom, glintTo).also { it.clock = clock }
}

/**
 * The title's idle animation: a slow turn from side to side, like a pin hanging on a wall. As it
 * turns, a second, moving highlight slides the opposite way across its front, the way a reflection
 * runs along a piece of metal you tilt; the still highlight stays where it is.
 */
internal class TitleIdleSystem : System() {
    override fun update(context: SceneUpdateContext) {
        val titles =
            context.scene.queryEntity(EntityQueryCondition.hasComponent(TitleIdleComponent::class.java))
        for (entity in titles) {
            val idle = entity.components[TitleIdleComponent::class.java] ?: continue
            idle.clock = (idle.clock + context.deltaTime) % SWAY_PERIOD_SECONDS
            val sway = sin(2f * PI.toFloat() * idle.clock / SWAY_PERIOD_SECONDS)
            entity.components[TransformComponent::class.java]?.eulerAngles =
                EulerAngles(idle.tiltDegrees, SWAY_DEGREES * sway, 0f)
            // Turning right sends the reflection left, and back.
            idle.glint?.components?.get(TransformComponent::class.java)?.position =
                Vector3.lerp(idle.glintFrom, idle.glintTo, (1f - sway * GLINT_TRAVEL) / 2f)
        }
    }
}
