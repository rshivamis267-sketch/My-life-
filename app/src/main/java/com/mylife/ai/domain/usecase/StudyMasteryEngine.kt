package com.mylife.ai.domain.usecase

import com.mylife.ai.domain.model.ChapterStatsItem
import com.mylife.ai.domain.model.GlobalStudySearchResult
import com.mylife.ai.domain.model.PartStatsItem
import com.mylife.ai.domain.model.StudyNoteItem
import com.mylife.ai.domain.model.SubjectStatsItem
import com.mylife.ai.domain.model.TopicItemModel
import com.mylife.ai.domain.model.TopicMasteryLevel
import com.mylife.ai.domain.model.TopicMasterySummary

object StudyMasteryEngine {

    /**
     * Evaluates true topic mastery across 4 separate dimensions (0-100):
     * Understanding (30%), Recall (30%), Practice (20%), Retention (20%).
     * A topic is NEVER considered Mastered merely from a single reading or one high score;
     * all four dimensions must meet minimum mastery standards.
     */
    fun evaluateTopicMastery(
        understanding: Int,
        recall: Int,
        practice: Int,
        retention: Int
    ): TopicMasterySummary {
        val u = understanding.coerceIn(0, 100)
        val r = recall.coerceIn(0, 100)
        val p = practice.coerceIn(0, 100)
        val ret = retention.coerceIn(0, 100)

        if (u == 0 && r == 0 && p == 0 && ret == 0) {
            return TopicMasterySummary(overallScore = 0, level = TopicMasteryLevel.NOT_STARTED)
        }

        val weighted = ((u * 0.30) + (r * 0.30) + (p * 0.20) + (ret * 0.20)).toInt().coerceIn(0, 100)
        val minDimension = minOf(u, r, p, ret)

        val level = when {
            weighted >= 85 && minDimension >= 70 -> TopicMasteryLevel.MASTERED
            weighted >= 70 && minDimension >= 50 -> TopicMasteryLevel.STRONG
            weighted >= 40 -> TopicMasteryLevel.LEARNING
            else -> TopicMasteryLevel.WEAK
        }

        return TopicMasterySummary(overallScore = weighted, level = level)
    }

    fun searchOffline(
        rawQuery: String,
        subjects: List<SubjectStatsItem>,
        chapters: List<ChapterStatsItem>,
        parts: List<PartStatsItem>,
        topics: List<TopicItemModel>,
        notes: List<StudyNoteItem>
    ): List<GlobalStudySearchResult> {
        val q = rawQuery.trim()
        if (q.isEmpty()) return emptyList()

        val subjectsById = subjects.associateBy { it.id }
        val chaptersById = chapters.associateBy { it.id }
        val results = mutableListOf<GlobalStudySearchResult>()

        subjects.filter {
            it.name.contains(q, ignoreCase = true) || it.examTags.contains(q, ignoreCase = true)
        }.forEach { subject ->
            results.add(
                GlobalStudySearchResult(
                    matchType = "Subject",
                    title = subject.name,
                    subtitle = "${subject.totalChapters} chapters • ${subject.totalTopics} topics" +
                        if (subject.examTags.isNotBlank()) " • ${subject.examTags}" else "",
                    subjectId = subject.id
                )
            )
        }

        chapters.filter { it.name.contains(q, ignoreCase = true) }.forEach { chapter ->
            results.add(
                GlobalStudySearchResult(
                    matchType = "Chapter",
                    title = chapter.name,
                    subtitle = subjectsById[chapter.subjectId]?.name ?: "Subject",
                    subjectId = chapter.subjectId,
                    chapterId = chapter.id
                )
            )
        }

        parts.filter { it.name.contains(q, ignoreCase = true) }.forEach { part ->
            val sub = subjectsById[part.subjectId]?.name ?: "Subject"
            val ch = chaptersById[part.chapterId]?.name ?: "Chapter"
            results.add(
                GlobalStudySearchResult(
                    matchType = "Part",
                    title = part.name,
                    subtitle = "$sub -> $ch",
                    subjectId = part.subjectId,
                    chapterId = part.chapterId,
                    partId = part.id
                )
            )
        }

        topics.filter { it.title.contains(q, ignoreCase = true) }.forEach { topic ->
            results.add(
                GlobalStudySearchResult(
                    matchType = "Topic",
                    title = topic.title,
                    subtitle = "${topic.subjectName} -> ${topic.chapterName} • Mastery ${topic.mastery.overallScore}%",
                    subjectId = topic.subjectId,
                    chapterId = topic.chapterId,
                    partId = topic.partId,
                    topicId = topic.id
                )
            )
        }

        notes.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.content.contains(q, ignoreCase = true) ||
                it.category.label.contains(q, ignoreCase = true)
        }.forEach { note ->
            results.add(
                GlobalStudySearchResult(
                    matchType = note.category.label,
                    title = note.title.ifBlank { note.content.take(40) },
                    subtitle = "${note.subjectName} -> ${note.topicTitle}",
                    subjectId = note.subjectId,
                    chapterId = note.chapterId,
                    topicId = note.topicId
                )
            )
        }

        return results
    }
}
