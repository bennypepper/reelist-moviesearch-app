package io.github.bennypepper.reelist

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import io.github.bennypepper.reelist.data.local.ReelistPreferences

class ReelistApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val isDarkMode = ReelistPreferences(this).isDarkMode()
        AppCompatDelegate.setDefaultNightMode(
            if (isDarkMode) {
                AppCompatDelegate.MODE_NIGHT_YES
            } else {
                AppCompatDelegate.MODE_NIGHT_NO
            }
        )
    }
}
