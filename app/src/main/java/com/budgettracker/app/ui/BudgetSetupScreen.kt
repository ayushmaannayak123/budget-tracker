package com.budgettracker.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budgettracker.app.data.Budget
import com.budgettracker.app.data.Repository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val standardCategories = listOf("Overall") + com.budgettracker.app.util.MerchantCategorizer.allCategories

@Composable
fun BudgetSetupScreen(repo: Repository) {
    val budgets by remember { repo.allBudgets() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val snackbarHostState = LocalSnackbarHostState.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Set Monthly Budgets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Set an overall monthly limit and, optionally, per-category limits. You'll get an alert once you cross the threshold (default 80%) for any budget you set.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(standardCategories) { category ->
            val existing = budgets.find { it.category == category }
            BudgetInputRow(
                category = category,
                existing = existing,
                onSave = { limit, threshold ->
                    scope.launch {
                        repo.setBudget(Budget(category = category, monthlyLimit = limit, alertThresholdPercent = threshold))
                        snackbarHostState.showSnackbar("Budget saved successfully.")
                    }
                },
                onDelete = {
                    scope.launch {
                        val toRestore = existing
                        repo.deleteBudget(category)
                        val result = snackbarHostState.showSnackbar(
                            message = "Budget removed for $category",
                            actionLabel = "Undo",
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed && toRestore != null) {
                            repo.setBudget(toRestore)
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun BudgetInputRow(
    category: String,
    existing: Budget?,
    onSave: (Double, Int) -> Unit,
    onDelete: () -> Unit
) {
    val hasBudget = existing != null && existing.monthlyLimit > 0
    var isEditing by remember(existing == null) { mutableStateOf(!hasBudget) }
    var limitText by remember(existing) { mutableStateOf(existing?.monthlyLimit?.let { formatAmountInput(it) } ?: "") }
    var threshold by remember(existing) { mutableStateOf(existing?.alertThresholdPercent ?: 80) }
    val accent = CategoryStyle.colorFor(category)

    // Guaranteed-visible confirmation shown directly in the row, independent of the app-wide
    // snackbar -- fires the instant the button is tapped, not after the DB write completes,
    // so there's no possible timing gap where nothing appears to happen.
    var justSaved by remember { mutableStateOf(false) }
    LaunchedEffect(justSaved) {
        if (justSaved) {
            delay(2000)
            justSaved = false
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(CategoryStyle.iconFor(category), contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(category, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                AnimatedVisibility(visible = justSaved, enter = fadeIn(), exit = fadeOut()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Saved", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (hasBudget && !isEditing && !justSaved) {
                    AssistChip(
                        onClick = {},
                        enabled = false,
                        label = { Text("Set", style = MaterialTheme.typography.labelSmall) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            disabledLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            if (hasBudget && !isEditing) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "₹%.2f / month · alert at %d%%".format(existing!!.monthlyLimit, existing.alertThresholdPercent),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { isEditing = true }) { Text("Edit Budget") }
                    Spacer(Modifier.width(4.dp))
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Remove") }
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = { Text("Monthly limit (₹)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val limit = limitText.toDoubleOrNull() ?: return@Button
                        onSave(limit, threshold)
                        justSaved = true
                        isEditing = false
                    }) { Text(if (hasBudget) "Save Changes" else "Set Budget") }
                }
                Spacer(Modifier.height(8.dp))
                Text("Alert at ${threshold}% used", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = threshold.toFloat(),
                    onValueChange = { threshold = it.toInt() },
                    valueRange = 50f..100f,
                    steps = 9
                )
                if (hasBudget) {
                    TextButton(onClick = { isEditing = false }) { Text("Cancel") }
                }
            }
        }
    }
}

private fun formatAmountInput(amount: Double): String =
    if (amount == amount.toLong().toDouble()) amount.toLong().toString() else amount.toString()
