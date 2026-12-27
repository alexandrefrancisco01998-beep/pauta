package com.ap.pautaa.main.ui.notas

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.ap.pautaa.entity.NotaPendenteEntity
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.util.NotaValidator
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import kotlin.math.round

/**
 * Equivalente a [NotasStore], mas para disciplinas de salas ONLINE (Firestore).
 * Mesma lógica de MACS/MT/progresso — só troca o [NotasCache] local pelo
 * [NotasCacheOnline], por isso é reutilizado o mesmo [NotaScreen] de UI.
 */
class NotasStoreOnline(
    private val cache: NotasCacheOnline,
    private val scope: CoroutineScope,
    context: Context,
    persistenceScope: CoroutineScope = scope
) : INotasStore {
    val porAluno = mutableStateMapOf<Long, SnapshotStateMap<Int, String>>()
    override var pronto by mutableStateOf(false)
        private set

    private val fmt = DecimalFormat("#0.0")
    private val debounceJobs = HashMap<String, Job>()
    private val queueWriter = NotasQueueWriter(context, persistenceScope)
    private var turmaId = -1L
    private var turmaNome = ""
    private var codigoUnicoTurma: String? = null
    private var disciplinaId = -1L
    private var disciplinaNome = ""
    private var codigoUnicoDisciplina: String? = null
    private var professorNome = ""
    private val codigosUnicosAluno = HashMap<Long, String?>()

    fun configurarContexto(
        turmaId: Long,
        turmaNome: String,
        codigoUnicoTurma: String?,
        disciplinaId: Long,
        disciplinaNome: String,
        codigoUnicoDisciplina: String?,
        professorNome: String
    ) {
        this.turmaId = turmaId
        this.turmaNome = turmaNome
        this.codigoUnicoTurma = codigoUnicoTurma
        this.disciplinaId = disciplinaId
        this.disciplinaNome = disciplinaNome
        this.codigoUnicoDisciplina = codigoUnicoDisciplina
        this.professorNome = professorNome
    }

    fun configurarCodigosUnicosAlunos(codigos: Map<Long, String?>) {
        codigosUnicosAluno.putAll(codigos)
    }

    suspend fun carregar(alunos: List<com.ap.pautaa.Aluno>) {
        pronto = false
        porAluno.clear()
        val alunoIds = alunos.map { it.id }
        if (alunoIds.isNotEmpty()) {
            cache.registarAlunos(alunos)
            cache.preCarregar(alunoIds)
            alunoIds.forEach { id ->
                val mapa = mutableStateMapOf<Int, String>()
                mapa.putAll(cache.getAluno(id))
                porAluno[id] = mapa
            }
        }
        pronto = true
    }

    override fun valor(alunoId: Long, campo: Int): String = porAluno[alunoId]?.get(campo) ?: ""

    /** Atualiza o estado (UI reage já) e persiste no Firestore com debounce de 600ms. */
    override fun editar(alunoId: Long, alunoNome: String, campo: Int, valor: String) {
        if (!NotaValidator.isNotaValida(valor)) {
            Log.w("NotasStoreOnline", "Nota inválida rejeitada: '$valor'")
            return
        }
        porAluno.getOrPut(alunoId) { mutableStateMapOf() }[campo] = valor
        val chave = "$alunoId:$campo"
        debounceJobs[chave]?.cancel()
        debounceJobs[chave] = scope.launch {
            try {
                delay(600L)
                cache.set(alunoId, campo, valor)
            } finally {
                debounceJobs.remove(chave)
            }
        }
        guardarNaFila(alunoId, alunoNome, campo, valor)
    }

    /** Grava os valores calculados localmente e os mantém na fila persistente. */
    private fun gravarImediato(alunoId: Long, campo: Int, valor: String) {
        porAluno.getOrPut(alunoId) { mutableStateMapOf() }[campo] = valor
        scope.launch { cache.set(alunoId, campo, valor) }
        guardarNaFila(alunoId, "", campo, valor)
    }

    private fun guardarNaFila(alunoId: Long, alunoNome: String, campo: Int, valor: String) {
        val codigoAluno = codigosUnicosAluno[alunoId]
        val turmaKey = codigoUnicoTurma?.takeIf { it.isNotBlank() } ?: turmaId.toString()
        val disciplinaKey =
            codigoUnicoDisciplina?.takeIf { it.isNotBlank() } ?: disciplinaId.toString()
        val alunoKey = codigoAluno?.takeIf { it.isNotBlank() } ?: alunoId.toString()
        queueWriter.guardar(
            NotaPendenteEntity(
                alunoId = alunoId,
                alunoNome = alunoNome,
                codigoUnicoAluno = codigoAluno,
                disciplinaId = disciplinaId,
                disciplinaNome = disciplinaNome,
                codigoUnicoDisciplina = codigoUnicoDisciplina,
                turmaId = turmaId,
                turmaNome = turmaNome,
                codigoUnicoTurma = codigoUnicoTurma,
                professorNome = professorNome,
                campo = campo,
                valorNovo = valor,
                queueKey = "online:$turmaKey:$disciplinaKey:$alunoKey:$campo"
            )
        )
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

    fun sincronizarPendentes(externalScope: CoroutineScope = scope) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        if (!ProStatusChecker.isPro(uid)) {
            Log.d("NotasStoreOnline", "Usuário sem plano ativo - cancelando envio de notas ao sair.")
            return
        }
        queueWriter.sincronizarQuandoPronto(externalScope)
    }
}
