package com.ap.pautaa.main.ui.notas

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import kotlin.math.round

/**
 * Camada reativa sobre o [NotasCache].
 * 
 * Gerencia o estado local, o debounce de escrita e o buffer de pendências 
 * para sincronização remota com a Cloud Function `lancarNotasIndividuais`.
 */
class NotasStore(
    private val cache: NotasCache,
    private val disciplinaId: Long,
    private val scope: CoroutineScope,
    private val syncRemoto: NotasSyncRemoto = NotasSyncRemoto()
) : INotasStore {
    val porAluno = mutableStateMapOf<Long, SnapshotStateMap<Int, String>>()
    override var pronto by mutableStateOf(false)
        private set

    private val fmt = DecimalFormat("#0.0")
    private val debounceJobs = HashMap<String, Job>()

    // Buffer de edições diretas do professor aguardando sincronização remota
    private val pendentes = LinkedHashMap<String, NotaPendente>()

    suspend fun carregar(alunoIds: List<Long>) {
        pronto = false
        porAluno.clear()
        if (alunoIds.isNotEmpty()) {
            cache.preCarregar(alunoIds, disciplinaId)
            alunoIds.forEach { id ->
                val mapa = mutableStateMapOf<Int, String>()
                mapa.putAll(cache.getAluno(id))
                porAluno[id] = mapa
            }
        }
        pronto = true
    }

    override fun valor(alunoId: Long, campo: Int): String = porAluno[alunoId]?.get(campo) ?: ""

    /**
     * Atualiza o estado (UI reage já) e persiste localmente com debounce de 600ms[span_4](start_span)[span_4](end_span).
     */
    override fun editar(alunoId: Long, alunoNome: String, campo: Int, valor: String) {
        porAluno.getOrPut(alunoId) { mutableStateMapOf() }[campo] = valor
        val chave = "$alunoId:$campo"
        debounceJobs[chave]?.cancel()
        debounceJobs[chave] = scope.launch {
            try {
                delay(600L)
                cache.set(alunoId, disciplinaId, campo, valor)
            } finally {
                debounceJobs.remove(chave)
            }
        }
        pendentes[chave] = NotaPendente(alunoId, alunoNome, campo, valor)
    }

    /**
     * Grava já, sem debounce e SEM entrar no buffer de pendências (valores calculados MACS/MT)[span_5](start_span)[span_5](end_span).
     */
    private fun gravarImediato(alunoId: Long, campo: Int, valor: String) {
        porAluno.getOrPut(alunoId) { mutableStateMapOf() }[campo] = valor
        scope.launch { cache.set(alunoId, disciplinaId, campo, valor) }
    }

    /** Recalcula MACS e MT de um trimestre e notifica o MTHelper (via callback)[span_6](start_span)[span_6](end_span). */
    override fun recalcularTrimestre(
        alunoId: Long,
        nome: String,
        trimestre: Int,
        onMTAtualizada: suspend (alunoId: Long, nome: String, trimestre: Int, mt: Float?) -> Unit
    ) {
        val base = (trimestre - 1) * 6
        val acsVals = listOf(0, 1, 2).mapNotNull {
            valor(alunoId, base + it).replace(",", ".").toFloatOrNull()
        }
        val macsStr = if (acsVals.isNotEmpty()) fmt.format(acsVals.average()) else ""
        gravarImediato(alunoId, base + 3, macsStr)

        val macs = macsStr.replace(",", ".").toFloatOrNull()
        val at = valor(alunoId, base + 4).replace(",", ".").toFloatOrNull()

        if (macs != null || at != null) {
            val mt = round(((macs ?: 0f) * 2f + (at ?: 0f)) / 3f)
            val mtStr = fmt.format(mt)
            gravarImediato(alunoId, base + 5, mtStr)
            scope.launch { onMTAtualizada(alunoId, nome, trimestre, mt) }
        } else {
            gravarImediato(alunoId, base + 5, "")
            scope.launch { onMTAtualizada(alunoId, nome, trimestre, null) }
        }
    }

    /** Média final = média das 3 MTs (trimestres 1, 2 e 3)[span_7](start_span)[span_7](end_span). */
    override fun mediaFinal(alunoId: Long): Float? {
        val vals = listOf(5, 11, 17).mapNotNull { valor(alunoId, it).replace(",", ".").toFloatOrNull() }
        return if (vals.isNotEmpty()) round(vals.average().toFloat()) else null
    }

    /** Progresso de preenchimento — 9 campos "de entrada[span_8](start_span)"[span_8](end_span). */
    override fun progresso(alunoId: Long): Pair<Int, Int> {
        val relevantes = listOf(0, 1, 4, 6, 7, 10, 12, 13, 16)
        val preenchidos = relevantes.count { valor(alunoId, it).isNotEmpty() }
        return preenchidos to relevantes.size
    }

    /**
     * Envia ao backend todas as notas editadas pelo professor.
     * 
     * [Melhoria Estratégica]: Cancela debounces ativos e força a persistência local 
     * imediata antes de enviar à nuvem, prevenindo condições de corrida ao fechar o ecrã.
     */
    fun sincronizarPendentes(
        turmaId: Long,
        turmaNome: String,
        codigoUnicoTurma: String?,
        disciplinaId: Long,
        disciplinaNome: String,
        codigoUnicoDisciplina: String?,
        professorNome: String,
        externalScope: CoroutineScope = scope
    ) {
        if (pendentes.isEmpty()) return

        // Cancela esperas de debounce pendentes e limpa o mapa de jobs
        debounceJobs.values.forEach { it.cancel() }
        debounceJobs.clear()

        val lote = pendentes.values.toList()
        pendentes.clear()

        externalScope.launch {
            try {
                // Assegura que o cache local está atualizado com os valores finais do lote
                lote.forEach { n ->
                    cache.set(n.alunoId, disciplinaId, n.campo, n.valorNovo)
                }

                // Dispara a Cloud Function para notificar os encarregados
                syncRemoto.lancarNotas(
                    turmaId = turmaId,
                    turmaNome = turmaNome,
                    codigoUnicoTurma = codigoUnicoTurma,
                    disciplinaId = disciplinaId,
                    disciplinaNome = disciplinaNome,
                    codigoUnicoDisciplina = codigoUnicoDisciplina,
                    professorNome = professorNome,
                    notas = lote
                )
            } catch (e: Exception) {
                Log.w("NotasStore", "Falha ao sincronizar notas — tentando de novo no próximo envio", e)
                // Restaura os itens pendentes no buffer caso ocorra falha de rede[span_9](start_span)[span_9](end_span)
                lote.forEach { n -> pendentes.putIfAbsent("${n.alunoId}:${n.campo}", n) }
            }
        }
    }
}

/** Abrevia nomes do meio: "Ana Paula Silva Nkomo" → "Ana P. S. Nkomo[span_10](start_span)"[span_10](end_span). */
fun abreviarNome(nome: String): String {
    val p = nome.trim().split("\\s+".toRegex())
    return when {
        p.size <= 2 -> nome
        else -> "${p.first()} ${p.subList(1, p.size - 1).joinToString(" ") { it.first().uppercaseChar() + "." }} ${p.last()}"
    }
}
