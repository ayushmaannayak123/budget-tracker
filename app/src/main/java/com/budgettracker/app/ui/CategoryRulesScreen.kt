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
import com.budgettracker.app.data.CategoryRules
import com.budgettracker.app.util.MerchantCategorizer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryRulesScreen() {
    var keyword by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MerchantCategorizer.allCategories.first()) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Teach the app a merchant name it doesn't recognize (or fix a wrong guess). " +
                    "These rules apply immediately to future transactions and are checked before the built-in categories.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        label = { Text("Merchant contains (e.g. 'starbucks')") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    ExposedDropdownMenuBox(
                        expanded = categoryMenuExpanded,
                        onExpandedChange = { categoryMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            modifier = Modifier.fillMaxWidth().menuAnchor(),
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuExpanded) }
                        )
                        ExposedDropdownMenu(
                            expanded = categoryMenuExpanded,
                            onDismissRequest = { categoryMenuExpanded = false }
                        ) {
                            MerchantCategorizer.allCategories.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = { category = option; categoryMenuExpanded = false }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (keyword.isNotBlank()) {
                                CategoryRules.addRule(keyword.trim(), category)
                                keyword = ""
                                scope.launch { snackbarHostState.showSnackbar("Rule saved.") }
                            }
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text("Add Rule") }
                }
            }
        }

        item {
            Text("Your rules", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }

        if (CategoryRules.rules.isEmpty()) {
            item {
                Text(
                    "No custom rules yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(CategoryRules.rules, key = { it.keyword }) { rule ->
            Card(shape = MaterialTheme.shapes.medium) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("\"${rule.keyword}\"", fontWeight = FontWeight.SemiBold)
                        Text("→ ${rule.category}", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = {
                        CategoryRules.removeRule(rule.keyword)
                        scope.launch { snackbarHostState.showSnackbar("Rule removed.") }
                    }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete rule")
                    }
                }
            }
        }
    }
}
