package com.mylife.ai.ui.screens.study

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mylife.ai.domain.model.MistakeLogItem
import com.mylife.ai.domain.model.MistakeType
import com.mylife.ai.domain.model.NoteCategory
import com.mylife.ai.domain.model.StudyNoteItem
import com.mylife.ai.domain.model.SubjectStatsItem
import com.mylife.ai.domain.model.TopicItemModel
import com.mylife.ai.ui.theme.PurpleAccent
import com.mylife.ai.ui.theme.PurpleContainer
import com.mylife.ai.ui.theme.StatusError
import com.mylife.ai.ui.theme.StatusSuccess
import com.mylife.ai.ui.theme.SurfaceBorder
import com.mylife.ai.ui.theme.SurfacePrimary
import com.mylife.ai.ui.theme.SurfaceSecondary
import com.mylife.ai.ui.theme.TextPrimary
import com.mylife.ai.ui.theme.TextSecondary
import com.mylife.ai.utils.DateTimeUtils

private val subjectColorPalette = listOf(
    "#A855F7",
    "#38BDF8",
    "#22C55E",
    "#F59E0B",
    "#EC4899",
    "#EF4444"
)

fun parseHexColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(PurpleAccent)

@Composable
fun SubjectEditorDialog(
    existing: SubjectStatsItem?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        colorHex: String,
        importance: Int,
        weakness: Int,
        examTags: String,
        targetMillis: Long?
    ) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var colorHex by remember(existing) { mutableStateOf(existing?.colorHex ?: "#A855F7") }
    var importance by remember(existing) { mutableFloatStateOf((existing?.examImportance ?: 70).toFloat()) }
    var weakness by remember(existing) { mutableFloatStateOf((existing?.personalWeakness ?: 50).toFloat()) }
    var examTags by remember(existing) { mutableStateOf(existing?.examTags ?: "") }
    var targetMillis by remember(existing) { mutableStateOf(existing?.targetCompletionMillis) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text(if (existing == null) "Add Subject" else "Edit Subject", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Subject Name *") },
                    placeholder = { Text("e.g., Indian Polity, Physics") },
                    singleLine = true,
                    colors = studyFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = examTags,
                    onValueChange = { examTags = it },
                    label = { Text("Exams Using This Subject") },
                    placeholder = { Text("e.g., UPSC, State PCS, SSC") },
                    singleLine = true,
                    colors = studyFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Subject Accent Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    subjectColorPalette.forEach { hex ->
                        val selected = colorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) TextPrimary else SurfaceBorder,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }

                SliderWithLabel("Exam Importance", importance.toInt()) { importance = it }
                SliderWithLabel("Personal Weakness", weakness.toInt()) { weakness = it }

                Text(
                    text = "Target Date: ${targetMillis?.let { DateTimeUtils.formatShortDate(it) } ?: "Not Set"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PurpleAccent
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val now = System.currentTimeMillis()
                    listOf("30d" to 30L, "60d" to 60L, "90d" to 90L).forEach { (label, days) ->
                        FilterChip(
                            selected = false,
                            onClick = { targetMillis = now + days * 86_400_000L },
                            label = { Text("+$label", style = MaterialTheme.typography.labelSmall) },
                            colors = studyChipColors()
                        )
                    }
                    FilterChip(
                        selected = targetMillis == null,
                        onClick = { targetMillis = null },
                        label = { Text("Clear", style = MaterialTheme.typography.labelSmall) },
                        colors = studyChipColors()
                    )
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.labelSmall, color = StatusError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMsg = "Subject name is required."
                    } else {
                        onSave(
                            name.trim(),
                            colorHex,
                            importance.toInt(),
                            weakness.toInt(),
                            examTags.trim(),
                            targetMillis
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun SimpleNameEditorDialog(
    title: String,
    fieldLabel: String,
    placeholder: String,
    initialValue: String = "",
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text(title, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        showError = false
                    },
                    label = { Text(fieldLabel) },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    isError = showError,
                    colors = studyFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (showError) {
                    Text("Please enter a valid name.", style = MaterialTheme.typography.labelSmall, color = StatusError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (text.isBlank()) showError = true else onSave(text.trim())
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
fun TopicEditorDialog(
    existing: TopicItemModel?,
    onDismiss: () -> Unit,
    onSave: (title: String, difficulty: Int) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var difficulty by remember(existing) { mutableFloatStateOf((existing?.difficultyLevel ?: 50).toFloat()) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text(if (existing == null) "Add Topic" else "Edit Topic", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        showError = false
                    },
                    label = { Text("Topic Title *") },
                    placeholder = { Text("e.g., Article 14 - Equality Before Law") },
                    singleLine = true,
                    isError = showError,
                    colors = studyFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                SliderWithLabel("Difficulty Level", difficulty.toInt()) { difficulty = it }
                if (showError) {
                    Text("Topic title is required.", style = MaterialTheme.typography.labelSmall, color = StatusError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) showError = true else onSave(title.trim(), difficulty.toInt())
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
fun TopicLearningReviewDialog(
    topic: TopicItemModel,
    onDismiss: () -> Unit,
    onSubmit: (
        understanding: Int,
        recall: Int,
        practice: Int,
        retention: Int,
        difficulty: Int,
        addedQuestions: Int,
        addedMinutes: Int,
        markCompleted: Boolean,
        scheduleRevision: Boolean
    ) -> Unit
) {
    var understanding by remember(topic.id) { mutableFloatStateOf(topic.understandingScore.coerceAtLeast(60).toFloat()) }
    var recall by remember(topic.id) { mutableFloatStateOf(topic.recallScore.coerceAtLeast(40).toFloat()) }
    var practice by remember(topic.id) { mutableFloatStateOf(topic.practiceScore.toFloat()) }
    var retention by remember(topic.id) { mutableFloatStateOf(topic.retentionScore.coerceAtLeast(50).toFloat()) }
    var difficulty by remember(topic.id) { mutableFloatStateOf(topic.difficultyLevel.toFloat()) }
    var questionsText by remember(topic.id) { mutableStateOf("0") }
    var minutesText by remember(topic.id) { mutableStateOf("30") }
    var markCompleted by remember(topic.id) { mutableStateOf(true) }
    var scheduleRevision by remember(topic.id) { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = {
            Column {
                Text("Learning Review", color = TextPrimary)
                Text(topic.title, style = MaterialTheme.typography.bodyMedium, color = PurpleAccent)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SliderWithLabel("1. Did you understand it? (Understanding)", understanding.toInt()) { understanding = it }
                SliderWithLabel("2. Recall without notes? (Recall)", recall.toInt()) { recall = it }
                SliderWithLabel("3. Practice question comfort (Practice)", practice.toInt()) { practice = it }
                SliderWithLabel("4. Memory stability (Retention)", retention.toInt()) { retention = it }
                SliderWithLabel("5. How difficult was it? (Difficulty)", difficulty.toInt()) { difficulty = it }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = questionsText,
                        onValueChange = { questionsText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Questions Solved") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = studyFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Study Mins") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = studyFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = markCompleted,
                        onCheckedChange = { markCompleted = it },
                        colors = CheckboxDefaults.colors(checkedColor = StatusSuccess)
                    )
                    Text("Mark topic studied / completed", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = scheduleRevision,
                        onCheckedChange = { scheduleRevision = it },
                        colors = CheckboxDefaults.colors(checkedColor = PurpleAccent)
                    )
                    Text("Should it be revised? (Schedule Day+1)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        understanding.toInt(),
                        recall.toInt(),
                        practice.toInt(),
                        retention.toInt(),
                        difficulty.toInt(),
                        questionsText.toIntOrNull() ?: 0,
                        minutesText.toIntOrNull() ?: 0,
                        markCompleted,
                        scheduleRevision
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Save Review") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorDialog(
    existing: StudyNoteItem?,
    onDismiss: () -> Unit,
    onSave: (category: NoteCategory, title: String, content: String) -> Unit
) {
    var category by remember(existing) { mutableStateOf(existing?.category ?: NoteCategory.GENERAL_NOTE) }
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var content by remember(existing) { mutableStateOf(existing?.content ?: "") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text(if (existing == null) "Add Study Note" else "Edit Study Note", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Note Category", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    NoteCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                            colors = studyChipColors()
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Heading / Short Title") },
                    placeholder = { Text("e.g., Article 14 Exception Rule") },
                    singleLine = true,
                    colors = studyFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = {
                        content = it
                        showError = false
                    },
                    label = { Text("Note Content *") },
                    placeholder = { Text("Write facts, formulas, tricks or key points...") },
                    minLines = 3,
                    maxLines = 6,
                    isError = showError,
                    colors = studyFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (showError) {
                    Text("Please enter note content.", style = MaterialTheme.typography.labelSmall, color = StatusError)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (content.isBlank()) showError = true else onSave(category, title.trim(), content.trim())
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Save Note") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MistakeEditorDialog(
    subjects: List<SubjectStatsItem>,
    defaultSubjectId: Long?,
    existing: MistakeLogItem?,
    onDismiss: () -> Unit,
    onSave: (subjectId: Long, mistakeType: MistakeType, description: String, explanation: String) -> Unit
) {
    var selectedSubjectId by remember(existing, defaultSubjectId, subjects) {
        mutableStateOf(existing?.subjectId ?: defaultSubjectId ?: subjects.firstOrNull()?.id)
    }
    var mistakeType by remember(existing) { mutableStateOf(existing?.mistakeType ?: MistakeType.CONCEPTUAL_ERROR) }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var explanation by remember(existing) { mutableStateOf(existing?.correctExplanation ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text(if (existing == null) "Log Weakness / Mistake" else "Edit Mistake", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (subjects.isEmpty()) {
                    Text(
                        "Create at least one Subject in Syllabus first before logging a mistake.",
                        color = StatusError,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text("Subject", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        subjects.forEach { subject ->
                            FilterChip(
                                selected = selectedSubjectId == subject.id,
                                onClick = { selectedSubjectId = subject.id },
                                label = { Text(subject.name, style = MaterialTheme.typography.labelSmall) },
                                colors = studyChipColors()
                            )
                        }
                    }

                    Text("Mistake Type", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MistakeType.entries.forEach { type ->
                            FilterChip(
                                selected = mistakeType == type,
                                onClick = { mistakeType = type },
                                label = { Text(type.label, style = MaterialTheme.typography.labelSmall) },
                                colors = studyChipColors()
                            )
                        }
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it
                            errorMsg = null
                        },
                        label = { Text("What mistake happened? *") },
                        minLines = 2,
                        maxLines = 4,
                        colors = studyFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = explanation,
                        onValueChange = { explanation = it },
                        label = { Text("Correct Concept / Fix") },
                        minLines = 2,
                        maxLines = 4,
                        colors = studyFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (errorMsg != null) {
                        Text(errorMsg!!, style = MaterialTheme.typography.labelSmall, color = StatusError)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = subjects.isNotEmpty(),
                onClick = {
                    val subId = selectedSubjectId
                    when {
                        subId == null -> errorMsg = "Select a subject."
                        description.isBlank() -> errorMsg = "Describe the mistake."
                        else -> onSave(subId, mistakeType, description.trim(), explanation.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
            ) { Text("Save Mistake") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
fun ConsequenceDeleteDialog(
    title: String,
    consequenceMessage: String,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfacePrimary,
        title = { Text(title, color = StatusError) },
        text = {
            Text(
                text = consequenceMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = StatusError, contentColor = TextPrimary)
            ) { Text("Confirm Delete") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun SliderWithLabel(
    label: String,
    value: Int,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("$value%", style = MaterialTheme.typography.labelLarge, color = PurpleAccent)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = onValueChange,
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = PurpleAccent,
                activeTrackColor = PurpleAccent,
                inactiveTrackColor = SurfaceSecondary
            )
        )
    }
}

@Composable
private fun studyFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PurpleAccent,
    unfocusedBorderColor = SurfaceBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = PurpleAccent,
    unfocusedLabelColor = TextSecondary
)

@Composable
private fun studyChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = PurpleContainer,
    selectedLabelColor = PurpleAccent,
    containerColor = SurfaceSecondary,
    labelColor = TextSecondary
)
