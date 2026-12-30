package com.afratube.app

import android.content.Context
import android.content.SharedPreferences

class PrefsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("afratube_prefs", Context.MODE_PRIVATE)

    var useCustomTab: Boolean
        get() = prefs.getBoolean(KEY_USE_CUSTOM_TAB, true)
        set(value) = prefs.edit().putBoolean(KEY_USE_CUSTOM_TAB, value).apply()

    var targetUrl: String
        get() = prefs.getString(KEY_TARGET_URL, DEFAULT_URL) ?: DEFAULT_URL
        set(value) = prefs.edit().putString(KEY_TARGET_URL, value.trim().ifEmpty { DEFAULT_URL }).apply()

    var customBrowserPkg: String
        get() = prefs.getString(KEY_BROWSER_PKG, "") ?: ""
        set(value) = prefs.edit().putString(KEY_BROWSER_PKG, value.trim()).apply()

    var toolbarThemeIndex: Int
        get() = prefs.getInt(KEY_TOOLBAR_THEME, 0).coerceIn(0, TOOLBAR_THEMES.lastIndex)
        set(value) = prefs.edit().putInt(KEY_TOOLBAR_THEME, value.coerceIn(0, TOOLBAR_THEMES.lastIndex)).apply()

    var toolbarThemeColor: Int
        get() = TOOLBAR_THEMES[toolbarThemeIndex].second
        set(_) {}

    var showTitleInBar: Boolean
        get() = prefs.getBoolean(KEY_SHOW_TITLE, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_TITLE, value).apply()

    var autoHideBar: Boolean
        get() = prefs.getBoolean(KEY_AUTO_HIDE_BAR, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_HIDE_BAR, value).apply()

    companion object {
        const val DEFAULT_URL = "https://m.youtube.com/"
        private const val KEY_USE_CUSTOM_TAB = "use_custom_tab"
        private const val KEY_TARGET_URL = "target_url"
        private const val KEY_BROWSER_PKG = "browser_pkg"
        private const val KEY_TOOLBAR_THEME = "toolbar_theme"
        private const val KEY_SHOW_TITLE = "show_title"
        private const val KEY_AUTO_HIDE_BAR = "auto_hide_bar"

        val TOOLBAR_THEMES = arrayOf(
            "Crimson Velvet (AfraTube)" to 0xFF1F0609.toInt(),
            "YouTube Crimson Red" to 0xFFB20710.toInt(),
            "Pure OLED Black" to 0xFF000000.toInt(),
            "Midnight Blue" to 0xFF0D1B2A.toInt(),
            "Deep Purple" to 0xFF1E1030.toInt(),
            "Emerald Dark" to 0xFF0A241B.toInt()
        )
    }
}
