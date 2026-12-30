package com.example.learning.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.learning.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "learning_prefs")

data class UserSettings(
    val dailyGoalXp: Int = 50,
    val newPerSession: Int = 10,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: String = "vi",
    val reminderEnabled: Boolean = true,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val streakAlertEnabled: Boolean = true,
    val weeklySummaryEnabled: Boolean = true,
    val activeLevel: Int = 1,
    val notifPromptShown: Boolean = false,
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val DAILY_GOAL_XP = intPreferencesKey("daily_goal_xp")
        val NEW_PER_SESSION = intPreferencesKey("new_per_session")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val STREAK_ALERT = booleanPreferencesKey("streak_alert")
        val WEEKLY_SUMMARY = booleanPreferencesKey("weekly_summary")
        val ACTIVE_ZH = intPreferencesKey("active_zh_level")
        val NOTIF_PROMPT_SHOWN = booleanPreferencesKey("notif_prompt_shown")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settingsFlow: StateFlow<UserSettings> = context.dataStore.data.map { p ->
        UserSettings(
            dailyGoalXp = p[Keys.DAILY_GOAL_XP] ?: 50,
            newPerSession = p[Keys.NEW_PER_SESSION] ?: 10,
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.THEME_MODE] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            appLanguage = p[Keys.APP_LANGUAGE] ?: "vi",
            reminderEnabled = p[Keys.REMINDER_ENABLED] ?: true,
            reminderHour = (p[Keys.REMINDER_HOUR] ?: 20).coerceIn(0, 23),
            reminderMinute = (p[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
            streakAlertEnabled = p[Keys.STREAK_ALERT] ?: true,
            weeklySummaryEnabled = p[Keys.WEEKLY_SUMMARY] ?: true,
            activeLevel = (p[Keys.ACTIVE_ZH] ?: 1).coerceIn(1, Lang.ZH.maxLevel),
            notifPromptShown = p[Keys.NOTIF_PROMPT_SHOWN] ?: false,
        )
    }.stateIn(scope, SharingStarted.Eagerly, UserSettings())

    suspend fun current(): UserSettings = settingsFlow.first()

    suspend fun setDailyGoalXp(xp: Int) = edit { it[Keys.DAILY_GOAL_XP] = xp }
    suspend fun setNewPerSession(count: Int) = edit { it[Keys.NEW_PER_SESSION] = count }
    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun setAppLanguage(lang: String) = edit { it[Keys.APP_LANGUAGE] = lang }
    suspend fun setReminderEnabled(enabled: Boolean) = edit { it[Keys.REMINDER_ENABLED] = enabled }
    suspend fun setReminderTime(hour: Int, minute: Int) = edit {
        it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
        it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
    }
    suspend fun setStreakAlertEnabled(enabled: Boolean) = edit { it[Keys.STREAK_ALERT] = enabled }
    suspend fun setWeeklySummaryEnabled(enabled: Boolean) = edit { it[Keys.WEEKLY_SUMMARY] = enabled }
    suspend fun setNotifPromptShown() = edit { it[Keys.NOTIF_PROMPT_SHOWN] = true }
    suspend fun setActiveLevel(level: Int) = edit { it[Keys.ACTIVE_ZH] = level.coerceIn(1, Lang.ZH.maxLevel) }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}
