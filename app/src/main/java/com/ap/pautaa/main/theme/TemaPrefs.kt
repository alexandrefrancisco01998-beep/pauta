package com.ap.pautaa.main.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

private const val PREFS_NOME = "pautaa_theme_prefs"
private const val CHAVE_COR_TEMA = "cor_tema_argb"

object TemaPrefs {

    fun ler(context: Context, corPadrao: Color): Color {
        val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
        if (!prefs.contains(CHAVE_COR_TEMA)) return corPadrao
        
        val argb = prefs.getInt(CHAVE_COR_TEMA, corPadrao.toArgb())
        
        // Defesa: se a cor gravada for zerada ou totalmente transparente, reverte para a padrão
        if (argb == 0) return corPadrao
        val corLida = Color(argb)
        return if (corLida.alpha == 0f) corPadrao else corLida
    }

    fun guardar(context: Context, cor: Color) {
        val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
        prefs.edit().putInt(CHAVE_COR_TEMA, cor.toArgb()).apply()
    }
}
