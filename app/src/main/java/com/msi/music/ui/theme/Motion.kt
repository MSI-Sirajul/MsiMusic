/*
 * Copyright (c) 2026 MSi Martínez Alvarado
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.msi.music.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset

/**
 * Shared Material 3 Expressive motion and gesture tokens for Compose screens and components.
 */
object MSiMotion {
    const val DurationShort = 150
    const val DurationMedium = 260
    const val DurationLong = 380

    const val PressScaleSubtle = 0.97f
    const val PressScaleButton = 0.95f

    /** Fast tactile spring for controls, toggles, slider thumbs, and press states. */
    fun <T> spatialFast(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    /** Expressive default spatial spring for layout, weight, and item placement transitions. */
    fun <T> spatialDefault(): FiniteAnimationSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow
    )

    /** Gentle spatial spring for large sheets, hero elements, and state cross-scales. */
    fun <T> spatialSlow(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessLow
    )

    /** Smooth spring for non-spatial properties (alpha, progress bars, color blends). */
    fun <T> effectsDefault(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    /** Quick spring for micro-feedback opacity and highlights. */
    fun <T> effectsFast(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessHigh
    )

    /** Standard placement spec for `LazyColumn` / `LazyRow` `Modifier.animateItem(...)`. */
    fun itemPlacementSpec(): FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    /** Fade-through transition used when switching between Loading / Empty / Content states. */
    fun fadeThrough(): ContentTransform {
        val enter = fadeIn(animationSpec = tween(durationMillis = DurationMedium, delayMillis = 60)) +
            scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(durationMillis = DurationMedium, delayMillis = 60)
            )
        val exit = fadeOut(animationSpec = tween(durationMillis = DurationShort))
        return enter togetherWith exit
    }
}

/**
 * Applies a draw-phase-only spring press scale tied to an existing [interactionSource].
 * Uses `graphicsLayer` so pressing never triggers recomposition.
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = MSiMotion.PressScaleSubtle
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = MSiMotion.spatialFast(),
        label = "press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
