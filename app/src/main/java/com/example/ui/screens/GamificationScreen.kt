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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.data.local.LifePillarKey
import com.example.ui.LifeOsViewModel
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents

private data class MilestoneReward(
    val title: String,
    val requirement: String,
    val xpThreshold: Int,
    val rewardText: String
)

@Composable
fun GamificationScreen(
    viewModel: LifeOsViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val accents = LocalLifeOsAccents.current
    val settings by viewModel.settings.collectAsState()
    val pillars by viewModel.pillars.collectAsState()
    val goals by viewModel.goals.collectAsState()

    var challengeFilter by remember { mutableStateOf("DAILY") }

    val visiblePillars = remember(pillars, settings.deenEnabled) {
        pillars.filter { settings.deenEnabled || it.pillarKey != LifePillarKey.DEEN.key }
    }
    val totalXp = visiblePillars.sumOf { it.xp }
    val level = (totalXp / 500) + 1
    val xpIntoLevel = totalXp % 500
    val levelProgress = (xpIntoLevel / 500f).coerceIn(0f, 1f)
    val maxStreak = visiblePillars.maxOfOrNull { it.streak } ?: 1

    val rewards = listOf(
        MilestoneReward("Initiated Builder", "Reach 500 Total XP", 500, "Unlocked Tactical Obsidian Badge"),
        MilestoneReward("Momentum Architect", "Reach 1,500 Total XP", 1500, "Unlocked Level 4 Mentor Insight"),
        MilestoneReward("Relentless Operator", "Reach 3,000 Total XP", 3000, "Unlocked Apex Streak Emblem"),
        MilestoneReward("Life OS Master", "Reach 5,000 Total XP", 5000, "Mastery Crest Across All Pillars")
    )

    val filteredChallenges = remember(goals, challengeFilter) {
        goals.filter { it.cadence == challengeFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("gamification_back_btn")) {
                Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.gamification, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "XP • Levels • Achievements • Challenges • Streaks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Level & XP Progress Hero
            item {
                GlassBentoCard(accentColor = accents.amber) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("LIFE OS RANK", style = MaterialTheme.typography.labelLarge, color = accents.amber)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${strings.levelLabel} $level",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$totalXp ${strings.xpLabel} • ${500 - xpIntoLevel} XP to Level ${level + 1}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocalFireDepartment, null, tint = accents.coral, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Best Active ${strings.streakLabel}: ${maxStreak} days",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accents.coral
                                )
                            }
                        }
                        AnimatedProgressRing(
                            progress = levelProgress,
                            color = accents.amber,
                            size = 88.dp,
                            strokeWidth = 9.dp
                        ) {
                            Text(
                                text = "${(levelProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = accents.amber
                            )
                        }
                    }
                }
            }

            // Challenges (Daily / Weekly / Monthly)
            item {
                Text("Active Challenges", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (key, label) ->
                        FilterChip(
                            selected = challengeFilter == key,
                            onClick = { challengeFilter = key },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (filteredChallenges.isEmpty()) {
                item {
                    GlassBentoCard(accentColor = accents.indigo) {
                        Text(
                            "No $challengeFilter challenges yet. Add goals from Command Dashboard or tap Quick Challenge below.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            viewModel.addGoal(
                                title = "Complete 20m focused upgrade sprint",
                                pillarKey = LifePillarKey.DISCIPLINE,
                                cadence = challengeFilter,
                                targetValue = 1.0,
                                xpReward = 60
                            )
                        }) {
                            Text("Create $challengeFilter Challenge (+60 XP)")
                        }
                    }
                }
            } else {
                items(filteredChallenges, key = { it.id }) { ch ->
                    GlassBentoCard(
                        accentColor = if (ch.completed) accents.emerald else accents.amber,
                        onClick = { viewModel.toggleGoal(ch) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = if (ch.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (ch.completed) "Completed" else "Pending",
                                    tint = if (ch.completed) accents.emerald else accents.amber
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(ch.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                                    Text("${ch.pillarKey} • +${ch.xpReward} XP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = if (ch.completed) "CLAIMED" else "COMPLETE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ch.completed) accents.emerald else accents.amber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Achievements & Rewards
            item {
                Text("Achievements & Rewards", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            items(rewards) { r ->
                val unlocked = totalXp >= r.xpThreshold
                GlassBentoCard(accentColor = if (unlocked) accents.emerald else accents.indigo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (unlocked) Icons.Rounded.MilitaryTech else Icons.Rounded.Lock,
                                contentDescription = r.title,
                                tint = if (unlocked) accents.amber else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(r.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (unlocked) r.rewardText else r.requirement,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        AssistChip(
                            onClick = { },
                            label = { Text(if (unlocked) "Unlocked" else "${r.xpThreshold} XP") }
                        )
                    }
                }
            }
        }
    }
}
