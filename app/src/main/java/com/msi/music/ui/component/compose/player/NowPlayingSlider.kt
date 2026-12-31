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

package com.msi.music.ui.component.compose.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.msi.music.ui.theme.MSiMotion

enum class TrackStyle { Straight, Wavy }
enum class ThumbStyle { Straight, Ball }

@Composable
fun NowPlayingSlider(
    sliderState: SliderState,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit) ?= null,
    isPlaying: Boolean = false,
    trackStyle: TrackStyle = TrackStyle.Wavy,
    thumbStyle: ThumbStyle = ThumbStyle.Straight,
    colors: SliderColors = SliderDefaults.colors(),
    enabled: Boolean = true,
) {
    Slider(
        state = sliderState,
        onValueChange = { sliderState.value = it },
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        thumb = { sliderState ->
            when (thumbStyle) {
                ThumbStyle.Straight -> StraightThumb(sliderState.isDragging)
                ThumbStyle.Ball -> BallThumb(sliderState.isDragging)
            }
        },
        track = { sliderState ->
            when (trackStyle) {
                TrackStyle.Straight -> StraightTrack(sliderState)
                TrackStyle.Wavy -> WavyTrack(isPlaying, sliderState)
            }
        },
        enabled = enabled,
        modifier = modifier
    )
}

@Composable
fun StraightThumb(isDragging: Boolean) {
    val animatedHeight by animateDpAsState(
        targetValue = if (isDragging) 40.dp else 35.dp,
        animationSpec = MSiMotion.spatialFast(),
        label = "straight_thumb_height"
    )

    val animatedWidth by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 6.dp,
        animationSpec = MSiMotion.spatialFast(),
        label = "straight_thumb_width"
    )

    SliderDefaults.Thumb(
        interactionSource = rememberInteractionSource(),
        thumbSize = DpSize(animatedWidth, animatedHeight)
    )
}

@Composable
fun BallThumb(isDragging: Boolean) {
    val width by animateDpAsState(
        targetValue = if (isDragging) 28.dp else 20.dp,
        animationSpec = MSiMotion.spatialFast(),
        label = "ball_thumb_width"
    )
    SliderDefaults.Thumb(
        interactionSource = rememberInteractionSource(),
        thumbSize = DpSize(
            width = width,
            height = 20.dp
        )
    )
}

@Composable
fun WavyTrack(
    isPlaying: Boolean,
    sliderState: SliderState
) {
    var isVisibleInViewport by remember { mutableStateOf(false) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isLifecycleStarted = lifecycleState.isAtLeast(Lifecycle.State.STARTED)

    val density = LocalDensity.current
    val animatedHeight by animateDpAsState(
        targetValue = if (sliderState.isDragging) 7.dp else 4.dp,
        animationSpec = MSiMotion.spatialFast(),
        label = "wavy_track_height"
    )
    val trackStrokeWidthPx = with(density) { animatedHeight.toPx() }
    val trackStroke = remember(trackStrokeWidthPx) {
        Stroke(
            width = trackStrokeWidthPx,
            cap = StrokeCap.Round,
        )
    }

    LinearWavyProgressIndicator(
        modifier = Modifier
            .fillMaxWidth()
            .onVisibilityChanged { isVisibleInViewport = it },
        progress = {
            val rangeLength = sliderState.trackRange.endInclusive - sliderState.trackRange.start
            if (rangeLength > 0f) {
                (sliderState.value - sliderState.trackRange.start) / rangeLength
            } else 0f
        },
        stopSize = 0.dp,
        trackStroke = trackStroke,
        amplitude = { if (isPlaying && !sliderState.isDragging && isVisibleInViewport && isLifecycleStarted) 1f else 0f }
    )
}

@Composable
fun StraightTrack(sliderState: SliderState) {
    SliderDefaults.Track(
        sliderState = sliderState,
        drawStopIndicator = null,
        modifier = Modifier.height(8.dp)
    )
}

@Composable
private fun rememberInteractionSource(): MutableInteractionSource {
    return remember { MutableInteractionSource() }
}