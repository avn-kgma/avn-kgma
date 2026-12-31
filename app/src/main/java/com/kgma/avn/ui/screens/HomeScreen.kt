package com.kgma.avn.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kgma.avn.model.ScoreEntry
import com.kgma.avn.ui.AvnViewModel
import com.kgma.avn.ui.components.TabLoadingScreen
import com.kgma.avn.util.AppStrings
import com.kgma.avn.util.Translator
import java.util.Locale

private val GradientPurpleBlue = Brush.horizontalGradient(
    colors = listOf(Color(0xFF744EE8), Color(0xFF5A6EEA), Color(0xFF3B93DF))
)

@Composable
fun HomeScreen(
    viewModel: AvnViewModel,
    onOpenJournal: (subjectName: String, semesterName: String) -> Unit = { _, _ -> }
) {
    val data by viewModel.dashboard.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val blurEnabled by viewModel.blurEnabled.collectAsState()
    val lang by viewModel.language.collectAsState()
    val str = AppStrings.of(lang)
    if (isLoading && data.profile.fio.isBlank() && data.scores.isEmpty() && data.contracts.isEmpty() && data.orders.isEmpty()) {
        TabLoadingScreen(message = str.refreshing, blurEnabled = blurEnabled)
        return
    }
    val latestOrder = data.orders.maxByOrNull { it.idRate }
    val currentGroup = data.groups.maxByOrNull { it.rate }

    val semesters = remember(data.scores) {
        data.scores.map { it.semester }.filter { it.isNotBlank() }.distinct()
    }
    var selectedSem by remember(semesters) { mutableStateOf(semesters.lastOrNull().orEmpty()) }
    val semScores = remember(data.scores, selectedSem) {
        if (selectedSem.isBlank()) data.scores else data.scores.filter { it.semester == selectedSem }
    }
    val semGpa = remember(semScores) {
        val valid = semScores.filter { it.credits > 0 && it.gpaPoints > 0 }
        val creds = valid.sumOf { it.credits }
        if (creds > 0) valid.sumOf { it.gpaPoints * it.credits } / creds else 0.0
    }

    val semesterSummaries = remember(data.scores) {
        data.scores.groupBy { it.semester }.entries.map { (sem, list) ->
            val ects = list.sumOf { it.credits }
            val valid = list.filter { it.credits > 0 && it.gpaPoints > 0 }
            val c = valid.sumOf { it.credits }
            val gpa = if (c > 0) valid.sumOf { it.gpaPoints * it.credits } / c else 0.0
            Triple(sem, ects, gpa)
        }
    }

    val totalContract = data.contracts.sumOf { it.totalAmount }
    val totalPaid = data.contracts.sumOf { it.paidAmount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Purple-Blue Gradient Student Banner
        item("banner") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(GradientPurpleBlue)
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val avatarBitmap = remember(data.profile.photoBase64) {
                        val b64 = data.profile.photoBase64
                        if (b64.isBlank()) null else runCatching {
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }.getOrNull()
                    }
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap,
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = data.profile.fio.ifBlank { "Student" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        val facultyText = latestOrder?.faculty.orEmpty().ifBlank {
                            currentGroup?.let { "Course ${it.rate} • Group ${it.nameGroup}" }.orEmpty()
                        }
                        if (facultyText.isNotBlank()) {
                            Text(
                                text = facultyText,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!latestOrder?.speciality.isNullOrBlank()) {
                            Text(
                                text = latestOrder!!.speciality,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("GPA", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                        Text(
                            text = String.format(Locale.US, "%.2f", data.overallGpa),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF22E568)
                        )
                    }
                }
            }
        }

        // 2. Academic Progress Interactive Bar Chart Card
        if (semScores.isNotEmpty()) {
            item("performance") {
                var selectedBar by remember(selectedSem) { mutableStateOf<ScoreEntry?>(null) }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(str.academicProgress, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = String.format(Locale.US, "%.2f", semGpa),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF3B82F6)
                            )
                        }
                        if (semesters.size > 1) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                semesters.forEach { sem ->
                                    FilterChip(
                                        selected = selectedSem == sem,
                                        onClick = { selectedSem = sem },
                                        label = { Text(sem) }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        // Interactive clickable bars with labels
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(165.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            semScores.forEach { s ->
                                val isSelected = selectedBar == s
                                val barColor = when {
                                    s.scorePercent >= 85.0 -> Color(0xFF16C759) // Green (85-100%)
                                    s.scorePercent >= 75.0 -> Color(0xFF4F78F7) // Blue (75-85%)
                                    s.scorePercent >= 60.0 -> Color(0xFFEAB308) // Yellow (60-75%)
                                    else -> Color(0xFFEF4444) // Red (<60%)
                                }
                                val frac = (s.scorePercent.toFloat() / 100f).coerceIn(0.08f, 1f)
                                val shortLabel = s.discipline.take(8).trim()

                                Column(
                                    modifier = Modifier
                                        .width(56.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (isSelected) {
                                                onOpenJournal(s.discipline, s.semester)
                                            } else {
                                                selectedBar = s
                                            }
                                        }
                                        .padding(horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Text(
                                        text = "${s.scorePercent.toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) barColor else Color.Gray
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(frac)
                                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                                .background(
                                                    if (isSelected) barColor else barColor.copy(alpha = 0.82f)
                                                )
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        // Tooltip / Quick-open bar when a subject bar is tapped
                        val active = selectedBar
                        if (active != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable { onOpenJournal(active.discipline, active.semester) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = active.discipline,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", active.scorePercent)}% • Grade ${active.letterGrade.ifBlank { "-" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                                TextButton(onClick = { onOpenJournal(active.discipline, active.semester) }) {
                                    Text(str.openJournal)
                                    Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = str.tapBarHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Gray
                            )
                        }
                    }
                }
            }
        }

        // 3. Purple-Blue Gradient Semester ECTS / GPA Card
        if (semesterSummaries.isNotEmpty()) {
            item("sem_table") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(GradientPurpleBlue)
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(str.semester, color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.4f))
                            Text("ECTS", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.8f))
                            Text("GPA", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.8f))
                        }
                        semesterSummaries.forEachIndexed { idx, (sem, ects, gpa) ->
                            val prevGpa = semesterSummaries.getOrNull(idx - 1)?.third
                            val isUp = prevGpa != null && gpa >= prevGpa
                            val isDown = prevGpa != null && gpa < prevGpa
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(sem, color = Color.White, modifier = Modifier.weight(1.4f))
                                Text(String.format(Locale.US, "%.2f", ects), color = Color.White, modifier = Modifier.weight(0.8f))
                                Row(modifier = Modifier.weight(0.8f), verticalAlignment = Alignment.CenterVertically) {
                                    Text(String.format(Locale.US, "%.2f", gpa), color = Color.White, fontWeight = FontWeight.Bold)
                                    if (isUp) {
                                        Icon(Icons.Default.ArrowDropUp, contentDescription = null, tint = Color(0xFF22E568), modifier = Modifier.size(20.dp))
                                    } else if (isDown) {
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Contract & Payment Donut Charts
        if (data.contracts.isNotEmpty()) {
            item("donuts") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DonutSummaryCard(
                        title = str.contract,
                        amount = totalContract,
                        paidRatio = if (totalContract > 0) (totalPaid / totalContract).toFloat().coerceIn(0f, 1f) else 1f,
                        ringColor = Color(0xFF4F78F7),
                        modifier = Modifier.weight(1f)
                    )
                    DonutSummaryCard(
                        title = str.paid,
                        amount = totalPaid,
                        paidRatio = if (totalContract > 0) (totalPaid / totalContract).toFloat().coerceIn(0f, 1f) else 1f,
                        ringColor = Color(0xFF16C759),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item("news_header") {
            Text(
                text = str.announcements,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (data.news.isEmpty()) {
            item("no_news") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(str.noAnnouncements, modifier = Modifier.padding(16.dp), color = Color.Gray)
                }
            }
        } else {
            items(data.news, key = { it.id }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(item.message, style = MaterialTheme.typography.bodyMedium)
                        if (item.author.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(item.author, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DonutSummaryCard(
    title: String,
    amount: Double,
    paidRatio: Float,
    ringColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = Color.Gray, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${String.format(Locale.US, "%,.0f", amount)} SOM",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Canvas(modifier = Modifier.size(72.dp)) {
                val stroke = Stroke(width = 20f, cap = StrokeCap.Round)
                drawArc(
                    color = Color(0xFFE2E8F0),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * paidRatio,
                    useCenter = false,
                    style = stroke
                )
            }
        }
    }
}
