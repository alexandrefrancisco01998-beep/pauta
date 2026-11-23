package com.ap.pautaa.main.ui.notificacoes

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.presenca.PresencaHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

// ---------------------------------------------------------------------------
// Modelo
// ---------------------------------------------------------------------------

enum class TipoNotificacao {
    SEGUIDOR,
    FALTA_EXCESSIVA,
    NOTA_NEGATIVA
}

data class ItemNotificacao(
    val id: String,
    val tipo: TipoNotificacao,
    val titulo: String,
    val descricao: String,
    val subtexto: String = "",
    val lida: Boolean = false
)

// ---------------------------------------------------------------------------
// ViewModel
// ---------------------------------------------------------------------------

class NotificacoesViewModel(app: Application) : AndroidViewModel(app) {

    private val database  = FirebaseDatabase.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val uid       = FirebaseAuth.getInstance().currentUser?.uid

    private val _notificacoes = MutableStateFlow<List<ItemNotificacao>>(emptyList())
    val notificacoes: StateFlow<List<ItemNotificacao>> = _notificacoes

    private val _carregando = MutableStateFlow(true)
    val carregando: StateFlow<Boolean> = _carregando

    // listener activo do Realtime Database — limpo em onCleared()
    private var followersListener: ValueEventListener? = null
    private var followersRef = uid?.let { database.getReference("users/$it/followers") }

    // limites configuráveis
    private val LIMITE_FALTAS_TOTAL   = 7
    private val LIMITE_FALTAS_SEGUIDAS = 5
    private val NOTA_MINIMA           = 10.0
    private val NOTAS_NEG_SEGUIDAS    = 3

    init {
        carregar()
    }

    fun carregar() {
        viewModelScope.launch {
            _carregando.value = true
            val faltas = carregarNotificacoesFaltas()
            val notas  = carregarNotificacoesNotas()
            // Seguidores chegam via listener em tempo real; enquanto não chegam mostramos faltas+notas
            _notificacoes.value = faltas + notas
            _carregando.value   = false
        }
        ouvirSeguidores()
    }

    // -----------------------------------------------------------------------
    // 1. Seguidores — Realtime Database: users/{uid}/followers
    //    Perfis em Firestore: users/{followerId}  (campos: name, specialty)
    //    Igual ao SeguidoresViewModel
    // -----------------------------------------------------------------------
    private fun ouvirSeguidores() {
        val uid = uid ?: return
        val ref = database.getReference("users/$uid/followers")
        followersRef = ref

        followersListener?.let { ref.removeEventListener(it) }

        followersListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val ids = snapshot.children.mapNotNull { it.key }
                if (ids.isEmpty()) {
                    actualizarSeguidores(emptyList())
                    return
                }

                viewModelScope.launch {
                    try {
                        // buscar perfis do Firestore em lotes de 30 (igual ao SeguidoresViewModel)
                        val lotes = ids.chunked(30)
                        val docs = lotes.map { lote ->
                            async {
                                try {
                                    firestore.collection("users")
                                        .whereIn(FieldPath.documentId(), lote)
                                        .get().await().documents
                                } catch (_: Exception) { emptyList() }
                            }
                        }.awaitAll().flatten().associateBy { it.id }

                        // Obter timestamp de cada seguidor (guardado no RTDB quando seguiu)
                        val itens = ids.mapNotNull { followerId ->
                            val doc  = docs[followerId] ?: return@mapNotNull null
                            val nome = doc.getString("name") ?: return@mapNotNull null
                            val tsMs = snapshot.child(followerId).child("timestamp")
                                .getValue(Long::class.java) ?: 0L
                            val specialty = doc.getString("specialty") ?: ""

                            ItemNotificacao(
                                id        = "seg_$followerId",
                                tipo      = TipoNotificacao.SEGUIDOR,
                                titulo    = "$nome seguiu‑te",
                                descricao = formatarTempoRelativo(tsMs),
                                subtexto  = specialty
                            )
                        }
                        // ordena os mais recentes primeiro (timestamp guardado no RTDB)
                        val ordenados = itens.sortedByDescending { item ->
                            val followerId = item.id.removePrefix("seg_")
                            snapshot.child(followerId).child("timestamp")
                                .getValue(Long::class.java) ?: 0L
                        }
                        actualizarSeguidores(ordenados)
                    } catch (_: Exception) {
                        actualizarSeguidores(emptyList())
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                actualizarSeguidores(emptyList())
            }
        }

        ref.addValueEventListener(followersListener!!)
    }

    /** Substitui apenas os itens do tipo SEGUIDOR na lista, preservando faltas e notas. */
    private fun actualizarSeguidores(novos: List<ItemNotificacao>) {
        _notificacoes.value = novos +
                _notificacoes.value.filter { it.tipo != TipoNotificacao.SEGUIDOR }
    }

    // -----------------------------------------------------------------------
    // 2. Faltas — PresencaHelper (SQLite) + AlunoHelper (SQLite) + TurmaDao (Room)
    // -----------------------------------------------------------------------
    private suspend fun carregarNotificacoesFaltas(): List<ItemNotificacao> {
        val ctx           = getApplication<Application>()
        val presencaHelper = PresencaHelper(ctx)
        val alunoHelper   = AlunoHelper(ctx)
        val turmas        = try { AppDatabase.getDatabase(ctx).turmaDao().getAllTurmas() }
                           catch (_: Exception) { emptyList() }

        val resultado = mutableListOf<ItemNotificacao>()

        for (turma in turmas) {
            val alunos      = alunoHelper.getAlunosByTurma(turma.id)
            val presencaMap = presencaHelper.getPresencaTurma(turma.id)

            for (aluno in alunos) {
                val diasFalta = presencaMap.entries
                    .filter { it.key.startsWith("${aluno.id}_") && !it.value }
                    .map { it.key.substringAfter("_").toLongOrNull() ?: 0L }
                    .sorted()

                val totalFaltas = diasFalta.size

                if (totalFaltas > LIMITE_FALTAS_TOTAL) {
                    resultado += ItemNotificacao(
                        id        = "falta_total_${aluno.id}_${turma.id}",
                        tipo      = TipoNotificacao.FALTA_EXCESSIVA,
                        titulo    = "${aluno.nome} tem $totalFaltas faltas",
                        descricao = "Turma ${turma.nome}",
                        subtexto  = "Acima do limite de $LIMITE_FALTAS_TOTAL faltas permitidas"
                    )
                    continue
                }

                val maxSeguidas = contarFaltasMaxSeguidas(diasFalta)
                if (maxSeguidas >= LIMITE_FALTAS_SEGUIDAS) {
                    resultado += ItemNotificacao(
                        id        = "falta_seg_${aluno.id}_${turma.id}",
                        tipo      = TipoNotificacao.FALTA_EXCESSIVA,
                        titulo    = "${aluno.nome} — $maxSeguidas faltas seguidas",
                        descricao = "Turma ${turma.nome}",
                        subtexto  = "Ausente em $maxSeguidas dias lectivos consecutivos"
                    )
                }
            }
        }
        return resultado
    }

    /** Maior sequência de faltas em dias consecutivos (tolerando fins-de-semana). */
    private fun contarFaltasMaxSeguidas(diasOrdenados: List<Long>): Int {
        if (diasOrdenados.size < 2) return diasOrdenados.size
        val umDia      = 24 * 60 * 60 * 1000L
        val tolerancia = 4 * umDia   // até 4 dias de intervalo (fim-de-semana + feriado)
        var max = 1; var atual = 1
        for (i in 1 until diasOrdenados.size) {
            val diff = diasOrdenados[i] - diasOrdenados[i - 1]
            if (diff in umDia..tolerancia) { atual++; if (atual > max) max = atual }
            else atual = 1
        }
        return max
    }

    // -----------------------------------------------------------------------
    // 3. Notas — NotaDao (Room) + TurmaDao (Room) + AlunoHelper (SQLite)
    // -----------------------------------------------------------------------
    private suspend fun carregarNotificacoesNotas(): List<ItemNotificacao> {
        val ctx        = getApplication<Application>()
        val alunoHelper = AlunoHelper(ctx)
        val appDb      = AppDatabase.getDatabase(ctx)
        val turmas     = try { appDb.turmaDao().getAllTurmas() } catch (_: Exception) { emptyList() }
        val notaDao    = appDb.notaDao()

        val resultado = mutableListOf<ItemNotificacao>()

        for (turma in turmas) {
            val alunos = alunoHelper.getAlunosByTurma(turma.id)
            if (alunos.isEmpty()) continue

            // notas por aluno (disciplinaId == turma.id conforme o projecto)
            val notasPorAluno = alunos.associate { aluno ->
                val notas = try { notaDao.getNotasByAlunoId(aluno.id, turma.id) }
                            catch (_: Exception) { emptyList() }
                aluno.id to notas
                    .sortedBy { it.campoIndice }
                    .mapNotNull { it.valor.replace(",", ".").toDoubleOrNull() }
            }

            // a) N notas negativas seguidas
            for (aluno in alunos) {
                val valores   = notasPorAluno[aluno.id] ?: continue
                val negSeg    = contarNegativasSeguidas(valores)
                if (negSeg >= NOTAS_NEG_SEGUIDAS) {
                    resultado += ItemNotificacao(
                        id        = "nota_neg_${aluno.id}_${turma.id}",
                        tipo      = TipoNotificacao.NOTA_NEGATIVA,
                        titulo    = "${aluno.nome} — notas negativas seguidas",
                        descricao = "Turma ${turma.nome}",
                        subtexto  = "$negSeg avaliações consecutivas abaixo de ${NOTA_MINIMA.toInt()} valores"
                    )
                }
            }

            // b) Toda a turma passou menos um único aluno
            val comNotas      = alunos.filter { notasPorAluno[it.id]?.isNotEmpty() == true }
            if (comNotas.size >= 3) {
                val negativos = comNotas.filter { (notasPorAluno[it.id]?.last() ?: 0.0) < NOTA_MINIMA }
                if (negativos.size == 1 && comNotas.size - 1 >= 2) {
                    val excecao = negativos.first()
                    resultado += ItemNotificacao(
                        id        = "nota_exc_${excecao.id}_${turma.id}",
                        tipo      = TipoNotificacao.NOTA_NEGATIVA,
                        titulo    = "Toda a turma passou — excepto ${excecao.nome}",
                        descricao = "Turma ${turma.nome}",
                        subtexto  = "${excecao.nome} é o único aluno com nota abaixo de ${NOTA_MINIMA.toInt()}"
                    )
                }
            }
        }
        return resultado
    }

    private fun contarNegativasSeguidas(valores: List<Double>): Int {
        var max = 0; var atual = 0
        for (v in valores) { if (v < NOTA_MINIMA) { atual++; if (atual > max) max = atual } else atual = 0 }
        return max
    }

    // -----------------------------------------------------------------------
    // Utilitário: tempo relativo
    // -----------------------------------------------------------------------
    private fun formatarTempoRelativo(tsMs: Long): String {
        if (tsMs == 0L) return ""
        val diff = System.currentTimeMillis() - tsMs
        val min  = diff / 60_000
        val h    = diff / 3_600_000
        val d    = diff / 86_400_000
        return when {
            min < 1  -> "Agora mesmo"
            min < 60 -> "Há ${min} min"
            h   < 24 -> "Há ${h}h"
            d   == 1L-> "Ontem"
            else     -> "Há ${d} dias"
        }
    }

    override fun onCleared() {
        super.onCleared()
        followersListener?.let { followersRef?.removeEventListener(it) }
    }
}
