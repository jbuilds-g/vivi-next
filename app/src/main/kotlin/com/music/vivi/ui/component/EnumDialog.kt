/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.music.vivi.ui.theme.rememberReducedMotion

private val PickerOuterRadius = 16.dp
private val PickerInnerRadius = 4.dp
private val PickerItemGap = 2.dp

@Composable
fun <T> EnumDialog(
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
    title: String,
    current: T,
    values: List<T>,
    valueText: @Composable (T) -> String,
    valueDescription: (@Composable (T) -> String)? = null,
) {
    val reducedMotion = rememberReducedMotion()
    val spatialSpec =
        if (reducedMotion) snap<androidx.compose.ui.unit.Dp>()
        else spring(dampingRatio = 0.6f, stiffness = 800f)
    val effectsSpec =
        if (reducedMotion) snap<androidx.compose.ui.graphics.Color>()
        else spring(dampingRatio = 1.0f, stiffness = 3800f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.padding(24.dp).fillMaxWidth().widthIn(min = 280.dp, max = 560.dp),
            shape = AlertDialogDefaults.shape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(16.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(PickerItemGap),
                ) {
                    itemsIndexed(values) { index, value ->
                        val selected = value == current
                        val isFirst = index == 0
                        val isLast = index == values.lastIndex

                        val targetTopRadius =
                            if (selected || isFirst) PickerOuterRadius else PickerInnerRadius
                        val targetBottomRadius =
                            if (selected || isLast) PickerOuterRadius else PickerInnerRadius

                        val topRadius by
                            animateDpAsState(
                                targetValue = targetTopRadius,
                                animationSpec = spatialSpec,
                                label = "picker_top_radius",
                            )
                        val bottomRadius by
                            animateDpAsState(
                                targetValue = targetBottomRadius,
                                animationSpec = spatialSpec,
                                label = "picker_bottom_radius",
                            )
                        val containerColor by
                            animateColorAsState(
                                targetValue =
                                    if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                animationSpec = effectsSpec,
                                label = "picker_container_color",
                            )
                        val titleColor by
                            animateColorAsState(
                                targetValue =
                                    if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                animationSpec = effectsSpec,
                                label = "picker_title_color",
                            )
                        val descriptionColor by
                            animateColorAsState(
                                targetValue =
                                    if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(
                                            alpha = 0.85f,
                                        )
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                animationSpec = effectsSpec,
                                label = "picker_desc_color",
                            )

                        val shape =
                            RoundedCornerShape(
                                topStart = topRadius,
                                topEnd = topRadius,
                                bottomStart = bottomRadius,
                                bottomEnd = bottomRadius,
                            )
                        val description = valueDescription?.invoke(value)

                        Surface(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .clip(shape)
                                    .selectable(
                                        selected = selected,
                                        onClick = { onSelect(value) },
                                        role = Role.RadioButton,
                                    ),
                            shape = shape,
                            color = containerColor,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .heightIn(min = if (description != null) 72.dp else 56.dp)
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = null,
                                    colors =
                                        RadioButtonDefaults.colors(
                                            selectedColor =
                                                MaterialTheme.colorScheme.onPrimaryContainer,
                                            unselectedColor =
                                                MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                )

                                Column(
                                    modifier = Modifier.padding(start = 12.dp).weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = valueText(value),
                                        style =
                                            MaterialTheme.typography.titleMedium.copy(
                                                fontWeight =
                                                    if (selected) FontWeight.Bold
                                                    else FontWeight.Medium,
                                            ),
                                        color = titleColor,
                                    )
                                    if (description != null) {
                                        Text(
                                            text = description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = descriptionColor,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = stringResource(android.R.string.cancel))
                    }
                }
            }
        }
    }
}
