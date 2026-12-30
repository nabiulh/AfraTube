package com.afratube.app

import android.content.Context
import android.content.SharedPreferences

class PrefsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("afratube_prefs", Context.MODE_PRIVATE)

    /**
     * If true, opens in Titanium Browser Custom Tab (app-like dark view).
     * If false, opens in Titanium Browser Full Tab (shows full extension toolbar).
     */
    var useCustomTab: Boolean
        get() = prefs.getBoolean(KEY_USE_CUSTOM_TAB, true)
        set(value) = prefs.edit().putBoolean(KEY_USE_CUSTOM_TAB, value).apply()

    var targetUrl: String
        get() = prefs.getString(KEY_TARGET_URL, DEFAULT_URL) ?: DEFAULT_URL
        set(value) = prefs.edit().putString(KEY_TARGET_URL, value.trim().ifEmpty { DEFAULT_URL }).apply()

    var customBrowserPkg: String
        get() = prefs.getString(KEY_BROWSER_PKG, "") ?: ""
        set(value) = prefs.edit().putString(KEY_BROWSER_PKG, value.trim()).apply()

    companion object {
        const val DEFAULT_URL = "https://m.youtube.com/"
        private const val KEY_USE_CUSTOM_TAB = "use_custom_tab"
        private const val KEY_TARGET_URL = "target_url"
        private const val KEY_BROWSER_PKG = "browser_pkg"
    }
}
