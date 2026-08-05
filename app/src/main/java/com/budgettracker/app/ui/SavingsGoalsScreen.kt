package com.budgettracker.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budgettracker.app.data.Repository
import com.budgettracker.app.data.SavingsGoal
import kotlinx.coroutines.launch

@Composable
fun SavingsGoalsScreen(repo: Repository) {
    val goals by remember { repo.allSavingsGoals() }.collectAsState(initial = emptyList())
    var showAddDialog by remember { mutableStateOf(false) }
    var addingToGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = LocalSnackbarHostState.current

    Box(Modifier.fillMaxSize()) {
        if (goals.isEmpty()) {
            EmptyState(
                "No savings goals yet",
                "Set something you're saving toward -- a trip, an emergency fund, a purchase -- and track progress here."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(goals, key = { it.id }) { goal ->
                    SavingsGoalRow(
                        goal = goal,
                        onAddSavings = { addingToGoal = goal },
                        onDelete = {
                            scope.launch {
                                repo.deleteSavingsGoal(goal.id)
                                snackbarHostState.showSnackbar("Goal deleted.")
                            }
                        }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add savings goal")
        }
    }

    if (showAddDialog) {
        NewGoalDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, target ->
                scope.launch {
                    repo.saveSavingsGoal(SavingsGoal(name = name, targetAmount = target))
                    snackbarHostState.showSnackbar("Goal created.")
                }
                showAddDialog = false
            }
        )
    }

    addingToGoal?.let { goal ->
        AddSavingsDialog(
            goal = goal,
            onDismiss = { addingToGoal = null },
            onConfirm = { amount ->
                scope.launch {
                    repo.updateSavingsGoal(goal.copy(savedAmount = goal.savedAmount + amount))
                    snackbarHostState.showSnackbar("Added ₹%.2f toward \"${goal.name}\".".format(amount))
                }
                addingToGoal = null
            }
        )
    }
}

@Composable
private fun SavingsGoalRow(goal: SavingsGoal, onAddSavings: () -> Unit, onDelete: () -> Unit) {
    val fraction = if (goal.targetAmount > 0) (goal.savedAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
    val reached = goal.savedAmount >= goal.targetAmount && goal.targetAmount > 0

    Card(shape = MaterialTheme.shapes.medium, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(goal.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete goal")
                }
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = fraction,
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "₹%.2f of ₹%.2f saved".format(goal.savedAmount, goal.targetAmount),
                style = MaterialTheme.typography.bodySmall
            )
            if (reached) {
                Text("Goal reached!", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            } else {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onAddSavings) { Text("Add savings") }
            }
        }
    }
}

@Composable
private fun NewGoalDialog(onDismiss: () -> Unit, onConfirm: (String, Double) -> Unit) {
    var name by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Savings Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("What are you saving for?") }, singleLine = true)
                OutlinedTextField(value = targetText, onValueChange = { targetText = it }, label = { Text("Target amount (₹)") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val target = targetText.toDoubleOrNull()
                if (name.isNotBlank() && target != null && target > 0) onConfirm(name.trim(), target)
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddSavingsDialog(goal: SavingsGoal, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var amountText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to \"${goal.name}\"") },
        text = {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount saved (₹)") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = amountText.toDoubleOrNull()
                if (amount != null && amount > 0) onConfirm(amount)
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
