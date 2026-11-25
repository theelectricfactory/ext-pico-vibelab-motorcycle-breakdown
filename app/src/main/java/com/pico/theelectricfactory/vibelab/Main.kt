package com.pico.theelectricfactory.vibelab

import com.pico.spatial.ui.foundation.dsl.DefaultStage
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.theelectricfactory.vibelab.content.MotorcycleStage
import com.pico.theelectricfactory.vibelab.theme.VibeLabTheme

/**
 * The app is one default Stage, so it opens straight into full space: the motorcycle stands
 * in the user's room. The Stage's id and style are set in the manifest.
 */
fun mainApp(scope: SpatialAppScope) = with(scope) { DefaultStage { VibeLabTheme { MotorcycleStage() } } }
