package com.mylife.ai.ui.screens.mentor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.ui.screens.home.HomeViewModel
import com.mylife.ai.ui.theme.PurpleAccent
import com.mylife.ai.ui.theme.PurpleContainer
import com.mylife.ai.ui.theme.SurfaceBorder
import com.mylife.ai.ui.theme.SurfacePrimary
import com.mylife.ai.ui.theme.SurfaceSecondary
import com.mylife.ai.ui.theme.TextPrimary
import com.mylife.ai.ui.theme.TextSecondary

private data class MentorMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String
)

private val suggestedCommands = listOf(
    "Plan my day",
    "Rescue my day",
    "What should I study now?",
    "Analyze my weak areas",
    "Prepare my revision",
    "Reduce today's workload"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiMentorScreen(
    homeViewModel: HomeViewModel,
    onOpenSettings: () -> Unit
) {
    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val overview = homeState.overview

    val messages = remember {
        mutableStateListOf(
            MentorMessage(
                id = 1L,
                fromUser = false,
                text = "Welcome to MYLIFE AI Mentor (Phase 1 Foundation). Offline deterministic scheduling & full Mentor intelligence will be connected in Phases 5 and 8. Tap a suggested command to inspect your live local status."
            )
        )
    }
    var inputText by rememberSaveable { mutableStateOf("") }

    fun submitCommand(command: String) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return
        val baseId = System.currentTimeMillis()
        messages.add(MentorMessage(id = baseId, fromUser = true, text = trimmed))
        val honestReply = buildString {
            append("Received: \"$trimmed\".\n")
            append("Live Local Snapshot -> Subjects: ${overview.totalSubjects}, ")
            append("Topics: ${overview.totalTopics}, ")
            append("Today's Sessions: ${overview.completedSessionsToday} completed / ${overview.pendingSessionsToday} pending, ")
            append("Due Revisions: ${overview.dueRevisionsCount}.\n")
            append("Full automated scheduling & reasoning engine will execute this command starting in Phases 5 & 8.")
        }
        messages.add(MentorMessage(id = baseId + 1, fromUser = false, text = honestReply))
        inputText = ""
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = PurpleAccent
                )
                Column {
                    Text(
                        text = "AI Mentor",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Offline-first personal academic coach",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = TextPrimary
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    suggestedCommands.forEach { command ->
                        AssistChip(
                            onClick = { submitCommand(command) },
                            label = { Text(command, style = MaterialTheme.typography.labelSmall) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = SurfaceSecondary,
                                labelColor = TextPrimary
                            )
                        )
                    }
                }
            }

            items(messages, key = { it.id }) { message ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (message.fromUser) PurpleContainer else SurfacePrimary,
                        border = BorderStroke(
                            1.dp,
                            if (message.fromUser) PurpleAccent.copy(alpha = 0.5f) else SurfaceBorder
                        ),
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("Ask MYLIFE AI Mentor...", color = TextSecondary) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PurpleAccent,
                    unfocusedBorderColor = SurfaceBorder,
                    focusedContainerColor = SurfacePrimary,
                    unfocusedContainerColor = SurfacePrimary,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
            IconButton(onClick = { submitCommand(inputText) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send",
                    tint = PurpleAccent
                )
            }
        }
    }
}
