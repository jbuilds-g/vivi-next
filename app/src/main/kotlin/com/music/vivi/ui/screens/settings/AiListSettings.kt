package com.music.vivi.ui.screens.settings

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.music.vivi.R
import com.music.vivi.constants.AiListKey
import com.music.vivi.constants.AiWarningsKey
import com.music.vivi.ui.component.ExpressiveSettingGroup
import com.music.vivi.ui.component.Material3SettingsItem
import com.music.vivi.ui.component.ModernSwitch
import com.music.vivi.ui.utils.safeOpenUri
import com.music.vivi.utils.AiLists
import com.music.vivi.utils.rememberPreference
import java.text.DateFormat
import java.util.Date

@Composable
internal fun AiListSettings() {
    val (enabled, setEnabled) = rememberPreference(AiListKey, false)
    val (warnings, setWarnings) = rememberPreference(AiWarningsKey, false)
    val status by AiLists.status.collectAsState()
    val filteredCount by AiLists.filteredCount.collectAsState()
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    ExpressiveSettingGroup(
        title = stringResource(R.string.ai_section),
        items =
            listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.block),
                    title = { Text(stringResource(R.string.ai_block)) },
                    description = { Text(stringResource(R.string.ai_block_desc)) },
                    searchKey = R.string.ai_block,
                    trailingContent = { AiSwitch(enabled, setEnabled) },
                    onClick = { setEnabled(!enabled) },
                ),
                Material3SettingsItem(
                    enabled = enabled,
                    icon = painterResource(R.drawable.warning),
                    title = { Text(stringResource(R.string.ai_warnings)) },
                    description = { Text(stringResource(R.string.ai_warnings_desc)) },
                    trailingContent = { AiSwitch(warnings, setWarnings) },
                    onClick = { setWarnings(!warnings) },
                ),
                Material3SettingsItem(
                    enabled = enabled,
                    icon = painterResource(R.drawable.refresh),
                    title = { Text(stringResource(R.string.ai_refresh)) },
                    description = {
                        val details =
                            when {
                                status.loading -> stringResource(R.string.ai_loading)
                                status.count == 0 -> stringResource(R.string.ai_unavailable)
                                else ->
                                    stringResource(
                                        R.string.ai_status,
                                        status.count,
                                        DateFormat.getDateTimeInstance()
                                            .format(Date(status.updated)),
                                    )
                            }
                        Text(
                            if (status.failed && status.count > 0)
                                details + "\n" + stringResource(R.string.ai_cached)
                            else details,
                        )
                    },
                    onClick = { AiLists.refresh() },
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.warning),
                    title = { Text(stringResource(R.string.ai_stats)) },
                    description = {
                        val lastSync =
                            if (status.updated > 0) {
                                DateFormat.getDateTimeInstance().format(Date(status.updated))
                            } else {
                                stringResource(R.string.ai_stats_never)
                            }
                        Text(
                            stringResource(
                                R.string.ai_stats_desc,
                                status.blockCount,
                                status.warnCount,
                                lastSync,
                                filteredCount,
                            ),
                        )
                    },
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.web_link),
                    title = { Text(stringResource(R.string.ai_source)) },
                    description = { Text(stringResource(R.string.ai_source_desc)) },
                    isExternalLink = true,
                    onClick = { uri.safeOpenUri(context, "https://aisloplist.com/") },
                ),
            ),
    )
}

@Composable
private fun AiSwitch(checked: Boolean, change: (Boolean) -> Unit) {
    ModernSwitch(
        checked = checked,
        onCheckedChange = change,
    )
}
