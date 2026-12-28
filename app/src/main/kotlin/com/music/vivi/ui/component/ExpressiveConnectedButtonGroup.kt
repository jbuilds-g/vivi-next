/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.vivi.ui.theme.rememberReducedMotion
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

fun connectedButtonShape(
    index: Int,
    count: Int,
    outerRadius: Dp = 24.dp,
    innerRadius: Dp = 6.dp,
): Shape =
    when {
        count <= 1 -> RoundedCornerShape(outerRadius)
        index == 0 ->
            RoundedCornerShape(
                topStart = outerRadius,
                bottomStart = outerRadius,
                topEnd = innerRadius,
                bottomEnd = innerRadius,
            )
        index == count - 1 ->
            RoundedCornerShape(
                topStart = innerRadius,
                bottomStart = innerRadius,
                topEnd = outerRadius,
                bottomEnd = outerRadius,
            )
        else -> RoundedCornerShape(innerRadius)
    }

data class ExpressiveConnectedButtonItem(
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)? = null,
    val containerColor: Color? = null,
    val contentColor: Color? = null,
    val border: BorderStroke? = null,
    val enabled: Boolean = true,
    val content: @Composable () -> Unit,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpressiveConnectedButtonGroup(
    items: List<ExpressiveConnectedButtonItem>,
    modifier: Modifier = Modifier,
    buttonHeight: Dp = 36.dp,
    spacing: Dp = 2.dp,
    outerRadius: Dp = 18.dp,
    innerRadius: Dp = 4.dp,
    accentLast: Boolean = true,
    hazeState: HazeState? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val isAccented = accentLast && index == items.lastIndex && items.size > 1
            val defaultContainer =
                if (isAccented) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            val defaultContent =
                if (isAccented) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }

            val resolvedContainer = item.containerColor ?: defaultContainer
            val resolvedContent = item.contentColor ?: defaultContent
            val shape =
                connectedButtonShape(
                    index = index,
                    count = items.size,
                    outerRadius = outerRadius,
                    innerRadius = innerRadius,
                )
            val blurStyle =
                if (hazeState != null) {
                    remember(resolvedContainer) {
                        HazeBlurStyle {
                            blurRadius(18.dp)
                            backgroundColor(resolvedContainer)
                            colorEffects(
                                listOf(HazeColorEffect.tint(resolvedContainer.copy(alpha = 0.65f))),
                            )
                        }
                    }
                } else {
                    null
                }
            val surfaceColor = if (hazeState != null) Color.Transparent else resolvedContainer
            val innerBoxModifier =
                if (hazeState != null && blurStyle != null) {
                    Modifier.fillMaxSize()
                        .clip(shape)
                        .hazeBlur(input = HazeInput.Sources(hazeState), style = blurStyle)
                } else {
                    Modifier.fillMaxSize()
                }

            Surface(
                shape = shape,
                color = surfaceColor,
                contentColor = resolvedContent,
                border = item.border,
                modifier =
                    Modifier.weight(1f)
                        .height(buttonHeight)
                        .clip(shape)
                        .combinedClickable(
                            enabled = item.enabled,
                            onClick = item.onClick,
                            onLongClick = item.onLongClick,
                        ),
            ) {
                Box(modifier = innerBoxModifier, contentAlignment = Alignment.Center) {
                    item.content()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ConnectedSelectionRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val reducedMotion = rememberReducedMotion()
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val minimumWidth =
            72.dp * (labels.size * maxOf(1f, LocalDensity.current.fontScale)) +
                2.dp * (labels.size - 1)
        Row(
            modifier =
                Modifier.horizontalScroll(rememberScrollState())
                    .width(maxOf(maxWidth, minimumWidth))
                    .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEachIndexed { index, label ->
                val selected = selectedIndex == index
                val container by
                    animateColorAsState(
                        targetValue =
                            if (selected) colors.secondaryContainer else colors.surfaceContainer,
                        animationSpec =
                            if (reducedMotion) snap()
                            else MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "selection container",
                    )
                val content by
                    animateColorAsState(
                        targetValue =
                            if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                        animationSpec =
                            if (reducedMotion) snap()
                            else MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "selection content",
                    )
                Surface(
                    selected = selected,
                    onClick = { onSelected(index) },
                    enabled = enabled,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = if (selected) CircleShape else connectedButtonShape(index, labels.size),
                    color = container,
                    contentColor = content,
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
