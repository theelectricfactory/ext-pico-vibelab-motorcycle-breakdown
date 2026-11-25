package com.pico.theelectricfactory.vibelab.content

import android.graphics.Bitmap
import android.util.Log
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.EnvironmentLightingSettingsComponent
import com.pico.spatial.core.ecs.ImageBasedLightComponent
import com.pico.spatial.core.ecs.ImageBasedLightReceiverComponent
import com.pico.spatial.core.ecs.ImageBasedLightSource
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.TextureCreateOption
import com.pico.spatial.core.ecs.resource.TextureEncoding
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.EulerAngles
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.log2

private const val TAG = "Backdrop"

/** The dome's radius, in meters: far enough that it reads as distance, not as a wall. */
private const val DOME_RADIUS = 20f

/*
 * The backdrop's colours, after the app icon's cool studio grey (sRGB): a light grey all round the
 * horizon, darkening smoothly to a deeper grey overhead and underfoot alike. They are lighter than they
 * look: the display darkens unlit colours a lot.
 */
private const val HORIZON = 0xF2F3F6
private const val POLES = 0x66676C

/**
 * The narrow band around the horizon, in degrees either side, that keeps the full [HORIZON] tone.
 * Past it the dome darkens soon and steeply to [POLES], which it reaches well before straight up and
 * straight down, so the parts below eye level have a deeper grey behind them.
 */
private const val HORIZON_BAND = 3f
private const val POLES_FROM = 55f

/** How far the light band climbs on one side of the user and dips on the other, in degrees. */
private const val BAND_TILT = 20f

/** How much darker the dome gets toward its dark side, from 0 (not at all) to 1 (all [POLES]). */
private const val SIDE_SHADE = 0.35f

/**
 * Turns the dome about the vertical so the band's slope, not its peak, is in front of the user, in
 * degrees.
 */
private const val DOME_TURN = 0f

private const val TEXTURE_WIDTH = 512
private const val TEXTURE_HEIGHT = 256

/**
 * `app/src/main/assets/backdrop_ibl.ktx`: the same gradient as an environment map, for the metals to
 * reflect. Made from an equirectangular image of the gradient with Filament's `cmgen`, the format the
 * SDK's image-based lighting reads.
 */
private const val REFLECTIONS_FILE = "backdrop_ibl.ktx"

/**
 * How bright the gradient's light is, as a power of two. It stands in for the room's light entirely
 * while the backdrop is up, so too low and the bike goes black. It is balanced against the gradient's
 * greys: a lighter gradient lights the bike more, so it needs less.
 */
private const val REFLECTIONS_EXPONENT = 8f

/** The lowest exponent the SDK accepts: 2^-24, as good as off. */
private const val REFLECTIONS_OFF_EXPONENT = -24f

/** How long the backdrop takes to fade in or out, matching the panels. */
private const val FADE_SECONDS = PANEL_FADE_MILLIS / 1000f

/**
 * A virtual surrounding that hides the room, so nothing distracts from the bike: one dome all round
 * the user, a smooth gradient with no edge or seam anywhere, on a slant, made in code with no image to ship.
 * Unlit, so the room's lighting does not change it.
 *
 * Switched on and off with the setting [AppSettings.backgroundOn], it fades: [BackdropSystem] eases
 * it in and out. At rest it is opaque, so it covers the room's video and draws before everything
 * else; only while fading is it see-through.
 */
internal fun createBackdrop(): Entity {
    val gradient = TextureResource.create(domeGradient())
    val opaque =
        UnlitMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColorTexture(gradient)
            // Seen from inside: draw the back faces.
            setCullingMode(MaterialCullingMode.FRONT)
            // Kept for the life of the app: it is swapped out of the dome while fading, and an unused
            // local resource is released.
            toGlobal()
        }
    val fading =
        UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
            setBaseColorTexture(gradient)
            setCullingMode(MaterialCullingMode.FRONT)
            setDepthWrite(false)
            // On no entity until the first fade, so it would otherwise be released before it is used.
            toGlobal()
        }
    return ModelEntity(mesh = MeshResource.createSphere(DOME_RADIUS), material = opaque).apply {
        setName("Backdrop")
        components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(0f, DOME_TURN, 0f))
        val shown = if (AppSettings.backgroundOn) 1f else 0f
        enabled = shown > 0f
        components.set(BackdropComponent(opaque, fading, shown))
    }
}

/**
 * Makes the metals of everything under [roots] reflect the backdrop instead of the room while the
 * backdrop is up, and the room again when it is down, crossfading with it.
 *
 * In the Mixed Stage the environment lighting always comes from the room, even behind the backdrop,
 * so chrome would show the real room. Each model under [roots] therefore also receives a local
 * image-based light made from the gradient ([REFLECTIONS_FILE]); [BackdropSystem] weighs the two
 * against each other as the backdrop fades. [backdrop] is what [createBackdrop] returned; the light's
 * own entity is returned, for the caller to add to the scene.
 */
internal fun attachBackdropReflections(backdrop: Entity, roots: List<Entity>): Entity? {
    val state = backdrop.components[BackdropComponent::class.java] ?: return null
    val texture =
        try {
            TextureResource.load(
                REFLECTIONS_FILE,
                option = TextureCreateOption().apply { textureEncoding = TextureEncoding.LINEAR },
            )
        } catch (e: Exception) {
            Log.w(TAG, "No reflections: $REFLECTIONS_FILE did not load", e)
            return null
        }
    val light =
        Entity().apply {
            setName("BackdropReflections")
            components.set(ImageBasedLightComponent(ImageBasedLightSource.Single(texture), REFLECTIONS_OFF_EXPONENT))
        }
    val receivers = mutableListOf<Entity>()
    fun walk(entity: Entity) {
        if (entity.components[ModelComponent::class.java] != null) {
            entity.components.set(ImageBasedLightReceiverComponent(light))
            entity.components.set(EnvironmentLightingSettingsComponent(1f))
            receivers += entity
        }
        entity.getChildren().forEach(::walk)
    }
    roots.forEach(::walk)
    state.reflections = light
    state.receivers = receivers
    state.applyLighting()
    return light
}

/** What [BackdropSystem] needs to fade the backdrop and the reflections with it. */
internal class BackdropComponent(
    var opaque: UnlitMaterial? = null,
    var fading: UnlitMaterial? = null,
    /** How far the backdrop is up, from 0 (the room) to 1 (the backdrop). */
    var shown: Float = 0f,
) : Component() {
    var reflections: Entity? = null
    var receivers: List<Entity> = emptyList()

    /** Weighs the gradient's reflections against the room's by [shown]. */
    fun applyLighting() {
        reflections?.components?.get(ImageBasedLightComponent::class.java)?.intensityExponent =
            if (shown <= 0f) REFLECTIONS_OFF_EXPONENT
            else (REFLECTIONS_EXPONENT + log2(shown)).coerceAtLeast(REFLECTIONS_OFF_EXPONENT)
        for (receiver in receivers) {
            receiver.components[EnvironmentLightingSettingsComponent::class.java]?.scale = 1f - shown
        }
    }

    override fun clone(): Component =
        BackdropComponent(opaque, fading, shown).also {
            it.reflections = reflections
            it.receivers = receivers
        }
}

/** Fades the backdrop toward [AppSettings.backgroundOn], and the reflections with it. */
internal class BackdropSystem : System() {
    override fun update(context: SceneUpdateContext) {
        val target = if (AppSettings.backgroundOn) 1f else 0f
        val step = context.deltaTime / FADE_SECONDS
        val backdrops = context.scene.queryEntity(EntityQueryCondition.hasComponent(BackdropComponent::class.java))
        for (entity in backdrops) {
            val state = entity.components[BackdropComponent::class.java] ?: continue
            if (state.shown == target) continue
            state.shown = if (state.shown < target) minOf(target, state.shown + step) else maxOf(target, state.shown - step)
            entity.enabled = state.shown > 0f
            val material = (if (state.shown < 1f) state.fading else state.opaque) ?: continue
            material.setOpacity(state.shown)
            entity.components[ModelComponent::class.java]?.let { model ->
                if (model.materials[0] !== material) model.materials[0] = material
            }
            state.applyLighting()
        }
    }
}

/**
 * The dome's texture. The sphere's texture runs from pole to pole across its *width* and around along
 * its height, so each column is a latitude and each row a direction around the
 * user.
 *
 * The light band is not level: it climbs [BAND_TILT] degrees on one side of the user and dips as far on
 * the other, so it crosses the view on a diagonal; and the dome darkens by up to [SIDE_SHADE] toward one
 * side, so it is not the same all the way round.
 */
private fun domeGradient(): Bitmap {
    val bitmap = Bitmap.createBitmap(TEXTURE_WIDTH, TEXTURE_HEIGHT, Bitmap.Config.ARGB_8888)
    for (y in 0 until TEXTURE_HEIGHT) {
        val around = 2f * PI.toFloat() * (y + 0.5f) / TEXTURE_HEIGHT
        val bandCentre = BAND_TILT * sin(around)
        val sideShade = SIDE_SHADE * (0.5f - 0.5f * cos(around))
        for (x in 0 until TEXTURE_WIDTH) {
            val latitude = (0.5f - (x + 0.5f) / TEXTURE_WIDTH) * 180f
            val fromBand = abs(latitude - bandCentre)
            val t = smoothstep((fromBand - HORIZON_BAND) / (POLES_FROM - HORIZON_BAND))
            val shade = t + (1f - t) * sideShade
            bitmap.setPixel(x, y, (0xFF shl 24) or mix(HORIZON, POLES, shade))
        }
    }
    return bitmap
}

private fun smoothstep(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

private fun mix(from: Int, to: Int, t: Float): Int {
    fun lerp(shift: Int) = ((from shr shift and 0xFF) + ((to shr shift and 0xFF) - (from shr shift and 0xFF)) * t).toInt()
    return (lerp(16) shl 16) or (lerp(8) shl 8) or lerp(0)
}
