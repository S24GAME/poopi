package com.example.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.data.local.AppLanguage
import com.example.data.local.CoachPersonality
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val CHANNEL_ID = "upgrading_self_voice_reminders"

class VoiceCoachManager(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(appContext) { status ->
            ready = (status == TextToSpeech.SUCCESS)
        }
    }

    fun speak(
        text: String,
        personality: CoachPersonality,
        language: AppLanguage
    ) {
        if (!ready) return
        val engine = tts ?: return
        val locale = when (language) {
            AppLanguage.ENGLISH -> Locale.US
            AppLanguage.BANGLA -> Locale("bn", "BD")
            AppLanguage.URDU -> Locale("ur", "PK")
        }
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
        when (personality) {
            CoachPersonality.CALM_MENTOR -> {
                engine.setPitch(0.95f)
                engine.setSpeechRate(0.94f)
            }
            CoachPersonality.FRIENDLY -> {
                engine.setPitch(1.08f)
                engine.setSpeechRate(1.02f)
            }
            CoachPersonality.STRICT_COACH -> {
                engine.setPitch(0.88f)
                engine.setSpeechRate(1.08f)
            }
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "coach_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }

    fun scheduleReminderNotification(
        reminderType: String,
        title: String,
        message: String,
        delayMinutes: Long
    ) {
        val data = workDataOf(
            "title" to title,
            "message" to message
        )
        val req = OneTimeWorkRequestBuilder<VoiceReminderWorker>()
            .setInitialDelay(delayMinutes.coerceAtLeast(0L), TimeUnit.MINUTES)
            .setInputData(data)
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            "reminder_$reminderType",
            ExistingWorkPolicy.REPLACE,
            req
        )
    }
}

class VoiceReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            val title = inputData.getString("title") ?: "Upgrading Self"
            val message = inputData.getString("message") ?: "Time for your next daily upgrade."
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "AI Voice Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                nm.createNotificationChannel(channel)
            }
            val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .build()
            nm.notify(title.hashCode(), notification)
            Result.success()
        } catch (e: Exception) {
            Log.e("VoiceReminderWorker", "Reminder notification failed", e)
            Result.failure()
        }
    }
}
