package com.virallab.STOEngineReviewer

import com.virallab.STOEngineReviewer.data.model.Question
import com.virallab.STOEngineReviewer.data.repository.DeckRepository
import com.virallab.STOEngineReviewer.domain.FlashcardProgress
import com.virallab.STOEngineReviewer.domain.QuizEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class AppUnitTests {

    private fun deckJsonPath(n: Int): String =
        File("src/main/assets/decks/e$n.json").absolutePath

    private fun loadDeck(n: Int) = DeckRepository.parseDeck(File(deckJsonPath(n)).readText(Charsets.UTF_8))

    @Test
    fun `loads all 17 engine decks with 4 options each and A correct`() {
        val allDecks = (1..17).map { loadDeck(it) }
        assertEquals(17, allDecks.size)
        var total = 0
        allDecks.forEachIndexed { index, deck ->
            val deckNum = index + 1
            assertEquals("e$deckNum", deck.id)
            assertEquals("STO Engine Competency $deckNum", deck.title)
            // EC14's source PDF ends at Q48; every other deck has 50.
            val expected = if (deckNum == 14) 48 else 50
            assertEquals(expected, deck.questions.size)
            assertEquals(expected, deck.questionCount)
            total += deck.questions.size
            deck.questions.forEachIndexed { qi, q ->
                assertEquals("${deck.id}-q${String.format("%02d", qi + 1)}", q.id)
                assertEquals(4, q.options.size)
                listOf("A", "B", "C", "D").forEach { key ->
                    assertTrue(q.options.containsKey(key))
                }
                assertEquals("A", q.correctOptionId)
                assertTrue(q.question.isNotBlank())
                // Note: option text non-emptiness is validated by tools/extract_pdfs.py
                // (some source-PDF cells have clipped text; see the validation report).
            }
        }
        assertEquals(848, total)
    }

    @Test
    fun `quiz session shuffle keeps correct answer text tied to original A key`() {
        val deck = loadDeck(1)
        repeat(50) {
            val session = QuizEngine.createSession(deck.id, deck.questions, random = Random(it))
            session.questions.forEachIndexed { i, qq ->
                val original = deck.questions[i]
                assertEquals(original.id, qq.questionId)
                assertEquals(original.correctText(), qq.correctOption.text)
                assertEquals("A", qq.correctOptionKey)
                assertEquals(4, qq.shuffledOptions.size)
                // original keys are a permutation of A-D
                assertEquals(setOf("A", "B", "C", "D"), qq.shuffledOptions.map { it.originalKey }.toSet())
                // display labels are A-D by position
                assertEquals(listOf("A", "B", "C", "D"), qq.shuffledOptions.map { it.displayLabel })
            }
        }
    }

    @Test
    fun `shuffle produces all four display positions for correct answer across attempts`() {
        val deck = loadDeck(1)
        val positions = mutableSetOf<Int>()
        repeat(300) { attempt ->
            val session = QuizEngine.createSession(deck.id, deck.questions, random = Random(attempt))
            val first = session.questions.first()
            positions.add(first.shuffledOptions.indexOf(first.correctOption))
        }
        assertEquals(setOf(0, 1, 2, 3), positions)
    }

    @Test
    fun `scoring exact and answers locked`() {
        val deck = loadDeck(1)
        var session = QuizEngine.createSession(deck.id, deck.questions)
        // Answer every question using the correct key
        repeat(50) {
            session = QuizEngine.submitAnswer(session, session.currentQuestion!!.correctOptionKey)
            session = QuizEngine.next(session)
        }
        assertTrue(session.isFinished)
        assertEquals(50, session.score)
        assertEquals(0, session.wrongCount)
        assertEquals(100, QuizEngine.scorePercent(session.score, session.total))
        assertTrue(session.missedQuestionIds.isEmpty())

        // Wrong answers on first three, then correct rest
        var s2 = QuizEngine.createSession(deck.id, deck.questions)
        repeat(50) { i ->
            val key = if (i < 3) {
                // pick a wrong original key
                listOf("B", "C", "D").first { it != s2.currentQuestion!!.correctOptionKey }
            } else s2.currentQuestion!!.correctOptionKey
            s2 = QuizEngine.submitAnswer(s2, key)
            // submitting again must not change the answer (locked)
            val before = s2
            s2 = QuizEngine.submitAnswer(s2, s2.currentQuestion!!.correctOptionKey)
            assertEquals(before.answers, s2.answers)
            s2 = QuizEngine.next(s2)
        }
        assertEquals(47, s2.score)
        assertEquals(3, s2.wrongCount)
        assertEquals(94, QuizEngine.scorePercent(s2.score, s2.total))
        assertEquals(3, s2.missedQuestionIds.size)
    }

    @Test
    fun `retry missed builds session of only missed questions`() {
        val deck = loadDeck(2)
        val missed = setOf(deck.questions[4].id, deck.questions[10].id, deck.questions[49].id)
        val retry = QuizEngine.createRetryMissedSession(deck.id, deck.questions, missed)
        assertEquals(3, retry.total)
        assertEquals(missed, retry.questions.map { it.questionId }.toSet())
        // still shuffled
        retry.questions.forEach { q ->
            assertEquals(setOf("A", "B", "C", "D"), q.shuffledOptions.map { it.originalKey }.toSet())
            assertEquals(deck.questions.first { it.id == q.questionId }.correctText(), q.correctOption.text)
        }
    }

    @Test
    fun `flashcard progression marks needs review and filters`() {
        val deck = loadDeck(3)
        var needsReview: Set<String> = emptySet()
        needsReview = FlashcardProgress.mark(needsReview, deck.questions[0].id, true)
        needsReview = FlashcardProgress.mark(needsReview, deck.questions[1].id, true)
        needsReview = FlashcardProgress.mark(needsReview, deck.questions[1].id, false)
        assertEquals(setOf(deck.questions[0].id), needsReview)

        val allCards = FlashcardProgress.buildCards(deck.questions, needsReview, false, Random(1))
        assertEquals(50, allCards.size)
        assertEquals(deck.questions.map { it.id }.toSet(), allCards.map { it.id }.toSet())

        val reviewCards = FlashcardProgress.buildCards(deck.questions, needsReview, true, Random(1))
        assertEquals(1, reviewCards.size)
        assertEquals(deck.questions[0].id, reviewCards.first().id)

        assertEquals(1, FlashcardProgress.nextIndex(0, 50))
        assertEquals(50, FlashcardProgress.nextIndex(49, 50))
        assertEquals(0, FlashcardProgress.previousIndex(0))
        assertEquals(4, FlashcardProgress.previousIndex(5))
    }

    @Test
    fun `question model exposes correct text and ordered options`() {
        val q = Question(
            id = "x-q1",
            question = "Q?",
            options = linkedMapOf("D" to "d", "A" to "a", "B" to "b", "C" to "c"),
            correctOptionId = "A"
        )
        assertEquals("a", q.correctText())
        assertEquals(listOf("A", "B", "C", "D"), q.orderedOptions().map { it.key })
        assertFalse(q.orderedOptions().isEmpty())
    }
}
