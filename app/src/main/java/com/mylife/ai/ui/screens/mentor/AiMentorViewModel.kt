package com.mylife.ai.ui.screens.mentor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.ai.AiContextPayload
import com.mylife.ai.ai.AiProvider
import com.mylife.ai.data.database.entity.StudySessionEntity
import com.mylife.ai.data.repository.MentorIntelligenceSnapshot
import com.mylife.ai.data.repository.SchedulerRepository
import com.mylife.ai.domain.scheduler.MicroTaskSuggestion
import com.mylife.ai.domain.scheduler.PlannedSlotProposal
import com.mylife.ai.domain.scheduler.RecoveryOptionPlan
import com.mylife.ai.domain.scheduler.RecoveryOptionType
import com.mylife.ai.domain.usecase.AntiProcrastinationNudge
import com.mylife.ai.domain.usecase.IntelligenceCoachEngine
import com.mylife.ai.domain.usecase.RegretMinimizationPick
import com.mylife.ai.domain.usecase.TomorrowProtectionSummary
import com.mylife.ai.utils.DateTimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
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

data class CoachIntelligenceUiState(
    val antiProcrastinationNudges: List<AntiProcrastinationNudge> = emptyList(),
    val dominoBlockedCount: Int = 0,
    val dominoSummary: String? = null,
    val tomorrowProtection: TomorrowProtectionSummary? = null,
    val regretMinimizer: RegretMinimizationPick? = null,
    val isCloudAiConfigured: Boolean = false
)

class AiMentorViewModel(
    private val schedulerRepository: SchedulerRepository,
    private val aiProvider: AiProvider? = null
) : ViewModel() {

    val snapshot: StateFlow<MentorIntelligenceSnapshot> = schedulerRepository
        .observeMentorIntelligenceSnapshot()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MentorIntelligenceSnapshot()
        )

    val coachState: StateFlow<CoachIntelligenceUiState> = snapshot
        .map { snap ->
            val nudges = IntelligenceCoachEngine.detectAntiProcrastinationNudges(snap.todaySessions)
            val regretPick = IntelligenceCoachEngine.pickRegretMinimizer(snap.rankedCandidates)

            val todayLocal = DateTimeUtils.parseDateKey(DateTimeUtils.todayDateKey())
            val tomorrowKey = DateTimeUtils.dateKeyFor(todayLocal.plusDays(1))
            val tomorrowMins = snap.upcomingWeekLoadByDate[tomorrowKey] ?: 0
            val capacityMins = (snap.settings.dailyAvailableHours * 60).coerceAtLeast(60)
            val unfinishedToday = snap.missedTodaySessions.size

            val tomorrowRec = when {
                tomorrowMins > capacityMins ->
                    "Tomorrow ($tomorrowKey) exceeds capacity (${DateTimeUtils.formatMinutes(tomorrowMins)} / ${DateTimeUtils.formatMinutes(capacityMins)}). Trim flexible tasks tonight."
                tomorrowMins == 0 && unfinishedToday > 0 ->
                    "Tomorrow is open. Carry over only the top 1–2 unfinished blocks so tomorrow stays realistic."
                tomorrowMins == 0 ->
                    "Tomorrow has no blocks scheduled yet. Pre-plan your first morning session tonight."
                else ->
                    "Tomorrow is balanced (${DateTimeUtils.formatMinutes(tomorrowMins)} / ${DateTimeUtils.formatMinutes(capacityMins)} capacity)."
            }

            val tomorrowProtection = TomorrowProtectionSummary(
                tomorrowDateKey = tomorrowKey,
                tomorrowPlannedMinutes = tomorrowMins,
                dailyCapacityMinutes = capacityMins,
                unfinishedTodayCount = unfinishedToday,
                isTomorrowSafe = tomorrowMins <= capacityMins,
                recommendation = tomorrowRec
            )

            val dominoSummary = if (snap.blockedByDependency.isNotEmpty()) {
                val prereqs = snap.blockedByDependency.mapNotNull { it.prerequisiteTitle }.distinct()
                "Domino Effect: ${snap.blockedByDependency.size} topic(s) blocked waiting on ${prereqs.take(2).joinToString(", ")}."
            } else null

            CoachIntelligenceUiState(
                antiProcrastinationNudges = nudges,
                dominoBlockedCount = snap.blockedByDependency.size,
                dominoSummary = dominoSummary,
                tomorrowProtection = tomorrowProtection,
                regretMinimizer = regretPick,
                isCloudAiConfigured = aiProvider?.getConfig()?.let { it.cloudEnabled && it.hasApiKey } == true
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CoachIntelligenceUiState()
        )

    private val _actionHistory = MutableStateFlow<List<String>>(emptyList())
    val actionHistory: StateFlow<List<String>> = _actionHistory.asStateFlow()

    private val _messages = MutableStateFlow(
        listOf(
            MentorChatMessage(
                id = 1L,
                fromUser = false,
                text = "MYLIFE AI Hybrid Mentor is ready (Offline-First Deterministic Engine active). All schedule changes require your confirmation and protect sleep & fixed commitments."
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
            val coach = coachState.value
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
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "Day Survival / Minimum Viable Day (2-Hour Plan):\n${formatProposalsSummary(mvdSlots)}\nReview and confirm to apply safely.",
                            proposedSlots = mvdSlots
                        )
                    }
                }

                lower.contains("yesterday") -> {
                    val regret = coach.regretMinimizer
                    val mvd = schedulerRepository.proposeMinimumViableDay(budgetMinutes = 120)
                    val msg = buildString {
                        append("Resetting cleanly after yesterday — never try to cram two full days into one.\n")
                        if (regret != null) append("\nRegret Minimizer #1: ${regret.title}\n${regret.reason}\n")
                        if (mvd.isNotEmpty()) append("\nRealistic Restart Plan:\n${formatProposalsSummary(mvd)}")
                    }
                    MentorChatMessage(id = nowId + 1, fromUser = false, text = msg.trim(), proposedSlots = mvd)
                }

                lower.contains("show my missed") -> {
                    if (snap.missedTodaySessions.isEmpty()) {
                        MentorChatMessage(id = nowId + 1, fromUser = false, text = "Zero missed sessions today!")
                    } else {
                        val lines = snap.missedTodaySessions.joinToString("\n") {
                            "• ${it.title} (${DateTimeUtils.formatMillisAsTime(it.plannedStartMillis)}, ${it.plannedDurationMinutes}m)"
                        }
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "Missed / Overdue Sessions Today (${snap.missedTodaySessions.size}):\n$lines",
                            recoveryOptions = snap.recoveryOptions
                        )
                    }
                }

                lower.contains("rescue") || lower.contains("behind schedule") || lower.contains("missed") -> {
                    if (snap.recoveryOptions.isEmpty()) {
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "No missed flexible sessions detected today. Fixed & completed sessions are always protected."
                        )
                    } else {
                        val summary = snap.recoveryOptions.joinToString("\n\n") { opt ->
                            "${opt.type.label}:\n${opt.summary}\nConsequence: ${opt.consequence}"
                        }
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "Time Collapse Recovery — ${snap.missedTodaySessions.size} overdue/missed session(s):\n\n$summary\n\nChoose an option to confirm:",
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
                                "Your workload is already realistic today (${DateTimeUtils.formatMinutes(snap.overplanningAudit.plannedStudyMinutes)} planned)."
                            } else {
                                "Compact 90-minute Minimum Viable Day suggestion:\n${formatProposalsSummary(mvd)}"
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
                                "Add at least one Subject or Topic in Study Vault so I can generate a priority-ranked plan."
                            } else {
                                "No free capacity left before sleep (${snap.settings.sleepTime})."
                            }
                        )
                    } else {
                        val dominoNote = coach.dominoSummary?.let { "\n$it" } ?: ""
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "Proposed Plan for Today (sleep & fixed commitments protected):\n${formatProposalsSummary(slots)}$dominoNote",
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
                        MentorChatMessage(id = nowId + 1, fromUser = false, text = "No topics found in Study Vault yet.")
                    } else {
                        val b = top.breakdown
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "Why \"${top.input.title}\" ranks #1 (${b.totalScore}/100):\n${b.explanation}"
                        )
                    }
                }

                lower.contains("revision") -> {
                    val revSlots = schedulerRepository.proposeRevisionPlan()
                    MentorChatMessage(
                        id = nowId + 1,
                        fromUser = false,
                        text = if (snap.dueRevisionsCount == 0) {
                            "Zero revisions are due today. You are caught up!"
                        } else if (revSlots.isEmpty()) {
                            "${snap.dueRevisionsCount} revision(s) due, but no open slot fits before ${snap.settings.sleepTime}."
                        } else {
                            "Prepared ${revSlots.size} revision block(s) for ${snap.dueRevisionsCount} due topic(s):\n${formatProposalsSummary(revSlots)}"
                        },
                        proposedSlots = revSlots
                    )
                }

                lower.contains("weak") -> {
                    val text = buildString {
                        append("Weakness & Lowest-Recall Analysis:\n")
                        append("• Unresolved Mistakes in Log: ${snap.unresolvedMistakesCount}\n")
                        if (snap.weakSubjectNames.isNotEmpty()) {
                            append("\nWeak Subjects:\n")
                            snap.weakSubjectNames.forEach { append("  - $it\n") }
                        }
                        if (snap.weakTopicSummaries.isNotEmpty()) {
                            append("\nWeakest Topics:\n")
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
                        text = "7-Day Schedule Load (Capacity: ${snap.settings.dailyAvailableHours}h/day):\n$lines",
                        recoveryOptions = listOfNotNull(weeklyOpt)
                    )
                }

                else -> {
                    // Optional minimal-context Cloud AI assist ONLY if explicitly configured by user
                    val minimalContext = "Subjects: ${snap.totalSubjects}, Topics: ${snap.totalTopics}, " +
                        "Today Sessions: ${snap.todaySessions.size}, Missed: ${snap.missedTodaySessions.size}, " +
                        "Due Revisions: ${snap.dueRevisionsCount}, Top Priority: ${snap.rankedCandidates.firstOrNull()?.input?.title ?: "None"}."

                    val cloudAssist = aiProvider?.assist(command, AiContextPayload(minimalContext))
                    if (cloudAssist != null && cloudAssist.usedCloudAi && cloudAssist.text.isNotBlank()) {
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "${cloudAssist.text}\n\n[Optional Cloud AI Assist — local schedule unchanged]"
                        )
                    } else {
                        val top = snap.rankedCandidates.firstOrNull()
                        MentorChatMessage(
                            id = nowId + 1,
                            fromUser = false,
                            text = "Live Local Study Snapshot:\n" +
                                "• Subjects: ${snap.totalSubjects} | Topics: ${snap.totalTopics}\n" +
                                "• Today: ${snap.todaySessions.size} block(s) (${snap.missedTodaySessions.size} overdue)\n" +
                                "• Due Revisions: ${snap.dueRevisionsCount} | Open Mistakes: ${snap.unresolvedMistakesCount}\n" +
                                (top?.let { "• #1 Priority: ${it.input.title} (${it.breakdown.totalScore}/100)\n" } ?: "") +
                                (coach.tomorrowProtection?.let { "• Tomorrow: ${it.recommendation}" } ?: "")
                        )
                    }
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
            recordHistory("Applied ${saved.size} planned block(s) at ${DateTimeUtils.formatMillisAsTime(System.currentTimeMillis())}")
            val s = snapshot.value.settings
            onApplied(saved, s.preSessionReminderMinutes, s.notificationsEnabled)
            appendMessage(
                MentorChatMessage(
                    id = System.currentTimeMillis(),
                    fromUser = false,
                    text = "Confirmed & Applied: ${saved.size} study block(s) added/updated safely."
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
            recordHistory("Applied ${plan.type.label} (${saved.size} moved, $deferred deferred)")
            val s = snapshot.value.settings
            onApplied(saved, deferred, s.preSessionReminderMinutes, s.notificationsEnabled)
            appendMessage(
                MentorChatMessage(
                    id = System.currentTimeMillis(),
                    fromUser = false,
                    text = "Applied ${plan.type.label}: ${saved.size} rescheduled, $deferred deferred. Fixed & completed sessions protected."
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
            recordHistory("Scheduled ${micro.suggestedMinutes}m Invisible Time Bank microtask")
            val s = snapshot.value.settings
            onScheduled(saved, s.preSessionReminderMinutes, s.notificationsEnabled)
        }
    }

    private fun recordHistory(entry: String) {
        _actionHistory.update { (listOf(entry) + it).take(20) }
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
