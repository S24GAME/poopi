package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.LocalAppStrings
import com.example.data.local.CoachPersonality
import com.example.ui.AiResponseState
import com.example.ui.LifeOsViewModel
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents

@Composable
fun AiCoachScreen(viewModel: LifeOsViewModel) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val accents = LocalLifeOsAccents.current
    val settings by viewModel.settings.collectAsState()
    val messages by viewModel.coachMessages.collectAsState()
    val streamState by viewModel.coachStreamState.collectAsState()
    val dailyPlanState by viewModel.dailyPlanState.collectAsState()

    var input by remember { mutableStateOf("") }
    var speakResponses by remember { mutableStateOf(false) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            input = spoken
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            }
            runCatching { speechLauncher.launch(intent) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        // Mentor Header
        GlassBentoCard(accentColor = accents.cyan) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ai_mentor_avatar_1797244542229),
                        contentDescription = "AI Life Coach",
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("AI Life Coach", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Remembers goals & adapts plans",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = { speakResponses = !speakResponses }) {
                        Icon(
                            imageVector = if (speakResponses) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            contentDescription = "Toggle Voice Reply",
                            tint = if (speakResponses) accents.cyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.clearCoachHistory() }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear Chat")
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = settings.coachPersonality == CoachPersonality.CALM_MENTOR,
                    onClick = { viewModel.setCoachPersonality(CoachPersonality.CALM_MENTOR) },
                    label = { Text(strings.calmMentor) }
                )
                FilterChip(
                    selected = settings.coachPersonality == CoachPersonality.FRIENDLY,
                    onClick = { viewModel.setCoachPersonality(CoachPersonality.FRIENDLY) },
                    label = { Text(strings.friendlyCoach) }
                )
                FilterChip(
                    selected = settings.coachPersonality == CoachPersonality.STRICT_COACH,
                    onClick = { viewModel.setCoachPersonality(CoachPersonality.STRICT_COACH) },
                    label = { Text(strings.strictCoach) }
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = settings.roastMode,
                    onClick = { viewModel.setRoastMode(!settings.roastMode) },
                    label = { Text("${strings.roastMode}: ${if (settings.roastMode) "ON" else "OFF"}") },
                    leadingIcon = { Icon(Icons.Rounded.Whatshot, null, Modifier.size(16.dp), tint = accents.amber) }
                )
                FilledTonalButton(
                    onClick = { viewModel.buildDailyPlan(addAsGoals = true) },
                    modifier = Modifier.testTag("build_daily_plan_btn")
                ) {
                    Icon(Icons.Rounded.EventNote, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Auto Daily Plan")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (dailyPlanState is AiResponseState.Success) {
            val plan = (dailyPlanState as AiResponseState.Success).data
            GlassBentoCard(accentColor = accents.emerald, modifier = Modifier.padding(bottom = 8.dp)) {
                Text("Added to Daily Goals: ${plan.motivationalHeadline}", style = MaterialTheme.typography.titleSmall, color = accents.emerald)
                plan.tasks.forEach { t ->
                    Text("• ${t.title} (${t.durationMinutes}m)", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Quick Prompts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(
                onClick = { viewModel.sendCoachMessage("Give me honest feedback on my current progress and adjust my focus today.", speakResponses) },
                label = { Text("Honest Audit") }
            )
            AssistChip(
                onClick = { viewModel.sendCoachMessage("I feel unmotivated right now. Coach me into taking a 10-minute action.", speakResponses) },
                label = { Text("Motivate Me") }
            )
        }

        Spacer(Modifier.height(8.dp))

        // Chat Stream
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    GlassBentoCard(accentColor = accents.indigo) {
                        Text(
                            "Your AI Life Coach remembers your goals, streaks, and struggles. Ask anything or tap 'Auto Daily Plan' to generate today's action blueprint.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "USER"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.widthIn(max = 310.dp)
                    ) {
                        Text(
                            text = msg.content,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            if (streamState is AiResponseState.Loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Coach is thinking...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else if (streamState is AiResponseState.Streaming) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.widthIn(max = 310.dp)
                    ) {
                        Text(
                            text = (streamState as AiResponseState.Streaming).partial,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            } else if (streamState is AiResponseState.Error) {
                item {
                    Text(
                        text = (streamState as AiResponseState.Error).message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Input Composer
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        }
                        runCatching { speechLauncher.launch(intent) }
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier.testTag("coach_mic_btn")
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Voice Input")
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask your AI Life Coach...") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("coach_input_field"),
                maxLines = 3
            )
            FilledIconButton(
                onClick = {
                    val text = input
                    input = ""
                    viewModel.sendCoachMessage(text, speakResponses)
                },
                modifier = Modifier.testTag("coach_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
            }
        }
    }
}
