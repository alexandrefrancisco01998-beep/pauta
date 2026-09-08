package com.ap.pautaa.main.backup

import android.content.Context
import android.util.Log
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.CodigoHelper
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.repositorio.NotaRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.tasks.await

/**
 * BackupTurmaEnviador — APP DO PROFESSOR.
 *
 * O "motor" de enviar uma turma para a nuvem, sem nenhuma dependência
 * de UI (nem StateFlow, nem diálogos, nem callbacks de progresso).
 * Extraído do BackupTurmaViewModel para poder ser reutilizado por
 * quem não tem tela — hoje, o BackupWorker (backup automático em
 * segundo plano via WorkManager).
 */
object BackupTurmaEnviador {

    private const val TAG = "BackupTurmaEnviador"

    sealed class Resultado {
        data class Sucesso(
            val codigoTurma: String,
            val totalAlunos: Int,
            val totalDisciplinas: Int,
            val totalNotas: Int
        ) : Resultado()

        data class Falha(
            /** Motivo em código, estável, para logs — não mostrar direto ao usuário. */
            val motivo: String,
            /** Mensagem em linguagem simples, pronta para mostrar ao usuário se necessário. */
            val mensagemAmigavel: String
        ) : Resultado()
    }

    /**
     * Envia [turma] (com suas disciplinas, alunos e notas) para a nuvem
     * via Cloud Function `criarBackupTurma`. Suspende até terminar —
     * quem chama decide o que fazer com o [Resultado] (atualizar tela,
     * só logar, etc.).
     */
    suspend fun enviar(
        context: Context,
        appDatabase: AppDatabase,
        alunoHelper: AlunoHelper,
        turma: Turma,
        onProgresso: ((String) -> Unit)? = null
    ): Resultado {
        val usuario = FirebaseAuth.getInstance().currentUser
            ?: return Resultado.Falha(
                motivo = "usuario_nao_autenticado",
                mensagemAmigavel = "Entre na sua conta para guardar esta turma na nuvem."
            )

        try {
            usuario.getIdToken(true).await()
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao renovar sessão", e)
            return Resultado.Falha(
                motivo = "token_invalido",
                mensagemAmigavel = "Entre na sua conta para guardar esta turma na nuvem."
            )
        }

        return try {
            onProgresso?.invoke("Preparando os dados da turma...")

            val disciplinas = try {
                appDatabase.disciplinaDao().buscarPorTurmaIdSync(turma.id)
            } catch (e: Exception) {
                emptyList()
            }

            if (disciplinas.isEmpty()) {
                return Resultado.Falha(
                    motivo = "sem_disciplinas",
                    mensagemAmigavel = "Adicione pelo menos uma disciplina antes de guardar a turma na nuvem."
                )
            }

            val notaRepository = NotaRepository(context)
            var totalAlunosContados = 0

            // CORREÇÃO: Mapeia cada disciplina e busca APENAS os alunos pertencentes a ela.
            val disciplinasPayload = disciplinas.map { disciplina ->
                val alunosDaDisciplina = try {
                    alunoHelper.getAlunosByDisciplina(disciplina.id)
                } catch (e: Exception) {
                    emptyList()
                }

                totalAlunosContados += alunosDaDisciplina.size

                val alunosPayload = alunosDaDisciplina.map { aluno ->
                    val notasMap = try {
                        notaRepository.getNotasByAlunoAndDisciplina(
                            alunoId = aluno.id,
                            disciplinaId = disciplina.id
                        )
                    } catch (e: Exception) {
                        emptyMap()
                    }
                    val notasForPayload = notasMap.mapKeys { (campoIndice, _) -> "campo_$campoIndice" }

                    hashMapOf(
                        "id" to aluno.id,
                        "nome" to (aluno.nome ?: ""),
                        "genero" to (aluno.genero ?: ""),
                        "idade" to (aluno.idade ?: 0),
                        "numero" to (aluno.numero ?: 0),
                        "temDeficiencia" to (aluno.temDeficiencia ?: false),
                        "tipoDeficiencia" to (aluno.tipoDeficiencia ?: ""),
                        "ehOrfao" to (aluno.ehOrfao ?: false),
                        "tipoOrfao" to (aluno.tipoOrfao ?: ""),
                        "notas" to notasForPayload
                    )
                }

                hashMapOf(
                    "id" to disciplina.id,
                    "nome" to (disciplina.nome ?: ""),
                    "professorNome" to (disciplina.prof ?: ""),
                    "nomecarga" to (disciplina.nomecarga ?: ""),
                    "descricao" to (disciplina.descricao ?: ""),
                    "alunos" to alunosPayload
                )
            }

            if (totalAlunosContados == 0) {
                return Resultado.Falha(
                    motivo = "sem_alunos",
                    mensagemAmigavel = "Adicione pelo menos um aluno antes de guardar a turma na nuvem."
                )
            }

            onProgresso?.invoke(
                "Reunindo ${disciplinas.size} disciplina(s) e $totalAlunosContados aluno(s)..."
            )

            val turmaPayload = hashMapOf(
                "id" to turma.id,
                "nome" to (turma.nome ?: ""),
                "descricao" to (turma.descricao ?: ""),
                "classe" to (turma.classe ?: ""),
                "diretor" to (turma.diretor ?: ""),
                "cor" to (turma.cor ?: "")
            )

            val payload = hashMapOf(
                "turma" to turmaPayload,
                "disciplinas" to disciplinasPayload
            )

            onProgresso?.invoke("Enviando para a nuvem...")

            val resultado = Firebase.functions("us-central1")
                .getHttpsCallable("criarBackupTurma")
                .call(payload)
                .await()

            @Suppress("UNCHECKED_CAST")
            val resposta = resultado.getData() as? Map<String, Any>
                ?: throw Exception("Resposta inesperada do servidor")

            val codigoTurma = resposta["codigoTurma"] as? String ?: ""
            val totalAlunos = (resposta["totalAlunos"] as? Long)?.toInt() ?: 0
            val totalDisciplinas = (resposta["totalDisciplinas"] as? Long)?.toInt() ?: 0
            val totalNotas = (resposta["totalNotas"] as? Long)?.toInt() ?: 0

            // Salva o código localmente (para consulta rápida offline).
            CodigoHelper(context).salvarCodigo(
                turmaId = turma.id,
                codigoUnico = codigoTurma,
                turmaNome = turma.nome ?: ""
            )

            Resultado.Sucesso(
                codigoTurma = codigoTurma,
                totalAlunos = totalAlunos,
                totalDisciplinas = totalDisciplinas,
                totalNotas = totalNotas
            )

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao guardar turma '${turma.nome}' na nuvem", e)
            Resultado.Falha(motivo = "erro_envio", mensagemAmigavel = mensagemAmigavel(e))
        }
    }

    private fun mensagemAmigavel(e: Exception): String {
        if (e is FirebaseFunctionsException) {
            return when (e.code) {
                FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                    "Entre na sua conta para continuar."
                FirebaseFunctionsException.Code.INVALID_ARGUMENT ->
                    "Alguns dados da turma não puderam ser enviados. Confira e tente de novo."
                else ->
                    "Não conseguimos guardar a turma agora. Tente novamente em instantes."
            }
        }
        return "Não conseguimos guardar a turma agora. Tente novamente em instantes."
    }
}