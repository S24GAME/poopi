package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents

data class ModuleTile(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun ModuleLauncherScreen(
    deenEnabled: Boolean,
    onNavigate: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val accents = LocalLifeOsAccents.current

    val tiles = buildList {
        add(ModuleTile("learning", strings.learningLab, "AI Tutor, Quiz, Flashcards, Courses", Icons.Rounded.School, accents.cyan))
        add(ModuleTile("career", strings.careerEarn, "Resume, Portfolio, Interview, Jobs", Icons.Rounded.WorkOutline, accents.sky))
        add(ModuleTile("finance", strings.financeVault, "Income, Budget, Net Worth, AI Coach", Icons.Rounded.AccountBalanceWallet, accents.emerald))
        add(ModuleTile("fitness", strings.fitnessPose, "Workouts, Pose Cam, Nutrition, Sleep", Icons.Rounded.FitnessCenter, accents.coral))
        add(ModuleTile("self_defense", strings.selfDefenseSos, "Awareness, Escape, Emergency SOS", Icons.Rounded.Shield, accents.rose))
        add(ModuleTile("screen_control", strings.screenControl, "Usage, Focus Mode, Limits, Delay", Icons.Rounded.PhonelinkLock, accents.indigo))
        add(ModuleTile("voice_coach", strings.voiceCoach, "Reminders, Roast Mode & Spoken Prep", Icons.Rounded.RecordVoiceOver, accents.amber))
        if (deenEnabled) {
            add(ModuleTile("deen", strings.deenModule, "Prayer Times, Quran, Hadith, Tasbih", Icons.Rounded.Mosque, accents.violet))
        }
        add(ModuleTile("habits", "Habit Tracker", "2027 won't be ordinary — daily habits, scores & graph", Icons.Rounded.CheckCircle, accents.emerald))
        add(ModuleTile("gamification", strings.gamification, "XP, Levels, Challenges & Rewards", Icons.Rounded.EmojiEvents, accents.amber))
        add(ModuleTile("analytics", strings.navAnalytics, "Daily, Weekly, Monthly, Yearly Charts", Icons.Rounded.Insights, accents.cyan))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Text(
            text = strings.moduleLauncher,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Jump directly into any Life OS workspace",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(tiles, key = { it.route }) { tile ->
                GlassBentoCard(
                    accentColor = tile.accent,
                    onClick = { onNavigate(tile.route) },
                    modifier = Modifier.height(140.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = tile.icon,
                            contentDescription = tile.title,
                            tint = tile.accent,
                            modifier = Modifier.size(30.dp)
                        )
                        Column {
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tile.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }
    }
}
