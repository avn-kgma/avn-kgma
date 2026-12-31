package com.kgma.avn.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kgma.avn.ui.AvnViewModel
import com.kgma.avn.ui.components.TabLoadingScreen
import com.kgma.avn.util.AppStrings
import java.util.Locale

@Composable
fun FinanceScreen(viewModel: AvnViewModel) {
    val data by viewModel.dashboard.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val blurEnabled by viewModel.blurEnabled.collectAsState()
    val lang by viewModel.language.collectAsState()
    val str = AppStrings.of(lang)
    if (isLoading && data.contracts.isEmpty() && data.orders.isEmpty()) {
        TabLoadingScreen(message = str.refreshing, blurEnabled = blurEnabled)
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item("contracts_hdr") {
            Text(
                text = str.tuitionContracts,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(data.contracts) { c ->
            val progress = if (c.totalAmount > 0) (c.paidAmount / c.totalAmount).toFloat().coerceIn(0f, 1f) else 0f
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Year ${c.year} (Course ${c.idRate})", fontWeight = FontWeight.Bold)
                        Text(
                            text = if (c.debtAmount <= 0) "Paid" else "Due: ${String.format(Locale.US, "%,.0f", c.debtAmount)}",
                            color = if (c.debtAmount <= 0) Color(0xFF15803D) else Color(0xFFB91C1C),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (c.speciality.isNotBlank()) {
                        Text(c.speciality, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Paid: ${String.format(Locale.US, "%,.0f", c.paidAmount)}", style = MaterialTheme.typography.bodySmall)
                        Text("Total: ${String.format(Locale.US, "%,.0f", c.totalAmount)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item("orders_hdr") {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = str.academicOrders,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(data.orders) { ord ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ord.action, fontWeight = FontWeight.SemiBold)
                        Text(ord.date, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Text(
                        "${ord.years} • Course ${ord.idRate} • Group ${ord.groupName} • ${ord.semester}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (ord.speciality.isNotBlank()) {
                        Text(ord.speciality, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
            }
        }
    }
}
