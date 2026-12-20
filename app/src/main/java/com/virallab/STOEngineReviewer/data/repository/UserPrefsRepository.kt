package com.virallab.STOEngineReviewer.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.virallab.STOEngineReviewer.data.model.DeckProgress
import com.virallab.STOEngineReviewer.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "stoe_engine_prefs")

class UserPrefsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val UNLOCKED = stringPreferencesKey("unlocked")
        val TERMS_ACCEPTED = booleanPreferencesKey("terms_accepted")
        fun bestScore(deckId: String) = intPreferencesKey("deck_${deckId}_best")
        fun lastScore(deckId: String) = intPreferencesKey("deck_${deckId}_last")
        fun lastAttempt(deckId: String) = longPreferencesKey("deck_${deckId}_last_attempt")
        fun attempts(deckId: String) = intPreferencesKey("deck_${deckId}_attempts")
        fun missedIds(deckId: String) = stringPreferencesKey("deck_${deckId}_missed")
        fun flashcardNeedsReview(deckId: String) = stringPreferencesKey("deck_${deckId}_fc_review")
        fun flashcardKnown(deckId: String) = stringPreferencesKey("deck_${deckId}_fc_known")
    }

    val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    val unlockedFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.UNLOCKED] ?: "false"
    }.map { it.toBoolean() }

    val termsAcceptedFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.TERMS_ACCEPTED] ?: false
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUnlocked(unlocked: Boolean) {
        context.dataStore.edit { it[Keys.UNLOCKED] = unlocked.toString() }
    }

    suspend fun setTermsAccepted(accepted: Boolean) {
        context.dataStore.edit { it[Keys.TERMS_ACCEPTED] = accepted }
    }

    fun deckProgressFlow(deckId: String): Flow<DeckProgress> = context.dataStore.data.map { prefs ->
        DeckProgress(
            deckId = deckId,
            bestScore = prefs[Keys.bestScore(deckId)] ?: 0,
            lastScore = prefs[Keys.lastScore(deckId)] ?: 0,
            lastAttemptEpochMillis = prefs[Keys.lastAttempt(deckId)] ?: 0L,
            attempts = prefs[Keys.attempts(deckId)] ?: 0,
            missedQuestionIds = decodeIdSet(prefs[Keys.missedIds(deckId)])
        )
    }

    fun allDeckProgressFlow(deckIds: List<String>): Flow<Map<String, DeckProgress>> =
        context.dataStore.data.map { prefs ->
            deckIds.associateWith { deckId ->
                DeckProgress(
                    deckId = deckId,
                    bestScore = prefs[Keys.bestScore(deckId)] ?: 0,
                    lastScore = prefs[Keys.lastScore(deckId)] ?: 0,
                    lastAttemptEpochMillis = prefs[Keys.lastAttempt(deckId)] ?: 0L,
                    attempts = prefs[Keys.attempts(deckId)] ?: 0,
                    missedQuestionIds = decodeIdSet(prefs[Keys.missedIds(deckId)])
                )
            }
        }

    suspend fun saveQuizResult(
        deckId: String,
        score: Int,
        total: Int,
        missedQuestionIds: Set<String>
    ) {
        context.dataStore.edit { prefs ->
            val prevBest = prefs[Keys.bestScore(deckId)] ?: 0
            val prevAttempts = prefs[Keys.attempts(deckId)] ?: 0
            prefs[Keys.lastScore(deckId)] = score
            prefs[Keys.bestScore(deckId)] = maxOf(prevBest, score)
            prefs[Keys.lastAttempt(deckId)] = System.currentTimeMillis()
            prefs[Keys.attempts(deckId)] = prevAttempts + 1
            prefs[Keys.missedIds(deckId)] = encodeIdSet(missedQuestionIds)
        }
    }

    suspend fun resetDeckProgress(deckId: String) {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.bestScore(deckId))
            prefs.remove(Keys.lastScore(deckId))
            prefs.remove(Keys.lastAttempt(deckId))
            prefs.remove(Keys.attempts(deckId))
            prefs.remove(Keys.missedIds(deckId))
            prefs.remove(Keys.flashcardNeedsReview(deckId))
            prefs.remove(Keys.flashcardKnown(deckId))
        }
    }

    fun flashcardNeedsReviewFlow(deckId: String): Flow<Set<String>> =
        context.dataStore.data.map { prefs ->
            decodeIdSet(prefs[Keys.flashcardNeedsReview(deckId)])
        }

    suspend fun setFlashcardNeedsReview(deckId: String, questionId: String, needsReview: Boolean) {
        context.dataStore.edit { prefs ->
            val current = decodeIdSet(prefs[Keys.flashcardNeedsReview(deckId)]).toMutableSet()
            if (needsReview) current.add(questionId) else current.remove(questionId)
            prefs[Keys.flashcardNeedsReview(deckId)] = encodeIdSet(current)
        }
    }

    suspend fun clearFlashcardReview(deckId: String) {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.flashcardNeedsReview(deckId))
        }
    }

    private fun encodeIdSet(ids: Set<String>): String = ids.sorted().joinToString("|")
    private fun decodeIdSet(raw: String?): Set<String> =
        raw?.split("|")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
}