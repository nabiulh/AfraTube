package com.afratube.app

import android.content.Context
import android.content.SharedPreferences

class PrefsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("afratube_prefs", Context.MODE_PRIVATE)

    // Immersive Translate settings
    var translateSubtitlesEnabled: Boolean
        get() = prefs.getBoolean(KEY_TR_SUBS, true)
        set(value) = prefs.edit().putBoolean(KEY_TR_SUBS, value).apply()

    var translatePageEnabled: Boolean
        get() = prefs.getBoolean(KEY_TR_PAGE, false)
        set(value) = prefs.edit().putBoolean(KEY_TR_PAGE, value).apply()

    var bilingualMode: Boolean
        get() = prefs.getBoolean(KEY_BILINGUAL, true)
        set(value) = prefs.edit().putBoolean(KEY_BILINGUAL, value).apply()

    var targetLang: String
        get() = prefs.getString(KEY_TARGET_LANG, "bn") ?: "bn"
        set(value) = prefs.edit().putString(KEY_TARGET_LANG, value).apply()

    var showTranslateFab: Boolean
        get() = prefs.getBoolean(KEY_SHOW_FAB, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_FAB, value).apply()

    // Core native features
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
        private const val KEY_TR_SUBS = "tr_subtitles"
        private const val KEY_TR_PAGE = "tr_page"
        private const val KEY_BILINGUAL = "tr_bilingual"
        private const val KEY_TARGET_LANG = "tr_target_lang"
        private const val KEY_SHOW_FAB = "show_tr_fab"
        private const val KEY_AD_HELPER = "ad_helper"
        private const val KEY_HIDE_SHORTS = "hide_shorts"
        private const val KEY_BG_PLAY = "bg_play"
        private const val KEY_DESKTOP_MODE = "desktop_mode"
        private const val KEY_CUSTOM_SCRIPT = "custom_script"
        private const val KEY_HINT_SHOWN = "hint_shown"

        val SUPPORTED_LANGS = arrayOf(
            "bn" to "বাংলা (Bengali)",
            "en" to "English",
            "hi" to "हिन्दी (Hindi)",
            "ar" to "العربية (Arabic)",
            "ur" to "اردو (Urdu)",
            "es" to "Español (Spanish)",
            "ja" to "日本語 (Japanese)",
            "ko" to "한국어 (Korean)"
        )
    }
}
