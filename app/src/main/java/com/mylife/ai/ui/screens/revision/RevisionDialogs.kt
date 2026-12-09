package com.mylife.ai.ui.screens.revision

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mylife.ai.domain.model.RecallRating
import com.mylife.ai.domain.model.StudyNoteItem
import com.mylife.ai.domain.revision.RevisionCardModel
import com.mylife.ai.domain.revision.RevisionConfig
import com.mylife.ai.domain.revision.RevisionEngine
import com.mylife.ai.ui.components.StatusPill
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuidedRevisionSessionDialog(
    card: RevisionCardModel,
    notes: List<StudyNoteItem>,
    onDismiss: () -> Unit,
    onSubmit: (rating: RecallRating, practiceQuestionsNow: Int) -> Unit
) {
    var notesRevealed by remember(card.id) { mutableStateOf(false) }
    var questionsText by remember(card.id) { mutableStateOf("0") }
    var selectedRating by remember(card.id) { mutableStateOf<RecallRating?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Active Recall Revision", color = TextPrimary)
                Text(
                    text = "${card.subjectName} • Step #${card.revisionStep}",
                    style = MaterialTheme.typography.labelLarge,
                    color = PurpleAccent
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Step 1: Topic Overview
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceSecondary,
                    border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(card.topicTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        if (card.chapterName.isNotBlank()) {
                            Text("Chapter: ${card.chapterName}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Text(card.whyDueReason, style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                    }
                }

                // Step 2: Recall Without Notes Prompt
                Text(
                    text = "Step 1: Recall core concepts, facts, formulas & exceptions WITHOUT looking at your notes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )

                // Step 3: Reveal Notes Afterward
                OutlinedButton(
                    onClick = { notesRevealed = !notesRevealed },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = if (notesRevealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = PurpleAccent
                    )
                    Text(
                        text = if (notesRevealed) "  Hide Saved Notes" else "  Step 2: Reveal Saved Notes (${notes.size})",
                        color = PurpleAccent
                    )
                }

                if (notesRevealed) {
                    if (notes.isEmpty()) {
                        Text(
                            text = "No notes saved for this topic yet. You can add structured notes anytime in Study Vault.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            notes.forEach { note ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = SurfaceSecondary,
                                    border = BorderStroke(1.dp, SurfaceBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        StatusPill(text = note.category.label)
                                        Text(note.title, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                        Text(note.content, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                // Step 4: Practice Questions Count
                OutlinedTextField(
                    value = questionsText,
                    onValueChange = { questionsText = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Step 3: Practice Questions Solved Now (Prev: ${card.practiceQuestionsSolved})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = revFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                // Step 5: 5-Level Recall Rating
                Text(
                    text = "Step 4: Rate Your Recall Quality *",
                    style = MaterialTheme.typography.labelLarge,
                    color = PurpleAccent
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        RecallRating.FORGOT_COMPLETELY to "Forgot Completely",
                        RecallRating.DIFFICULT to "Difficult",
                        RecallRating.PARTIAL_RECALL to "Partial Recall",
                        RecallRating.GOOD_RECALL to "Good Recall",
                        RecallRating.PERFECT_RECALL to "Perfect Recall"
                    ).forEach { (rating, label) ->
                        val activeColor = when (rating) {
                            RecallRating.FORGOT_COMPLETELY -> StatusError
                            RecallRating.DIFFICULT -> StatusWarning
                            RecallRating.PARTIAL_RECALL -> PurpleAccent
                            RecallRating.GOOD_RECALL, RecallRating.PERFECT_RECALL -> StatusSuccess
                        }
                        FilterChip(
                            selected = selectedRating == rating,
                            onClick = { selectedRating = rating },
                            label = {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selectedRating == rating) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = activeColor.copy(alpha = 0.2f),
                                selectedLabelColor = activeColor,
                                containerColor = SurfaceSecondary,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                if (card.needsConceptualRelearning) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Warning: This topic was previously forgotten ${card.failedCount}x. Consider conceptual re-learning if recall is still weak.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedRating != null,
                onClick = {
                    val rating = selectedRating ?: return@Button
                    onSubmit(rating, questionsText.toIntOrNull() ?: 0)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Record & Adapt Next") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun RevisionConfigDialog(
    config: RevisionConfig,
    onDismiss: () -> Unit,
    onSave: (intervalsCsv: String, maxPerDay: Int) -> Unit
) {
    var intervalsText by remember(config) { mutableStateOf(RevisionEngine.formatIntervalsCsv(config.intervalsDays)) }
    var maxPerDayText by remember(config) { mutableStateOf(config.maxRevisionsPerDay.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text("Customize Revision Schedule", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "These intervals are practical configurable defaults, not medically exact memory predictions.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = intervalsText,
                    onValueChange = { intervalsText = it },
                    label = { Text("Intervals in Days (comma separated)") },
                    placeholder = { Text("1, 7, 21, 45, 90") },
                    singleLine = true,
                    colors = revFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = { intervalsText = "1, 7, 21, 45, 90" },
                        label = { Text("Default (1,7,21,45,90)", style = MaterialTheme.typography.labelSmall) },
                        colors = revChipColors()
                    )
                    FilterChip(
                        selected = false,
                        onClick = { intervalsText = "1, 3, 7, 14, 30" },
                        label = { Text("Exam Sprint", style = MaterialTheme.typography.labelSmall) },
                        colors = revChipColors()
                    )
                }
                OutlinedTextField(
                    value = maxPerDayText,
                    onValueChange = { maxPerDayText = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Max Revisions Per Day (Anti-Overload Cap)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = revFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(intervalsText, maxPerDayText.toIntOrNull()?.coerceIn(1, 30) ?: 8)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Save Settings") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun revFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PurpleAccent,
    unfocusedBorderColor = SurfaceBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = PurpleAccent,
    unfocusedLabelColor = TextSecondary
)

@Composable
private fun revChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = PurpleContainer,
    selectedLabelColor = PurpleAccent,
    containerColor = SurfaceSecondary,
    labelColor = TextSecondary
)
