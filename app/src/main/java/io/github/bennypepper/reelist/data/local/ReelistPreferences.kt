package io.github.bennypepper.reelist.data.local

import android.content.Context
import androidx.core.content.edit

class ReelistPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isDarkMode(): Boolean = prefs.getBoolean(KEY_DARK_MODE, false)

    fun setDarkMode(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DARK_MODE, enabled) }
    }

    fun getApiKey(): String = prefs.getString(KEY_OMDB_API_KEY, "")?.trim().orEmpty()

    fun setApiKey(apiKey: String) {
        prefs.edit { putString(KEY_OMDB_API_KEY, apiKey.trim()) }
    }

    fun clearApiKey() {
        prefs.edit { remove(KEY_OMDB_API_KEY) }
    }

    companion object {
        private const val PREFS_NAME = "reelist_prefs"
        private const val KEY_DARK_MODE = "is_dark_mode"
        private const val KEY_OMDB_API_KEY = "omdb_api_key"
    }
}
