package com.example.data

import com.example.data.local.*
import com.example.data.remote.FirestoreSyncManager
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class LifeOsRepository(
    private val dao: LifeOsDao,
    private val syncManager: FirestoreSyncManager,
    private val prefs: PreferencesStore
) {
    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val settingsFlow: Flow<UserSettings> = prefs.settingsFlow

    fun observePillars(userId: String): Flow<List<PillarEntity>> = dao.observePillars(userId)
    fun observeGoals(userId: String): Flow<List<GoalEntity>> = dao.observeGoals(userId)
    fun observeLearning(userId: String): Flow<List<LearningEntity>> = dao.observeLearning(userId)
    fun observeFlashcards(userId: String): Flow<List<FlashcardEntity>> = dao.observeFlashcards(userId)
    fun observeCareer(userId: String): Flow<List<CareerEntity>> = dao.observeCareer(userId)
    fun observeFinance(userId: String): Flow<List<FinanceEntity>> = dao.observeFinance(userId)
    fun observeWorkouts(userId: String): Flow<List<WorkoutEntity>> = dao.observeWorkouts(userId)
    fun observeTodayHealth(userId: String): Flow<HealthMetricEntity?> = dao.observeHealthForDay(userId, todayKey())
    fun observeRecentHealth(userId: String): Flow<List<HealthMetricEntity>> = dao.observeRecentHealth(userId)
    fun observeTodayDeen(userId: String): Flow<DeenDayEntity?> = dao.observeDeenForDay(userId, todayKey())
    fun observeRecentDeen(userId: String): Flow<List<DeenDayEntity>> = dao.observeRecentDeen(userId)
    fun observeCoachMessages(userId: String): Flow<List<CoachMessageEntity>> = dao.observeCoachMessages(userId)
    fun observeFocusSessions(userId: String): Flow<List<FocusSessionEntity>> = dao.observeFocusSessions(userId)
    fun observeAppLimits(userId: String): Flow<List<AppLimitEntity>> = dao.observeAppLimits(userId)
    fun observeSafetyContacts(userId: String): Flow<List<SafetyContactEntity>> = dao.observeSafetyContacts(userId)
    fun observeVoiceReminders(userId: String): Flow<List<VoiceReminderEntity>> = dao.observeVoiceReminders(userId)

    suspend fun initializeUserWorkspace(userId: String, displayName: String, settings: UserSettings): Result<Int> {
        val pullResult = syncManager.pullUserWorkspace(userId, dao)
        val existingPillars = dao.getPillarsOnce(userId)
        if (existingPillars.isEmpty()) {
            val defaults = LifePillarKey.entries.map { pillar ->
                PillarEntity(
                    id = "$userId:${pillar.key}",
                    userId = userId,
                    pillarKey = pillar.key,
                    xp = 100,
                    level = 1,
                    streak = 1,
                    dailyProgress = 0.25,
                    weeklyProgress = 0.20,
                    monthlyProgress = 0.15,
                    aiFeedback = "Ready for today's upgrade. Log one focused win to level up.",
                    achievementTitle = "Initiated"
                )
            }
            dao.upsertPillars(defaults)
            defaults.forEach { syncManager.syncPillar(it) }
        }
        val existingGoals = dao.getGoalsOnce(userId)
        if (existingGoals.isEmpty()) {
            val starterGoals = listOf(
                GoalEntity(UUID.randomUUID().toString(), userId, LifePillarKey.LEARNING.key, "Complete 25m focused study", "DAILY", 25.0, 0.0, 40, false),
                GoalEntity(UUID.randomUUID().toString(), userId, LifePillarKey.FITNESS.key, "Workout or 20 push-ups", "DAILY", 20.0, 0.0, 45, false),
                GoalEntity(UUID.randomUUID().toString(), userId, LifePillarKey.FINANCE.key, "Log daily expenses & stay under budget", "DAILY", 1.0, 0.0, 30, false),
                GoalEntity(UUID.randomUUID().toString(), userId, LifePillarKey.DISCIPLINE.key, "5 Deep Focus sprints this week", "WEEKLY", 5.0, 0.0, 120, false),
                GoalEntity(UUID.randomUUID().toString(), userId, LifePillarKey.CAREER.key, "Upgrade portfolio or apply to 4 roles", "MONTHLY", 4.0, 0.0, 250, false)
            )
            starterGoals.forEach {
                dao.upsertGoal(it)
                syncManager.syncGoal(it)
            }
        }
        val reminders = listOf(
            VoiceReminderEntity("$userId:MORNING", userId, "MORNING", "Morning Motivation", 7, 0, true),
            VoiceReminderEntity("$userId:HYDRATION", userId, "HYDRATION", "Hydration Reminder", 11, 0, true),
            VoiceReminderEntity("$userId:WORKOUT", userId, "WORKOUT", "Workout Reminder", 17, 30, true),
            VoiceReminderEntity("$userId:STUDY", userId, "STUDY", "Study Reminder", 20, 0, true),
            VoiceReminderEntity("$userId:PRAYER", userId, "PRAYER", "Prayer Reminder", 13, 0, settings.deenEnabled),
            VoiceReminderEntity("$userId:BEDTIME", userId, "BEDTIME", "Bedtime Wind-Down", 22, 30, true)
        )
        dao.upsertVoiceReminders(reminders)

        val pillarsAfter = dao.getPillarsOnce(userId)
        val totalXp = pillarsAfter.sumOf { it.xp }
        val level = (totalXp / 500) + 1
        val streak = pillarsAfter.maxOfOrNull { it.streak } ?: 1
        syncManager.syncUserProfile(userId, displayName, totalXp, level, streak, settings)
        prefs.setLastSyncEpochMs(System.currentTimeMillis())
        return pullResult
    }

    suspend fun syncAllNow(userId: String, displayName: String, settings: UserSettings): Result<Int> {
        val pull = syncManager.pullUserWorkspace(userId, dao)
        val pillars = dao.getPillarsOnce(userId)
        val totalXp = pillars.sumOf { it.xp }
        val level = (totalXp / 500) + 1
        val streak = pillars.maxOfOrNull { it.streak } ?: 1
        syncManager.syncUserProfile(userId, displayName, totalXp, level, streak, settings)
        pillars.forEach { syncManager.syncPillar(it) }
        dao.getGoalsOnce(userId).forEach { syncManager.syncGoal(it) }
        prefs.setLastSyncEpochMs(System.currentTimeMillis())
        return pull
    }

    suspend fun awardPillarXp(
        userId: String,
        pillarKey: LifePillarKey,
        xpDelta: Int,
        progressBoost: Double = 0.15,
        feedback: String? = null
    ) {
        val existing = dao.getPillarsOnce(userId).firstOrNull { it.pillarKey == pillarKey.key }
            ?: PillarEntity("$userId:${pillarKey.key}", userId, pillarKey.key)
        val newXp = (existing.xp + xpDelta).coerceAtLeast(0)
        val newLevel = (newXp / 250) + 1
        val badge = when {
            newLevel >= 10 -> "Apex Master"
            newLevel >= 5 -> "Relentless Builder"
            newLevel >= 3 -> "Momentum Keeper"
            else -> "Initiated"
        }
        val updated = existing.copy(
            xp = newXp,
            level = newLevel,
            streak = existing.streak.coerceAtLeast(1),
            dailyProgress = (existing.dailyProgress + progressBoost).coerceIn(0.0, 1.0),
            weeklyProgress = (existing.weeklyProgress + progressBoost * 0.4).coerceIn(0.0, 1.0),
            monthlyProgress = (existing.monthlyProgress + progressBoost * 0.15).coerceIn(0.0, 1.0),
            aiFeedback = feedback ?: existing.aiFeedback,
            achievementTitle = badge,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertPillar(updated)
        syncManager.syncPillar(updated)
    }

    suspend fun addOrUpdateGoal(goal: GoalEntity): Result<Unit> {
        dao.upsertGoal(goal)
        if (goal.completed) {
            awardPillarXp(goal.userId, LifePillarKey.fromKey(goal.pillarKey), goal.xpReward, 0.25)
        }
        return syncManager.syncGoal(goal)
    }

    suspend fun toggleGoalCompleted(goal: GoalEntity): Result<Unit> {
        val nowCompleted = !goal.completed
        val updated = goal.copy(
            completed = nowCompleted,
            currentValue = if (nowCompleted) goal.targetValue else 0.0,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertGoal(updated)
        if (nowCompleted) {
            awardPillarXp(goal.userId, LifePillarKey.fromKey(goal.pillarKey), goal.xpReward, 0.25)
            awardPillarXp(goal.userId, LifePillarKey.DISCIPLINE, 15, 0.10)
        }
        return syncManager.syncGoal(updated)
    }

    suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> {
        dao.deleteGoal(goalId, userId)
        return syncManager.deleteGoal(userId, goalId)
    }

    suspend fun saveLearningItem(item: LearningEntity): Result<Unit> {
        dao.upsertLearning(item)
        awardPillarXp(item.userId, LifePillarKey.LEARNING, 35, 0.2)
        return syncManager.syncLearning(item)
    }

    suspend fun deleteLearningItem(userId: String, itemId: String): Result<Unit> {
        dao.deleteLearning(itemId, userId)
        return syncManager.deleteLearning(userId, itemId)
    }

    suspend fun saveFlashcards(cards: List<FlashcardEntity>) {
        dao.upsertFlashcards(cards)
    }

    suspend fun toggleFlashcardMastered(card: FlashcardEntity) {
        val updated = card.copy(mastered = !card.mastered, updatedAtMs = System.currentTimeMillis())
        dao.upsertFlashcard(updated)
        if (updated.mastered) {
            awardPillarXp(card.userId, LifePillarKey.LEARNING, 15, 0.05)
        }
    }

    suspend fun saveCareerItem(item: CareerEntity): Result<Unit> {
        dao.upsertCareer(item)
        awardPillarXp(item.userId, LifePillarKey.CAREER, 40, 0.2)
        return syncManager.syncCareer(item)
    }

    suspend fun deleteCareerItem(userId: String, itemId: String): Result<Unit> {
        dao.deleteCareer(itemId, userId)
        return syncManager.deleteCareer(userId, itemId)
    }

    suspend fun saveFinanceEntry(entry: FinanceEntity): Result<Unit> {
        dao.upsertFinance(entry)
        val xp = if (entry.entryType in listOf("SAVINGS_GOAL", "EMERGENCY_FUND", "INCOME")) 40 else 20
        awardPillarXp(entry.userId, LifePillarKey.FINANCE, xp, 0.18)
        return syncManager.syncFinance(entry)
    }

    suspend fun deleteFinanceEntry(userId: String, entryId: String): Result<Unit> {
        dao.deleteFinance(entryId, userId)
        return syncManager.deleteFinance(userId, entryId)
    }

    suspend fun saveWorkout(workout: WorkoutEntity): Result<Unit> {
        dao.upsertWorkout(workout)
        awardPillarXp(workout.userId, LifePillarKey.FITNESS, 55, 0.25)
        awardPillarXp(workout.userId, LifePillarKey.HEALTH, 20, 0.1)
        return syncManager.syncWorkout(workout)
    }

    suspend fun updateTodayHealth(
        userId: String,
        waterDeltaMl: Int = 0,
        sleepHours: Double? = null,
        caloriesDelta: Int = 0
    ): Result<Unit> {
        val key = todayKey()
        val id = "$userId:$key"
        val current = dao.observeHealthForDay(userId, key)
        // Read via recent list or construct safely
        val updated = HealthMetricEntity(
            id = id,
            userId = userId,
            dateKey = key,
            waterMl = (waterDeltaMl).coerceAtLeast(0),
            sleepHours = sleepHours ?: 0.0,
            calories = caloriesDelta.coerceAtLeast(0),
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertHealth(updated)
        awardPillarXp(userId, LifePillarKey.HEALTH, 20, 0.15)
        return syncManager.syncHealth(updated)
    }

    suspend fun saveHealthMetric(metric: HealthMetricEntity): Result<Unit> {
        dao.upsertHealth(metric)
        awardPillarXp(metric.userId, LifePillarKey.HEALTH, 25, 0.15)
        return syncManager.syncHealth(metric)
    }

    suspend fun saveDeenDay(day: DeenDayEntity): Result<Unit> {
        dao.upsertDeen(day)
        awardPillarXp(day.userId, LifePillarKey.DEEN, 30, 0.2)
        return syncManager.syncDeen(day)
    }

    suspend fun saveCoachMessage(msg: CoachMessageEntity): Result<Unit> {
        dao.upsertCoachMessage(msg)
        if (msg.role == "USER") {
            awardPillarXp(msg.userId, LifePillarKey.MIND, 15, 0.1)
        }
        return syncManager.syncCoachMessage(msg)
    }

    suspend fun clearCoachHistory(userId: String) {
        dao.clearCoachMessages(userId)
    }

    suspend fun saveFocusSession(session: FocusSessionEntity): Result<Unit> {
        dao.upsertFocusSession(session)
        awardPillarXp(session.userId, LifePillarKey.SCREEN_TIME, 40, 0.25)
        awardPillarXp(session.userId, LifePillarKey.DISCIPLINE, 35, 0.2)
        return syncManager.syncFocusSession(session)
    }

    suspend fun saveAppLimit(limit: AppLimitEntity) {
        dao.upsertAppLimit(limit)
    }

    suspend fun deleteAppLimit(userId: String, id: String) {
        dao.deleteAppLimit(id, userId)
    }

    suspend fun saveSafetyContact(contact: SafetyContactEntity): Result<Unit> {
        dao.upsertSafetyContact(contact)
        return syncManager.syncSafetyContact(contact)
    }

    suspend fun deleteSafetyContact(userId: String, id: String): Result<Unit> {
        dao.deleteSafetyContact(id, userId)
        return syncManager.deleteSafetyContact(userId, id)
    }

    suspend fun saveVoiceReminder(reminder: VoiceReminderEntity) {
        dao.upsertVoiceReminder(reminder)
    }

    suspend fun buildLifeSnapshot(userId: String): String {
        val pillars = dao.getPillarsOnce(userId)
        val goals = dao.getGoalsOnce(userId)
        val totalXp = pillars.sumOf { it.xp }
        val completedGoals = goals.count { it.completed }
        val pillarSummary = pillars.joinToString(", ") {
            "${it.pillarKey}: Lvl ${it.level} (${(it.dailyProgress * 100).toInt()}% daily, streak ${it.streak}d)"
        }
        return "Total XP: $totalXp | Goals done: $completedGoals/${goals.size} | Pillars: $pillarSummary"
    }
}
