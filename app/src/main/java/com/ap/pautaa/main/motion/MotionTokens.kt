import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.ui.unit.IntSize
package com.ap.pautaa.main.motion

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset

/**
 * Linguagem de movimento única do Pautaa.
 * Valores curtos e conservadores para manter a interface responsiva em
 * aparelhos Android mais simples.
 */
object MotionTokens {
    const val NavigationDuration = 190
    const val NavigationFadeDuration = 150
    const val ContentDuration = 180

    val NavigationOffset: AnimationSpec<IntOffset> = tween(
        durationMillis = NavigationDuration
    )

    val NavigationFade: AnimationSpec<Float> = tween(
        durationMillis = NavigationFadeDuration
    )

    val Content: AnimationSpec<Float> = tween(
        durationMillis = ContentDuration
    )

    val PressScale: SpringSpec<Float> = spring(
        dampingRatio = 0.92f,
        stiffness = Spring.StiffnessMediumLow
    )

    val MicroSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.90f,
        stiffness = Spring.StiffnessMediumLow
    )

    val ExpandSpring: FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = 0.92f,
        stiffness = Spring.StiffnessMediumLow
    )

    val GestureDecay = exponentialDecay<Float>(
        frictionMultiplier = 1.0f
    )
}
