package com.mylife.ai.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.ai.AiProviderConfig
import com.mylife.ai.data.local.BackupPreview
import com.mylife.ai.ui.components.AmoledCard
import com.mylife.ai.ui.components.StatusPill
import com.mylife.ai.ui.theme.AmoledBlack
import com.mylife.ai.ui.theme.PurpleAccent
import com.mylife.ai.ui.theme.PurpleContainer
import com.mylife.ai.ui.theme.StatusError
import com.mylife.ai.ui.theme.StatusSuccess
import com.mylife.ai.ui.theme.StatusWarning
import com.mylife.ai.ui.theme.SurfaceBorder
import com.mylife.ai.ui.theme.SurfacePrimary
import com.mylife.ai.ui.theme.SurfaceSecondary
import com.mylife.ai.ui.theme.TextPrimary
import com.mylife.ai.ui.theme.TextSecondary
import com.mylife.ai.utils.DateTimeUtils
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val aiConfig by viewModel.aiConfig.collectAsStateWithLifecycle()

    var showSleepDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pendingRestorePair by remember { mutableStateOf<Pair<String, BackupPreview>?>(null) }

    // SAF Export JSON Launcher
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri != null && json != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open selected file for writing.")
            }.onSuccess {
                onShowMessage("Local JSON backup exported successfully.")
            }.onFailure { err ->
                onShowMessage(err.message ?: "Failed to write backup file.")
            }
        }
    }

    // SAF Restore JSON Launcher (Validates strictly before asking overwrite confirmation)
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Unable to read selected file.")
            }.onSuccess { rawJson ->
                viewModel.validateBackupJson(rawJson)
                    .onSuccess { preview ->
                        pendingRestorePair = rawJson to preview
                    }
                    .onFailure { err ->
                        onShowMessage("Invalid backup: ${err.message ?: "corrupted JSON"}")
                    }
            }.onFailure { err ->
                onShowMessage(err.message ?: "Failed to read backup file.")
            }
        }
    }

    Scaffold(
        containerColor = AmoledBlack,
        topBar = {
            TopAppBar(
                title = { Text("Settings & Privacy", color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfacePrimary)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // STUDY GOALS & CAPACITY
            item {
                AmoledCard {
                    SettingsCardTitle(Icons.Rounded.Psychology, "Study Goals & Daily Capacity")
                    Spacer(modifier = Modifier.height(10.dp))
                    StepperRow(
                        label = "Daily Study Goal",
                        valueText = DateTimeUtils.formatMinutes(settings.dailyStudyGoalMinutes),
                        onDecrease = { viewModel.adjustDailyGoalMinutes(-30) },
                        onIncrease = { viewModel.adjustDailyGoalMinutes(30) }
                    )
                    StepperRow(
                        label = "Daily Available Hours",
                        valueText = "${settings.dailyAvailableHours}h",
                        onDecrease = { viewModel.adjustDailyAvailableHours(-1) },
                        onIncrease = { viewModel.adjustDailyAvailableHours(1) }
                    )
                }
            }

            // SLEEP SCHEDULE (EDITABLE 12-HOUR)
            item {
                val (wakeH, wakeM) = DateTimeUtils.parseHourMinute(settings.wakeUpTime, 6, 0)
                val (sleepH, sleepM) = DateTimeUtils.parseHourMinute(settings.sleepTime, 23, 0)
                val wakeDisplay = DateTimeUtils.formatMillisAsTime(DateTimeUtils.todayTimeMillis(wakeH, wakeM))
                val sleepDisplay = DateTimeUtils.formatMillisAsTime(DateTimeUtils.todayTimeMillis(sleepH, sleepM))

                AmoledCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsCardTitle(Icons.Rounded.Bedtime, "Protected Sleep Schedule")
                        TextButton(onClick = { showSleepDialog = true }) {
                            Text("Edit", color = PurpleAccent)
                        }
                    }
                    Text(
                        text = "Wake: $wakeDisplay  •  Sleep: $sleepDisplay",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "The intelligent scheduler strictly protects this window and never auto-schedules inside sleep.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            // NOTIFICATION PREFERENCES
            item {
                AmoledCard {
                    SettingsCardTitle(Icons.Rounded.Notifications, "Reminder & Notification Preferences")
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleRow(
                        title = "Enable Pre-Session Reminders",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = viewModel::setNotificationsEnabled
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Notify Before Session Start:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15).forEach { mins ->
                            FilterChip(
                                selected = settings.preSessionReminderMinutes == mins,
                                onClick = { viewModel.setPreSessionReminderMinutes(mins) },
                                label = { Text("${mins} min before", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PurpleContainer,
                                    selectedLabelColor = PurpleAccent,
                                    containerColor = SurfaceSecondary,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    ToggleRow(
                        title = "Show Home Screen Greetings",
                        checked = settings.greetingsEnabled,
                        onCheckedChange = viewModel::setGreetingsEnabled
                    )
                }
            }

            // FOCUS MODE PREFERENCES
            item {
                AmoledCard {
                    SettingsCardTitle(Icons.Rounded.CenterFocusStrong, "Focus Mode Preferences")
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleRow(
                        title = "Silence Distracting Alerts During Focus",
                        checked = settings.focusSilenceNotifications,
                        onCheckedChange = viewModel::setFocusSilenceNotifications
                    )
                }
            }

            // THEME
            item {
                AmoledCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsCardTitle(Icons.Rounded.DarkMode, "Theme")
                        StatusPill(text = "Pure AMOLED Black")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "True #000000 AMOLED dark theme with #A855F7 accent across all screens.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            // HYBRID AI PROVIDER SETTINGS
            item {
                AmoledCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsCardTitle(Icons.Rounded.Psychology, "Hybrid AI Provider")
                        StatusPill(
                            text = if (aiConfig.cloudEnabled && aiConfig.hasApiKey) "Cloud Assist ON" else "100% Offline",
                            accentColor = if (aiConfig.cloudEnabled && aiConfig.hasApiKey) StatusSuccess else PurpleAccent
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Core scheduling, priority scoring, revisions & analytics always work 100% offline. Optional Cloud AI sends only minimal consented summaries and never hardcodes API keys.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showAiDialog = true }) {
                            Text("Configure Provider", color = PurpleAccent)
                        }
                        if (aiConfig.hasApiKey) {
                            TextButton(onClick = { viewModel.clearAiApiKey(onShowMessage) }) {
                                Text("Clear Key", color = StatusError)
                            }
                        }
                    }
                }
            }

            // LOCAL BACKUP & RESTORE
            item {
                AmoledCard {
                    SettingsCardTitle(Icons.Rounded.Backup, "Local Backup & Restore")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Export your complete study hierarchy, sessions, notes, revisions & settings as a documented JSON file, or restore a validated backup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.exportBackupJson(
                                    onReady = { json, suggestedName ->
                                        pendingExportJson = json
                                        exportBackupLauncher.launch(suggestedName)
                                    },
                                    onError = onShowMessage
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                        ) { Text("Export JSON") }

                        OutlinedButton(
                            onClick = {
                                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Restore JSON", color = TextPrimary) }
                    }
                }
            }

            // PRIVACY & DATA MANAGEMENT
            item {
                AmoledCard {
                    SettingsCardTitle(Icons.Rounded.Security, "Privacy & Local Storage")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• All data stays locally in Room SQLite (mylife_ai.db, v4).\n" +
                            "• Private notes are never exposed in notifications by default.\n" +
                            "• No mandatory cloud account, subscription, or analytics tracking.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            // RESET APPLICATION DATA (WITH DOUBLE CONFIRMATION)
            item {
                AmoledCard(borderColor = StatusError.copy(alpha = 0.45f)) {
                    SettingsCardTitle(Icons.Rounded.Storage, "Data Management")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Need a fresh start? Export a JSON backup first. Reset permanently deletes all local subjects, sessions, notes, revisions, and history.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showResetDialog = true },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = StatusError)
                        Text("  Reset Application Data", color = StatusError)
                    }
                }
            }
        }
    }

    // SLEEP SCHEDULE DIALOG (12-HOUR FORMAT)
    if (showSleepDialog) {
        SleepScheduleEditorDialog(
            currentWake = settings.wakeUpTime,
            currentSleep = settings.sleepTime,
            onDismiss = { showSleepDialog = false },
            onSave = { wH, wM, sH, sM ->
                showSleepDialog = false
                viewModel.updateSleepSchedule(wH, wM, sH, sM, onShowMessage)
            }
        )
    }

    // OPTIONAL CLOUD AI PROVIDER DIALOG
    if (showAiDialog) {
        AiProviderEditorDialog(
            current = aiConfig,
            onDismiss = { showAiDialog = false },
            onSave = { enabled, endpoint, model, key ->
                showAiDialog = false
                viewModel.saveAiProviderSettings(enabled, endpoint, model, key, onShowMessage)
            }
        )
    }

    // RESTORE VALIDATED BACKUP CONFIRMATION DIALOG
    if (pendingRestorePair != null) {
        val (rawJson, preview) = pendingRestorePair!!
        AlertDialog(
            onDismissRequest = { pendingRestorePair = null },
            containerColor = SurfacePrimary,
            title = { Text("Confirm Restore Backup?", color = StatusWarning) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Validated MYLIFE AI Backup (Format v${preview.formatVersion}):",
                        style = MaterialTheme.typography.labelLarge,
                        color = PurpleAccent
                    )
                    Text(
                        text = "• Subjects: ${preview.subjectsCount}\n" +
                            "• Topics: ${preview.topicsCount}\n" +
                            "• Study Sessions: ${preview.sessionsCount}\n" +
                            "• Notes: ${preview.notesCount}\n" +
                            "• Revisions: ${preview.revisionsCount}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Warning: Restoring will replace your current local database records.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestorePair = null
                        viewModel.restoreFromValidatedJson(
                            rawJson = rawJson,
                            onSuccess = { p ->
                                onShowMessage("Restored ${p.subjectsCount} subjects, ${p.topicsCount} topics & ${p.sessionsCount} sessions.")
                            },
                            onError = onShowMessage
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                ) { Text("Restore Now") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestorePair = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    // DOUBLE-CONFIRM RESET DIALOG
    if (showResetDialog) {
        ResetApplicationDialog(
            onDismiss = { showResetDialog = false },
            onConfirmReset = {
                showResetDialog = false
                viewModel.resetApplicationData(onShowMessage)
            }
        )
    }
}

@Composable
private fun SleepScheduleEditorDialog(
    currentWake: String,
    currentSleep: String,
    onDismiss: () -> Unit,
    onSave: (wakeH24: Int, wakeM: Int, sleepH24: Int, sleepM: Int) -> Unit
) {
    val (wH24, wMinInit) = remember(currentWake) { DateTimeUtils.parseHourMinute(currentWake, 6, 0) }
    val (sH24, sMinInit) = remember(currentSleep) { DateTimeUtils.parseHourMinute(currentSleep, 23, 0) }
    val (wH12Init, wPmInit) = remember(wH24) { DateTimeUtils.to12HourParts(wH24) }
    val (sH12Init, sPmInit) = remember(sH24) { DateTimeUtils.to12HourParts(sH24) }

    var wakeHour by remember { mutableStateOf(String.format(Locale.US, "%02d", wH12Init)) }
    var wakeMin by remember { mutableStateOf(String.format(Locale.US, "%02d", wMinInit)) }
    var wakePm by remember { mutableStateOf(wPmInit) }

    var sleepHour by remember { mutableStateOf(String.format(Locale.US, "%02d", sH12Init)) }
    var sleepMin by remember { mutableStateOf(String.format(Locale.US, "%02d", sMinInit)) }
    var sleepPm by remember { mutableStateOf(sPmInit) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Edit Sleep Schedule (12-Hr)", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Wake-Up Time", style = MaterialTheme.typography.labelLarge, color = PurpleAccent)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = wakeHour,
                        onValueChange = { wakeHour = it.filter { c -> c.isDigit() }.take(2); err = null },
                        label = { Text("Hr") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = settingsFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = wakeMin,
                        onValueChange = { wakeMin = it.filter { c -> c.isDigit() }.take(2); err = null },
                        label = { Text("Min") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = settingsFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !wakePm,
                        onClick = { wakePm = false },
                        label = { Text("AM", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = wakePm,
                        onClick = { wakePm = true },
                        label = { Text("PM", style = MaterialTheme.typography.labelSmall) }
                    )
                }

                Text("Sleep Time", style = MaterialTheme.typography.labelLarge, color = PurpleAccent)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = sleepHour,
                        onValueChange = { sleepHour = it.filter { c -> c.isDigit() }.take(2); err = null },
                        label = { Text("Hr") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = settingsFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sleepMin,
                        onValueChange = { sleepMin = it.filter { c -> c.isDigit() }.take(2); err = null },
                        label = { Text("Min") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = settingsFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !sleepPm,
                        onClick = { sleepPm = false },
                        label = { Text("AM", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = sleepPm,
                        onClick = { sleepPm = true },
                        label = { Text("PM", style = MaterialTheme.typography.labelSmall) }
                    )
                }

                if (err != null) Text(err!!, style = MaterialTheme.typography.labelSmall, color = StatusError)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val wh = wakeHour.toIntOrNull()
                    val wm = wakeMin.toIntOrNull()
                    val sh = sleepHour.toIntOrNull()
                    val sm = sleepMin.toIntOrNull()
                    if (wh == null || wh !in 1..12 || wm == null || wm !in 0..59 ||
                        sh == null || sh !in 1..12 || sm == null || sm !in 0..59
                    ) {
                        err = "Enter valid 12-hour times (Hr 1–12, Min 00–59)."
                    } else {
                        onSave(
                            DateTimeUtils.convert12HourTo24Hour(wh, wakePm),
                            wm,
                            DateTimeUtils.convert12HourTo24Hour(sh, sleepPm),
                            sm
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun AiProviderEditorDialog(
    current: AiProviderConfig,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, endpoint: String, model: String, apiKey: String?) -> Unit
) {
    var enabled by remember(current) { mutableStateOf(current.cloudEnabled) }
    var endpoint by remember(current) { mutableStateOf(current.endpointUrl) }
    var model by remember(current) { mutableStateOf(current.modelName) }
    var apiKey by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Optional Cloud AI Provider", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToggleRow("Enable Optional Cloud Assist", enabled) { enabled = it }
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("Provider Endpoint URL") },
                    placeholder = { Text("https://api.example.com/v1/chat/completions") },
                    singleLine = true,
                    colors = settingsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Model Name") },
                    placeholder = { Text("e.g., gemini-2.5-flash") },
                    singleLine = true,
                    colors = settingsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(if (current.hasApiKey) "Replace API Key (Stored)" else "API Key (Optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = settingsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Keys are stored only on your device and never logged. Core features work 100% offline without any API key.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(enabled, endpoint, model, apiKey.ifBlank { null }) },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun ResetApplicationDialog(
    onDismiss: () -> Unit,
    onConfirmReset: () -> Unit
) {
    var confirmText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Erase All Local Data?", color = StatusError) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "This permanently deletes all subjects, chapters, topics, notes, mistakes, timetables, revisions, and focus history.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                OutlinedTextField(
                    value = confirmText,
                    onValueChange = { confirmText = it },
                    label = { Text("Type RESET to confirm") },
                    singleLine = true,
                    colors = settingsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = confirmText.trim().equals("RESET", ignoreCase = true),
                onClick = onConfirmReset,
                colors = ButtonDefaults.buttonColors(containerColor = StatusError, contentColor = TextPrimary)
            ) { Text("Erase Everything") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun SettingsCardTitle(icon: ImageVector, title: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = PurpleAccent)
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    }
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(text = valueText, style = MaterialTheme.typography.labelLarge, color = PurpleAccent)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDecrease) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label", tint = TextPrimary)
            }
            IconButton(onClick = onIncrease) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase $label", tint = PurpleAccent)
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = PurpleAccent,
                uncheckedTrackColor = PurpleContainer
            )
        )
    }
}

@Composable
private fun settingsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PurpleAccent,
    unfocusedBorderColor = SurfaceBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = PurpleAccent,
    unfocusedLabelColor = TextSecondary
)
