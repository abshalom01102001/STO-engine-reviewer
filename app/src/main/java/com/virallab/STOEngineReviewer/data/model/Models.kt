package com.virallab.STOEngineReviewer.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Deck(
    val id: String,
    val title: String,
    val source: String,
    val questionCount: Int,
    val questions: List<Question>
)

@Serializable
data class Question(
    val id: String,
    val question: String,
    val options: Map<String, String>,
    val correctOptionId: String = "A"
) {
    fun correctText(): String = options[correctOptionId] ?: options["A"] ?: ""

    /** Returns options as a list of (key,text) in stable A-D order. */
    fun orderedOptions(): List<OptionChoice> =
        listOf("A", "B", "C", "D").mapNotNull { key ->
            options[key]?.let { OptionChoice(key, it) }
        }
}

data class OptionChoice(
    val key: String, // original key A-D
    val text: String
)

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    fun next(): ThemeMode = when (this) {
        SYSTEM -> LIGHT
        LIGHT -> DARK
        DARK -> SYSTEM
    }
}

data class DeckProgress(
    val deckId: String,
    val bestScore: Int = 0,
    val lastScore: Int = 0,
    val lastAttemptEpochMillis: Long = 0L,
    val attempts: Int = 0,
    val missedQuestionIds: Set<String> = emptySet(),
    val answeredQuestionIds: Set<String> = emptySet()
) {
    val hasAttempted: Boolean get() = attempts > 0
}
