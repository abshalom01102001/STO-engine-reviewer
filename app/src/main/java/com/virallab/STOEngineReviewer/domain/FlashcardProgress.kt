package com.virallab.STOEngineReviewer.domain

import com.virallab.STOEngineReviewer.data.model.Question
import kotlin.random.Random

/** Pure helpers for flashcard progression, kept in domain for JVM unit tests. */
object FlashcardProgress {

    fun buildCards(
        allQuestions: List<Question>,
        needsReview: Set<String>,
        onlyReview: Boolean,
        random: Random = Random.Default
    ): List<Question> {
        val source = if (onlyReview) allQuestions.filter { it.id in needsReview } else allQuestions
        return source.shuffled(random)
    }

    fun mark(
        needsReview: Set<String>,
        questionId: String,
        markAsNeedsReview: Boolean
    ): Set<String> {
        return needsReview.toMutableSet().apply {
            if (markAsNeedsReview) add(questionId) else remove(questionId)
        }
    }

    fun nextIndex(current: Int, size: Int): Int = (current + 1).coerceAtMost(size)

    fun previousIndex(current: Int): Int = (current - 1).coerceAtLeast(0)
}
