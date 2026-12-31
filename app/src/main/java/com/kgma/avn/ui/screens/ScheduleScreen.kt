package com.kgma.avn.ui.screens

import android.app.DatePickerDialog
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kgma.avn.ui.AvnViewModel
import com.kgma.avn.util.AppStrings
import com.kgma.avn.util.Translator
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private enum class ScheduleRange(val label: String) {
    THREE_DAYS("Today + 2 Days"),
    WEEK_BROWSER("Week Browser"),
    BY_DATE("By Date")
}

@Composable
fun ScheduleScreen(viewModel: AvnViewModel) {
    val context = LocalContext.current
    val lang by viewModel.language.collectAsState()
    val str = AppStrings.of(lang)
    val dir by viewModel.kgmaDirectory.collectAsState()
    val facultyId by viewModel.kgmaFacultyId.collectAsState()
    val facultyName by viewModel.kgmaFacultyName.collectAsState()
    val course by viewModel.kgmaCourse.collectAsState()
    val groupId by viewModel.kgmaGroupId.collectAsState()
    val groupName by viewModel.kgmaGroupName.collectAsState()
    val lessons by viewModel.kgmaLessons.collectAsState()
    val weekMonday by viewModel.scheduleWeekMonday.collectAsState()
    val selectedDate by viewModel.scheduleSelectedDate.collectAsState()
    val isLoading by viewModel.isLoadingSchedule.collectAsState()
    val blurEnabled by viewModel.blurEnabled.collectAsState()

    var selectedRange by remember { mutableStateOf(ScheduleRange.THREE_DAYS) }

    LaunchedEffect(Unit) {
        if (dir == null) viewModel.loadKgmaDirectory()
    }

    if (isLoading && dir == null && lessons.isEmpty()) {
        com.kgma.avn.ui.components.TabLoadingScreen(message = str.refreshing, blurEnabled = blurEnabled)
        return
    }

    val today = LocalDate.now()
    val thisMonday = remember(today) { today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }

    val visibleLessons = remember(lessons, selectedRange, today, weekMonday, selectedDate) {
        when (selectedRange) {
            ScheduleRange.THREE_DAYS -> {
                val allowed = setOf(today.toString(), today.plusDays(1).toString(), today.plusDays(2).toString())
                lessons.filter { it.dateIso in allowed }
            }
            ScheduleRange.WEEK_BROWSER -> {
                val end = weekMonday.plusDays(6)
                lessons.filter {
                    val d = runCatching { LocalDate.parse(it.dateIso) }.getOrNull()
                    d != null && !d.isBefore(weekMonday) && !d.isAfter(end)
                }
            }
            ScheduleRange.BY_DATE -> {
                val target = selectedDate.toString()
                lessons.filter { it.dateIso == target }
            }
        }
    }
    val groupedByDate = remember(visibleLessons) {
        visibleLessons.groupBy { it.dateIso }
    }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH) }
    val fullDateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH) }
    val shortFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item("controls") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (dir == null) {
                        OutlinedButton(
                            onClick = { viewModel.loadKgmaDirectory() },
                            enabled = !isLoading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isLoading) "Loading..." else "Load Streams, Courses & Groups")
                        }
                    } else {
                        val d = dir!!
                        val faculties = d.faculties
                        val courses = d.coursesByFaculty[facultyId].orEmpty()
                        val groups = d.groupsByFacultyCourse[facultyId]?.get(course).orEmpty()

                        ScheduleDropdown(
                            label = str.streamFaculty,
                            selected = Translator.tr(facultyName, lang).ifBlank { str.streamFaculty },
                            items = faculties.map { it.id to Translator.tr(it.name, lang) },
                            onSelect = { id, name -> viewModel.selectKgmaFaculty(id, name) }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ScheduleDropdown(
                                label = str.course,
                                selected = course.ifBlank { "-" },
                                items = courses.map { it to "${str.course} $it" },
                                modifier = Modifier.weight(1f),
                                onSelect = { c, _ -> viewModel.selectKgmaCourse(c) }
                            )
                            ScheduleDropdown(
                                label = str.group,
                                selected = groupName.ifBlank { "-" },
                                items = groups.map { it.id to it.name },
                                modifier = Modifier.weight(1f),
                                onSelect = { id, name -> viewModel.selectKgmaGroup(id, name) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedRange == ScheduleRange.THREE_DAYS,
                                onClick = {
                                    selectedRange = ScheduleRange.THREE_DAYS
                                    viewModel.fetchKgmaSchedule()
                                },
                                label = { Text(str.todayPlus2) }
                            )
                            FilterChip(
                                selected = selectedRange == ScheduleRange.WEEK_BROWSER,
                                onClick = {
                                    selectedRange = ScheduleRange.WEEK_BROWSER
                                    viewModel.jumpScheduleToWeek(weekMonday)
                                },
                                label = { Text(str.weekBrowser) }
                            )
                            FilterChip(
                                selected = selectedRange == ScheduleRange.BY_DATE,
                                onClick = {
                                    selectedRange = ScheduleRange.BY_DATE
                                    viewModel.searchScheduleByDate(selectedDate)
                                },
                                label = { Text(str.byDate) }
                            )
                        }
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    }

                    if (selectedRange == ScheduleRange.WEEK_BROWSER) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.stepScheduleWeek(-1) }, enabled = !isLoading) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous week")
                            }
                            OutlinedButton(
                                onClick = {
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d -> viewModel.jumpScheduleToWeek(LocalDate.of(y, m + 1, d)) },
                                        weekMonday.year,
                                        weekMonday.monthValue - 1,
                                        weekMonday.dayOfMonth
                                    ).show()
                                },
                                enabled = !isLoading
                            ) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("${weekMonday.format(shortFmt)} – ${weekMonday.plusDays(6).format(shortFmt)}, ${weekMonday.year}")
                            }
                            IconButton(onClick = { viewModel.stepScheduleWeek(1) }, enabled = !isLoading) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next week")
                            }
                        }
                    } else if (selectedRange == ScheduleRange.BY_DATE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.searchScheduleByDate(selectedDate.minusDays(1)) }, enabled = !isLoading) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
                            }
                            OutlinedButton(
                                onClick = {
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d -> viewModel.searchScheduleByDate(LocalDate.of(y, m + 1, d)) },
                                        selectedDate.year,
                                        selectedDate.monthValue - 1,
                                        selectedDate.dayOfMonth
                                    ).show()
                                },
                                enabled = !isLoading
                            ) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(selectedDate.format(fullDateFmt))
                            }
                            IconButton(onClick = { viewModel.searchScheduleByDate(selectedDate.plusDays(1)) }, enabled = !isLoading) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
                            }
                        }
                    }
                }
            }
        }

        if (groupedByDate.isEmpty() && isLoading) {
            item("loading") {
                com.kgma.avn.ui.components.TabLoadingScreen(
                    message = str.refreshing,
                    blurEnabled = blurEnabled,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp)
                )
            }
        } else if (groupedByDate.isEmpty() && !isLoading) {
            val rangeDesc = when (selectedRange) {
                ScheduleRange.THREE_DAYS -> "Today + Next 2 Days"
                ScheduleRange.WEEK_BROWSER -> "${weekMonday.format(shortFmt)} – ${weekMonday.plusDays(6).format(shortFmt)}, ${weekMonday.year}"
                ScheduleRange.BY_DATE -> selectedDate.format(fullDateFmt)
            }
            item("empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = if (groupId.isBlank()) "Select your Stream, Course, and Group above."
                        else "No classes scheduled on kgma.kg for $rangeDesc.",
                        modifier = Modifier.padding(16.dp),
                        color = Color.Gray
                    )
                }
            }
        } else {
            groupedByDate.forEach { (dateIso, dayLessons) ->
                val dateObj = runCatching { LocalDate.parse(dateIso) }.getOrNull()
                val header = when (dateObj) {
                    today -> "TODAY • ${dateObj.format(dateFmt).uppercase()}"
                    today.plusDays(1) -> "TOMORROW • ${dateObj.format(dateFmt).uppercase()}"
                    null -> dateIso
                    else -> dateObj.format(dateFmt).uppercase()
                }

                item("hdr_$dateIso") {
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(dayLessons) { lesson ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lesson.timeRange.replace("-", "\n"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = Translator.tr(lesson.title, lang),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val sub = buildList {
                                    if (lesson.lessonType.isNotBlank()) add(Translator.tr(lesson.lessonType, lang))
                                    if (lesson.room.isNotBlank()) add(Translator.tr(lesson.room, lang))
                                }.joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleDropdown(
    label: String,
    selected: String,
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
    onSelect: (id: String, name: String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedTextField(
            value = selected,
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
                .clickable(enabled = items.isNotEmpty()) { expanded = true }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { (id, name) ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        expanded = false
                        onSelect(id, name)
                    }
                )
            }
        }
    }
}
