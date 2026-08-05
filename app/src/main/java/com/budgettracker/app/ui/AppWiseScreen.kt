package com.budgettracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budgettracker.app.data.MerchantSpend
import com.budgettracker.app.data.Repository
import com.budgettracker.app.util.MerchantCategorizer

@Composable
fun AppWiseScreen(repo: Repository) {
    val merchantSpend by remember { repo.appWiseSpend() }.collectAsState(initial = emptyList())
    val maxSpend = merchantSpend.maxOfOrNull { it.total } ?: 0.0

    if (merchantSpend.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState("No merchant spending yet", "Spend from an app like Zomato, Blinkit, or Uber and it'll show up here, broken down individually.")
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Spending by App / Merchant — This Month", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(merchantSpend) { m -> MerchantBarRow(m, maxSpend) }
    }
}

@Composable
private fun MerchantBarRow(spend: MerchantSpend, maxSpend: Double) {
    val fraction = if (maxSpend > 0) (spend.total / maxSpend).toFloat().coerceIn(0f, 1f) else 0f
    val category = remember(spend.merchant) { MerchantCategorizer.categorize(spend.merchant) }
    val accent = CategoryStyle.colorFor(category)
    val displayName = com.budgettracker.app.data.VendorAliases.resolve(spend.merchant)

    Card(shape = MaterialTheme.shapes.medium, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(CategoryStyle.iconFor(category), contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(displayName, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("₹%.2f · %d txns".format(spend.total, spend.count), style = MaterialTheme.typography.bodySmall)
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
