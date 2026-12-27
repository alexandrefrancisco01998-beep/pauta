package com.ap.pautaa.escola.escola

import android.content.Context
import com.ap.pautaa.R
import com.ap.pautaa.escola.ProfessorStory
import com.ap.pautaa.pro.Feature
import com.ap.pautaa.pro.ProStatusChecker
import com.ap.pautaa.pro.SubscriptionPolicyEngine
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

class EscolaManager(private val context: Context) {

    private val functions = FirebaseFunctions.getInstance()
    private val auth = FirebaseAuth.getInstance()

    suspend fun criarEscola(escola: Escola): Result<String> {
        val currentUid = auth.currentUser?.uid.orEmpty()
        val planId = ProStatusChecker.getCurrentPlan(currentUid)
        if (!SubscriptionPolicyEngine.hasAccess(planId, Feature.PAINEL_ESCOLA)) {
            return Result.failure(IllegalStateException("Apenas utilizadores com o plano Super Escola podem criar uma escola."))
        }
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
                ?: return Result.failure(IllegalStateException(context.getString(R.string.erro_resposta_invalida_criar_escola)))

            val escolaId = data["escolaId"] as? String
                ?: return Result.failure(IllegalStateException(context.getString(R.string.erro_escola_id_ausente)))

            Result.success(escolaId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun buscarEscolaDoPedagogico(pedagogicoId: String): Result<Escola?> {
        return try {
            val resultado = functions
                .getHttpsCallable("buscarEscolaDoUsuario")
                .call(mapOf("userId" to pedagogicoId))
                .await()

            @Suppress("UNCHECKED_CAST")
            val data = resultado.getData() as? Map<String, Any>
                ?: return Result.failure(IllegalStateException(context.getString(R.string.erro_resposta_invalida)))

            val isPedagogico = data["isPedagogico"] as? Boolean ?: false
            if (!isPedagogico) return Result.success(null)

            val escolaMap = data["escola"] as? Map<String, Any>
                ?: return Result.success(null)

            Result.success(mapToEscola(escolaMap))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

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

    suspend fun buscarProfessoresDaEscola(professoresIds: List<String>): Result<List<ProfessorStory>> {
        if (professoresIds.isEmpty()) return Result.success(emptyList())
        return try {
            val resultado = functions
                .getHttpsCallable("buscarProfessoresDaEscola")
                .call(mapOf("professoresIds" to professoresIds))
                .await()

            @Suppress("UNCHECKED_CAST")
            val data = resultado.getData() as? Map<String, Any>
                ?: return Result.failure(IllegalStateException(context.getString(R.string.erro_resposta_invalida)))

            val raw = data["professores"] as? List<Map<String, Any>> ?: return Result.success(emptyList())

            val professores = raw.mapNotNull { map ->
                runCatching {
                    ProfessorStory(
                        id = map["id"] as? String ?: return@mapNotNull null,
                        nome = map["nome"] as? String ?: "",
                        foto = map["foto"] as? String ?: "",
                        turma = map["turma"] as? String ?: "",
                        email = map["email"] as? String ?: "",
                        vinculadoEscola = map["vinculadoEscola"] as? Boolean ?: true
                    )
                }.getOrNull()
            }
            Result.success(professores)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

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