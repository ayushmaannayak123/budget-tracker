package com.budgettracker.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budgettracker.app.data.VendorAliases
import kotlinx.coroutines.launch

@Composable
fun VendorAliasesScreen() {
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()

    if (VendorAliases.aliases.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                "No renamed vendors yet",
                "Edit any transaction from the Transactions tab and change its name -- it'll show up here, and the new name will apply to every past and future transaction from that same sender."
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "Renamed vendors apply automatically to every transaction detected from the same sender, past and future.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(VendorAliases.aliases.entries.toList(), key = { it.key }) { (identifier, name) ->
            Card(shape = MaterialTheme.shapes.medium) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(name, fontWeight = FontWeight.SemiBold)
                        Text("originally detected as \"$identifier\"", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        VendorAliases.removeAlias(identifier)
                        scope.launch { snackbarHostState.showSnackbar("Reverted to original detected name.") }
                    }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove rename")
                    }
                }
            }
        }
    }
}
