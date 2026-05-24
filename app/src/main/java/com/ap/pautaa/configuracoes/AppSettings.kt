package com.ap.pautaa.configuracoes

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

object AppSettings {

    private const val PREFS_NAME       = "pautaa_settings"
    private const val KEY_LANGUAGE     = "app_language"
    private const val KEY_THEME_MODE   = "theme_mode"

    private const val KEY_DARKMODE     = "dark_mode"
    private const val KEY_DARKMODE_SET = "dark_mode_set"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ── IDIOMA ─────────────────────────────────────────────────────────────

    fun getLanguage(context: Context): String =
        prefs(context).getString(KEY_LANGUAGE, "pt") ?: "pt"

    fun saveLanguage(context: Context, lang: String) {
        prefs(context).edit().putString(KEY_LANGUAGE, lang).apply()

        // Método oficial AndroidX — sem recreate(), sem updateConfiguration()
        val localeList = LocaleListCompat.forLanguageTags(lang)
        AppCompatDelegate.setApplicationLocales(localeList)
    }

    fun initLanguage(context: Context) {
        // Chamado no Application.onCreate() para restaurar o locale salvo
        val lang = getLanguage(context)
        val localeList = LocaleListCompat.forLanguageTags(lang)
        AppCompatDelegate.setApplicationLocales(localeList)
    }

    private val languageListeners = mutableMapOf<Context, MutableStateFlow<String>>()

    fun getLanguageFlow(context: Context): Flow<String> {
        val flow = MutableStateFlow(getLanguage(context))
        languageListeners[context] = flow

        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_LANGUAGE) flow.value = getLanguage(context)
        }
        prefs(context).registerOnSharedPreferenceChangeListener(listener)
        return flow
    }

    fun getLanguageBlocking(context: Context): String = getLanguage(context)

    fun removeLanguageListener(context: Context) {
        languageListeners.remove(context)
    }

    // ── TEMA ───────────────────────────────────────────────────────────────

    fun getThemeMode(context: Context): String {
        val p = prefs(context)

        if (p.contains(KEY_THEME_MODE)) {
            return p.getString(KEY_THEME_MODE, "system") ?: "system"
        }

        if (p.getBoolean(KEY_DARKMODE_SET, false)) {
            val wasDark = p.getBoolean(KEY_DARKMODE, false)
            val migrated = if (wasDark) "dark" else "light"
            saveThemeMode(context, migrated)
            return migrated
        }

        return "system"
    }

    fun saveThemeMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_THEME_MODE, mode).apply()
    }

    // ── SISTEMA ────────────────────────────────────────────────────────────

    fun isSystemDark(context: Context): Boolean {
        return when (
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        ) {
            Configuration.UI_MODE_NIGHT_YES -> true
            else -> false
        }
    }

    // ── LOCALE (mantido para compatibilidade pontual) ───────────────────────

    fun applyLocale(context: Context, lang: String? = null): Context {
        val language = lang ?: getLanguage(context)
        val locale = Locale(language)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }

    // ── LEGADO ─────────────────────────────────────────────────────────────

    fun getDarkModeInstant(context: Context): Boolean? {
        return when (getThemeMode(context)) {
            "dark"  -> true
            "light" -> false
            else    -> null
        }
    }

    fun saveDarkMode(context: Context, dark: Boolean) {
        saveThemeMode(context, if (dark) "dark" else "light")
    }

    fun getDarkModeBlocking(context: Context): Boolean? = getDarkModeInstant(context)
    suspend fun getSavedDarkMode(context: Context): Boolean? = getDarkModeInstant(context)
    fun removeDarkModeListener(context: Context) {}
}