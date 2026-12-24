package com.ap.pautaa.main.ui.notas

import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.tasks.await

data class NotaPendente(
    val alunoId: Long,
    val alunoNome: String,
    val codigoUnicoAluno: String?,
    val campo: Int,
    val valorNovo: String,
    val operationId: String
)

class NotasSyncRemoto(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("us-central1")
) {
    suspend fun lancarNotas(
        turmaId: Long,
        turmaNome: String,
        codigoUnicoTurma: String?,
        disciplinaId: Long,
        disciplinaNome: String,
        codigoUnicoDisciplina: String?,
        professorNome: String,
        notas: List<NotaPendente>
    ) {
        if (notas.isEmpty()) return

        val payload = hashMapOf(
            "turmaId" to turmaId,
            "turmaNome" to turmaNome,
            "disciplinaId" to disciplinaId,
            "disciplinaNome" to disciplinaNome,
            "professorNome" to professorNome,
            "notas" to notas.map { n ->
                hashMapOf<String, Any>(
                    "alunoId" to n.alunoId,
                    "alunoNome" to n.alunoNome,
                    "campo" to n.campo,
                    "valorNovo" to n.valorNovo,
                    "operationId" to n.operationId
                ).apply {
                    n.codigoUnicoAluno?.takeIf { it.isNotBlank() }?.let { put("codigoUnicoAluno", it) }
                }
            }
        ).apply {
            codigoUnicoTurma?.takeIf { it.isNotBlank() }?.let { put("codigoUnicoTurma", it) }
            codigoUnicoDisciplina?.takeIf { it.isNotBlank() }?.let { put("codigoUnicoDisciplina", it) }
        }

        try {
            functions.getHttpsCallable("lancarNotasIndividuais").call(payload).await()
        } catch (e: FirebaseFunctionsException) {
            throw e
        }
    }
}
