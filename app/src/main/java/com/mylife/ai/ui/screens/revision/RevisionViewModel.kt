package com.mylife.ai.ui.screens.revision

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mylife.ai.data.repository.RevisionRepository
import com.mylife.ai.domain.model.RecallRating
import com.mylife.ai.domain.revision.RevisionEngine
import com.mylife.ai.domain.revision.RevisionHubData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RevisionViewModel(
    private val revisionRepository: RevisionRepository
) : ViewModel() {

    val hubData: StateFlow<RevisionHubData> = revisionRepository
        .observeRevisionHubData()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RevisionHubData()
        )

    fun submitGuidedRecall(
        revisionId: Long,
        rating: RecallRating,
        practiceQuestionsNow: Int,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            val decision = revisionRepository.completeGuidedRevision(
                revisionId = revisionId,
                rating = rating,
                practiceQuestionsSolvedNow = practiceQuestionsNow
            )
            if (decision != null) {
                onDone(decision.explanation)
            } else {
                onDone("Could not save revision record.")
            }
        }
    }

    fun rescheduleRevision(
        revisionId: Long,
        daysFromNow: Int,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            revisionRepository.rescheduleRevision(revisionId, daysFromNow)
            val label = if (daysFromNow == 0) "today" else "+${daysFromNow} day(s)"
            onDone("Revision rescheduled to $label.")
        }
    }

    fun saveCustomConfig(
        intervalsCsv: String,
        maxPerDay: Int,
        onDone: (String) -> Unit
    ) {
        val updated = revisionRepository.updateConfig(intervalsCsv, maxPerDay)
        onDone(
            "Saved intervals: [${RevisionEngine.formatIntervalsCsv(updated.intervalsDays)}] (Max ${updated.maxRevisionsPerDay}/day)."
        )
    }
}
