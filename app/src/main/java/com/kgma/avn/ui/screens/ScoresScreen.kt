package com.kgma.avn.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kgma.avn.ui.AvnViewModel
import com.kgma.avn.ui.components.TabLoadingScreen
import com.kgma.avn.util.AppStrings
import java.util.Locale

@Composable
fun ScoresScreen(viewModel: AvnViewModel) {
    val data by viewModel.dashboard.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val blurEnabled by viewModel.blurEnabled.collectAsState()
    val lang by viewModel.language.collectAsState()
    val str = AppStrings.of(lang)
    if (isLoading && data.scores.isEmpty()) {
        TabLoadingScreen(message = str.refreshing, blurEnabled = blurEnabled)
        return
    }
    val years = remember(data.scores) {
        listOf("All") + data.scores.map { it.year }.filter { it.isNotBlank() }.distinct()
    }
    var selectedYear by remember { mutableStateOf("All") }

    val filtered = remember(data.scores, selectedYear) {
        if (selectedYear == "All") data.scores else data.scores.filter { it.year == selectedYear }
    }

    val filteredGpa = remember(filtered) {
        val valid = filtered.filter { it.credits > 0 && it.gpaPoints > 0 }
        val creds = valid.sumOf { it.credits }
        if (creds > 0) valid.sumOf { it.gpaPoints * it.credits } / creds else 0.0
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item("filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    years.forEach { yr ->
                        FilterChip(
                            selected = selectedYear == yr,
                            onClick = { selectedYear = yr },
                            label = { Text(yr) }
                        )
                    }
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${filtered.size} Subjects • ${String.format(Locale.US, "%.1f", filtered.sumOf { it.credits })} Credits",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "GPA: ${String.format(Locale.US, "%.2f", filteredGpa)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (filtered.isNotEmpty()) {
                    val barColor = MaterialTheme.colorScheme.primary
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Score Distribution (%)", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                            Spacer(modifier = Modifier.height(8.dp))
                            Canvas(modifier = Modifier.fillMaxWidth().height(84.dp)) {
                                val count = filtered.size.coerceAtLeast(1)
                                val gap = 6f
                                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)
                                filtered.forEachIndexed { idx, s ->
                                    val h = ((s.scorePercent.toFloat() / 100f).coerceIn(0.05f, 1f)) * size.height
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(idx * (barW + gap), size.height - h),
                                        size = Size(barW, h),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        items(filtered) { s ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.discipline, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "${s.year} • ${s.semester} • ${s.examType}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                        Text(
                            text = "${s.credits} cr • ${s.hours} hrs • ${String.format(Locale.US, "%.1f", s.scorePercent)}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    val badgeColor = when {
                        s.letterGrade.startsWith("A") -> Color(0xFF15803D)
                        s.letterGrade.startsWith("B") -> Color(0xFF0284C7)
                        s.letterGrade.startsWith("C") -> Color(0xFFD97706)
                        s.letterGrade.isBlank() -> Color(0xFF6B7280)
                        else -> Color(0xFFB91C1C)
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(badgeColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = s.letterGrade.ifBlank { "-" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    }
                }
            }
        }
    }
}
