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

// Dados mínimos de perfil guardados em cache, para não reler o Firestore
private data class DadosPerfilSeguidor(
    val nome: String,
    val username: String,
    val fotoUrl: String,
    val contadores: String
)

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
    // Seguidor: dados do perfil para a linha abaixo
    val seguidorId: String = "",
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

    // Badge do sino: true quando há seguidor novo que o utilizador ainda não viu
    private val _temNovaNotificacao = MutableStateFlow(false)
    val temNovaNotificacao: StateFlow<Boolean> = _temNovaNotificacao

    private var followersListener: ValueEventListener? = null
    private var followersRef = uid?.let { database.getReference("users/$it/followers") }

    // Cache em memória dos perfis (Firestore) já lidos nesta sessão do ViewModel.
    // Evita reler no Firestore um perfil de seguidor que já foi buscado antes,
    // mesmo que o listener do RTDB dispare de novo (ex.: app volta do background).
    private val cachePerfis = mutableMapOf<String, DadosPerfilSeguidor>()

    // ids de seguidores já conhecidos nesta sessão, para saber quais são "novos"
    private var idsConhecidos: Set<String>? = null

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
                if (ids.isEmpty()) { actualizarSeguidores(emptyList(), snapshot); return }

                viewModelScope.launch {
                    try {
                        // Só vai ao Firestore buscar os ids que ainda não estão em cache.
                        // Isto evita releitura desnecessária: um listener do RTDB pode
                        // disparar várias vezes (ex.: reconexão) sem que a lista de
                        // seguidores tenha realmente mudado.
                        val idsPorBuscar = ids.filter { it !in cachePerfis }

                        if (idsPorBuscar.isNotEmpty()) {
                            val docs = idsPorBuscar.chunked(30).map { lote ->
                                async {
                                    try {
                                        firestore.collection("users")
                                            .whereIn(FieldPath.documentId(), lote)
                                            .get().await().documents
                                    } catch (_: Exception) { emptyList() }
                                }
                            }.awaitAll().flatten()

                            for (doc in docs) {
                                val nome = doc.getString("name") ?: continue
                                val username = doc.getString("username") ?: doc.getString("specialty") ?: ""
                                val fotoUrl = doc.getString("photoUrl") ?: ""
                                val turmas = doc.getLong("turmasCount")?.toInt() ?: 0
                                val seguidoresCount = doc.getLong("followersCount")?.toInt() ?: 0
                                val contadores = buildString {
                                    if (turmas > 0) append("$turmas ${if (turmas == 1) "turma" else "turmas"}")
                                    if (turmas > 0 && seguidoresCount > 0) append("   ")
                                    if (seguidoresCount > 0) append("$seguidoresCount ${if (seguidoresCount == 1) "seguidor" else "seguidores"}")
                                }
                                cachePerfis[doc.id] = DadosPerfilSeguidor(nome, username, fotoUrl, contadores)
                            }
                        }

                        val itens = ids.mapNotNull { followerId ->
                            val perfil = cachePerfis[followerId] ?: return@mapNotNull null
                            val tsMs = snapshot.child(followerId).child("timestamp")
                                .getValue(Long::class.java) ?: 0L

                            ItemNotificacao(
                                id                  = "seg_$followerId",
                                tipo                = TipoNotificacao.SEGUIDOR,
                                titulo              = "${perfil.nome} seguiu você",
                                tempoRelativo       = formatarTempoRelativo(tsMs),
                                seguidorId          = followerId,
                                seguidorNome        = perfil.nome,
                                seguidorUsername    = perfil.username,
                                seguidorFotoUrl     = perfil.fotoUrl,
                                seguidorContadores  = perfil.contadores
                            )
                        }.sortedByDescending { item ->
                            snapshot.child(item.seguidorId).child("timestamp")
                                .getValue(Long::class.java) ?: 0L
                        }

                        actualizarSeguidores(itens, snapshot, idsNovos = ids.toSet() - (idsConhecidos ?: emptySet()))
                    } catch (_: Exception) { actualizarSeguidores(emptyList(), snapshot) }
                }
            }
            override fun onCancelled(error: DatabaseError) { actualizarSeguidores(emptyList(), snapshot = null) }
        }
        ref.addValueEventListener(followersListener!!)
    }

    private fun actualizarSeguidores(
        novos: List<ItemNotificacao>,
        snapshot: DataSnapshot?,
        idsNovos: Set<String> = emptySet()
    ) {
        _notificacoes.value = novos + _notificacoes.value.filter { it.tipo != TipoNotificacao.SEGUIDOR }

        // Só acende o badge se já sabíamos quais eram os seguidores "conhecidos"
        // (ou seja, ignora a primeira carga, que não é novidade) e apareceu algum id novo.
        if (idsConhecidos != null && idsNovos.isNotEmpty()) {
            _temNovaNotificacao.value = true
        }
        if (snapshot != null) {
            idsConhecidos = snapshot.children.mapNotNull { it.key }.toSet()
        }
    }

    /** Chamar quando o utilizador abre o ecrã de notificações, para apagar o badge do sino. */
    fun marcarComoVistas() {
        _temNovaNotificacao.value = false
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
