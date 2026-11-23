package com.ap.pautaa.main.theme

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.os.LocaleListCompat
import java.util.Locale

/** Modo de tema escolhido em Configurações (independente da cor de destaque em TemaPrefs). */
enum class ThemeMode(val chave: String) {
    SISTEMA("system"),
    CLARO("light"),
    ESCURO("dark");

    companion object {
        fun fromChave(chave: String?): ThemeMode = entries.find { it.chave == chave } ?: SISTEMA
    }
}

/** Idiomas suportados pela app. */
val IDIOMAS_SUPORTADOS = listOf("pt", "en", "fr")

private const val PREFS_NOME = "pautaa_app_settings"
private const val CHAVE_TEMA = "modo_tema"
private const val CHAVE_IDIOMA = "codigo_idioma"

object AppSettings {

    var temaModo by mutableStateOf(ThemeMode.SISTEMA)
        private set

    private var inicializado = false

    /** Chamar uma vez no Application.onCreate. */
    fun inicializar(context: Context) {
        if (inicializado) return
        inicializado = true
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
        temaModo = ThemeMode.fromChave(prefs.getString(CHAVE_TEMA, null))

        val idiomaGuardado = prefs.getString(CHAVE_IDIOMA, null)
        val locales = AppCompatDelegate.getApplicationLocales()
        if (!idiomaGuardado.isNullOrEmpty() && (locales.isEmpty || locales[0]?.language != idiomaGuardado)) {
            val appLocale = LocaleListCompat.forLanguageTags(idiomaGuardado)
            AppCompatDelegate.setApplicationLocales(appLocale)
        }
    }

    fun definirTema(context: Context, modo: ThemeMode) {
        if (modo == temaModo) return
        temaModo = modo
        context.applicationContext
            .getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
            .edit()
            .putString(CHAVE_TEMA, modo.chave)
            .apply()
    }

    /** Código do idioma atualmente ativo ("pt", "en" ou "fr"). */
    fun idiomaAtual(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (!locales.isEmpty) {
            val lang = locales[0]?.language
            if (lang != null && lang in IDIOMAS_SUPORTADOS) {
                return lang
            }
        }
        val systemLang = Locale.getDefault().language
        return if (systemLang in IDIOMAS_SUPORTADOS) systemLang else "pt"
    }

    /**
     * Altera o idioma da aplicação via AppCompatDelegate e guarda a preferência.
     */
    fun definirIdioma(codigo: String, context: Context? = null) {
        val appLocale = LocaleListCompat.forLanguageTags(codigo)
        AppCompatDelegate.setApplicationLocales(appLocale)

        context?.applicationContext
            ?.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(CHAVE_IDIOMA, codigo)
            ?.apply()
    }
}
