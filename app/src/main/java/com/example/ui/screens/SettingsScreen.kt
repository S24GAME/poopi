package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.core.LocalAppStrings
import com.example.core.signOutUser
import com.example.data.local.AppLanguage
import com.example.data.local.CoachPersonality
import com.example.ui.LifeOsViewModel
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: LifeOsViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val strings = LocalAppStrings.current
    val accents = LocalLifeOsAccents.current
    val settings by viewModel.settings.collectAsState()
    val syncMsg by viewModel.syncMessage.collectAsState()

    val lastSyncLabel = remember(settings.lastSyncEpochMs) {
        if (settings.lastSyncEpochMs <= 0L) "Not synced yet"
        else SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(settings.lastSyncEpochMs))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.navSettings, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                "Personalization, Multi-Language, Privacy & Cloud Sync",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Account & Cloud Sync
        item {
            GlassBentoCard(accentColor = accents.cyan) {
                Text("Account & Sync", style = MaterialTheme.typography.titleSmall, color = accents.cyan)
                Spacer(Modifier.height(6.dp))
                Text(viewModel.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Last Cloud Sync: $lastSyncLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (syncMsg != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(syncMsg!!, style = MaterialTheme.typography.bodySmall, color = accents.emerald)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.syncNow() },
                        modifier = Modifier.testTag("settings_cloud_sync_btn")
                    ) {
                        Icon(Icons.Rounded.CloudSync, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.cloudSyncNow)
                    }
                    OutlinedButton(
                        onClick = {
                            signOutUser(
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = onSignedOut
                            )
                        },
                        modifier = Modifier.testTag("sign_out_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.signOut)
                    }
                }
            }
        }

        // Language Switcher (English, Bangla, Urdu with RTL)
        item {
            GlassBentoCard(accentColor = accents.indigo) {
                Text(strings.languageLabel, style = MaterialTheme.typography.titleSmall, color = accents.indigo)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { viewModel.setLanguage(lang) },
                            label = { Text(lang.nativeName) },
                            modifier = Modifier.testTag("lang_chip_${lang.code}")
                        )
                    }
                }
            }
        }

        // Appearance & Modules
        item {
            GlassBentoCard(accentColor = accents.violet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.darkThemeToggle, style = MaterialTheme.typography.titleSmall)
                        Text("Dark-mode-first Obsidian theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.darkTheme,
                        onCheckedChange = { viewModel.setDarkTheme(it) },
                        modifier = Modifier.testTag("dark_theme_switch")
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.showDeenToggle, style = MaterialTheme.typography.titleSmall)
                        Text("Toggle Prayer Times, Quran, Hadith, Dua & Tasbih", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.deenEnabled,
                        onCheckedChange = { viewModel.setDeenEnabled(it) },
                        modifier = Modifier.testTag("show_deen_switch")
                    )
                }
            }
        }

        // AI Coach Personality & Roast Mode
        item {
            GlassBentoCard(accentColor = accents.amber) {
                Text("AI Coach Personality", style = MaterialTheme.typography.titleSmall, color = accents.amber)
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
                        Text("Playful accountability nudges without humiliation", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.roastMode,
                        onCheckedChange = { viewModel.setRoastMode(it) },
                        modifier = Modifier.testTag("settings_roast_switch")
                    )
                }
            }
        }

        // Screen Control & Privacy Transparency
        item {
            GlassBentoCard(accentColor = accents.emerald) {
                Text("Screen Control & Privacy", style = MaterialTheme.typography.titleSmall, color = accents.emerald)
                Spacer(Modifier.height(6.dp))
                Text("Focus Unlock Delay: ${settings.unlockDelaySeconds}s", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = settings.unlockDelaySeconds.toFloat(),
                    onValueChange = { viewModel.setUnlockDelay(it.toInt()) },
                    valueRange = 3f..30f
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Privacy Promise: Camera (Pose Detection), Microphone (Voice Coach & Voice Tasbih), Location (Prayer Times), Usage Stats (Screen Control), and Notifications are strictly optional and requested only when you use those features. Your Life OS records remain private to your Google account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
