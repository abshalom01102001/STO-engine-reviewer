package com.virallab.STOEngineReviewer.domain

import com.virallab.STOEngineReviewer.data.model.OptionChoice
import com.virallab.STOEngineReviewer.data.model.Question
import kotlin.random.Random

/**
 * A question prepared for a quiz attempt: options are shuffled for display.
 * The correct answer is always the option whose originalKey == question.correctOptionId ("A"),
 * but its displayed position is random.
 */
data class QuizQuestion(
    val questionId: String,
    val prompt: String,
    val shuffledOptions: List<DisplayedOption>,
    val correctOptionKey: String
) {
    val correctOption: DisplayedOption
        get() = shuffledOptions.first { it.originalKey == correctOptionKey }
}

data class DisplayedOption(
    val originalKey: String, // "A","B","C","D" - stable identity
    val text: String,
    val displayLabel: String // "A","B","C","D" shown to user (by position)
)

data class QuizAnswer(
    val questionId: String,
    val selectedOriginalKey: String,
    val correctOriginalKey: String,
    val isCorrect: Boolean
)

data class QuizSessionState(
    val deckId: String,
    val questions: List<QuizQuestion>,
    val currentIndex: Int = 0,
    val answers: Map<String, QuizAnswer> = emptyMap(), // questionId -> answer
    val isFinished: Boolean = false
) {
    val total: Int get() = questions.size
    val currentQuestion: QuizQuestion? get() = questions.getOrNull(currentIndex)
    val answeredCount: Int get() = answers.size
    val score: Int get() = answers.values.count { it.isCorrect }
    val wrongCount: Int get() = answers.values.count { !it.isCorrect }
    val missedQuestionIds: Set<String> get() = answers.filterValues { !it.isCorrect }.keys

    fun answerFor(questionId: String): QuizAnswer? = answers[questionId]
}

object QuizEngine {

    /**
     * Build a quiz session from questions. Shuffles option display order per question.
     * The question order is preserved (deck order) unless [shuffleQuestions] is true.
     */
    fun createSession(
        deckId: String,
        questions: List<Question>,
        shuffleQuestions: Boolean = false,
        random: Random = Random.Default
    ): QuizSessionState {
        val ordered = if (shuffleQuestions) questions.shuffled(random) else questions
        val quizQuestions = ordered.map { q -> prepareQuestion(q, random) }
        return QuizSessionState(deckId = deckId, questions = quizQuestions)
    }

    fun prepareQuestion(question: Question, random: Random = Random.Default): QuizQuestion {
        val base = question.orderedOptions().ifEmpty {
            // Defensive fallback: ensure 4 slots exist
            listOf("A", "B", "C", "D").map { OptionChoice(it, "") }
        }
        val shuffled = base.shuffled(random)
        val displayLabels = listOf("A", "B", "C", "D")
        val displayed = shuffled.mapIndexed { index, opt ->
            DisplayedOption(
                originalKey = opt.key,
                text = opt.text.ifBlank { "[Text missing in source PDF]" },
                displayLabel = displayLabels.getOrElse(index) { (index + 1).toString() }
            )
        }
        return QuizQuestion(
            questionId = question.id,
            prompt = question.question,
            shuffledOptions = displayed,
            correctOptionKey = question.correctOptionId
        )
    }

    /**
     * Record an answer for the current question. Only the first answer per question counts.
     */
    fun submitAnswer(state: QuizSessionState, selectedOriginalKey: String): QuizSessionState {
        val q = state.currentQuestion ?: return state
        if (state.answers.containsKey(q.questionId)) return state // locked
        val isCorrect = selectedOriginalKey == q.correctOptionKey
        val answer = QuizAnswer(
            questionId = q.questionId,
            selectedOriginalKey = selectedOriginalKey,
            correctOriginalKey = q.correctOptionKey,
            isCorrect = isCorrect
        )
        return state.copy(answers = state.answers + (q.questionId to answer))
    }

    fun next(state: QuizSessionState): QuizSessionState {
        val nextIndex = state.currentIndex + 1
        return if (nextIndex >= state.total) {
            state.copy(isFinished = true)
        } else {
            state.copy(currentIndex = nextIndex)
        }
    }

    /**
     * Build a retry session containing only the missed questions from the source deck.
     */
    fun createRetryMissedSession(
        deckId: String,
        allQuestions: List<Question>,
        missedIds: Set<String>,
        random: Random = Random.Default
    ): QuizSessionState {
        val missed = allQuestions.filter { it.id in missedIds }
        return createSession(deckId = deckId, questions = missed, shuffleQuestions = false, random = random)
    }

    fun scorePercent(score: Int, total: Int): Int {
        if (total <= 0) return 0
        return ((score.toDouble() / total.toDouble()) * 100.0).toInt()
    }
}
