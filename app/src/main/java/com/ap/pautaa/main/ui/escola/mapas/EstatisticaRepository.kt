package com.ap.pautaa.escola.mapas

import com.ap.pautaa.Aluno
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

class EstatisticaRepository(
    private val helper: EstatisticaHelper,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    fun escutarTurmaOnline(
        escolaId: String,
        turmaId: String,
        nomeTurma: String,
        classe: String,
        externalScope: CoroutineScope
    ): ListenerRegistration {
        
        externalScope.launch {
            helper.salvarTurma(escolaId, turmaId, nomeTurma, classe)
        }

        return firestore.collection("salas").document(turmaId).collection("alunos")
            .addSnapshotListener { snapshot, erro ->
                if (erro != null || snapshot == null) return@addSnapshotListener
                
                externalScope.launch {
                    val alunos = snapshot.documents.mapIndexed { index, doc ->
                        Aluno(
                            id = doc.id.hashCode().toLong(),
                            nome = doc.getString("nome") ?: "",
                            genero = doc.getString("genero") ?: "H",
                            idade = doc.getLong("idade")?.toInt() ?: 0,
                            disciplinaId = turmaId.hashCode().toLong(),
                            numero = index + 1,
                            temDeficiencia = doc.getBoolean("temDeficiencia") ?: false,
                            tipoDeficiencia = doc.getString("tipoDeficiencia") ?: "",
                            ehOrfao = doc.getBoolean("ehOrfao") ?: false,
                            tipoOrfao = doc.getString("tipoOrfao") ?: ""
                        )
                    }
                    helper.salvarAlunosDaTurma(escolaId, turmaId, alunos)
                }
            }
    }

    suspend fun obterEstatistica(escolaId: String): Map<EstatisticaHelper.TurmaCache, List<Aluno>> {
        return helper.getTodosAlunosDaEscola(escolaId)
    }

    /**
     * Fluxo reativo dos dados da escola: emite um novo snapshot do SQLite
     * sempre que o helper sinaliza uma escrita relevante para [escolaId]
     * (turma nova ou lista de alunos de uma turma atualizada).
     *
     * Isto resolve a corrida entre "registar os listeners do Firestore"
     * (assíncrono) e "ler o SQLite" (síncrono/pontual): em vez de ler uma
     * única vez logo após registar os listeners, a UI observa este flow e
     * recebe automaticamente cada atualização à medida que os dados chegam
     * do Firestore e são persistidos localmente.
     */
    fun observarEstatistica(escolaId: String): Flow<Map<EstatisticaHelper.TurmaCache, List<Aluno>>> {
        return helper.alteracoes
            .filter { it == escolaId }
            .map { helper.getTodosAlunosDaEscola(escolaId) }
    }
}
