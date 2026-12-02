package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.localization.AppLanguage
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pakLoadDataStore: DataStore<Preferences> by preferencesDataStore(name = "pakload_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    val themeModeFlow: Flow<ThemeMode> = context.pakLoadDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val languageFlow: Flow<AppLanguage> = context.pakLoadDataStore.data.map { prefs ->
        val raw = prefs[Keys.APP_LANGUAGE]
        AppLanguage.entries.firstOrNull { it.name == raw } ?: AppLanguage.EN
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.pakLoadDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.pakLoadDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.name
        }
    }
}
