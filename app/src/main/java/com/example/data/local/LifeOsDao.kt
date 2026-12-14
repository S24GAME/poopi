package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LifeOsDao {
    // Pillars
    @Query("SELECT * FROM pillars WHERE userId = :userId")
    fun observePillars(userId: String): Flow<List<PillarEntity>>

    @Query("SELECT * FROM pillars WHERE userId = :userId")
    suspend fun getPillarsOnce(userId: String): List<PillarEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPillar(pillar: PillarEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPillars(pillars: List<PillarEntity>)

    // Goals
    @Query("SELECT * FROM goals WHERE userId = :userId ORDER BY completed ASC, updatedAtMs DESC")
    fun observeGoals(userId: String): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE userId = :userId")
    suspend fun getGoalsOnce(userId: String): List<GoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id AND userId = :userId")
    suspend fun deleteGoal(id: String, userId: String)

    // Learning
    @Query("SELECT * FROM learning_items WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeLearning(userId: String): Flow<List<LearningEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLearning(item: LearningEntity)

    @Query("DELETE FROM learning_items WHERE id = :id AND userId = :userId")
    suspend fun deleteLearning(id: String, userId: String)

    // Flashcards
    @Query("SELECT * FROM flashcards WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeFlashcards(userId: String): Flow<List<FlashcardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcards(cards: List<FlashcardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcard(card: FlashcardEntity)

    // Career
    @Query("SELECT * FROM career_items WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeCareer(userId: String): Flow<List<CareerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCareer(item: CareerEntity)

    @Query("DELETE FROM career_items WHERE id = :id AND userId = :userId")
    suspend fun deleteCareer(id: String, userId: String)

    // Finance
    @Query("SELECT * FROM finance_entries WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeFinance(userId: String): Flow<List<FinanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFinance(entry: FinanceEntity)

    @Query("DELETE FROM finance_entries WHERE id = :id AND userId = :userId")
    suspend fun deleteFinance(id: String, userId: String)

    // Workouts
    @Query("SELECT * FROM workouts WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeWorkouts(userId: String): Flow<List<WorkoutEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkout(workout: WorkoutEntity)

    // Health Metrics
    @Query("SELECT * FROM health_metrics WHERE userId = :userId AND dateKey = :dateKey LIMIT 1")
    fun observeHealthForDay(userId: String, dateKey: String): Flow<HealthMetricEntity?>

    @Query("SELECT * FROM health_metrics WHERE userId = :userId ORDER BY dateKey DESC LIMIT 30")
    fun observeRecentHealth(userId: String): Flow<List<HealthMetricEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHealth(metric: HealthMetricEntity)

    // Deen
    @Query("SELECT * FROM deen_days WHERE userId = :userId AND dateKey = :dateKey LIMIT 1")
    fun observeDeenForDay(userId: String, dateKey: String): Flow<DeenDayEntity?>

    @Query("SELECT * FROM deen_days WHERE userId = :userId ORDER BY dateKey DESC LIMIT 30")
    fun observeRecentDeen(userId: String): Flow<List<DeenDayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeen(day: DeenDayEntity)

    // Coach Messages
    @Query("SELECT * FROM coach_messages WHERE userId = :userId ORDER BY createdAtMs ASC")
    fun observeCoachMessages(userId: String): Flow<List<CoachMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCoachMessage(message: CoachMessageEntity)

    @Query("DELETE FROM coach_messages WHERE userId = :userId")
    suspend fun clearCoachMessages(userId: String)

    // Focus Sessions
    @Query("SELECT * FROM focus_sessions WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeFocusSessions(userId: String): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFocusSession(session: FocusSessionEntity)

    // App Limits
    @Query("SELECT * FROM app_limits WHERE userId = :userId ORDER BY appLabel ASC")
    fun observeAppLimits(userId: String): Flow<List<AppLimitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppLimit(limit: AppLimitEntity)

    @Query("DELETE FROM app_limits WHERE id = :id AND userId = :userId")
    suspend fun deleteAppLimit(id: String, userId: String)

    // Safety Contacts
    @Query("SELECT * FROM safety_contacts WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeSafetyContacts(userId: String): Flow<List<SafetyContactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSafetyContact(contact: SafetyContactEntity)

    @Query("DELETE FROM safety_contacts WHERE id = :id AND userId = :userId")
    suspend fun deleteSafetyContact(id: String, userId: String)

    // Voice Reminders
    @Query("SELECT * FROM voice_reminders WHERE userId = :userId ORDER BY hourOfDay ASC, minute ASC")
    fun observeVoiceReminders(userId: String): Flow<List<VoiceReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVoiceReminder(reminder: VoiceReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVoiceReminders(reminders: List<VoiceReminderEntity>)
}
