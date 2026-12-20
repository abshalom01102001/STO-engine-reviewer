package com.virallab.STOEngineReviewer.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.virallab.STOEngineReviewer.domain.DeviceCheckState
import com.virallab.STOEngineReviewer.ui.MainViewModel
import com.virallab.STOEngineReviewer.ui.screens.DeckDetailScreen
import com.virallab.STOEngineReviewer.ui.screens.FlashcardScreen
import com.virallab.STOEngineReviewer.ui.screens.HomeScreen
import com.virallab.STOEngineReviewer.ui.screens.PaywallScreen
import com.virallab.STOEngineReviewer.ui.screens.QuizScreen
import com.virallab.STOEngineReviewer.ui.screens.ReviewWrongScreen

@Composable
fun AppNavigation(
    navController: NavHostController,
    viewModel: MainViewModel
) {
    val unlocked by viewModel.unlocked.collectAsStateWithLifecycle()
    val deviceCheckState by viewModel.deviceCheckState.collectAsStateWithLifecycle()
    val deviceCheckMessage by viewModel.deviceCheckMessage.collectAsStateWithLifecycle()
    val showWelcomeBack by viewModel.showWelcomeBack.collectAsStateWithLifecycle()

    if (unlocked == null) {
        LoadingScreen("Loading activation state…")
        return
    }

    if (unlocked == false) {
        LaunchedEffect(deviceCheckState) {
            if (deviceCheckState == DeviceCheckState.IDLE) {
                viewModel.checkDeviceActivation()
            }
        }
        when (deviceCheckState) {
            DeviceCheckState.IDLE,
            DeviceCheckState.CHECKING,
            DeviceCheckState.ACTIVATED -> LoadingScreen("Checking device activation…")

            DeviceCheckState.NOT_ACTIVATED -> PaywallScreen(
                viewModel = viewModel,
                message = "This device is not activated. Enter your activation code."
            )

            DeviceCheckState.ERROR -> PaywallScreen(
                viewModel = viewModel,
                message = deviceCheckMessage,
                onRetry = { viewModel.checkDeviceActivation() }
            )
        }
        return
    }

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                viewModel = viewModel,
                onOpenDeck = { id ->
                    navController.navigate("deck/$id")
                }
            )
        }

        composable(
            "deck/{deckId}",
            arguments = listOf(navArgument("deckId") { type = NavType.StringType })
        ) { backStackEntry ->
            val deckId = backStackEntry.arguments?.getString("deckId") ?: return@composable
            DeckDetailScreen(
                deckId = deckId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onStartQuiz = { id ->
                    viewModel.startQuiz(id)
                    navController.navigate("quiz")
                },
                onRetryMissed = { id ->
                    viewModel.retryMissed(id)
                    navController.navigate("quiz")
                },
                onOpenReviewWrong = { id -> navController.navigate("review/$id") },
                onOpenFlashcards = { id -> navController.navigate("flashcards/$id") }
            )
        }

        composable("quiz") {
            QuizScreen(
                viewModel = viewModel,
                onExit = { navController.popBackStack("home", inclusive = false) },
                onRetryMissed = { id ->
                    viewModel.retryMissed(id)
                    navController.navigate("quiz")
                }
            )
        }

        composable(
            "review/{deckId}",
            arguments = listOf(navArgument("deckId") { type = NavType.StringType })
        ) { backStackEntry ->
            val deckId = backStackEntry.arguments?.getString("deckId") ?: return@composable
            ReviewWrongScreen(
                deckId = deckId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            "flashcards/{deckId}",
            arguments = listOf(navArgument("deckId") { type = NavType.StringType })
        ) { backStackEntry ->
            val deckId = backStackEntry.arguments?.getString("deckId") ?: return@composable
            FlashcardScreen(
                deckId = deckId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }

    if (showWelcomeBack) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissWelcomeBack() },
            title = { Text("Welcome back!") },
            text = { Text("This device is already activated.") },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissWelcomeBack() }) {
                    Text("Continue")
                }
            }
        )
    }
}

@Composable
private fun LoadingScreen(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            CircularProgressIndicator()
            Text(message)
        }
    }
}
