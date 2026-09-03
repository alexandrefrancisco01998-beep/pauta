package com.ap.pautaa.escola.mapas

import com.ap.pautaa.Aluno
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class EstatisticaRepository(
    private val helper: EstatisticaHelper,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /**
     * Escuta a coleção do Firestore e atualiza o banco local sem travar a Main Thread.
     */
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
                
                // Mapeia os dados e faz o I/O do SQLite fora da Main Thread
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
}
