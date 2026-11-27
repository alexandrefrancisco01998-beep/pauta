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
            .putFloat("notaMinimaPassagemClasse", config.notaMinimaPassagemClasse)
            .putStringSet("disciplinasObrigatoriasAdmissao", config.disciplinasObrigatoriasAdmissao)
            .putString("notasMinimasPorDisciplinaJson", jsonDisciplinas.toString())
            .putInt("tamanhoFonteWord", config.tamanhoFonteWord)
            .putFloat("espacamentoLinhasNomes", config.espacamentoLinhasNomes)
            .putBoolean("abreviarNomesMeio", config.abreviarNomesMeio)
            .putBoolean("nomesEmMaiusculas", config.nomesEmMaiusculas)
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
        val notaPassagem = prefs.getFloat("notaMinimaPassagemClasse", 10f)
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

        val tamanhoFonte = prefs.getInt("tamanhoFonteWord", 12)
        val espacamento = prefs.getFloat("espacamentoLinhasNomes", 22f)
        val abreviarNomes = prefs.getBoolean("abreviarNomesMeio", true)
        val maiusculas = prefs.getBoolean("nomesEmMaiusculas", true)

        return ConfiguracaoPauta(
            anexarEstatistica = anexar,
            criterioAvaliado = avaliado,
            criterioExclusao = exclusao,
            incluirAreasLetrasCiencias = incluirAreas,
            formatoFolha = formato,
            notaMinimaLetras = notaLetras,
            notaMinimaCiencias = notaCiencias,
            notaMinimaPassagemClasse = notaPassagem,
            disciplinasObrigatoriasAdmissao = disciplinasObrigatorias,
            notasMinimasPorDisciplina = mapaDisciplinas,
            tamanhoFonteWord = tamanhoFonte,
            espacamentoLinhasNomes = espacamento,
            abreviarNomesMeio = abreviarNomes,
            nomesEmMaiusculas = maiusculas
        )
    }
}
