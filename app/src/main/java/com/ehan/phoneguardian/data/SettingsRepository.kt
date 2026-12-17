package com.ehan.phoneguardian.data

import android.content.Context

class SettingsRepository(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): GuardianSettings = GuardianSettings(
        refreshSeconds = preferences.getInt(KEY_REFRESH_SECONDS, 5).coerceIn(2, 30),
        tempWarningC = preferences.getFloat(KEY_TEMP_WARNING, 43f).coerceIn(35f, 50f),
    )

    fun save(settings: GuardianSettings) {
        preferences.edit()
            .putInt(KEY_REFRESH_SECONDS, settings.refreshSeconds.coerceIn(2, 30))
            .putFloat(KEY_TEMP_WARNING, settings.tempWarningC.coerceIn(35f, 50f))
            .apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "guardian_settings"
        const val KEY_REFRESH_SECONDS = "refresh_seconds"
        const val KEY_TEMP_WARNING = "temp_warning_c"
    }
}
