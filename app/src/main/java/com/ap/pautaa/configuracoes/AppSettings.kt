package com.ap.pautaa.configuracoes

import android.app.LocaleManager
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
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

    fun getLanguage(context: Context): String {
        // Em API 33+, o sistema (Definições → Idiomas → Apps) pode ter
        // alterado o locale fora do app — LocaleManager é a fonte de
        // verdade nesse caso. Abaixo de 33, ou se ainda não houver locale
        // aplicado pelo sistema, cai para o valor guardado localmente.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val current = localeManager.applicationLocales
            if (!current.isEmpty) {
                return current[0]?.language ?: prefs(context).getString(KEY_LANGUAGE, "pt") ?: "pt"
            }
        }
        return prefs(context).getString(KEY_LANGUAGE, "pt") ?: "pt"
    }

    fun saveLanguage(context: Context, lang: String) {
        prefs(context).edit().putString(KEY_LANGUAGE, lang).apply()
        applyApplicationLocale(context, lang)
    }

    fun initLanguage(context: Context) {
        // Chamado no Application.onCreate() para restaurar o locale salvo
        applyApplicationLocale(context, getLanguage(context))
    }

    /**
     * Aplica o locale da app via API do sistema (Android 13+) ou via o
     * backport do AppCompat (< 13). Ambos os caminhos disparam a recriação
     * da Activity automaticamente e de forma gerida pelo sistema — não
     * chamar recreate() manualmente aqui, isso causaria dupla recriação.
     *
     * Em API 33+ usamos LocaleManager diretamente em vez de confiar só no
     * AppCompatDelegate: em alguns builds OEM o backport pode falhar
     * silenciosamente em persistir a escolha após a morte do processo.
     * LocaleManager é gerido pelo próprio sistema, então não tem esse risco.
     */
    private fun applyApplicationLocale(context: Context, lang: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            localeManager.applicationLocales = LocaleList.forLanguageTags(lang)
        } else {
            val localeList = LocaleListCompat.forLanguageTags(lang)
            AppCompatDelegate.setApplicationLocales(localeList)
        }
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