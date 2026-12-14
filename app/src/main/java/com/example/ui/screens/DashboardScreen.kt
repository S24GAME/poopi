package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LocalAppStrings
import com.example.data.local.*
import com.example.ui.AiResponseState
import com.example.ui.LifeOsViewModel
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.GlassBentoCard
import com.example.ui.components.PillarBentoCard
import com.example.ui.theme.LocalLifeOsAccents

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: LifeOsViewModel,
    onOpenRoute: (String) -> Unit,
    onOpenLauncher: () -> Unit
) {
    val strings = LocalAppStrings.current
    val accents = LocalLifeOsAccents.current
    val settings by viewModel.settings.collectAsState()
    val pillars by viewModel.pillars.collectAsState()
    val goals by viewModel.goals.collectAsState()
    val nextActionState by viewModel.nextActionState.collectAsState()
    val syncMsg by viewModel.syncMessage.collectAsState()

    var selectedPillar by remember { mutableStateOf<PillarEntity?>(null) }
    var selectedCadence by remember { mutableStateOf("DAILY") }
    var showAddGoalDialog by remember { mutableStateOf(false) }

    val visiblePillars = remember(pillars, settings.deenEnabled) {
        pillars.filter { settings.deenEnabled || it.pillarKey != LifePillarKey.DEEN.key }
    }
    val totalXp = visiblePillars.sumOf { it.xp }
    val overallLevel = (totalXp / 500) + 1
    val overallProgress = if (visiblePillars.isEmpty()) 0f
    else visiblePillars.map { it.dailyProgress.toFloat() }.average().toFloat()
    val maxStreak = visiblePillars.maxOfOrNull { it.streak } ?: 1

    val filteredGoals = remember(goals, selectedCadence) {
        goals.filter { it.cadence == selectedCadence }
    }

    fun pillarStyle(key: LifePillarKey): Pair<ImageVector, Color> = when (key) {
        LifePillarKey.MIND -> Icons.Rounded.Psychology to accents.indigo
        LifePillarKey.DISCIPLINE -> Icons.Rounded.Bolt to accents.amber
        LifePillarKey.LEARNING -> Icons.Rounded.School to accents.cyan
        LifePillarKey.CAREER -> Icons.Rounded.WorkOutline to accents.sky
        LifePillarKey.FINANCE -> Icons.Rounded.AccountBalanceWallet to accents.emerald
        LifePillarKey.FITNESS -> Icons.Rounded.FitnessCenter to accents.coral
        LifePillarKey.HEALTH -> Icons.Rounded.FavoriteBorder to accents.coral
        LifePillarKey.DEEN -> Icons.Rounded.Mosque to accents.violet
        LifePillarKey.SCREEN_TIME -> Icons.Rounded.PhonelinkLock to accents.sky
    }

    fun routeForPillar(key: LifePillarKey): String = when (key) {
        LifePillarKey.MIND -> "coach"
        LifePillarKey.DISCIPLINE -> "gamification"
        LifePillarKey.LEARNING -> "learning"
        LifePillarKey.CAREER -> "career"
        LifePillarKey.FINANCE -> "finance"
        LifePillarKey.FITNESS -> "fitness"
        LifePillarKey.HEALTH -> "fitness"
        LifePillarKey.DEEN -> "deen"
        LifePillarKey.SCREEN_TIME -> "screen_control"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Command Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_banner_1797244543036),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.35f)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.9f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
                                )
                            )
                        )
                )
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.overallProgress,
                                style = MaterialTheme.typography.labelLarge,
                                color = accents.cyan
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Level $overallLevel • ${viewModel.displayName}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = strings.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AssistChip(
                                    onClick = { onOpenRoute("gamification") },
                                    label = { Text("$totalXp XP") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Stars, null, Modifier.size(16.dp), tint = accents.amber)
                                    }
                                )
                                AssistChip(
                                    onClick = { onOpenRoute("analytics") },
                                    label = { Text("${maxStreak}d ${strings.streakLabel}") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.LocalFireDepartment, null, Modifier.size(16.dp), tint = accents.coral)
                                    }
                                )
                            }
                        }
                        AnimatedProgressRing(
                            progress = overallProgress,
                            color = accents.cyan,
                            size = 92.dp,
                            strokeWidth = 9.dp
                        ) {
                            Text(
                                text = "${(overallProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = accents.cyan
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = onOpenLauncher,
                            modifier = Modifier.testTag("open_module_launcher_btn")
                        ) {
                            Icon(Icons.Rounded.Apps, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.moduleLauncher)
                        }
                        OutlinedButton(
                            onClick = { viewModel.syncNow() },
                            modifier = Modifier.testTag("dashboard_sync_btn")
                        ) {
                            Icon(Icons.Rounded.CloudSync, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.cloudSyncNow)
                        }
                    }
                    if (syncMsg != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = syncMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.emerald
                        )
                    }
                }
            }
        }

        // AI Next Best Action Card
        item {
            GlassBentoCard(accentColor = accents.amber) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = accents.amber)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.nextBestAction,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(
                        onClick = { viewModel.refreshNextBestAction() },
                        modifier = Modifier.testTag("refresh_next_action_btn")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Analyze Next Best Action")
                    }
                }
                when (val s = nextActionState) {
                    AiResponseState.Idle -> {
                        Text(
                            text = "Let AI scan your current pillars and recommend your highest-leverage next move (Learn, Exercise, Save Money, Rest, Read, or Practice Skills).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { viewModel.refreshNextBestAction() }) {
                            Text("Recommend Next Best Action")
                        }
                    }
                    AiResponseState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Analyzing your Life OS momentum...")
                        }
                    }
                    is AiResponseState.Success -> {
                        val rec = s.data
                        Text(
                            text = "${rec.actionType}: ${rec.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = accents.amber,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(rec.reason, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(onClick = { onOpenRoute(rec.targetModuleRoute) }) {
                            Text("Launch (+${rec.xpBonus} XP)")
                        }
                    }
                    is AiResponseState.Error -> {
                        Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    is AiResponseState.Streaming -> Unit
                }
            }
        }

        // Bento Grid of Life Pillars (2 per row)
        item {
            Text(
                text = "Life Pillars",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(visiblePillars.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { pillar ->
                    val (icon, color) = pillarStyle(LifePillarKey.fromKey(pillar.pillarKey))
                    PillarBentoCard(
                        pillar = pillar,
                        icon = icon,
                        accent = color,
                        onClick = { selectedPillar = pillar },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        // Daily / Weekly / Monthly Goals
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (selectedCadence) {
                        "WEEKLY" -> strings.weeklyGoals
                        "MONTHLY" -> strings.monthlyGoals
                        else -> strings.dailyGoals
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(
                    onClick = { showAddGoalDialog = true },
                    modifier = Modifier.testTag("add_goal_btn")
                ) {
                    Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Add Goal")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("DAILY" to strings.dailyGoals, "WEEKLY" to strings.weeklyGoals, "MONTHLY" to strings.monthlyGoals).forEach { (key, label) ->
                    FilterChip(
                        selected = selectedCadence == key,
                        onClick = { selectedCadence = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filteredGoals.isEmpty()) {
            item {
                GlassBentoCard(accentColor = accents.indigo) {
                    Text(
                        text = "No goals in this cycle yet. Tap + to add a target or ask AI Coach to build today's plan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredGoals, key = { it.id }) { goal ->
                GlassBentoCard(
                    accentColor = if (goal.completed) accents.emerald else accents.cyan,
                    onClick = { viewModel.toggleGoal(goal) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Checkbox(
                                checked = goal.completed,
                                onCheckedChange = { viewModel.toggleGoal(goal) }
                            )
                            Column {
                                Text(
                                    text = goal.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${goal.pillarKey} • +${goal.xpReward} XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.deleteGoal(goal.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Goal")
                        }
                    }
                }
            }
        }
    }

    // Pillar Inspector Modal Sheet
    selectedPillar?.let { pillar ->
        val pillarEnum = LifePillarKey.fromKey(pillar.pillarKey)
        val (_, color) = pillarStyle(pillarEnum)
        ModalBottomSheet(onDismissRequest = { selectedPillar = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "${strings.pillarName(pillarEnum)} • ${strings.levelLabel} ${pillar.level}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = color,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${pillar.xp} ${strings.xpLabel} • ${pillar.streak}d ${strings.streakLabel} • Badge: ${pillar.achievementTitle}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text("Daily ${(pillar.dailyProgress * 100).toInt()}% • Weekly ${(pillar.weeklyProgress * 100).toInt()}% • Monthly ${(pillar.monthlyProgress * 100).toInt()}%")
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { pillar.dailyProgress.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = color
                )
                Spacer(Modifier.height(12.dp))
                GlassBentoCard(accentColor = color) {
                    Text("AI Feedback", style = MaterialTheme.typography.labelLarge, color = color)
                    Spacer(Modifier.height(4.dp))
                    Text(pillar.aiFeedback.ifBlank { "Keep stacking small daily wins." })
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            viewModel.boostPillarQuick(pillarEnum, 35, "Logged focused progress in ${pillarEnum.key}.")
                            selectedPillar = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+35 XP Win")
                    }
                    FilledTonalButton(
                        onClick = {
                            val r = routeForPillar(pillarEnum)
                            selectedPillar = null
                            onOpenRoute(r)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Open Module")
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showAddGoalDialog) {
        var title by remember { mutableStateOf("") }
        var chosenPillar by remember { mutableStateOf(LifePillarKey.DISCIPLINE) }
        AlertDialog(
            onDismissRequest = { showAddGoalDialog = false },
            title = { Text("New $selectedCadence Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Goal title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Pillar: ${strings.pillarName(chosenPillar)}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    // Every Life OS pillar can own a daily/weekly/monthly goal.
                    LifePillarKey.entries
                        .filter { settings.deenEnabled || it != LifePillarKey.DEEN }
                        .chunked(3)
                        .forEach { rowPillars ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowPillars.forEach { pk ->
                                    FilterChip(
                                        selected = chosenPillar == pk,
                                        onClick = { chosenPillar = pk },
                                        label = { Text(strings.pillarName(pk)) }
                                    )
                                }
                            }
                        }
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank(),
                    onClick = {
                        viewModel.addGoal(title, chosenPillar, selectedCadence, 1.0, 45)
                        showAddGoalDialog = false
                    }
                ) {
                    Text("Save Goal")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddGoalDialog = false }) { Text("Cancel") }
            }
        )
    }
}
