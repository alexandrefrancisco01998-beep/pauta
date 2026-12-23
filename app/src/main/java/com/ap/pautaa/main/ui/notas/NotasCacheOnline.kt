package com.ap.pautaa.main.ui.notas

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Cache in-memory de todas as notas de uma disciplina de uma sala ONLINE.
 * Mesmo formato do [NotasCache] (Map<alunoId, Map<campoIndice, valorString>>),
 * mas a origem/destino é o Firestore em vez do SQLite local:
 *
 *   salas/{salaId}/alunos/{alunoFirestoreId}/notas/{disciplinaFirestoreId}
 *       campo_0 .. campo_17 : String
 *
 * Segue exatamente o esquema já usado pela Activity legada [NotaProf].
 */
class NotasCacheOnline(
    private val salaId: String,
    private val disciplinaFirestoreId: String,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val cache = HashMap<Long, HashMap<Int, String>>()

    // Mapeia alunoId (Long, derivado do hash do firestoreId) -> firestoreId real do aluno,
    // necessário para saber em qual documento gravar.
    private val firestoreIdPorAluno = HashMap<Long, String>()

    private companion object {
        const val TAMANHO_LOTE = 25
        const val TOTAL_CAMPOS = 18
    }

    /** Regista a correspondência alunoId -> firestoreId, usada antes de preCarregar/set. */
    fun registarAlunos(alunos: List<com.ap.pautaa.Aluno>) {
        alunos.forEach { aluno ->
            aluno.codigoUnicoAluno?.let { fid -> firestoreIdPorAluno[aluno.id] = fid }
        }
    }

    /** Carrega TODOS os alunos de uma vez, em lotes paralelos. Chamar em Dispatchers.IO. */
    suspend fun preCarregar(alunoIds: List<Long>) = withContext(Dispatchers.IO) {
        cache.clear()

        alunoIds.chunked(TAMANHO_LOTE).forEach { lote ->
            lote.map { id ->
                async { id to buscarNotasDoAluno(id) }
            }.awaitAll().forEach { (id, notas) -> cache[id] = notas }
        }
        Log.d("NotasCacheOnline", "Pré-carregadas notas online de ${alunoIds.size} alunos")
    }

    private suspend fun buscarNotasDoAluno(alunoId: Long): HashMap<Int, String> {
        val resultado = HashMap<Int, String>()
        val firestoreId = firestoreIdPorAluno[alunoId] ?: return resultado
        if (disciplinaFirestoreId.isBlank()) return resultado

        try {
            val doc = firestore.collection("salas")
                .document(salaId)
                .collection("alunos")
                .document(firestoreId)
                .collection("notas")
                .document(disciplinaFirestoreId)
                .get()
                .await()

            if (doc.exists()) {
                for (i in 0 until TOTAL_CAMPOS) {
                    val valor = doc.getString("campo_$i")
                    if (!valor.isNullOrEmpty()) resultado[i] = valor
                }
            }
        } catch (e: Exception) {
            Log.e("NotasCacheOnline", "Erro ao carregar notas do aluno $alunoId: ${e.message}")
        }
        return resultado
    }

    /** Lê valor de um campo. Nunca faz IO. */
    fun get(alunoId: Long, campo: Int): String =
        cache[alunoId]?.get(campo) ?: ""

    /** Atualiza cache e persiste no Firestore apenas se o valor tiver mudado. */
    suspend fun set(alunoId: Long, campo: Int, valor: String) {
        val valorAnterior = get(alunoId, campo)
        if (valor == valorAnterior) {
            // Nota não mudou — evita pedido de rede desnecessário ao Firestore.
            return
        }

        cache.getOrPut(alunoId) { HashMap() }[campo] = valor
        val firestoreId = firestoreIdPorAluno[alunoId] ?: return
        if (disciplinaFirestoreId.isBlank()) return

        withContext(Dispatchers.IO) {
            try {
                firestore.collection("salas")
                    .document(salaId)
                    .collection("alunos")
                    .document(firestoreId)
                    .collection("notas")
                    .document(disciplinaFirestoreId)
                    .set(mapOf("campo_$campo" to valor), com.google.firebase.firestore.SetOptions.merge())
                    .await()
            } catch (e: Exception) {
                Log.e("NotasCacheOnline", "Erro ao gravar nota (aluno=$alunoId, campo=$campo): ${e.message}")
            }
        }
    }

    /** Todos os valores de um aluno como mapa imutável. */
    fun getAluno(alunoId: Long): Map<Int, String> =
        cache[alunoId] ?: emptyMap()

    fun limpar() {
        cache.clear()
        firestoreIdPorAluno.clear()
    }
}
