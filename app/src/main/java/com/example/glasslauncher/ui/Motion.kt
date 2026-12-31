package com.example.glasslauncher.ui

import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.IntSize

object Motion {
    /** Sheet-style: quick, nearly critically damped, a hint of settle. */
    val Drawer = spring<Float>(dampingRatio = 0.86f, stiffness = 380f)

    /** Spotlight drop-down: slightly livelier than the drawer. */
    val Search = spring<Float>(dampingRatio = 0.82f, stiffness = 420f)

    /** Icon press: snappier with visible bounce on release. */
    val IconPress = spring<Float>(dampingRatio = 0.6f, stiffness = 500f)

    /** Results panel growing/shrinking as you type. */
    val ContentSize = spring<IntSize>(dampingRatio = 0.9f, stiffness = 500f)

    /** Category folder expanding out of its card. */
    val Folder = spring<Float>(dampingRatio = 0.78f, stiffness = 360f)

    /** Fast-scroll letter bubble: appears instantly, settles with a small pop. */
    val Bubble = spring<Float>(dampingRatio = 0.7f, stiffness = 700f)

    /** Dock neighbours sliding aside / dragged icon settling into its slot. */
    val Reorder = spring<Float>(dampingRatio = 0.8f, stiffness = 500f)

    /** Context menu pop-in. */
    val Menu = spring<Float>(dampingRatio = 0.75f, stiffness = 600f)

    /** Glass notification shade / quick settings pull-down. */
    val Shade = spring<Float>(dampingRatio = 0.86f, stiffness = 400f)
}
