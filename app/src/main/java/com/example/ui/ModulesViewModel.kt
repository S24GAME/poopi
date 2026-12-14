package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LifeOsRepository
import com.example.data.ai.GeminiAiService
import com.example.data.ai.LearningPackResult
import com.example.data.local.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "ModulesViewModel"

class ModulesViewModel(
    private val repository: LifeOsRepository,
    private val aiService: GeminiAiService,
    val currentUserId: String
) : ViewModel() {

    val settings: StateFlow<UserSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

    val learningItems: StateFlow<List<LearningEntity>> = repository.observeLearning(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val flashcards: StateFlow<List<FlashcardEntity>> = repository.observeFlashcards(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val careerItems: StateFlow<List<CareerEntity>> = repository.observeCareer(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val financeEntries: StateFlow<List<FinanceEntity>> = repository.observeFinance(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val workouts: StateFlow<List<WorkoutEntity>> = repository.observeWorkouts(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val todayHealth: StateFlow<HealthMetricEntity?> = repository.observeTodayHealth(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val recentHealth: StateFlow<List<HealthMetricEntity>> = repository.observeRecentHealth(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val todayDeen: StateFlow<DeenDayEntity?> = repository.observeTodayDeen(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val recentDeen: StateFlow<List<DeenDayEntity>> = repository.observeRecentDeen(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val focusSessions: StateFlow<List<FocusSessionEntity>> = repository.observeFocusSessions(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val appLimits: StateFlow<List<AppLimitEntity>> = repository.observeAppLimits(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val safetyContacts: StateFlow<List<SafetyContactEntity>> = repository.observeSafetyContacts(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _learningPackState = MutableStateFlow<AiResponseState<LearningPackResult>>(AiResponseState.Idle)
    val learningPackState: StateFlow<AiResponseState<LearningPackResult>> = _learningPackState.asStateFlow()

    private val _careerAiState = MutableStateFlow<AiResponseState<String>>(AiResponseState.Idle)
    val careerAiState: StateFlow<AiResponseState<String>> = _careerAiState.asStateFlow()

    private val _financeAiState = MutableStateFlow<AiResponseState<String>>(AiResponseState.Idle)
    val financeAiState: StateFlow<AiResponseState<String>> = _financeAiState.asStateFlow()

    private val _fitnessAiState = MutableStateFlow<AiResponseState<String>>(AiResponseState.Idle)
    val fitnessAiState: StateFlow<AiResponseState<String>> = _fitnessAiState.asStateFlow()

    private val _distractionAiState = MutableStateFlow<AiResponseState<String>>(AiResponseState.Idle)
    val distractionAiState: StateFlow<AiResponseState<String>> = _distractionAiState.asStateFlow()

    // Learning
    fun addLearningItem(category: String, title: String, resourceUrl: String, progressPct: Int, notes: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.saveLearningItem(
                LearningEntity(
                    id = UUID.randomUUID().toString(),
                    userId = currentUserId,
                    category = category,
                    title = title.trim().take(160),
                    resourceUrl = resourceUrl.trim().take(400),
                    progressPct = progressPct.coerceIn(0, 100),
                    notes = notes.trim().take(2000)
                )
            )
        }
    }

    fun updateLearningProgress(item: LearningEntity, newPct: Int) {
        viewModelScope.launch {
            repository.saveLearningItem(item.copy(progressPct = newPct.coerceIn(0, 100), updatedAtMs = System.currentTimeMillis()))
        }
    }

    fun deleteLearning(id: String) {
        viewModelScope.launch { repository.deleteLearningItem(currentUserId, id) }
    }

    fun toggleFlashcard(card: FlashcardEntity) {
        viewModelScope.launch { repository.toggleFlashcardMastered(card) }
    }

    fun generateAiLearningPack(topic: String, category: String) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _learningPackState.value = AiResponseState.Loading
            try {
                val pack = aiService.generateLearningPack(topic.trim(), category, settings.value.language)
                val entities = pack.flashcards.map {
                    FlashcardEntity(
                        id = UUID.randomUUID().toString(),
                        userId = currentUserId,
                        topic = topic.trim(),
                        question = it.question,
                        answer = it.answer
                    )
                }
                repository.saveFlashcards(entities)
                repository.awardPillarXp(currentUserId, LifePillarKey.LEARNING, 30, 0.15)
                _learningPackState.value = AiResponseState.Success(pack)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Learning pack timed out", e)
                _learningPackState.value = AiResponseState.Error("AI Tutor timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Learning pack failed", e)
                _learningPackState.value = AiResponseState.Error(e.localizedMessage ?: "AI Tutor failed.")
            }
        }
    }

    // Career
    fun addCareerItem(entryType: String, title: String, organization: String, status: String, notes: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.saveCareerItem(
                CareerEntity(
                    id = UUID.randomUUID().toString(),
                    userId = currentUserId,
                    entryType = entryType,
                    title = title.trim().take(160),
                    organization = organization.trim().take(160),
                    status = status,
                    notes = notes.trim().take(4000)
                )
            )
        }
    }

    fun deleteCareer(id: String) {
        viewModelScope.launch { repository.deleteCareerItem(currentUserId, id) }
    }

    fun runCareerAiTool(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _careerAiState.value = AiResponseState.Loading
            try {
                val current = settings.value
                val reply = aiService.generateQuickCoaching(
                    prompt = "$prompt\nImportant: recommend only legitimate free learning paths and opportunities. Never promise guaranteed earnings.",
                    personality = current.coachPersonality,
                    roastMode = current.roastMode,
                    language = current.language
                )
                repository.awardPillarXp(currentUserId, LifePillarKey.CAREER, 25, 0.1)
                _careerAiState.value = AiResponseState.Success(reply)
            } catch (e: TimeoutCancellationException) {
                _careerAiState.value = AiResponseState.Error("Career coach timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _careerAiState.value = AiResponseState.Error(e.localizedMessage ?: "Career AI failed.")
            }
        }
    }

    // Finance
    fun addFinanceEntry(entryType: String, category: String, title: String, amount: Double, targetAmount: Double) {
        if (title.isBlank() || amount < 0.0) return
        viewModelScope.launch {
            repository.saveFinanceEntry(
                FinanceEntity(
                    id = UUID.randomUUID().toString(),
                    userId = currentUserId,
                    entryType = entryType,
                    category = category.ifBlank { "General" },
                    title = title.trim().take(160),
                    amount = amount,
                    targetAmount = targetAmount.coerceAtLeast(0.0)
                )
            )
        }
    }

    fun deleteFinance(id: String) {
        viewModelScope.launch { repository.deleteFinanceEntry(currentUserId, id) }
    }

    fun askAiFinanceCoach() {
        viewModelScope.launch {
            _financeAiState.value = AiResponseState.Loading
            try {
                val entries = financeEntries.value
                val income = entries.filter { it.entryType == "INCOME" }.sumOf { it.amount }
                val expense = entries.filter { it.entryType == "EXPENSE" }.sumOf { it.amount }
                val savings = entries.filter { it.entryType in listOf("SAVINGS_GOAL", "EMERGENCY_FUND") }.sumOf { it.amount }
                val assets = entries.filter { it.entryType == "ASSET" }.sumOf { it.amount }
                val liabilities = entries.filter { it.entryType == "LIABILITY" }.sumOf { it.amount }
                val summary = "Income=$income, Expense=$expense, Savings+Emergency=$savings, Assets=$assets, Liabilities=$liabilities, NetWorth=${assets - liabilities}"
                val current = settings.value
                val reply = aiService.generateQuickCoaching(
                    prompt = "Act as an honest AI Finance Coach. Analyze this financial snapshot ($summary) and give 4 concrete actions to boost savings rate, emergency fund, and financial freedom progress.",
                    personality = current.coachPersonality,
                    roastMode = current.roastMode,
                    language = current.language
                )
                _financeAiState.value = AiResponseState.Success(reply)
            } catch (e: TimeoutCancellationException) {
                _financeAiState.value = AiResponseState.Error("Finance Coach timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _financeAiState.value = AiResponseState.Error(e.localizedMessage ?: "Finance Coach failed.")
            }
        }
    }

    // Fitness & Health
    fun logWorkout(planType: String, exerciseName: String, sets: Int, reps: Int, weightKg: Double, postureScore: Int) {
        if (exerciseName.isBlank()) return
        viewModelScope.launch {
            val calories = ((sets * reps * 0.45) + (weightKg * 0.8)).toInt().coerceIn(15, 2500)
            repository.saveWorkout(
                WorkoutEntity(
                    id = UUID.randomUUID().toString(),
                    userId = currentUserId,
                    planType = planType,
                    exerciseName = exerciseName.trim().take(120),
                    sets = sets.coerceIn(1, 50),
                    reps = reps.coerceIn(1, 500),
                    weightKg = weightKg.coerceIn(0.0, 500.0),
                    postureScore = postureScore.coerceIn(0, 100),
                    calories = calories
                )
            )
        }
    }

    fun updateHealth(waterDeltaMl: Int = 0, sleepHours: Double? = null, caloriesDelta: Int = 0) {
        viewModelScope.launch {
            val dateKey = repository.todayKey()
            val cur = todayHealth.value
            val updated = HealthMetricEntity(
                id = "$currentUserId:$dateKey",
                userId = currentUserId,
                dateKey = dateKey,
                waterMl = ((cur?.waterMl ?: 0) + waterDeltaMl).coerceIn(0, 12000),
                sleepHours = sleepHours ?: (cur?.sleepHours ?: 0.0),
                calories = ((cur?.calories ?: 0) + caloriesDelta).coerceIn(0, 10000),
                updatedAtMs = System.currentTimeMillis()
            )
            repository.saveHealthMetric(updated)
        }
    }

    fun analyzeFormPhoto(bitmap: Bitmap, exerciseName: String) {
        viewModelScope.launch {
            _fitnessAiState.value = AiResponseState.Loading
            try {
                val feedback = aiService.analyzeFitnessFormPhoto(bitmap, exerciseName, settings.value.language)
                _fitnessAiState.value = AiResponseState.Success(feedback)
            } catch (e: TimeoutCancellationException) {
                _fitnessAiState.value = AiResponseState.Error("Fitness AI analysis timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _fitnessAiState.value = AiResponseState.Error(e.localizedMessage ?: "Fitness AI failed.")
            }
        }
    }

    // Deen
    fun togglePrayer(bitIndex: Int) {
        viewModelScope.launch {
            val dateKey = repository.todayKey()
            val cur = todayDeen.value ?: DeenDayEntity("$currentUserId:$dateKey", currentUserId, dateKey)
            val newMask = cur.prayersMask xor (1 shl bitIndex)
            repository.saveDeenDay(cur.copy(prayersMask = newMask, updatedAtMs = System.currentTimeMillis()))
        }
    }

    fun addQuranPages(pagesDelta: Int) {
        viewModelScope.launch {
            val dateKey = repository.todayKey()
            val cur = todayDeen.value ?: DeenDayEntity("$currentUserId:$dateKey", currentUserId, dateKey)
            repository.saveDeenDay(
                cur.copy(
                    quranPages = (cur.quranPages + pagesDelta).coerceIn(0, 604),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun incrementTasbih(delta: Int = 1) {
        viewModelScope.launch {
            val dateKey = repository.todayKey()
            val cur = todayDeen.value ?: DeenDayEntity("$currentUserId:$dateKey", currentUserId, dateKey)
            repository.saveDeenDay(
                cur.copy(
                    tasbihCount = (cur.tasbihCount + delta).coerceIn(0, 100000),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun setIslamicGoal(goal: String) {
        viewModelScope.launch {
            val dateKey = repository.todayKey()
            val cur = todayDeen.value ?: DeenDayEntity("$currentUserId:$dateKey", currentUserId, dateKey)
            repository.saveDeenDay(cur.copy(islamicGoal = goal.take(200), updatedAtMs = System.currentTimeMillis()))
        }
    }

    // Screen Control
    fun logFocusSession(durationMinutes: Int, distractionsBlocked: Int, label: String) {
        viewModelScope.launch {
            repository.saveFocusSession(
                FocusSessionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = currentUserId,
                    durationMinutes = durationMinutes.coerceIn(1, 300),
                    distractionsBlocked = distractionsBlocked.coerceAtLeast(0),
                    focusModeLabel = label
                )
            )
        }
    }

    fun saveAppLimit(packageName: String, appLabel: String, limitMinutes: Int, blockInFocus: Boolean) {
        if (appLabel.isBlank()) return
        viewModelScope.launch {
            val cleanPkg = packageName.ifBlank { appLabel.lowercase().replace(" ", "_") }
            repository.saveAppLimit(
                AppLimitEntity(
                    id = "$currentUserId:$cleanPkg",
                    userId = currentUserId,
                    packageName = cleanPkg,
                    appLabel = appLabel.trim(),
                    dailyLimitMinutes = limitMinutes.coerceIn(5, 480),
                    blockedDuringFocus = blockInFocus
                )
            )
        }
    }

    fun deleteAppLimit(id: String) {
        viewModelScope.launch { repository.deleteAppLimit(currentUserId, id) }
    }

    fun analyzeDistractions(usageSummary: String) {
        viewModelScope.launch {
            _distractionAiState.value = AiResponseState.Loading
            try {
                val current = settings.value
                val reply = aiService.generateQuickCoaching(
                    prompt = "Analyze this screen time & focus report and detect distraction loops with 3 practical digital-discipline rules: $usageSummary",
                    personality = current.coachPersonality,
                    roastMode = current.roastMode,
                    language = current.language
                )
                _distractionAiState.value = AiResponseState.Success(reply)
            } catch (e: TimeoutCancellationException) {
                _distractionAiState.value = AiResponseState.Error("Distraction analysis timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _distractionAiState.value = AiResponseState.Error(e.localizedMessage ?: "Distraction analysis failed.")
            }
        }
    }

    // Self Defense Contacts
    fun addSafetyContact(name: String, phone: String, relation: String) {
        if (name.isBlank() || phone.length < 3) return
        viewModelScope.launch {
            repository.saveSafetyContact(
                SafetyContactEntity(
                    id = UUID.randomUUID().toString(),
                    userId = currentUserId,
                    contactName = name.trim().take(80),
                    phoneNumber = phone.trim().take(30),
                    relation = relation.ifBlank { "Trusted" }.take(40)
                )
            )
        }
    }

    fun deleteSafetyContact(id: String) {
        viewModelScope.launch { repository.deleteSafetyContact(currentUserId, id) }
    }
}
