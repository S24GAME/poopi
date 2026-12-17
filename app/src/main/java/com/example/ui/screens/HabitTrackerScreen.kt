package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private data class Habit(val id: String, val name: String, val emoji: String, val color: Color)

private val HABITS = listOf(
    Habit("wake", "Wake up 05:00", "🌅", Color(0xFFFFB020)),
    Habit("gym", "Gym / Workout", "🏋️", Color(0xFF22C55E)),
    Habit("hustle", "Side Hustle", "💼", Color(0xFF38BDF8)),
    Habit("planning", "Day Planning", "🗓️", Color(0xFFA78BFA)),
    Habit("budget", "Budget", "💰", Color(0xFF34D399)),
    Habit("no_alcohol", "No Alcohol", "🚫", Color(0xFFF87171)),
    Habit("detox", "Social Media Detox", "📵", Color(0xFF60A5FA)),
    Habit("journal", "Journaling", "✍️", Color(0xFFF472B6)),
    Habit("cold_shower", "Cold Shower", "🚿", Color(0xFF22D3EE))
)

private class HabitStore(context: Context) {
    private val prefs = context.getSharedPreferences("habit_tracker", Context.MODE_PRIVATE)
    fun isDone(habitId: String, date: LocalDate): Boolean =
        prefs.getBoolean("$habitId|${date}", false)
    fun setDone(habitId: String, date: LocalDate, done: Boolean) {
        prefs.edit().putBoolean("$habitId|${date}", done).apply()
    }
    fun score(key: String, date: LocalDate): Int = prefs.getInt("$key|${date}", 5)
    fun setScore(key: String, date: LocalDate, value: Int) {
        prefs.edit().putInt("$key|${date}", value).apply()
    }
}

@Composable
fun HabitTrackerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { HabitStore(context) }
    val today = remember { LocalDate.now() }
    // Monday of current week
    val weekStart = remember { today.minusDays((today.dayOfWeek.value - 1).toLong()) }
    val days = remember { (0..6).map { weekStart.plusDays(it.toLong()) } }
    var refresh by remember { mutableIntStateOf(0) }
    val dayFmt = remember { DateTimeFormatter.ofPattern("EEE") }

    val totalCells = HABITS.size * 7
    val doneCells = remember(refresh) {
        HABITS.sumOf { h -> days.count { d -> store.isDone(h.id, d) } }
    }
    val progress = if (totalCells == 0) 0f else doneCells.toFloat() / totalCells
    val todayDone = remember(refresh) { HABITS.count { store.isDone(it.id, today) } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
            }
            Column {
                Text("HABIT TRACKER", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text("2027 won't be ordinary 🔥", color = Color(0xFF94A3B8), fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(16.dp))

        // Progress hero
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF065F46), Color(0xFF1E3A8A))))
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxSize(),
                        color = Color(0xFF34D399),
                        trackColor = Color.White.copy(alpha = 0.15f),
                        strokeWidth = 8.dp
                    )
                    Text("${(progress * 100).toInt()}%", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("This Week", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("$doneCells / $totalCells habits done", color = Color(0xFFCBD5E1), fontSize = 13.sp)
                    Text("Today: $todayDone / ${HABITS.size} ✅", color = Color(0xFF6EE7B7), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(18.dp))

        // Weekly grid header
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1.6f))
            days.forEach { d ->
                val isToday = d == today
                Text(
                    d.format(dayFmt).take(2),
                    color = if (isToday) Color(0xFF34D399) else Color(0xFF94A3B8),
                    fontSize = 11.sp,
                    fontWeight = if (isToday) FontWeight.Black else FontWeight.Normal,
                    modifier = Modifier.weight(0.55f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        HABITS.forEach { habit ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0F172A))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = Modifier.weight(1.6f), verticalAlignment = Alignment.CenterVertically) {
                    Text(habit.emoji, fontSize = 16.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(habit.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                }
                days.forEach { d ->
                    val done = remember(refresh) { store.isDone(habit.id, d) }
                    Box(
                        modifier = Modifier.weight(0.55f),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(if (done) habit.color else Color(0xFF1E293B))
                                .clickable {
                                    store.setDone(habit.id, d, !done)
                                    refresh++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (done) Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        // Analysis bars
        Text("ANALYSIS", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        HABITS.forEach { habit ->
            val count = remember(refresh) { days.count { store.isDone(habit.id, it) } }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                Text(habit.name, color = Color(0xFFCBD5E1), fontSize = 12.sp, modifier = Modifier.weight(1.2f), maxLines = 1)
                LinearProgressIndicator(
                    progress = { count / 7f },
                    modifier = Modifier.weight(2f).height(10.dp).clip(RoundedCornerShape(6.dp)),
                    color = habit.color,
                    trackColor = Color(0xFF1E293B)
                )
                Spacer(Modifier.width(8.dp))
                Text("$count/7", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(22.dp))

        // Mood / Motivation / Mindset
        Text("DAILY SCORES", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
        Text("Rate today, watch the graph grow 📈", color = Color(0xFF94A3B8), fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        listOf(
            Triple("mood", "😊 Mood", Color(0xFFF472B6)),
            Triple("motivation", "🔥 Motivation", Color(0xFFFFB020)),
            Triple("mindset", "🧠 Mindset Score", Color(0xFF38BDF8))
        ).forEach { (key, label, color) ->
            var value by remember(refresh, key) { mutableFloatStateOf(store.score(key, today).toFloat()) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1.1f))
                Slider(
                    value = value,
                    onValueChange = { value = it },
                    onValueChangeFinished = { store.setScore(key, today, value.toInt()); refresh++ },
                    valueRange = 0f..10f,
                    steps = 9,
                    modifier = Modifier.weight(2f),
                    colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color)
                )
                Text("${value.toInt()}/10", color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(12.dp))

        // 7-day score graph
        val moodSeries = remember(refresh) { days.map { store.score("mood", it).toFloat() } }
        val motSeries = remember(refresh) { days.map { store.score("motivation", it).toFloat() } }
        val mindSeries = remember(refresh) { days.map { store.score("mindset", it).toFloat() } }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0F172A))
                .padding(14.dp)
        ) {
            Column {
                Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                    fun drawSeries(series: List<Float>, color: Color) {
                        if (series.size < 2) return
                        val stepX = size.width / (series.size - 1)
                        val path = Path()
                        series.forEachIndexed { i, v ->
                            val x = i * stepX
                            val y = size.height - (v / 10f) * size.height
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color, style = Stroke(width = 4f))
                        series.forEachIndexed { i, v ->
                            val x = i * stepX
                            val y = size.height - (v / 10f) * size.height
                            drawCircle(color, radius = 6f, center = Offset(x, y))
                        }
                    }
                    drawSeries(moodSeries, Color(0xFFF472B6))
                    drawSeries(motSeries, Color(0xFFFFB020))
                    drawSeries(mindSeries, Color(0xFF38BDF8))
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    Text("● Mood  ", color = Color(0xFFF472B6), fontSize = 12.sp)
                    Text("● Motivation  ", color = Color(0xFFFFB020), fontSize = 12.sp)
                    Text("● Mindset", color = Color(0xFF38BDF8), fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "Never Give Up. Keep Upgrading Yourself. 💪",
            color = Color(0xFF64748B), fontSize = 12.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
    }
}
