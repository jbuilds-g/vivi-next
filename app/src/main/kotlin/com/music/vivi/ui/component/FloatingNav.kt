/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.vivi.ui.screens.Screens
import com.music.vivi.ui.theme.rememberReducedMotion
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

@Composable
internal fun FloatingNavigationBar(
    navigationItems: List<Screens>,
    currentRoute: String?,
    onItemClick: (Screens, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    pureBlack: Boolean = false,
    onSearchLongClick: (() -> Unit)? = null,
    bottomInset: Dp = 0.dp,
    hazeState: HazeState? = null,
) {
    if (navigationItems.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val container = if (pureBlack) Color.Black else colors.surfaceContainer
    val reducedMotion = rememberReducedMotion()
    val selectedScreen = navigationItems.firstOrNull { isRouteSelected(currentRoute, it.route) }
    val selectedLabel = selectedScreen?.let { stringResource(it.titleId) }
    val labelStyle = MaterialTheme.typography.labelLargeEmphasized
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val textWidth =
        if (selectedLabel == null) 0.dp
        else
            remember(selectedLabel, labelStyle, measurer, density) {
                with(density) {
                    measurer.measure(selectedLabel, labelStyle, maxLines = 1).size.width.toDp()
                }
            }
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(bottom = bottomInset + 4.dp, start = 12.dp, end = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(Modifier.widthIn(max = 420.dp)) {
            val padding = 6.dp
            val labelReserve = minOf(textWidth, 40.dp) + 6.dp
            val tabSize =
                ((maxWidth - padding * 2 - labelReserve) / navigationItems.size).coerceIn(
                    48.dp,
                    56.dp,
                )
            val iconsWidth = tabSize * navigationItems.size + padding * 2
            val gapCount = navigationItems.lastIndex
            val gap =
                if (gapCount > 0) {
                    ((maxWidth - iconsWidth - labelReserve) / gapCount).coerceIn(0.dp, 6.dp)
                } else 0.dp
            val availableLabel = (maxWidth - iconsWidth - gap * gapCount - 6.dp).coerceAtLeast(0.dp)
            val labelWidth = minOf(textWidth, availableLabel)
            val showLabel = labelWidth >= textWidth && textWidth > 0.dp
            val scrollTabs = iconsWidth > maxWidth

            Row(
                modifier =
                    Modifier.clip(CircleShape)
                        .then(navBackdrop(container, hazeState))
                        .border(1.dp, colors.outlineVariant.copy(alpha = 0.8f), CircleShape)
                        .padding(padding)
                        .horizontalScroll(rememberScrollState())
                        .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                navigationItems.forEach { screen ->
                    key(screen.route) {
                        val selected = screen == selectedScreen
                        SpringNavTab(
                            screen = screen,
                            selected = selected,
                            tabSize = tabSize,
                            labelWidth = if (selected && showLabel) labelWidth else 0.dp,
                            scrollTabs = scrollTabs,
                            reducedMotion = reducedMotion,
                            onClick = { onItemClick(screen, selected) },
                            onLongClick = onSearchLongClick.takeIf { screen == Screens.Search },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun navBackdrop(color: Color, hazeState: HazeState?): Modifier {
    if (hazeState == null) return Modifier.background(color)
    val style =
        remember(color) {
            HazeBlurStyle {
                blurRadius(18.dp)
                backgroundColor(color)
                colorEffects(listOf(HazeColorEffect.tint(color.copy(alpha = 0.7f))))
            }
        }
    return Modifier.hazeBlur(input = HazeInput.Sources(hazeState), style = style)
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpringNavTab(
    screen: Screens,
    selected: Boolean,
    tabSize: Dp,
    labelWidth: Dp,
    scrollTabs: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(screen.titleId)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(selected, scrollTabs) {
        if (selected && scrollTabs) bringIntoView.bringIntoView()
    }

    val expanded = labelWidth > 0.dp
    val width by
        animateDpAsState(
            targetValue = if (expanded) tabSize + 6.dp + labelWidth else tabSize,
            animationSpec =
                if (reducedMotion) snap() else MaterialTheme.motionScheme.defaultSpatialSpec<Dp>(),
            label = "bottomTabWidth",
        )
    val scale by
        animateFloatAsState(
            targetValue = if (pressed && !reducedMotion) 0.92f else 1f,
            animationSpec =
                if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec<Float>(),
            label = "bottomTabPress",
        )
    val container by
        animateColorAsState(
            targetValue = colors.secondaryContainer.copy(alpha = if (selected) 1f else 0f),
            animationSpec =
                if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec<Color>(),
            label = "bottomTabContainer",
        )
    val foreground = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant

    Box(
        modifier =
            Modifier.width(width.coerceAtLeast(tabSize))
                .height(54.dp)
                .bringIntoViewRequester(bringIntoView)
                .clip(CircleShape)
                .combinedClickable(
                    role = Role.Tab,
                    interactionSource = interactionSource,
                    indication = ripple(),
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .semantics {
                    this.selected = selected
                    contentDescription = label
                },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier =
                Modifier.matchParentSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .background(container, CircleShape)
                    .padding(horizontal = 12.dp)
                    .clearAndSetSemantics {},
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter =
                    painterResource(if (selected) screen.iconIdActive else screen.iconIdInactive),
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(24.dp),
            )
            if (expanded && width > tabSize + 10.dp) {
                Text(
                    text = label,
                    color = foreground,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}
