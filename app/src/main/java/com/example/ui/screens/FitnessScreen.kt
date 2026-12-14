package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.ui.ModulesViewModel
import com.example.ui.components.AiFeedbackCard
import com.example.ui.components.GlassBentoCard
import com.example.ui.theme.LocalLifeOsAccents
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.atan2

@Composable
fun FitnessScreen(
    viewModel: ModulesViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val accents = LocalLifeOsAccents.current
    val workouts by viewModel.workouts.collectAsState()
    val health by viewModel.todayHealth.collectAsState()
    val fitnessAiState by viewModel.fitnessAiState.collectAsState()

    var activeTab by remember { mutableIntStateOf(0) } // 0=Workouts & Health, 1=Pose Cam, 2=Progress Photo AI
    var selectedPlan by remember { mutableStateOf("HOME") }
    var showLogDialog by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    var selectedExercise by remember { mutableStateOf("Squats") }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                viewModel.analyzeFormPhoto(bmp, selectedExercise)
            } catch (e: Exception) {
                Log.e("FitnessScreen", "Failed to decode photo", e)
            }
        }
    }

    val workoutPlans = mapOf(
        "HOME" to listOf("Push-ups (4x15)", "Bodyweight Squats (4x20)", "Plank Hold (3x60s)", "Inverted Rows / Pike Push-ups (3x12)"),
        "GYM" to listOf("Barbell Bench Press (4x8)", "Lat Pulldown (4x10)", "Romanian Deadlift (3x10)", "Dumbbell Shoulder Press (3x10)"),
        "STRENGTH" to listOf("Back Squat Progressive Overload (5x5)", "Deadlift (3x5)", "Overhead Press (5x5)", "Weighted Pull-ups (4x6)")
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
                Text("Fitness & Pose Cam", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Workouts • Progressive Overload • Pose AI • Health", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { showLogDialog = true }) {
                Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Log Workout")
            }
        }

        Spacer(Modifier.height(8.dp))
        TabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Train & Health") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Pose Cam") })
            Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Form Photo AI") })
        }

        Spacer(Modifier.height(10.dp))

        when (activeTab) {
            0 -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Water, Sleep, Nutrition Health Trackers
                    item {
                        GlassBentoCard(accentColor = accents.cyan) {
                            Text("Daily Health Trackers", style = MaterialTheme.typography.titleSmall, color = accents.cyan)
                            Spacer(Modifier.height(8.dp))
                            val waterMl = health?.waterMl ?: 0
                            val sleepHrs = health?.sleepHours ?: 0.0
                            val cals = health?.calories ?: 0
                            Text("Water: ${waterMl} ml / 2500 ml • Sleep: ${sleepHrs}h • Nutrition: $cals kcal")
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(onClick = { viewModel.updateHealth(waterDeltaMl = 250) }) {
                                    Text("+250ml Water")
                                }
                                FilledTonalButton(onClick = { viewModel.updateHealth(sleepHours = 7.5) }) {
                                    Text("Log 7.5h Sleep")
                                }
                                FilledTonalButton(onClick = { viewModel.updateHealth(caloriesDelta = 500) }) {
                                    Text("+500 kcal")
                                }
                            }
                        }
                    }

                    // Workout Plan Selector
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("HOME", "GYM", "STRENGTH")) { plan ->
                                FilterChip(
                                    selected = selectedPlan == plan,
                                    onClick = { selectedPlan = plan },
                                    label = { Text("$plan Plan") }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        GlassBentoCard(accentColor = accents.coral) {
                            Text("$selectedPlan Workout Blueprint (Progressive Overload)", style = MaterialTheme.typography.titleSmall, color = accents.coral)
                            Spacer(Modifier.height(4.dp))
                            workoutPlans[selectedPlan].orEmpty().forEach { ex ->
                                Text("• $ex", style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { showLogDialog = true }) {
                                Text("Log Overload Set")
                            }
                        }
                    }

                    item {
                        Text("Exercise Progress (${workouts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    items(workouts, key = { it.id }) { w ->
                        GlassBentoCard(accentColor = accents.coral) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(w.exerciseName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${w.planType} • ${w.sets}x${w.reps} @ ${w.weightKg}kg • Posture ${w.postureScore}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text("${w.calories} kcal", style = MaterialTheme.typography.labelLarge, color = accents.coral)
                            }
                        }
                    }
                }
            }
            1 -> {
                if (!hasCameraPermission) {
                    GlassBentoCard(accentColor = accents.coral) {
                        Icon(Icons.Rounded.CameraAlt, null, tint = accents.coral, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Camera Permission Required", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Upgrading Self uses on-device ML Kit Pose Detection solely while this screen is open to count your reps and evaluate posture alignment. Nothing is recorded or uploaded.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }) {
                            Text("Enable Camera for Pose Tracking")
                        }
                    }
                } else {
                    PoseCameraWorkoutPane(
                        onSaveSession = { exercise, reps, postureScore ->
                            viewModel.logWorkout("CAMERA_POSE", exercise, 1, reps, 0.0, postureScore)
                            activeTab = 0
                        }
                    )
                }
            }
            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        GlassBentoCard(accentColor = accents.coral) {
                            Text("Progress Photos & Fitness AI Form Check", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Pick a workout form or progress photo using the privacy-safe Android Photo Picker (no broad storage permission needed) for Gemini multimodal posture feedback.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = selectedExercise,
                                onValueChange = { selectedExercise = it },
                                label = { Text("Exercise / Posture Focus") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Select Photo for AI Form Review")
                            }
                        }
                    }
                    item {
                        AiFeedbackCard(
                            title = "Fitness AI Posture & Form Analysis",
                            state = fitnessAiState
                        )
                    }
                }
            }
        }
    }

    if (showLogDialog) {
        var exercise by remember { mutableStateOf("Bench Press") }
        var setsStr by remember { mutableStateOf("4") }
        var repsStr by remember { mutableStateOf("10") }
        var weightStr by remember { mutableStateOf("40.0") }
        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            title = { Text("Log Progressive Overload") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = exercise, onValueChange = { exercise = it }, label = { Text("Exercise") })
                    OutlinedTextField(value = setsStr, onValueChange = { setsStr = it }, label = { Text("Sets") })
                    OutlinedTextField(value = repsStr, onValueChange = { repsStr = it }, label = { Text("Reps") })
                    OutlinedTextField(value = weightStr, onValueChange = { weightStr = it }, label = { Text("Weight (kg)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.logWorkout(
                        selectedPlan,
                        exercise,
                        setsStr.toIntOrNull() ?: 3,
                        repsStr.toIntOrNull() ?: 10,
                        weightStr.toDoubleOrNull() ?: 0.0,
                        90
                    )
                    showLogDialog = false
                }) { Text("Save Set") }
            },
            dismissButton = { TextButton(onClick = { showLogDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun PoseCameraWorkoutPane(
    onSaveSession: (exercise: String, reps: Int, postureScore: Int) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accents = LocalLifeOsAccents.current

    var exercise by remember { mutableStateOf("Squats") }
    var reps by remember { mutableIntStateOf(0) }
    var stage by remember { mutableStateOf("UP") }
    var postureCue by remember { mutableStateOf("Align body in frame") }
    var postureScore by remember { mutableIntStateOf(88) }

    val executor = remember { Executors.newSingleThreadExecutor() }
    val poseDetector = remember {
        PoseDetection.getClient(
            PoseDetectorOptions.Builder()
                .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
                .build()
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            poseDetector.close()
            executor.shutdown()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Squats", "Push-ups", "Shoulder Press").forEach { ex ->
                FilterChip(
                    selected = exercise == ex,
                    onClick = {
                        exercise = ex
                        reps = 0
                        stage = "UP"
                    },
                    label = { Text(ex) }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .clip(RoundedCornerShape(20.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        try {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                            analysis.setAnalyzer(executor) { imageProxy ->
                                val mediaImage = imageProxy.image
                                if (mediaImage != null) {
                                    val input = InputImage.fromMediaImage(
                                        mediaImage,
                                        imageProxy.imageInfo.rotationDegrees
                                    )
                                    poseDetector.process(input)
                                        .addOnSuccessListener { pose ->
                                            val hip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
                                            val knee = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE)
                                            val ankle = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE)
                                            val shoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
                                            val elbow = pose.getPoseLandmark(PoseLandmark.LEFT_ELBOW)
                                            val wrist = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST)

                                            if (exercise == "Squats" && hip != null && knee != null && ankle != null) {
                                                val angle = calculateAngle(hip, knee, ankle)
                                                if (angle < 105.0 && stage == "UP") {
                                                    stage = "DOWN"
                                                    postureCue = "Good depth! Drive through heels."
                                                    postureScore = 94
                                                } else if (angle > 158.0 && stage == "DOWN") {
                                                    stage = "UP"
                                                    reps++
                                                    postureCue = "Rep $reps locked out cleanly!"
                                                }
                                            } else if (shoulder != null && elbow != null && wrist != null) {
                                                val armAngle = calculateAngle(shoulder, elbow, wrist)
                                                if (armAngle < 95.0 && stage == "UP") {
                                                    stage = "DOWN"
                                                    postureCue = "Control eccentric phase!"
                                                    postureScore = 91
                                                } else if (armAngle > 155.0 && stage == "DOWN") {
                                                    stage = "UP"
                                                    reps++
                                                    postureCue = "Rep $reps complete!"
                                                }
                                            }
                                        }
                                        .addOnCompleteListener { imageProxy.close() }
                                } else {
                                    imageProxy.close()
                                }
                            }
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_FRONT_CAMERA,
                                preview,
                                analysis
                            )
                        } catch (e: Exception) {
                            Log.e("PoseCam", "Camera bind failed", e)
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        GlassBentoCard(accentColor = accents.coral) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Reps: $reps • Posture: $postureScore%", style = MaterialTheme.typography.titleLarge, color = accents.coral)
                    Text(postureCue, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = { onSaveSession(exercise, reps.coerceAtLeast(1), postureScore) }) {
                    Text("Save Session")
                }
            }
        }
    }
}

private fun calculateAngle(first: PoseLandmark, mid: PoseLandmark, last: PoseLandmark): Double {
    val rad = atan2(
        (last.position.y - mid.position.y).toDouble(),
        (last.position.x - mid.position.x).toDouble()
    ) - atan2(
        (first.position.y - mid.position.y).toDouble(),
        (first.position.x - mid.position.x).toDouble()
    )
    var deg = abs(Math.toDegrees(rad))
    if (deg > 180.0) deg = 360.0 - deg
    return deg
}
