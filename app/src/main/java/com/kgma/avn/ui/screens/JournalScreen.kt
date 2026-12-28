package com.kgma.avn.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kgma.avn.api.JournalEntry
import com.kgma.avn.api.VmOption
import com.kgma.avn.ui.AvnViewModel
import com.kgma.avn.util.AppLanguage
import com.kgma.avn.util.AppStrings
import com.kgma.avn.util.Translator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class JournalMode {
    BY_SUBJECT,
    BY_DATE,
    ALL_REWORKS,
    ALL_ABSENTEE
}

private enum class MarkFilter(val key: String) {
    ALL("all"),
    ABSENTEE("absentee"),
    FIVE("5"),
    FOUR("4"),
    THREE("3"),
    TWO("2"),
    ONE("1")
}

@Composable
fun JournalScreen(viewModel: AvnViewModel) {
    val context = LocalContext.current
    val lang by viewModel.language.collectAsState()
    val str = AppStrings.of(lang)
    val years by viewModel.vmYears.collectAsState()
    val halfYears by viewModel.vmHalfYears.collectAsState()
    val semesters by viewModel.vmSemesters.collectAsState()
    val disciplines by viewModel.vmDisciplines.collectAsState()
    val lessonTypes by viewModel.vmLessonTypes.collectAsState()
    val teachers by viewModel.vmTeachers.collectAsState()
    val entries by viewModel.vmJournal.collectAsState()
    val isLoading by viewModel.isLoadingJournal.collectAsState()

    val selectedDate by viewModel.vmSelectedDate.collectAsState()
    val dateMarks by viewModel.vmDateMarks.collectAsState()
    val isLoadingDateMarks by viewModel.isLoadingDateMarks.collectAsState()

    val reworks by viewModel.vmReworks.collectAsState()
    val isLoadingReworks by viewModel.isLoadingReworks.collectAsState()

    val selYear by viewModel.selYear.collectAsState()
    val selHalfYear by viewModel.selHalfYear.collectAsState()
    val selSemester by viewModel.selSemester.collectAsState()
    val selDiscipline by viewModel.selDiscipline.collectAsState()
    val selLessonType by viewModel.selLessonType.collectAsState()
    val selTeacher by viewModel.selTeacher.collectAsState()

    var journalMode by remember { mutableStateOf(JournalMode.BY_SUBJECT) }
    var markFilter by remember { mutableStateOf(MarkFilter.ALL) }
    var reworkSubjectFilter by remember { mutableStateOf<VmOption?>(null) }
    var sortNewestFirst by remember { mutableStateOf(true) }
    val subjectModeSignal by viewModel.journalSubjectModeSignal.collectAsState()

    val displayedReworks = remember(reworks, reworkSubjectFilter, sortNewestFirst) {
        val filtered = reworkSubjectFilter?.let { subj ->
            reworks.filter { it.subject == subj.label }
        } ?: reworks
        if (sortNewestFirst) {
            filtered.sortedByDescending { parseVisitDate(it.visitDate) ?: LocalDate.MIN }
        } else {
            filtered.sortedBy { parseVisitDate(it.visitDate) ?: LocalDate.MAX }
        }
    }

    androidx.compose.runtime.LaunchedEffect(subjectModeSignal) {
        if (subjectModeSignal > 0) {
            journalMode = JournalMode.BY_SUBJECT
        }
    }

    val filteredEntries = remember(entries, markFilter) {
        when (markFilter) {
            MarkFilter.ALL -> entries
            MarkFilter.ABSENTEE -> entries.filter { it.otsenka.trim().toIntOrNull() == null || it.missedHours > 0 }
            MarkFilter.FIVE -> entries.filter { it.otsenka.trim() == "5" }
            MarkFilter.FOUR -> entries.filter { it.otsenka.trim() == "4" }
            MarkFilter.THREE -> entries.filter { it.otsenka.trim() == "3" }
            MarkFilter.TWO -> entries.filter { it.otsenka.trim() == "2" }
            MarkFilter.ONE -> entries.filter { it.otsenka.trim() == "1" }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item("mode_switch") {
            var filterMenuOpen by remember { mutableStateOf(false) }
            val isFilterActive = journalMode == JournalMode.ALL_REWORKS || journalMode == JournalMode.ALL_ABSENTEE
            val filterLabel = when (journalMode) {
                JournalMode.ALL_REWORKS -> str.reworks
                JournalMode.ALL_ABSENTEE -> str.absentee
                else -> if (lang == AppLanguage.RU) "Фильтр" else "Filter"
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = journalMode == JournalMode.BY_SUBJECT,
                    onClick = { journalMode = JournalMode.BY_SUBJECT },
                    label = { Text(str.bySubject) }
                )
                FilterChip(
                    selected = journalMode == JournalMode.BY_DATE,
                    onClick = { journalMode = JournalMode.BY_DATE },
                    label = { Text(str.byDate) }
                )
                Box {
                    FilterChip(
                        selected = isFilterActive,
                        onClick = { filterMenuOpen = true },
                        label = { Text(filterLabel) },
                        trailingIcon = {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    )
                    DropdownMenu(
                        expanded = filterMenuOpen,
                        onDismissRequest = { filterMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("${str.reworks} (1 & 2)") },
                            onClick = {
                                filterMenuOpen = false
                                journalMode = JournalMode.ALL_REWORKS
                                viewModel.fetchAllReworks(onlyAbsentee = false)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(str.absentee) },
                            onClick = {
                                filterMenuOpen = false
                                journalMode = JournalMode.ALL_ABSENTEE
                                viewModel.fetchAllReworks(onlyAbsentee = true)
                            }
                        )
                    }
                }
            }
        }

        item("selectors") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VmDropdown(str.year, selYear, years, lang, Modifier.weight(1f)) { viewModel.selectVmYear(it) }
                        VmDropdown(str.term, selHalfYear, halfYears, lang, Modifier.weight(1f)) { viewModel.selectVmHalfYear(it) }
                    }
                    VmDropdown(str.semester, selSemester, semesters, lang, Modifier.fillMaxWidth()) { viewModel.selectVmSemester(it) }

                    if (journalMode == JournalMode.BY_SUBJECT) {
                        VmDropdown(str.subject, selDiscipline, disciplines, lang, Modifier.fillMaxWidth()) { viewModel.selectVmDiscipline(it) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VmDropdown(str.classType, selLessonType, lessonTypes, lang, Modifier.weight(1f)) { viewModel.selectVmLessonType(it) }
                            VmDropdown(str.teacher, selTeacher, teachers, lang, Modifier.weight(1f)) { viewModel.selectVmTeacher(it) }
                        }
                    } else if (journalMode == JournalMode.BY_DATE) {
                        val fmtDisplay = remember { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            val picked = LocalDate.of(y, m + 1, d)
                                            viewModel.fetchJournalByDate(picked)
                                        },
                                        selectedDate.year,
                                        selectedDate.monthValue - 1,
                                        selectedDate.dayOfMonth
                                    ).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(selectedDate.format(fmtDisplay))
                            }
                            Button(
                                onClick = { viewModel.fetchJournalByDate(selectedDate) },
                                enabled = !isLoadingDateMarks && disciplines.isNotEmpty()
                            ) {
                                Text(str.check)
                            }
                        }
                    } else {
                        val isAbs = journalMode == JournalMode.ALL_ABSENTEE
                        val allSubjectsOpt = remember(lang) {
                            VmOption(id = -1, label = if (lang == AppLanguage.RU) "Все предметы" else "All Subjects")
                        }
                        val subjectOptions = remember(allSubjectsOpt, disciplines) {
                            listOf(allSubjectsOpt) + disciplines
                        }
                        val activeSubj = reworkSubjectFilter?.takeIf { s -> disciplines.any { it.id == s.id } } ?: allSubjectsOpt
                        VmDropdown(
                            label = str.subject,
                            selected = activeSubj,
                            options = subjectOptions,
                            lang = lang,
                            modifier = Modifier.fillMaxWidth()
                        ) { opt ->
                            reworkSubjectFilter = if (opt.id == -1) null else opt
                        }

                        var sortMenuOpen by remember { mutableStateOf(false) }
                        val sortLabel = if (sortNewestFirst) {
                            if (lang == AppLanguage.RU) "Сначала новые" else "Newest → Oldest"
                        } else {
                            if (lang == AppLanguage.RU) "Сначала старые" else "Oldest → Newest"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { sortMenuOpen = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(sortLabel, maxLines = 1)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text(if (lang == AppLanguage.RU) "Сначала новые" else "Newest → Oldest") },
                                        onClick = {
                                            sortNewestFirst = true
                                            sortMenuOpen = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (lang == AppLanguage.RU) "Сначала старые" else "Oldest → Newest") },
                                        onClick = {
                                            sortNewestFirst = false
                                            sortMenuOpen = false
                                        }
                                    )
                                }
                            }
                            Button(
                                onClick = { viewModel.fetchAllReworks(onlyAbsentee = isAbs) },
                                enabled = !isLoadingReworks && disciplines.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isLoadingReworks) str.refreshing else if (isAbs) str.absentee else "${str.reworks} (1 & 2)")
                            }
                        }
                    }
                }
            }
        }

        if (journalMode == JournalMode.ALL_REWORKS || journalMode == JournalMode.ALL_ABSENTEE) {
            if (isLoadingReworks) {
                item("loading_reworks") {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                }
            } else if (displayedReworks.isEmpty()) {
                item("empty_reworks") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(str.noReworks, modifier = Modifier.padding(16.dp), color = Color.Gray)
                    }
                }
            } else {
                items(displayedReworks.size) { i ->
                    val m = displayedReworks[i]
                    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                    val (statusColor, cardBg) = if (isDarkSurface) {
                        when (m.attempt) {
                            1 -> Color(0xFF4ADE80) to Color(0xFF132E20)
                            2 -> Color(0xFFFB7185) to Color(0xFF361621)
                            3 -> Color(0xFFFBBF24) to Color(0xFF382811)
                            else -> Color(0xFFFB7185) to Color(0xFF2B1822)
                        }
                    } else {
                        when (m.attempt) {
                            1 -> Color(0xFF15803D) to Color(0xFFE8FAEF)
                            2 -> Color(0xFFBE123C) to Color(0xFFFFEEEF)
                            3 -> Color(0xFFB45309) to Color(0xFFF5CF99)
                            else -> Color(0xFFBE123C) to Color(0xFFFFF1F2)
                        }
                    }
                    val primaryTextColor = if (isDarkSurface) Color(0xFFF1F5F9) else Color(0xFF111827)
                    val secondaryTextColor = if (isDarkSurface) Color(0xFFCBD5E1) else Color(0xFF4B5563)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(Translator.tr(m.subject, lang), fontWeight = FontWeight.SemiBold, color = primaryTextColor)
                                Text(
                                    text = "${m.visitDate} • ${Translator.tr(m.lessonType, lang)} • ${m.teacher}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryTextColor
                                )
                                Text(
                                    text = "${str.hoursLabel}: ${m.timesCount} • ${str.missedLabel}: ${m.missedHours.toInt()} ${str.hrsUnit}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryTextColor
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = Translator.tr(m.otsenka, lang).ifBlank { "${m.scoreBall}" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                    }
                }
            }
            return@LazyColumn
        }

        if (journalMode == JournalMode.BY_DATE) {
            if (isLoadingDateMarks) {
                item("loading_date") {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                }
            } else if (dateMarks.isEmpty()) {
                item("empty_date") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(
                            text = "No class marks found for ${selectedDate.format(DateTimeFormatter.ofPattern("dd.MM.yy"))}. Tap the date above to pick another day.",
                            modifier = Modifier.padding(16.dp),
                            color = Color.Gray
                        )
                    }
                }
            } else {
                items(dateMarks.size) { i ->
                    val m = dateMarks[i]
                    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                    val (statusColor, cardBg) = if (isDarkSurface) {
                        when (m.attempt) {
                            1 -> Color(0xFF4ADE80) to Color(0xFF132E20)
                            2 -> Color(0xFFFB7185) to Color(0xFF361621)
                            3 -> Color(0xFFFBBF24) to Color(0xFF382811)
                            else -> Color(0xFF94A3B8) to MaterialTheme.colorScheme.surface
                        }
                    } else {
                        when (m.attempt) {
                            1 -> Color(0xFF15803D) to Color(0xFFE8FAEF)
                            2 -> Color(0xFFBE123C) to Color(0xFFFFEEEF)
                            3 -> Color(0xFFB45309) to Color(0xFFF5CF99)
                            else -> Color(0xFF475569) to MaterialTheme.colorScheme.surface
                        }
                    }
                    val primaryTextColor = if (isDarkSurface) Color(0xFFF1F5F9) else Color(0xFF111827)
                    val secondaryTextColor = if (isDarkSurface) Color(0xFFCBD5E1) else Color(0xFF4B5563)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(Translator.tr(m.subject, lang), fontWeight = FontWeight.SemiBold, color = primaryTextColor)
                                Text(
                                    text = "${Translator.tr(m.lessonType, lang)} • ${m.teacher}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryTextColor
                                )
                                Text(
                                    text = "${str.hoursLabel}: ${m.timesCount} • ${str.missedLabel}: ${m.missedHours.toInt()} ${str.hrsUnit}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = secondaryTextColor
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = Translator.tr(m.otsenka, lang).ifBlank { "${m.scoreBall}" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                    }
                }
            }
            return@LazyColumn
        }

        if (isLoading) {
            item("loading") {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
        }

        if (entries.isNotEmpty()) {
            item("graphs") {
                JournalAnalyticsCard(entries, str)
            }

            item("mark_filters") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MarkFilter.entries.forEach { mf ->
                        val label = when (mf) {
                            MarkFilter.ALL -> str.allMarks
                            MarkFilter.ABSENTEE -> str.absentee
                            else -> mf.key
                        }
                        FilterChip(
                            selected = markFilter == mf,
                            onClick = { markFilter = mf },
                            label = { Text(label) }
                        )
                    }
                }
            }

            item("legend") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LegendDot(str.makeupBefore, Color(0xFF16A34A))
                    LegendDot(str.makeupAfter, Color(0xFFE11D48))
                    LegendDot(str.makeupLow, Color(0xFFD97706))
                }
            }

            itemsIndexed(filteredEntries) { idx, e ->
                val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                val (statusColor, cardBg) = if (isDarkSurface) {
                    when (e.attempt) {
                        1 -> Color(0xFF4ADE80) to Color(0xFF132E20)
                        2 -> Color(0xFFFB7185) to Color(0xFF361621)
                        3 -> Color(0xFFFBBF24) to Color(0xFF382811)
                        else -> Color(0xFF94A3B8) to MaterialTheme.colorScheme.surface
                    }
                } else {
                    when (e.attempt) {
                        1 -> Color(0xFF15803D) to Color(0xFFE8FAEF)
                        2 -> Color(0xFFBE123C) to Color(0xFFFFEEEF)
                        3 -> Color(0xFFB45309) to Color(0xFFF5CF99)
                        else -> Color(0xFF475569) to MaterialTheme.colorScheme.surface
                    }
                }
                val primaryTextColor = if (isDarkSurface) Color(0xFFF1F5F9) else Color(0xFF111827)
                val secondaryTextColor = if (isDarkSurface) Color(0xFFCBD5E1) else Color(0xFF4B5563)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(statusColor.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${idx + 1}", fontWeight = FontWeight.Bold, color = statusColor)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.visitDate, fontWeight = FontWeight.SemiBold, color = primaryTextColor)
                            Text(
                                text = "${str.hoursLabel}: ${e.timesCount} • ${str.missedLabel}: ${e.missedHours.toInt()} ${str.hrsUnit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryTextColor
                            )
                        }
                        Text(
                            text = Translator.tr(e.otsenka, lang).ifBlank { "${e.scoreBall}" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }
            }

            item("summary_footer") {
                val sumPoints = entries.sumOf { it.scoreBall }
                val avgPoints = entries.map { it.scoreBall }.average().takeIf { !it.isNaN() } ?: 0.0
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${str.total}: ${String.format(Locale.US, "%.0f", sumPoints)}", fontWeight = FontWeight.Bold)
                        Text("${str.averageScore}: ${String.format(Locale.US, "%.2f", avgPoints)}", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (!isLoading) {
            item("empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = str.selectJournalHint,
                        modifier = Modifier.padding(16.dp),
                        color = Color.Gray
                    )
                }
            }
        }
    }
}

private fun parseVisitDate(raw: String): LocalDate? {
    val s = raw.trim()
    if (s.isBlank()) return null
    val formats = listOf(
        DateTimeFormatter.ofPattern("dd.MM.yy"),
        DateTimeFormatter.ofPattern("dd.MM.yyyy"),
        DateTimeFormatter.ISO_LOCAL_DATE
    )
    for (fmt in formats) {
        val parsed = runCatching { LocalDate.parse(s, fmt) }.getOrNull()
        if (parsed != null) return parsed
    }
    return null
}

@Composable
private fun JournalAnalyticsCard(entries: List<JournalEntry>, str: AppStrings) {
    val totalMissed = entries.sumOf { it.missedHours }
    val avgScore = entries.map { it.scoreBall }.average().takeIf { !it.isNaN() } ?: 0.0
    val totalScore = entries.sumOf { it.scoreBall }
    val scores = entries.map { it.scoreBall.toFloat() }
    val maxScore = (scores.maxOrNull() ?: 5f).coerceAtLeast(1f)
    val lineColor = MaterialTheme.colorScheme.primary

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(str.journalGraph, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(str.totalMissed, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text("${totalMissed.toInt()} ${str.hrsUnit}", fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                }
                Column {
                    Text(str.totalPoints, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text(String.format(Locale.US, "%.1f", totalScore), fontWeight = FontWeight.Bold)
                }
                Column {
                    Text(str.averageScore, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text(String.format(Locale.US, "%.2f", avgScore), fontWeight = FontWeight.Bold, color = lineColor)
                }
            }

            if (scores.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .padding(vertical = 6.dp)
                ) {
                    val stepX = size.width / (scores.size - 1).coerceAtLeast(1)
                    val path = Path()
                    scores.forEachIndexed { i, v ->
                        val x = i * stepX
                        val y = size.height - (v / maxScore) * (size.height - 16f) - 8f
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = lineColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
                    scores.forEachIndexed { i, v ->
                        val x = i * stepX
                        val y = size.height - (v / maxScore) * (size.height - 16f) - 8f
                        drawCircle(color = lineColor, radius = 8f, center = Offset(x, y))
                    }
                }
            }
        }
    }
}

private fun parseVisitDate(raw: String): LocalDate? {
    val s = raw.trim()
    if (s.isBlank()) return null
    val formats = listOf(
        DateTimeFormatter.ofPattern("dd.MM.yy"),
        DateTimeFormatter.ofPattern("dd.MM.yyyy"),
        DateTimeFormatter.ISO_LOCAL_DATE
    )
    for (fmt in formats) {
        val parsed = runCatching { LocalDate.parse(s, fmt) }.getOrNull()
        if (parsed != null) return parsed
    }
    return null
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
    }
}

@Composable
private fun VmDropdown(
    label: String,
    selected: VmOption?,
    options: List<VmOption>,
    lang: AppLanguage,
    modifier: Modifier = Modifier,
    onSelect: (VmOption) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedTextField(
            value = Translator.tr(selected?.label.orEmpty(), lang),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(enabled = options.isNotEmpty()) { expanded = true }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(Translator.tr(opt.label, lang)) },
                    onClick = {
                        expanded = false
                        onSelect(opt)
                    }
                )
            }
        }
    }
}

private fun parseVisitDate(raw: String): LocalDate? {
    val s = raw.trim()
    if (s.isBlank()) return null
    val formats = listOf(
        DateTimeFormatter.ofPattern("dd.MM.yy"),
        DateTimeFormatter.ofPattern("dd.MM.yyyy"),
        DateTimeFormatter.ISO_LOCAL_DATE
    )
    for (fmt in formats) {
        val parsed = runCatching { LocalDate.parse(s, fmt) }.getOrNull()
        if (parsed != null) return parsed
    }
    return null
}
