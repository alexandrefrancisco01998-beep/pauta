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

/**
 * Definições gerais da app, pensadas para Compose puro (sem Fragment):
 *
 * — Tema (claro/escuro/sistema): não existe equivalente no sistema
 *   operativo para "modo escolhido manualmente", por isso é persistido
 *   aqui em SharedPreferences e exposto como estado observável
 *   (temaModo) — quem decide se a app fica clara ou escura é o
 *   AppTheme() chamado na raiz da app (App.kt / MainActivity). Ver nota
 *   no topo de ConfiguracoesScreen.kt para a linha exata a alterar lá.
 *
 * — Idioma: usa o mecanismo standard do AndroidX para "per-app language"
 *   (AppCompatDelegate), que já trata sozinho da persistência entre
 *   reinícios — não guardamos isto manualmente. Requer a dependência
 *   androidx.appcompat:appcompat (não precisa de AppCompatActivity).
 *   O próprio setApplicationLocales() já recria as Activities vivas
 *   sozinho para os stringResource(...) mudarem de imediato — não
 *   chamar recreate() manualmente por cima (ver definirIdioma()).
 */
object AppSettings {

    var temaModo by mutableStateOf(ThemeMode.SISTEMA)
        private set

    private var inicializado = false

    /** Chamar uma vez, o mais cedo possível (ex.: Application.onCreate ou topo do App.kt). */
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
     * Troca o idioma da app. NÃO chamar recreate() manualmente aqui:
     * AppCompatDelegate.setApplicationLocales() já dispara sozinho o
     * recreate() de todas as Activities vivas, depois de persistir o
     * locale. Um segundo recreate() manual corre em paralelo com esse e
     * pode recriar a Activity antes da nova Configuration ser aplicada,
     * fazendo a UI "piscar" e voltar ao idioma antigo.
     */
    fun definirIdioma(context: Context, codigo: String) {
        if (codigo == idiomaAtual()) return
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(codigo))
    }
}
