package com.ap.pautaa.mapas.mapas

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

/**
 * Critério usado para decidir se um aluno está "avaliado" numa disciplina/trimestre.
 */
enum class CriterioAvaliado {
    /** Considera avaliado só quem tem a nota AT (Avaliação Trimestral) lançada. */
    APENAS_AT,

    /** Considera avaliado quem tem qualquer nota lançada no trimestre (MAC, NPP, AT...). */
    QUALQUER_NOTA_LANCADA
}

/**
 * Critério usado para decidir se a turma considera o aluno "aprovado" no fim do ano/trimestre.
 */
enum class CriterioAprovacao {
    /** Aprovado se a média geral (de todas as disciplinas) for >= mediaMinimaAprovacao. */
    MEDIA_GERAL,

    /** Aprovado se o nº de disciplinas negativas for <= maxDisciplinasNegativas. */
    MAX_DISCIPLINAS_NEGATIVAS,

    /** Aprovado apenas se TODAS as disciplinas tiverem nota >= notaMinimaPositiva. */
    TODAS_POSITIVAS
}

/**
 * Regras de avaliação de uma turma. Guardadas por turma, aplicadas nos 3 trimestres.
 * Os valores default replicam exatamente o comportamento antigo (fixo no código),
 * para que turmas sem configuração explícita continuem a calcular como antes.
 */
data class RegrasAvaliacaoTurma(
    val criterioAvaliado: CriterioAvaliado = CriterioAvaliado.APENAS_AT,
    val notaMinimaPositiva: Float = 7f,
    val criterioAprovacao: CriterioAprovacao = CriterioAprovacao.MEDIA_GERAL,
    val mediaMinimaAprovacao: Float = 7f,
    val maxDisciplinasNegativas: Int = 0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "criterioAvaliado" to criterioAvaliado.name,
        "notaMinimaPositiva" to notaMinimaPositiva,
        "criterioAprovacao" to criterioAprovacao.name,
        "mediaMinimaAprovacao" to mediaMinimaAprovacao,
        "maxDisciplinasNegativas" to maxDisciplinasNegativas
    )

    fun toJson(): String = JSONObject().apply {
        put("criterioAvaliado", criterioAvaliado.name)
        put("notaMinimaPositiva", notaMinimaPositiva)
        put("criterioAprovacao", criterioAprovacao.name)
        put("mediaMinimaAprovacao", mediaMinimaAprovacao)
        put("maxDisciplinasNegativas", maxDisciplinasNegativas)
    }.toString()

    companion object {
        fun fromMap(map: Map<String, Any?>?): RegrasAvaliacaoTurma {
            if (map == null) return RegrasAvaliacaoTurma()
            return RegrasAvaliacaoTurma(
                criterioAvaliado = (map["criterioAvaliado"] as? String)
                    ?.let { runCatching { CriterioAvaliado.valueOf(it) }.getOrNull() }
                    ?: CriterioAvaliado.APENAS_AT,
                notaMinimaPositiva = (map["notaMinimaPositiva"] as? Number)?.toFloat() ?: 7f,
                criterioAprovacao = (map["criterioAprovacao"] as? String)
                    ?.let { runCatching { CriterioAprovacao.valueOf(it) }.getOrNull() }
                    ?: CriterioAprovacao.MEDIA_GERAL,
                mediaMinimaAprovacao = (map["mediaMinimaAprovacao"] as? Number)?.toFloat() ?: 7f,
                maxDisciplinasNegativas = (map["maxDisciplinasNegativas"] as? Number)?.toInt() ?: 0
            )
        }

        fun fromJson(json: String?): RegrasAvaliacaoTurma {
            if (json.isNullOrBlank()) return RegrasAvaliacaoTurma()
            return try {
                val obj = JSONObject(json)
                RegrasAvaliacaoTurma(
                    criterioAvaliado = runCatching {
                        CriterioAvaliado.valueOf(obj.getString("criterioAvaliado"))
                    }.getOrDefault(CriterioAvaliado.APENAS_AT),
                    notaMinimaPositiva = obj.optDouble("notaMinimaPositiva", 7.0).toFloat(),
                    criterioAprovacao = runCatching {
                        CriterioAprovacao.valueOf(obj.getString("criterioAprovacao"))
                    }.getOrDefault(CriterioAprovacao.MEDIA_GERAL),
                    mediaMinimaAprovacao = obj.optDouble("mediaMinimaAprovacao", 7.0).toFloat(),
                    maxDisciplinasNegativas = obj.optInt("maxDisciplinasNegativas", 0)
                )
            } catch (e: Exception) {
                RegrasAvaliacaoTurma()
            }
        }
    }
}

/**
 * Persistência das regras de avaliação com suporte a uso offline.
 *
 * Estratégia:
 * - Fonte de verdade LOCAL: SharedPreferences (chave = turmaId). É o que a UI/lógica de
 *   negócio deve ler no dia a dia — funciona com ou sem rede, leitura síncrona e sem
 *   depender do estado interno do cache do Firebase.
 * - Firebase Realtime Database: usado para sincronizar entre dispositivos/sessões.
 *   Toda escrita bem-sucedida atualiza o Firebase e, em seguida, a cache local.
 *   Toda leitura tenta atualizar a cache local a partir do Firebase quando há rede;
 *   se não houver rede (ou o Firebase falhar/demorar), cai imediatamente para a cache local.
 * - Persistência nativa do RTDB (`setPersistenceEnabled` + `keepSynced`) fica habilitada
 *   como reforço, mas não é a fonte de verdade: não confiamos apenas nela porque uma
 *   leitura `.get()` pontual pode falhar/bloquear se o nó nunca foi observado antes.
 */
object RegrasAvaliacaoRepository {

    private const val NODE = "regras_avaliacao_turma"
    private const val PREFS_NAME = "regras_avaliacao_cache"
    private var persistenceConfigured = false

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Deve ser chamado uma vez (ex: na Application.onCreate) antes de qualquer uso do
     * FirebaseDatabase no app, para habilitar a persistência em disco do RTDB.
     */
    fun configurarPersistenciaFirebase() {
        if (persistenceConfigured) return
        persistenceConfigured = try {
            FirebaseDatabase.getInstance().setPersistenceEnabled(true)
            true
        } catch (e: Exception) {
            // Já habilitado anteriormente (lança IllegalStateException se chamado 2x) ou
            // instância já em uso — nesses casos apenas seguimos em frente.
            true
        }
    }

    private fun ref(turmaId: Long) =
        FirebaseDatabase.getInstance().getReference(NODE).child(turmaId.toString())

    private fun chaveCache(turmaId: Long): String = "turma_$turmaId"

    /**
     * Registra um listener chamado sempre que a cache local dessa turma mudar (seja por
     * `salvar` ou por `sincronizar`). Devolve o listener para permitir remoção posterior
     * via `pararDeObservar`, evitando vazamento de memória.
     * Chama o `onChange` uma vez de imediato com o valor atual em cache.
     */
    fun observar(
        context: Context,
        turmaId: Long,
        onChange: (RegrasAvaliacaoTurma) -> Unit
    ): SharedPreferences.OnSharedPreferenceChangeListener {
        val sp = prefs(context)
        val chave = chaveCache(turmaId)

        onChange(RegrasAvaliacaoTurma.fromJson(sp.getString(chave, null)))

        val listener = SharedPreferences.OnSharedPreferenceChangeListener { changed, key ->
            if (key == chave) {
                onChange(RegrasAvaliacaoTurma.fromJson(changed.getString(chave, null)))
            }
        }
        sp.registerOnSharedPreferenceChangeListener(listener)
        return listener
    }

    /** Remove um listener registrado por `observar`, evitando vazamento de memória. */
    fun pararDeObservar(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
    }

    /**
     * Leitura rápida e sempre disponível (offline-first): devolve o que estiver em cache local
     * imediatamente, de forma síncrona. Se nunca houve cache para essa turma, devolve os
     * defaults. Use esta função para a maioria dos casos de leitura na lógica de negócio.
     */
    fun buscarLocal(context: Context, turmaId: Long): RegrasAvaliacaoTurma {
        val json = prefs(context).getString(chaveCache(turmaId), null)
        return RegrasAvaliacaoTurma.fromJson(json)
    }

    /**
     * Tenta sincronizar a cache local com o Firebase (quando há rede) e retorna o valor
     * resultante. Se a leitura remota falhar por qualquer motivo (offline, timeout, nó
     * inexistente), devolve silenciosamente o que já está na cache local — nunca lança.
     *
     * Chame isto, por exemplo, ao abrir a tela de configuração de regras ou ao entrar na
     * turma, para tentar obter a versão mais recente sem bloquear o fluxo offline.
     */
    suspend fun sincronizar(context: Context, turmaId: Long): RegrasAvaliacaoTurma {
        val remoto = try {
            val snapshot = ref(turmaId).get().await()
            @Suppress("UNCHECKED_CAST")
            val map = snapshot.value as? Map<String, Any?>
            map?.let { RegrasAvaliacaoTurma.fromMap(it) }
        } catch (e: Exception) {
            null
        }

        if (remoto != null) {
            salvarCacheLocal(context, turmaId, remoto)
            return remoto
        }

        // Sem rede ou sem dado remoto: mantém o que já está local (defaults se for a 1ª vez).
        return buscarLocal(context, turmaId)
    }

    /**
     * Salva as regras: grava local imediatamente (disponível offline na hora) e tenta
     * propagar para o Firebase em seguida. Se o Firebase falhar (offline), a gravação
     * local já garantiu a persistência; o RTDB fará seu próprio retry interno quando a
     * conexão voltar, já que a escrita foi enfileirada pelo SDK (persistência habilitada).
     */
    suspend fun salvar(context: Context, turmaId: Long, regras: RegrasAvaliacaoTurma) {
        salvarCacheLocal(context, turmaId, regras)
        try {
            ref(turmaId).setValue(regras.toMap()).await()
        } catch (e: Exception) {
            // Offline: a escrita local já foi feita. O SDK do RTDB mantém a operação
            // pendente internamente (persistência habilitada) e reenvia ao reconectar;
            // não é necessário lançar nem bloquear o usuário aqui.
        }
    }

    private fun salvarCacheLocal(context: Context, turmaId: Long, regras: RegrasAvaliacaoTurma) {
        prefs(context).edit()
            .putString(chaveCache(turmaId), regras.toJson())
            .apply()
    }

    /**
     * Mantém a instância do Firebase sincronizada para esta turma mesmo sem listener ativo,
     * reforçando a cache nativa do RTDB. Opcional — a fonte de verdade real continua sendo
     * o SharedPreferences local.
     */
    fun manterSincronizado(turmaId: Long) {
        try {
            ref(turmaId).keepSynced(true)
        } catch (e: Exception) {
            // Sem efeito colateral relevante se falhar.
        }
    }
}




