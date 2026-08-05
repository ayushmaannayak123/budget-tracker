package com.budgettracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budgettracker.app.data.Budget
import com.budgettracker.app.data.CategorySpend
import com.budgettracker.app.data.FeatureFlags
import com.budgettracker.app.data.NetTotals
import com.budgettracker.app.data.RecurringMerchant
import com.budgettracker.app.data.Repository

@Composable
fun DashboardScreen(
    repo: Repository,
    onOpenScamAlerts: () -> Unit = {},
    onOpenTransactions: () -> Unit = {},
    onOpenCategory: (String) -> Unit = {},
    onOpenCashback: () -> Unit = {}
) {
    val categorySpend by remember { repo.categorySpend() }.collectAsState(initial = emptyList())
    val budgets by remember { repo.allBudgets() }.collectAsState(initial = emptyList())
    val unreviewedScamCount by remember { repo.unreviewedScamAlertCount() }.collectAsState(initial = 0)
    val netTotals by remember { repo.netTotals() }.collectAsState(initial = NetTotals(0.0, 0.0, 0.0))
    val cashbackByApp by remember { repo.cashbackByApp() }.collectAsState(initial = emptyList())
    val totalCashback = cashbackByApp.sumOf { it.total }

    val overallBudget = budgets.find { it.category == "Overall" }
    val totalSpent = categorySpend.sumOf { it.total }

    var recurring by remember { mutableStateOf<List<RecurringMerchant>>(emptyList()) }
    LaunchedEffect(FeatureFlags.subscriptionDetector.value, categorySpend) {
        if (FeatureFlags.subscriptionDetector.value) recurring = repo.detectRecurringMerchants()
    }

    var owedToMe by remember { mutableStateOf(0.0) }
    LaunchedEffect(FeatureFlags.splitExpense.value, categorySpend) {
        if (FeatureFlags.splitExpense.value) owedToMe = repo.totalOwedToMe()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (FeatureFlags.scamDetector.value && unreviewedScamCount > 0) {
            item { ScamAlertBanner(count = unreviewedScamCount, onClick = onOpenScamAlerts) }
        }

        item {
            HeroSpendCard(totalSpent, overallBudget, onClick = onOpenTransactions)
            if (FeatureFlags.amountThresholdFilter.value && FeatureFlags.amountThresholdValue.value > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Excluding transactions of ₹%.0f or more".format(FeatureFlags.amountThresholdValue.value),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (FeatureFlags.netExpensesView.value) {
            item { DashboardNetCard(netTotals) }
        }

        item { CashbackCard(totalCashback, onClick = onOpenCashback) }

        if (FeatureFlags.splitExpense.value && owedToMe > 0) {
            item {
                InsightCard(
                    icon = Icons.Filled.CardGiftcard,
                    accent = MaterialTheme.colorScheme.tertiary,
                    title = "Owed to you",
                    value = "₹%.2f".format(owedToMe),
                    subtitle = "From transactions marked as shared expenses"
                )
            }
        }

        if (FeatureFlags.subscriptionDetector.value && recurring.isNotEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Possible subscriptions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(8.dp))
                        recurring.forEach { r ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(r.merchant, style = MaterialTheme.typography.bodyMedium)
                                Text("~₹%.2f · seen %dx".format(r.averageAmount, r.occurrences), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("By Category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        }

        if (categorySpend.isEmpty()) {
            item {
                EmptyState(
                    "No spends detected yet",
                    "Once notification access / SMS permission is granted, transactions will start appearing here automatically. You can also add one manually from the Transactions tab."
                )
            }
        } else {
            items(categorySpend) { cat ->
                val budget = budgets.find { it.category == cat.category }
                CategoryRow(cat, budget, onClick = { onOpenCategory(cat.category) })
            }
        }
    }
}

@Composable
private fun ScamAlertBanner(count: Int, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (count == 1) "1 possible scam message" else "$count possible scam messages",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text("Tap to review", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

@Composable
private fun HeroSpendCard(totalSpent: Double, overallBudget: Budget?, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.linearGradient(
                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
                )
            )
            .clickable(onClick = onClick)
            .padding(20.dp)
    ) {
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "This Month",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                )
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = "View all transactions",
                    tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "₹%.2f".format(totalSpent),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Text("spent so far · tap to view history", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f))

            if (overallBudget != null) {
                Spacer(Modifier.height(16.dp))
                val fraction = if (overallBudget.monthlyLimit > 0) (totalSpent / overallBudget.monthlyLimit).toFloat().coerceIn(0f, 1f) else 0f
                val barColor = budgetProgressColor(fraction)
                Box(
                    Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(6.dp))
                            .background(barColor)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "₹%.2f of ₹%.2f budget".format(totalSpent, overallBudget.monthlyLimit),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
private fun DashboardNetCard(totals: NetTotals) {
    val netIsPositive = totals.net <= 0
    Card(shape = MaterialTheme.shapes.medium, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Net This Month", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Spent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("₹%.2f".format(totals.debitTotal), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                }
                Column {
                    Text("Received", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("₹%.2f".format(totals.creditTotal), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }
                Column {
                    Text("Net", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "₹%.2f".format(kotlin.math.abs(totals.net)),
                        fontWeight = FontWeight.Bold,
                        color = if (netIsPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun CashbackCard(totalCashback: Double, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Cashback", style = MaterialTheme.typography.titleSmall)
                Text("₹%.2f this month".format(totalCashback), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = "View cashback", tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun InsightCard(icon: ImageVector, accent: Color, title: String, value: String, subtitle: String) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.12f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CategoryRow(cat: CategorySpend, budget: Budget?, onClick: () -> Unit) {
    val accent = CategoryStyle.colorFor(cat.category)
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(CategoryStyle.iconFor(cat.category), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(cat.category, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text("₹%.2f".format(cat.total), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (budget != null) {
                Spacer(Modifier.height(10.dp))
                BudgetProgressBar(spent = cat.total, limit = budget.monthlyLimit)
            }
        }
    }
}

/**
 * Blue = plenty remaining, orange = getting close, red = near/exceeded.
 * Matches the budget's own alert threshold where possible so "getting close" lines up with
 * when you'd actually get notified.
 */
@Composable
fun budgetProgressColor(fraction: Float): Color = when {
    fraction >= 0.95f -> MaterialTheme.colorScheme.error
    fraction >= 0.75f -> Color(0xFFE8A33D) // orange
    else -> Color(0xFF3B82F6) // blue
}

@Composable
fun BudgetProgressBar(spent: Double, limit: Double) {
    val fraction = if (limit > 0) (spent / limit).toFloat().coerceIn(0f, 1f) else 0f
    LinearProgressIndicator(
        progress = fraction,
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
        color = budgetProgressColor(fraction),
        trackColor = MaterialTheme.colorScheme.surfaceVariant
    )
    Spacer(Modifier.height(3.dp))
    Text(
        "₹%.2f of ₹%.2f".format(spent, limit),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
fun EmptyState(title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
