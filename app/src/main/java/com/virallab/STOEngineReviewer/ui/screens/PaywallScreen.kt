package com.virallab.STOEngineReviewer.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virallab.STOEngineReviewer.ui.MainViewModel

private const val SUPPORT_EMAIL = "dailytrends.dose@gmail.com"

private const val TERMS_AND_CONDITIONS = """Terms & Conditions

• Independent app by a solo developer. Not affiliated with, endorsed by, or connected to any maritime school, training center, review center, company, government agency, or the STCW convention.

• Practice material only. Content may contain errors or be outdated. No guarantee of exam results, competence, employment, or certification. Verify with official sources and follow your institution’s guidance.

• One-time activation (₱250) digital purchase. An unlock code is sent after payment is verified. The code is for the buyer’s own use and may be bound to one device. The same device may reactivate after reinstall; a different device may require a new code.

• No sharing, resale, or redistribution of the app, codes, or paid content.

• Payments/refunds: You are responsible for correct payment/proof to the correct account. Keep your receipt. Digital product: activation purchases are final once a working code is delivered, except where required by law. Abused, refunded, charged-back, or shared codes may be refused or revoked.

• Privacy: Quiz and flashcard progress is stored locally on your device. Activation/code verification sends your code and a device identifier to the activation server for verification and device binding.

• Provided as-is, with no warranties. Liability is limited to the amount paid for activation (₱250) to the maximum extent allowed by law.

• Contact: dailytrends.dose@gmail.com

• If you do not agree, do not purchase, activate, or use the app."""

@Composable
fun PaywallScreen(
    viewModel: MainViewModel,
    message: String? = null,
    onRetry: (() -> Unit)? = null
) {
    var code by rememberSaveable { mutableStateOf("") }
    var showQrDialog by remember { mutableStateOf(false) }
    var showTermsDialog by rememberSaveable { mutableStateOf(false) }
    val error by viewModel.loadingError.collectAsStateWithLifecycle()
    val verifying by viewModel.verifying.collectAsStateWithLifecycle()
    val termsAccepted by viewModel.termsAccepted.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val qrBitmap = remember {
        runCatching {
            context.assets.open("payment/QR-Code-GCASH.jpeg").use {
                BitmapFactory.decodeStream(it)
            }
        }.getOrNull()
    }

    val termsKnownAccepted = termsAccepted == true
    val showTermsGate = termsAccepted == false

    fun submit() {
        if (code.isNotBlank() && !verifying && termsKnownAccepted) {
            viewModel.unlockWithCode(code)
        }
    }

    fun openSupportEmail() {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL")).apply {
            putExtra(Intent.EXTRA_SUBJECT, "STO Deck Reviewer Paid")
            putExtra(Intent.EXTRA_TEXT, "Attach Proof of Payment")
        }
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Support email", SUPPORT_EMAIL))
            Toast.makeText(context, "Email address copied", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "STO Engine Reviewer",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Enter your unlock code to continue",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        OutlinedTextField(
            value = code,
            onValueChange = {
                code = it
                viewModel.clearError()
            },
            label = { Text("Unlock code") },
            singleLine = true,
            isError = error != null,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth()
        )

        if (error != null) {
            Text(
                text = error.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Button(
            onClick = { submit() },
            enabled = code.isNotBlank() && !verifying && termsKnownAccepted,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (verifying) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text("Unlock")
            }
        }

        if (onRetry != null) {
            OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                Text("Retry device check")
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Need an activation code?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "₱250",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "One-time activation payment via GCash.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )

                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "GCash payment QR code",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(210.dp)
                            .background(Color.White, RoundedCornerShape(12.dp))
                            .padding(8.dp)
                            .clickable { showQrDialog = true }
                    )
                    Text(
                        text = "Tap the QR code to enlarge",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Payment QR code unavailable.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Text(
                    text = SUPPORT_EMAIL,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { openSupportEmail() }
                )
                OutlinedButton(
                    onClick = { openSupportEmail() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Email proof of payment")
                }
                Text(
                    text = "Activation/Unlock Codes are sent/replied in email after payment is verified",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        OutlinedButton(
            onClick = { showTermsDialog = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("View Terms & Conditions")
        }
    }

    if (showTermsGate || showTermsDialog) {
        val dismissible = termsKnownAccepted
        Dialog(
            onDismissRequest = { if (dismissible) showTermsDialog = false },
            properties = DialogProperties(
                dismissOnBackPress = dismissible,
                dismissOnClickOutside = dismissible,
                usePlatformDefaultWidth = true
            )
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Terms & Conditions",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Please read and accept before continuing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = TERMS_AND_CONDITIONS,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState())
                    )
                    if (!termsKnownAccepted) {
                        Button(
                            onClick = { viewModel.acceptTerms() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("I Agree & Continue")
                        }
                        Text(
                            text = "If you do not agree, do not purchase, activate, or use the app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedButton(
                            onClick = { showTermsDialog = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }

    if (showQrDialog && qrBitmap != null) {
        Dialog(onDismissRequest = { showQrDialog = false }) {
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Scan to pay via GCash",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "GCash payment QR code, enlarged",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .background(Color.White, RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    )
                    Button(
                        onClick = { showQrDialog = false },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
