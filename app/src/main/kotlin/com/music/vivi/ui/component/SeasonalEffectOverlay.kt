/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import com.music.vivi.utils.ActiveSeasonalEffect
import com.music.vivi.utils.SeasonalEffects
import com.music.vivi.utils.SeasonalPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight, touch-passthrough Compose Canvas overlay for seasonal celebrations (New Year
 * fireworks, confetti, winter snow, and sparkles). Runs only while mounted in the foreground.
 */
@Composable
fun SeasonalEffectOverlay(
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val context = LocalContext.current
    var activeEffect by remember { mutableStateOf<ActiveSeasonalEffect?>(null) }

    LaunchedEffect(enabled) {
        activeEffect = SeasonalEffects.resolveActiveEffect(context)
    }

    val effect = activeEffect ?: return
    val palette = remember(effect) { effect.colorInts.map { Color(it) } }
    val isBurst =
        effect.preset == SeasonalPreset.FIREWORKS || effect.preset == SeasonalPreset.CONFETTI
    val maxDurationMs =
        when (effect.preset) {
            SeasonalPreset.FIREWORKS -> 11_000L
            SeasonalPreset.CONFETTI -> 8_500L
            else -> Long.MAX_VALUE
        }

    var elapsedMs by remember(effect.id) { mutableLongStateOf(0L) }
    var finished by remember(effect.id) { mutableStateOf(false) }

    LaunchedEffect(effect.id) {
        val startNs = withFrameNanos { it }
        while (!finished) {
            val nowNs = withFrameNanos { it }
            val ms = (nowNs - startNs) / 1_000_000L
            elapsedMs = ms
            if (isBurst && ms >= maxDurationMs) {
                finished = true
            }
        }
    }

    if (finished) return

    when (effect.preset) {
        SeasonalPreset.FIREWORKS ->
            FireworksCanvas(
                palette = palette,
                intensity = effect.intensity,
                elapsedMs = elapsedMs,
                modifier = modifier.fillMaxSize(),
            )
        SeasonalPreset.CONFETTI ->
            ConfettiCanvas(
                palette = palette,
                intensity = effect.intensity,
                elapsedMs = elapsedMs,
                modifier = modifier.fillMaxSize(),
            )
        SeasonalPreset.SNOW ->
            SnowCanvas(
                intensity = effect.intensity,
                elapsedMs = elapsedMs,
                modifier = modifier.fillMaxSize(),
            )
        SeasonalPreset.SPARKLES ->
            SparklesCanvas(
                palette = palette,
                intensity = effect.intensity,
                elapsedMs = elapsedMs,
                modifier = modifier.fillMaxSize(),
            )
    }
}

private data class FireworkBurst(
    val launchDelayMs: Long,
    val centerX: Float,
    val centerY: Float,
    val colorIndex: Int,
    val sparks: List<FireworkSpark>,
)

private data class FireworkSpark(
    val angle: Float,
    val speed: Float,
    val radius: Float,
)

@Composable
private fun FireworksCanvas(
    palette: List<Color>,
    intensity: Float,
    elapsedMs: Long,
    modifier: Modifier = Modifier,
) {
    val bursts =
        remember(intensity, palette.size) {
            val rng = Random(2027)
            val burstCount = (4 + (intensity * 4).toInt()).coerceIn(3, 9)
            List(burstCount) { idx ->
                val sparkCount = (22 + (intensity * 18).toInt()).coerceIn(18, 44)
                FireworkBurst(
                    launchDelayMs = idx * 1_150L + rng.nextLong(0L, 250L),
                    centerX = 0.16f + rng.nextFloat() * 0.68f,
                    centerY = 0.12f + rng.nextFloat() * 0.34f,
                    colorIndex = idx % palette.size,
                    sparks =
                        List(sparkCount) { s ->
                            val angle =
                                (2.0 * PI * s / sparkCount).toFloat() +
                                    (rng.nextFloat() - 0.5f) * 0.18f
                            FireworkSpark(
                                angle = angle,
                                speed = 0.45f + rng.nextFloat() * 0.85f,
                                radius = 2.2f + rng.nextFloat() * 2.6f,
                            )
                        },
                )
            }
        }

    Canvas(modifier = modifier) {
        val burstLifeMs = 2_200f
        val maxRadius = size.minDimension * 0.28f
        for (burst in bursts) {
            val age = (elapsedMs - burst.launchDelayMs).toFloat()
            if (age < 0f || age > burstLifeMs) continue
            val t = (age / burstLifeMs).coerceIn(0f, 1f)
            val ease = 1f - (1f - t) * (1f - t)
            val alpha = (1f - t * t).coerceIn(0f, 1f) * (0.45f + 0.55f * intensity)
            val baseColor = palette[burst.colorIndex]
            val cx = burst.centerX * size.width
            val cy = burst.centerY * size.height
            val gravity = t * t * size.height * 0.08f

            for (spark in burst.sparks) {
                val dist = maxRadius * spark.speed * ease
                val sx = cx + cos(spark.angle) * dist
                val sy = cy + sin(spark.angle) * dist + gravity
                // Soft glow halo
                drawCircle(
                    color = baseColor.copy(alpha = alpha * 0.28f),
                    radius = spark.radius * 2.4f * (1f - 0.3f * t),
                    center = Offset(sx, sy),
                )
                // Bright core spark
                drawCircle(
                    color = baseColor.copy(alpha = alpha),
                    radius = spark.radius * (1f - 0.4f * t),
                    center = Offset(sx, sy),
                )
            }
        }
    }
}

private data class ConfettiPiece(
    val x: Float,
    val delayMs: Long,
    val speedY: Float,
    val drift: Float,
    val spinSpeed: Float,
    val width: Float,
    val height: Float,
    val colorIndex: Int,
)

@Composable
private fun ConfettiCanvas(
    palette: List<Color>,
    intensity: Float,
    elapsedMs: Long,
    modifier: Modifier = Modifier,
) {
    val pieces =
        remember(intensity, palette.size) {
            val rng = Random(2027)
            val count = (45 + (intensity * 55).toInt()).coerceIn(30, 110)
            List(count) { idx ->
                ConfettiPiece(
                    x = rng.nextFloat(),
                    delayMs = rng.nextLong(0L, 1_800L),
                    speedY = 0.22f + rng.nextFloat() * 0.24f,
                    drift = (rng.nextFloat() - 0.5f) * 0.14f,
                    spinSpeed = (rng.nextFloat() - 0.5f) * 320f,
                    width = 7f + rng.nextFloat() * 7f,
                    height = 12f + rng.nextFloat() * 9f,
                    colorIndex = idx % palette.size,
                )
            }
        }

    Canvas(modifier = modifier) {
        val globalFade = ((8_500L - elapsedMs) / 1_500f).coerceIn(0f, 1f)
        for (p in pieces) {
            val sec = (elapsedMs - p.delayMs) / 1_000f
            if (sec < 0f) continue
            val y = -24f + sec * p.speedY * size.height
            if (y > size.height + 24f) continue
            val x = p.x * size.width + sin(sec * 2.5f + p.x * 8f) * p.drift * size.width
            val color = palette[p.colorIndex].copy(alpha = 0.85f * globalFade)
            rotate(degrees = sec * p.spinSpeed, pivot = Offset(x, y)) {
                drawRect(
                    color = color,
                    topLeft = Offset(x - p.width / 2f, y - p.height / 2f),
                    size = Size(p.width, p.height),
                )
            }
        }
    }
}

private data class Flake(
    val x: Float,
    val phase: Float,
    val speed: Float,
    val radius: Float,
    val alpha: Float,
)

@Composable
private fun SnowCanvas(
    intensity: Float,
    elapsedMs: Long,
    modifier: Modifier = Modifier,
) {
    val flakes =
        remember(intensity) {
            val rng = Random(2027)
            val count = (24 + (intensity * 32).toInt()).coerceIn(18, 60)
            List(count) {
                Flake(
                    x = rng.nextFloat(),
                    phase = rng.nextFloat(),
                    speed = 0.04f + rng.nextFloat() * 0.06f,
                    radius = 2f + rng.nextFloat() * 3.2f,
                    alpha = 0.16f + rng.nextFloat() * 0.28f,
                )
            }
        }

    Canvas(modifier = modifier) {
        val sec = elapsedMs / 1_000f
        for (f in flakes) {
            val progress = (f.phase + sec * f.speed) % 1f
            val y = progress * size.height
            val x = (f.x + sin(sec * 0.7f + f.phase * 10f) * 0.025f) * size.width
            drawCircle(
                color = Color.White.copy(alpha = f.alpha),
                radius = f.radius,
                center = Offset(x, y),
            )
        }
    }
}

private data class SparkleDot(
    val x: Float,
    val y: Float,
    val phase: Float,
    val speed: Float,
    val radius: Float,
    val colorIndex: Int,
)

@Composable
private fun SparklesCanvas(
    palette: List<Color>,
    intensity: Float,
    elapsedMs: Long,
    modifier: Modifier = Modifier,
) {
    val dots =
        remember(intensity, palette.size) {
            val rng = Random(2027)
            val count = (18 + (intensity * 26).toInt()).coerceIn(14, 48)
            List(count) { idx ->
                SparkleDot(
                    x = rng.nextFloat(),
                    y = rng.nextFloat() * 0.75f,
                    phase = rng.nextFloat() * (2f * PI.toFloat()),
                    speed = 1.2f + rng.nextFloat() * 1.8f,
                    radius = 2.2f + rng.nextFloat() * 2.8f,
                    colorIndex = idx % palette.size,
                )
            }
        }

    Canvas(modifier = modifier) {
        val sec = elapsedMs / 1_000f
        for (d in dots) {
            val twinkle = ((sin(sec * d.speed + d.phase) + 1f) * 0.5f)
            val alpha = twinkle * 0.42f * (0.4f + 0.6f * intensity)
            drawCircle(
                color = palette[d.colorIndex].copy(alpha = alpha),
                radius = d.radius * (0.6f + 0.6f * twinkle),
                center = Offset(d.x * size.width, d.y * size.height),
            )
        }
    }
}
