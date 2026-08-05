package com.budgettracker.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budgettracker.app.data.FeatureFlags
import com.budgettracker.app.data.Repository
import com.budgettracker.app.data.Transaction
import com.budgettracker.app.data.TxnType
import com.budgettracker.app.util.MerchantCategorizer
import com.budgettracker.app.util.NotificationHelper
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private val paymentMethods = listOf("UPI", "Cash", "Card")

private data class TxnFormResult(
    val amount: Double,
    val merchant: String,
    val type: TxnType,
    val category: String,
    val paymentMethod: String,
    val note: String?,
    val isShared: Boolean,
    val sharedWith: String?,
    val owedAmount: Double?
)

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun TransactionsScreen(repo: Repository, initialCategoryFilter: String? = null, onOpenBin: () -> Unit = {}) {
    val allTransactions by remember { repo.allTransactions() }.collectAsState(initial = emptyList())
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    // Deleting is a two-step, explicit action now (never an instant side-effect of a long
    // press): both long-pressing a row and the "Delete" button inside the edit dialog just
    // set this, and a single confirmation dialog further down does the actual soft-delete.
    var pendingDelete by remember { mutableStateOf<Transaction?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbarHostState = LocalSnackbarHostState.current

    // Category filter can arrive from Dashboard (tapping a category) and can be cleared here
    // independently of the optional search feature -- this works regardless of whether search
    // is enabled in Settings, since it's a direct deep-link, not a manual search.
    var categoryFilter by remember(initialCategoryFilter) { mutableStateOf(initialCategoryFilter) }

    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val transactions = remember(allTransactions, searchQuery, searchActive, categoryFilter) {
        var list = allTransactions
        categoryFilter?.let { cat -> list = list.filter { it.category == cat } }
        if (FeatureFlags.searchFilter.value && searchActive && searchQuery.isNotBlank()) {
            list = list.filter {
                it.merchant.contains(searchQuery, ignoreCase = true) ||
                    it.category.contains(searchQuery, ignoreCase = true)
            }
        }
        list
    }

    Column(Modifier.fillMaxSize()) {
        categoryFilter?.let { cat ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = { categoryFilter = null },
                    label = { Text("Category: $cat") },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Clear filter", modifier = Modifier.size(16.dp)) }
                )
            }
        }

        if (FeatureFlags.searchFilter.value) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (searchActive) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search merchant or category") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { searchActive = false; searchQuery = "" }) { Text("Cancel") }
                } else {
                    IconButton(onClick = { searchActive = true }) {
                        Icon(Icons.Filled.Search, contentDescription = "Search transactions")
                    }
                    Text("Search transactions", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (allTransactions.isNotEmpty()) {
                Text(
                    "Tap a transaction to edit it, long-press to delete.",
                    style = MaterialTheme.typography.labelSmall
                )
            } else {
                Spacer(Modifier.width(1.dp))
            }
            TextButton(onClick = onOpenBin) {
                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Bin")
            }
        }

        Box(Modifier.fillMaxSize()) {
            if (transactions.isEmpty()) {
                Text(
                    if (allTransactions.isEmpty())
                        "No transactions yet. Tap + to add one manually (e.g. a cash expense), or wait for one to be auto-detected."
                    else if (categoryFilter != null)
                        "No transactions in this category yet."
                    else
                        "No transactions match your search.",
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(transactions, key = { it.id }) { txn ->
                        TransactionRow(
                            txn,
                            onClick = { editingTransaction = txn },
                            // Long-press no longer deletes by itself -- it just asks. This is
                            // what used to feel like "holding it too long deletes the
                            // transaction": there was no confirmation step at all before.
                            onLongPress = { pendingDelete = txn }
                        )
                    }
                }
            }

            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add transaction")
            }
        }
    }

    if (showAddDialog) {
        TransactionFormDialog(
            existing = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { result ->
                scope.launch {
                    repo.addTransaction(
                        Transaction(
                            amount = result.amount,
                            type = result.type,
                            merchant = result.merchant,
                            category = result.category,
                            sourceApp = result.paymentMethod,
                            rawText = "Manually added (${result.paymentMethod})",
                            timestamp = System.currentTimeMillis(),
                            origin = "MANUAL",
                            note = result.note?.takeIf { it.isNotBlank() },
                            isShared = result.isShared,
                            sharedWith = result.sharedWith?.takeIf { it.isNotBlank() },
                            splitAmountOwedToMe = result.owedAmount
                        )
                    )
                    if (result.type == TxnType.DEBIT) {
                        val alerts = repo.checkBudgetAlerts()
                        alerts.forEach { NotificationHelper.showBudgetAlert(context, it) }
                    }
                }
                showAddDialog = false
            }
        )
    }

    // Shared confirmation for BOTH entry points: long-pressing a row, and the "Delete" button
    // inside the edit dialog. Nothing is actually removed until the person taps "Delete" here.
    pendingDelete?.let { txn ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete transaction?") },
            text = {
                Text(
                    "\"${txn.merchant}\" (₹%.2f) will move to the Bin, where you can restore it or erase it for good.".format(txn.amount)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    scope.launch {
                        repo.deleteTransaction(txn.id)
                        val result = snackbarHostState.showSnackbar(
                            message = "Moved \"${txn.merchant}\" to Bin",
                            actionLabel = "Undo",
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            repo.restoreTransaction(txn.id)
                        }
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    editingTransaction?.let { original ->
        TransactionFormDialog(
            existing = original,
            onDismiss = { editingTransaction = null },
            onDelete = {
                editingTransaction = null
                pendingDelete = original
            },
            onConfirm = { result ->
                scope.launch {
                    val isAutoCaptured = original.origin == "SMS" || original.origin == "NOTIFICATION"
                    // "Unknown" is the generic fallback used whenever no real identifier
                    // (VPA/phone/merchant name) could be found -- it's shared across
                    // potentially many unrelated senders, so it's never safe to alias.
                    val isGenericUnknown = original.merchant.equals("Unknown", ignoreCase = true)
                    val isRename = isAutoCaptured && result.merchant != original.merchant

                    if (isRename && !isGenericUnknown) {
                        // Rename via alias: the raw identifier (original.merchant) is never
                        // overwritten, so this applies to every past/future transaction from
                        // the same sender while preserving the original detected name.
                        com.budgettracker.app.data.VendorAliases.setAlias(original.merchant, result.merchant)
                    }
                    repo.updateTransaction(
                        original.copy(
                            amount = result.amount,
                            type = result.type,
                            merchant = when {
                                !isAutoCaptured -> result.merchant  // manual entries: edit directly
                                isGenericUnknown -> result.merchant // "Unknown": rename just this one row
                                else -> original.merchant           // real identifier: alias handles display
                            },
                            category = result.category,
                            sourceApp = result.paymentMethod,
                            note = result.note?.takeIf { it.isNotBlank() },
                            isShared = result.isShared,
                            sharedWith = result.sharedWith?.takeIf { it.isNotBlank() },
                            splitAmountOwedToMe = result.owedAmount
                        )
                    )
                    if (result.type == TxnType.DEBIT) {
                        val alerts = repo.checkBudgetAlerts()
                        alerts.forEach { NotificationHelper.showBudgetAlert(context, it) }
                    }
                }
                editingTransaction = null
            }
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun TransactionRow(txn: Transaction, onClick: () -> Unit, onLongPress: () -> Unit) {
    val dateStr = remember(txn.timestamp) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(txn.timestamp))
    }
    val accent = CategoryStyle.colorFor(txn.category)
    val displayName = com.budgettracker.app.data.VendorAliases.resolve(txn.merchant)
    val isRenamed = displayName != txn.merchant
    Card(
        modifier = Modifier.fillMaxWidth().combinedClickable(
            onClick = onClick,
            onLongClick = onLongPress
        )
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(CategoryStyle.iconFor(txn.category), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(displayName, fontWeight = FontWeight.SemiBold)
                        if (isRenamed) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Renamed",
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (isRenamed) {
                        Text("originally \"${txn.merchant}\"", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(txn.category, style = MaterialTheme.typography.bodySmall)
                    Text("$dateStr · ${txn.sourceApp}", style = MaterialTheme.typography.labelSmall)
                    if (FeatureFlags.transactionNotes.value && !txn.note.isNullOrBlank()) {
                        Text("\u201c${txn.note}\u201d", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Light)
                    }
                    if (FeatureFlags.splitExpense.value && txn.isShared) {
                        Text(
                            "Split with ${txn.sharedWith ?: "someone"} · ₹%.2f owed to you".format(txn.splitAmountOwedToMe ?: 0.0),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
            Text(
                (if (txn.type == TxnType.DEBIT) "-₹%.2f" else "+₹%.2f").format(txn.amount),
                fontWeight = FontWeight.Bold,
                color = if (txn.type == TxnType.DEBIT) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionFormDialog(
    existing: Transaction?,
    onDismiss: () -> Unit,
    onConfirm: (TxnFormResult) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val isEditing = existing != null

    var amountText by remember { mutableStateOf(existing?.amount?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    var merchant by remember {
        mutableStateOf(
            existing?.let { com.budgettracker.app.data.VendorAliases.resolve(it.merchant) } ?: ""
        )
    }
    val isAutoCaptured = existing?.origin == "SMS" || existing?.origin == "NOTIFICATION"
    val isGenericUnknown = existing?.merchant?.equals("Unknown", ignoreCase = true) == true
    var type by remember { mutableStateOf(existing?.type ?: TxnType.DEBIT) }
    var paymentMethod by remember {
        mutableStateOf(
            when {
                existing == null -> "Cash" // new manual entries default to Cash
                existing.sourceApp in paymentMethods -> existing.sourceApp
                else -> "UPI" // auto-captured via a bank/UPI app (e.g. "Google Pay", "HDFC Bank")
            }
        )
    }
    var category by remember { mutableStateOf(existing?.category ?: MerchantCategorizer.allCategories.last()) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var categoryManuallyChanged by remember { mutableStateOf(isEditing) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var isShared by remember { mutableStateOf(existing?.isShared ?: false) }
    var sharedWith by remember { mutableStateOf(existing?.sharedWith ?: "") }
    var owedAmountText by remember { mutableStateOf(existing?.splitAmountOwedToMe?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }

    LaunchedEffect(merchant) {
        if (!categoryManuallyChanged && merchant.isNotBlank()) {
            category = MerchantCategorizer.categorize(merchant)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Edit Transaction" else "Add Transaction") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 480.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it },
                    label = {
                        Text(
                            if (isGenericUnknown) "Name (this transaction only -- see note below)"
                            else if (isAutoCaptured) "Name (renaming applies to this sender everywhere)"
                            else "Merchant / payee (e.g. 'street vendor', 'auto fare')"
                        )
                    },
                    singleLine = true
                )

                Text("Type", style = MaterialTheme.typography.labelMedium)
                Row {
                    FilterChip(selected = type == TxnType.DEBIT, onClick = { type = TxnType.DEBIT }, label = { Text("Spent") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = type == TxnType.CREDIT, onClick = { type = TxnType.CREDIT }, label = { Text("Received") })
                }

                Text("Paid via", style = MaterialTheme.typography.labelMedium)
                Row {
                    paymentMethods.forEachIndexed { i, method ->
                        FilterChip(selected = paymentMethod == method, onClick = { paymentMethod = method }, label = { Text(method) })
                        if (i != paymentMethods.lastIndex) Spacer(Modifier.width(8.dp))
                    }
                }

                Text("Category", style = MaterialTheme.typography.labelMedium)
                ExposedDropdownMenuBox(
                    expanded = categoryMenuExpanded,
                    onExpandedChange = { categoryMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.menuAnchor(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuExpanded) }
                    )
                    ExposedDropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false }
                    ) {
                        MerchantCategorizer.allCategories.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = { category = option; categoryManuallyChanged = true; categoryMenuExpanded = false }
                            )
                        }
                    }
                }

                if (FeatureFlags.transactionNotes.value) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        singleLine = true
                    )
                }

                if (FeatureFlags.splitExpense.value) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isShared, onCheckedChange = { isShared = it })
                        Text("Shared expense")
                    }
                    if (isShared) {
                        OutlinedTextField(
                            value = sharedWith,
                            onValueChange = { sharedWith = it },
                            label = { Text("Shared with (name)") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = owedAmountText,
                            onValueChange = { owedAmountText = it },
                            label = { Text("Amount owed to you (₹)") },
                            singleLine = true
                        )
                    }
                }

                if (isEditing && existing != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when {
                            isGenericUnknown ->
                                "This message didn't have a detectable sender identifier (no VPA or phone number found), so \"Unknown\" is shared by multiple senders — renaming here only changes this one transaction. If real messages from this person keep showing as Unknown, try Settings → \"Re-scan Unknown\" after an app update, which may extract a proper identifier."
                            isAutoCaptured ->
                                "Originally captured via ${existing.origin.lowercase()} from ${existing.sourceApp}. Renaming applies to every past and future transaction from this same sender -- the original detected identifier is kept, never lost."
                            else ->
                                "Originally captured via ${existing.origin.lowercase()} from ${existing.sourceApp}. Editing only changes what's shown here."
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = amountText.toDoubleOrNull()
                if (amount != null && merchant.isNotBlank()) {
                    onConfirm(
                        TxnFormResult(
                            amount = amount,
                            merchant = merchant,
                            type = type,
                            category = category,
                            paymentMethod = paymentMethod,
                            note = note.takeIf { FeatureFlags.transactionNotes.value },
                            isShared = FeatureFlags.splitExpense.value && isShared,
                            sharedWith = sharedWith.takeIf { FeatureFlags.splitExpense.value && isShared },
                            owedAmount = owedAmountText.toDoubleOrNull().takeIf { FeatureFlags.splitExpense.value && isShared }
                        )
                    )
                }
            }) { Text(if (isEditing) "Save" else "Add") }
        },
        dismissButton = {
            Row {
                // Separate, explicit delete option -- distinct from Cancel and from the
                // long-press-on-a-row gesture on the list screen. Both paths funnel into the
                // same confirmation dialog before anything is actually moved to the Bin.
                if (isEditing && onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    Spacer(Modifier.width(4.dp))
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
