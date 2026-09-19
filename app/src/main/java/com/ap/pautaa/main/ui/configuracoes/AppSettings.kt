package com.ap.pautaa.main.theme

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.os.LocaleListCompat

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

object AppSettings {

    var temaModo by mutableStateOf(ThemeMode.SISTEMA)
        private set

    private var inicializado = false

    /** Chamar uma vez no Application.onCreate. */
    fun inicializar(context: Context) {
        if (inicializado) return
        inicializado = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
        temaModo = ThemeMode.fromChave(prefs.getString(CHAVE_TEMA, null))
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
        val codigo = if (!locales.isEmpty) locales[0]?.language else null
        return codigo?.takeIf { it in IDIOMAS_SUPORTADOS } ?: "pt"
    }

    /**
     * Altera o idioma da aplicação via AppCompatDelegate.
     * O próprio AndroidX gere a transição das instâncias de forma limpa.
     */
    fun definirIdioma(codigo: String) {
        if (codigo == idiomaAtual()) return
        val appLocale = LocaleListCompat.forLanguageTags(codigo)
        AppCompatDelegate.setApplicationLocales(appLocale)
    }
}