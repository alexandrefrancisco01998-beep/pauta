package com.ap.pautaa.main.backup

import android.content.Context
import android.util.Log
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.CodigoHelper
import com.ap.pautaa.R
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.repositorio.NotaRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.ktx.functions
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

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
            val motivo: String,
            val mensagemAmigavel: String
        ) : Resultado()
    }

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
                mensagemAmigavel = context.getString(R.string.backup_enviador_msg_conta_guardar)
            )

        try {
            usuario.getIdToken(true).await()
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao renovar sessão", e)
            return Resultado.Falha(
                motivo = "token_invalido",
                mensagemAmigavel = context.getString(R.string.backup_enviador_msg_conta_guardar)
            )
        }

        return try {
            onProgresso?.invoke(context.getString(R.string.backup_enviador_progresso_preparando))

            val turmaAtual = try {
                appDatabase.turmaDao().getTurmaById(turma.id) ?: turma
            } catch (e: Exception) {
                turma
            }

            val alunosDaTurma = try {
                alunoHelper.getAlunosByTurma(turmaAtual.id)
            } catch (e: Exception) {
                emptyList()
            }

            if (alunosDaTurma.isEmpty()) {
                return Resultado.Falha(
                    motivo = "sem_alunos",
                    mensagemAmigavel = context.getString(R.string.backup_enviador_msg_sem_alunos)
                )
            }

            val disciplinas = try {
                appDatabase.disciplinaDao().buscarPorTurmaIdSync(turmaAtual.id)
            } catch (e: Exception) {
                emptyList()
            }

            if (disciplinas.isEmpty()) {
                return Resultado.Falha(
                    motivo = "sem_disciplinas",
                    mensagemAmigavel = context.getString(R.string.backup_enviador_msg_sem_disciplinas)
                )
            }

            onProgresso?.invoke(
                context.getString(R.string.backup_enviador_progresso_reunindo, disciplinas.size, alunosDaTurma.size)
            )

            val notaRepository = NotaRepository(context)

            val disciplinasPayload = disciplinas.map { disciplina ->
                val alunosPayload = alunosDaTurma.map { aluno ->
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
                    ).apply {
                        aluno.codigoUnicoAluno?.takeIf { it.isNotBlank() }?.let { codigo ->
                            put("codigoUnico", codigo)
                        }
                    }
                }

                hashMapOf(
                    "id" to disciplina.id,
                    "nome" to (disciplina.nome ?: ""),
                    "professorNome" to (disciplina.prof ?: ""),
                    "nomecarga" to (disciplina.nomecarga ?: ""),
                    "descricao" to (disciplina.descricao ?: ""),
                    "alunos" to alunosPayload
                ).apply {
                    disciplina.codigo_unico?.takeIf { it.isNotBlank() }?.let { codigo ->
                        put("codigoUnico", codigo)
                    }
                }
            }

            val turmaPayload = hashMapOf(
                "id" to turmaAtual.id,
                "nome" to (turmaAtual.nome ?: ""),
                "descricao" to (turmaAtual.descricao ?: ""),
                "classe" to (turmaAtual.classe ?: ""),
                "diretor" to (turmaAtual.diretor ?: ""),
                "cor" to (turmaAtual.cor ?: "")
            ).apply {
                turmaAtual.codigo_unico?.takeIf { it.isNotBlank() }?.let { codigo ->
                    put("codigoUnico", codigo)
                }
            }

            val payload = hashMapOf(
                "turma" to turmaPayload,
                "disciplinas" to disciplinasPayload
            )

            onProgresso?.invoke(context.getString(R.string.backup_enviador_progresso_enviando))

            val resultado = FirebaseFunctions.getInstance("us-central1")
                .getHttpsCallable("criarBackupTurma")
                .call(payload)
                .await()

            @Suppress("UNCHECKED_CAST")
            val resposta = resultado.getData() as? Map<String, Any>
                ?: throw Exception(context.getString(R.string.backup_erro_resposta_inesperada))

            val codigoTurma = resposta["codigoTurma"] as? String ?: ""
            val totalAlunos = (resposta["totalAlunos"] as? Long)?.toInt() ?: 0
            val totalDisciplinas = (resposta["totalDisciplinas"] as? Long)?.toInt() ?: 0
            val totalNotas = (resposta["totalNotas"] as? Long)?.toInt() ?: 0

            CodigoHelper(context).salvarCodigo(
                turmaId = turmaAtual.id,
                codigoUnico = codigoTurma,
                turmaNome = turmaAtual.nome ?: ""
            )

            if (codigoTurma.isNotBlank()) {
                try {
                    appDatabase.turmaDao().atualizarCodigoUnico(
                        turmaId = turmaAtual.id,
                        codigoUnico = codigoTurma
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Backup enviado, mas falhou ao gravar codigo_unico localmente", e)
                }
            }

            fun numeroParaLong(valor: Any?): Long? = when (valor) {
                is Long -> valor
                is Int -> valor.toLong()
                is Double -> valor.toLong()
                is String -> valor.toLongOrNull()
                else -> null
            }

            @Suppress("UNCHECKED_CAST")
            val disciplinasResp = resposta["disciplinas"] as? List<Map<String, Any>> ?: emptyList()
            if (disciplinasResp.isEmpty() && disciplinasPayload.isNotEmpty()) {
                Log.e(TAG, "Cloud Function não devolveu códigos de disciplina/aluno — próximo backup pode duplicar.")
            }
            for (discResp in disciplinasResp) {
                try {
                    val discIdLocal = numeroParaLong(discResp["id"]) ?: continue
                    val discCodigo = discResp["codigoUnico"] as? String
                    if (!discCodigo.isNullOrBlank()) {
                        appDatabase.disciplinaDao().atualizarCodigoUnico(discIdLocal, discCodigo)
                    } else {
                        Log.e(TAG, "Disciplina id=$discIdLocal voltou sem codigoUnico na resposta.")
                    }

                    @Suppress("UNCHECKED_CAST")
                    val alunosResp = discResp["alunos"] as? List<Map<String, Any>> ?: emptyList()
                    for (alunoResp in alunosResp) {
                        val alunoIdLocal = numeroParaLong(alunoResp["id"]) ?: continue
                        val alunoCodigo = alunoResp["codigoUnico"] as? String
                        if (!alunoCodigo.isNullOrBlank()) {
                            alunoHelper.atualizarCodigoUnicoAluno(alunoIdLocal, alunoCodigo)
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Backup enviado, mas falhou ao gravar código de disciplina/aluno", e)
                }
            }

            Resultado.Sucesso(
                codigoTurma = codigoTurma,
                totalAlunos = totalAlunos,
                totalDisciplinas = totalDisciplinas,
                totalNotas = totalNotas
            )

        } catch (e: Exception) {
            Log.e(TAG, "Erro ao guardar turma '${turma.nome}' na nuvem", e)
            Resultado.Falha(
                motivo = "erro_envio",
                mensagemAmigavel = mensagemAmigavel(context, e)
            )
        }
    }

    private fun mensagemAmigavel(context: Context, e: Exception): String {
        if (e is FirebaseFunctionsException) {
            return when (e.code) {
                FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                    context.getString(R.string.backup_erro_funcao_unauthenticated)
                FirebaseFunctionsException.Code.INVALID_ARGUMENT ->
                    context.getString(R.string.backup_erro_funcao_invalid_argument)
                else ->
                    context.getString(R.string.backup_erro_funcao_generico)
            }
        }
        return context.getString(R.string.backup_erro_funcao_generico)
    }
}
