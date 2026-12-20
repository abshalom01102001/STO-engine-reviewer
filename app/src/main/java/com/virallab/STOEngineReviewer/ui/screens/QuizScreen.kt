package com.virallab.STOEngineReviewer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virallab.STOEngineReviewer.domain.DisplayedOption
import com.virallab.STOEngineReviewer.domain.QuizSessionState
import com.virallab.STOEngineReviewer.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    viewModel: MainViewModel,
    onExit: () -> Unit,
    onRetryMissed: (String) -> Unit
) {
    val state by viewModel.quizState.collectAsStateWithLifecycle()
    val deckId by viewModel.quizDeckId.collectAsStateWithLifecycle()

    when {
        state == null -> {
            Scaffold(topBar = { TopAppBar(title = { Text("Quiz") }) }) { padding ->
                Column(Modifier.padding(padding)) { Text("No active quiz."); Button(onClick = onExit) { Text("Back") } }
            }
        }
        state!!.isFinished -> {
            ResultsScreen(
                state = state!!,
                deckId = deckId ?: state!!.deckId,
                viewModel = viewModel,
                onBackToDecks = onExit,
                onRetryMissed = { onRetryMissed(it) },
                onRetryAll = { id -> viewModel.startQuiz(id) }
            )
        }
        else -> QuizQuestionScreen(state = state!!, viewModel = viewModel, onExit = onExit)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuizQuestionScreen(
    state: QuizSessionState,
    viewModel: MainViewModel,
    onExit: () -> Unit
) {
    val q = state.currentQuestion ?: return
    val answer = state.answerFor(q.questionId)
    var showExitConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Question ${state.currentIndex + 1} of ${state.total}") },
                navigationIcon = {
                    IconButton(onClick = { showExitConfirm = true }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit quiz")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LinearProgressIndicator(
                progress = { (state.currentIndex + 1).toFloat() / state.total.coerceAtLeast(1).toFloat() },
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                q.prompt,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                q.shuffledOptions.forEach { option ->
                    OptionCard(
                        option = option,
                        selected = answer?.selectedOriginalKey == option.originalKey,
                        isCorrect = option.originalKey == q.correctOptionKey,
                        locked = answer != null,
                        onClick = { if (answer == null) viewModel.submitAnswer(option.originalKey) }
                    )
                }
            }

            if (answer != null) {
                val text = if (answer.isCorrect) {
                    "Correct!"
                } else {
                    "Wrong — correct answer: ${q.correctOption.text}"
                }
                Text(
                    text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (answer.isCorrect) Color(0xFF1B7F4B) else MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { viewModel.nextQuestion() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Text(if (state.currentIndex + 1 >= state.total) "See Results" else "Next")
                }
            }
        }
    }

    if (showExitConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Exit quiz?") },
            text = { Text("Your current quiz progress will be lost.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showExitConfirm = false; onExit() }) { Text("Exit") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showExitConfirm = false }) { Text("Stay") }
            }
        )
    }
}

@Composable
private fun OptionCard(
    option: DisplayedOption,
    selected: Boolean,
    isCorrect: Boolean,
    locked: Boolean,
    onClick: () -> Unit
) {
    val background = when {
        locked && isCorrect -> Color(0xFFD8F3DC)
        locked && selected -> Color(0xFFFDE0DC)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val borderColor = when {
        locked && isCorrect -> Color(0xFF1B7F4B)
        locked && selected -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(BorderStroke(2.dp, borderColor), RoundedCornerShape(14.dp))
            .clickable(enabled = !locked, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                option.displayLabel,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                option.text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResultsScreen(
    state: QuizSessionState,
    deckId: String,
    viewModel: MainViewModel,
    onBackToDecks: () -> Unit,
    onRetryMissed: (String) -> Unit,
    onRetryAll: (String) -> Unit
) {
    val saved = remember { mutableStateOf(false) }
    if (!saved.value && state.isFinished) {
        // Persistence is already handled by ViewModel.nextQuestion when the session finishes.
        saved.value = true
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Results") }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val deck = viewModel.getDeck(deckId)
            Text(deck?.title ?: deckId, style = MaterialTheme.typography.titleLarge)
            Text(
                "${state.score} / ${state.total}",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold
            )
            Text("${com.virallab.STOEngineReviewer.domain.QuizEngine.scorePercent(state.score, state.total)}% correct",
                style = MaterialTheme.typography.titleMedium)
            Text("Correct: ${state.score}    Wrong: ${state.wrongCount}",
                style = MaterialTheme.typography.bodyLarge)

            Spacer(Modifier.weight(1f))

            Button(onClick = { onRetryMissed(deckId) }, enabled = state.missedQuestionIds.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()) {
                Text("Review Wrong Answers / Retry Missed (${state.missedQuestionIds.size})")
            }
            OutlinedButton(onClick = { onRetryAll(deckId) }, modifier = Modifier.fillMaxWidth()) {
                Text("Retry All")
            }
            OutlinedButton(onClick = {
                viewModel.clearQuiz()
                onBackToDecks()
            }, modifier = Modifier.fillMaxWidth()) {
                Text("Back to Decks")
            }
        }
    }
}
