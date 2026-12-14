package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PillarEntity::class,
        GoalEntity::class,
        LearningEntity::class,
        FlashcardEntity::class,
        CareerEntity::class,
        FinanceEntity::class,
        WorkoutEntity::class,
        HealthMetricEntity::class,
        DeenDayEntity::class,
        CoachMessageEntity::class,
        FocusSessionEntity::class,
        AppLimitEntity::class,
        SafetyContactEntity::class,
        VoiceReminderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LifeOsDatabase : RoomDatabase() {
    abstract fun dao(): LifeOsDao

    companion object {
        @Volatile
        private var INSTANCE: LifeOsDatabase? = null

        fun getInstance(context: Context): LifeOsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LifeOsDatabase::class.java,
                    "upgrading_self_life_os.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also {
                    INSTANCE = it
                }
            }
        }
    }
}
