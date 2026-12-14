package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.LocalAppStrings
import com.example.data.local.CoachPersonality
import com.example.ui.LifeOsViewModel
import com.example.ui.components.AiFeedbackCard
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents

@Composable
fun VoiceCoachScreen(
    viewModel: LifeOsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val accents = LocalLifeOsAccents.current
    val settings by viewModel.settings.collectAsState()
    val reminders by viewModel.voiceReminders.collectAsState()
    val voiceScriptState by viewModel.voiceScriptState.collectAsState()

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    val visibleReminders = remember(reminders, settings.deenEnabled) {
        reminders.filter { settings.deenEnabled || it.reminderType != "PRAYER" }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("voice_coach_back_btn")) {
                Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.voiceCoach, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Human-like Voice Reminders & Roast Mode",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { viewModel.stopVoice() },
                modifier = Modifier.testTag("voice_stop_btn")
            ) {
                Icon(Icons.Rounded.StopCircle, contentDescription = "Stop Voice", tint = accents.rose)
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    GlassBentoCard(accentColor = accents.amber) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsActive, null, tint = accents.amber)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable Reminder Notifications", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Allow notifications so your Morning, Workout, Study, Hydration, and Bedtime voice nudges arrive on schedule.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.testTag("request_notification_perm_btn")
                        ) {
                            Text("Allow Notifications")
                        }
                    }
                }
            }

            // Voice Personality & Roast Mode
            item {
                GlassBentoCard(accentColor = accents.cyan) {
                    Text("Voice Personality", style = MaterialTheme.typography.titleSmall, color = accents.cyan)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.roastMode, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Light-hearted playful jokes that push action without ever insulting.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.roastMode,
                            onCheckedChange = { viewModel.setRoastMode(it) },
                            modifier = Modifier.testTag("voice_roast_switch")
                        )
                    }
                }
            }

            // Spoken AI Output Card
            item {
                AiFeedbackCard(
                    title = "Latest Spoken AI Script",
                    state = voiceScriptState,
                    actionLabel = "Speak Boost",
                    onAction = { viewModel.playVoiceMotivation("MORNING", "Instant Life OS Motivation") }
                )
            }

            item {
                Text("Scheduled Voice Reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            items(visibleReminders, key = { it.id }) { reminder ->
                val icon = when (reminder.reminderType) {
                    "MORNING" -> Icons.Rounded.WbSunny
                    "WORKOUT" -> Icons.Rounded.FitnessCenter
                    "STUDY" -> Icons.Rounded.MenuBook
                    "HYDRATION" -> Icons.Rounded.WaterDrop
                    "PRAYER" -> Icons.Rounded.Mosque
                    else -> Icons.Rounded.Bedtime
                }
                val accent = when (reminder.reminderType) {
                    "MORNING" -> accents.amber
                    "WORKOUT" -> accents.coral
                    "STUDY" -> accents.cyan
                    "HYDRATION" -> accents.sky
                    "PRAYER" -> accents.violet
                    else -> accents.indigo
                }
                val timeFormatted = "${reminder.hourOfDay.toString().padStart(2, '0')}:${reminder.minute.toString().padStart(2, '0')}"

                GlassBentoCard(accentColor = accent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(icon, contentDescription = reminder.title, tint = accent, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(reminder.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Daily at $timeFormatted • ${if (reminder.enabled) "Active" else "Paused"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.playVoiceMotivation(reminder.reminderType, reminder.title) },
                                modifier = Modifier.testTag("speak_reminder_${reminder.reminderType.lowercase()}")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Speak ${reminder.title}", tint = accent)
                            }
                            Switch(
                                checked = reminder.enabled,
                                onCheckedChange = { viewModel.toggleVoiceReminder(reminder) }
                            )
                        }
                    }
                }
            }
        }
    }
}
