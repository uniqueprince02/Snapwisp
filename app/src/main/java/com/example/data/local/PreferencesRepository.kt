package com.example.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class AutoDismissBehavior {
    KEEP,
    APPLY_DEFAULT
}

enum class AppLanguage(val tag: String, val nativeLabel: String) {
    ENGLISH("en", "English"),
    HINDI("hi", "हिन्दी"),
    KANNADA("kn", "ಕನ್ನಡ");

    companion object {
        fun fromTag(tag: String): AppLanguage =
            entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: ENGLISH
    }
}

data class SnapwispPreferences(
    val defaultDurationMinutes: Long = 45L,
    val extraChip1Minutes: Long = 10L,
    val extraChip2Minutes: Long = 4320L, // 3 days
    val serviceEnabled: Boolean = false,
    val delayPopup4Sec: Boolean = false,
    val autoDismissBehavior: AutoDismissBehavior = AutoDismissBehavior.KEEP,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val onboardingCompleted: Boolean = false
)

@Singleton
class PreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val DEFAULT_DURATION_MIN = longPreferencesKey("default_duration_minutes")
        val EXTRA_CHIP_1_MIN = longPreferencesKey("extra_chip_1_minutes")
        val EXTRA_CHIP_2_MIN = longPreferencesKey("extra_chip_2_minutes")
        val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        val DELAY_POPUP_4_SEC = booleanPreferencesKey("delay_popup_4_sec")
        val AUTO_DISMISS_BEHAVIOR = stringPreferencesKey("auto_dismiss_behavior")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val preferencesFlow: Flow<SnapwispPreferences> = dataStore.data.map { prefs ->
        SnapwispPreferences(
            defaultDurationMinutes = prefs[Keys.DEFAULT_DURATION_MIN] ?: 45L,
            extraChip1Minutes = prefs[Keys.EXTRA_CHIP_1_MIN] ?: 10L,
            extraChip2Minutes = prefs[Keys.EXTRA_CHIP_2_MIN] ?: 4320L,
            serviceEnabled = prefs[Keys.SERVICE_ENABLED] ?: false,
            delayPopup4Sec = prefs[Keys.DELAY_POPUP_4_SEC] ?: false,
            autoDismissBehavior = prefs[Keys.AUTO_DISMISS_BEHAVIOR]
                ?.let { runCatching { AutoDismissBehavior.valueOf(it) }.getOrNull() }
                ?: AutoDismissBehavior.KEEP,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            language = prefs[Keys.APP_LANGUAGE]
                ?.let { AppLanguage.fromTag(it) }
                ?: AppLanguage.ENGLISH,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun getSnapshot(): SnapwispPreferences = preferencesFlow.first()

    suspend fun setDefaultDurationMinutes(minutes: Long) {
        dataStore.edit { it[Keys.DEFAULT_DURATION_MIN] = minutes.coerceAtLeast(1L) }
    }

    suspend fun setExtraChip1Minutes(minutes: Long) {
        dataStore.edit { it[Keys.EXTRA_CHIP_1_MIN] = minutes.coerceAtLeast(1L) }
    }

    suspend fun setExtraChip2Minutes(minutes: Long) {
        dataStore.edit { it[Keys.EXTRA_CHIP_2_MIN] = minutes.coerceAtLeast(1L) }
    }

    suspend fun setServiceEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SERVICE_ENABLED] = enabled }
    }

    suspend fun setDelayPopup4Sec(enabled: Boolean) {
        dataStore.edit { it[Keys.DELAY_POPUP_4_SEC] = enabled }
    }

    suspend fun setAutoDismissBehavior(behavior: AutoDismissBehavior) {
        dataStore.edit { it[Keys.AUTO_DISMISS_BEHAVIOR] = behavior.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[Keys.APP_LANGUAGE] = language.tag }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }
}
