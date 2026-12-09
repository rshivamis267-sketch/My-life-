package com.mylife.ai.domain.scheduler

import com.mylife.ai.domain.model.ElasticityType
import com.mylife.ai.domain.model.TaskType

data class PriorityWeights(
    val examImportance: Double = 0.25,
    val personalWeakness: Double = 0.20,
    val revisionUrgency: Double = 0.20,
    val deadlineUrgency: Double = 0.15,
    val learningDependency: Double = 0.10,
    val forgettingRisk: Double = 0.10
)

data class PriorityInput(
    val key: String,
    val title: String,
    val subjectId: Long? = null,
    val subjectName: String? = null,
    val topicId: Long? = null,
    val taskType: TaskType = TaskType.STUDY,
    val elasticityType: ElasticityType = ElasticityType.FLEXIBLE,
    val estimatedMinutes: Int = 45,
    val examImportance: Int = 50,
    val personalWeakness: Int = 50,
    val revisionUrgency: Int = 0,
    val deadlineDaysRemaining: Int? = null,
    val dependencyReadiness: Int = 100,
    val forgettingRisk: Int = 0,
    val isBlockedByPrerequisite: Boolean = false,
    val prerequisiteTitle: String? = null
)

data class PriorityScoreBreakdown(
    val totalScore: Int,
    val importanceComponent: Double,
    val weaknessComponent: Double,
    val revisionComponent: Double,
    val deadlineComponent: Double,
    val dependencyComponent: Double,
    val forgettingComponent: Double,
    val explanation: String
)

data class ScoredCandidate(
    val input: PriorityInput,
    val breakdown: PriorityScoreBreakdown
)

data class CollisionResolution(
    val winner: ScoredCandidate,
    val runnerUp: ScoredCandidate?,
    val reason: String
)

data class TimeWindow(
    val startMillis: Long,
    val endMillis: Long
) {
    val durationMinutes: Int
        get() = ((endMillis - startMillis).coerceAtLeast(0L) / 60_000L).toInt()
}

data class PlannedSlotProposal(
    val title: String,
    val subjectId: Long? = null,
    val subjectName: String? = null,
    val topicId: Long? = null,
    val taskType: TaskType = TaskType.STUDY,
    val elasticityType: ElasticityType = ElasticityType.FLEXIBLE,
    val priorityScore: Int,
    val dateKey: String,
    val startMillis: Long,
    val endMillis: Long,
    val durationMinutes: Int,
    val reason: String,
    val existingSessionId: Long? = null
)

enum class RecoveryOptionType(val label: String) {
    SMART_RESCHEDULE("A. Smart Reschedule"),
    REDUCE_WORKLOAD("B. Reduce Today's Workload"),
    WEEKLY_RECOVERY("C. Move to Weekly Recovery")
}

data class RecoveryOptionPlan(
    val type: RecoveryOptionType,
    val title: String,
    val summary: String,
    val consequence: String,
    val proposals: List<PlannedSlotProposal> = emptyList(),
    val deferredSessionIds: List<Long> = emptyList()
)

data class MicroTaskSuggestion(
    val dateKey: String,
    val startMillis: Long,
    val endMillis: Long,
    val availableMinutes: Int,
    val suggestedMinutes: Int,
    val title: String,
    val category: String,
    val reason: String
)

data class OverplanningAudit(
    val isOverplanned: Boolean,
    val plannedStudyMinutes: Int,
    val dailyCapacityMinutes: Int,
    val warnings: List<String>
)
