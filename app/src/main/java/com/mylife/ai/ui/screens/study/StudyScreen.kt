package com.mylife.ai.ui.screens.study

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mylife.ai.domain.model.ChapterStatsItem
import com.mylife.ai.domain.model.MistakeLogItem
import com.mylife.ai.domain.model.NoteCategory
import com.mylife.ai.domain.model.PartStatsItem
import com.mylife.ai.domain.model.StudyNoteItem
import com.mylife.ai.domain.model.SubjectStatsItem
import com.mylife.ai.domain.model.TopicItemModel
import com.mylife.ai.domain.model.TopicMasteryLevel
import com.mylife.ai.domain.usecase.StudyMasteryEngine
import com.mylife.ai.ui.components.AmoledCard
import com.mylife.ai.ui.components.EmptyStateCard
import com.mylife.ai.ui.components.MetricTile
import com.mylife.ai.ui.components.SectionHeader
import com.mylife.ai.ui.components.StatusPill
import com.mylife.ai.ui.theme.PurpleAccent
import com.mylife.ai.ui.theme.PurpleContainer
import com.mylife.ai.ui.theme.StatusError
import com.mylife.ai.ui.theme.StatusSuccess
import com.mylife.ai.ui.theme.StatusWarning
import com.mylife.ai.ui.theme.SurfaceBorder
import com.mylife.ai.ui.theme.SurfacePrimary
import com.mylife.ai.ui.theme.SurfaceSecondary
import com.mylife.ai.ui.theme.TextMuted
import com.mylife.ai.ui.theme.TextPrimary
import com.mylife.ai.ui.theme.TextSecondary
import com.mylife.ai.utils.DateTimeUtils

private enum class StudyTab(val label: String) {
    SYLLABUS("Syllabus"),
    NOTES("Notes"),
    WEAKNESS("Weakness Log")
}

private data class DeletePromptState(
    val title: String,
    val message: String,
    val onConfirm: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyScreen(
    viewModel: StudyViewModel,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val vault by viewModel.vaultData.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(StudyTab.SYLLABUS) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    // Drill-down selection state: Subject -> Chapter -> Part -> Topic
    var selectedSubjectId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedChapterId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedPartId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedTopicId by rememberSaveable { mutableStateOf<Long?>(null) }

    // Notes & Weakness filters
    var selectedNoteCategory by remember { mutableStateOf<NoteCategory?>(null) }
    var showOnlyUnresolvedMistakes by rememberSaveable { mutableStateOf(true) }

    // Dialog states
    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectStatsItem?>(null) }
    var showChapterDialog by remember { mutableStateOf(false) }
    var editingChapter by remember { mutableStateOf<ChapterStatsItem?>(null) }
    var showPartDialog by remember { mutableStateOf(false) }
    var editingPart by remember { mutableStateOf<PartStatsItem?>(null) }
    var showTopicDialog by remember { mutableStateOf(false) }
    var editingTopic by remember { mutableStateOf<TopicItemModel?>(null) }
    var reviewingTopic by remember { mutableStateOf<TopicItemModel?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<StudyNoteItem?>(null) }
    var noteTargetTopic by remember { mutableStateOf<TopicItemModel?>(null) }
    var showMistakeDialog by remember { mutableStateOf(false) }
    var editingMistake by remember { mutableStateOf<MistakeLogItem?>(null) }
    var mistakeDefaultSubjectId by remember { mutableStateOf<Long?>(null) }
    var mistakeDefaultChapterId by remember { mutableStateOf<Long?>(null) }
    var mistakeDefaultTopicId by remember { mutableStateOf<Long?>(null) }
    var deletePrompt by remember { mutableStateOf<DeletePromptState?>(null) }

    val selectedSubject = remember(selectedSubjectId, vault.subjects) {
        vault.subjects.firstOrNull { it.id == selectedSubjectId }
    }
    val selectedChapter = remember(selectedChapterId, vault.chapters) {
        vault.chapters.firstOrNull { it.id == selectedChapterId }
    }
    val selectedPart = remember(selectedPartId, vault.parts) {
        vault.parts.firstOrNull { it.id == selectedPartId }
    }
    val selectedTopic = remember(selectedTopicId, vault.topics) {
        vault.topics.firstOrNull { it.id == selectedTopicId }
    }

    val isDrilledDown = activeTab == StudyTab.SYLLABUS &&
        (selectedTopic != null || selectedPart != null || selectedChapter != null || selectedSubject != null)

    fun stepUpHierarchy() {
        when {
            selectedTopicId != null -> selectedTopicId = null
            selectedPartId != null -> selectedPartId = null
            selectedChapterId != null -> selectedChapterId = null
            selectedSubjectId != null -> selectedSubjectId = null
        }
    }

    BackHandler(enabled = isDrilledDown) {
        stepUpHierarchy()
    }

    val globalSearchResults = remember(searchQuery, vault) {
        StudyMasteryEngine.searchOffline(
            rawQuery = searchQuery,
            subjects = vault.subjects,
            chapters = vault.chapters,
            parts = vault.parts,
            topics = vault.topics,
            notes = vault.notes
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // HEADER
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isDrilledDown) {
                        IconButton(onClick = { stepUpHierarchy() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Study Vault",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${vault.subjects.size} Subjects • ${vault.topics.size} Topics • ${vault.mistakes.count { !it.isResolved }} Open Mistakes",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextPrimary)
                }
            }
        }

        // GLOBAL OFFLINE SEARCH BAR
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("Search subjects, chapters, parts, topics & notes", color = TextSecondary) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = PurpleAccent) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = TextSecondary)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PurpleAccent,
                    unfocusedBorderColor = SurfaceBorder,
                    focusedContainerColor = SurfacePrimary,
                    unfocusedContainerColor = SurfacePrimary,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
        }

        // GLOBAL SEARCH RESULTS MODE
        if (searchQuery.isNotBlank()) {
            item {
                SectionHeader(
                    title = "Search Results (${globalSearchResults.size})",
                    subtitle = "100% offline local search"
                )
            }
            if (globalSearchResults.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Search,
                        title = "No Matches Found",
                        description = "No subject, chapter, part, topic, or note matched \"$searchQuery\"."
                    )
                }
            } else {
                itemsIndexed(globalSearchResults) { _, result ->
                    AmoledCard(
                        modifier = Modifier.clickable {
                            activeTab = StudyTab.SYLLABUS
                            selectedSubjectId = result.subjectId
                            selectedChapterId = result.chapterId
                            selectedPartId = result.partId
                            selectedTopicId = result.topicId
                            searchQuery = ""
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(result.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(result.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            StatusPill(text = result.matchType)
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // SECTION TABS (SYLLABUS | NOTES | WEAKNESS LOG)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudyTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PurpleContainer,
                            selectedLabelColor = PurpleAccent,
                            containerColor = SurfaceSecondary,
                            labelColor = TextSecondary
                        )
                    )
                }
            }
        }

        when (activeTab) {
            StudyTab.SYLLABUS -> {
                // BREADCRUMB BAR WHEN DRILLED DOWN
                if (selectedSubject != null) {
                    item {
                        val crumbs = listOfNotNull(
                            "Subjects",
                            selectedSubject.name,
                            selectedChapter?.name,
                            selectedPart?.name,
                            selectedTopic?.title
                        ).joinToString(" > ")
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceSecondary,
                            border = BorderStroke(1.dp, SurfaceBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = crumbs,
                                style = MaterialTheme.typography.labelSmall,
                                color = PurpleAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                when {
                    // LEVEL 4: TOPIC DETAILS VIEW
                    selectedTopic != null -> {
                        val topic = selectedTopic
                        val topicNotes = vault.notes.filter { it.topicId == topic.id }
                        val revHistory = vault.revisionHistoryByTopic[topic.id].orEmpty()

                        item {
                            AmoledCard(borderColor = PurpleAccent) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(topic.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                        Text(
                                            "${topic.subjectName} • ${topic.chapterName} • ${topic.partName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    StatusPill(
                                        text = "${topic.mastery.level.label} (${topic.mastery.overallScore}%)",
                                        accentColor = masteryColor(topic.mastery.level)
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                DimensionBar("Understanding", topic.understandingScore)
                                Spacer(modifier = Modifier.height(6.dp))
                                DimensionBar("Recall", topic.recallScore)
                                Spacer(modifier = Modifier.height(6.dp))
                                DimensionBar("Practice", topic.practiceScore)
                                Spacer(modifier = Modifier.height(6.dp))
                                DimensionBar("Retention", topic.retentionScore)

                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { reviewingTopic = topic },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Log Learning Review")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            editingTopic = topic
                                            showTopicDialog = true
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = TextPrimary)
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricTile(
                                    label = "Time Spent",
                                    value = DateTimeUtils.formatMinutes(topic.totalTimeSpentMinutes),
                                    modifier = Modifier.weight(1f)
                                )
                                MetricTile(
                                    label = "Questions",
                                    value = topic.practiceQuestionsSolved.toString(),
                                    modifier = Modifier.weight(1f),
                                    accentColor = PurpleAccent
                                )
                                MetricTile(
                                    label = "Difficulty",
                                    value = "${topic.difficultyLevel}%",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item {
                            AmoledCard {
                                Text(
                                    text = "Last Studied: ${topic.lastStudiedAt?.let { DateTimeUtils.formatShortDate(it) } ?: "Not recorded yet"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Next Revision: ${topic.nextRevisionAt?.let { DateTimeUtils.formatShortDate(it) } ?: "None scheduled"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PurpleAccent
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        editingMistake = null
                                        mistakeDefaultSubjectId = topic.subjectId
                                        mistakeDefaultChapterId = topic.chapterId
                                        mistakeDefaultTopicId = topic.id
                                        showMistakeDialog = true
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = StatusWarning)
                                    Text("  Log Mistake for This Topic", color = TextPrimary)
                                }
                            }
                        }

                        // REVISION HISTORY FOR THIS TOPIC
                        item {
                            SectionHeader(
                                title = "Revision History (${revHistory.size})",
                                subtitle = "${topic.completedRevisionsCount} completed • ${topic.pendingRevisionsCount} pending"
                            )
                        }
                        if (revHistory.isEmpty()) {
                            item {
                                AmoledCard {
                                    Text(
                                        "No revision records for this topic yet. Complete a Learning Review with revision enabled to schedule one.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(revHistory) { _, rev ->
                                AmoledCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                "Revision Step #${rev.revisionStep}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextPrimary
                                            )
                                            Text(
                                                "Due: ${DateTimeUtils.formatShortDate(rev.dueAtMillis)}" +
                                                    (rev.recallRating?.let { " • ${it.name.replace("_", " ")}" } ?: ""),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        StatusPill(
                                            text = if (rev.isCompleted) "Completed" else "Pending",
                                            accentColor = if (rev.isCompleted) StatusSuccess else StatusWarning
                                        )
                                    }
                                }
                            }
                        }

                        // TOPIC NOTES
                        item {
                            SectionHeader(
                                title = "Structured Notes (${topicNotes.size})",
                                actionLabel = "+ Add Note",
                                onActionClick = {
                                    editingNote = null
                                    noteTargetTopic = topic
                                    showNoteDialog = true
                                }
                            )
                        }
                        if (topicNotes.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Description,
                                    title = "No Notes Yet",
                                    description = "Save formulas, important facts, difficult points, mistakes, or exam tricks for this topic.",
                                    actionLabel = "Add First Note",
                                    onActionClick = {
                                        editingNote = null
                                        noteTargetTopic = topic
                                        showNoteDialog = true
                                    }
                                )
                            }
                        } else {
                            itemsIndexed(topicNotes) { _, note ->
                                NoteItemCard(
                                    note = note,
                                    onEdit = {
                                        editingNote = note
                                        noteTargetTopic = topic
                                        showNoteDialog = true
                                    },
                                    onDelete = {
                                        deletePrompt = DeletePromptState(
                                            title = "Delete Note?",
                                            message = "Permanently delete \"${note.title}\"? This cannot be undone.",
                                            onConfirm = { viewModel.deleteNote(note.id, onShowMessage) }
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // LEVEL 3: TOPICS INSIDE A PART
                    selectedPart != null && selectedChapter != null && selectedSubject != null -> {
                        val partTopics = vault.topics.filter { it.partId == selectedPart.id }

                        item {
                            SectionHeader(
                                title = "Topics in ${selectedPart.name}",
                                subtitle = "${selectedPart.completedTopics} / ${selectedPart.totalTopics} studied",
                                actionLabel = "+ Add Topic",
                                onActionClick = {
                                    editingTopic = null
                                    showTopicDialog = true
                                }
                            )
                        }

                        if (partTopics.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.MenuBook,
                                    title = "No Topics in ${selectedPart.name}",
                                    description = "Add individual topics (e.g., Article 14, Article 15) to track Understanding, Recall, Practice, Retention, and Notes.",
                                    actionLabel = "Add First Topic",
                                    onActionClick = {
                                        editingTopic = null
                                        showTopicDialog = true
                                    }
                                )
                            }
                        } else {
                            itemsIndexed(partTopics, key = { _, t -> t.id }) { index, topic ->
                                AmoledCard(
                                    modifier = Modifier.clickable { selectedTopicId = topic.id }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(topic.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text(
                                                "U:${topic.understandingScore}% • R:${topic.recallScore}% • P:${topic.practiceScore}% • Ret:${topic.retentionScore}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        StatusPill(
                                            text = topic.mastery.level.label,
                                            accentColor = masteryColor(topic.mastery.level)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(onClick = { reviewingTopic = topic }) {
                                            Text("Review / Complete", color = PurpleAccent, style = MaterialTheme.typography.labelSmall)
                                        }
                                        HierarchyActionIcons(
                                            canMoveUp = index > 0,
                                            canMoveDown = index < partTopics.lastIndex,
                                            onMoveUp = { viewModel.reorderTopic(selectedPart.id, topic.id, true) },
                                            onMoveDown = { viewModel.reorderTopic(selectedPart.id, topic.id, false) },
                                            onEdit = {
                                                editingTopic = topic
                                                showTopicDialog = true
                                            },
                                            onDelete = {
                                                deletePrompt = DeletePromptState(
                                                    title = "Delete Topic \"${topic.title}\"?",
                                                    message = "This will permanently delete this topic along with ${topic.notesCount} note(s) and ${topic.completedRevisionsCount + topic.pendingRevisionsCount} revision record(s).",
                                                    onConfirm = { viewModel.deleteTopic(topic.id, topic.title, onShowMessage) }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // LEVEL 2: PARTS INSIDE A CHAPTER
                    selectedChapter != null && selectedSubject != null -> {
                        val chapterParts = vault.parts.filter { it.chapterId == selectedChapter.id }

                        item {
                            SectionHeader(
                                title = "Parts in ${selectedChapter.name}",
                                subtitle = "${selectedChapter.totalParts} parts • ${selectedChapter.completedTopics}/${selectedChapter.totalTopics} topics",
                                actionLabel = "+ Add Part",
                                onActionClick = {
                                    editingPart = null
                                    showPartDialog = true
                                }
                            )
                        }

                        if (chapterParts.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.MenuBook,
                                    title = "No Parts in ${selectedChapter.name}",
                                    description = "Break this chapter into logical Study Parts (e.g., Right to Equality, Right to Freedom).",
                                    actionLabel = "Add First Part",
                                    onActionClick = {
                                        editingPart = null
                                        showPartDialog = true
                                    }
                                )
                            }
                        } else {
                            itemsIndexed(chapterParts, key = { _, p -> p.id }) { index, part ->
                                val partFraction = if (part.totalTopics > 0) {
                                    part.completedTopics.toFloat() / part.totalTopics.toFloat()
                                } else if (part.isCompleted) 1f else 0f

                                AmoledCard(
                                    modifier = Modifier.clickable { selectedPartId = part.id }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { viewModel.togglePartCompleted(part.id) }) {
                                            Icon(
                                                imageVector = if (part.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                contentDescription = "Toggle complete",
                                                tint = if (part.isCompleted) StatusSuccess else TextMuted
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(part.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text(
                                                "${part.completedTopics} / ${part.totalTopics} topics completed",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        HierarchyActionIcons(
                                            canMoveUp = index > 0,
                                            canMoveDown = index < chapterParts.lastIndex,
                                            onMoveUp = { viewModel.reorderPart(selectedChapter.id, part.id, true) },
                                            onMoveDown = { viewModel.reorderPart(selectedChapter.id, part.id, false) },
                                            onEdit = {
                                                editingPart = part
                                                showPartDialog = true
                                            },
                                            onDelete = {
                                                deletePrompt = DeletePromptState(
                                                    title = "Delete Part \"${part.name}\"?",
                                                    message = "Deleting this part will permanently remove ${part.totalTopics} topic(s) and all notes/revisions inside it.",
                                                    onConfirm = { viewModel.deletePart(part.id, part.name, onShowMessage) }
                                                )
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { partFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                        color = PurpleAccent,
                                        trackColor = SurfaceSecondary,
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }

                    // LEVEL 1: CHAPTERS INSIDE A SUBJECT
                    selectedSubject != null -> {
                        val subjectChapters = vault.chapters.filter { it.subjectId == selectedSubject.id }

                        item {
                            SectionHeader(
                                title = "Chapters in ${selectedSubject.name}",
                                subtitle = "${selectedSubject.completedChapters}/${selectedSubject.totalChapters} chapters • ${DateTimeUtils.formatMinutes(selectedSubject.actualStudyMinutes)} studied",
                                actionLabel = "+ Add Chapter",
                                onActionClick = {
                                    editingChapter = null
                                    showChapterDialog = true
                                }
                            )
                        }

                        if (subjectChapters.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.MenuBook,
                                    title = "No Chapters in ${selectedSubject.name}",
                                    description = "Add chapters (e.g., Fundamental Rights, Preamble) to organize your syllabus cleanly.",
                                    actionLabel = "Add First Chapter",
                                    onActionClick = {
                                        editingChapter = null
                                        showChapterDialog = true
                                    }
                                )
                            }
                        } else {
                            itemsIndexed(subjectChapters, key = { _, c -> c.id }) { index, chapter ->
                                val chapterFraction = if (chapter.totalTopics > 0) {
                                    chapter.completedTopics.toFloat() / chapter.totalTopics.toFloat()
                                } else if (chapter.isCompleted) 1f else 0f

                                AmoledCard(
                                    modifier = Modifier.clickable { selectedChapterId = chapter.id }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { viewModel.toggleChapterCompleted(chapter.id) }) {
                                            Icon(
                                                imageVector = if (chapter.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                contentDescription = "Toggle complete",
                                                tint = if (chapter.isCompleted) StatusSuccess else TextMuted
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(chapter.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text(
                                                "${chapter.totalParts} parts • ${chapter.completedTopics}/${chapter.totalTopics} topics",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        HierarchyActionIcons(
                                            canMoveUp = index > 0,
                                            canMoveDown = index < subjectChapters.lastIndex,
                                            onMoveUp = { viewModel.reorderChapter(selectedSubject.id, chapter.id, true) },
                                            onMoveDown = { viewModel.reorderChapter(selectedSubject.id, chapter.id, false) },
                                            onEdit = {
                                                editingChapter = chapter
                                                showChapterDialog = true
                                            },
                                            onDelete = {
                                                deletePrompt = DeletePromptState(
                                                    title = "Delete Chapter \"${chapter.name}\"?",
                                                    message = "Deleting this chapter will permanently remove ${chapter.totalParts} part(s) and ${chapter.totalTopics} topic(s) along with their notes and revisions.",
                                                    onConfirm = { viewModel.deleteChapter(chapter.id, chapter.name, onShowMessage) }
                                                )
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { chapterFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                        color = parseHexColor(selectedSubject.colorHex),
                                        trackColor = SurfaceSecondary,
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }

                    // ROOT LEVEL: ALL SUBJECTS
                    else -> {
                        item {
                            Button(
                                onClick = {
                                    editingSubject = null
                                    showSubjectDialog = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Text("  Add Subject", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        if (vault.subjects.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.MenuBook,
                                    title = "Build Your Study Hierarchy",
                                    description = "Organize every exam syllabus cleanly: Subject -> Chapter -> Part -> Topic with 4-dimension mastery, notes, and mistake tracking.",
                                    actionLabel = "Add First Subject",
                                    onActionClick = {
                                        editingSubject = null
                                        showSubjectDialog = true
                                    }
                                )
                            }
                        } else {
                            itemsIndexed(vault.subjects, key = { _, s -> s.id }) { index, subject ->
                                val accent = parseHexColor(subject.colorHex)
                                val fraction = if (subject.totalTopics > 0) {
                                    subject.completedTopics.toFloat() / subject.totalTopics.toFloat()
                                } else 0f

                                AmoledCard(
                                    borderColor = accent.copy(alpha = 0.45f),
                                    modifier = Modifier.clickable { selectedSubjectId = subject.id }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(accent)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(subject.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            if (subject.examTags.isNotBlank()) {
                                                Text(subject.examTags, style = MaterialTheme.typography.labelSmall, color = accent)
                                            }
                                        }
                                        HierarchyActionIcons(
                                            canMoveUp = index > 0,
                                            canMoveDown = index < vault.subjects.lastIndex,
                                            onMoveUp = { viewModel.reorderSubject(subject.id, true) },
                                            onMoveDown = { viewModel.reorderSubject(subject.id, false) },
                                            onEdit = {
                                                editingSubject = subject
                                                showSubjectDialog = true
                                            },
                                            onDelete = {
                                                deletePrompt = DeletePromptState(
                                                    title = "Delete Subject \"${subject.name}\"?",
                                                    message = "Warning: Deleting \"${subject.name}\" will permanently delete ${subject.totalChapters} chapter(s), ${subject.totalParts} part(s), ${subject.totalTopics} topic(s), ${subject.pendingRevisions} pending revision(s), and all linked notes & mistake logs.",
                                                    onConfirm = { viewModel.deleteSubject(subject.id, subject.name, onShowMessage) }
                                                )
                                            }
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Chapters: ${subject.completedChapters}/${subject.totalChapters}  •  Topics: ${subject.completedTopics}/${subject.totalTopics}  •  Studied: ${DateTimeUtils.formatMinutes(subject.actualStudyMinutes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                        color = accent,
                                        trackColor = SurfaceSecondary,
                                        strokeCap = StrokeCap.Round
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        StatusPill(text = "Imp ${subject.examImportance}%", accentColor = accent)
                                        StatusPill(
                                            text = "Weakness ${subject.personalWeakness}%",
                                            accentColor = if (subject.personalWeakness >= 65) StatusWarning else TextSecondary
                                        )
                                        if (subject.pendingRevisions > 0) {
                                            StatusPill(text = "${subject.pendingRevisions} Rev Due", accentColor = StatusWarning)
                                        }
                                        if (subject.targetCompletionMillis != null) {
                                            StatusPill(text = "Target ${DateTimeUtils.formatShortDate(subject.targetCompletionMillis)}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TAB 2: ALL STRUCTURED NOTES
            StudyTab.NOTES -> {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedNoteCategory == null,
                            onClick = { selectedNoteCategory = null },
                            label = { Text("All (${vault.notes.size})", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PurpleContainer,
                                selectedLabelColor = PurpleAccent,
                                containerColor = SurfaceSecondary,
                                labelColor = TextSecondary
                            )
                        )
                        NoteCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedNoteCategory == cat,
                                onClick = { selectedNoteCategory = cat },
                                label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PurpleContainer,
                                    selectedLabelColor = PurpleAccent,
                                    containerColor = SurfaceSecondary,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                val visibleNotes = vault.notes.filter {
                    selectedNoteCategory == null || it.category == selectedNoteCategory
                }

                if (visibleNotes.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Description,
                            title = "No Notes Found",
                            description = "Open any Topic inside Syllabus to add structured Text Notes, Formulas, Important Facts, Difficult Points, Mistakes, or Exam Tricks."
                        )
                    }
                } else {
                    itemsIndexed(visibleNotes, key = { _, n -> n.id }) { _, note ->
                        NoteItemCard(
                            note = note,
                            onEdit = {
                                editingNote = note
                                noteTargetTopic = vault.topics.firstOrNull { it.id == note.topicId }
                                showNoteDialog = true
                            },
                            onDelete = {
                                deletePrompt = DeletePromptState(
                                    title = "Delete Note?",
                                    message = "Permanently delete \"${note.title}\" from ${note.topicTitle}?",
                                    onConfirm = { viewModel.deleteNote(note.id, onShowMessage) }
                                )
                            }
                        )
                    }
                }
            }

            // TAB 3: WEAKNESS & MISTAKE LOG
            StudyTab.WEAKNESS -> {
                item {
                    Button(
                        onClick = {
                            editingMistake = null
                            mistakeDefaultSubjectId = vault.subjects.firstOrNull()?.id
                            mistakeDefaultChapterId = null
                            mistakeDefaultTopicId = null
                            showMistakeDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PurpleAccent, contentColor = TextPrimary)
                    ) {
                        Icon(Icons.Rounded.BugReport, contentDescription = null)
                        Text("  Log New Mistake / Weakness", style = MaterialTheme.typography.labelLarge)
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = showOnlyUnresolvedMistakes,
                            onClick = { showOnlyUnresolvedMistakes = true },
                            label = { Text("Unresolved (${vault.mistakes.count { !it.isResolved }})", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PurpleContainer,
                                selectedLabelColor = PurpleAccent,
                                containerColor = SurfaceSecondary,
                                labelColor = TextSecondary
                            )
                        )
                        FilterChip(
                            selected = !showOnlyUnresolvedMistakes,
                            onClick = { showOnlyUnresolvedMistakes = false },
                            label = { Text("All (${vault.mistakes.size})", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PurpleContainer,
                                selectedLabelColor = PurpleAccent,
                                containerColor = SurfaceSecondary,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                val visibleMistakes = vault.mistakes.filter {
                    !showOnlyUnresolvedMistakes || !it.isResolved
                }

                if (visibleMistakes.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.BugReport,
                            title = if (showOnlyUnresolvedMistakes) "No Unresolved Mistakes" else "Weakness Log is Empty",
                            description = "Track conceptual, memory, calculation, carelessness, misreading, and time-management mistakes so you never repeat them in exams."
                        )
                    }
                } else {
                    itemsIndexed(visibleMistakes, key = { _, m -> m.id }) { _, mistake ->
                        AmoledCard(
                            borderColor = if (mistake.isResolved) StatusSuccess.copy(alpha = 0.4f) else StatusError.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = mistake.mistakeType.label,
                                    accentColor = if (mistake.isResolved) StatusSuccess else StatusWarning
                                )
                                StatusPill(
                                    text = "Repeated ${mistake.repetitionCount}x",
                                    accentColor = if (mistake.repetitionCount >= 3) StatusError else PurpleAccent
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = listOfNotNull(mistake.subjectName, mistake.chapterName, mistake.topicTitle).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = PurpleAccent
                            )
                            Text(
                                text = mistake.description,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            if (mistake.correctExplanation.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Fix: ${mistake.correctExplanation}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StatusSuccess
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { viewModel.repeatMistake(mistake.id, onShowMessage) }) {
                                        Text("+1 Repeated", color = StatusWarning, style = MaterialTheme.typography.labelSmall)
                                    }
                                    TextButton(onClick = { viewModel.toggleMistakeResolved(mistake.id, onShowMessage) }) {
                                        Text(
                                            if (mistake.isResolved) "Reopen" else "Resolve",
                                            color = StatusSuccess,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                Row {
                                    IconButton(onClick = {
                                        editingMistake = mistake
                                        showMistakeDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = {
                                        deletePrompt = DeletePromptState(
                                            title = "Delete Mistake Entry?",
                                            message = "Permanently remove this mistake log entry?",
                                            onConfirm = { viewModel.deleteMistake(mistake.id, onShowMessage) }
                                        )
                                    }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = StatusError, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // DIALOGS
    if (showSubjectDialog) {
        SubjectEditorDialog(
            existing = editingSubject,
            onDismiss = { showSubjectDialog = false },
            onSave = { name, colorHex, importance, weakness, examTags, targetMillis ->
                showSubjectDialog = false
                viewModel.saveSubject(
                    id = editingSubject?.id,
                    name = name,
                    colorHex = colorHex,
                    examImportance = importance,
                    personalWeakness = weakness,
                    examTags = examTags,
                    targetCompletionMillis = targetMillis,
                    onDone = onShowMessage
                )
            }
        )
    }

    if (showChapterDialog && selectedSubject != null) {
        SimpleNameEditorDialog(
            title = if (editingChapter == null) "Add Chapter" else "Edit Chapter",
            fieldLabel = "Chapter Name *",
            placeholder = "e.g., Fundamental Rights",
            initialValue = editingChapter?.name ?: "",
            onDismiss = { showChapterDialog = false },
            onSave = { name ->
                showChapterDialog = false
                viewModel.saveChapter(editingChapter?.id, selectedSubject.id, name, onShowMessage)
            }
        )
    }

    if (showPartDialog && selectedChapter != null) {
        SimpleNameEditorDialog(
            title = if (editingPart == null) "Add Study Part" else "Edit Study Part",
            fieldLabel = "Part Name *",
            placeholder = "e.g., Right to Equality",
            initialValue = editingPart?.name ?: "",
            onDismiss = { showPartDialog = false },
            onSave = { name ->
                showPartDialog = false
                viewModel.savePart(editingPart?.id, selectedChapter.id, name, onShowMessage)
            }
        )
    }

    if (showTopicDialog && selectedSubject != null && selectedChapter != null && selectedPart != null) {
        TopicEditorDialog(
            existing = editingTopic,
            onDismiss = { showTopicDialog = false },
            onSave = { title, difficulty ->
                showTopicDialog = false
                viewModel.saveTopic(
                    id = editingTopic?.id,
                    subjectId = selectedSubject.id,
                    chapterId = selectedChapter.id,
                    partId = selectedPart.id,
                    title = title,
                    difficultyLevel = difficulty,
                    onDone = onShowMessage
                )
            }
        )
    }

    if (reviewingTopic != null) {
        val target = reviewingTopic!!
        TopicLearningReviewDialog(
            topic = target,
            onDismiss = { reviewingTopic = null },
            onSubmit = { u, r, p, ret, diff, q, mins, completed, rev ->
                reviewingTopic = null
                viewModel.submitLearningReview(
                    topicId = target.id,
                    understandingScore = u,
                    recallScore = r,
                    practiceScore = p,
                    retentionScore = ret,
                    difficultyLevel = diff,
                    addedPracticeQuestions = q,
                    addedStudyMinutes = mins,
                    markCompleted = completed,
                    scheduleRevision = rev,
                    onDone = onShowMessage
                )
            }
        )
    }

    if (showNoteDialog && noteTargetTopic != null) {
        val topic = noteTargetTopic!!
        NoteEditorDialog(
            existing = editingNote,
            onDismiss = { showNoteDialog = false },
            onSave = { cat, title, content ->
                showNoteDialog = false
                viewModel.saveNote(
                    id = editingNote?.id,
                    subjectId = topic.subjectId,
                    chapterId = topic.chapterId,
                    topicId = topic.id,
                    category = cat,
                    title = title,
                    content = content,
                    onDone = onShowMessage
                )
            }
        )
    }

    if (showMistakeDialog) {
        MistakeEditorDialog(
            subjects = vault.subjects,
            defaultSubjectId = mistakeDefaultSubjectId,
            existing = editingMistake,
            onDismiss = { showMistakeDialog = false },
            onSave = { subjectId, type, desc, exp ->
                showMistakeDialog = false
                viewModel.saveMistake(
                    id = editingMistake?.id,
                    subjectId = subjectId,
                    chapterId = editingMistake?.chapterId ?: mistakeDefaultChapterId,
                    topicId = editingMistake?.topicId ?: mistakeDefaultTopicId,
                    mistakeType = type,
                    description = desc,
                    correctExplanation = exp,
                    onDone = onShowMessage
                )
            }
        )
    }

    if (deletePrompt != null) {
        val prompt = deletePrompt!!
        ConsequenceDeleteDialog(
            title = prompt.title,
            consequenceMessage = prompt.message,
            onConfirmDelete = {
                deletePrompt = null
                prompt.onConfirm()
            },
            onDismiss = { deletePrompt = null }
        )
    }
}

@Composable
private fun HierarchyActionIcons(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(32.dp)) {
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = "Move Up",
                tint = if (canMoveUp) TextSecondary else SurfaceBorder,
                modifier = Modifier.size(16.dp)
            )
        }
        IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(32.dp)) {
            Icon(
                Icons.Rounded.ArrowDownward,
                contentDescription = "Move Down",
                tint = if (canMoveDown) TextSecondary else SurfaceBorder,
                modifier = Modifier.size(16.dp)
            )
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = PurpleAccent, modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = StatusError, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun DimensionBar(label: String, score: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("$score%", style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(6.dp)),
            color = when {
                score >= 80 -> StatusSuccess
                score >= 50 -> PurpleAccent
                else -> StatusWarning
            },
            trackColor = SurfaceSecondary,
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
private fun NoteItemCard(
    note: StudyNoteItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    AmoledCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(text = note.category.label)
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = TextSecondary, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = StatusError, modifier = Modifier.size(16.dp))
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(note.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text("${note.subjectName} • ${note.topicTitle}", style = MaterialTheme.typography.labelSmall, color = PurpleAccent)
        Spacer(modifier = Modifier.height(4.dp))
        Text(note.content, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

private fun masteryColor(level: TopicMasteryLevel): Color = when (level) {
    TopicMasteryLevel.MASTERED -> StatusSuccess
    TopicMasteryLevel.STRONG -> Color(0xFF38BDF8)
    TopicMasteryLevel.LEARNING -> PurpleAccent
    TopicMasteryLevel.WEAK -> StatusWarning
    TopicMasteryLevel.NOT_STARTED -> TextMuted
}
