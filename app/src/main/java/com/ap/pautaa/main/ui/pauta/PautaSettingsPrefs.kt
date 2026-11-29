package com.ap.pautaa.main.ui.pauta

import android.content.Context
import org.json.JSONArray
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
            .putBoolean("turmaTemExames", config.turmaTemExames)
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
            .putString("ordemDisciplinasJson", JSONArray(config.ordemDisciplinas).toString())
            .putInt("tamanhoFonteWord", config.tamanhoFonteWord)
            .putString("espacamentoLinhasWord", config.espacamentoLinhasWord)
            .putBoolean("abreviarNomesMeio", config.abreviarNomesMeio)
            .putBoolean("nomesEmMaiusculas", config.nomesEmMaiusculas)
            .also { ed ->
                val sel = config.disciplinasComExame
                if (sel != null) ed.putStringSet("disciplinasComExame", sel.toSet())
                else ed.remove("disciplinasComExame")
            }
            .apply()
    }

    fun carregarConfiguracao(context: Context, classeNumer: String = ""): ConfiguracaoPauta {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val numClasse = classeNumer.replace(Regex("[^0-9]"), "").toIntOrNull() ?: 0
        val ehClasseExamePadrao = numClasse == 6 || numClasse == 9 || numClasse == 12 ||
                classeNumer.contains("6") || classeNumer.contains("9") || classeNumer.contains("12")
        val temExames = prefs.getBoolean("turmaTemExames", ehClasseExamePadrao)

        val anexar = prefs.getBoolean("anexarEstatistica", true)
        val avaliadoStr = prefs.getString("criterioAvaliado", "AT") ?: "AT"
        val exclusaoStr = prefs.getString("criterioExclusao", "TODOS") ?: "TODOS"
        val incluirAreas = prefs.getBoolean("incluirAreas", true)
        val formato = prefs.getString("formatoFolha", "A2") ?: "A2"

        val avaliado = try {
            CriterioAvaliadoEstatistica.valueOf(avaliadoStr)
        } catch (_: Exception) {
            CriterioAvaliadoEstatistica.AT
        }

        val exclusao = try {
            CriterioExclusaoFrequencia.valueOf(exclusaoStr)
        } catch (_: Exception) {
            CriterioExclusaoFrequencia.TODOS
        }

        val notaLetras = prefs.getFloat("notaMinimaLetras", 10f)
        val notaCiencias = prefs.getFloat("notaMinimaCiencias", 10f)
        val notaPassagem = prefs.getFloat("notaMinimaPassagemClasse", 10f)
        val disciplinasObrigatorias = prefs.getStringSet("disciplinasObrigatoriasAdmissao", emptySet()) ?: emptySet()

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

        val ordemLista = mutableListOf<String>()
        val jsonOrdemStr = prefs.getString("ordemDisciplinasJson", null)
        if (!jsonOrdemStr.isNullOrEmpty()) {
            try {
                val jsonArr = JSONArray(jsonOrdemStr)
                for (i in 0 until jsonArr.length()) {
                    ordemLista.add(jsonArr.getString(i))
                }
            } catch (_: Exception) {}
        }

        val disciplinasExame: Set<String>? =
            if (prefs.contains("disciplinasComExame"))
                prefs.getStringSet("disciplinasComExame", emptySet())?.toSet() ?: emptySet()
            else null

        val tamanhoFonte = prefs.getInt("tamanhoFonteWord", 11)
        val espacamentoWord = prefs.getString("espacamentoLinhasWord", "1,15") ?: "1,15"
        val abreviarNomes = prefs.getBoolean("abreviarNomesMeio", true)
        val maiusculas = prefs.getBoolean("nomesEmMaiusculas", true)

        return ConfiguracaoPauta(
            turmaTemExames = temExames,
            anexarEstatistica = anexar,
            criterioAvaliado = avaliado,
            criterioExclusao = exclusao,
            incluirAreasLetrasCiencias = incluirAreas,
            formatoFolha = formato,
            notaMinimaLetras = notaLetras,
            notaMinimaCiencias = notaCiencias,
            notaMinimaPassagemClasse = notaPassagem,
            disciplinasObrigatoriasAdmissao = disciplinasObrigatorias,
            disciplinasComExame = disciplinasExame,
            ordemDisciplinas = ordemLista,
            notasMinimasPorDisciplina = mapaDisciplinas,
            tamanhoFonteWord = tamanhoFonte,
            espacamentoLinhasWord = espacamentoWord,
            abreviarNomesMeio = abreviarNomes,
            nomesEmMaiusculas = maiusculas
        )
    }
}
