/**
 * vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors
 *
 * Squiggly Slider - ported from mpvEx project https://github.com/marlboro-advance/mpvEx
 */
package com.music.vivi.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.music.vivi.ui.theme.rememberReducedMotion
import kotlinx.coroutines.isActive

@Composable
fun SquigglySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    isPlaying: Boolean = true,
) {
    val primaryColor = if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor
    val inactiveColor =
        if (enabled) colors.inactiveTrackColor else colors.disabledInactiveTrackColor
    val duration = valueRange.endInclusive - valueRange.start
    val canSeek = enabled && duration.isFinite() && duration > 0f
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val reducedMotion = rememberReducedMotion()

    var isDragging by remember(valueRange, canSeek) { mutableStateOf(false) }
    var dragPosition by remember(valueRange, canSeek) { mutableFloatStateOf(value) }

    val currentValue = if (isDragging) dragPosition else value
    val progress = wavySliderFraction(currentValue, valueRange.start, valueRange.endInclusive)
    fun seekToFraction(fraction: Float): Float =
        (valueRange.start + fraction * duration).also(currentOnValueChange)

    // Animation state
    var phaseOffset by remember { mutableFloatStateOf(0f) }
    val heightFraction by
        animateFloatAsState(
            targetValue = if (isPlaying && enabled && !isDragging && !reducedMotion) 1f else 0f,
            animationSpec =
                if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec<Float>(),
            label = "waveAmplitude",
        )

    // Wave parameters
    val waveLength = 80f
    val lineAmplitude = 6f
    val phaseSpeed = 24f // Faster wave movement to match old squiggly
    val transitionPeriods = 1.5f
    val minWaveEndpoint = 0f
    val matchedWaveEndpoint = 1f
    val transitionEnabled = true

    // Animate wave movement only when playing
    LaunchedEffect(isPlaying, enabled, reducedMotion) {
        if (!isPlaying || !enabled || reducedMotion) return@LaunchedEffect

        var lastFrameTime = withFrameMillis { it }
        while (isActive) {
            withFrameMillis { frameTimeMillis ->
                val deltaTime = (frameTimeMillis - lastFrameTime) / 1000f
                phaseOffset += deltaTime * phaseSpeed
                phaseOffset %= waveLength
                lastFrameTime = frameTimeMillis
            }
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(48.dp)
                .semantics(mergeDescendants = true) {
                    progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                    if (canSeek) {
                        setProgress { target ->
                            if (!target.isFinite()) return@setProgress false
                            seekToFraction(target.coerceIn(0f, 1f))
                            currentOnValueChangeFinished?.invoke()
                            true
                        }
                    } else {
                        disabled()
                    }
                }
                .then(
                    if (canSeek) {
                        Modifier.pointerInput(valueRange) {
                                detectTapGestures { offset ->
                                    if (size.width <= 0) return@detectTapGestures
                                    seekToFraction(
                                        wavySliderFraction(offset.x, 0f, size.width.toFloat()),
                                    )
                                    currentOnValueChangeFinished?.invoke()
                                }
                            }
                            .pointerInput(valueRange) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        if (size.width > 0) {
                                            isDragging = true
                                            dragPosition =
                                                seekToFraction(
                                                    wavySliderFraction(
                                                        offset.x,
                                                        0f,
                                                        size.width.toFloat(),
                                                    ),
                                                )
                                        }
                                    },
                                    onDragEnd = {
                                        if (isDragging) {
                                            isDragging = false
                                            currentOnValueChangeFinished?.invoke()
                                        }
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (isDragging && size.width > 0) {
                                            dragPosition =
                                                seekToFraction(
                                                    wavySliderFraction(
                                                        change.position.x,
                                                        0f,
                                                        size.width.toFloat(),
                                                    ),
                                                )
                                        }
                                    },
                                )
                            }
                    } else {
                        Modifier
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            val strokeWidth = 5.dp.toPx()
            val totalWidth = size.width
            val totalProgressPx = totalWidth * progress
            val centerY = size.height / 2f

            // Calculate wave progress
            val waveProgressPx =
                if (!transitionEnabled || progress > matchedWaveEndpoint) {
                    totalWidth * progress
                } else {
                    val t = (progress / matchedWaveEndpoint).coerceIn(0f, 1f)
                    totalWidth * (minWaveEndpoint + (matchedWaveEndpoint - minWaveEndpoint) * t)
                }

            // Helper function to compute amplitude
            fun computeAmplitude(x: Float, sign: Float): Float {
                return if (transitionEnabled) {
                    val length = transitionPeriods * waveLength
                    val coeff = ((waveProgressPx + length / 2f - x) / length).coerceIn(0f, 1f)
                    sign * heightFraction * lineAmplitude * coeff
                } else {
                    sign * heightFraction * lineAmplitude
                }
            }

            // Build wavy path for played portion
            val path = Path()
            val waveStart = -phaseOffset - waveLength / 2f
            val waveEnd = if (transitionEnabled) totalWidth else waveProgressPx

            path.moveTo(waveStart, centerY)

            var currentX = waveStart
            var waveSign = 1f
            var currentAmp = computeAmplitude(currentX, waveSign)
            val dist = waveLength / 2f

            while (currentX < waveEnd) {
                waveSign = -waveSign
                val nextX = currentX + dist
                val midX = currentX + dist / 2f
                val nextAmp = computeAmplitude(nextX, waveSign)

                path.cubicTo(
                    midX,
                    centerY + currentAmp,
                    midX,
                    centerY + nextAmp,
                    nextX,
                    centerY + nextAmp,
                )

                currentAmp = nextAmp
                currentX = nextX
            }

            // Draw path up to progress position using clipping
            val clipTop = lineAmplitude + strokeWidth

            val disabledAlpha = 77f / 255f
            val inactiveTrackColor = primaryColor.copy(alpha = disabledAlpha)
            val capRadius = strokeWidth / 2f

            fun drawPathSegment(startX: Float, endX: Float, color: Color) {
                if (endX <= startX) return
                clipRect(
                    left = startX,
                    top = centerY - clipTop,
                    right = endX,
                    bottom = centerY + clipTop,
                ) {
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
            }

            // Played segment
            drawPathSegment(0f, totalProgressPx, primaryColor)

            // Unplayed segment
            drawPathSegment(totalProgressPx, totalWidth, inactiveTrackColor)

            // Helper function to get wave Y position at any X
            fun getWaveY(x: Float): Float {
                val phase = (x - waveStart) / waveLength
                val waveCycle = phase - kotlin.math.floor(phase)
                val waveValue = kotlin.math.cos(waveCycle * 2f * kotlin.math.PI.toFloat())

                // Calculate amplitude coefficient at this x position
                val ampCoeff =
                    if (transitionEnabled) {
                        val length = transitionPeriods * waveLength
                        ((waveProgressPx + length / 2f - x) / length).coerceIn(0f, 1f)
                    } else {
                        1f
                    }

                return centerY + waveValue * lineAmplitude * heightFraction * ampCoeff
            }

            // Draw round cap at start (synced with wave)
            drawCircle(
                color = primaryColor,
                radius = capRadius,
                center = Offset(0f, getWaveY(0f)),
            )

            // Draw round cap at end (only right half, synced with wave movement)
            val endWaveY = getWaveY(totalWidth)
            clipRect(
                left = totalWidth,
                top = centerY - clipTop,
                right = totalWidth + capRadius,
                bottom = centerY + clipTop,
            ) {
                drawCircle(
                    color = inactiveTrackColor,
                    radius = capRadius,
                    center = Offset(totalWidth, endWaveY),
                )
            }

            // Vertical Bar Thumb
            val barHalfHeight = (lineAmplitude + strokeWidth)
            val barWidth = 5.dp.toPx()

            if (barHalfHeight > 0.5f) {
                drawLine(
                    color = primaryColor,
                    start = Offset(totalProgressPx, centerY - barHalfHeight),
                    end = Offset(totalProgressPx, centerY + barHalfHeight),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
