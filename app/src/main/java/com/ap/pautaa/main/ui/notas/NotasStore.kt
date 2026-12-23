package com.ap.pautaa.main.ui.notas

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.entity.NotaPendenteEntity
import com.ap.pautaa.util.NotaValidator
import com.ap.pautaa.worker.NotasSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import kotlin.math.round

class NotasStore(
    private val cache: NotasCache,
    private val disciplinaId: Long,
    private val scope: CoroutineScope,
    private val context: Context? = null,
    private val syncRemoto: NotasSyncRemoto = NotasSyncRemoto()
) : INotasStore {
    val porAluno = mutableStateMapOf<Long, SnapshotStateMap<Int, String>>()
    override var pronto by mutableStateOf(false)
        private set

    private val fmt = DecimalFormat("#0.0")
    private val debounceJobs = HashMap<String, Job>()

    private var ctxTurmaId: Long = -1L
    private var ctxTurmaNome: String = ""
    private var ctxCodigoUnicoTurma: String? = null
    private var ctxDisciplinaNome: String = ""
    private var ctxCodigoUnicoDisciplina: String? = null
    private var ctxProfessorNome: String = ""

    private val codigosUnicosAluno = HashMap<Long, String?>()

    fun configurarContexto(
        turmaId: Long,
        turmaNome: String,
        codigoUnicoTurma: String?,
        disciplinaNome: String,
        codigoUnicoDisciplina: String?,
        professorNome: String
    ) {
        ctxTurmaId = turmaId
        ctxTurmaNome = turmaNome
        ctxCodigoUnicoTurma = codigoUnicoTurma
        ctxDisciplinaNome = disciplinaNome
        ctxCodigoUnicoDisciplina = codigoUnicoDisciplina
        ctxProfessorNome = professorNome
    }

    fun configurarCodigoUnicoAluno(alunoId: Long, codigoUnicoAluno: String?) {
        codigosUnicosAluno[alunoId] = codigoUnicoAluno
    }

    fun configurarCodigosUnicosAlunos(codigos: Map<Long, String?>) {
        codigosUnicosAluno.putAll(codigos)
    }

    private val pendentes = LinkedHashMap<String, NotaPendente>()

    private var autoSyncJob: Job? = null
    private val AUTO_SYNC_DEBOUNCE_MS = 4000L

    private fun agendarAutoSync() {
        autoSyncJob?.cancel()
        autoSyncJob = scope.launch {
            try {
                delay(AUTO_SYNC_DEBOUNCE_MS)
                sincronizarPendentes(
                    turmaId = ctxTurmaId,
                    turmaNome = ctxTurmaNome,
                    codigoUnicoTurma = ctxCodigoUnicoTurma,
                    disciplinaNome = ctxDisciplinaNome,
                    codigoUnicoDisciplina = ctxCodigoUnicoDisciplina,
                    professorNome = ctxProfessorNome
                )
            } finally {
                autoSyncJob = null
            }
        }
    }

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

    override fun editar(alunoId: Long, alunoNome: String, campo: Int, valor: String) {
        // Validação 0 a 20: Se o valor for inválido (ex: 111 ou letras), rejeita a edição.
        if (!NotaValidator.isNotaValida(valor)) {
            Log.w("NotasStore", "Nota inválida rejeitada: '$valor'")
            return
        }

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

        val nPendente = NotaPendente(
            alunoId = alunoId,
            alunoNome = alunoNome,
            codigoUnicoAluno = codigosUnicosAluno[alunoId],
            campo = campo,
            valorNovo = valor
        )
        pendentes[chave] = nPendente

        // Salva na fila persistente do Room (SQLite)
        context?.let { ctx ->
            scope.launch(Dispatchers.IO) {
                try {
                    val db = AppDatabase.getDatabase(ctx)
                    db.notaPendenteDao().insertOrUpdate(
                        NotaPendenteEntity(
                            alunoId = alunoId,
                            alunoNome = alunoNome,
                            codigoUnicoAluno = codigosUnicosAluno[alunoId],
                            disciplinaId = disciplinaId,
                            disciplinaNome = ctxDisciplinaNome,
                            codigoUnicoDisciplina = ctxCodigoUnicoDisciplina,
                            turmaId = ctxTurmaId,
                            turmaNome = ctxTurmaNome,
                            codigoUnicoTurma = ctxCodigoUnicoTurma,
                            professorNome = ctxProfessorNome,
                            campo = campo,
                            valorNovo = valor
                        )
                    )
                    NotasSyncWorker.agendar(ctx)
                } catch (e: Exception) {
                    Log.e("NotasStore", "Erro ao gravar nota_pendente no Room", e)
                }
            }
        }

        agendarAutoSync()
    }

    private fun gravarImediato(alunoId: Long, alunoNome: String, campo: Int, valor: String) {
        porAluno.getOrPut(alunoId) { mutableStateMapOf() }[campo] = valor
        scope.launch { cache.set(alunoId, disciplinaId, campo, valor) }

        // Também grava campos calculados (MACS/MT) na fila persistente
        context?.let { ctx ->
            scope.launch(Dispatchers.IO) {
                try {
                    val db = AppDatabase.getDatabase(ctx)
                    db.notaPendenteDao().insertOrUpdate(
                        NotaPendenteEntity(
                            alunoId = alunoId,
                            alunoNome = alunoNome,
                            codigoUnicoAluno = codigosUnicosAluno[alunoId],
                            disciplinaId = disciplinaId,
                            disciplinaNome = ctxDisciplinaNome,
                            codigoUnicoDisciplina = ctxCodigoUnicoDisciplina,
                            turmaId = ctxTurmaId,
                            turmaNome = ctxTurmaNome,
                            codigoUnicoTurma = ctxCodigoUnicoTurma,
                            professorNome = ctxProfessorNome,
                            campo = campo,
                            valorNovo = valor
                        )
                    )
                    NotasSyncWorker.agendar(ctx)
                } catch (e: Exception) {
                    Log.e("NotasStore", "Erro ao gravar nota calculada no Room", e)
                }
            }
        }
    }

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
        gravarImediato(alunoId, nome, base + 3, macsStr)

        val macs = macsStr.replace(",", ".").toFloatOrNull()
        val at = valor(alunoId, base + 4).replace(",", ".").toFloatOrNull()

        if (macs != null || at != null) {
            val mt = round(((macs ?: 0f) * 2f + (at ?: 0f)) / 3f)
            val mtStr = fmt.format(mt)
            gravarImediato(alunoId, nome, base + 5, mtStr)
            scope.launch { onMTAtualizada(alunoId, nome, trimestre, mt) }
        } else {
            gravarImediato(alunoId, nome, base + 5, "")
            scope.launch { onMTAtualizada(alunoId, nome, trimestre, null) }
        }
    }

    override fun mediaFinal(alunoId: Long): Float? {
        val vals = listOf(5, 11, 17).mapNotNull { valor(alunoId, it).replace(",", ".").toFloatOrNull() }
        return if (vals.isNotEmpty()) round(vals.average().toFloat()) else null
    }

    override fun progresso(alunoId: Long): Pair<Int, Int> {
        val relevantes = listOf(0, 1, 4, 6, 7, 10, 12, 13, 16)
        val preenchidos = relevantes.count { valor(alunoId, it).isNotEmpty() }
        return preenchidos to relevantes.size
    }

    fun sincronizarPendentes(
        turmaId: Long,
        turmaNome: String,
        codigoUnicoTurma: String?,
        disciplinaNome: String,
        codigoUnicoDisciplina: String?,
        professorNome: String,
        externalScope: CoroutineScope = scope
    ) {
        context?.let { ctx ->
            NotasSyncWorker.agendar(ctx)
        }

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
                Log.w("NotasStore", "Falha ao sincronizar notas — tentando de novo via WorkManager", e)
                lote.forEach { n -> pendentes.putIfAbsent("${n.alunoId}:${n.campo}", n) }
            }
        }
    }
}

fun abreviarNome(nome: String): String {
    val p = nome.trim().split("\\s+".toRegex())
    return when {
        p.size <= 2 -> nome
        else -> "${p.first()} ${p.subList(1, p.size - 1).joinToString(" ") { it.first().uppercaseChar() + "." }} ${p.last()}"
    }
}
