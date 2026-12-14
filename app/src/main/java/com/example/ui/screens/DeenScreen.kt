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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.PrayerTimeCalculator
import com.example.ui.ModulesViewModel
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents
import com.google.android.gms.location.LocationServices

@Composable
fun DeenScreen(
    viewModel: ModulesViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val accents = LocalLifeOsAccents.current
    val todayDeen by viewModel.todayDeen.collectAsState()

    var selectedPreset by remember { mutableStateOf(PrayerTimeCalculator.presets.first()) }
    var prayerTimes by remember(selectedPreset) {
        mutableStateOf(PrayerTimeCalculator.calculate(selectedPreset.lat, selectedPreset.lng, selectedPreset.name))
    }
    var islamicGoalInput by remember(todayDeen?.islamicGoal) {
        mutableStateOf(todayDeen?.islamicGoal ?: "Read 4 pages of Quran & 100 Istighfar")
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                LocationServices.getFusedLocationProviderClient(context).lastLocation
                    .addOnSuccessListener { loc ->
                        if (loc != null) {
                            prayerTimes = PrayerTimeCalculator.calculate(loc.latitude, loc.longitude, "Current Location")
                        }
                    }
            } catch (_: SecurityException) { }
        }
    }

    val voiceTasbihLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        if (spoken.isNotBlank()) {
            val words = spoken.split(" ").count { it.isNotBlank() }.coerceIn(1, 33)
            viewModel.incrementTasbih(words)
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Recite Tasbih (SubhanAllah, Alhamdulillah, Allahu Akbar)")
            }
            runCatching { voiceTasbihLauncher.launch(intent) }
        }
    }

    val prayersMask = todayDeen?.prayersMask ?: 0
    val prayersDoneCount = (0 until 5).count { (prayersMask and (1 shl it)) != 0 }
    val quranPages = todayDeen?.quranPages ?: 0
    val tasbihCount = todayDeen?.tasbihCount ?: 0
    val deenProgress = ((prayersDoneCount / 5f) * 0.6f + (quranPages.coerceAtMost(4) / 4f) * 0.25f + (tasbihCount.coerceAtMost(100) / 100f) * 0.15f).coerceIn(0f, 1f)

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
                Text("Islamic (Deen) Sanctuary", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Prayer Times • Quran • Hadith • Dua • Voice Tasbih", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Deen Sanctuary Header + Progress
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_deen_sanctuary_1797244552851),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.32f)
                    )
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Deen Progress Today: ${(deenProgress * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = accents.emerald, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { deenProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = accents.emerald
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Prayers: $prayersDoneCount/5", style = MaterialTheme.typography.labelMedium)
                            Text("• Quran: $quranPages pages", style = MaterialTheme.typography.labelMedium)
                            Text("• Tasbih: $tasbihCount", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Prayer Times & Tracker
            item {
                GlassBentoCard(accentColor = accents.violet) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Prayer Times (${prayerTimes.locationLabel})", style = MaterialTheme.typography.titleSmall, color = accents.violet)
                        TextButton(onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                                == PackageManager.PERMISSION_GRANTED
                            ) {
                                LocationServices.getFusedLocationProviderClient(context).lastLocation
                                    .addOnSuccessListener { loc ->
                                        if (loc != null) prayerTimes = PrayerTimeCalculator.calculate(loc.latitude, loc.longitude, "Current Location")
                                    }
                            } else {
                                locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        }) {
                            Text("Use GPS")
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PrayerTimeCalculator.presets) { city ->
                            FilterChip(
                                selected = selectedPreset == city,
                                onClick = { selectedPreset = city },
                                label = { Text(city.name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val prayers = listOf(
                        0 to ("Fajr" to prayerTimes.fajr),
                        1 to ("Dhuhr" to prayerTimes.dhuhr),
                        2 to ("Asr" to prayerTimes.asr),
                        3 to ("Maghrib" to prayerTimes.maghrib),
                        4 to ("Isha" to prayerTimes.isha)
                    )
                    prayers.forEach { (idx, pair) ->
                        val checked = (prayersMask and (1 shl idx)) != 0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = checked, onCheckedChange = { viewModel.togglePrayer(idx) })
                                Text(pair.first, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(pair.second, style = MaterialTheme.typography.labelMedium, color = accents.violet)
                        }
                    }
                }
            }

            // Tasbih & Voice Tasbih Counter + Quran Reading
            item {
                GlassBentoCard(accentColor = accents.emerald) {
                    Text("Tasbih & Voice Tasbih Counter", style = MaterialTheme.typography.titleSmall, color = accents.emerald)
                    Spacer(Modifier.height(6.dp))
                    Text("$tasbihCount", style = MaterialTheme.typography.displayLarge, color = accents.emerald)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.incrementTasbih(1) }) {
                            Text("+1 Tasbih")
                        }
                        FilledTonalButton(onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                                == PackageManager.PERMISSION_GRANTED
                            ) {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                }
                                runCatching { voiceTasbihLauncher.launch(intent) }
                            } else {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }) {
                            Icon(Icons.Rounded.Mic, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Voice Tasbih")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Quran Reading: $quranPages pages today", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { viewModel.addQuranPages(1) }) { Text("+1 Page") }
                        FilledTonalButton(onClick = { viewModel.addQuranPages(5) }) { Text("+5 Pages") }
                    }
                }
            }

            // Daily Hadith & Daily Dua
            item {
                GlassBentoCard(accentColor = accents.amber) {
                    Text("Daily Hadith", style = MaterialTheme.typography.titleSmall, color = accents.amber)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "“The most beloved deeds to Allah are those that are most consistent, even if they are small.” (Sahih al-Bukhari)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Daily Dua", style = MaterialTheme.typography.titleSmall, color = accents.cyan)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "رَبِّ زِدْنِي عِلْمًا — Rabbi zidni 'ilma (My Lord, increase me in knowledge).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Islamic Goals
            item {
                GlassBentoCard(accentColor = accents.violet) {
                    Text("Daily Islamic Goal", style = MaterialTheme.typography.titleSmall, color = accents.violet)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = islamicGoalInput,
                        onValueChange = { islamicGoalInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { viewModel.setIslamicGoal(islamicGoalInput) }) {
                        Text("Save Islamic Goal")
                    }
                }
            }
        }
    }
}
