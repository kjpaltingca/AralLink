package com.it342g02.groupname.thedownfallofusall.arallink.remote

import android.content.Context
import com.it342g02.groupname.thedownfallofusall.arallink.BuildConfig

/** Remembers which server the app talks to (the website that owns the database). */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var baseUrl: String
        get() = prefs.getString(KEY_BASE_URL, null) ?: BuildConfig.DEFAULT_BASE_URL
        set(value) {
            prefs.edit().putString(KEY_BASE_URL, value.trim().trimEnd('/')).apply()
        }

    private companion object {
        const val KEY_BASE_URL = "base_url"
    }
}
