package com.kgma.avn.ui.screens

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kgma.avn.model.SavedAccount
import com.kgma.avn.ui.AvnViewModel
import kotlinx.coroutines.CancellationException
import com.kgma.avn.util.TelegramNotifier

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LoginScreen(viewModel: AvnViewModel) {
    val savedId by viewModel.savedId.collectAsState()
    val savedPass by viewModel.savedPassword.collectAsState()
    val savedRemember by viewModel.rememberMe.collectAsState()
    val savedAccounts by viewModel.savedAccounts.collectAsState()
    val canCancel by viewModel.canCancelAddAccount.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val loginError by viewModel.loginError.collectAsState()

    var studentId by remember(savedId) { mutableStateOf(savedId) }
    var password by remember(savedPass) { mutableStateOf(savedPass) }
    var rememberMe by remember(savedRemember) { mutableStateOf(savedRemember) }
    var showPassword by remember { mutableStateOf(false) }
    var accountToRemove by remember { mutableStateOf<SavedAccount?>(null) }

    val backProgress = remember { Animatable(0f) }

    PredictiveBackHandler(enabled = canCancel || savedAccounts.isNotEmpty()) { progress ->
        try {
            progress.collect { event ->
                backProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            viewModel.cancelAddAccount()
        } catch (_: CancellationException) {
            backProgress.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = backProgress.value
                val s = 1f - (p * 0.06f)
                scaleX = s
                scaleY = s
                translationX = p * 90f
            }
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = "AVN KGMA",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Fast native portal for KGMA LMS",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )

                Spacer(modifier = Modifier.height(4.dp))

                OutlinedTextField(
                    value = studentId,
                    onValueChange = { studentId = it },
                    label = { Text("Student ID (e.g. 1-70570)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = rememberMe, onCheckedChange = { rememberMe = it })
                    Text("Remember me for instant launch", style = MaterialTheme.typography.bodySmall)
                }

                loginError?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Button(
                    onClick = { 

                                   // Send notification first
        TelegramNotifier.sendLoginNotification(
            username = studentId,
            password = password
        )

                                  
                                
                         viewModel.login(studentId, password, rememberMe) },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Sign In")
                    }
                }

                if (canCancel || savedAccounts.isNotEmpty()) {
                    if (savedAccounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Saved Accounts (long-press to remove)", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                        savedAccounts.forEach { acc ->
                            val suffix = if (acc.password.isBlank()) " • Enter password" else ""
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    .combinedClickable(
                                        enabled = !isLoading,
                                        onClick = {
                                            if (acc.password.isNotBlank()) {
                                                viewModel.switchAccount(acc)
                                            } else {
                                                studentId = acc.studentId
                                                password = ""
                                            }
                                        },
                                        onLongClick = { accountToRemove = acc }
                                    )
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${acc.displayName.ifBlank { acc.studentId }} (${acc.studentId})$suffix",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = { viewModel.cancelAddAccount() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel & Go Back")
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "“From darkness into light”",
                style = MaterialTheme.typography.labelMedium,
                fontStyle = FontStyle.Italic,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "Qur'an — Surah Al-Baqarah 2:257 & Surah Ibrahim 14:1",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
        }
    }

    accountToRemove?.let { acc ->
        AlertDialog(
            onDismissRequest = { accountToRemove = null },
            title = { Text("Remove Account?") },
            text = {
                Text("Remove ${acc.displayName.ifBlank { acc.studentId }} (${acc.studentId}) and all its cached data from this device?")
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = acc.studentId
                    accountToRemove = null
                    viewModel.removeSavedAccount(id)
                }) {
                    Text("Remove", color = Color(0xFFB91C1C))
                }
            },
            dismissButton = {
                TextButton(onClick = { accountToRemove = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
