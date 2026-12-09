package com.mylife.ai.ui.screens.mentor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.repository.MentorIntelligenceSnapshot
import com.mylife.ai.data.repository.SchedulerRepository
import com.mylife.ai.domain.scheduler.MicroTaskSuggestion
import com.mylife.ai.domain.scheduler.PlannedSlotProposal
import com.mylife.ai.domain.scheduler.RecoveryOptionPlan
import com.mylife.ai.domain.scheduler.RecoveryOptionType
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MentorChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val proposedSlots: List<PlannedSlotProposal> = emptyList(),
    val recoveryOptions: List<RecoveryOptionPlan> = emptyList(),
    val actionApplied: Boolean = false
)

class AiMentorViewModel(
    private val schedulerRepository: SchedulerRepository
) : ViewModel() {

    val snapshot: StateFlow<MentorIntelligenceSnapshot> = schedulerRepository
        .observeMentorIntelligenceSnapshot()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MentorIntelligenceSnapshot()
        )

    private val _messages = MutableStateFlow(
        listOf(
            MentorChatMessage(
                id = 1L,
                fromUser = false,
                text = "MYLIFE AI Deterministic Scheduling Engine is active (100% Offline). Tap any command below to analyze your real study database, plan your day, or recover missed sessions safely."
            )
        )
    )
    val messages: StateFlow<List<MentorChatMessage>> = _messages.asStateFlow()

    fun sendCommand(rawCommand: String) {
        val command = rawCommand.trim()
        if (command.isEmpty()) return

        val nowId = System.currentTimeMillis()
        appendMessage(MentorChatMessage(id = nowId, fromUser = true, text = command))

        viewModelScope.launch {
            val snap = schedulerRepository.getSnapshotOnce()
            val lower = command.lowercase()

            val reply = when {
                lower.contains("only 2 hours") || lower.contains("minimum viable") || lower.contains("short day") -> {
                    val mvdSlots = schedulerRepository.proposeMinimumViableDay(budgetMinutes = 120)
                    if (mvdSlots.isEmpty()) {
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "No open slots or study topics found for a 2-hour Minimum Viable Day. Add at least one subject/topic or free up time before sleep (${snap.settings.sleepTime})."
                        )
                    } else {
                        val details = formatProposalsSummary(mvdSlots)
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "Minimum Viable Day (2-Hour Consistency Plan):\n$details\nReview and tap Confirm to add these blocks safely.",
                            proposedSlots = mvdSlots
                        )
                    }
                }

                lower.contains("rescue") || lower.contains("behind schedule") || lower.contains("missed") -> {
                    if (snap.recoveryOptions.isEmpty()) {
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "No missed flexible sessions detected today (${snap.missedTodaySessions.size} missed total). Fixed and completed sessions are always protected."
                        )
                    } else {
                        val summary = snap.recoveryOptions.joinToString("\n\n") { opt ->
                            "${opt.type.label}:\n${opt.summary}\nConsequence: ${opt.consequence}"
                        }
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "Time Collapse Recovery — ${snap.missedTodaySessions.size} overdue/missed session(s) detected:\n\n$summary\n\nChoose one option below to apply:",
                            recoveryOptions = snap.recoveryOptions
                        )
                    }
                }

                lower.contains("reduce") && lower.contains("workload") -> {
                    val reduceOpt = snap.recoveryOptions.firstOrNull { it.type == RecoveryOptionType.REDUCE_WORKLOAD }
                    if (reduceOpt != null) {
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "${reduceOpt.title}:\n${reduceOpt.summary}\nConsequence: ${reduceOpt.consequence}",
                            recoveryOptions = listOf(reduceOpt)
                        )
                    } else {
                        val mvd = schedulerRepository.proposeMinimumViableDay(budgetMinutes = 90)
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = if (mvd.isEmpty()) {
                                "Your workload is already light today (${DateTimeUtils.formatMinutes(snap.overplanningAudit.plannedStudyMinutes)} planned)."
                            } else {
                                "Light 90-minute Minimum Viable Day suggestion:\n${formatProposalsSummary(mvd)}"
                            },
                            proposedSlots = mvd
                        )
                    }
                }

                lower.contains("plan my day") -> {
                    val slots = schedulerRepository.proposeDayPlan()
                    if (slots.isEmpty()) {
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = if (snap.totalSubjects == 0 && snap.totalTopics == 0) {
                                "Add at least one Subject or Topic in Study Vault so I can calculate a real priority-ranked plan."
                            } else {
                                "Your remaining waking window before ${snap.settings.sleepTime} has no free capacity left (${DateTimeUtils.formatMinutes(snap.overplanningAudit.plannedStudyMinutes)} already planned)."
                            }
                        )
                    } else {
                        val blockedNote = if (snap.blockedByDependency.isNotEmpty()) {
                            "\nBlocked by prerequisites: ${snap.blockedByDependency.size} topic(s) skipped until prerequisites complete."
                        } else ""
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "Proposed Plan for Today (sleep & fixed commitments protected):\n${formatProposalsSummary(slots)}$blockedNote",
                            proposedSlots = slots
                        )
                    }
                }

                lower.contains("what should i study") || lower.contains("study now") -> {
                    val win = snap.collisionResolution
                    if (win == null) {
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "No eligible topics or revisions exist in your database yet. Add a subject or topic in Study Vault first."
                        )
                    } else {
                        val b = win.winner.breakdown
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "Top Priority Right Now: ${win.winner.input.title}\n" +
                                "${win.reason}\n\n" +
                                "Formula Breakdown:\n" +
                                "• Importance (25%): ${"%.1f".format(b.importanceComponent)}\n" +
                                "• Weakness (20%): ${"%.1f".format(b.weaknessComponent)}\n" +
                                "• Revision (20%): ${"%.1f".format(b.revisionComponent)}\n" +
                                "• Deadline (15%): ${"%.1f".format(b.deadlineComponent)}\n" +
                                "• Dependency (10%): ${"%.1f".format(b.dependencyComponent)}\n" +
                                "• Forgetting Risk (10%): ${"%.1f".format(b.forgettingComponent)}"
                        )
                    }
                }

                lower.contains("why") && lower.contains("important") -> {
                    val top = snap.rankedCandidates.firstOrNull()
                    if (top == null) {
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "No topics found in Study Vault yet to evaluate importance."
                        )
                    } else {
                        val b = top.breakdown
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "Why \"${top.input.title}\" ranks #1 (${b.totalScore}/100):\n${b.explanation}\n" +
                                "Exam Importance: ${top.input.examImportance}% | Weakness: ${top.input.personalWeakness}% | Revision Urgency: ${top.input.revisionUrgency}% | Forgetting Risk: ${top.input.forgettingRisk}%."
                        )
                    }
                }

                lower.contains("revision") -> {
                    val revSlots = schedulerRepository.proposeRevisionPlan()
                    MentorChatMessage(
                        id = nowId + 1,
                        fromUser = false,
                        text = if (snap.dueRevisionsCount == 0) {
                            "Zero revisions are due today. Great job staying caught up!"
                        } else if (revSlots.isEmpty()) {
                            "${snap.dueRevisionsCount} revision(s) are due, but no open slot fits before sleep (${snap.settings.sleepTime})."
                        } else {
                            "Prepared ${revSlots.size} revision block(s) for ${snap.dueRevisionsCount} due topic(s):\n${formatProposalsSummary(revSlots)}"
                        },
                        proposedSlots = revSlots
                    )
                }

                lower.contains("weak") -> {
                    val text = buildString {
                        append("Real Weakness Analysis from Local Database:\n")
                        append("• Unresolved Mistakes in Log: ${snap.unresolvedMistakesCount}\n")
                        if (snap.weakSubjectNames.isNotEmpty()) {
                            append("\nWeak Subjects:\n")
                            snap.weakSubjectNames.forEach { append("  - $it\n") }
                        }
                        if (snap.weakTopicSummaries.isNotEmpty()) {
                            append("\nLowest-Recall Topics:\n")
                            snap.weakTopicSummaries.forEach { append("  - $it\n") }
                        }
                        if (snap.weakSubjectNames.isEmpty() && snap.weakTopicSummaries.isEmpty() && snap.unresolvedMistakesCount == 0) {
                            append("\nNo weak subjects, topics, or mistakes logged yet.")
                        }
                    }
                    MentorChatMessage(id = nowId + 1, fromUser = false, text = text.trim())
                }

                lower.contains("next week") || lower.contains("optimize") -> {
                    val lines = snap.upcomingWeekLoadByDate.entries.joinToString("\n") { (day, mins) ->
                        val cap = snap.settings.dailyAvailableHours * 60
                        val tag = if (mins > cap) " [OVERLOADED]" else if (mins == 0) " [OPEN]" else ""
                        "• ${DateTimeUtils.formatDateKeyDisplay(day)}: ${DateTimeUtils.formatMinutes(mins)}$tag"
                    }
                    val weeklyOpt = snap.recoveryOptions.firstOrNull { it.type == RecoveryOptionType.WEEKLY_RECOVERY }
                    MentorChatMessage(
                        id = nowId + 1,
                        fromUser = false,
                        text = "7-Day Schedule Load Overview (Capacity: ${snap.settings.dailyAvailableHours}h/day):\n$lines",
                        recoveryOptions = listOfNotNull(weeklyOpt)
                    )
                }

                else -> {
                    val top = snap.rankedCandidates.firstOrNull()
                    MentorChatMessage(
                        id = nowId + 1,
                        fromUser = false,
                        text = "Live Study Snapshot:\n" +
                            "• Subjects: ${snap.totalSubjects} | Topics: ${snap.totalTopics}\n" +
                            "• Today's Blocks: ${snap.todaySessions.size} (${snap.missedTodaySessions.size} overdue)\n" +
                            "• Due Revisions: ${snap.dueRevisionsCount} | Open Mistakes: ${snap.unresolvedMistakesCount}\n" +
                            (top?.let { "• #1 Priority: ${it.input.title} (${it.breakdown.totalScore}/100)\n" } ?: "") +
                            "Try commands like: \"Plan my day\", \"Rescue my day\", \"What should I study now?\", or \"I have only 2 hours today\"."
                    )
                }
            }
            appendMessage(reply)
        }
    }

    fun confirmApplyProposals(
        messageId: Long,
        proposals: List<PlannedSlotProposal>,
        onApplied: (List<StudySessionEntity>, Int, Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val saved = schedulerRepository.applySlotProposals(proposals)
            markMessageApplied(messageId)
            val s = snapshot.value.settings
            onApplied(saved, s.preSessionReminderMinutes, s.notificationsEnabled)
            appendMessage(
                MentorChatMessage(
                    id = System.currentTimeMillis(),
                    fromUser = false,
                    text = "Confirmed & Applied: ${saved.size} study block(s) added/updated in your timetable safely."
                )
            )
        }
    }

    fun confirmApplyRecovery(
        messageId: Long,
        plan: RecoveryOptionPlan,
        onApplied: (List<StudySessionEntity>, Int, Int, Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val (saved, deferred) = schedulerRepository.applyRecoveryOption(plan)
            markMessageApplied(messageId)
            val s = snapshot.value.settings
            onApplied(saved, deferred, s.preSessionReminderMinutes, s.notificationsEnabled)
            appendMessage(
                MentorChatMessage(
                    id = System.currentTimeMillis(),
                    fromUser = false,
                    text = "Applied ${plan.type.label}: ${saved.size} session(s) rescheduled, $deferred deferred/skipped. Fixed & completed sessions untouched."
                )
            )
        }
    }

    fun confirmScheduleMicroTask(
        micro: MicroTaskSuggestion,
        onScheduled: (StudySessionEntity, Int, Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val saved = schedulerRepository.scheduleMicroTask(micro)
            val s = snapshot.value.settings
            onScheduled(saved, s.preSessionReminderMinutes, s.notificationsEnabled)
        }
    }

    private fun appendMessage(msg: MentorChatMessage) {
        _messages.update { it + msg }
    }

    private fun markMessageApplied(messageId: Long) {
        _messages.update { list ->
            list.map { if (it.id == messageId) it.copy(actionApplied = true) else it }
        }
    }

    private fun formatProposalsSummary(proposals: List<PlannedSlotProposal>): String {
        return proposals.joinToString("\n") { slot ->
            "• ${DateTimeUtils.formatMillisAsTime(slot.startMillis)} - ${DateTimeUtils.formatMillisAsTime(slot.endMillis)}: " +
                "${slot.title} (${slot.durationMinutes}m, P${slot.priorityScore})"
        }
    }
}
