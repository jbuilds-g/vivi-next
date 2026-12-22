/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.vivi.ui.screens.Screens
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

internal fun isRouteSelected(currentRoute: String?, screenRoute: String): Boolean =
    currentRoute == screenRoute || currentRoute?.startsWith("$screenRoute/") == true

internal fun shouldUseNavigationRail(width: Dp, height: Dp): Boolean =
    width >= 840.dp || (width >= 600.dp && height < width)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppNavigationRail(
    navigationItems: List<Screens>,
    currentRoute: String?,
    onItemClick: (Screens, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    pureBlack: Boolean = false,
    slimNav: Boolean = false,
    onSearchLongClick: (() -> Unit)? = null,
) {
    val containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer
    val haptics = LocalHapticFeedback.current
    val viewConfiguration = LocalViewConfiguration.current

    androidx.compose.material3.Surface(
        modifier = modifier,
        color = containerColor,
    ) {
        WideNavigationRail {
            navigationItems.forEach { screen ->
                val isSelected =
                    remember(currentRoute, screen.route) {
                        isRouteSelected(currentRoute, screen.route)
                    }
                val iconRes =
                    remember(isSelected, screen) {
                        if (isSelected) screen.iconIdActive else screen.iconIdInactive
                    }

                val isSearchItem = screen == Screens.Search && onSearchLongClick != null
                val interactionSource = remember { MutableInteractionSource() }
                var isLongClick by remember { mutableStateOf(false) }

                // Long press detection using InteractionSource
                if (isSearchItem) {
                    val currentOnSearchLongClick by rememberUpdatedState(onSearchLongClick)
                    LaunchedEffect(interactionSource) {
                        interactionSource.interactions.collectLatest { interaction ->
                            when (interaction) {
                                is PressInteraction.Press -> {
                                    isLongClick = false
                                    delay(viewConfiguration.longPressTimeoutMillis)
                                    isLongClick = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnSearchLongClick?.invoke()
                                }
                                is PressInteraction.Release -> Unit
                                is PressInteraction.Cancel -> {
                                    isLongClick = false
                                }
                            }
                        }
                    }
                }

                WideNavigationRailItem(
                    railExpanded = false,
                    selected = isSelected,
                    onClick = {
                        if (!isLongClick) {
                            onItemClick(screen, isSelected)
                        }
                        isLongClick = false
                    },
                    interactionSource = interactionSource,
                    icon = {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = stringResource(screen.titleId),
                        )
                    },
                    label =
                        if (!slimNav) {
                            {
                                Text(
                                    text = stringResource(screen.titleId),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppNavigationBar(
    navigationItems: List<Screens>,
    currentRoute: String?,
    onItemClick: (Screens, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    pureBlack: Boolean = false,
    slimNav: Boolean = false,
    onSearchLongClick: (() -> Unit)? = null,
    floatingNav: Boolean = false,
    bottomInset: Dp = 0.dp,
    hazeState: HazeState? = null,
) {
    if (floatingNav) {
        FloatingNavigationBar(
            navigationItems = navigationItems,
            currentRoute = currentRoute,
            onItemClick = onItemClick,
            modifier = modifier,
            pureBlack = pureBlack,
            onSearchLongClick = onSearchLongClick,
            bottomInset = bottomInset,
            hazeState = hazeState,
        )
    } else {
        val baseContainerColor =
            if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer
        val contentColor =
            if (pureBlack) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        val containerColor = if (hazeState != null) Color.Transparent else baseContainerColor
        val navModifier =
            if (hazeState != null) {
                val blurStyle =
                    remember(baseContainerColor) {
                        HazeBlurStyle {
                            blurRadius(18.dp)
                            backgroundColor(baseContainerColor)
                            colorEffects(
                                listOf(
                                    HazeColorEffect.tint(baseContainerColor.copy(alpha = 0.65f)),
                                ),
                            )
                        }
                    }
                modifier.hazeBlur(
                    input = HazeInput.Sources(hazeState),
                    style = blurStyle,
                )
            } else {
                modifier
            }
        val haptics = LocalHapticFeedback.current
        val viewConfiguration = LocalViewConfiguration.current

        ShortNavigationBar(
            modifier = navModifier,
            containerColor = containerColor,
            contentColor = contentColor,
        ) {
            navigationItems.forEach { screen ->
                val isSelected =
                    remember(currentRoute, screen.route) {
                        isRouteSelected(currentRoute, screen.route)
                    }
                val iconRes =
                    remember(isSelected, screen) {
                        if (isSelected) screen.iconIdActive else screen.iconIdInactive
                    }

                val isSearchItem = screen == Screens.Search && onSearchLongClick != null
                val interactionSource = remember { MutableInteractionSource() }
                var isLongClick by remember { mutableStateOf(false) }

                // Long press detection using InteractionSource
                if (isSearchItem) {
                    val currentOnSearchLongClick by rememberUpdatedState(onSearchLongClick)
                    LaunchedEffect(interactionSource) {
                        interactionSource.interactions.collectLatest { interaction ->
                            when (interaction) {
                                is PressInteraction.Press -> {
                                    isLongClick = false
                                    delay(viewConfiguration.longPressTimeoutMillis)
                                    isLongClick = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnSearchLongClick?.invoke()
                                }
                                is PressInteraction.Release -> Unit
                                is PressInteraction.Cancel -> {
                                    isLongClick = false
                                }
                            }
                        }
                    }
                }

                ShortNavigationBarItem(
                    selected = isSelected,
                    onClick = {
                        if (!isLongClick) {
                            onItemClick(screen, isSelected)
                        }
                        isLongClick = false
                    },
                    interactionSource = interactionSource,
                    icon = {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = stringResource(screen.titleId),
                        )
                    },
                    label =
                        if (!slimNav) {
                            {
                                Text(
                                    text = stringResource(screen.titleId),
                                    style =
                                        if (isSelected)
                                            MaterialTheme.typography.labelMediumEmphasized
                                        else MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else null,
                )
            }
        }
    }
}
