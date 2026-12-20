package com.virallab.STOEngineReviewer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.virallab.STOEngineReviewer.data.model.Deck
import com.virallab.STOEngineReviewer.data.model.DeckProgress
import com.virallab.STOEngineReviewer.data.model.Question
import com.virallab.STOEngineReviewer.data.DeviceIdentity
import com.virallab.STOEngineReviewer.data.model.ThemeMode
import com.virallab.STOEngineReviewer.data.repository.DeckRepository
import com.virallab.STOEngineReviewer.data.repository.UserPrefsRepository
import com.virallab.STOEngineReviewer.domain.ActivationCode
import com.virallab.STOEngineReviewer.domain.DeviceCheckState
import com.virallab.STOEngineReviewer.domain.QuizEngine
import com.virallab.STOEngineReviewer.domain.QuizSessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val deckRepository = DeckRepository(app.applicationContext)
    private val prefs = UserPrefsRepository(app.applicationContext)
    private val deviceId = DeviceIdentity.get(app.applicationContext)

    private val _decks = MutableStateFlow<List<Deck>>(emptyList())
    val decks: StateFlow<List<Deck>> = _decks.asStateFlow()

    private val _loadingError = MutableStateFlow<String?>(null)
    val loadingError: StateFlow<String?> = _loadingError.asStateFlow()

    private val _verifying = MutableStateFlow(false)
    val verifying: StateFlow<Boolean> = _verifying.asStateFlow()

    private val _deviceCheckState = MutableStateFlow(DeviceCheckState.IDLE)
    val deviceCheckState: StateFlow<DeviceCheckState> = _deviceCheckState.asStateFlow()

    private val _deviceCheckMessage = MutableStateFlow<String?>(null)
    val deviceCheckMessage: StateFlow<String?> = _deviceCheckMessage.asStateFlow()

    private val _showWelcomeBack = MutableStateFlow(false)
    val showWelcomeBack: StateFlow<Boolean> = _showWelcomeBack.asStateFlow()

    // Unlocked state persisted across launches via DataStore.
    // null means DataStore has not reported a value yet.
    val unlocked: StateFlow<Boolean?> = prefs.unlockedFlow.stateIn(
        viewModelScope, SharingStarted.Eagerly, null
    )

    // null means DataStore has not reported a value yet.
    val termsAccepted: StateFlow<Boolean?> = prefs.termsAcceptedFlow.stateIn(
        viewModelScope, SharingStarted.Eagerly, null
    )

    val themeMode: StateFlow<ThemeMode> = prefs.themeModeFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM
    )

    val deckProgressMap: StateFlow<Map<String, DeckProgress>> =
        prefs.allDeckProgressFlow((1..17).map { "e$it" }).stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap()
        )

    // Docker API configuration for code verification
    private companion object {
        const val API_BASE_URL = "https://sto-engine-reviewer-api.onrender.com"
        const val VERIFY_CODE_ENDPOINT = "/verify-code"
        const val DEVICE_STATUS_ENDPOINT = "/device-status"
    }

    // Quiz state
    private val _quizState = MutableStateFlow<QuizSessionState?>(null)
    val quizState: StateFlow<QuizSessionState?> = _quizState.asStateFlow()

    private val _quizDeckId = MutableStateFlow<String?>(null)
    val quizDeckId: StateFlow<String?> = _quizDeckId.asStateFlow()

    // Flashcard state
    private val _flashIndex = MutableStateFlow(0)
    val flashIndex: StateFlow<Int> = _flashIndex.asStateFlow()
    private val _flashRevealed = MutableStateFlow(false)
    val flashRevealed: StateFlow<Boolean> = _flashRevealed.asStateFlow()
    private val _flashCards = MutableStateFlow<List<Question>>(emptyList())
    val flashCards: StateFlow<List<Question>> = _flashCards.asStateFlow()
    private val _flashNeedsReview = MutableStateFlow<Set<String>>(emptySet())
    val flashNeedsReview: StateFlow<Set<String>> = _flashNeedsReview.asStateFlow()
    private val _flashOnlyReview = MutableStateFlow(false)
    val flashOnlyReview: StateFlow<Boolean> = _flashOnlyReview.asStateFlow()

    // enteredCodes tracks codes used in this session only for deduplication.
// Unlocked state is persisted via DataStore (unlockedFlow) and survives app restarts.
    private val _enteredCodes = MutableStateFlow<Set<String>>(emptySet())
    val enteredCodes: StateFlow<Set<String>> = _enteredCodes.asStateFlow()

    init {
        loadDecks()
        // unlocked state is persisted via DataStore and observed via unlocked Flow
    }

    private fun loadDecks() {
        viewModelScope.launch {
            runCatching { deckRepository.loadAllDecks() }
                .onSuccess { _decks.value = it }
                .onFailure { _loadingError.value = it.message ?: "Failed to load decks" }
        }
    }

    fun getDeck(deckId: String): Deck? = _decks.value.firstOrNull { it.id == deckId }

    fun cycleThemeMode() {
        val next = themeMode.value.next()
        viewModelScope.launch { prefs.setThemeMode(next) }
    }

    fun startQuiz(deckId: String) {
        val deck = getDeck(deckId) ?: return
        _quizDeckId.value = deckId
        _quizState.value = QuizEngine.createSession(deckId, deck.questions)
    }

    fun retryMissed(deckId: String) {
        val deck = getDeck(deckId) ?: return
        // Prefer the just-finished in-memory quiz state's missed IDs (the result screen
        // button can be tapped before DataStore progress finishes persisting).
        val fromState = _quizState.value
            ?.takeIf { it.deckId == deckId && it.isFinished && it.missedQuestionIds.isNotEmpty() }
            ?.missedQuestionIds
        val missed = fromState
            ?: deckProgressMap.value[deckId]?.missedQuestionIds?.takeIf { it.isNotEmpty() }
            ?: emptySet()
        if (missed.isEmpty()) return
        _quizDeckId.value = deckId
        _quizState.value = QuizEngine.createRetryMissedSession(deckId, deck.questions, missed)
    }

    fun submitAnswer(selectedOriginalKey: String) {
        val current = _quizState.value ?: return
        _quizState.value = QuizEngine.submitAnswer(current, selectedOriginalKey)
    }

    fun nextQuestion() {
        val current = _quizState.value ?: return
        val updated = QuizEngine.next(current)
        _quizState.value = updated
        if (updated.isFinished) {
            persistQuizResult(updated)
        }
    }

    private fun persistQuizResult(state: QuizSessionState) {
        val deckId = state.deckId
        viewModelScope.launch {
            prefs.saveQuizResult(
                deckId = deckId,
                score = state.score,
                total = state.total,
                missedQuestionIds = state.missedQuestionIds
            )
        }
    }

    fun clearQuiz() {
        _quizState.value = null
        _quizDeckId.value = null
    }

    fun resetDeckProgress(deckId: String) {
        viewModelScope.launch { prefs.resetDeckProgress(deckId) }
    }

    // Flashcards
    fun startFlashcards(deckId: String, onlyReview: Boolean = false) {
        val deck = getDeck(deckId) ?: return
        viewModelScope.launch {
            val needsReview = prefs.flashcardNeedsReviewFlow(deckId).first()
            _flashNeedsReview.value = needsReview
            val cards = when {
                onlyReview -> deck.questions.filter { it.id in needsReview }.shuffled()
                else -> deck.questions.shuffled()
            }
            _flashCards.value = cards
            _flashIndex.value = 0
            _flashRevealed.value = false
            _flashOnlyReview.value = onlyReview
        }
    }

    fun refreshFlashcards(deckId: String, onlyReview: Boolean) {
        val deck = getDeck(deckId) ?: return
        viewModelScope.launch {
            val needsReview = prefs.flashcardNeedsReviewFlow(deckId).first()
            _flashNeedsReview.value = needsReview
            val cards = when {
                onlyReview -> deck.questions.filter { it.id in needsReview }.shuffled()
                else -> deck.questions.shuffled()
            }
            _flashCards.value = cards
            _flashIndex.value = 0
            _flashRevealed.value = false
            _flashOnlyReview.value = onlyReview
        }
    }

    fun flashReveal() { _flashRevealed.value = !_flashRevealed.value }
    fun flashNext() {
        val max = _flashCards.value.size
        if (max == 0) return
        // Allow index == size so the finished screen is reachable.
        _flashIndex.value = (_flashIndex.value + 1).coerceAtMost(max)
        _flashRevealed.value = false
    }
    fun flashFinish() {
        _flashIndex.value = _flashCards.value.size
        _flashRevealed.value = false
    }
    fun flashPrev() {
        _flashIndex.value = (_flashIndex.value - 1).coerceAtLeast(0)
        _flashRevealed.value = false
    }

    fun markFlashcard(deckId: String, questionId: String, needsReview: Boolean) {
        viewModelScope.launch {
            prefs.setFlashcardNeedsReview(deckId, questionId, needsReview)
            val current = _flashNeedsReview.value.toMutableSet()
            if (needsReview) current.add(questionId) else current.remove(questionId)
            _flashNeedsReview.value = current
        }
    }

    /**
     * Attempt to unlock the app using a code.
     * 
     * Flow:
     * 1. Normalize the code (trim, uppercase, remove hyphens/spacing)
     * 2. Verify code format (XXXX-XXXX-XXXX pattern)
     * 3. Call Docker API to verify code is used only once (global authority)
     * 4. If Docker API returns success → persist unlocked state locally → navigate to home
        (app stays unlocked across launches)
     * 5. If Docker API returns already_used → error "This code has already been activated"
     * 6. If Docker API not reachable → error "Code verification failed. Please try again."
     * 7. Local unlocked state is persisted via DataStore after successful verification
     * 
     * @param code the unlock code to enter (e.g., "K7QM-3XPR-W9TD")
     */
    fun unlockWithCode(code: String) {
        // Normalize the code: trim, uppercase, remove spaces but keep the hyphens
        // that the verification endpoint expects.
        val normalized = ActivationCode.normalize(code)

        // Check if code already entered in this session (deduplication only)
        if (_enteredCodes.value.contains(normalized)) {
            _loadingError.value = "This code has already been activated"
            return
        }

        if (!ActivationCode.isValidNormalized(normalized)) {
            _loadingError.value = "Invalid activation code"
            return
        }

        _loadingError.value = null
        _verifying.value = true
        viewModelScope.launch {
            try {
                val error = verifyCodeWithDocker(normalized)
                if (error == null) {
                    // Code verified by the API. Persist locally so the app stays
                    // unlocked across launches.
                    prefs.setUnlocked(true)
                    _enteredCodes.value = _enteredCodes.value + normalized
                } else {
                    _loadingError.value = error
                }
            } finally {
                _verifying.value = false
            }
        }
    }

    fun clearError() {
        _loadingError.value = null
    }

    fun acceptTerms() {
        viewModelScope.launch { prefs.setTermsAccepted(true) }
    }

    fun checkDeviceActivation() {
        if (_deviceCheckState.value == DeviceCheckState.CHECKING) return
        _deviceCheckState.value = DeviceCheckState.CHECKING
        _deviceCheckMessage.value = null
        viewModelScope.launch {
            when (val result = checkDeviceWithDocker()) {
                is DeviceStatusResult.Success -> {
                    if (result.activated) {
                        prefs.setUnlocked(true)
                        _showWelcomeBack.value = true
                        _deviceCheckState.value = DeviceCheckState.ACTIVATED
                    } else {
                        _deviceCheckState.value = DeviceCheckState.NOT_ACTIVATED
                    }
                }
                is DeviceStatusResult.Failure -> {
                    _deviceCheckMessage.value = result.message
                    _deviceCheckState.value = DeviceCheckState.ERROR
                }
            }
        }
    }

    fun dismissWelcomeBack() {
        _showWelcomeBack.value = false
    }

    private sealed interface DeviceStatusResult {
        data class Success(val activated: Boolean) : DeviceStatusResult
        data class Failure(val message: String) : DeviceStatusResult
    }

    private suspend fun checkDeviceWithDocker(): DeviceStatusResult {
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL("$API_BASE_URL$DEVICE_STATUS_ENDPOINT")
                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                // Render's free tier cold-starts in about a minute after idling.
                connection.connectTimeout = 15_000
                connection.readTimeout = 60_000
                connection.setRequestProperty("Content-Type", "application/json; utf-8")
                connection.setRequestProperty("Accept", "application/json")
                connection.doOutput = true

                val jsonInputString = JSONObject().put("device_id", deviceId).toString()
                connection.outputStream.use { output ->
                    output.write(jsonInputString.toByteArray(Charsets.UTF_8))
                }

                val responseCode = connection.responseCode
                val stream = if (responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(responseText) }.getOrNull()

                if (responseCode in 200..299 && json?.has("activated") == true) {
                    DeviceStatusResult.Success(json.optBoolean("activated"))
                } else {
                    val message = when (json?.optString("error")) {
                        "rate_limited" -> "Too many attempts. Please wait a minute and try again."
                        "invalid_device" -> "This device could not be identified."
                        "server_error" -> "Activation server is unavailable. Please try again."
                        else -> "Couldn't check device activation. Please try again."
                    }
                    DeviceStatusResult.Failure(message)
                }
            } catch (e: IOException) {
                DeviceStatusResult.Failure(
                    "Couldn't reach the activation server. Check your internet and try again in a minute - the server may be waking up."
                )
            } catch (e: Exception) {
                DeviceStatusResult.Failure("Couldn't check device activation. Please try again.")
            } finally {
                connection?.disconnect()
            }
        }
    }

    private suspend fun verifyCodeWithDocker(code: String): String? {
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL("$API_BASE_URL$VERIFY_CODE_ENDPOINT")
                connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                // Render's free tier cold-starts in about a minute after idling.
                connection.connectTimeout = 15_000
                connection.readTimeout = 60_000
                connection.setRequestProperty("Content-Type", "application/json; utf-8")
                connection.setRequestProperty("Accept", "application/json")
                connection.doOutput = true

                // Send JSON payload with the code
                val jsonInputString = JSONObject()
                    .put("code", code)
                    .put("device_id", deviceId)
                    .toString()
                connection.outputStream.use { output ->
                    output.write(jsonInputString.toByteArray(Charsets.UTF_8))
                }

                val responseCode = connection.responseCode
                val stream = if (responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = runCatching { JSONObject(responseText) }.getOrNull()

                if (responseCode in 200..299 && json?.optBoolean("success") == true) {
                    null // Success
                } else {
                    when (json?.optString("error")) {
                        "already_used" -> "This code has already been activated"
                        "invalid_code", "invalid_request" -> "Invalid activation code"
                        "invalid_device" -> "This device could not be identified."
                        "rate_limited" -> "Too many attempts. Please wait a minute and try again."
                        "server_error" -> "Verification server is unavailable. Please try again."
                        else -> "Code verification failed. Please try again."
                    }
                }
            } catch (e: IOException) {
                "Could not reach the verification server. Check your internet and try again in a minute - the server may be waking up."
            } catch (e: Exception) {
                "Code verification failed. Please try again."
            } finally {
                connection?.disconnect()
            }
        }
    }

    // No-op: previously cleared DataStore unlock status; now nothing to clear locally
    fun clearUnlockStatus() {
        // Intentionally left empty — no local unlock state to clear
        _loadingError.value = null
    }

    fun reset() {
        clearQuiz()
        (1..17).forEach { resetDeckProgress("e$it") }
        // Do NOT reset local unlocked state — there is none to reset
        _enteredCodes.value = emptySet()
        _loadingError.value = null
    }
}