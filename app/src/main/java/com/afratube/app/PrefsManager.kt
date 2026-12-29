package com.afratube.app

import android.content.Context
import android.content.SharedPreferences

class PrefsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("afratube_prefs", Context.MODE_PRIVATE)

    var adHelperEnabled: Boolean
        get() = prefs.getBoolean(KEY_AD_HELPER, true)
        set(value) = prefs.edit().putBoolean(KEY_AD_HELPER, value).apply()

    var hideShortsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HIDE_SHORTS, false)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_SHORTS, value).apply()

    var backgroundPlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_BG_PLAY, true)
        set(value) = prefs.edit().putBoolean(KEY_BG_PLAY, value).apply()

    var desktopModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_DESKTOP_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DESKTOP_MODE, value).apply()

    var customScript: String
        get() = prefs.getString(KEY_CUSTOM_SCRIPT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CUSTOM_SCRIPT, value).apply()

    var hintShown: Boolean
        get() = prefs.getBoolean(KEY_HINT_SHOWN, false)
        set(value) = prefs.edit().putBoolean(KEY_HINT_SHOWN, value).apply()

    companion object {
        private const val KEY_AD_HELPER = "ad_helper"
        private const val KEY_HIDE_SHORTS = "hide_shorts"
        private const val KEY_BG_PLAY = "bg_play"
        private const val KEY_DESKTOP_MODE = "desktop_mode"
        private const val KEY_CUSTOM_SCRIPT = "custom_script"
        private const val KEY_HINT_SHOWN = "hint_shown"
    }
}
