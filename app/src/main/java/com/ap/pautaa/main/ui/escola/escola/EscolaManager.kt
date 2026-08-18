package com.ap.pautaa.escola.escola

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

/**
 * EscolaManager — todas as operações de escrita/leitura de escola
 * passam agora por Firebase Functions (HTTPS Callable).
 *
 * Functions utilizadas:
 *  • criarEscola          → cria doc em /escolas e valida premium
 *  • adicionarProfessor   → adiciona professorId ao array professoresIds
 *  • removerProfessor     → remove professorId do array professoresIds
 *  • buscarEscolaDoPedagogico → retorna a escola onde o user é pedagógico
 *  • buscarProfessoresDaEscola → retorna lista de ProfessorStory
 *
 * Contexto mantido por compatibilidade com os pontos de chamada existentes.
 */
class EscolaManager(private val context: Context) {

    private val functions = FirebaseFunctions.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // 
    //  CRIAR ESCOLA
    // 

    /**
     * Delega a criação da escola à Function [criarEscola].
     *
     * A Function valida o status premium do utilizador, cria o documento
     * em /escolas, persiste o escolaVinculadaId no user e retorna o id gerado.
     *
     * Payload enviado:
     *  { nome, pedagogicoId, pedagogicoNome }
     *
     * Resposta esperada:
     *  { escolaId: String }
     */
    suspend fun criarEscola(escola: Escola): Result<String> {
        return try {
            val resultado = functions
                .getHttpsCallable("criarEscola")
                .call(
                    mapOf(
                        "nome" to escola.nome,
                        "pedagogicoId" to escola.pedagogicoId,
                        "pedagogicoNome" to escola.pedagogicoNome
                    )
                )
                .await()

            @Suppress("UNCHECKED_CAST")
            val data = resultado.getData() as? Map<String, Any>
                ?: return Result.failure(IllegalStateException("Resposta inválida da Function criarEscola"))

            val escolaId = data["escolaId"] as? String
                ?: return Result.failure(IllegalStateException("escolaId ausente na resposta"))

            Result.success(escolaId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 
    //  BUSCAR ESCOLA DO PEDAGÓGICO
    // 

    /**
     * Chama a Function [buscarEscolaDoUsuario] com flag pedagógico.
     *
     * Payload: { userId }
     * Resposta: { escola: {...} | null, isPedagogico: Boolean }
     */
    suspend fun buscarEscolaDoPedagogico(pedagogicoId: String): Result<Escola?> {
        return try {
            val resultado = functions
                .getHttpsCallable("buscarEscolaDoUsuario")
                .call(mapOf("userId" to pedagogicoId))
                .await()

            @Suppress("UNCHECKED_CAST")
            val data = resultado.getData() as? Map<String, Any>
                ?: return Result.failure(IllegalStateException("Resposta inválida"))

            val isPedagogico = data["isPedagogico"] as? Boolean ?: false
            if (!isPedagogico) return Result.success(null)

            val escolaMap = data["escola"] as? Map<String, Any>
                ?: return Result.success(null)

            Result.success(mapToEscola(escolaMap))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 
    //  ADICIONAR / REMOVER PROFESSOR
    // 

    /**
     * Chama a Function [adicionarProfessor].
     *
     * Payload: { escolaId, professorId }
     * Resposta: { sucesso: Boolean }
     */
    suspend fun adicionarProfessor(escolaId: String, professorId: String): Result<Unit> {
        return try {
            functions
                .getHttpsCallable("adicionarProfessor")
                .call(mapOf("escolaId" to escolaId, "professorId" to professorId))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Chama a Function [removerProfessor].
     *
     * Payload: { escolaId, professorId }
     * Resposta: { sucesso: Boolean }
     */
    suspend fun removerProfessor(escolaId: String, professorId: String): Result<Unit> {
        return try {
            functions
                .getHttpsCallable("removerProfessor")
                .call(mapOf("escolaId" to escolaId, "professorId" to professorId))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 
    //  BUSCAR PROFESSORES
    // 

    /**
     * Chama a Function [buscarProfessoresDaEscola].
     *
     * Payload: { professoresIds: [String] }
     * Resposta: { professores: [ { id, nome, foto, turma, vinculadoEscola } ] }
     */
    suspend fun buscarProfessoresDaEscola(professoresIds: List<String>): Result<List<com.ap.pautaa.escola.ProfessorStory>> {
        if (professoresIds.isEmpty()) return Result.success(emptyList())
        return try {
            val resultado = functions
                .getHttpsCallable("buscarProfessoresDaEscola")
                .call(mapOf("professoresIds" to professoresIds))
                .await()

            @Suppress("UNCHECKED_CAST")
            val data = resultado.getData() as? Map<String, Any>
                ?: return Result.failure(IllegalStateException("Resposta inválida"))

            val raw = data["professores"] as? List<Map<String, Any>> ?: return Result.success(emptyList())

            val professores = raw.mapNotNull { map ->
                runCatching {
                    com.ap.pautaa.escola.ProfessorStory(
                        id = map["id"] as? String ?: return@mapNotNull null,
                        nome = map["nome"] as? String ?: "",
                        foto = map["foto"] as? String ?: "",
                        turma = map["turma"] as? String ?: "",
                        email = map["email"] as? String ?: "",
                        vinculadoEscola = map["vinculadoEscola"] as? Boolean ?: false
                    )
                }.getOrNull()
            }
            Result.success(professores)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 
    //  PARSER INTERNO
    // 

    @Suppress("UNCHECKED_CAST")
    private fun mapToEscola(map: Map<String, Any>): Escola = Escola(
        id = map["id"] as? String ?: "",
        nome = map["nome"] as? String ?: "",
        pedagogicoId = map["pedagogicoId"] as? String ?: "",
        pedagogicoNome = map["pedagogicoNome"] as? String ?: "",
        professoresIds = (map["professoresIds"] as? List<String>) ?: emptyList(),
        pedagogicosIds = (map["pedagogicosIds"] as? List<String>) ?: emptyList(),
        membrosVinculadosIds = (map["membrosVinculadosIds"] as? List<String>) ?: emptyList(),
        ultimaSincronizacao = (map["ultimaSincronizacao"] as? Number)?.toLong(),
        dataCriacao = (map["dataCriacao"] as? Number)?.toLong() ?: System.currentTimeMillis()
    )
}