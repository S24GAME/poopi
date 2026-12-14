package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lifeOsPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "upgrading_self_prefs"
)

enum class CoachPersonality(val wireName: String) {
    CALM_MENTOR("CALM_MENTOR"),
    FRIENDLY("FRIENDLY"),
    STRICT_COACH("STRICT_COACH");

    companion object {
        fun fromWire(raw: String?): CoachPersonality =
            entries.firstOrNull { it.wireName == raw } ?: CALM_MENTOR
    }
}

enum class AppLanguage(val code: String, val nativeName: String, val isRtl: Boolean) {
    ENGLISH("en", "English", false),
    BANGLA("bn", "বাংলা", false),
    URDU("ur", "اردو", true);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class UserSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val darkTheme: Boolean = true,
    val coachPersonality: CoachPersonality = CoachPersonality.CALM_MENTOR,
    val roastMode: Boolean = false,
    val deenEnabled: Boolean = true,
    val voiceRemindersEnabled: Boolean = true,
    val unlockDelaySeconds: Int = 10,
    val focusDndEnabled: Boolean = false,
    val lastSyncEpochMs: Long = 0L
)

class PreferencesStore(context: Context) {
    private val dataStore = context.applicationContext.lifeOsPrefsDataStore

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val COACH_PERSONALITY = stringPreferencesKey("coach_personality")
        val ROAST_MODE = booleanPreferencesKey("roast_mode")
        val DEEN_ENABLED = booleanPreferencesKey("deen_enabled")
        val VOICE_REMINDERS = booleanPreferencesKey("voice_reminders_enabled")
        val UNLOCK_DELAY_SEC = intPreferencesKey("unlock_delay_seconds")
        val FOCUS_DND = booleanPreferencesKey("focus_dnd_enabled")
        val LAST_SYNC = longPreferencesKey("last_sync_epoch_ms")
    }

    val settingsFlow: Flow<UserSettings> = dataStore.data.map { prefs ->
        UserSettings(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            coachPersonality = CoachPersonality.fromWire(prefs[Keys.COACH_PERSONALITY]),
            roastMode = prefs[Keys.ROAST_MODE] ?: false,
            deenEnabled = prefs[Keys.DEEN_ENABLED] ?: true,
            voiceRemindersEnabled = prefs[Keys.VOICE_REMINDERS] ?: true,
            unlockDelaySeconds = prefs[Keys.UNLOCK_DELAY_SEC] ?: 10,
            focusDndEnabled = prefs[Keys.FOCUS_DND] ?: false,
            lastSyncEpochMs = prefs[Keys.LAST_SYNC] ?: 0L
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setCoachPersonality(personality: CoachPersonality) {
        dataStore.edit { it[Keys.COACH_PERSONALITY] = personality.wireName }
    }

    suspend fun setRoastMode(enabled: Boolean) {
        dataStore.edit { it[Keys.ROAST_MODE] = enabled }
    }

    suspend fun setDeenEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DEEN_ENABLED] = enabled }
    }

    suspend fun setVoiceRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.VOICE_REMINDERS] = enabled }
    }

    suspend fun setUnlockDelaySeconds(seconds: Int) {
        dataStore.edit { it[Keys.UNLOCK_DELAY_SEC] = seconds.coerceIn(3, 30) }
    }

    suspend fun setFocusDndEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.FOCUS_DND] = enabled }
    }

    suspend fun setLastSyncEpochMs(epochMs: Long) {
        dataStore.edit { it[Keys.LAST_SYNC] = epochMs }
    }
}
