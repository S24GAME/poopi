package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.data.local.LifePillarKey
import com.example.ui.LifeOsViewModel
import com.example.ui.ModulesViewModel
import com.example.ui.components.AnimatedProgressRing
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents

@Composable
fun AnalyticsScreen(
    lifeViewModel: LifeOsViewModel,
    modulesViewModel: ModulesViewModel,
    onBack: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val accents = LocalLifeOsAccents.current
    val settings by lifeViewModel.settings.collectAsState()
    val pillars by lifeViewModel.pillars.collectAsState()
    val goals by lifeViewModel.goals.collectAsState()
    val learning by modulesViewModel.learningItems.collectAsState()
    val finance by modulesViewModel.financeEntries.collectAsState()
    val workouts by modulesViewModel.workouts.collectAsState()
    val focusSessions by modulesViewModel.focusSessions.collectAsState()

    var timeframe by remember { mutableStateOf("DAILY") } // DAILY, WEEKLY, MONTHLY, YEARLY
    val timeframes = listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly", "YEARLY" to "Yearly")

    val visiblePillars = remember(pillars, settings.deenEnabled) {
        pillars.filter { settings.deenEnabled || it.pillarKey != LifePillarKey.DEEN.key }
    }

    fun progressForTimeframe(key: LifePillarKey): Float {
        val p = visiblePillars.firstOrNull { it.pillarKey == key.key } ?: return 0f
        return when (timeframe) {
            "WEEKLY" -> p.weeklyProgress.toFloat()
            "MONTHLY" -> p.monthlyProgress.toFloat()
            "YEARLY" -> ((p.dailyProgress + p.weeklyProgress + p.monthlyProgress) / 3.0).toFloat()
            else -> p.dailyProgress.toFloat()
        }.coerceIn(0.05f, 1f)
    }

    val learningVal = progressForTimeframe(LifePillarKey.LEARNING)
    val financeVal = progressForTimeframe(LifePillarKey.FINANCE)
    val fitnessVal = progressForTimeframe(LifePillarKey.FITNESS)
    val screenVal = progressForTimeframe(LifePillarKey.SCREEN_TIME)
    val disciplineVal = progressForTimeframe(LifePillarKey.DISCIPLINE)
    val overallAvg = listOf(learningVal, financeVal, fitnessVal, screenVal, disciplineVal).average().toFloat()

    val totalXp = visiblePillars.sumOf { it.xp }
    val income = finance.filter { it.entryType == "INCOME" }.sumOf { it.amount }
    val expense = finance.filter { it.entryType == "EXPENSE" }.sumOf { it.amount }
    val focusMinutes = focusSessions.sumOf { it.durationMinutes }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("analytics_back_btn")) {
                        Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back")
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.navAnalytics,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Daily • Weekly • Monthly • Yearly Life OS Telemetry",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Report Timeframe Switcher
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                timeframes.forEach { (key, label) ->
                    FilterChip(
                        selected = timeframe == key,
                        onClick = { timeframe = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("analytics_timeframe_${key.lowercase()}")
                    )
                }
            }
        }

        // Overall Growth Summary Ring
        item {
            GlassBentoCard(accentColor = accents.cyan) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${timeframe.lowercase().replaceFirstChar { it.uppercase() }} Report",
                            style = MaterialTheme.typography.labelLarge,
                            color = accents.cyan
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Overall Growth Index",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$totalXp Total XP • ${goals.count { it.completed }}/${goals.size} Goals Done • ${workouts.size} Workouts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnimatedProgressRing(
                        progress = overallAvg,
                        color = accents.cyan,
                        size = 86.dp,
                        strokeWidth = 8.dp
                    ) {
                        Text(
                            text = "${(overallAvg * 100).toInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = accents.cyan
                        )
                    }
                }
            }
        }

        // Domain Bar Chart: Learning, Finance, Fitness, Screen Time, Discipline
        item {
            val chartBars = listOf(
                Triple("Learning", learningVal, accents.cyan),
                Triple("Finance", financeVal, accents.emerald),
                Triple("Fitness", fitnessVal, accents.coral),
                Triple("Screen", screenVal, accents.sky),
                Triple("Discipline", disciplineVal, accents.amber)
            )
            GlassBentoCard(accentColor = accents.indigo) {
                Text(
                    text = "Core Domain Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(12.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                ) {
                    val slotWidth = size.width / chartBars.size
                    val barWidth = (slotWidth * 0.48f).coerceAtLeast(18f)
                    val chartHeight = size.height - 20f

                    // Baseline grid lines
                    listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                        val y = chartHeight * (1f - frac)
                        drawLine(
                            color = Color.White.copy(alpha = 0.08f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 2f
                        )
                    }

                    chartBars.forEachIndexed { idx, (_, value, color) ->
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val barH = chartHeight * value.coerceIn(0.05f, 1f)
                        val top = chartHeight - barH
                        drawRoundRect(
                            color = color.copy(alpha = 0.16f),
                            topLeft = Offset(left, 0f),
                            size = Size(barWidth, chartHeight),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(color, color.copy(alpha = 0.6f))),
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    chartBars.forEach { (label, value, color) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${(value * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = color,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Overall Growth Momentum Curve
        item {
            val growthSeries = remember(visiblePillars, timeframe) {
                val base = overallAvg
                listOf(
                    (base * 0.55f).coerceIn(0.1f, 1f),
                    (base * 0.68f).coerceIn(0.1f, 1f),
                    (base * 0.74f).coerceIn(0.1f, 1f),
                    (base * 0.85f).coerceIn(0.1f, 1f),
                    (base * 0.92f).coerceIn(0.1f, 1f),
                    base.coerceIn(0.1f, 1f)
                )
            }
            GlassBentoCard(accentColor = accents.emerald) {
                Text(
                    text = "Overall Growth Trajectory",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Consistent compounding across Mind, Discipline, Learning, Finance & Fitness",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                ) {
                    val stepX = size.width / (growthSeries.size - 1).coerceAtLeast(1)
                    val path = Path()
                    val points = growthSeries.mapIndexed { idx, v ->
                        Offset(idx * stepX, size.height * (1f - v) * 0.85f + 10f)
                    }
                    points.forEachIndexed { idx, pt ->
                        if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    drawPath(
                        path = path,
                        color = accents.emerald,
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                    points.forEach { pt ->
                        drawCircle(color = accents.emerald, radius = 9f, center = pt)
                        drawCircle(color = Color(0xFF090B10), radius = 4f, center = pt)
                    }
                }
            }
        }

        // Module Metrics Breakdown
        item {
            GlassBentoCard(accentColor = accents.amber) {
                Text("Domain Telemetry Highlights", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("• Learning Items & Courses: ${learning.size} active tracks", style = MaterialTheme.typography.bodyMedium)
                Text("• Finance Cashflow: Income $${income.toInt()} vs Expense $${expense.toInt()}", style = MaterialTheme.typography.bodyMedium)
                Text("• Fitness Logged: ${workouts.size} workouts • ${workouts.sumOf { it.calories }} kcal", style = MaterialTheme.typography.bodyMedium)
                Text("• Screen Control Focus: $focusMinutes focused mins across ${focusSessions.size} sessions", style = MaterialTheme.typography.bodyMedium)
                Text("• Discipline & Consistency: ${(disciplineVal * 100).toInt()}% score", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
