package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import kotlin.math.abs
import kotlin.math.exp

private const val TAG = "PartHalo"

/** The halo's gold at full strength: the design's gold (#D9B670), like the ghost. */
private const val HALO_R = 0.851f
private const val HALO_G = 0.714f
private const val HALO_B = 0.439f

/** How bright the halo glows on the focused part, from 0 (off) to 1 (the full gold). */
private const val HALO_STRENGTH = 0.9f

/** How fast the halo fades in and out, per second. */
private const val HALO_FADE_RATE = 6f

/**
 * A gold glow around the focused part, a rim light in the design's gold.
 *
 * Built without a Spatial Editor shader: each part in `Moto_ExplodedView.glb` has a child node,
 * `<part>_Halo`, a shell of the part's own surface pushed a few millimetres out along its normals.
 * The shell draws only its back faces, in see-through gold, so the part covers its middle and what shows
 * is a thin glowing rim around the part's silhouette. A pushed-out surface hugs every tube and edge
 * evenly, where a scaled-up copy would drift off to the side of long, thin parts like the frame.
 * Painted rather than added as light, so it stays gold over anything behind it — over the light
 * grey backdrop, added light came out nearly white. It fades by its opacity.
 *
 * It is a child of the part, so it moves and spins with it at no cost.
 */
internal class Halo(private val entity: Entity, private val material: UnlitMaterial) {
    private var strength = 0f

    /** Called every frame by [PartMotionSystem]. */
    fun update(lit: Boolean, dt: Float) {
        val target = if (lit) HALO_STRENGTH else 0f
        if (strength == target) return
        strength += (target - strength) * (1f - exp(-HALO_FADE_RATE * dt))
        if (abs(target - strength) < 0.005f) strength = target
        entity.enabled = strength > 0f
        material.setOpacity(strength)
    }
}

/** Turns [part]'s halo shell from the model into its hidden [Halo]. */
internal fun createHalo(part: Entity): Halo? {
    val halo = part.findEntity("${part.getName()}_Halo")
    val model = halo?.components?.get(ModelComponent::class.java)
    if (halo == null || model == null) {
        Log.w(TAG, "No halo for ${part.getName()}")
        return null
    }
    val material =
        UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
            setBaseColor(Color4(HALO_R, HALO_G, HALO_B, 1f))
            setOpacity(0f)
            setCullingMode(MaterialCullingMode.FRONT)
            setDepthWrite(false)
        }
    for (i in 0 until model.materials.size) model.materials[i] = material
    halo.enabled = false
    return Halo(halo, material)
}
