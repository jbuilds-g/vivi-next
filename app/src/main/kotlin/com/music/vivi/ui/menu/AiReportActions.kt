/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.menu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.vivi.R
import com.music.vivi.constants.AiReportNameKey
import com.music.vivi.ui.component.Material3MenuGroup
import com.music.vivi.ui.component.Material3MenuItemData
import com.music.vivi.ui.utils.safeOpenUri
import com.music.vivi.utils.AiSListReporter
import com.music.vivi.utils.rememberPreference
import kotlinx.coroutines.launch

/**
 * "Report as AI" menu action for a song (with [videoId] as evidence) or a channel (without a
 * video, where only the GitHub/Discord fallback can be offered because AiSList submissions
 * require a video link). Failures — including the AiSList API being unreachable or timing out —
 * keep the dialog open with friendly fallback buttons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiReportActions(
    videoId: String?,
    channelName: String,
    onDismiss: () -> Unit,
    pill: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }

    if (pill) {
        ExpressiveActionButton(
            icon = R.drawable.bug_report,
            label = stringResource(R.string.ai_report),
            modifier = modifier,
            onClick = { showDialog = true },
        )
    } else {
        Material3MenuGroup(
            expressive = true,
            items =
                listOf(
                    Material3MenuItemData(
                        title = { Text(stringResource(R.string.ai_report)) },
                        description = { Text(stringResource(R.string.ai_report_desc)) },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.bug_report),
                                contentDescription = null,
                            )
                        },
                        onClick = { showDialog = true },
                    ),
                ),
        )
    }

    if (showDialog) {
        AiReportDialog(
            videoId = videoId,
            channelName = channelName,
            onClose = { showDialog = false },
            onDone = {
                showDialog = false
                onDismiss()
            },
        )
    }
}

@Composable
internal fun AiReportDialog(
    videoId: String?,
    channelName: String,
    onClose: () -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val coroutineScope = rememberCoroutineScope()
    val (savedName, onSavedNameChange) = rememberPreference(AiReportNameKey, defaultValue = "")
    var name by remember(savedName) { mutableStateOf(savedName) }
    var sending by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<AiSListReporter.Result?>(null) }

    val resultMessage =
        when (result) {
            AiSListReporter.Result.SENT -> stringResource(R.string.ai_report_sent)
            AiSListReporter.Result.ALREADY_LISTED -> stringResource(R.string.ai_report_listed)
            AiSListReporter.Result.RATE_LIMITED -> stringResource(R.string.ai_report_rate)
            AiSListReporter.Result.REJECTED -> stringResource(R.string.ai_report_rejected)
            AiSListReporter.Result.NO_HANDLE -> stringResource(R.string.ai_report_no_handle)
            AiSListReporter.Result.UNREACHABLE -> stringResource(R.string.ai_report_unreachable)
            AiSListReporter.Result.FAILED -> stringResource(R.string.ai_report_failed)
            null -> null
        }
    val showFallback =
        videoId == null ||
            result == AiSListReporter.Result.UNREACHABLE ||
            result == AiSListReporter.Result.NO_HANDLE ||
            result == AiSListReporter.Result.FAILED

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.ai_report)) },
        text = {
            Column {
                Text(
                    if (videoId == null) {
                        stringResource(R.string.ai_report_channel_only, channelName)
                    } else {
                        stringResource(R.string.ai_report_explain, channelName)
                    },
                )
                if (videoId != null && result == null) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.ai_report_name)) },
                        supportingText = { Text(stringResource(R.string.ai_report_name_desc)) },
                        singleLine = true,
                    )
                }
                resultMessage?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it)
                }
                if (showFallback) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.ai_report_fallback))
                }
            }
        },
        confirmButton = {
            when {
                result != null ->
                    TextButton(onClick = onDone) { Text(stringResource(R.string.close)) }
                videoId != null ->
                    TextButton(
                        enabled = !sending && name.isNotBlank(),
                        onClick = {
                            sending = true
                            onSavedNameChange(name.trim())
                            coroutineScope.launch {
                                result = AiSListReporter.report(videoId, name.trim())
                                sending = false
                            }
                        },
                    ) {
                        Text(
                            stringResource(
                                if (sending) R.string.ai_report_sending else R.string.ai_report_send,
                            ),
                        )
                    }
                else ->
                    TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
            }
        },
        dismissButton = {
            Column {
                if (showFallback) {
                    TextButton(
                        onClick = {
                            uriHandler.safeOpenUri(context, AiSListReporter.GITHUB_ISSUES_URL)
                        },
                    ) {
                        Text(stringResource(R.string.ai_report_github))
                    }
                    TextButton(
                        onClick = { uriHandler.safeOpenUri(context, AiSListReporter.DISCORD_URL) },
                    ) {
                        Text(stringResource(R.string.ai_report_discord))
                    }
                }
                if (result == null) {
                    TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) }
                }
            }
        },
    )
}
