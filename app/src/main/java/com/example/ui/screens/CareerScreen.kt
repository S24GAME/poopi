package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.ModulesViewModel
import com.example.ui.components.AiFeedbackCard
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents

@Composable
fun CareerScreen(
    viewModel: ModulesViewModel,
    onBack: () -> Unit
) {
    val accents = LocalLifeOsAccents.current
    val careerItems by viewModel.careerItems.collectAsState()
    val aiState by viewModel.careerAiState.collectAsState()

    val modes = listOf("JOB", "INTERNSHIP", "SCHOLARSHIP", "RESUME", "PORTFOLIO", "FREELANCE", "SIDE_HUSTLE", "BUSINESS_PLAN")
    var activeType by remember { mutableStateOf("JOB") }
    var targetRole by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(careerItems, activeType) {
        careerItems.filter { it.entryType == activeType }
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
                Text("Career & Earn", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Legitimate skill paths • No income guarantees", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Add Career Item")
            }
        }

        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(modes) { type ->
                FilterChip(
                    selected = activeType == type,
                    onClick = { activeType = type },
                    label = { Text(type.replace('_', ' ')) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                GlassBentoCard(accentColor = accents.sky) {
                    Text("AI Career Tools & Interview Practice", style = MaterialTheme.typography.titleSmall, color = accents.sky)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = targetRole,
                        onValueChange = { targetRole = it },
                        label = { Text("Role, skill, or business idea") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilledTonalButton(onClick = {
                                val r = targetRole.ifBlank { "Junior Android Developer" }
                                viewModel.runCareerAiTool("Run a realistic mock interview (3 tough questions + sample strong answers) for: $r")
                            }) { Text("Interview Practice") }
                        }
                        item {
                            FilledTonalButton(onClick = {
                                val r = targetRole.ifBlank { "Software / Digital Freelancer" }
                                viewModel.runCareerAiTool("Create a step-by-step free Career & Freelancing Roadmap + legitimate portfolio projects for: $r")
                            }) { Text("Freelance / Roadmap") }
                        }
                        item {
                            FilledTonalButton(onClick = {
                                val r = targetRole.ifBlank { "Software Engineer" }
                                viewModel.runCareerAiTool("Draft high-impact Resume bullets & Business/Side-Hustle execution checklist for: $r")
                            }) { Text("Resume / Side Hustle") }
                        }
                        item {
                            FilledTonalButton(onClick = {
                                val r = targetRole.ifBlank { "STEM Undergraduate / Graduate" }
                                viewModel.runCareerAiTool("List legitimate free international scholarship portals and application prep steps for: $r")
                            }) { Text("Scholarships") }
                        }
                    }
                }
            }

            item {
                AiFeedbackCard(
                    title = "AI Career Mentor Output",
                    state = aiState
                )
            }

            item {
                Text(
                    text = "${activeType.replace('_', ' ')} Tracker (${filtered.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (filtered.isEmpty()) {
                item {
                    GlassBentoCard(accentColor = accents.sky) {
                        Text("No entries in $activeType yet. Tap + above to save a resume draft, portfolio project, job, internship, scholarship, or business plan.")
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    GlassBentoCard(accentColor = accents.sky) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                if (item.organization.isNotBlank()) {
                                    Text(item.organization, style = MaterialTheme.typography.bodySmall, color = accents.sky)
                                }
                                Text("Status: ${item.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (item.notes.isNotBlank()) {
                                    Text(item.notes, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                            IconButton(onClick = { viewModel.deleteCareer(item.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var org by remember { mutableStateOf("") }
        var status by remember { mutableStateOf("ACTIVE") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add ${activeType.replace('_', ' ')}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                    OutlinedTextField(value = org, onValueChange = { org = it }, label = { Text("Company / Source / Stack") })
                    OutlinedTextField(value = status, onValueChange = { status = it }, label = { Text("Status (Applied, Draft, Active)") })
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Details / Resume bullets / Plan") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addCareerItem(activeType, title, org, status, notes)
                    showAddDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
