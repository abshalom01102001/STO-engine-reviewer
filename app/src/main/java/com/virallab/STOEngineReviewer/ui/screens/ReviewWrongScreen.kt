package com.virallab.STOEngineReviewer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virallab.STOEngineReviewer.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewWrongScreen(
    deckId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val progressMap by viewModel.deckProgressMap.collectAsStateWithLifecycle()
    val missedIds = progressMap[deckId]?.missedQuestionIds ?: emptySet()
    val deck = remember(deckId) { viewModel.getDeck(deckId) }
    val questions = remember(deck, missedIds) { deck?.questions?.filter { it.id in missedIds } ?: emptyList() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Wrong Answers") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { padding ->
        if (questions.isEmpty()) {
            Column(Modifier.padding(padding).padding(24.dp)) {
                Text("No missed questions recorded.")
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
        ) {
            items(questions, key = { it.id }) { q ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(q.id, style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(q.question, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                        Text("Correct answer (A): ${q.correctText()}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = androidx.compose.ui.graphics.Color(0xFF1B7F4B))
                    }
                }
            }
        }
    }
}
