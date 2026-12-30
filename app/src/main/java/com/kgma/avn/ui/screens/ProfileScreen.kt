package com.kgma.avn.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
    val materialYouEnabled by viewModel.materialYouEnabled.collectAsState()
    val widgetMaterialYou by viewModel.widgetMaterialYou.collectAsState()
    val blurEnabled by viewModel.blurEnabled.collectAsState()
    val accounts by viewModel.savedAccounts.collectAsState()
    val activeId by viewModel.activeAccountId.collectAsState()
    val githubRelease by viewModel.githubRelease.collectAsState()
    val isCheckingGithub by viewModel.isCheckingGithub.collectAsState()
    val markAlertsEnabled by viewModel.markAlertsEnabled.collectAsState()
    val nextClassAlertsEnabled by viewModel.nextClassAlertsEnabled.collectAsState()
    val widgetOpenApp by viewModel.widgetOpenApp.collectAsState()
    val widgetScheduleDays by viewModel.widgetScheduleDays.collectAsState()
    val widgetMarkSubjects by viewModel.widgetMarkSubjects.collectAsState()
    val disciplines by viewModel.vmDisciplines.collectAsState()
    val liveTranslateEnabled by viewModel.liveTranslateEnabled.collectAsState()
    val liveTranslateDownloading by viewModel.liveTranslateDownloading.collectAsState()
    val liveTranslateReady by viewModel.liveTranslateReady.collectAsState()
    var showWidgetSubjects by remember { mutableStateOf(false) }
    var expandLang by remember { mutableStateOf(false) }
    var expandTheme by remember { mutableStateOf(false) }
    var expandWidgets by remember { mutableStateOf(false) }
    var expandAlerts by remember { mutableStateOf(false) }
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
                    SettingsDropdownSection(
                        title = str.languageLabel,
                        summary = lang.displayName + if (lang == AppLanguage.EN && liveTranslateEnabled) " • Live Translate" else "",
                        expanded = expandLang,
                        onToggle = { expandLang = !expandLang }
                    ) {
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
                            SettingsToggleRow(
                                title = "Live Google Translate (RU → EN)",
                                subtitle = if (liveTranslateEnabled) {
                                    "Active • Translates & caches unseen Russian text"
                                } else {
                                    "Translates unseen Russian text via Google Translate"
                                },
                                checked = liveTranslateEnabled,
                                isLoading = liveTranslateDownloading,
                                onCheckedChange = { viewModel.setLiveTranslateEnabled(it) }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    val themeLabel = if (lang == AppLanguage.RU) themeMode.ruLabel else themeMode.enLabel
                    val paletteLabel = if (materialYouEnabled) "Material You" else if (lang == AppLanguage.RU) "Фиолетовая" else "Purple"
                    SettingsDropdownSection(
                        title = if (lang == AppLanguage.RU) "Тема" else "Theme",
                        summary = "$themeLabel • $paletteLabel",
                        expanded = expandTheme,
                        onToggle = { expandTheme = !expandTheme }
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(if (lang == AppLanguage.RU) mode.ruLabel else mode.enLabel) }
                                )
                            }
                        }
                        SettingsToggleRow(
                            title = if (lang == AppLanguage.RU) "Тема Material You" else "Material You Theme",
                            subtitle = if (lang == AppLanguage.RU) "Использовать цвета обоев (Android 12+)" else "Follow system wallpaper colors (Android 12+)",
                            checked = materialYouEnabled,
                            onCheckedChange = { viewModel.setMaterialYouEnabled(it) }
                        )
                        SettingsToggleRow(
                            title = if (lang == AppLanguage.RU) "Размытие при переходах" else "Blur Animations",
                            subtitle = if (lang == AppLanguage.RU) "Плавное размытие фона и вкладок (Android 12+)" else "Smooth blur on sheets & tab transitions (Android 12+)",
                            checked = blurEnabled,
                            onCheckedChange = { viewModel.setBlurEnabled(it) }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    val alertsSummary = when {
                        markAlertsEnabled && nextClassAlertsEnabled -> if (lang == AppLanguage.RU) "Оценки + Пары" else "Marks + Classes"
                        markAlertsEnabled -> if (lang == AppLanguage.RU) "Оценки" else "Marks"
                        nextClassAlertsEnabled -> if (lang == AppLanguage.RU) "Пары" else "Classes"
                        else -> if (lang == AppLanguage.RU) "Выкл" else "Off"
                    }
                    SettingsDropdownSection(
                        title = if (lang == AppLanguage.RU) "Уведомления" else "Notifications",
                        summary = alertsSummary,
                        expanded = expandAlerts,
                        onToggle = { expandAlerts = !expandAlerts }
                    ) {
                        SettingsToggleRow(
                            title = if (lang == AppLanguage.RU) "Уведомления об оценках" else "Mark & Rework Alerts",
                            subtitle = if (lang == AppLanguage.RU) "Отслеживать новые оценки и отработки" else "Track new marks & rework updates",
                            checked = markAlertsEnabled,
                            onCheckedChange = { viewModel.setMarkAlertsEnabled(it) }
                        )
                        SettingsToggleRow(
                            title = if (lang == AppLanguage.RU) "Напоминания о парах" else "Next Class Reminders",
                            subtitle = if (lang == AppLanguage.RU) "Уведомлять за 15 мин до начала пары" else "Notify 15 min before next scheduled class",
                            checked = nextClassAlertsEnabled,
                            onCheckedChange = { viewModel.setNextClassAlertsEnabled(it) }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    val widgetSummary = buildString {
                        append("${widgetScheduleDays}d")
                        if (widgetMaterialYou) append(" • Material You")
                        append(if (widgetOpenApp) " • Tap: App" else " • Tap: Off")
                    }
                    SettingsDropdownSection(
                        title = if (lang == AppLanguage.RU) "Виджеты" else "Widgets",
                        summary = widgetSummary,
                        expanded = expandWidgets,
                        onToggle = { expandWidgets = !expandWidgets }
                    ) {
                        SettingsToggleRow(
                            title = if (lang == AppLanguage.RU) "Открывать приложение по виджету" else "Open App on Widget Tap",
                            subtitle = if (lang == AppLanguage.RU) "Нажатие на виджет открывает приложение" else "Tapping a widget opens the app",
                            checked = widgetOpenApp,
                            onCheckedChange = { viewModel.setWidgetOpenApp(it) }
                        )
                        SettingsToggleRow(
                            title = if (lang == AppLanguage.RU) "Виджеты Material You" else "Material You Widgets",
                            subtitle = if (lang == AppLanguage.RU) "Применять цвета обоев только к виджетам" else "Apply Material You colors to widgets (Android 12+)",
                            checked = widgetMaterialYou,
                            onCheckedChange = { viewModel.setWidgetMaterialYou(it) }
                        )
                        Text(
                            text = if (lang == AppLanguage.RU) "Дни в виджете расписания" else "Schedule Widget Days",
                            style = MaterialTheme.typography.titleSmall,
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
        }

        item("profile_card") {
            val genderTr = remember(p.gender, lang) { Translator.tr(p.gender, lang) }
            val citizenTr = remember(p.citizenship, lang) { Translator.tr(p.citizenship, lang) }
            val nationTr = remember(p.nationality, lang) { Translator.tr(p.nationality, lang) }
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
                    ProfileRow("Gender", genderTr)
                    ProfileRow("Citizenship", citizenTr)
                    ProfileRow("Nationality", nationTr)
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
private fun SettingsDropdownSection(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (summary.isNotBlank()) {
                    Text(summary, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = Color.Gray
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    isLoading: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(8.dp))
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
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
