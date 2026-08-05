package com.budgettracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budgettracker.app.data.CategorySpend
import com.budgettracker.app.data.DaySpend
import com.budgettracker.app.data.FeatureFlags
import com.budgettracker.app.data.NetTotals
import com.budgettracker.app.data.Repository
import com.budgettracker.app.data.SummaryPeriod
import com.budgettracker.app.data.sinceEpochMillis
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(repo: Repository) {
    var selectedPeriod by remember { mutableStateOf(SummaryPeriod.MONTH) }
    val since = remember(selectedPeriod) { selectedPeriod.sinceEpochMillis() }

    val categorySpend by remember(since) { repo.categorySpend(since) }.collectAsState(initial = emptyList())
    val totalSpent = categorySpend.sumOf { it.total }

    // Optional feature 18: Net expenses (money in vs money out). Reuses the same reactive,
    // threshold-aware Flow as categorySpend, just summed differently.
    val netTotals by remember(since) { repo.netTotals(since) }.collectAsState(initial = NetTotals(0.0, 0.0, 0.0))

    // Optional feature 2: spending projection (month view only — "days left" only makes sense
    // for a period you're partway through in a predictable way)
    var projectedTotal by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(FeatureFlags.spendingProjection.value, selectedPeriod, totalSpent) {
        projectedTotal = if (FeatureFlags.spendingProjection.value && selectedPeriod == SummaryPeriod.MONTH) {
            val cal = Calendar.getInstance()
            val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            if (dayOfMonth > 0) (totalSpent / dayOfMonth) * daysInMonth else null
        } else null
    }

    // Optional feature 3: month-over-month comparison. Also refetches when the amount
    // threshold filter changes, since previousMonthCategorySpend() respects it too.
    var previousMonthSpend by remember { mutableStateOf<List<CategorySpend>>(emptyList()) }
    LaunchedEffect(
        FeatureFlags.monthComparison.value, selectedPeriod, categorySpend,
        FeatureFlags.amountThresholdFilter.value, FeatureFlags.amountThresholdValue.value
    ) {
        previousMonthSpend = if (FeatureFlags.monthComparison.value && selectedPeriod == SummaryPeriod.MONTH) {
            repo.previousMonthCategorySpend()
        } else emptyList()
    }
    val previousMonthTotal = previousMonthSpend.sumOf { it.total }

    // Optional feature 13: daily spend heatmap (month view only). Also refetches on threshold change.
    var dailySpend by remember { mutableStateOf<List<DaySpend>>(emptyList()) }
    LaunchedEffect(
        FeatureFlags.spendingHeatmap.value, selectedPeriod, categorySpend,
        FeatureFlags.amountThresholdFilter.value, FeatureFlags.amountThresholdValue.value
    ) {
        dailySpend = if (FeatureFlags.spendingHeatmap.value && selectedPeriod == SummaryPeriod.MONTH) {
            repo.dailySpendThisMonth()
        } else emptyList()
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Spend Summary", style = MaterialTheme.typography.titleMedium)

        if (FeatureFlags.amountThresholdFilter.value && FeatureFlags.amountThresholdValue.value > 0) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Excluding transactions of ₹%.0f or more".format(FeatureFlags.amountThresholdValue.value),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SummaryPeriod.entries.forEachIndexed { index, period ->
                SegmentedButton(
                    selected = selectedPeriod == period,
                    onClick = { selectedPeriod = period },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = SummaryPeriod.entries.size)
                ) {
                    Text(period.label)
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            "₹%.2f".format(totalSpent),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )
        Text("spent ${selectedPeriod.label.lowercase()}", style = MaterialTheme.typography.bodyMedium)

        if (projectedTotal != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Projected to spend ₹%.2f by month end at this pace".format(projectedTotal),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        if (FeatureFlags.monthComparison.value && selectedPeriod == SummaryPeriod.MONTH && previousMonthTotal > 0) {
            Spacer(Modifier.height(4.dp))
            val delta = totalSpent - previousMonthTotal
            val deltaPct = (delta / previousMonthTotal * 100).toInt()
            val direction = if (delta >= 0) "more" else "less"
            Text(
                "%d%% %s than last month (₹%.2f)".format(kotlin.math.abs(deltaPct), direction, previousMonthTotal),
                style = MaterialTheme.typography.bodySmall,
                color = if (delta > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }

        if (FeatureFlags.netExpensesView.value) {
            Spacer(Modifier.height(16.dp))
            NetExpensesCard(netTotals)
        }

        if (FeatureFlags.spendingHeatmap.value && selectedPeriod == SummaryPeriod.MONTH && dailySpend.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            SpendingHeatmap(dailySpend)
        }

        Spacer(Modifier.height(20.dp))
        Divider()
        Spacer(Modifier.height(8.dp))

        if (categorySpend.isEmpty()) {
            Text(
                "No spends in this period yet.",
                modifier = Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            Text("By Category", style = MaterialTheme.typography.titleSmall)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(categorySpend) { cat ->
                    val prevAmount = previousMonthSpend.find { it.category == cat.category }?.total
                    SummaryCategoryRow(cat, totalSpent, prevAmount)
                }
            }
        }
    }
}

@Composable
private fun NetExpensesCard(totals: NetTotals) {
    val netIsPositive = totals.net <= 0 // received more than spent
    Card(shape = MaterialTheme.shapes.medium, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Net Expenses", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
            Spacer(Modifier.height(6.dp))
            Text(
                if (netIsPositive) "You received more than you spent" else "You spent more than you received",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SpendingHeatmap(dailySpend: List<DaySpend>) {
    val cal = remember { Calendar.getInstance() }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val today = cal.get(Calendar.DAY_OF_MONTH)

    val spendByDay = remember(dailySpend) {
        dailySpend.associate { it.day.substringAfterLast("-").toInt() to it.total }
    }
    val maxSpend = spendByDay.values.maxOrNull() ?: 0.0

    Column {
        Text("Daily Spend This Month", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        (1..daysInMonth).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { day ->
                    val spend = spendByDay[day] ?: 0.0
                    val fraction = if (maxSpend > 0) (spend / maxSpend).toFloat() else 0f
                    val isToday = day == today
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (spend > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f + fraction * 0.65f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            day.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isToday) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SummaryCategoryRow(cat: CategorySpend, totalSpent: Double, previousMonthAmount: Double?) {
    val pct = if (totalSpent > 0) (cat.total / totalSpent * 100).toInt() else 0
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(cat.category)
            Text("₹%.2f · %d%%".format(cat.total, pct), fontWeight = FontWeight.Medium)
        }
        if (FeatureFlags.monthComparison.value && previousMonthAmount != null && previousMonthAmount > 0) {
            val delta = cat.total - previousMonthAmount
            val deltaPct = (delta / previousMonthAmount * 100).toInt()
            val direction = if (delta >= 0) "more" else "less"
            Text(
                "%d%% %s than last month".format(kotlin.math.abs(deltaPct), direction),
                style = MaterialTheme.typography.labelSmall,
                color = if (delta > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }
}
