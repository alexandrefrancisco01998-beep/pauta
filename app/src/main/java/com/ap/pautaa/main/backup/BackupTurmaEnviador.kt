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
 *
 * [BackupTurmaViewModel.confirmarBackup] chama isto e vai publicando
 * o [EstadoBackupTurma] a cada passo; o [BackupWorker] chama isto
 * direto e só usa o [Resultado] final, sem estado intermediário.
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

            // Recarrega a turma do banco antes de montar o payload — o
            // parâmetro `turma` pode ser uma instância já em memória de
            // antes de um backup anterior ter gravado codigo_unico (ver
            // atualizarCodigoUnico, mais abaixo). Sem isto, o código já
            // existente podia deixar de ser enviado por estar "atrasado"
            // no objeto que chegou aqui, fazendo a Cloud Function achar
            // que é a primeira vez e criar um documento novo na nuvem.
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
                    mensagemAmigavel = "Adicione pelo menos um aluno antes de guardar a turma na nuvem."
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
                    mensagemAmigavel = "Adicione pelo menos uma disciplina antes de guardar a turma na nuvem."
                )
            }

            onProgresso?.invoke(
                "Reunindo ${disciplinas.size} disciplina(s) e ${alunosDaTurma.size} aluno(s)..."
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
                        // Mesma lógica da turma: envia o código já
                        // conhecido deste aluno, se ele já tiver passado
                        // por um backup alguma vez, para a Cloud Function
                        // reconhecer que já existe e não criar duplicata.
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
                // Envia o código já conhecido, se esta turma já passou por
                // backup ou restauração alguma vez. É esse código — não o
                // "id" acima — que a Cloud Function usa como chave estável
                // do documento na nuvem. O "id" muda a cada restauração
                // (de propósito, ver RestaurarBackupViewModel), então
                // nunca pode ser a chave; sem enviar o código aqui, cada
                // restauração seguida de backup criava um documento novo
                // na nuvem em vez de atualizar o existente.
                turmaAtual.codigo_unico?.takeIf { it.isNotBlank() }?.let { codigo ->
                    put("codigoUnico", codigo)
                }
            }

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
                turmaId = turmaAtual.id,
                codigoUnico = codigoTurma,
                turmaNome = turmaAtual.nome ?: ""
            )

            // Grava o código de volta na própria entidade Turma (Room).
            // Sem isto, a turma local fica com codigo_unico nulo para
            // sempre — e uma restauração futura não consegue casá-la
            // com a versão da nuvem, criando uma cópia duplicada em vez
            // de reconhecer que a turma já existe no aparelho.
            if (codigoTurma.isNotBlank()) {
                try {
                    appDatabase.turmaDao().atualizarCodigoUnico(
                        turmaId = turmaAtual.id,
                        codigoUnico = codigoTurma
                    )
                } catch (e: Exception) {
                    // Não falha o backup por causa disto — o código já
                    // está salvo no CodigoHelper e na nuvem; só registra
                    // para investigar se acontecer.
                    Log.e(TAG, "Backup enviado, mas falhou ao gravar codigo_unico localmente", e)
                }
            }

            // Grava de volta os códigos de disciplina e aluno devolvidos
            // pela Cloud Function — mesmo motivo de cima: sem isto, cada
            // disciplina/aluno fica sem código para sempre, e uma
            // restauração futura nunca reconhece que eles já existem,
            // criando cópias a cada ciclo de backup + restauração.
            //
            // aNumeroParaLong: o Firebase Functions client SDK pode
            // desserializar um número JSON como Long, Int ou Double
            // dependendo do caminho interno — "as? Long" sozinho falha
            // silenciosamente quando vem como Double, o que fazia o
            // código nunca ser gravado de volta (e por isso a próxima
            // disciplina.codigo_unico local continuava nula, causando
            // duplicata a cada novo backup). Aceita os três tipos.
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
                // A function deveria sempre devolver uma entrada por
                // disciplina enviada. Uma resposta vazia aqui é o sinal
                // de que o próximo backup vai duplicar todas as
                // disciplinas — registra alto para não passar batido.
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
                    // Mesmo raciocínio do catch acima: não falha o backup
                    // inteiro por causa disto, só registra para investigar.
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
