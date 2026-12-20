package com.virallab.STOEngineReviewer.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virallab.STOEngineReviewer.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashcardScreen(
    deckId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(deckId) { viewModel.startFlashcards(deckId, false) }

    val cards by viewModel.flashCards.collectAsStateWithLifecycle()
    val index by viewModel.flashIndex.collectAsStateWithLifecycle()
    val revealed by viewModel.flashRevealed.collectAsStateWithLifecycle()
    val needsReview by viewModel.flashNeedsReview.collectAsStateWithLifecycle()
    val onlyReview by viewModel.flashOnlyReview.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Flashcards") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (cards.isEmpty()) {
                Text("No cards to show.", style = MaterialTheme.typography.titleMedium)
                Button(onClick = onBack) { Text("Back") }
                return@Column
            }

            if (index >= cards.size) {
                Text("Finished!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Cards reviewed: ${cards.size}")
                Text("Marked needs review: ${needsReview.size}")
                Button(onClick = { viewModel.refreshFlashcards(deckId, true) },
                    enabled = needsReview.isNotEmpty()) {
                    Text("Review only Needs review (${needsReview.size})")
                }
                OutlinedButton(onClick = { viewModel.refreshFlashcards(deckId, false) }) {
                    Text("Review all again")
                }
                OutlinedButton(onClick = { viewModel.flashFinish() }) { Text("Finish") }
                OutlinedButton(onClick = onBack) { Text("Back to deck") }
                return@Column
            }

            val card = cards[index]
            Text("Card ${index + 1} of ${cards.size}", style = MaterialTheme.typography.titleMedium)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clickable { viewModel.flashReveal() },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (revealed) "Answer" else "Question",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (revealed) card.correctText() else card.question,
                        style = if (revealed) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    if (revealed) {
                        Spacer(Modifier.height(16.dp))
                        val distractors = card.orderedOptions().filter { it.key != card.correctOptionId }
                        Text("Other options:", style = MaterialTheme.typography.labelLarge)
                        distractors.forEach {
                            Text("• ${it.text}", style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Tap card to ${if (revealed) "hide answer" else "show answer"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { viewModel.flashPrev() }, enabled = index > 0,
                    modifier = Modifier.weight(1f)) { Text("Previous") }
                Button(onClick = { viewModel.flashReveal() }, modifier = Modifier.weight(1f)) {
                    Text(if (revealed) "Hide Answer" else "Show Answer")
                }
                OutlinedButton(onClick = { viewModel.flashNext() }, modifier = Modifier.weight(1f)) {
                    Text("Next")
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.markFlashcard(deckId, card.id, false); viewModel.flashNext() },
                    modifier = Modifier.weight(1f)
                ) { Text("Got it") }
                Button(
                    onClick = { viewModel.markFlashcard(deckId, card.id, true); viewModel.flashNext() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Needs review") }
            }

            Text("Marked needs review: ${needsReview.size}${if (onlyReview) " (reviewing flagged only)" else ""}",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
