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
import com.example.ui.AiResponseState
import com.example.ui.ModulesViewModel
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents

@Composable
fun LearningScreen(
    viewModel: ModulesViewModel,
    onBack: () -> Unit
) {
    val accents = LocalLifeOsAccents.current
    val items by viewModel.learningItems.collectAsState()
    val flashcards by viewModel.flashcards.collectAsState()
    val packState by viewModel.learningPackState.collectAsState()

    val categories = listOf("Coding", "English", "Business", "AI Skills", "Marketing", "Reading", "Course")
    var selectedCategory by remember { mutableStateOf("Coding") }
    var tutorTopic by remember { mutableStateOf("") }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Tutor/Quiz, 1=Flashcards, 2=Trackers
    var showAddDialog by remember { mutableStateOf(false) }

    val avgProgress = if (items.isEmpty()) 0f else items.map { it.progressPct }.average().toFloat() / 100f

    val freeResourceCatalog = mapOf(
        "Coding" to listOf("freeCodeCamp.org", "CS50x (edX Audit)", "Android Developers Docs"),
        "English" to listOf("BBC Learning English", "British Council Free Lessons", "VOA Learning English"),
        "Business" to listOf("MIT OpenCourseWare Management", "SBA Learning Center", "Y Combinator Startup Library"),
        "AI Skills" to listOf("Google AI Essentials / Skills Boost", "Fast.ai Practical Deep Learning", "Hugging Face Courses"),
        "Marketing" to listOf("Google Digital Garage", "HubSpot Academy Free Certs", "Meta Blueprint Free"),
        "Reading" to listOf("Project Gutenberg", "Open Library", "arXiv.org Open Papers"),
        "Course" to listOf("Coursera (Free Audit)", "Khan Academy", "MIT OpenCourseWare")
    )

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
                Text("Learning Lab", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("AI Tutor • Flashcards • Quiz • Free Resources", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Add Course or Book")
            }
        }

        Spacer(Modifier.height(10.dp))
        GlassBentoCard(accentColor = accents.cyan) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Learning Progress", style = MaterialTheme.typography.titleSmall)
                Text("${(avgProgress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = accents.cyan)
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { avgProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = accents.cyan
            )
        }

        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        TabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("AI Tutor & Quiz") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Flashcards (${flashcards.size})") })
            Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Courses & Books") })
        }

        Spacer(Modifier.height(10.dp))

        when (activeTab) {
            0 -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        GlassBentoCard(accentColor = accents.indigo) {
                            Text("Free Recommended Resources ($selectedCategory)", style = MaterialTheme.typography.titleSmall, color = accents.indigo)
                            Spacer(Modifier.height(4.dp))
                            freeResourceCatalog[selectedCategory].orEmpty().forEach { res ->
                                Text("• $res", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = tutorTopic,
                                onValueChange = { tutorTopic = it },
                                label = { Text("Topic to learn (e.g. Kotlin Flows)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { viewModel.generateAiLearningPack(tutorTopic, selectedCategory) }
                            ) {
                                Text("Teach")
                            }
                        }
                    }

                    when (val state = packState) {
                        AiResponseState.Loading -> {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Generating AI lesson, flashcards & quiz...")
                                }
                            }
                        }
                        is AiResponseState.Error -> {
                            item { Text(state.message, color = MaterialTheme.colorScheme.error) }
                        }
                        is AiResponseState.Success -> {
                            val pack = state.data
                            item {
                                GlassBentoCard(accentColor = accents.cyan) {
                                    Text("AI Tutor Summary", style = MaterialTheme.typography.titleSmall, color = accents.cyan)
                                    Spacer(Modifier.height(4.dp))
                                    Text(pack.summary, style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(8.dp))
                                    Text("Free Resources:", style = MaterialTheme.typography.labelLarge)
                                    pack.freeResources.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                                }
                            }
                            items(pack.quiz) { q ->
                                var picked by remember(q.question) { mutableIntStateOf(-1) }
                                GlassBentoCard(accentColor = accents.amber) {
                                    Text("Quiz: ${q.question}", style = MaterialTheme.typography.titleSmall)
                                    Spacer(Modifier.height(6.dp))
                                    q.options.forEachIndexed { idx, opt ->
                                        val isPicked = picked == idx
                                        OutlinedButton(
                                            onClick = { picked = idx },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = when {
                                                    picked == -1 -> MaterialTheme.colorScheme.surface
                                                    idx == q.correctIndex -> accents.emerald.copy(alpha = 0.2f)
                                                    isPicked -> MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                                                    else -> MaterialTheme.colorScheme.surface
                                                }
                                            )
                                        ) {
                                            Text(opt, modifier = Modifier.fillMaxWidth())
                                        }
                                    }
                                    if (picked != -1) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = if (picked == q.correctIndex) "Correct! ${q.explanation}" else "Answer: ${q.options.getOrNull(q.correctIndex)}. ${q.explanation}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (picked == q.correctIndex) accents.emerald else accents.amber
                                        )
                                    }
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }
            1 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (flashcards.isEmpty()) {
                        item {
                            GlassBentoCard(accentColor = accents.indigo) {
                                Text("No flashcards yet. Use the AI Tutor tab to generate smart flashcards for any skill!")
                            }
                        }
                    } else {
                        items(flashcards, key = { it.id }) { card ->
                            var flipped by remember(card.id) { mutableStateOf(false) }
                            GlassBentoCard(
                                accentColor = if (card.mastered) accents.emerald else accents.cyan,
                                onClick = { flipped = !flipped }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(card.topic, style = MaterialTheme.typography.labelSmall, color = accents.cyan)
                                    TextButton(onClick = { viewModel.toggleFlashcard(card) }) {
                                        Text(if (card.mastered) "Mastered ✓" else "Mark Mastered")
                                    }
                                }
                                Text(
                                    text = if (flipped) "Answer: ${card.answer}" else "Q: ${card.question}",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "Tap card to flip",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                val filtered = items.filter { it.category == selectedCategory || selectedCategory == "Course" }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (filtered.isEmpty()) {
                        item {
                            GlassBentoCard(accentColor = accents.cyan) {
                                Text("No tracked courses or books yet. Tap + in the top right to log a skill, book, or course.")
                            }
                        }
                    }
                    items(filtered, key = { it.id }) { item ->
                        GlassBentoCard(accentColor = accents.cyan) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${item.category} • ${item.progressPct}%", style = MaterialTheme.typography.labelSmall, color = accents.cyan)
                                }
                                IconButton(onClick = { viewModel.deleteLearning(item.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                                }
                            }
                            Slider(
                                value = item.progressPct.toFloat(),
                                onValueChange = { viewModel.updateLearningProgress(item, it.toInt()) },
                                valueRange = 0f..100f
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Track $selectedCategory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Course / Book / Skill") })
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes / Free URL") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addLearningItem(selectedCategory, title, "", 10, notes)
                    showAddDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
