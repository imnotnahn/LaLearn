package com.example.learning.ui.progress

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.learning.AppContainer
import com.example.learning.BuildConfig
import com.example.learning.R
import com.example.learning.data.UserSettings
import com.example.learning.notifications.ReminderScheduler
import com.example.learning.ui.components.OtaUpdateDialog
import com.example.learning.ui.theme.ThemeMode
import com.example.learning.update.OtaCheckResult
import com.example.learning.update.ReleaseInfo
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onLanguageChanged: (String) -> Unit,
) {
    val settings by container.prefs.settingsFlow.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var showTimePicker by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

    val exportOkMsg = stringResource(R.string.backup_export_ok)
    val importOkMsg = stringResource(R.string.backup_import_ok)
    val upToDateMsg = stringResource(R.string.ota_up_to_date, BuildConfig.VERSION_NAME)

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = container.backupManager.exportBackup(uri)
                snackbar.showSnackbar(res.fold({ exportOkMsg }, { context.getString(R.string.backup_error, it.message.orEmpty()) }))
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = container.backupManager.importBackup(uri)
                snackbar.showSnackbar(res.fold({ importOkMsg }, { context.getString(R.string.backup_error, it.message.orEmpty()) }))
            }
        }
    }

    val exportReportsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = container.backupManager.exportFlaggedMeanings(uri)
                snackbar.showSnackbar(res.fold({ "$exportOkMsg ($it)" }, { context.getString(R.string.backup_error, it.message.orEmpty()) }))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
        ) {
            SectionHeader(stringResource(R.string.settings_daily_goal))
            FlowRow(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(20, 50, 100).forEach { xp ->
                    FilterChip(
                        selected = settings.dailyGoalXp == xp,
                        onClick = { scope.launch { container.prefs.setDailyGoalXp(xp) } },
                        label = { Text("$xp XP") },
                    )
                }
            }

            SectionHeader(stringResource(R.string.settings_new_per_day))
            FlowRow(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(5, 10, 15, 20).forEach { count ->
                    FilterChip(
                        selected = settings.newPerSession == count,
                        onClick = { scope.launch { container.prefs.setNewPerSession(count) } },
                        label = { Text("$count") },
                    )
                }
            }

            SectionHeader(stringResource(R.string.settings_theme))
            FlowRow(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    ThemeMode.SYSTEM to R.string.settings_theme_system,
                    ThemeMode.LIGHT to R.string.settings_theme_light,
                    ThemeMode.DARK to R.string.settings_theme_dark,
                ).forEach { (mode, res) ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { scope.launch { container.prefs.setThemeMode(mode) } },
                        label = { Text(stringResource(res)) },
                    )
                }
            }

            SectionHeader(stringResource(R.string.settings_language))
            FlowRow(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("vi" to R.string.settings_lang_vi, "en" to R.string.settings_lang_en).forEach { (code, res) ->
                    FilterChip(
                        selected = settings.appLanguage == code,
                        onClick = {
                            scope.launch {
                                container.prefs.setAppLanguage(code)
                                onLanguageChanged(code)
                            }
                        },
                        label = { Text(stringResource(res)) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SectionHeader(stringResource(R.string.settings_notifications))
            ListItem(
                modifier = Modifier.clickable { showTimePicker = true },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text(stringResource(R.string.settings_reminder_time)) },
                supportingContent = {
                    Text(
                        text = String.format("%02d:%02d", settings.reminderHour, settings.reminderMinute),
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                trailingContent = {
                    Switch(
                        checked = settings.reminderEnabled,
                        onCheckedChange = {
                            scope.launch {
                                container.prefs.setReminderEnabled(it)
                                ReminderScheduler.scheduleAll(context)
                            }
                        },
                    )
                },
            )
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text(stringResource(R.string.settings_streak_alert)) },
                trailingContent = {
                    Switch(
                        checked = settings.streakAlertEnabled,
                        onCheckedChange = {
                            scope.launch {
                                container.prefs.setStreakAlertEnabled(it)
                                ReminderScheduler.scheduleAll(context)
                            }
                        },
                    )
                },
            )
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text(stringResource(R.string.settings_weekly_summary)) },
                trailingContent = {
                    Switch(
                        checked = settings.weeklySummaryEnabled,
                        onCheckedChange = {
                            scope.launch {
                                container.prefs.setWeeklySummaryEnabled(it)
                                ReminderScheduler.scheduleAll(context)
                            }
                        },
                    )
                },
            )

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SectionHeader(stringResource(R.string.settings_backup_section))
            ListItem(
                modifier = Modifier.clickable { exportLauncher.launch("muc_trien_backup.json") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Rounded.Upload, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.settings_export_backup)) },
            )
            ListItem(
                modifier = Modifier.clickable { importLauncher.launch(arrayOf("application/json")) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Rounded.Download, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.settings_import_backup)) },
            )
            ListItem(
                modifier = Modifier.clickable { exportReportsLauncher.launch("flagged_meanings.csv") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.settings_export_reports)) },
            )

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SectionHeader(stringResource(R.string.ota_section_title))
            ListItem(
                modifier = Modifier.clickable(enabled = !checkingUpdate) {
                    checkingUpdate = true
                    scope.launch {
                        val res = container.otaUpdater.checkForUpdate()
                        checkingUpdate = false
                        when (res) {
                            is OtaCheckResult.UpdateAvailable -> availableRelease = res.release
                            OtaCheckResult.UpToDate -> snackbar.showSnackbar(upToDateMsg)
                            is OtaCheckResult.Error -> snackbar.showSnackbar(
                                context.getString(R.string.ota_check_error, res.message),
                            )
                        }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                headlineContent = {
                    Text(
                        stringResource(
                            if (checkingUpdate) R.string.ota_checking else R.string.ota_check_action,
                        ),
                    )
                },
                supportingContent = {
                    Text(
                        text = stringResource(R.string.ota_current_version, BuildConfig.VERSION_NAME),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
    }

    availableRelease?.let { rel ->
        OtaUpdateDialog(
            release = rel,
            updater = container.otaUpdater,
            onDismiss = { availableRelease = null },
        )
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = settings.reminderHour,
            initialMinute = settings.reminderMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.settings_reminder_time)) },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showTimePicker = false
                        scope.launch {
                            container.prefs.setReminderTime(pickerState.hour, pickerState.minute)
                            container.prefs.setReminderEnabled(true)
                            ReminderScheduler.scheduleAll(context)
                        }
                    },
                ) {
                    Text(stringResource(R.string.detail_save_note))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
    )
}
