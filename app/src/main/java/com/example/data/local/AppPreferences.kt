package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentColorOption
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "studio_preferences")

data class UserSettings(
    val defaultLanguage: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentColor: AccentColorOption = AccentColorOption.ORANGE,
    val aiConsentAccepted: Boolean = false,
    val robotOffsetXFraction: Float = 0.86f,
    val robotOffsetYFraction: Float = 0.78f
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val AI_CONSENT_ACCEPTED = booleanPreferencesKey("ai_consent_accepted")
        val ROBOT_X = floatPreferencesKey("robot_offset_x_fraction")
        val ROBOT_Y = floatPreferencesKey("robot_offset_y_fraction")
    }

    val settings: Flow<UserSettings> = context.studioDataStore.data.map { prefs ->
        UserSettings(
            defaultLanguage = AppLanguage.fromId(
                prefs[Keys.DEFAULT_LANGUAGE] ?: AppLanguage.ENGLISH.id
            ),
            themeMode = ThemeMode.fromId(
                prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.id
            ),
            accentColor = AccentColorOption.fromId(
                prefs[Keys.ACCENT_COLOR] ?: AccentColorOption.ORANGE.id
            ),
            aiConsentAccepted = prefs[Keys.AI_CONSENT_ACCEPTED] ?: false,
            robotOffsetXFraction = (prefs[Keys.ROBOT_X] ?: 0.86f).coerceIn(0.05f, 0.95f),
            robotOffsetYFraction = (prefs[Keys.ROBOT_Y] ?: 0.78f).coerceIn(0.10f, 0.90f)
        )
    }

    suspend fun setDefaultLanguage(language: AppLanguage) {
        context.studioDataStore.edit { it[Keys.DEFAULT_LANGUAGE] = language.id }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.studioDataStore.edit { it[Keys.THEME_MODE] = themeMode.id }
    }

    suspend fun setAccentColor(accentColor: AccentColorOption) {
        context.studioDataStore.edit { it[Keys.ACCENT_COLOR] = accentColor.id }
    }

    suspend fun setAiConsentAccepted(accepted: Boolean) {
        context.studioDataStore.edit { it[Keys.AI_CONSENT_ACCEPTED] = accepted }
    }

    suspend fun saveRobotPosition(xFraction: Float, yFraction: Float) {
        context.studioDataStore.edit {
            it[Keys.ROBOT_X] = xFraction.coerceIn(0.05f, 0.95f)
            it[Keys.ROBOT_Y] = yFraction.coerceIn(0.10f, 0.90f)
        }
    }

    suspend fun clearAll() {
        context.studioDataStore.edit { it.clear() }
    }
}
