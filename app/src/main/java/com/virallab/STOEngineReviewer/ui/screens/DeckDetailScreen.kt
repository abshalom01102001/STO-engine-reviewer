package com.virallab.STOEngineReviewer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virallab.STOEngineReviewer.data.model.DeckProgress
import com.virallab.STOEngineReviewer.ui.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckDetailScreen(
    deckId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onStartQuiz: (String) -> Unit,
    onRetryMissed: (String) -> Unit,
    onOpenReviewWrong: (String) -> Unit,
    onOpenFlashcards: (String) -> Unit
) {
    val deck = remember(deckId) { viewModel.getDeck(deckId) }
    val progressMap by viewModel.deckProgressMap.collectAsStateWithLifecycle()
    val progress = progressMap[deckId] ?: DeckProgress(deckId)
    var showResetDialog by remember { mutableStateOf(false) }

    if (deck == null) {
        Scaffold(topBar = { TopAppBar(title = { Text("Deck") }) }) { padding ->
            Column(Modifier.padding(padding).padding(16.dp)) {
                Text("Deck not found.")
                Button(onClick = onBack) { Text("Back") }
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(deck.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(deck.source, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${deck.questionCount} questions", style = MaterialTheme.typography.titleMedium)

            if (progress.hasAttempted) {
                Text("Best: ${progress.bestScore}/${deck.questionCount}", style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                val dateText = if (progress.lastAttemptEpochMillis > 0) {
                    SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault())
                        .format(Date(progress.lastAttemptEpochMillis))
                } else "—"
                Text("Last attempt: ${progress.lastScore}/${deck.questionCount} on $dateText",
                    style = MaterialTheme.typography.bodyMedium)
                Text("Missed: ${progress.missedQuestionIds.size}", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("No attempts yet", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = { onStartQuiz(deckId) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Start Quiz (${deck.questionCount})") }

            Button(
                onClick = { onRetryMissed(deckId) },
                enabled = progress.missedQuestionIds.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary
                )
            ) { Text("Retry Missed (${progress.missedQuestionIds.size})") }

            OutlinedButton(
                onClick = { onOpenFlashcards(deckId) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Flashcards") }

            if (progress.hasAttempted) {
                TextButton(onClick = { onOpenReviewWrong(deckId) }) {
                    Text("Review Wrong Answers")
                }
            }

            TextButton(onClick = { showResetDialog = true }) {
                Text("Reset Progress")
            }

            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text(
                    "Answer choices are shuffled every attempt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset progress?") },
            text = { Text("This clears best score, last attempt, missed questions, and flashcard marks for this deck.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetDeckProgress(deckId)
                    showResetDialog = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text("Cancel") } }
        )
    }
}
