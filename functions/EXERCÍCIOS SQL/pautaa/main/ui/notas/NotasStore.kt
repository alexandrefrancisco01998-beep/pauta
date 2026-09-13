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
 * O NotasCache original guarda tudo em HashMap "burro" — ótimo para performance,
 * mas invisível para o Compose (não dispara recomposição). Este store espelha
 * o cache num SnapshotStateMap: qualquer ecrã que leia `valor(alunoId, campo)`
 * recompõe automaticamente quando esse valor muda, seja por escrita do próprio
 * utilizador, seja por um recálculo de MACS/MT.
 *
 * Nota importante: o NotaRepository já devolve TODOS os campos (0..17) de um
 * aluno de uma só vez — por isso só é preciso chamar `carregar()` UMA vez,
 * mesmo que o utilizador troque de trimestre/campo depois. Isto elimina o
 * recarregamento (e o "piscar" de loading) que existia no Fragment original
 * sempre que o dropdown de trimestre/campo mudava.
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

    // ── Pendências de sincronização remota ──────────────────────────────
    // Só entram aqui edições DIRETAS do professor (via `editar`). Valores
    // recalculados automaticamente (MACS/MT, via `gravarImediato`) nunca
    // entram — senão a notificação ao encarregado voltaria a ser genérica
    // ("3 notas atualizadas") em vez de apontar exatamente o campo editado.
    // Chave do mapa = "$alunoId:$campo", para o valor mais recente substituir
    // o anterior se o professor editar o mesmo campo várias vezes seguidas.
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
     * Atualiza o estado (UI reage já) e persiste localmente com debounce de 600ms.
     * Também marca a nota como pendente de sincronização remota — é o único
     * ponto de entrada do buffer que alimenta [sincronizarPendentes].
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
                // Previne vazamento de memória removendo a referência do Job do mapa
                debounceJobs.remove(chave)
            }
        }
        pendentes[chave] = NotaPendente(alunoId, alunoNome, campo, valor)
    }

    /**
     * Grava já, sem debounce e SEM entrar no buffer de pendências — usada só
     * para valores calculados automaticamente (MACS/MT). Estes nunca geram
     * notificação própria; a nota que os originou (ACS/AT) já notifica.
     */
    private fun gravarImediato(alunoId: Long, campo: Int, valor: String) {
        porAluno.getOrPut(alunoId) { mutableStateMapOf() }[campo] = valor
        scope.launch { cache.set(alunoId, disciplinaId, campo, valor) }
    }

    /** Recalcula MACS e MT de um trimestre e notifica o MTHelper (via callback). */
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

    /** Média final = média das 3 MTs (trimestres 1, 2 e 3). */
    override fun mediaFinal(alunoId: Long): Float? {
        val vals = listOf(5, 11, 17).mapNotNull { valor(alunoId, it).replace(",", ".").toFloatOrNull() }
        return if (vals.isNotEmpty()) round(vals.average().toFloat()) else null
    }

    /** Progresso de preenchimento — 9 campos "de entrada" (ACS1/2/3 + AT × 3 trimestres). */
    override fun progresso(alunoId: Long): Pair<Int, Int> {
        val relevantes = listOf(0, 1, 4, 6, 7, 10, 12, 13, 16)
        val preenchidos = relevantes.count { valor(alunoId, it).isNotEmpty() }
        return preenchidos to relevantes.size
    }

    /**
     * Envia ao backend todas as notas editadas pelo professor desde o último
     * envio (ou desde que o ecrã abriu), para o encarregado ser notificado
     * campo a campo.
     */
    fun sincronizarPendentes(
        turmaId: Long,
        turmaNome: String,
        codigoUnicoTurma: String?,
        disciplinaNome: String,
        codigoUnicoDisciplina: String?,
        professorNome: String,
        externalScope: CoroutineScope = scope
    ) {
        if (pendentes.isEmpty()) return

        val lote = pendentes.values.toList()
        pendentes.clear()

        externalScope.launch {
            try {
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
                // Devolve ao buffer sem apagar o que possa ter entrado entretanto.
                lote.forEach { n -> pendentes.putIfAbsent("${n.alunoId}:${n.campo}", n) }
            }
        }
    }
}

/** Abrevia nomes do meio: "Ana Paula Silva Nkomo" → "Ana P. S. Nkomo". */
fun abreviarNome(nome: String): String {
    val p = nome.trim().split("\\s+".toRegex())
    return when {
        p.size <= 2 -> nome
        else -> "${p.first()} ${p.subList(1, p.size - 1).joinToString(" ") { it.first().uppercaseChar() + "." }} ${p.last()}"
    }
}