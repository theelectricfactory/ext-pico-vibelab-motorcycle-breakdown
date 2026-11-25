package com.pico.theelectricfactory.vibelab.content

import androidx.annotation.StringRes
import com.pico.spatial.core.math.Vector3
import com.pico.theelectricfactory.vibelab.R

/** The five systems the parts panel groups the bike into, in the order the panel lists them. */
internal enum class MotorcycleSystem(@StringRes val label: Int) {
    BODY(R.string.system_body),
    FRAME_SUSPENSION(R.string.system_frame_suspension),
    ENGINE_DRIVE(R.string.system_engine_drive),
    WHEELS_BRAKES(R.string.system_wheels_brakes),
    CONTROLS_LIGHTS(R.string.system_controls_lights),
}

/**
 * One part of the bike.
 *
 * [nodeName] is the contract with `Moto_ExplodedView.glb`: runtime code finds the part's entity by
 * that name, so renaming the node in the model breaks the lookup. [layerPosition] is where the part
 * sits when its system is opened, in model space (meters, origin at the floor) — taken from the last
 * keyframe of the file's `Explode` clip, so the layers match the exploded view the model was made with.
 *
 * Only geometry lives here. Every word shown about a part comes from the content files, see
 * [PartContentStore].
 */
internal class MotorcyclePart(
    val nodeName: String,
    val system: MotorcycleSystem,
    val layerPosition: Vector3,
)

internal val MOTORCYCLE_PARTS: List<MotorcyclePart> =
    listOf(
        MotorcyclePart("Front_Fender", MotorcycleSystem.BODY, Vector3(1.408f, 0.797f, 0f)),
        MotorcyclePart("Fuel_Tank", MotorcycleSystem.BODY, Vector3(-0.02f, 1.495f, 0f)),
        MotorcyclePart("Rear_Fender", MotorcycleSystem.BODY, Vector3(-1.453f, 0.799f, 0f)),
        MotorcyclePart("Seat", MotorcycleSystem.BODY, Vector3(-0.73f, 1.419f, 0f)),
        MotorcyclePart("Side_Covers", MotorcycleSystem.BODY, Vector3(-0.125f, 1.111f, 0f)),
        MotorcyclePart("Crash_Bar", MotorcycleSystem.FRAME_SUSPENSION, Vector3(0.745f, 0.27f, -0.15f)),
        MotorcyclePart(
            "Footpegs_Kickstand",
            MotorcycleSystem.FRAME_SUSPENSION,
            Vector3(-0.132f, 0.1f, 0f),
        ),
        MotorcyclePart("Frame", MotorcycleSystem.FRAME_SUSPENSION, Vector3(-0.356f, 0.824f, 0f)),
        MotorcyclePart("Front_Fork", MotorcycleSystem.FRAME_SUSPENSION, Vector3(1.217f, 0.763f, 0f)),
        MotorcyclePart("Rear_Shocks", MotorcycleSystem.FRAME_SUSPENSION, Vector3(-1.316f, 0.848f, 0f)),
        MotorcyclePart("Swingarm", MotorcycleSystem.FRAME_SUSPENSION, Vector3(-0.986f, 0.362f, 0f)),
        MotorcyclePart(
            "Carburetor_Air_Filter",
            MotorcycleSystem.ENGINE_DRIVE,
            Vector3(-0.223f, 0.824f, -0.5f),
        ),
        MotorcyclePart("Chain_Guard", MotorcycleSystem.ENGINE_DRIVE, Vector3(-1.01f, 0.3f, -0.601f)),
        MotorcyclePart(
            "Chain_Sprockets",
            MotorcycleSystem.ENGINE_DRIVE,
            Vector3(-0.785f, 0.3f, -0.377f),
        ),
        MotorcyclePart("Engine", MotorcycleSystem.ENGINE_DRIVE, Vector3(0.023f, 0.419f, -0.563f)),
        MotorcyclePart("Exhaust", MotorcycleSystem.ENGINE_DRIVE, Vector3(-0.307f, 0.299f, 0.612f)),
        MotorcyclePart("Front_Brake", MotorcycleSystem.WHEELS_BRAKES, Vector3(1.558f, 0.51f, 0.335f)),
        MotorcyclePart("Front_Wheel", MotorcycleSystem.WHEELS_BRAKES, Vector3(1.7f, 0.3f, 0f)),
        MotorcyclePart("Rear_Brake", MotorcycleSystem.WHEELS_BRAKES, Vector3(-1.202f, 0.291f, 0.335f)),
        MotorcyclePart("Rear_Wheel", MotorcycleSystem.WHEELS_BRAKES, Vector3(-1.7f, 0.3f, 0f)),
        MotorcyclePart("Handlebar", MotorcycleSystem.CONTROLS_LIGHTS, Vector3(0.844f, 1.323f, 0f)),
        MotorcyclePart("Headlight", MotorcycleSystem.CONTROLS_LIGHTS, Vector3(1.388f, 0.954f, 0f)),
        MotorcyclePart("Mirrors", MotorcycleSystem.CONTROLS_LIGHTS, Vector3(0.73f, 1.856f, 0f)),
        MotorcyclePart("Speedometer", MotorcycleSystem.CONTROLS_LIGHTS, Vector3(1.223f, 1.54f, -0.06f)),
        MotorcyclePart(
            "Tail_Light_Signals",
            MotorcycleSystem.CONTROLS_LIGHTS,
            Vector3(-1.938f, 0.756f, 0f),
        ),
    )

internal fun partsOf(system: MotorcycleSystem): List<MotorcyclePart> =
    MOTORCYCLE_PARTS.filter { it.system == system }

internal fun partNamed(nodeName: String): MotorcyclePart? =
    MOTORCYCLE_PARTS.firstOrNull { it.nodeName == nodeName }
