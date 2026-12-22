/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.vivi.ui.theme.rememberReducedMotion

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WavySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    isPlaying: Boolean = true,
    enabled: Boolean = true,
    strokeWidth: Dp = 4.dp,
    thumbRadius: Dp = 8.dp,
    wavelength: Dp = WavyProgressIndicatorDefaults.LinearDeterminateWavelength,
    waveSpeed: Dp = wavelength,
) {
    val density = LocalDensity.current
    val strokeWidthPx = with(density) { strokeWidth.toPx() }
    val thumbRadiusPx = with(density) { thumbRadius.toPx() }
    val stroke =
        remember(strokeWidthPx) {
            Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
        }

    val rangeStart = valueRange.start
    val rangeEnd = valueRange.endInclusive
    val rangeLength = rangeEnd - rangeStart
    val canSeek = enabled && rangeLength.isFinite() && rangeLength > 0f
    val normalizedValue = wavySliderFraction(value, rangeStart, rangeEnd)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)

    var isDragging by remember(valueRange, canSeek) { mutableStateOf(false) }
    var dragValue by remember(valueRange, canSeek) { mutableFloatStateOf(0f) }
    val displayValue = if (isDragging) dragValue else normalizedValue

    fun seekToFraction(fraction: Float) {
        currentOnValueChange(rangeStart + fraction * rangeLength)
    }

    val reducedMotion = rememberReducedMotion()
    val animatedAmplitude by
        animateFloatAsState(
            targetValue = if (isPlaying && enabled && !reducedMotion) 1f else 0f,
            animationSpec =
                if (reducedMotion) snap() else ProgressIndicatorDefaults.ProgressAnimationSpec,
            label = "amplitude",
        )

    val activeColor = if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor
    val inactiveColor =
        if (enabled) colors.inactiveTrackColor else colors.disabledInactiveTrackColor
    val thumbColor = if (enabled) colors.thumbColor else colors.disabledThumbColor

    // Calculate container height to accommodate thumb
    val containerHeight =
        maxOf(48.dp, WavyProgressIndicatorDefaults.LinearContainerHeight, thumbRadius * 2)

    val baseModifier =
        modifier.fillMaxWidth().height(containerHeight).semantics(mergeDescendants = true) {
            progressBarRangeInfo =
                ProgressBarRangeInfo(
                    current = displayValue,
                    range = 0f..1f,
                )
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

    val interactiveModifier =
        if (canSeek) {
            baseModifier
                .pointerInput(valueRange) {
                    detectTapGestures { offset ->
                        if (size.width <= 0) return@detectTapGestures
                        seekToFraction(wavySliderFraction(offset.x, 0f, size.width.toFloat()))
                        currentOnValueChangeFinished?.invoke()
                    }
                }
                .pointerInput(valueRange) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (size.width > 0) {
                                dragValue = wavySliderFraction(offset.x, 0f, size.width.toFloat())
                                isDragging = true
                                seekToFraction(dragValue)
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
                        onHorizontalDrag = { _, dragAmount ->
                            if (isDragging && size.width > 0) {
                                val width = size.width.toFloat()
                                dragValue =
                                    wavySliderFraction(dragValue * width + dragAmount, 0f, width)
                                seekToFraction(dragValue)
                            }
                        },
                    )
                }
        } else {
            baseModifier
        }

    Box(
        modifier = interactiveModifier,
        contentAlignment = Alignment.Center,
    ) {
        LinearWavyProgressIndicator(
            progress = { displayValue },
            modifier = Modifier.fillMaxWidth(),
            color = activeColor,
            trackColor = inactiveColor,
            stroke = stroke,
            trackStroke = stroke,
            gapSize = thumbRadius + 4.dp,
            stopSize = WavyProgressIndicatorDefaults.LinearTrackStopIndicatorSize,
            amplitude = { progress -> if (progress > 0f) animatedAmplitude else 0f },
            wavelength = wavelength,
            waveSpeed = if (reducedMotion || !isPlaying || !enabled) 0.dp else waveSpeed,
        )

        // Draw circular thumb - synced with progress indicator position
        Canvas(modifier = Modifier.fillMaxSize()) {
            val thumbX = size.width * displayValue
            val thumbY = size.height / 2

            drawCircle(
                color = thumbColor,
                radius = thumbRadiusPx,
                center = Offset(thumbX, thumbY),
            )
        }
    }
}

internal fun wavySliderFraction(value: Float, start: Float, end: Float): Float {
    val length = end - start
    if (!value.isFinite() || !length.isFinite() || length <= 0f) return 0f
    return ((value - start) / length).coerceIn(0f, 1f)
}
