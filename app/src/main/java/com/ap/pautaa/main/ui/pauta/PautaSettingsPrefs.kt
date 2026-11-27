package com.ap.pautaa.main.ui.pauta

import android.content.Context
import org.json.JSONObject

object PautaSettingsPrefs {

    private const val PREFS_NAME = "pauta_settings_prefs"

    fun guardarConfiguracao(context: Context, config: ConfiguracaoPauta) {
        val jsonDisciplinas = JSONObject()
        config.notasMinimasPorDisciplina.forEach { (disc, nota) ->
            jsonDisciplinas.put(disc, nota.toDouble())
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("anexarEstatistica", config.anexarEstatistica)
            .putString("criterioAvaliado", config.criterioAvaliado.name)
            .putString("criterioExclusao", config.criterioExclusao.name)
            .putBoolean("incluirAreas", config.incluirAreasLetrasCiencias)
            .putString("formatoFolha", config.formatoFolha)
            .putFloat("notaMinimaLetras", config.notaMinimaLetras)
            .putFloat("notaMinimaCiencias", config.notaMinimaCiencias)
            .putStringSet("disciplinasObrigatoriasAdmissao", config.disciplinasObrigatoriasAdmissao)
            .putString("notasMinimasPorDisciplinaJson", jsonDisciplinas.toString())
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

        val notaLetras = prefs.getFloat("notaMinimaLetras", 10f)
        val notaCiencias = prefs.getFloat("notaMinimaCiencias", 10f)
        val disciplinasObrigatorias = prefs.getStringSet("disciplinasObrigatoriasAdmissao", setOf("Português", "Matemática")) ?: setOf("Português", "Matemática")

        val mapaDisciplinas = mutableMapOf<String, Float>()
        val jsonStr = prefs.getString("notasMinimasPorDisciplinaJson", null)
        if (!jsonStr.isNullOrEmpty()) {
            try {
                val json = JSONObject(jsonStr)
                json.keys().forEach { k ->
                    val v = json.optDouble(k, 10.0).toFloat()
                    mapaDisciplinas[k] = v
                }
            } catch (_: Exception) {}
        }

        return ConfiguracaoPauta(
            anexarEstatistica = anexar,
            criterioAvaliado = avaliado,
            criterioExclusao = exclusao,
            incluirAreasLetrasCiencias = incluirAreas,
            formatoFolha = formato,
            notaMinimaLetras = notaLetras,
            notaMinimaCiencias = notaCiencias,
            disciplinasObrigatoriasAdmissao = disciplinasObrigatorias,
            notasMinimasPorDisciplina = mapaDisciplinas
        )
    }
}
