package com.kgma.avn.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kgma.avn.ui.AvnViewModel
import com.kgma.avn.util.AppLanguage
import com.kgma.avn.util.AppStrings
import com.kgma.avn.util.AppThemeMode
import com.kgma.avn.util.Translator

@Composable
fun ProfileScreen(viewModel: AvnViewModel) {
    val context = LocalContext.current
    val data by viewModel.dashboard.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val lang by viewModel.language.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val accounts by viewModel.savedAccounts.collectAsState()
    val activeId by viewModel.activeAccountId.collectAsState()
    val githubRelease by viewModel.githubRelease.collectAsState()
    val isCheckingGithub by viewModel.isCheckingGithub.collectAsState()
    val markAlertsEnabled by viewModel.markAlertsEnabled.collectAsState()
    val widgetOpenApp by viewModel.widgetOpenApp.collectAsState()
    val widgetScheduleDays by viewModel.widgetScheduleDays.collectAsState()
    val widgetMarkSubjects by viewModel.widgetMarkSubjects.collectAsState()
    val disciplines by viewModel.vmDisciplines.collectAsState()
    val liveTranslateEnabled by viewModel.liveTranslateEnabled.collectAsState()
    val liveTranslateDownloading by viewModel.liveTranslateDownloading.collectAsState()
    val liveTranslateReady by viewModel.liveTranslateReady.collectAsState()
    var showWidgetSubjects by remember { mutableStateOf(false) }
    val str = AppStrings.of(lang)
    var showLogoutDialog by remember { mutableStateOf(false) }
    val p = data.profile
    val currentGroup = data.groups.maxByOrNull { it.rate }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item("lang_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(str.languageLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppLanguage.entries.forEach { option ->
                            FilterChip(
                                selected = lang == option,
                                onClick = { viewModel.setLanguage(option) },
                                label = { Text(option.displayName) }
                            )
                        }
                    }
                    if (lang == AppLanguage.EN) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Live Google Translate (RU → EN)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (liveTranslateEnabled) {
                                        "Active • Translates & caches unseen Russian text"
                                    } else {
                                        "Translates unseen Russian text via Google Translate"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                            }
                            if (liveTranslateDownloading) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Switch(
                                checked = liveTranslateEnabled,
                                onCheckedChange = { viewModel.setLiveTranslateEnabled(it) }
                            )
                        }
                    }
                    Text(
                        text = if (lang == AppLanguage.RU) "Тема" else "Theme",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(if (lang == AppLanguage.RU) mode.ruLabel else mode.enLabel) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = if (lang == AppLanguage.RU) "Уведомления об оценках" else "Mark & Rework Alerts",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (lang == AppLanguage.RU) "Отслеживать новые оценки и отработки" else "Track new marks & rework updates",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                        Switch(
                            checked = markAlertsEnabled,
                            onCheckedChange = { viewModel.setMarkAlertsEnabled(it) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = if (lang == AppLanguage.RU) "Открывать приложение по виджету" else "Open App on Widget Tap",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (lang == AppLanguage.RU) "Нажатие на виджет открывает приложение" else "Tapping a widget opens the app",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                        Switch(
                            checked = widgetOpenApp,
                            onCheckedChange = { viewModel.setWidgetOpenApp(it) }
                        )
                    }
                    Text(
                        text = if (lang == AppLanguage.RU) "Дни в виджете расписания" else "Schedule Widget Days",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3, 5, 7).forEach { days ->
                            FilterChip(
                                selected = widgetScheduleDays == days,
                                onClick = { viewModel.setWidgetScheduleDays(days) },
                                label = { Text("${days}d") }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showWidgetSubjects = !showWidgetSubjects },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (lang == AppLanguage.RU) {
                                "Предметы виджета оценок (${widgetMarkSubjects.size})"
                            } else {
                                "Marks Widget Subjects (${widgetMarkSubjects.size})"
                            }
                        )
                    }
                    if (showWidgetSubjects) {
                        if (disciplines.isEmpty()) {
                            Text(
                                text = if (lang == AppLanguage.RU) "Загрузите журнал, чтобы выбрать предметы." else "Load Journal first to pick subjects.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                disciplines.forEach { d ->
                                    val checked = d.label in widgetMarkSubjects
                                    FilterChip(
                                        selected = checked,
                                        onClick = { viewModel.toggleWidgetMarkSubject(d.label) },
                                        label = { Text(Translator.tr(d.label, lang)) }
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { viewModel.refreshMarksWidget() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (lang == AppLanguage.RU) "Обновить виджеты" else "Refresh Widgets")
                        }
                    }
                }
            }
        }

        item("profile_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(str.profileTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    ProfileRow("Full Name", p.fio)
                    ProfileRow("Student ID / INN", p.inn)
                    if (currentGroup != null) {
                        ProfileRow("Course & Group", "Course ${currentGroup.rate} • Group ${currentGroup.nameGroup}")
                    }
                    ProfileRow("Birth Date", p.birthDate)
                    ProfileRow("Gender", Translator.tr(p.gender, lang))
                    ProfileRow("Citizenship", Translator.tr(p.citizenship, lang))
                    ProfileRow("Nationality", Translator.tr(p.nationality, lang))
                    ProfileRow("Email", p.email)
                    if (p.phone.isNotBlank()) ProfileRow("Phone", p.phone)
                }
            }
        }

        item("actions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { viewModel.refresh() },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isLoading) str.refreshing else str.refreshData)
                }

                Button(
                    onClick = { showLogoutDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(str.signOut)
                }

                OutlinedButton(
                    onClick = { viewModel.checkGithubUpdate() },
                    enabled = !isCheckingGithub,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isCheckingGithub) "..." else str.fetchGithub)
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Logout") },
            text = { Text("Do you want to keep your Student ID on this device or remove the account completely?") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    viewModel.logout(removeCompletely = true)
                }) {
                    Text("Remove Completely", color = Color(0xFFB91C1C))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    viewModel.logout(removeCompletely = false)
                }) {
                    Text("Logout Only")
                }
            }
        )
    }

    githubRelease?.let { rel ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissGithubRelease() },
            title = { Text(rel.name.ifBlank { rel.tagName }) },
            text = { Text(rel.body.ifBlank { "Latest release ${rel.tagName} on GitHub." }) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissGithubRelease()
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rel.downloadUrl)))
                }) {
                    Text("Download APK")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissGithubRelease() }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    if (value.isBlank()) return
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
        HorizontalDivider(modifier = Modifier.padding(top = 8.dp), color = Color(0xFFF1F5F9))
    }
}
