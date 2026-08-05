package com.budgettracker.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budgettracker.app.data.Repository
import com.budgettracker.app.data.Transaction
import com.budgettracker.app.data.TxnType
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * Deleted transactions land here instead of being erased outright (see
 * TransactionsScreen's delete confirmation, and Transaction.deletedAt / TransactionDao). From
 * here they can be restored to normal, or erased for good -- one at a time, or all together.
 */
@Composable
fun BinScreen(repo: Repository) {
    val deleted by remember { repo.deletedTransactions() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val snackbarHostState = LocalSnackbarHostState.current
    var confirmEmptyBin by remember { mutableStateOf(false) }
    var confirmForever by remember { mutableStateOf<Transaction?>(null) }

    Column(Modifier.fillMaxSize()) {
        if (deleted.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    "Bin is empty",
                    "Transactions you delete from the Transactions tab show up here first, so you can restore them by mistake-proof choice instead of losing them for good."
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${deleted.size} deleted transaction${if (deleted.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium
                )
                TextButton(onClick = { confirmEmptyBin = true }) {
                    Text("Empty Bin", color = MaterialTheme.colorScheme.error)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(deleted, key = { it.id }) { txn ->
                    BinRow(
                        txn,
                        onRestore = {
                            scope.launch {
                                repo.restoreTransaction(txn.id)
                                snackbarHostState.showSnackbar("Restored \"${txn.merchant}\"")
                            }
                        },
                        onDeleteForever = { confirmForever = txn }
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    confirmForever?.let { txn ->
        AlertDialog(
            onDismissRequest = { confirmForever = null },
            title = { Text("Delete forever?") },
            text = { Text("\"${txn.merchant}\" (₹%.2f) will be permanently erased. This can't be undone.".format(txn.amount)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmForever = null
                    scope.launch { repo.permanentlyDeleteTransaction(txn.id) }
                }) { Text("Delete Forever", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmForever = null }) { Text("Cancel") }
            }
        )
    }

    if (confirmEmptyBin) {
        AlertDialog(
            onDismissRequest = { confirmEmptyBin = false },
            title = { Text("Empty the Bin?") },
            text = { Text("All ${deleted.size} deleted transaction${if (deleted.size == 1) "" else "s"} will be permanently erased. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEmptyBin = false
                    scope.launch { repo.emptyBin() }
                }) { Text("Empty Bin", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmptyBin = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun BinRow(txn: Transaction, onRestore: () -> Unit, onDeleteForever: () -> Unit) {
    val dateStr = remember(txn.timestamp) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(txn.timestamp))
    }
    val displayName = com.budgettracker.app.data.VendorAliases.resolve(txn.merchant)

    Card(shape = MaterialTheme.shapes.medium) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(displayName, fontWeight = FontWeight.SemiBold)
                Text(
                    "$dateStr · ${txn.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    (if (txn.type == TxnType.DEBIT) "-₹%.2f" else "+₹%.2f").format(txn.amount),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (txn.type == TxnType.DEBIT) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onRestore) {
                Icon(Icons.Filled.RestoreFromTrash, contentDescription = "Restore \"$displayName\"")
            }
            IconButton(onClick = onDeleteForever) {
                Icon(Icons.Filled.DeleteForever, contentDescription = "Delete \"$displayName\" forever", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
