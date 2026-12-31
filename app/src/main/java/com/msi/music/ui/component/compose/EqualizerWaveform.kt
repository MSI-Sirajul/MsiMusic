package com.msi.music.ui.component.compose

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onVisibilityChanged

@Composable
fun EqualizerWaveform(
    bands: List<Float>,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
    fillColor: Color = color.copy(alpha = 0.2f),
    strokeWidth: Float = 3f,
    smoothingTension: Float = 0.2f
) {
    if (bands.isEmpty()) return

    val contentAlpha = if (enabled) 1f else 0.5f
    val actualColor = color.copy(alpha = color.alpha * contentAlpha)
    val actualFillColor = fillColor.copy(alpha = fillColor.alpha * contentAlpha)

    val minGain = valueRange.start
    val maxGain = valueRange.endInclusive
    val rangeSize = maxGain - minGain
    if (rangeSize <= 0f) return

    var isVisibleInViewport by remember { mutableStateOf(false) }
    val strokePath = remember { Path() }
    val fillPath = remember { Path() }
    val bandStroke = remember(strokeWidth) {
        Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    }
    val xs = remember(bands.size) { FloatArray(bands.size) }
    val ys = remember(bands.size) { FloatArray(bands.size) }
    val gradientColors = remember(actualFillColor) { listOf(actualFillColor, Color.Transparent) }

    Canvas(
        modifier = modifier.onVisibilityChanged { isVisibleInViewport = it }
    ) {
        if (!isVisibleInViewport) return@Canvas
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        clipRect {
            // Draw baseline (0dB)
            if (0f in valueRange) {
                val baselineY = height - ((0f - minGain) / rangeSize) * height
                drawLine(
                    color = actualColor.copy(alpha = 0.1f),
                    start = Offset(0f, baselineY),
                    end = Offset(width, baselineY),
                    strokeWidth = 1f
                )
            }

            val count = bands.size
            val denom = (count - 1).coerceAtLeast(1)
            for (index in 0 until count) {
                xs[index] = if (count > 1) (index.toFloat() / denom) * width else width / 2f
                ys[index] = height - ((bands[index] - minGain) / rangeSize) * height
            }

            if (count >= 2) {
                strokePath.rewind()
                strokePath.moveTo(xs[0], ys[0])

                for (i in 0 until count - 1) {
                    val p0x = xs[i]
                    val p0y = ys[i]
                    val p1x = xs[i + 1]
                    val p1y = ys[i + 1]

                    val prevX = if (i > 0) xs[i - 1] else p0x
                    val prevY = if (i > 0) ys[i - 1] else p0y
                    val nextX = if (i < count - 2) xs[i + 2] else p1x
                    val nextY = if (i < count - 2) ys[i + 2] else p1y

                    val cp1x = p0x + (p1x - prevX) * smoothingTension
                    val cp1y = p0y + (p1y - prevY) * smoothingTension
                    val cp2x = p1x - (nextX - p0x) * smoothingTension
                    val cp2y = p1y - (nextY - p0y) * smoothingTension

                    strokePath.cubicTo(cp1x, cp1y, cp2x, cp2y, p1x, p1y)
                }

                fillPath.rewind()
                fillPath.addPath(strokePath)
                fillPath.lineTo(width, height)
                fillPath.lineTo(0f, height)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = gradientColors,
                        startY = 0f,
                        endY = height
                    )
                )

                drawPath(
                    path = strokePath,
                    color = actualColor,
                    style = bandStroke
                )

                for (i in 0 until count) {
                    drawCircle(
                        color = actualColor,
                        radius = strokeWidth * 1.5f,
                        center = Offset(xs[i], ys[i])
                    )
                }
            }
        }
    }
}
