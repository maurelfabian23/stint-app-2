package com.stint.core.designsystem.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.TweenSpec

/**
 * Material Design 3 Expressive motion tokens for Stint.
 *
 * Implements physics-based spring specifications with expressive damping ratios
 * and stiffness levels inspired by Google's Material 3 Expressive guidelines:
 * - Expressive Bouncy: Playful, elastic feedback for interactive touch (cards, buttons, chips).
 * - Expressive Snappy: Quick, crisp feedback for state toggles, tabs, and switches.
 * - Expressive Spatial: Expansions, sheet entrances, and container size changes.
 * - Expressive Gentle: Smooth fades and secondary element transitions.
 */
object MotionTokens {

    // --- Spring Specifications (Física de Resortes) ---

    /**
     * Bouncy spring with expressive overshoot.
     * Ideal for press feedback ("squish & bounce") on cards and buttons.
     */
    val ExpressiveBouncyFloat: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy, // 0.7f
        stiffness = Spring.StiffnessMediumLow           // 400f
    )

    /**
     * Crisp, snappy spring for swift interactive feedback (switches, selection chips, tabs).
     */
    val ExpressiveSnappyFloat: SpringSpec<Float> = spring(
        dampingRatio = 0.65f,
        stiffness = Spring.StiffnessMedium              // 1500f
    )

    /**
     * Spatial spring for layout boundaries, card expansion, and sheet presentations.
     */
    val ExpressiveSpatialFloat: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,    // 0.75f
        stiffness = Spring.StiffnessLow                 // 200f
    )

    /**
     * Gentle spring for subtle transitions, alpha fades, and background color shifts.
     */
    val ExpressiveGentleFloat: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,     // 1.0f
        stiffness = Spring.StiffnessLow                 // 200f
    )

    // --- Generic Spring Helpers ---

    fun <T> bouncySpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> snappySpring(): SpringSpec<T> = spring(
        dampingRatio = 0.65f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> spatialSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessLow
    )

    fun <T> gentleSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessLow
    )

    // --- Expressive Easing Curves ---

    /**
     * Material 3 Expressive Emphasized Decelerate curve:
     * Fast entry that lands with natural, cushioned deceleration.
     */
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

    /**
     * Material 3 Expressive Emphasized Accelerate curve:
     * Quick departure for exiting elements.
     */
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    val ExpressiveEnterTween: TweenSpec<Float> = tween(
        durationMillis = 350,
        easing = EmphasizedDecelerate
    )

    val ExpressiveExitTween: TweenSpec<Float> = tween(
        durationMillis = 250,
        easing = EmphasizedAccelerate
    )
}
