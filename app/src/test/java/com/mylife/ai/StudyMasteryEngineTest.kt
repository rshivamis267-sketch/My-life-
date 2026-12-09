package com.mylife.ai

import com.mylife.ai.domain.model.NoteCategory
import com.mylife.ai.domain.model.StudyNoteItem
import com.mylife.ai.domain.model.SubjectStatsItem
import com.mylife.ai.domain.model.TopicItemModel
import com.mylife.ai.domain.model.TopicMasteryLevel
import com.mylife.ai.domain.usecase.StudyMasteryEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyMasteryEngineTest {

    @Test
    fun evaluateTopicMastery_doesNotGrantMasteryFromUnderstandingAlone() {
        val summary = StudyMasteryEngine.evaluateTopicMastery(
            understanding = 100,
            recall = 20,
            practice = 0,
            retention = 10
        )
        assertEquals(TopicMasteryLevel.WEAK, summary.level)
        assertTrue(summary.overallScore < 50)
    }

    @Test
    fun evaluateTopicMastery_requiresAllFourDimensionsForMastered() {
        val strongButLowPractice = StudyMasteryEngine.evaluateTopicMastery(
            understanding = 95,
            recall = 90,
            practice = 40,
            retention = 90
        )
        assertEquals(TopicMasteryLevel.LEARNING, strongButLowPractice.level)

        val trulyMastered = StudyMasteryEngine.evaluateTopicMastery(
            understanding = 90,
            recall = 88,
            practice = 80,
            retention = 85
        )
        assertEquals(TopicMasteryLevel.MASTERED, trulyMastered.level)
    }

    @Test
    fun searchOffline_matchesSubjectsTopicsAndNotes() {
        val subject = SubjectStatsItem(
            id = 1L,
            name = "Polity",
            colorHex = "#A855F7",
            examImportance = 90,
            personalWeakness = 40,
            targetCompletionMillis = null,
            examTags = "UPSC, State PCS",
            orderIndex = 0,
            totalChapters = 1,
            completedChapters = 0,
            totalParts = 1,
            totalTopics = 1,
            completedTopics = 0,
            actualStudyMinutes = 60,
            pendingRevisions = 1,
            unresolvedMistakes = 0
        )
        val topic = TopicItemModel(
            id = 10L,
            partId = 1L,
            chapterId = 1L,
            subjectId = 1L,
            subjectName = "Polity",
            chapterName = "Fundamental Rights",
            partName = "Right to Equality",
            title = "Article 14",
            understandingScore = 80,
            recallScore = 55,
            practiceScore = 40,
            retentionScore = 65,
            difficultyLevel = 50,
            totalTimeSpentMinutes = 45,
            practiceQuestionsSolved = 15,
            isCompleted = false,
            lastStudiedAt = null,
            nextRevisionAt = null,
            orderIndex = 0,
            mastery = StudyMasteryEngine.evaluateTopicMastery(80, 55, 40, 65),
            notesCount = 1,
            completedRevisionsCount = 0,
            pendingRevisionsCount = 1
        )
        val note = StudyNoteItem(
            id = 5L,
            subjectId = 1L,
            chapterId = 1L,
            topicId = 10L,
            topicTitle = "Article 14",
            subjectName = "Polity",
            category = NoteCategory.IMPORTANT_FACT,
            title = "Rule of Law",
            content = "Equality before law comes from British origin",
            updatedAt = 1000L
        )

        val results = StudyMasteryEngine.searchOffline(
            rawQuery = "Equality",
            subjects = listOf(subject),
            chapters = emptyList(),
            parts = emptyList(),
            topics = listOf(topic),
            notes = listOf(note)
        )

        assertEquals(1, results.size)
        assertEquals("Rule of Law", results.first().title)
    }
}
