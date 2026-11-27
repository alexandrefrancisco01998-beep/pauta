package com.ap.pautaa.main.ui.pauta

import android.content.Context

object PautaSettingsPrefs {

    private const val PREFS_NAME = "pauta_settings_prefs"

    fun guardarConfiguracao(context: Context, config: ConfiguracaoPauta) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("anexarEstatistica", config.anexarEstatistica)
            .putString("criterioAvaliado", config.criterioAvaliado.name)
            .putString("criterioExclusao", config.criterioExclusao.name)
            .putBoolean("incluirAreas", config.incluirAreasLetrasCiencias)
            .putString("formatoFolha", config.formatoFolha)
            .apply()
    }

    fun carregarConfiguracao(context: Context): ConfiguracaoPauta {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val anexar = prefs.getBoolean("anexarEstatistica", true)
        val avaliadoStr = prefs.getString("criterioAvaliado", "MT") ?: "MT"
        val exclusaoStr = prefs.getString("criterioExclusao", "TODOS") ?: "TODOS"
        val incluirAreas = prefs.getBoolean("incluirAreas", true)
        val formato = prefs.getString("formatoFolha", "A2") ?: "A2"

        val avaliado = try {
            CriterioAvaliadoEstatistica.valueOf(avaliadoStr)
        } catch (_: Exception) {
            CriterioAvaliadoEstatistica.MT
        }

        val exclusao = try {
            CriterioExclusaoFrequencia.valueOf(exclusaoStr)
        } catch (_: Exception) {
            CriterioExclusaoFrequencia.TODOS
        }

        return ConfiguracaoPauta(
            anexarEstatistica = anexar,
            criterioAvaliado = avaliado,
            criterioExclusao = exclusao,
            incluirAreasLetrasCiencias = incluirAreas,
            formatoFolha = formato
        )
    }
}
