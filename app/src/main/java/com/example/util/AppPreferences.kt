package com.example.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

enum class AppThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class AppLanguage(val code: String) {
    AR("ar"),
    EN("en");

    val isEnglish: Boolean get() = this == EN
    val isRtl: Boolean get() = this == AR

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AR
    }
}

object AppPreferences {
    private const val PREFS_NAME = "telecom_sites_prefs"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val KEY_LANGUAGE = "app_language"
    private const val KEY_UI_SCALE = "app_ui_scale"

    const val MIN_UI_SCALE = 0.85f
    const val MAX_UI_SCALE = 1.30f
    const val DEFAULT_UI_SCALE = 1.00f

    fun getThemeMode(context: Context): AppThemeMode {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.id)
        return AppThemeMode.fromId(raw)
    }

    fun setThemeMode(context: Context, mode: AppThemeMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.id)
            .apply()
    }

    fun getLanguage(context: Context): AppLanguage {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, AppLanguage.AR.code)
        return AppLanguage.fromCode(raw)
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language.code)
            .apply()
    }

    fun getUiScale(context: Context): Float {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_UI_SCALE, DEFAULT_UI_SCALE)
        return raw.coerceIn(MIN_UI_SCALE, MAX_UI_SCALE)
    }

    fun setUiScale(context: Context, scale: Float) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_UI_SCALE, scale.coerceIn(MIN_UI_SCALE, MAX_UI_SCALE))
            .apply()
    }

    fun createLocalizedContext(base: Context, language: AppLanguage): Context {
        val locale = Locale.forLanguageTag(language.code)
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return base.createConfigurationContext(config)
    }
}
