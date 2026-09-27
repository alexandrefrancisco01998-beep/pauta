package com.ap.pautaa

import android.content.Context
import android.util.Log
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.repositorio.NotaRepository
import com.ap.pautaa.sala.SalaManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * TurmaOnlineManager Refatorado
 *
 * Garante idempotência (sem duplicação ao re-publicar) usando IDs determinísticos
 * baseados no banco SQLite local e executa inserções via WriteBatch.
 */
class TurmaOnlineManager(
    private val context: Context,
    private val appDatabase: AppDatabase,
    private val alunoHelper: AlunoHelper
) {
    companion object {
        private const val TAG = "TurmaOnlineManager"
    }

    private val firestore   = FirebaseFirestore.getInstance()
    private val salaManager = SalaManager(context)

    fun publicarTurma(
        turma: Turma,
        onProgresso: (mensagem: String) -> Unit = {},
        onSucesso: (codigoSala: String) -> Unit,
        onErro: (mensagem: String) -> Unit
    ) {
        if (FirebaseAuth.getInstance().currentUser == null) {
            onErro(context.getString(R.string.online_erro_nao_autenticado))
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // ── 1. Validar Alunos ────────────────────────────────────────
                val alunos = try {
                    alunoHelper.getAlunosByTurma(turma.id)
                } catch (e: Exception) { emptyList() }

                if (alunos.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onErro(context.getString(R.string.online_erro_sem_alunos))
                    }
                    return@launch
                }

                // ── 2. Validar Disciplinas ───────────────────────────────────
                val disciplinas = try {
                    appDatabase.disciplinaDao().buscarPorTurmaIdSync(turma.id)
                } catch (e: Exception) { emptyList() }

                if (disciplinas.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onErro(context.getString(R.string.online_erro_sem_disciplinas))
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    onProgresso(context.getString(R.string.online_progresso_criar_sala))
                }

                // ── 3. Obter ou Criar Sala ───────────────────────────────────
                val existente = buscarSalaExistente(turma.id)
                val salaId: String
                val codigoSala: String

                if (existente != null) {
                    salaId     = existente.first
                    codigoSala = existente.second
                    Log.d(TAG, "Sala existente re-utilizada: $salaId")

                    corrigerViculoEscolaSeNecessario(salaId)
                } else {
                    val resultado = salaManager.criarSala(
                        nome      = turma.nome ?: context.getString(R.string.online_turma_sem_nome),
                        classe    = turma.classe ?: "",
                        descricao = turma.descricao ?: "",
                        cor       = turma.cor ?: "bottom_nav_glow"
                    )

                    if (resultado.isFailure) {
                        withContext(Dispatchers.Main) {
                            onErro(context.getString(R.string.online_erro_criar_sala, resultado.exceptionOrNull()?.message ?: ""))
                        }
                        return@launch
                    }

                    val sala   = resultado.getOrThrow()
                    salaId     = sala.id
                    codigoSala = sala.codigo

                    marcarTurmaPublicada(turma.id, salaId, codigoSala)
                }

                val salaRef = firestore.collection("salas").document(salaId)

                // ── 4. Publicar Disciplinas e Alunos em Batch (Idempotente) ───
                withContext(Dispatchers.Main) {
                    onProgresso(context.getString(R.string.online_progresso_sincronizar))
                }

                val batch = firestore.batch()
                val notaRepository = NotaRepository(context)

                // 4a. Disciplinas com ID determinístico
                for (disc in disciplinas) {
                    val discDocId = "disc_${disc.id}"
                    val discRef = salaRef.collection("disciplinas").document(discDocId)

                    val data = hashMapOf(
                        "nome"          to (disc.nome ?: ""),
                        "professor"     to (disc.prof ?: ""),
                        "cargaHoraria"  to (disc.nomecarga ?: ""),
                        "descricao"     to (disc.descricao ?: ""),
                        "criadoEm"      to System.currentTimeMillis()
                    )
                    batch.set(discRef, data, SetOptions.merge())
                }

                // 4b. Alunos com ID determinístico
                for (aluno in alunos) {
                    val alunoDocId = "aluno_${aluno.id}"
                    val alunoRef = salaRef.collection("alunos").document(alunoDocId)

                    val alunoData = hashMapOf(
                        "nome"            to (aluno.nome ?: ""),
                        "genero"          to (aluno.genero ?: "M"),
                        "idade"           to (aluno.idade ?: 0),
                        "numero"          to (aluno.numero ?: 0),
                        "temDeficiencia"  to (aluno.temDeficiencia ?: false),
                        "tipoDeficiencia" to (aluno.tipoDeficiencia ?: ""),
                        "ehOrfao"         to (aluno.ehOrfao ?: false),
                        "tipoOrfao"       to (aluno.tipoOrfao ?: ""),
                        "criadoEm"        to System.currentTimeMillis()
                    )
                    batch.set(alunoRef, alunoData, SetOptions.merge())

                    // 4c. Notas do aluno
                    for (disc in disciplinas) {
                        val discDocId = "disc_${disc.id}"
                        val notasMap = try {
                            notaRepository.getNotasByAlunoAndDisciplina(
                                alunoId      = aluno.id,
                                disciplinaId = disc.id
                            )
                        } catch (e: Exception) { emptyMap() }

                        if (notasMap.isNotEmpty()) {
                            val notasFirestore = notasMap
                                .mapKeys { (k, _) -> "campo_$k" }
                                .filterValues { it.isNotBlank() }

                            if (notasFirestore.isNotEmpty()) {
                                val notaRef = alunoRef.collection("notas").document(discDocId)
                                batch.set(notaRef, notasFirestore, SetOptions.merge())
                            }
                        }
                    }
                }

                // Executa todas as gravações de forma atômica
                batch.commit().await()

                Log.d(TAG, "Publicação síncrona/idempotente concluída com sucesso.")

                withContext(Dispatchers.Main) {
                    onSucesso(codigoSala)
                }

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao publicar turma", e)
                withContext(Dispatchers.Main) {
                    val msgInesperada = e.message ?: context.getString(R.string.online_erro_desconhecido)
                    onErro(context.getString(R.string.online_erro_inesperado, msgInesperada))
                }
            }
        }
    }

    private suspend fun corrigerViculoEscolaSeNecessario(salaId: String) {
        try {
            val doc = firestore.collection("salas").document(salaId).get().await()
            val escolaIdAtual = doc.getString("escolaId") ?: ""
            if (escolaIdAtual.isEmpty()) {
                val uid = FirebaseAuth.getInstance().currentUser?.uid
                val escolaIdProfessor = if (uid != null) {
                    firestore.collection("users").document(uid).get().await()
                        .getString("escolaVinculadaId") ?: ""
                } else ""

                if (escolaIdProfessor.isNotEmpty()) {
                    firestore.collection("salas").document(salaId)
                        .update("escolaId", escolaIdProfessor)
                        .await()
                    firestore.collection("escolas").document(escolaIdProfessor)
                        .update("turmasIds", com.google.firebase.firestore.FieldValue.arrayUnion(salaId))
                        .await()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao ajustar vínculo com a escola: ${e.message}")
        }
    }

    private suspend fun buscarSalaExistente(turmaId: Long): Pair<String, String>? {
        return try {
            val prefs       = context.getSharedPreferences("turma_online_map", Context.MODE_PRIVATE)
            val salaIdLocal = prefs.getString("sala_id_$turmaId", null)
            val codigoLocal = prefs.getString("sala_codigo_$turmaId", null)

            if (!salaIdLocal.isNullOrEmpty() && !codigoLocal.isNullOrEmpty()) {
                val doc = firestore.collection("salas").document(salaIdLocal).get().await()
                if (doc.exists() && doc.getBoolean("ativa") == true) {
                    return Pair(salaIdLocal, codigoLocal)
                }
            }

            val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return null
            val salas  = firestore.collection("salas")
                .whereEqualTo("criadorId", userId)
                .whereEqualTo("ativa", true)
                .whereEqualTo("turmaLocalId", turmaId)
                .get().await()

            if (!salas.isEmpty) {
                val doc    = salas.documents[0]
                val codigo = doc.getString("codigo") ?: return null
                marcarTurmaPublicada(turmaId, doc.id, codigo)
                return Pair(doc.id, codigo)
            }

            null
        } catch (e: Exception) {
            Log.w(TAG, "Erro ao buscar sala existente: ${e.message}")
            null
        }
    }

    private fun marcarTurmaPublicada(turmaId: Long, salaId: String, codigo: String) {
        try {
            context.getSharedPreferences("turma_online_map", Context.MODE_PRIVATE)
                .edit()
                .putString("sala_id_$turmaId", salaId)
                .putString("sala_codigo_$turmaId", codigo)
                .apply()

            firestore.collection("salas").document(salaId)
                .update("turmaLocalId", turmaId)
        } catch (e: Exception) {
            Log.w(TAG, "Erro ao guardar mapeamento: ${e.message}")
        }
    }
}