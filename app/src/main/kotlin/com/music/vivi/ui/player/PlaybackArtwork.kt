/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.player

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.vivi.ui.component.BottomSheetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val LocalPlaybackArtworkSurface = staticCompositionLocalOf { Color.Unspecified }

@Composable
internal fun rememberPlaybackArtworkSurface(url: String?, enabled: Boolean, pureBlack: Boolean): Color {
    val context = LocalContext.current
    val base = MaterialTheme.colorScheme.surfaceContainer
    val foreground = MaterialTheme.colorScheme.onSurface
    val seed by produceState<Color?>(null, url, enabled, pureBlack) {
        value = null
        if (enabled && !pureBlack && !url.isNullOrEmpty()) {
            val request = ImageRequest.Builder(context).data(url).size(96, 96).allowHardware(false).build()
            val image = (context.imageLoader.execute(request) as? SuccessResult)?.image
            value = image?.let {
                withContext(Dispatchers.Default) {
                    val palette = Palette.from(it.toBitmap()).maximumColorCount(8).generate()
                    (palette.vibrantSwatch ?: palette.dominantSwatch)?.let { swatch -> Color(swatch.rgb) }
                }
            }
        }
    }
    val artworkColor = seed ?: return base
    val blended = lerp(base, artworkColor, 0.18f)
    val surfaceLuma = blended.luminance()
    val textLuma = foreground.luminance()
    val contrast = (maxOf(surfaceLuma, textLuma) + 0.05f) / (minOf(surfaceLuma, textLuma) + 0.05f)
    return if (contrast >= 4.5f) blended else base
}

internal class PlaybackArtworkTransition(
    private val sheet: BottomSheetState,
) {
    var mini by mutableStateOf<LayoutCoordinates?>(null)
    var full by mutableStateOf<LayoutCoordinates?>(null)
    var overlay by mutableStateOf<LayoutCoordinates?>(null)
    var miniTitle by mutableStateOf<LayoutCoordinates?>(null)
    var fullTitle by mutableStateOf<LayoutCoordinates?>(null)
    var titleOverlay by mutableStateOf<LayoutCoordinates?>(null)
    var ready by mutableStateOf(false)

    fun artworkBounds(): Pair<Rect, Rect>? = bounds(mini, full, overlay)
    fun titleBounds(): Pair<Rect, Rect>? = bounds(miniTitle, fullTitle, titleOverlay)

    private fun bounds(
        compact: LayoutCoordinates?,
        expanded: LayoutCoordinates?,
        container: LayoutCoordinates?,
    ): Pair<Rect, Rect>? {
        if (compact == null || expanded == null || container == null) return null
        if (!ready || sheet.progress !in 0.015f..0.985f ||
            !compact.isAttached || !expanded.isAttached || !container.isAttached
        ) return null

        val start = container.localBoundingBoxOf(compact, clipBounds = false)
        val end = container.localBoundingBoxOf(expanded, clipBounds = false)
        if (start.isEmpty || end.isEmpty) return null
        return start to end
    }

    @Composable
    fun Artwork(url: String, endCorner: Dp) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(url).size(544, 544).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onSuccess = { ready = true },
            onError = { ready = false },
            modifier = Modifier
                .size(80.dp)
                .onGloballyPositioned { overlay = it }
                .graphicsLayer {
                    val endpoints = artworkBounds()
                    alpha = if (endpoints == null) 0f else 1f
                    if (endpoints != null && size.width > 0f && size.height > 0f) {
                        val (start, end) = endpoints
                        val fraction = sheet.progress
                        fun between(a: Float, b: Float) = a + (b - a) * fraction
                        transformOrigin = TransformOrigin(0f, 0f)
                        translationX = between(start.left, end.left)
                        translationY = between(start.top, end.top)
                        scaleX = between(start.width, end.width) / size.width
                        scaleY = between(start.height, end.height) / size.height
                        val radius = between(start.width / 2f, endCorner.toPx())
                        shape = RoundedCornerShape((radius / scaleX.coerceAtLeast(0.01f)).toDp())
                        clip = true
                    }
                }
        )
    }

    @Composable
    fun Title(title: String, color: Color) {
        Text(
            text = title,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.headlineSmallEmphasized,
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {}
                .onGloballyPositioned { titleOverlay = it }
                .graphicsLayer {
                    val endpoints = titleBounds()
                    alpha = if (endpoints == null) 0f else 1f
                    if (endpoints != null && size.height > 0f) {
                        val (start, end) = endpoints
                        val fraction = sheet.progress
                        fun between(a: Float, b: Float) = a + (b - a) * fraction
                        transformOrigin = TransformOrigin(0f, 0f)
                        translationX = between(start.left, end.left)
                        translationY = between(start.top, end.top)
                        scaleY = between(start.height, end.height) / size.height
                        scaleX = scaleY
                    }
                }
                .drawWithContent {
                    val endpoints = titleBounds() ?: return@drawWithContent
                    val (start, end) = endpoints
                    val fraction = sheet.progress
                    val height = start.height + (end.height - start.height) * fraction
                    val width = start.width + (end.width - start.width) * fraction
                    if (height > 0f) {
                        clipRect(right = width * size.height / height) {
                            this@drawWithContent.drawContent()
                        }
                    }
                }
        )
    }
}

internal fun Modifier.playbackArtworkAnchor(transition: PlaybackArtworkTransition?, expanded: Boolean): Modifier {
    if (transition == null) return this
    return onGloballyPositioned {
        if (expanded) transition.full = it else transition.mini = it
    }.graphicsLayer {
        alpha = if (transition.artworkBounds() == null) 1f else 0f
    }
}

internal fun Modifier.playbackTitleAnchor(transition: PlaybackArtworkTransition?, expanded: Boolean): Modifier {
    if (transition == null) return this
    return onGloballyPositioned {
        if (expanded) transition.fullTitle = it else transition.miniTitle = it
    }.graphicsLayer {
        alpha = if (transition.titleBounds() == null) 1f else 0f
    }
}
