package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.PointLightComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3

/** A warm white, so highlights read as light on brass and chrome rather than a colour change. */
private val SHINE_COLOR = Color4(1f, 0.95f, 0.85f, 1f)

/**
 * A still point light at [position] (meters in the room) that puts highlights on whatever metal and
 * gloss is within [radius] meters of it — what makes brass, chrome and enamel read as such.
 * [intensity] is in lumens.
 */
internal fun createShineLight(position: Vector3, intensity: Float, radius: Float): Entity =
    Entity().apply {
        setName("ShineLight")
        if (components[TransformComponent::class.java] == null) components.set(TransformComponent())
        components[TransformComponent::class.java]?.position = position
        components.set(PointLightComponent(SHINE_COLOR, intensity, radius))
    }

/**
 * A column of [count] shine lights [height] meters tall, centred on [position], that move as one:
 * a point light draws a round highlight, and stacking them stretches it into a vertical streak.
 * [intensity] is shared between them.
 */
internal fun createShineStreak(position: Vector3, height: Float, count: Int, intensity: Float, radius: Float): Entity =
    Entity().apply {
        setName("ShineStreak")
        if (components[TransformComponent::class.java] == null) components.set(TransformComponent())
        components[TransformComponent::class.java]?.position = position
        for (i in 0 until count) {
            val y = if (count == 1) 0f else height * (i.toFloat() / (count - 1) - 0.5f)
            addChild(createLocalShineLight(Vector3(0f, y, 0f), intensity / count, radius))
        }
    }

private fun createLocalShineLight(position: Vector3, intensity: Float, radius: Float): Entity =
    Entity().apply {
        setName("ShineLight")
        if (components[TransformComponent::class.java] == null) components.set(TransformComponent())
        components[TransformComponent::class.java]?.position = position
        components.set(PointLightComponent(SHINE_COLOR, intensity, radius))
    }
