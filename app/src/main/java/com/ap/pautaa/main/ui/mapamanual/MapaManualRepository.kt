package com.ap.pautaa.main.ui.mapamanual

import android.content.Context
import android.content.SharedPreferences
import com.ap.pautaa.mapas.mapas.ApAd
import com.ap.pautaa.mapas.mapas.LinhaNivelCumprimento
import com.ap.pautaa.mapas.mapas.NivelCumprimento
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Tudo o que é preciso para reconstruir o ecrã de Mapa Manual para um trimestre:
 * a configuração inicial, a tabela de Aproveitamento, as disciplinas (Tabela 2) e a
 * tabela de Nível de Cumprimento.
 */
data class MapaManualDados(
    val config: ConfiguracaoMapa,
    val aproveitamento: AproveitamentoManual,
    val disciplinas: List<DisciplinaManual>,
    val nivelCumprimento: NivelCumprimento
)

/**
 * Persistência do Mapa Manual em SharedPreferences (local ao dispositivo, sem
 * Firebase), seguindo o mesmo formato de acesso dos outros repositórios do app
 * (objeto com funções `suspend`, chamado a partir de `scope.launch { ... }` na UI).
 *
 * Cada trimestre (1, 2 ou 3) é guardado de forma independente sob a sua própria
 * chave, para que o utilizador possa alternar entre trimestres no ecrã sem perder
 * o que já preencheu nos outros.
 */
object MapaManualRepository {

    private const val PREFS_NAME = "mapa_manual_prefs"

    private const val CHAVE_CONFIG = "config"
    private const val CHAVE_APROVEITAMENTO = "aproveitamento"
    private const val CHAVE_DISCIPLINAS = "disciplinas"
    private const val CHAVE_NIVEL = "nivel_cumprimento"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun chave(base: String, trimestre: Int): String = "${base}_t$trimestre"

    // ── Serialização: ConfiguracaoMapa ─────────────────────────────────────────

    private fun ConfiguracaoMapa.toJson(): String = JSONObject().apply {
        put("nomeTurma", nomeTurma)
        put("numDisciplinas", numDisciplinas)
        put("numClasses", numClasses)
        put("trimestre", trimestre)
        put("nomesClasses", JSONArray(nomesClasses))
    }.toString()

    private fun configFromJson(json: String?): ConfiguracaoMapa? {
        if (json.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(json)
            val numClasses = obj.optInt("numClasses", 6)
            val nomesClassesJson = obj.optJSONArray("nomesClasses")
            val nomesClasses = if (nomesClassesJson != null) {
                (0 until nomesClassesJson.length()).map { i -> nomesClassesJson.optString(i, "") }
            } else {
                NOMES_CLASSES_PADRAO.take(numClasses)
            }
            ConfiguracaoMapa(
                nomeTurma = obj.optString("nomeTurma", ""),
                numDisciplinas = obj.optInt("numDisciplinas", 5),
                numClasses = numClasses,
                trimestre = obj.optInt("trimestre", 1),
                nomesClasses = nomesClasses
            )
        } catch (e: Exception) {
            null
        }
    }

    // ── Serialização: AproveitamentoManual ─────────────────────────────────────

    private fun AproveitamentoManual.toJson(): String = JSONObject().apply {
        put("matM", matM); put("matHM", matHM)
        put("entM", entM); put("entHM", entHM)
        put("desM", desM); put("desHM", desHM)
        put("transM", transM); put("transHM", transHM)
        put("outrosM", outrosM); put("outrosHM", outrosHM)
        put("avalM", avalM); put("avalHM", avalHM)
        put("posM", posM); put("posHM", posHM)
    }.toString()

    private fun aproveitamentoFromJson(json: String?): AproveitamentoManual {
        if (json.isNullOrBlank()) return AproveitamentoManual()
        return try {
            val obj = JSONObject(json)
            AproveitamentoManual(
                matM = obj.optInt("matM", 0), matHM = obj.optInt("matHM", 0),
                entM = obj.optInt("entM", 0), entHM = obj.optInt("entHM", 0),
                desM = obj.optInt("desM", 0), desHM = obj.optInt("desHM", 0),
                transM = obj.optInt("transM", 0), transHM = obj.optInt("transHM", 0),
                outrosM = obj.optInt("outrosM", 0), outrosHM = obj.optInt("outrosHM", 0),
                avalM = obj.optInt("avalM", 0), avalHM = obj.optInt("avalHM", 0),
                posM = obj.optInt("posM", 0), posHM = obj.optInt("posHM", 0)
            )
        } catch (e: Exception) {
            AproveitamentoManual()
        }
    }

    // ── Serialização: List<DisciplinaManual> ───────────────────────────────────

    private fun DisciplinaManual.toJson(): JSONObject = JSONObject().apply {
        put("nome", nome)
        put("avalM", avalM); put("avalHM", avalHM)
        put("posM", posM); put("posHM", posHM)
    }

    private fun disciplinaFromJson(obj: JSONObject): DisciplinaManual = DisciplinaManual(
        nome = obj.optString("nome", ""),
        avalM = obj.optInt("avalM", 0),
        avalHM = obj.optInt("avalHM", 0),
        posM = obj.optInt("posM", 0),
        posHM = obj.optInt("posHM", 0)
    )

    private fun List<DisciplinaManual>.toJsonArray(): String {
        val arr = JSONArray()
        forEach { arr.put(it.toJson()) }
        return arr.toString()
    }

    private fun disciplinasFromJson(json: String?): List<DisciplinaManual> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i -> disciplinaFromJson(arr.getJSONObject(i)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ── Serialização: NivelCumprimento ─────────────────────────────────────────

    private fun NivelCumprimento.toJson(): String {
        val arr = JSONArray()
        linhas.forEach { linha ->
            val obj = JSONObject()
            obj.put("disciplina", linha.disciplina)
            val classes = JSONArray()
            linha.porClasse.forEach { par ->
                classes.put(JSONObject().apply { put("ap", par.ap); put("ad", par.ad) })
            }
            obj.put("porClasse", classes)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun nivelCumprimentoFromJson(json: String?): NivelCumprimento {
        if (json.isNullOrBlank()) return NivelCumprimento()
        return try {
            val arr = JSONArray(json)
            val linhas = (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val classesJson = obj.optJSONArray("porClasse") ?: JSONArray()
                val porClasse = (0 until classesJson.length()).map { ci ->
                    val c = classesJson.getJSONObject(ci)
                    ApAd(c.optInt("ap", 0), c.optInt("ad", 0))
                }.toMutableList()
                LinhaNivelCumprimento(
                    disciplina = obj.optString("disciplina", ""),
                    porClasse = porClasse
                )
            }.toMutableList()
            NivelCumprimento(linhas)
        } catch (e: Exception) {
            NivelCumprimento()
        }
    }

    // ── Leitura ──────────────────────────────────────────────────────────────

    /**
     * Carrega os dados guardados para um trimestre. Devolve `null` se nunca foi
     * criado nenhum mapa manual para esse trimestre (ecrã deve mostrar o estado
     * vazio, convidando a criar o mapa).
     */
    suspend fun carregar(context: Context, trimestre: Int): MapaManualDados? =
        withContext(Dispatchers.IO) {
            val sp = prefs(context)
            val configJson = sp.getString(chave(CHAVE_CONFIG, trimestre), null)
            val config = configFromJson(configJson) ?: return@withContext null

            MapaManualDados(
                config = config,
                aproveitamento = aproveitamentoFromJson(
                    sp.getString(chave(CHAVE_APROVEITAMENTO, trimestre), null)
                ),
                disciplinas = disciplinasFromJson(
                    sp.getString(chave(CHAVE_DISCIPLINAS, trimestre), null)
                ),
                nivelCumprimento = nivelCumprimentoFromJson(
                    sp.getString(chave(CHAVE_NIVEL, trimestre), null)
                )
            )
        }

    // ── Escrita ──────────────────────────────────────────────────────────────

    /** Grava (ou substitui) a configuração do mapa para o trimestre indicado em `config.trimestre`. */
    suspend fun salvarConfig(context: Context, config: ConfiguracaoMapa) =
        withContext(Dispatchers.IO) {
            prefs(context).edit()
                .putString(chave(CHAVE_CONFIG, config.trimestre), config.toJson())
                .apply()
        }

    /** Grava a Tabela 1 (Aproveitamento Pedagógico) inteira para o trimestre. */
    suspend fun salvarAproveitamento(context: Context, trimestre: Int, aproveitamento: AproveitamentoManual) =
        withContext(Dispatchers.IO) {
            prefs(context).edit()
                .putString(chave(CHAVE_APROVEITAMENTO, trimestre), aproveitamento.toJson())
                .apply()
        }

    /** Grava a lista de disciplinas (Tabela 2) inteira para o trimestre. */
    suspend fun salvarDisciplinas(context: Context, trimestre: Int, disciplinas: List<DisciplinaManual>) =
        withContext(Dispatchers.IO) {
            prefs(context).edit()
                .putString(chave(CHAVE_DISCIPLINAS, trimestre), disciplinas.toJsonArray())
                .apply()
        }

    /**
     * Actualiza apenas uma disciplina (por índice) e regrava a lista completa —
     * simples porque o número de disciplinas de um mapa manual é pequeno e fixo
     * após a criação do mapa.
     */
    suspend fun salvarDisciplina(context: Context, trimestre: Int, indice: Int, disciplina: DisciplinaManual) =
        withContext(Dispatchers.IO) {
            val sp = prefs(context)
            val atuais = disciplinasFromJson(
                sp.getString(chave(CHAVE_DISCIPLINAS, trimestre), null)
            ).toMutableList()
            while (atuais.size <= indice) atuais.add(DisciplinaManual())
            atuais[indice] = disciplina
            sp.edit()
                .putString(chave(CHAVE_DISCIPLINAS, trimestre), atuais.toJsonArray())
                .apply()
        }

    /**
     * Actualiza apenas a célula (disciplina, classe) da tabela de Nível de
     * Cumprimento e regrava a tabela completa.
     */
    suspend fun salvarCelulaNivel(
        context: Context,
        trimestre: Int,
        discIndex: Int,
        classeIndex: Int,
        ap: Int,
        ad: Int,
        nomeDisciplina: String? = null
    ) = withContext(Dispatchers.IO) {
        val sp = prefs(context)
        val atual = nivelCumprimentoFromJson(
            sp.getString(chave(CHAVE_NIVEL, trimestre), null)
        )
        val linhas = atual.linhas
        // Garante que a linha da disciplina existe, mesmo que a tabela ainda
        // não tenha sido inicializada em disco (ex: mapa acabado de criar).
        while (linhas.size <= discIndex) {
            linhas.add(LinhaNivelCumprimento(disciplina = nomeDisciplina ?: ""))
        }
        if (nomeDisciplina != null) {
            linhas[discIndex] = linhas[discIndex].copy(disciplina = nomeDisciplina)
        }
        val porClasse = linhas[discIndex].porClasse
        while (porClasse.size <= classeIndex) porClasse.add(ApAd())
        porClasse[classeIndex] = ApAd(ap, ad)
        sp.edit()
            .putString(chave(CHAVE_NIVEL, trimestre), NivelCumprimento(linhas).toJson())
            .apply()
    }

    /** Grava a tabela de Nível de Cumprimento inteira — usado ao criar o mapa. */
    suspend fun salvarNivelCumprimento(context: Context, trimestre: Int, nivelCumprimento: NivelCumprimento) =
        withContext(Dispatchers.IO) {
            prefs(context).edit()
                .putString(chave(CHAVE_NIVEL, trimestre), nivelCumprimento.toJson())
                .apply()
        }

    /** Remove todos os dados guardados de um trimestre (não usado no fluxo actual, mas útil para reset). */
    suspend fun limpar(context: Context, trimestre: Int) =
        withContext(Dispatchers.IO) {
            prefs(context).edit()
                .remove(chave(CHAVE_CONFIG, trimestre))
                .remove(chave(CHAVE_APROVEITAMENTO, trimestre))
                .remove(chave(CHAVE_DISCIPLINAS, trimestre))
                .remove(chave(CHAVE_NIVEL, trimestre))
                .apply()
        }
}
