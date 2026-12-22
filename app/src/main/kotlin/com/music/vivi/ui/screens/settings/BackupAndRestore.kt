/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.R
import com.music.vivi.db.entities.Song
import com.music.vivi.ui.component.ExpressiveSettingGroup
import com.music.vivi.ui.component.IconButton
import com.music.vivi.ui.component.Material3SettingsItem
import com.music.vivi.ui.menu.AddToPlaylistDialogOnline
import com.music.vivi.ui.menu.CsvColumnMappingDialog
import com.music.vivi.ui.menu.CsvImportProgressDialog
import com.music.vivi.ui.menu.LoadingScreen
import com.music.vivi.ui.utils.backToMain
import com.music.vivi.utils.BackupProtection
import com.music.vivi.utils.BackupSelection
import com.music.vivi.viewmodels.BackupRestoreViewModel
import com.music.vivi.viewmodels.ConvertedSongLog
import com.music.vivi.viewmodels.CsvImportState
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupAndRestore(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    viewModel: BackupRestoreViewModel = hiltViewModel(),
) {
    var importedTitle by remember { mutableStateOf("") }
    val importedSongs = remember { mutableStateListOf<Song>() }
    var showChoosePlaylistDialogOnline by rememberSaveable {
        mutableStateOf(false)
    }

    var isProgressStarted by rememberSaveable {
        mutableStateOf(false)
    }

    var progressPercentage by rememberSaveable {
        mutableIntStateOf(0)
    }

    // CSV column mapping state
    var csvImportState by remember { mutableStateOf<CsvImportState?>(null) }
    var showCsvColumnMapping by rememberSaveable { mutableStateOf(false) }
    var showCsvImportProgress by rememberSaveable { mutableStateOf(false) }
    var csvImportProgress by rememberSaveable { mutableIntStateOf(0) }
    val csvRecentLogs = remember { mutableStateListOf<ConvertedSongLog>() }
    var pendingCsvUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showBackupOptions by rememberSaveable { mutableStateOf(false) }

    val backupLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream"),
        ) { uri ->
            if (uri != null) {
                viewModel.backup(context, uri)
            } else {
                viewModel.clearPendingBackup()
            }
        }
    val restoreLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                viewModel.restore(context, uri)
            }
        }
    val importPlaylistFromCsv =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            pendingCsvUri = uri
            val previewState = viewModel.previewCsvFile(context, uri)
            csvImportState = previewState
            showCsvColumnMapping = true
        }
    val importM3uLauncherOnline =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val result = viewModel.loadM3UOnline(context, uri)
            importedSongs.clear()
            importedSongs.addAll(result)

            if (importedSongs.isNotEmpty()) {
                showChoosePlaylistDialogOnline = true
            }
        }

    Column(
        Modifier.verticalScroll(rememberScrollState())
            .windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                ),
            )
            .padding(horizontal = 16.dp),
    ) {
        Spacer(
            Modifier.windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Top,
                ),
            ),
        )

        Text(
            text = stringResource(R.string.backup_restore),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 16.dp),
        )

        ExpressiveSettingGroup(
            title = stringResource(R.string.backup_restore),
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.autobackup_settings)) },
                        searchKey = R.string.autobackup_settings,
                        icon = painterResource(R.drawable.database_upload),
                        onClick = {
                            navController.navigate("settings/backup_restore/autobackup")
                        },
                    ),
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.action_backup)) },
                        description = { Text(stringResource(R.string.vivin_backup_scope)) },
                        searchKey = R.string.action_backup,
                        icon = painterResource(R.drawable.backup),
                        onClick = { showBackupOptions = true },
                    ),
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.action_restore)) },
                        description = { Text(stringResource(R.string.vivin_restore_scope)) },
                        searchKey = R.string.action_restore,
                        icon = painterResource(R.drawable.restore),
                        onClick = {
                            restoreLauncher.launch(
                                arrayOf(
                                    "application/octet-stream",
                                    "application/zip",
                                    "application/x-zip-compressed",
                                ),
                            )
                        },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        ExpressiveSettingGroup(
            title = stringResource(R.string.others),
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.import_online)) },
                        searchKey = R.string.import_online,
                        icon = painterResource(R.drawable.playlist_import_online),
                        onClick = {
                            importM3uLauncherOnline.launch(arrayOf("audio/*"))
                        },
                    ),
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.import_csv)) },
                        searchKey = R.string.import_csv,
                        icon = painterResource(R.drawable.playlist_import_csv),
                        onClick = {
                            importPlaylistFromCsv.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/csv",
                                    "text/plain",
                                ),
                            )
                        },
                    ),
                ),
        )
    }

    TopAppBar(
        title = {},
        navigationIcon = {
            IconButton(
                onClick = navController::navigateUp,
                onLongClick = navController::backToMain,
            ) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = null,
                )
            }
        },
    )

    if (showBackupOptions) {
        BackupOptionsDialog(
            onDismiss = { showBackupOptions = false },
            onConfirm = { selection, password ->
                viewModel.prepareBackup(selection, password)
                showBackupOptions = false
                val timestamp =
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                backupLauncher.launch("${context.getString(R.string.app_name)}_$timestamp.backup")
            },
        )
    }

    RestoreBackupPasswordDialog(viewModel)

    AddToPlaylistDialogOnline(
        isVisible = showChoosePlaylistDialogOnline,
        allowSyncing = false,
        initialTextFieldValue = importedTitle,
        songs = importedSongs,
        onDismiss = { showChoosePlaylistDialogOnline = false },
        onProgressStart = { newVal -> isProgressStarted = newVal },
        onPercentageChange = { newPercentage -> progressPercentage = newPercentage },
    )

    LaunchedEffect(progressPercentage, isProgressStarted) {
        if (isProgressStarted && progressPercentage == 99) {
            delay(10000)
            if (progressPercentage == 99) {
                isProgressStarted = false
                progressPercentage = 0
            }
        }
    }

    LoadingScreen(
        isVisible = isProgressStarted,
        value = progressPercentage,
    )

    // CSV column mapping dialog
    csvImportState?.let { state ->
        CsvColumnMappingDialog(
            isVisible = showCsvColumnMapping,
            csvState = state,
            onDismiss = {
                showCsvColumnMapping = false
                csvImportState = null
            },
            onConfirm = { mappingState ->
                showCsvColumnMapping = false
                csvImportState = mappingState
                pendingCsvUri?.let { uri ->
                    showCsvImportProgress = true
                    coroutineScope.launch(Dispatchers.Default) {
                        val result =
                            viewModel.importPlaylistFromCsv(
                                context,
                                uri,
                                mappingState,
                                onProgress = { progress ->
                                    csvImportProgress = progress
                                },
                                onLogUpdate = { logs ->
                                    csvRecentLogs.clear()
                                    csvRecentLogs.addAll(logs)
                                },
                            )
                        importedSongs.clear()
                        importedSongs.addAll(result)
                        if (result.isNotEmpty()) {
                            showCsvImportProgress = false
                            csvImportProgress = 0
                            csvRecentLogs.clear()
                            showChoosePlaylistDialogOnline = true
                        }
                    }
                }
            },
        )
    }

    // CSV import progress dialog
    CsvImportProgressDialog(
        isVisible = showCsvImportProgress,
        progress = csvImportProgress,
        recentLogs = csvRecentLogs.toList(),
        onDismiss = {
            // Cannot dismiss while importing
        },
    )
}

@Composable
private fun BackupOptionsDialog(
    onDismiss: () -> Unit,
    onConfirm: (BackupSelection, String) -> Unit,
) {
    var selection by remember { mutableStateOf(BackupSelection()) }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val passwordValid =
        password.length >= BackupProtection.MIN_PASSWORD_LENGTH &&
            password.isNotBlank() &&
            password == confirmation
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vivin_backup_contents)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                BackupChoice(
                    stringResource(R.string.vivin_backup_library_history),
                    selection.library,
                ) {
                    selection = selection.copy(library = it)
                }
                BackupChoice(stringResource(R.string.vivin_backup_settings), selection.settings) {
                    selection = selection.copy(settings = it)
                }
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(Modifier.padding(8.dp)) {
                        BackupChoice(
                            stringResource(R.string.vivin_backup_logins),
                            selection.logins,
                        ) {
                            selection = selection.copy(logins = it)
                        }
                        BackupChoice(
                            stringResource(R.string.vivin_backup_api_keys),
                            selection.apiKeys,
                        ) {
                            selection = selection.copy(apiKeys = it)
                        }
                        Text(
                            stringResource(R.string.vivin_backup_sensitive_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                if (selection.sensitive) {
                    Spacer(Modifier.height(12.dp))
                    BackupPasswordField(
                        password,
                        { password = it },
                        stringResource(R.string.password),
                    )
                    Spacer(Modifier.height(8.dp))
                    BackupPasswordField(
                        confirmation,
                        { confirmation = it },
                        stringResource(R.string.vivin_backup_confirm_password),
                    )
                    Text(
                        stringResource(
                            R.string.vivin_backup_password_requirements,
                            BackupProtection.MIN_PASSWORD_LENGTH,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selection.hasContent && (!selection.sensitive || passwordValid),
                onClick = { onConfirm(selection, password) },
            ) {
                Text(stringResource(R.string.next))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
        properties =
            DialogProperties(
                securePolicy =
                    if (selection.sensitive) SecureFlagPolicy.SecureOn
                    else SecureFlagPolicy.Inherit,
            ),
    )
}

@Composable
private fun BackupChoice(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(end = 8.dp),
        )
    }
}

@Composable
private fun BackupPasswordField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun RestoreBackupPasswordDialog(viewModel: BackupRestoreViewModel) {
    val context = LocalContext.current
    val request by viewModel.restorePasswordRequest.collectAsState()
    if (request != null) {
        var password by remember(request) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = viewModel::dismissRestorePassword,
            title = { Text(stringResource(R.string.vivin_backup_unlock)) },
            text = {
                Column {
                    Text(
                        stringResource(
                            if (request?.incorrect == true) R.string.vivin_backup_wrong_password
                            else R.string.vivin_backup_unlock_hint,
                        ),
                    )
                    Spacer(Modifier.height(12.dp))
                    BackupPasswordField(
                        password,
                        { password = it },
                        stringResource(R.string.password),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = password.isNotBlank(),
                    onClick = { viewModel.unlockRestore(context, password) },
                ) {
                    Text(stringResource(R.string.action_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRestorePassword) {
                    Text(stringResource(R.string.cancel))
                }
            },
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        )
    }
}
