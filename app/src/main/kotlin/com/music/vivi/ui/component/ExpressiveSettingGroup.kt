/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.vivi.R
import com.music.vivi.ui.screens.settings.pendingSettingHighlightRes
import com.music.vivi.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay

internal fun settingsItemShape(index: Int, count: Int): RoundedCornerShape {
    val top = if (index == 0) 28.dp else 8.dp
    val bottom = if (index == count - 1) 28.dp else 8.dp
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomStart = bottom,
        bottomEnd = bottom,
    )
}

@Composable
fun ExpressiveSettingGroup(
    title: String? = null,
    items: List<Material3SettingsItem>,
    modifier: Modifier = Modifier,
    itemMinHeight: Dp? = null,
    showNavigationArrows: Boolean = false,
) {
    val visibleItems = items.filter { it.enabled }
    if (visibleItems.isEmpty()) return
    val reducedMotion = rememberReducedMotion()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        title?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier.padding(start = 8.dp, bottom = 4.dp, top = 8.dp).semantics {
                        heading()
                    },
            )
        }
        visibleItems.forEachIndexed { index, item ->
            val shape = settingsItemShape(index, visibleItems.size)
            val bringIntoViewRequester = remember(item.searchKey) { BringIntoViewRequester() }
            val isSearchHighlighted =
                item.searchKey != null && item.searchKey == pendingSettingHighlightRes
            var pulseOn by remember(item.searchKey) { mutableStateOf(false) }
            LaunchedEffect(item.searchKey, isSearchHighlighted, reducedMotion) {
                if (isSearchHighlighted) {
                    delay(150)
                    bringIntoViewRequester.bringIntoView()
                    repeat(if (reducedMotion) 1 else 2) {
                        pulseOn = true
                        delay(300)
                        pulseOn = false
                        delay(200)
                    }
                    if (pendingSettingHighlightRes == item.searchKey) {
                        pendingSettingHighlightRes = null
                    }
                } else {
                    pulseOn = false
                }
            }
            Surface(
                modifier =
                    Modifier.fillMaxWidth()
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .animateContentSize(),
                shape = shape,
                color =
                    animateColorAsState(
                            targetValue =
                                if (pulseOn) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                            animationSpec =
                                if (reducedMotion) snap()
                                else MaterialTheme.motionScheme.defaultEffectsSpec<Color>(),
                            label = "settingSearchHighlight",
                        )
                        .value,
            ) {
                ListItem(
                    modifier =
                        Modifier.heightIn(min = itemMinHeight ?: 76.dp)
                            .clickable(
                                enabled = item.enabled && item.onClick != null,
                                role = if (item.onClick != null) Role.Button else null,
                                onClick = { item.onClick?.invoke() },
                            ),
                    leadingContent =
                        item.leadingContent
                            ?: item.icon?.let { icon ->
                                {
                                    if (item.tintIcon) {
                                        Surface(
                                            modifier = Modifier.size(40.dp),
                                            shape = CircleShape,
                                            color =
                                                if (item.enabled)
                                                    MaterialTheme.colorScheme.primaryContainer
                                                else
                                                    MaterialTheme.colorScheme
                                                        .surfaceContainerHighest,
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    painter = icon,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(22.dp),
                                                    tint =
                                                        if (item.enabled)
                                                            MaterialTheme.colorScheme
                                                                .onPrimaryContainer
                                                        else
                                                            MaterialTheme.colorScheme.onSurface
                                                                .copy(alpha = 0.38f),
                                                )
                                            }
                                        }
                                    } else {
                                        Image(
                                            painter = icon,
                                            contentDescription = null,
                                            modifier =
                                                Modifier.size(40.dp)
                                                    .clip(
                                                        item.iconShape ?: RoundedCornerShape(6.dp),
                                                    ),
                                            contentScale = ContentScale.Crop,
                                        )
                                    }
                                }
                            },
                    headlineContent = {
                        ProvideTextStyle(
                            MaterialTheme.typography.titleMedium.copy(
                                color =
                                    if (!item.enabled)
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                    else MaterialTheme.colorScheme.onSurface,
                            ),
                        ) {
                            item.title()
                        }
                    },
                    supportingContent =
                        item.description?.let { description ->
                            {
                                ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                                    description()
                                }
                            }
                        },
                    trailingContent =
                        item.trailingContent?.let { trailing ->
                            {
                                ProvideTextStyle(
                                    MaterialTheme.typography.bodyLarge.copy(
                                        color =
                                            if (!item.enabled)
                                                MaterialTheme.colorScheme.onSurface.copy(
                                                    alpha = 0.38f,
                                                )
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                ) {
                                    trailing()
                                }
                            }
                        }
                            ?: if (item.isExternalLink && item.onClick != null) {
                                {
                                    Icon(
                                        painter = painterResource(R.drawable.hyper_link),
                                        contentDescription = null,
                                        tint =
                                            if (!item.enabled)
                                                MaterialTheme.colorScheme.onSurface.copy(
                                                    alpha = 0.38f,
                                                )
                                            else
                                                MaterialTheme.colorScheme.primary.copy(
                                                    alpha = 0.7f,
                                                ),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            } else if (showNavigationArrows && item.onClick != null) {
                                {
                                    Icon(
                                        painter = painterResource(R.drawable.arrow_forward),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint =
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                                alpha = if (item.enabled) 1f else 0.38f,
                                            ),
                                    )
                                }
                            } else null,
                    colors =
                        ListItemDefaults.colors(
                            containerColor = Color.Transparent,
                        ),
                )
            }
        }
    }
}
