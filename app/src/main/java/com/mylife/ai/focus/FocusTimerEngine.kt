package com.mylife.ai.focus

import com.mylife.ai.data.database.entity.FocusSessionEntity
import com.mylife.ai.domain.model.FocusState

data class FocusLiveMetrics(
    val totalPlannedSeconds: Long,
    val elapsedActiveSeconds: Long,
    val remainingSeconds: Long,
    val pausedSeconds: Long,
    val completionPercent: Int,
    val progressFraction: Float,
    val nextBreakCountdownMinutes: Int,
    val isGoalReached: Boolean,
    val estimatedEndMillis: Long
)

object FocusTimerEngine {

    private const val PRIVATE_LOCK_TAG = "[PrivateLock]"

    /**
     * Single deterministic source of truth for Focus Mode screen, notification shade,
     * lock-screen status, and post-reboot recovery.
     * Paused time is NEVER counted as active focus time.
     */
    fun computeLiveMetrics(
        focus: FocusSessionEntity,
        nowMillis: Long,
        breakIntervalMinutes: Int = parseBreakIntervalMinutes(focus.objective)
    ): FocusLiveMetrics {
        val runningActiveDelta = if (focus.status == FocusState.ACTIVE) {
            ((nowMillis - focus.startedAtMillis).coerceAtLeast(0L)) / 1000L
        } else {
            0L
        }

        val runningPausedDelta = if (focus.status == FocusState.PAUSED) {
            ((nowMillis - focus.startedAtMillis).coerceAtLeast(0L)) / 1000L
        } else {
            0L
        }

        val totalPlanned = focus.plannedDurationSeconds.coerceAtLeast(1L)
        val elapsedActive = (focus.activeDurationSeconds + runningActiveDelta).coerceAtLeast(0L)
        val pausedTotal = (focus.pausedDurationSeconds + runningPausedDelta).coerceAtLeast(0L)
        val remaining = (totalPlanned - elapsedActive).coerceAtLeast(0L)

        val fraction = (elapsedActive.toFloat() / totalPlanned.toFloat()).coerceIn(0f, 1f)
        val percent = (fraction * 100f).toInt().coerceIn(0, 100)

        val nextBreakMinutes = if (breakIntervalMinutes <= 0 || remaining == 0L) {
            0
        } else {
            val intervalSec = breakIntervalMinutes * 60L
            val secUntilBreak = intervalSec - (elapsedActive % intervalSec)
            ((secUntilBreak + 59L) / 60L).toInt().coerceAtLeast(1)
        }

        val estimatedEnd = nowMillis + (remaining * 1000L)

        return FocusLiveMetrics(
            totalPlannedSeconds = totalPlanned,
            elapsedActiveSeconds = elapsedActive,
            remainingSeconds = remaining,
            pausedSeconds = pausedTotal,
            completionPercent = percent,
            progressFraction = fraction,
            nextBreakCountdownMinutes = nextBreakMinutes,
            isGoalReached = remaining == 0L,
            estimatedEndMillis = estimatedEnd
        )
    }

    fun encodeSessionObjective(
        userObjective: String,
        breakIntervalMinutes: Int,
        interruptionPolicy: String,
        hideDetailsOnLockScreen: Boolean
    ): String {
        val clean = userObjective.trim().ifBlank { "Deep uninterrupted study" }
        val breakPart = if (breakIntervalMinutes > 0) "Break:${breakIntervalMinutes}m" else "Break:Off"
        val privacyPart = if (hideDetailsOnLockScreen) " $PRIVATE_LOCK_TAG" else ""
        return "$clean | $breakPart | Interruptions:$interruptionPolicy$privacyPart"
    }

    fun cleanDisplayObjective(rawObjective: String): String {
        return rawObjective
            .replace(PRIVATE_LOCK_TAG, "")
            .substringBefore(" | Break:")
            .trim()
            .ifBlank { "Deep uninterrupted study" }
    }

    fun parseBreakIntervalMinutes(rawObjective: String): Int {
        if (rawObjective.contains("Break:Off", ignoreCase = true)) return 0
        val regex = Regex("Break:(\\d+)m", RegexOption.IGNORE_CASE)
        val match = regex.find(rawObjective)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 120) ?: 25
    }

    fun isLockScreenPrivacyEnabled(rawObjective: String): Boolean {
        return rawObjective.contains(PRIVATE_LOCK_TAG, ignoreCase = true)
    }
}
