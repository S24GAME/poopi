package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ScreenUsageHelper
import com.example.ui.ModulesViewModel
import com.example.ui.components.AiFeedbackCard
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents
import kotlinx.coroutines.delay

@Composable
fun ScreenControlScreen(
    viewModel: ModulesViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val accents = LocalLifeOsAccents.current
    val settings by viewModel.settings.collectAsState()
    val focusSessions by viewModel.focusSessions.collectAsState()
    val appLimits by viewModel.appLimits.collectAsState()
    val distractionAiState by viewModel.distractionAiState.collectAsState()

    var hasUsageAccess by remember { mutableStateOf(ScreenUsageHelper.hasUsageStatsPermission(context)) }
    var hasDndAccess by remember { mutableStateOf(ScreenUsageHelper.hasDndAccess(context)) }
    var usageStats by remember { mutableStateOf(ScreenUsageHelper.queryTodayAppUsage(context)) }

    var focusRunning by remember { mutableStateOf(false) }
    var focusTotalMinutes by remember { mutableIntStateOf(25) }
    var remainingSeconds by remember { mutableIntStateOf(25 * 60) }
    var unlockCountdown by remember { mutableIntStateOf(-1) }
    var showAddLimitDialog by remember { mutableStateOf(false) }

    LaunchedEffect(focusRunning) {
        while (focusRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        if (focusRunning && remainingSeconds == 0) {
            focusRunning = false
            viewModel.logFocusSession(focusTotalMinutes, appLimits.count { it.blockedDuringFocus }, "Deep Focus")
        }
    }

    LaunchedEffect(unlockCountdown) {
        if (unlockCountdown > 0) {
            delay(1000L)
            unlockCountdown--
        } else if (unlockCountdown == 0) {
            focusRunning = false
            unlockCountdown = -1
        }
    }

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
                Text("Screen Control", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Privacy-Respecting Focus • Usage • Limits • Unlock Delay", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = {
                hasUsageAccess = ScreenUsageHelper.hasUsageStatsPermission(context)
                hasDndAccess = ScreenUsageHelper.hasDndAccess(context)
                usageStats = ScreenUsageHelper.queryTodayAppUsage(context)
            }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Usage")
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Focus Mode + Unlock Delay + Notification Control
            item {
                GlassBentoCard(accentColor = accents.indigo) {
                    Text("Focus Mode & Unlock Delay", style = MaterialTheme.typography.titleMedium, color = accents.indigo, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    val mins = remainingSeconds / 60
                    val secs = remainingSeconds % 60
                    Text(
                        text = String.format("%02d:%02d", mins, secs),
                        style = MaterialTheme.typography.displayLarge,
                        color = accents.cyan
                    )
                    Spacer(Modifier.height(8.dp))
                    if (!focusRunning) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 25, 45).forEach { m ->
                                FilterChip(
                                    selected = focusTotalMinutes == m,
                                    onClick = {
                                        focusTotalMinutes = m
                                        remainingSeconds = m * 60
                                    },
                                    label = { Text("${m}m") }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { focusRunning = true }) {
                            Text("Start Focus Shield")
                        }
                    } else {
                        Text(
                            text = if (unlockCountdown >= 0) {
                                "Mindful Unlock Delay: breathe for ${unlockCountdown}s before ending Focus..."
                            } else {
                                "Focus Shield active. Notifications paused & distractions logged."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                if (unlockCountdown < 0) unlockCountdown = settings.unlockDelaySeconds
                            }) {
                                Text("End Early (${settings.unlockDelaySeconds}s Delay)")
                            }
                            FilledTonalButton(onClick = {
                                focusRunning = false
                                unlockCountdown = -1
                                viewModel.logFocusSession((focusTotalMinutes * 60 - remainingSeconds) / 60 + 1, 1, "Focus Sprint")
                                remainingSeconds = focusTotalMinutes * 60
                            }) {
                                Text("Complete")
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Notification Control (DND Access)", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { ScreenUsageHelper.openDndAccessSettings(context) }) {
                            Text(if (hasDndAccess) "Granted ✓" else "Configure")
                        }
                    }
                }
            }

            // App Usage Stats
            item {
                GlassBentoCard(accentColor = accents.cyan) {
                    Text("Real App Usage & Screen Time", style = MaterialTheme.typography.titleSmall, color = accents.cyan)
                    Spacer(Modifier.height(6.dp))
                    if (!hasUsageAccess) {
                        Text(
                            "Grant Android Usage Access so Upgrading Self can inspect your real screen time privately on-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { ScreenUsageHelper.openUsageAccessSettings(context) }) {
                            Text("Grant Usage Access")
                        }
                    } else if (usageStats.isEmpty()) {
                        Text("No foreground app usage recorded yet today.")
                    } else {
                        val totalToday = usageStats.sumOf { it.minutesUsedToday }
                        Text("Tracked Today: ${totalToday}m", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        usageStats.take(6).forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(entry.appLabel, style = MaterialTheme.typography.bodySmall)
                                Text("${entry.minutesUsedToday}m", style = MaterialTheme.typography.labelMedium, color = accents.cyan)
                            }
                        }
                    }
                }
            }

            // App Limits & Focus Blocklist
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("App / Website Limits & Shield (${appLimits.size})", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { showAddLimitDialog = true }) {
                        Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Add Limit")
                    }
                }
            }

            items(appLimits, key = { it.id }) { limit ->
                GlassBentoCard(accentColor = accents.amber) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(limit.appLabel, style = MaterialTheme.typography.titleSmall)
                            Text("Daily limit: ${limit.dailyLimitMinutes}m • Focus block: ${limit.blockedDuringFocus}", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { viewModel.deleteAppLimit(limit.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove Limit")
                        }
                    }
                }
            }

            // AI Distraction Detection & Focus Reports
            item {
                val focusTotal = focusSessions.sumOf { it.durationMinutes }
                val usageText = "FocusMinutes=$focusTotal, Sessions=${focusSessions.size}, AppLimits=${appLimits.size}, TopApps=${usageStats.take(3).joinToString { "${it.appLabel}:${it.minutesUsedToday}m" }}"
                AiFeedbackCard(
                    title = "AI Distraction Detection & Focus Report (${focusTotal}m focused)",
                    state = distractionAiState,
                    onAction = { viewModel.analyzeDistractions(usageText) },
                    actionLabel = "Detect Distractions"
                )
            }
        }
    }

    if (showAddLimitDialog) {
        var label by remember { mutableStateOf("") }
        var mins by remember { mutableStateOf("30") }
        AlertDialog(
            onDismissRequest = { showAddLimitDialog = false },
            title = { Text("Add App / Website Focus Limit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("App or Website (e.g. YouTube, Instagram)") })
                    OutlinedTextField(value = mins, onValueChange = { mins = it }, label = { Text("Daily Limit (minutes)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveAppLimit("", label, mins.toIntOrNull() ?: 30, true)
                    showAddLimitDialog = false
                }) { Text("Save Limit") }
            },
            dismissButton = { TextButton(onClick = { showAddLimitDialog = false }) { Text("Cancel") } }
        )
    }
}
