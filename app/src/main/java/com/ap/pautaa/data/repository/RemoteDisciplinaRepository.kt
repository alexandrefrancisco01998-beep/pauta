package com.ap.pautaa.data.repository

import com.ap.pautaa.domain.model.DisciplinaModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class RemoteDisciplinaRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : DisciplinaRepository {

    override fun getDisciplinas(parentId: String): Flow<List<DisciplinaModel>> = callbackFlow {
        val listener = firestore.collection("salas")
            .document(parentId)
            .collection("disciplinas")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val lista = snapshot?.documents?.mapNotNull { doc ->
                    val nome = doc.getString("nome")?.trim().orEmpty()
                    if (nome.isBlank()) return@mapNotNull null
                    DisciplinaModel(
                        id = doc.id,
                        nome = nome,
                        professor = doc.getString("professor") ?: "",
                        cargaHoraria = doc.getString("cargaHoraria") ?: "",
                        detalhes = doc.getString("descricao") ?: ""
                    )
                } ?: emptyList()
                trySend(lista)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun adicionarDisciplina(parentId: String, disciplina: DisciplinaModel): Result<Unit> = runCatching {
        val data = hashMapOf(
            "nome" to disciplina.nome,
            "professor" to disciplina.professor,
            "cargaHoraria" to disciplina.cargaHoraria,
            "descricao" to disciplina.detalhes,
            "criadorId" to auth.currentUser?.uid,
            "criadoEm" to System.currentTimeMillis()
        )
        firestore.collection("salas")
            .document(parentId)
            .collection("disciplinas")
            .add(data)
            .await()
    }

    override suspend fun atualizarDisciplina(parentId: String, disciplina: DisciplinaModel): Result<Unit> = runCatching {
        val updates = hashMapOf<String, Any>(
            "nome" to disciplina.nome,
            "professor" to disciplina.professor,
            "cargaHoraria" to disciplina.cargaHoraria,
            "descricao" to disciplina.detalhes
        )
        firestore.collection("salas")
            .document(parentId)
            .collection("disciplinas")
            .document(disciplina.id)
            .update(updates)
            .await()
    }

    override suspend fun deletarDisciplina(parentId: String, disciplina: DisciplinaModel): Result<Unit> = runCatching {
        firestore.collection("salas")
            .document(parentId)
            .collection("disciplinas")
            .document(disciplina.id)
            .delete()
            .await()
    }
}