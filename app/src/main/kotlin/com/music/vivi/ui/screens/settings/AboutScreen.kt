/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.vivi.BuildConfig
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.R
import com.music.vivi.constants.SetupWizardCompletedKey
import com.music.vivi.ui.component.ExpressiveSettingGroup
import com.music.vivi.ui.component.IconButton
import com.music.vivi.ui.component.Material3SettingsItem
import com.music.vivi.ui.utils.backToMain
import com.music.vivi.ui.utils.safeOpenUri
import com.music.vivi.utils.rememberPreference
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(navController: NavController, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val (_, setSetupCompleted) = rememberPreference(SetupWizardCompletedKey, defaultValue = true)
    val installedDate =
        remember(context) {
            val installedAt =
                context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
            DateFormat.getDateInstance().format(Date(installedAt))
        }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.about)) },
                navigationIcon = {
                    IconButton(
                        onClick = { onBack?.invoke() ?: navController.navigateUp() },
                        onLongClick = navController::backToMain,
                    ) {
                        Icon(
                            painterResource(R.drawable.arrow_back),
                            stringResource(R.string.settings_navigate_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                        ),
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier.size(60.dp).padding(10.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        stringResource(R.string.fork_about_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            ExpressiveSettingGroup(
                itemMinHeight = 64.dp,
                items =
                    listOf(
                        Material3SettingsItem(
                            leadingContent = { DeveloperAvatar("vivizzz007") },
                            title = {
                                Text(stringResource(R.string.fork_about_upstream_developer))
                            },
                            description = {
                                Text(stringResource(R.string.vivin_original_developer_name))
                            },
                            onClick = {
                                uriHandler.safeOpenUri(context, "https://github.com/vivizzz007")
                            },
                            isExternalLink = true,
                        ),
                        Material3SettingsItem(
                            leadingContent = { DeveloperAvatar("jbuilds-g") },
                            title = { Text(stringResource(R.string.fork_about_developer)) },
                            description = { Text("jbuilds-g") },
                            onClick = {
                                uriHandler.safeOpenUri(context, "https://github.com/jbuilds-g")
                            },
                            isExternalLink = true,
                        ),
                    ),
            )
            ExpressiveSettingGroup(
                itemMinHeight = 64.dp,
                items =
                    listOf(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.github),
                            title = { Text(stringResource(R.string.view_source_code)) },
                            searchKey = R.string.view_source_code,
                            onClick = {
                                uriHandler.safeOpenUri(
                                    context,
                                    "https://github.com/jbuilds-g/vivi-music",
                                )
                            },
                            isExternalLink = true,
                        ),
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.bug_report),
                            title = { Text(stringResource(R.string.fork_about_report_issue)) },
                            searchKey = R.string.fork_about_report_issue,
                            onClick = {
                                uriHandler.safeOpenUri(
                                    context,
                                    "https://github.com/jbuilds-g/vivi-music/issues",
                                )
                            },
                            isExternalLink = true,
                        ),
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.license_vivi),
                            title = { Text(stringResource(R.string.license)) },
                            searchKey = R.string.license,
                            onClick = {
                                uriHandler.safeOpenUri(
                                    context,
                                    "https://github.com/jbuilds-g/vivi-music/blob/main/LICENSE",
                                )
                            },
                            isExternalLink = true,
                        ),
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.font_license),
                            title = { Text(stringResource(R.string.fork_about_font_license)) },
                            searchKey = R.string.fork_about_font_license,
                            onClick = {
                                uriHandler.safeOpenUri(
                                    context,
                                    "https://github.com/jbuilds-g/vivi-music/blob/main/app/src/main/assets/licenses/google_sans_flex_license.txt",
                                )
                            },
                            isExternalLink = true,
                        ),
                    ),
            )
            ExpressiveSettingGroup(
                itemMinHeight = 64.dp,
                items =
                    listOf(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.calendar_today),
                            title = { Text(stringResource(R.string.installed_date_title)) },
                            searchKey = R.string.installed_date_title,
                            trailingContent = { Text(installedDate) },
                        ),
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.label),
                            title = { Text(stringResource(R.string.version_code)) },
                            searchKey = R.string.version_code,
                            trailingContent = { Text(BuildConfig.VERSION_CODE.toString()) },
                        ),
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.replay),
                            title = { Text(stringResource(R.string.relaunch_setup_wizard)) },
                            searchKey = R.string.relaunch_setup_wizard,
                            onClick = { setSetupCompleted(false) },
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun DeveloperAvatar(username: String) {
    var loaded by remember(username) { mutableStateOf(false) }
    Surface(
        modifier = Modifier.size(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (!loaded) {
                Icon(
                    painterResource(R.drawable.person),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
            AsyncImage(
                model = "https://github.com/$username.png?size=160",
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                onSuccess = { loaded = true },
                onError = { loaded = false },
            )
        }
    }
}
