package com.ap.pautaa.main.ui.notas

import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.tasks.await

/**
 * Uma nota pendente de sincronizar com o backend — gerada só por edição
 * direta do professor (nunca por recálculo automático de MACS/MT).
 */
data class NotaPendente(
    val alunoId: Long,
    val alunoNome: String,
    val codigoUnicoAluno: String?,
    val campo: Int,
    val valorNovo: String
)

/**
 * Ponte fina para a Cloud Function `lancarNotasIndividuais` (região
 * us-central1, mesma região de `criarBackupTurma`).
 *
 * Responsabilidade única: serializar o lote e chamar a function. Não decide
 * QUANDO sincronizar — isso é do [NotasStore]/[NotaActivity].
 */
class NotasSyncRemoto(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("us-central1")
) {
    /**
     * Envia um lote de notas editadas pelo professor. Lança em caso de falha —
     * quem chama decide se tenta de novo, avisa o utilizador, ou ignora
     * silenciosamente (ver [NotasStore.sincronizarPendentes]).
     */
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
                    "valorNovo" to n.valorNovo
                ).apply {
                    // Fallback para o servidor — se o Firestore já tiver um
                    // codigoUnicoAluno gravado para este alunoId legado, ele
                    // prevalece (ver lancarNotasIndividuais.ts). Isto só ajuda
                    // quando o servidor AINDA não tem nada gravado (aluno
                    // recém-criado que nunca passou por um backup completo).
                    n.codigoUnicoAluno?.takeIf { it.isNotBlank() }?.let { put("codigoUnicoAluno", it) }
                }
            }
        ).apply {
            // Chave estável para o servidor localizar o documento certo na
            // nuvem — turmaId/disciplinaId (acima) são os IDs locais do
            // Room, que mudam a cada restauração e por isso não servem
            // mais como chave (ver criarBackupTurma). Sem isto, o
            // lançamento de nota falhava silenciosamente para qualquer
            // turma já restaurada, porque a function não encontrava o
            // documento e a notificação ao encarregado nunca saía.
            codigoUnicoTurma?.takeIf { it.isNotBlank() }?.let { put("codigoUnicoTurma", it) }
            codigoUnicoDisciplina?.takeIf { it.isNotBlank() }?.let { put("codigoUnicoDisciplina", it) }
        }

        try {
            functions.getHttpsCallable("lancarNotasIndividuais").call(payload).await()
        } catch (e: FirebaseFunctionsException) {
            // Não bloqueante para o professor — a nota já está gravada localmente
            // (Room/SQLite) e no backup completo seguinte. Só a notificação em
            // tempo real ao encarregado é que fica pendente para o próximo envio.
            throw e
        }
    }
}