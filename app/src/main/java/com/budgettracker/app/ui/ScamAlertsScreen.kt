package com.budgettracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budgettracker.app.data.Repository
import com.budgettracker.app.data.ScamAlert
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScamAlertsScreen(repo: Repository) {
    val alerts by remember { repo.allScamAlerts() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val snackbarHostState = LocalSnackbarHostState.current

    if (alerts.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                "No scam alerts",
                "Messages that look like OTP/KYC phishing, fake refunds, lottery scams, or similar will show up here -- in any language, even if obfuscated."
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "These are flagged automatically -- always use your own judgment before acting.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(alerts, key = { it.id }) { alert ->
            ScamAlertCard(
                alert = alert,
                onMarkReviewed = { feedback ->
                    scope.launch {
                        repo.updateScamAlert(alert.copy(reviewed = true, userFeedback = feedback))
                        snackbarHostState.showSnackbar(
                            if (feedback == "confirmed_scam") "Marked as confirmed scam." else "Marked as not a scam."
                        )
                    }
                },
                onDelete = {
                    scope.launch {
                        repo.deleteScamAlert(alert.id)
                        snackbarHostState.showSnackbar("Alert removed.")
                    }
                }
            )
        }
    }
}

@Composable
private fun ScamAlertCard(alert: ScamAlert, onMarkReviewed: (String) -> Unit, onDelete: () -> Unit) {
    val isHigh = alert.riskLevel == "HIGH"
    val accent = if (isHigh) MaterialTheme.colorScheme.error else Color(0xFFE8A33D)
    val dateStr = remember(alert.timestamp) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(alert.timestamp))
    }
    val signals = remember(alert.matchedSignals) { alert.matchedSignals.split("|").filter { it.isNotBlank() } }

    Card(shape = MaterialTheme.shapes.medium, elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (isHigh) "High risk" else "Possible risk",
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.weight(1f))
                Text("$dateStr · ${alert.sourceApp}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete alert", modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)).padding(10.dp)
            ) {
                Text(alert.messageText, style = MaterialTheme.typography.bodyMedium)
            }

            if (signals.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Why this was flagged:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                signals.forEach { signal ->
                    Text("• $signal", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (alert.reviewed) {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (alert.userFeedback == "confirmed_scam") "You marked this as a confirmed scam." else "You marked this as not a scam.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Spacer(Modifier.height(10.dp))
                Row {
                    Button(onClick = { onMarkReviewed("confirmed_scam") }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                        Text("Yes, it's a scam")
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { onMarkReviewed("false_positive") }) {
                        Text("Not a scam")
                    }
                }
            }
        }
    }
}
