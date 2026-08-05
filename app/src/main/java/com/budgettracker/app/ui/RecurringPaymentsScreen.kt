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
import com.budgettracker.app.data.RecurringPayment
import com.budgettracker.app.data.Repository
import com.budgettracker.app.util.MerchantCategorizer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringPaymentsScreen(repo: Repository) {
    val payments by remember { repo.allRecurringPayments() }.collectAsState(initial = emptyList())
    var showAddDialog by remember { mutableStateOf(false) }
    var editingPayment by remember { mutableStateOf<RecurringPayment?>(null) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = LocalSnackbarHostState.current

    Box(Modifier.fillMaxSize()) {
        if (payments.isEmpty()) {
            EmptyState(
                "No recurring payments yet",
                "Set up a fixed monthly payment you make in cash (rent, milkman, driver salary...) and it'll log itself automatically on the day you choose each month."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        "Checked periodically in the background, so a payment still logs even if you don't open the app that day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(payments, key = { it.id }) { payment ->
                    RecurringPaymentRow(
                        payment = payment,
                        onEdit = { editingPayment = payment },
                        onToggleActive = {
                            scope.launch { repo.updateRecurringPayment(payment.copy(active = !payment.active)) }
                        },
                        onLogNow = {
                            scope.launch {
                                repo.logRecurringPaymentNow(payment)
                                snackbarHostState.showSnackbar("Logged ₹%.2f for \"${payment.name}\".".format(payment.amount))
                            }
                        },
                        onDelete = {
                            scope.launch {
                                repo.deleteRecurringPayment(payment.id)
                                snackbarHostState.showSnackbar("Recurring payment removed.")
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
            Icon(Icons.Filled.Add, contentDescription = "Add recurring payment")
        }
    }

    if (showAddDialog) {
        RecurringPaymentDialog(
            existing = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { payment ->
                scope.launch {
                    repo.saveRecurringPayment(payment)
                    snackbarHostState.showSnackbar("Recurring payment saved.")
                }
                showAddDialog = false
            }
        )
    }

    editingPayment?.let { original ->
        RecurringPaymentDialog(
            existing = original,
            onDismiss = { editingPayment = null },
            onConfirm = { updated ->
                scope.launch {
                    repo.updateRecurringPayment(updated.copy(id = original.id, lastLoggedYearMonth = original.lastLoggedYearMonth))
                    snackbarHostState.showSnackbar("Recurring payment updated.")
                }
                editingPayment = null
            }
        )
    }
}

@Composable
private fun RecurringPaymentRow(
    payment: RecurringPayment,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onLogNow: () -> Unit,
    onDelete: () -> Unit
) {
    Card(shape = MaterialTheme.shapes.medium, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(payment.name, fontWeight = FontWeight.SemiBold)
                    Text(
                        "₹%.2f · day %d of each month · %s".format(payment.amount, payment.dayOfMonth, payment.category),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        if (payment.lastLoggedYearMonth != null) "Last logged: ${payment.lastLoggedYearMonth}" else "Not logged yet",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = payment.active, onCheckedChange = { onToggleActive() })
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row {
                TextButton(onClick = onEdit) { Text("Edit") }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onLogNow) { Text("Log now") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecurringPaymentDialog(
    existing: RecurringPayment?,
    onDismiss: () -> Unit,
    onConfirm: (RecurringPayment) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var amountText by remember { mutableStateOf(existing?.amount?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var dayText by remember { mutableStateOf(existing?.dayOfMonth?.toString() ?: "1") }
    var category by remember { mutableStateOf(existing?.category ?: MerchantCategorizer.allCategories.last()) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing != null) "Edit Recurring Payment" else "New Recurring Payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name (e.g. Rent, Milkman)") }, singleLine = true)
                OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Amount (₹)") }, singleLine = true)
                OutlinedTextField(
                    value = dayText,
                    onValueChange = { dayText = it },
                    label = { Text("Day of month (1-28)") },
                    singleLine = true
                )
                ExposedDropdownMenuBox(expanded = categoryMenuExpanded, onExpandedChange = { categoryMenuExpanded = it }) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        modifier = Modifier.menuAnchor(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuExpanded) }
                    )
                    ExposedDropdownMenu(expanded = categoryMenuExpanded, onDismissRequest = { categoryMenuExpanded = false }) {
                        MerchantCategorizer.allCategories.forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = { category = option; categoryMenuExpanded = false })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = amountText.toDoubleOrNull()
                val day = dayText.toIntOrNull()?.coerceIn(1, 28)
                if (name.isNotBlank() && amount != null && amount > 0 && day != null) {
                    onConfirm(RecurringPayment(name = name.trim(), amount = amount, category = category, dayOfMonth = day))
                }
            }) { Text(if (existing != null) "Save" else "Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
