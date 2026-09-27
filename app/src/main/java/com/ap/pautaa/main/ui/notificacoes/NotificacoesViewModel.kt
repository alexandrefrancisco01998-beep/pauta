package com.ap.pautaa.main.ui.notificacoes

import android.app.Application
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
    // Linha de resumo: "CodeATOES seguiu você"
    val titulo: String,
    // Tempo relativo: "23d"
    val tempoRelativo: String = "",
    // Faltas/Notas: contexto secundário
    val descricao: String = "",
    val subtexto: String = "",
    // Seguidor: dados do perfil para o card abaixo
    val seguidorNome: String = "",
    val seguidorUsername: String = "",
    val seguidorFotoUrl: String = "",
    val seguidorContadores: String = "",  // ex: "4 repositórios  1 seguidor"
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

    private var followersListener: ValueEventListener? = null
    private var followersRef = uid?.let { database.getReference("users/$it/followers") }

    private val LIMITE_FALTAS_TOTAL    = 7
    private val LIMITE_FALTAS_SEGUIDAS = 5
    private val NOTA_MINIMA            = 10.0
    private val NOTAS_NEG_SEGUIDAS     = 3

    init { carregar() }

    fun carregar() {
        viewModelScope.launch {
            _carregando.value = true
            val faltas = carregarNotificacoesFaltas()
            val notas  = carregarNotificacoesNotas()
            _notificacoes.value = faltas + notas
            _carregando.value   = false
        }
        ouvirSeguidores()
    }

    // -----------------------------------------------------------------------
    // 1. Seguidores — RTDB: users/{uid}/followers  +  Firestore: users/{id}
    // -----------------------------------------------------------------------
    private fun ouvirSeguidores() {
        val uid = uid ?: return
        val ref = database.getReference("users/$uid/followers")
        followersRef = ref
        followersListener?.let { ref.removeEventListener(it) }

        followersListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val ids = snapshot.children.mapNotNull { it.key }
                if (ids.isEmpty()) { actualizarSeguidores(emptyList()); return }

                viewModelScope.launch {
                    try {
                        val docs = ids.chunked(30).map { lote ->
                            async {
                                try {
                                    firestore.collection("users")
                                        .whereIn(FieldPath.documentId(), lote)
                                        .get().await().documents
                                } catch (_: Exception) { emptyList() }
                            }
                        }.awaitAll().flatten().associateBy { it.id }

                        val itens = ids.mapNotNull { followerId ->
                            val doc       = docs[followerId] ?: return@mapNotNull null
                            val nome      = doc.getString("name") ?: return@mapNotNull null
                            val username  = doc.getString("username") ?: doc.getString("specialty") ?: ""
                            val fotoUrl   = doc.getString("photoUrl") ?: ""
                            val turmas    = doc.getLong("turmasCount")?.toInt() ?: 0
                            val seguidores = doc.getLong("followersCount")?.toInt() ?: 0
                            val tsMs      = snapshot.child(followerId).child("timestamp")
                                .getValue(Long::class.java) ?: 0L

                            // Contadores: "4 turmas  1 seguidor"
                            val contadores = buildString {
                                if (turmas > 0) append("$turmas ${if (turmas == 1) "turma" else "turmas"}")
                                if (turmas > 0 && seguidores > 0) append("   ")
                                if (seguidores > 0) append("$seguidores ${if (seguidores == 1) "seguidor" else "seguidores"}")
                            }

                            ItemNotificacao(
                                id                  = "seg_$followerId",
                                tipo                = TipoNotificacao.SEGUIDOR,
                                titulo              = "$nome seguiu você",
                                tempoRelativo       = formatarTempoRelativo(tsMs),
                                seguidorNome        = nome,
                                seguidorUsername    = username,
                                seguidorFotoUrl     = fotoUrl,
                                seguidorContadores  = contadores
                            )
                        }.sortedByDescending { item ->
                            val followerId = item.id.removePrefix("seg_")
                            snapshot.child(followerId).child("timestamp")
                                .getValue(Long::class.java) ?: 0L
                        }

                        actualizarSeguidores(itens)
                    } catch (_: Exception) { actualizarSeguidores(emptyList()) }
                }
            }
            override fun onCancelled(error: DatabaseError) { actualizarSeguidores(emptyList()) }
        }
        ref.addValueEventListener(followersListener!!)
    }

    private fun actualizarSeguidores(novos: List<ItemNotificacao>) {
        _notificacoes.value = novos + _notificacoes.value.filter { it.tipo != TipoNotificacao.SEGUIDOR }
    }

    // -----------------------------------------------------------------------
    // 2. Faltas
    // -----------------------------------------------------------------------
    private suspend fun carregarNotificacoesFaltas(): List<ItemNotificacao> {
        val ctx            = getApplication<Application>()
        val presencaHelper = PresencaHelper(ctx)
        val alunoHelper    = AlunoHelper(ctx)
        val turmas         = try { AppDatabase.getDatabase(ctx).turmaDao().getAllTurmas() }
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

                if (diasFalta.size > LIMITE_FALTAS_TOTAL) {
                    resultado += ItemNotificacao(
                        id          = "falta_total_${aluno.id}_${turma.id}",
                        tipo        = TipoNotificacao.FALTA_EXCESSIVA,
                        titulo      = "${aluno.nome} tem ${diasFalta.size} faltas",
                        descricao   = "Turma ${turma.nome}",
                        subtexto    = "Acima do limite de $LIMITE_FALTAS_TOTAL faltas permitidas"
                    )
                    continue
                }

                val maxSeg = contarFaltasMaxSeguidas(diasFalta)
                if (maxSeg >= LIMITE_FALTAS_SEGUIDAS) {
                    resultado += ItemNotificacao(
                        id          = "falta_seg_${aluno.id}_${turma.id}",
                        tipo        = TipoNotificacao.FALTA_EXCESSIVA,
                        titulo      = "${aluno.nome} — $maxSeg faltas seguidas",
                        descricao   = "Turma ${turma.nome}",
                        subtexto    = "Ausente em $maxSeg dias lectivos consecutivos"
                    )
                }
            }
        }
        return resultado
    }

    private fun contarFaltasMaxSeguidas(dias: List<Long>): Int {
        if (dias.size < 2) return dias.size
        val umDia = 24 * 60 * 60 * 1000L
        val tol   = 4 * umDia
        var max = 1; var atual = 1
        for (i in 1 until dias.size) {
            val d = dias[i] - dias[i - 1]
            if (d in umDia..tol) { atual++; if (atual > max) max = atual } else atual = 1
        }
        return max
    }

    // -----------------------------------------------------------------------
    // 3. Notas
    // -----------------------------------------------------------------------
    private suspend fun carregarNotificacoesNotas(): List<ItemNotificacao> {
        val ctx        = getApplication<Application>()
        val alunoHelper = AlunoHelper(ctx)
        val appDb      = AppDatabase.getDatabase(ctx)
        val turmas     = try { appDb.turmaDao().getAllTurmas() } catch (_: Exception) { emptyList() }
        val notaDao    = appDb.notaDao()
        val resultado  = mutableListOf<ItemNotificacao>()

        for (turma in turmas) {
            val alunos = alunoHelper.getAlunosByTurma(turma.id)
            if (alunos.isEmpty()) continue

            val notasPorAluno = alunos.associate { aluno ->
                val notas = try { notaDao.getNotasByAlunoId(aluno.id, turma.id) } catch (_: Exception) { emptyList() }
                aluno.id to notas.sortedBy { it.campoIndice }
                    .mapNotNull { it.valor.replace(",", ".").toDoubleOrNull() }
            }

            for (aluno in alunos) {
                val vals = notasPorAluno[aluno.id] ?: continue
                val neg  = contarNegativasSeguidas(vals)
                if (neg >= NOTAS_NEG_SEGUIDAS) {
                    resultado += ItemNotificacao(
                        id        = "nota_neg_${aluno.id}_${turma.id}",
                        tipo      = TipoNotificacao.NOTA_NEGATIVA,
                        titulo    = "${aluno.nome} — notas negativas seguidas",
                        descricao = "Turma ${turma.nome}",
                        subtexto  = "$neg avaliações consecutivas abaixo de ${NOTA_MINIMA.toInt()} valores"
                    )
                }
            }

            val comNotas  = alunos.filter { notasPorAluno[it.id]?.isNotEmpty() == true }
            if (comNotas.size >= 3) {
                val negativos = comNotas.filter { (notasPorAluno[it.id]?.last() ?: 0.0) < NOTA_MINIMA }
                if (negativos.size == 1 && comNotas.size - 1 >= 2) {
                    val exc = negativos.first()
                    resultado += ItemNotificacao(
                        id        = "nota_exc_${exc.id}_${turma.id}",
                        tipo      = TipoNotificacao.NOTA_NEGATIVA,
                        titulo    = "Toda a turma passou — excepto ${exc.nome}",
                        descricao = "Turma ${turma.nome}",
                        subtexto  = "${exc.nome} é o único com nota abaixo de ${NOTA_MINIMA.toInt()}"
                    )
                }
            }
        }
        return resultado
    }

    private fun contarNegativasSeguidas(vals: List<Double>): Int {
        var max = 0; var atual = 0
        for (v in vals) { if (v < NOTA_MINIMA) { atual++; if (atual > max) max = atual } else atual = 0 }
        return max
    }

    // -----------------------------------------------------------------------
    // Tempo relativo curto (estilo GitHub: "23d", "2h", "5min")
    // -----------------------------------------------------------------------
    private fun formatarTempoRelativo(tsMs: Long): String {
        if (tsMs == 0L) return ""
        val diff = System.currentTimeMillis() - tsMs
        val min  = diff / 60_000
        val h    = diff / 3_600_000
        val d    = diff / 86_400_000
        return when {
            min < 1  -> "agora"
            min < 60 -> "${min}min"
            h   < 24 -> "${h}h"
            else     -> "${d}d"
        }
    }

    override fun onCleared() {
        super.onCleared()
        followersListener?.let { followersRef?.removeEventListener(it) }
    }
}
