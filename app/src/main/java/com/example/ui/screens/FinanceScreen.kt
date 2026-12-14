package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.ModulesViewModel
import com.example.ui.components.AiFeedbackCard
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents
import java.util.Locale

@Composable
fun FinanceScreen(
    viewModel: ModulesViewModel,
    onBack: () -> Unit
) {
    val accents = LocalLifeOsAccents.current
    val entries by viewModel.financeEntries.collectAsState()
    val aiState by viewModel.financeAiState.collectAsState()

    val types = listOf("INCOME", "EXPENSE", "BUDGET", "SAVINGS_GOAL", "EMERGENCY_FUND", "ASSET", "LIABILITY")
    var selectedType by remember { mutableStateOf("EXPENSE") }
    var showAddDialog by remember { mutableStateOf(false) }

    val income = entries.filter { it.entryType == "INCOME" }.sumOf { it.amount }
    val expense = entries.filter { it.entryType == "EXPENSE" }.sumOf { it.amount }
    val savings = entries.filter { it.entryType == "SAVINGS_GOAL" }.sumOf { it.amount }
    val emergency = entries.filter { it.entryType == "EMERGENCY_FUND" }.sumOf { it.amount }
    val assets = entries.filter { it.entryType == "ASSET" }.sumOf { it.amount } + savings + emergency
    val liabilities = entries.filter { it.entryType == "LIABILITY" }.sumOf { it.amount }
    val netWorth = assets - liabilities
    val freedomTarget = (expense.coerceAtLeast(1000.0) * 12.0)
    val freedomPct = ((assets / freedomTarget).toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Finance Vault", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Cashflow • Emergency Fund • Net Worth • Freedom", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Add Financial Entry")
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                GlassBentoCard(accentColor = accents.emerald) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Net Worth", style = MaterialTheme.typography.labelLarge, color = accents.emerald)
                            Text(
                                text = String.format(Locale.US, "$%,.2f", netWorth),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = String.format(Locale.US, "Income: $%,.0f  •  Expense: $%,.0f", income, expense),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = String.format(Locale.US, "Emergency Fund: $%,.0f  •  Savings: $%,.0f", emergency, savings),
                                style = MaterialTheme.typography.bodySmall,
                                color = accents.cyan
                            )
                        }
                        AnimatedProgressRing(
                            progress = freedomPct,
                            color = accents.emerald,
                            size = 86.dp
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${(freedomPct * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = accents.emerald)
                                Text("Freedom", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            item {
                AiFeedbackCard(
                    title = "AI Finance Coach",
                    state = aiState,
                    onAction = { viewModel.askAiFinanceCoach() },
                    actionLabel = "Audit Finances"
                )
            }

            // Finance Report Bars
            item {
                GlassBentoCard(accentColor = accents.amber) {
                    Text("Finance Report Summary", style = MaterialTheme.typography.titleSmall, color = accents.amber)
                    Spacer(Modifier.height(8.dp))
                    val ratio = if (income > 0) (expense / income).toFloat().coerceIn(0f, 1f) else 0f
                    Text("Expense-to-Income Ratio: ${(ratio * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (ratio > 0.8f) accents.coral else accents.emerald
                    )
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(types) { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.replace('_', ' ')) }
                        )
                    }
                }
            }

            val filtered = entries.filter { it.entryType == selectedType }
            if (filtered.isEmpty()) {
                item {
                    GlassBentoCard(accentColor = accents.emerald) {
                        Text("No $selectedType records yet. Tap + above to log income, expenses, budgets, savings goals, emergency funds, assets, or liabilities.")
                    }
                }
            } else {
                items(filtered, key = { it.id }) { e ->
                    GlassBentoCard(accentColor = if (e.entryType in listOf("EXPENSE", "LIABILITY")) accents.coral else accents.emerald) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(e.title, style = MaterialTheme.typography.titleMedium)
                                Text("${e.category} • ${e.entryType.replace('_', ' ')}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = String.format(Locale.US, "$%,.2f", e.amount),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (e.entryType in listOf("EXPENSE", "LIABILITY")) accents.coral else accents.emerald
                                )
                                IconButton(onClick = { viewModel.deleteFinance(e.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("General") }
        var amountStr by remember { mutableStateOf("") }
        var targetStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add ${selectedType.replace('_', ' ')}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") })
                    OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Amount ($)") })
                    if (selectedType in listOf("SAVINGS_GOAL", "EMERGENCY_FUND", "BUDGET")) {
                        OutlinedTextField(value = targetStr, onValueChange = { targetStr = it }, label = { Text("Target ($)") })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    val tgt = targetStr.toDoubleOrNull() ?: 0.0
                    viewModel.addFinanceEntry(selectedType, category, title, amt, tgt)
                    showAddDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
