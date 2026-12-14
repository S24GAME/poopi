package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class LifePillarKey(val key: String) {
    MIND("MIND"),
    DISCIPLINE("DISCIPLINE"),
    LEARNING("LEARNING"),
    CAREER("CAREER"),
    FINANCE("FINANCE"),
    FITNESS("FITNESS"),
    HEALTH("HEALTH"),
    DEEN("DEEN"),
    SCREEN_TIME("SCREEN_TIME");

    companion object {
        fun fromKey(raw: String): LifePillarKey =
            entries.firstOrNull { it.key == raw } ?: MIND
    }
}

@Entity(tableName = "pillars")
data class PillarEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val pillarKey: String,
    val xp: Int = 0,
    val level: Int = 1,
    val streak: Int = 0,
    val dailyProgress: Double = 0.0,
    val weeklyProgress: Double = 0.0,
    val monthlyProgress: Double = 0.0,
    val aiFeedback: String = "",
    val achievementTitle: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val pillarKey: String,
    val title: String,
    val cadence: String, // DAILY, WEEKLY, MONTHLY
    val targetValue: Double,
    val currentValue: Double,
    val xpReward: Int,
    val completed: Boolean,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "learning_items")
data class LearningEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val category: String, // Coding, English, Business, AI Skills, Marketing, Reading, Course
    val title: String,
    val resourceUrl: String = "",
    val progressPct: Int = 0,
    val notes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val topic: String,
    val question: String,
    val answer: String,
    val mastered: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "career_items")
data class CareerEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val entryType: String, // RESUME, PORTFOLIO, JOB, INTERNSHIP, SCHOLARSHIP, FREELANCE, SIDE_HUSTLE, BUSINESS_PLAN
    val title: String,
    val organization: String = "",
    val status: String = "ACTIVE",
    val notes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "finance_entries")
data class FinanceEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val entryType: String, // INCOME, EXPENSE, BUDGET, SAVINGS_GOAL, EMERGENCY_FUND, ASSET, LIABILITY
    val category: String,
    val title: String,
    val amount: Double,
    val targetAmount: Double = 0.0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val planType: String, // HOME, GYM, STRENGTH, CAMERA_POSE
    val exerciseName: String,
    val sets: Int,
    val reps: Int,
    val weightKg: Double,
    val postureScore: Int,
    val calories: Int,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "health_metrics")
data class HealthMetricEntity(
    @PrimaryKey val id: String, // "$userId:$dateKey"
    val userId: String,
    val dateKey: String,
    val waterMl: Int = 0,
    val sleepHours: Double = 0.0,
    val calories: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "deen_days")
data class DeenDayEntity(
    @PrimaryKey val id: String, // "$userId:$dateKey"
    val userId: String,
    val dateKey: String,
    val prayersMask: Int = 0, // 5 bits: Fajr..Isha
    val quranPages: Int = 0,
    val tasbihCount: Int = 0,
    val islamicGoal: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "coach_messages")
data class CoachMessageEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val role: String, // USER, MODEL
    val content: String,
    val personality: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val durationMinutes: Int,
    val distractionsBlocked: Int,
    val focusModeLabel: String,
    val aiDistractionNote: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_limits")
data class AppLimitEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val packageName: String,
    val appLabel: String,
    val dailyLimitMinutes: Int,
    val blockedDuringFocus: Boolean = true
)

@Entity(tableName = "safety_contacts")
data class SafetyContactEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val contactName: String,
    val phoneNumber: String,
    val relation: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "voice_reminders")
data class VoiceReminderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val reminderType: String, // MORNING, WORKOUT, STUDY, HYDRATION, PRAYER, BEDTIME
    val title: String,
    val hourOfDay: Int,
    val minute: Int,
    val enabled: Boolean = true
)
