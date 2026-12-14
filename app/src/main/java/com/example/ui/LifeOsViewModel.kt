package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.VoiceCoachManager
import com.example.data.LifeOsRepository
import com.example.data.ai.DailyPlanResult
import com.example.data.ai.GeminiAiService
import com.example.data.ai.NextBestActionRecommendation
import com.example.data.local.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "LifeOsViewModel"

sealed interface AiResponseState<out T> {
    data object Idle : AiResponseState<Nothing>
    data object Loading : AiResponseState<Nothing>
    data class Streaming(val partial: String) : AiResponseState<Nothing>
    data class Success<T>(val data: T) : AiResponseState<T>
    data class Error(val message: String) : AiResponseState<Nothing>
}

class LifeOsViewModel(
    private val repository: LifeOsRepository,
    private val prefs: PreferencesStore,
    private val aiService: GeminiAiService,
    private val voiceManager: VoiceCoachManager,
    val currentUserId: String,
    val displayName: String
) : ViewModel() {

    val settings: StateFlow<UserSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

    val pillars: StateFlow<List<PillarEntity>> = repository.observePillars(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val goals: StateFlow<List<GoalEntity>> = repository.observeGoals(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val coachMessages: StateFlow<List<CoachMessageEntity>> = repository.observeCoachMessages(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val voiceReminders: StateFlow<List<VoiceReminderEntity>> = repository.observeVoiceReminders(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _coachStreamState = MutableStateFlow<AiResponseState<String>>(AiResponseState.Idle)
    val coachStreamState: StateFlow<AiResponseState<String>> = _coachStreamState.asStateFlow()

    private val _nextActionState = MutableStateFlow<AiResponseState<NextBestActionRecommendation>>(AiResponseState.Idle)
    val nextActionState: StateFlow<AiResponseState<NextBestActionRecommendation>> = _nextActionState.asStateFlow()

    private val _dailyPlanState = MutableStateFlow<AiResponseState<DailyPlanResult>>(AiResponseState.Idle)
    val dailyPlanState: StateFlow<AiResponseState<DailyPlanResult>> = _dailyPlanState.asStateFlow()

    private val _voiceScriptState = MutableStateFlow<AiResponseState<String>>(AiResponseState.Idle)
    val voiceScriptState: StateFlow<AiResponseState<String>> = _voiceScriptState.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val currentSettings = repository.settingsFlow.first()
            repository.initializeUserWorkspace(currentUserId, displayName, currentSettings)
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun syncNow() {
        viewModelScope.launch {
            val current = settings.value
            val res = repository.syncAllNow(currentUserId, displayName, current)
            _syncMessage.value = if (res.isSuccess) {
                "Cloud sync complete (${res.getOrDefault(0)} records verified)."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Cloud sync queued offline."
            }
        }
    }

    fun addGoal(title: String, pillarKey: LifePillarKey, cadence: String, targetValue: Double, xpReward: Int) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val goal = GoalEntity(
                id = UUID.randomUUID().toString(),
                userId = currentUserId,
                pillarKey = pillarKey.key,
                title = title.trim().take(160),
                cadence = cadence,
                targetValue = targetValue.coerceAtLeast(1.0),
                currentValue = 0.0,
                xpReward = xpReward.coerceIn(10, 500),
                completed = false
            )
            repository.addOrUpdateGoal(goal)
        }
    }

    fun toggleGoal(goal: GoalEntity) {
        viewModelScope.launch {
            repository.toggleGoalCompleted(goal)
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteGoal(currentUserId, goalId)
        }
    }

    fun boostPillarQuick(pillarKey: LifePillarKey, xpDelta: Int, note: String) {
        viewModelScope.launch {
            repository.awardPillarXp(currentUserId, pillarKey, xpDelta, 0.15, note)
        }
    }

    fun sendCoachMessage(prompt: String, speakReply: Boolean = false) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val currentSettings = settings.value
            val userMsg = CoachMessageEntity(
                id = UUID.randomUUID().toString(),
                userId = currentUserId,
                role = "USER",
                content = clean,
                personality = currentSettings.coachPersonality.wireName
            )
            repository.saveCoachMessage(userMsg)
            _coachStreamState.value = AiResponseState.Loading

            try {
                val snapshot = repository.buildLifeSnapshot(currentUserId)
                val history = coachMessages.value.map { it.role to it.content }
                var latest = ""
                aiService.streamCoachReply(
                    userMessage = clean,
                    historyPairs = history,
                    personality = currentSettings.coachPersonality,
                    roastMode = currentSettings.roastMode,
                    language = currentSettings.language,
                    lifeSnapshot = snapshot
                ).collect { accumulated ->
                    latest = accumulated
                    _coachStreamState.value = AiResponseState.Streaming(accumulated)
                }
                if (latest.isNotBlank()) {
                    val modelMsg = CoachMessageEntity(
                        id = UUID.randomUUID().toString(),
                        userId = currentUserId,
                        role = "MODEL",
                        content = latest,
                        personality = currentSettings.coachPersonality.wireName
                    )
                    repository.saveCoachMessage(modelMsg)
                    _coachStreamState.value = AiResponseState.Success(latest)
                    if (speakReply) {
                        voiceManager.speak(latest, currentSettings.coachPersonality, currentSettings.language)
                    }
                } else {
                    _coachStreamState.value = AiResponseState.Error("AI Coach returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Coach stream timed out", e)
                _coachStreamState.value = AiResponseState.Error("AI Coach timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coach stream failed", e)
                _coachStreamState.value = AiResponseState.Error(e.localizedMessage ?: "AI Coach request failed.")
            }
        }
    }

    fun clearCoachHistory() {
        viewModelScope.launch {
            repository.clearCoachHistory(currentUserId)
            _coachStreamState.value = AiResponseState.Idle
        }
    }

    fun refreshNextBestAction() {
        viewModelScope.launch {
            _nextActionState.value = AiResponseState.Loading
            try {
                val snapshot = repository.buildLifeSnapshot(currentUserId)
                val rec = aiService.generateNextBestAction(snapshot, settings.value.language)
                _nextActionState.value = AiResponseState.Success(rec)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Next Best Action timed out", e)
                _nextActionState.value = AiResponseState.Error("Recommendation timed out. Tap to retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Next Best Action failed", e)
                _nextActionState.value = AiResponseState.Error(e.localizedMessage ?: "Failed to compute Next Best Action.")
            }
        }
    }

    fun buildDailyPlan(addAsGoals: Boolean = false) {
        viewModelScope.launch {
            _dailyPlanState.value = AiResponseState.Loading
            try {
                val snapshot = repository.buildLifeSnapshot(currentUserId)
                val current = settings.value
                val plan = aiService.generateDailyPlan(snapshot, current.coachPersonality, current.language)
                _dailyPlanState.value = AiResponseState.Success(plan)
                if (addAsGoals) {
                    plan.tasks.forEach { task ->
                        addGoal(
                            title = "${task.title} (${task.durationMinutes}m)",
                            pillarKey = LifePillarKey.fromKey(task.pillarKey),
                            cadence = "DAILY",
                            targetValue = task.durationMinutes.toDouble(),
                            xpReward = 40
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Daily plan timed out", e)
                _dailyPlanState.value = AiResponseState.Error("Daily plan generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Daily plan failed", e)
                _dailyPlanState.value = AiResponseState.Error(e.localizedMessage ?: "Failed to build daily plan.")
            }
        }
    }

    fun playVoiceMotivation(reminderType: String, customTitle: String) {
        viewModelScope.launch {
            _voiceScriptState.value = AiResponseState.Loading
            try {
                val current = settings.value
                val snapshot = repository.buildLifeSnapshot(currentUserId)
                val prompt = "Write a 2-sentence spoken voice reminder for '$customTitle' ($reminderType). Context: $snapshot"
                val script = aiService.generateQuickCoaching(
                    prompt = prompt,
                    personality = current.coachPersonality,
                    roastMode = current.roastMode,
                    language = current.language
                )
                _voiceScriptState.value = AiResponseState.Success(script)
                voiceManager.speak(script, current.coachPersonality, current.language)
                voiceManager.scheduleReminderNotification(reminderType, customTitle, script, delayMinutes = 0L)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Voice script timed out", e)
                _voiceScriptState.value = AiResponseState.Error("Voice reminder timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice script failed", e)
                _voiceScriptState.value = AiResponseState.Error(e.localizedMessage ?: "Failed to generate voice reminder.")
            }
        }
    }

    fun stopVoice() {
        voiceManager.stop()
    }

    fun toggleVoiceReminder(reminder: VoiceReminderEntity) {
        viewModelScope.launch {
            val updated = reminder.copy(enabled = !reminder.enabled)
            repository.saveVoiceReminder(updated)
            if (updated.enabled) {
                voiceManager.scheduleReminderNotification(
                    updated.reminderType,
                    updated.title,
                    "Scheduled reminder active for ${updated.hourOfDay}:${updated.minute.toString().padStart(2, '0')}",
                    delayMinutes = 1L
                )
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefs.setLanguage(language) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { prefs.setDarkTheme(enabled) }
    }

    fun setCoachPersonality(personality: CoachPersonality) {
        viewModelScope.launch { prefs.setCoachPersonality(personality) }
    }

    fun setRoastMode(enabled: Boolean) {
        viewModelScope.launch { prefs.setRoastMode(enabled) }
    }

    fun setDeenEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setDeenEnabled(enabled) }
    }

    fun setUnlockDelay(seconds: Int) {
        viewModelScope.launch { prefs.setUnlockDelaySeconds(seconds) }
    }

    fun setFocusDnd(enabled: Boolean) {
        viewModelScope.launch { prefs.setFocusDndEnabled(enabled) }
    }
}
