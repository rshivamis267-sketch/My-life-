package com.mylife.ai.ui.screens.settings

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.ui.components.AmoledCard
import com.mylife.ai.ui.components.StatusPill
import com.mylife.ai.ui.theme.AmoledBlack
import com.mylife.ai.ui.theme.PurpleAccent
import com.mylife.ai.ui.theme.PurpleContainer
import com.mylife.ai.ui.theme.SurfacePrimary
import com.mylife.ai.ui.theme.TextPrimary
import com.mylife.ai.ui.theme.TextSecondary
import com.mylife.ai.utils.DateTimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = AmoledBlack,
        topBar = {
            TopAppBar(
                title = { Text("Settings", color = TextPrimary) },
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

            item {
                AmoledCard {
                    SettingsCardTitle(Icons.Rounded.Bedtime, "Sleep Schedule")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Wake up: ${settings.wakeUpTime}  |  Sleep: ${settings.sleepTime}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Protected sleep windows are enforced by the Phase 5 scheduling engine.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            item {
                AmoledCard {
                    SettingsCardTitle(Icons.Rounded.Notifications, "Notification Preferences")
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleRow(
                        title = "Enable Reminders (${settings.preSessionReminderMinutes} min before)",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = viewModel::setNotificationsEnabled
                    )
                    ToggleRow(
                        title = "Show Home Screen Greetings",
                        checked = settings.greetingsEnabled,
                        onCheckedChange = viewModel::setGreetingsEnabled
                    )
                }
            }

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
                        text = "True #000000 AMOLED dark surfaces with #A855F7 accent active.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            item {
                AmoledCard {
                    SettingsCardTitle(Icons.Rounded.Psychology, "AI Settings")
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleRow(
                        title = "Optional Cloud AI Assist (Offline-First Default)",
                        checked = settings.cloudAiEnabled,
                        onCheckedChange = viewModel::setCloudAiEnabled
                    )
                    Text(
                        text = "Core scheduling, tracking, and revisions work 100% offline. Provider setup arrives in Phase 8.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            item {
                AmoledCard {
                    SettingsCardTitle(Icons.Rounded.Backup, "Backup & Restore")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Local JSON export and validated restore will be implemented in Phase 8.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    TextButton(onClick = { onShowMessage("Backup & Restore activates in Phase 8.") }) {
                        Text("Check Backup Status", color = PurpleAccent)
                    }
                }
            }

            item {
                AmoledCard {
                    SettingsCardTitle(Icons.Rounded.Storage, "Data Management")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "All data is stored locally in Room SQLite (mylife_ai.db). Data is never deleted without explicit confirmation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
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
