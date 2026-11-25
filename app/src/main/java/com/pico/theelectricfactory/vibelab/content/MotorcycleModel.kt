package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Entity

/** `app/src/main/assets/Moto_ExplodedView.glb` — the motorcycle, authored outside the Editor. */
private const val MOTORCYCLE_URI = "asset://Moto_ExplodedView.glb"

/**
 * Loads the motorcycle straight from the `.glb`. Each node of the file becomes a child entity under
 * the returned root, so parts are found by node name (`Engine`, `Exhaust`, `Fuel_Tank`, …).
 *
 * The file's rest pose is the assembled bike. Its `Explode` clip is not played: [PartMotionSystem]
 * moves the parts instead, using the clip's end positions as the layers (see [MOTORCYCLE_PARTS]).
 */
internal suspend fun loadMotorcycle(): Entity = Entity.loadSuspend(MOTORCYCLE_URI)

/** `app/src/main/assets/title_pin.glb` — the app's title, an enamel pin. */
private const val TITLE_URI = "asset://title_pin.glb"

/**
 * Loads the title. The file stands the pin upright facing +Z (toward the user) and centres it on
 * its origin; it is 6.1 cm wide as authored.
 */
internal suspend fun loadTitle(): Entity = Entity.loadSuspend(TITLE_URI)
