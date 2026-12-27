package com.ap.pautaa.main.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Persiste a cor de tema escolhida pelo utilizador na pílula do Perfil
 * (ver PerfilPill em main/ui/perfil/PerfilScreen.kt). Usa SharedPreferences
 * simples — não há necessidade de DataStore para guardar um único Int.
 *
 * Chamado a partir de App.kt: lido uma vez ao arrancar (ler) e escrito a
 * cada toque numa cor nova (guardar), para a escolha sobreviver a reinícios
 * da app.
 */
private const val PREFS_NOME = "pautaa_theme_prefs"
private const val CHAVE_COR_TEMA = "cor_tema_argb"

object TemaPrefs {

    /** Cor padrão inicial do app — Cor 2 (#8F4A50). */
    val corInicial = Color(0xFF8F4A50)

    fun ler(context: Context, corPadrao: Color = corInicial): Color {
        val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
        if (!prefs.contains(CHAVE_COR_TEMA)) return corPadrao
        val argb = prefs.getInt(CHAVE_COR_TEMA, corPadrao.toArgb())
        return Color(argb)
    }

    fun guardar(context: Context, cor: Color) {
        val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
        prefs.edit().putInt(CHAVE_COR_TEMA, cor.toArgb()).apply()
    }
}
