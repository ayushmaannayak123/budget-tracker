package com.budgettracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budgettracker.app.data.AppCashback
import com.budgettracker.app.data.Repository

@Composable
fun CashbackScreen(repo: Repository) {
    val cashbackByApp by remember { repo.cashbackByApp() }.collectAsState(initial = emptyList())
    val maxCashback = cashbackByApp.maxOfOrNull { it.total } ?: 0.0
    val totalCashback = cashbackByApp.sumOf { it.total }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Cashback This Month", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("₹%.2f total".format(totalCashback), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Ranked by which UPI/wallet app has credited you the most cashback, based on cashback SMS/notifications detected.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (cashbackByApp.isEmpty()) {
            item { EmptyState("No cashback detected yet", "Cashback credits from your UPI/wallet apps will show up here once detected.") }
        }

        items(cashbackByApp) { c -> CashbackBarRow(c, maxCashback) }
    }
}

@Composable
private fun CashbackBarRow(entry: AppCashback, maxCashback: Double) {
    val fraction = if (maxCashback > 0) (entry.total / maxCashback).toFloat().coerceIn(0f, 1f) else 0f
    val accent = MaterialTheme.colorScheme.secondary

    Card(shape = MaterialTheme.shapes.medium, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(entry.sourceApp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("₹%.2f · %d credits".format(entry.total, entry.count), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent)
                )
            }
        }
    }
}
