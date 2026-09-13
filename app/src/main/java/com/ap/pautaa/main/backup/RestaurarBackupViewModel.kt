package com.ap.pautaa.main.backup

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.repositorio.NotaRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * RestaurarBackupViewModel — APP DO PROFESSOR.
 *
 * Contém toda a lógica de restaurar as turmas guardadas na nuvem para
 * o dispositivo. Não depende de nada de Android View (sem
 * ProgressDialog/AlertDialog) — o estado é exposto via [estado] e a
 * tela (RestaurarBackupScreen, em Compose) apenas observa e desenha.
 *
 * Todas as mensagens em [EstadoRestaurar] são pensadas para quem NÃO
 * é técnico: falamos em "turmas", "alunos" e "nuvem", nunca em
 * "backup", "Firestore", "Realtime Database", "payload" etc.
 *
 * Regra importante ao restaurar: cada turma recriada recebe um ID
 * NOVO gerado localmente (Room/SQLite) — nunca reaproveitamos o ID
 * antigo vindo da nuvem. Isso evita duas fontes de "vazamento":
 *   1) duas turmas diferentes apontando pro mesmo ID local;
 *   2) alunos/notas órfãos, presos a uma disciplina que não existe
 *      mais (ou que pertence a outra turma).
 * Cada disciplina e cada aluno também recebem ID novo, e todo o
 * encadeamento (aluno -> disciplina -> turma) é remontado a partir
 * desses IDs novos, na ordem em que os dados chegam da nuvem — o que
 * garante que a "numeração" (índice) de cada turma restaurada fica
 * correta e sequencial, sem buracos nem repetição.
 */
class RestaurarBackupViewModel(
    private val context: Context,
    private val appDatabase: AppDatabase,
    private val alunoHelper: AlunoHelper,
) : ViewModel() {

    companion object {
        private const val TAG = "RestaurarBackupVM"
    }

    private val functions = Firebase.functions("us-central1")

    private val _estado = MutableStateFlow<EstadoRestaurar>(EstadoRestaurar.Ocioso)
    val estado: StateFlow<EstadoRestaurar> = _estado.asStateFlow()

    /** Chamado quando o usuário toca em "Trazer minhas turmas de volta". */
    fun pedirConfirmacao() {
        val logado = FirebaseAuth.getInstance().currentUser != null
        if (!logado) {
            _estado.value = EstadoRestaurar.Erro(
                titulo = "Não foi possível continuar",
                mensagem = "Entre na sua conta para trazer suas turmas de volta."
            )
            return
        }
        _estado.value = EstadoRestaurar.ConfirmarRestauracao
    }

    /** Usuário cancelou no diálogo de confirmação. */
    fun cancelar() {
        _estado.value = EstadoRestaurar.Ocioso
    }

    /** Fecha o resultado (sucesso ou erro) e volta ao estado inicial. */
    fun fechar() {
        _estado.value = EstadoRestaurar.Ocioso
    }

    /** Usuário confirmou — inicia a restauração. */
    fun confirmarRestauracao() {
        _estado.value = EstadoRestaurar.EmProgresso("Vendo o que já está aqui...")

        viewModelScope.launch(Dispatchers.IO) {
            try {
                // FASE 0 — migração de um formato antigo de armazenamento.
                // Se houver turmas guardadas nesse formato antigo, elas são
                // trazidas primeiro (são as mais antigas) e o espaço antigo
                // é limpo em seguida.
                val restauradoDoFormatoAntigo = tentarRestaurarFormatoAntigo()
                if (restauradoDoFormatoAntigo) return@launch

                atualizarProgresso("Buscando suas turmas na nuvem...")

                val usuario = FirebaseAuth.getInstance().currentUser
                if (usuario == null) {
                    _estado.value = EstadoRestaurar.Erro(
                        "Não foi possível continuar",
                        "Entre na sua conta para trazer suas turmas de volta."
                    )
                    return@launch
                }

                // Garante um token válido antes de chamar o servidor.
                try {
                    usuario.getIdToken(true).await()
                } catch (e: Exception) {
                    Log.e(TAG, "Erro ao renovar sessão", e)
                    _estado.value = EstadoRestaurar.Erro(
                        "Não foi possível continuar",
                        "Entre na sua conta para trazer suas turmas de volta."
                    )
                    return@launch
                }

                val resultado = functions
                    .getHttpsCallable("restaurarBackupTurmas")
                    .call()
                    .await()

                @Suppress("UNCHECKED_CAST")
                val resposta = resultado.getData() as? Map<String, Any>
                    ?: throw Exception("Resposta inesperada do servidor")

                @Suppress("UNCHECKED_CAST")
                val turmasRaw = resposta["turmas"] as? List<Map<String, Any>> ?: emptyList()

                if (turmasRaw.isEmpty()) {
                    _estado.value = EstadoRestaurar.Erro(
                        "Nada para trazer de volta",
                        "Ainda não encontramos nenhuma turma salva na nuvem."
                    )
                    return@launch
                }

                atualizarProgresso("Recriando ${turmasRaw.size} turma(s)...")

                val resumo = restaurarTurmasLocalmente(turmasRaw)
                val totalRestauradas = turmasRaw.size - resumo.turmasPuladas

                _estado.value = if (totalRestauradas == 0) {
                    EstadoRestaurar.Erro(
                        "Nada novo para trazer",
                        "As turmas salvas na nuvem já estão todas neste aparelho."
                    )
                } else {
                    EstadoRestaurar.Concluido(
                        totalTurmas = totalRestauradas,
                        totalDisciplinas = resumo.totalDisciplinas,
                        totalAlunos = resumo.totalAlunos,
                        totalNotas = resumo.totalNotas
                    )
                }

            } catch (e: Exception) {
                Log.e(TAG, "Erro ao trazer as turmas de volta", e)
                _estado.value = EstadoRestaurar.Erro(
                    "Algo deu errado",
                    mensagemAmigavel(e)
                )
            }
        }
    }

    private fun atualizarProgresso(mensagem: String) {
        _estado.value = EstadoRestaurar.EmProgresso(mensagem)
    }

    /**
     * Verifica se existem turmas guardadas no formato antigo. Se
     * existirem, restaura a partir delas e limpa o espaço antigo em
     * seguida. Retorna true se encontrou e já tratou tudo (sucesso ou
     * erro já publicados em [estado]); false se não havia nada e o
     * fluxo normal deve continuar.
     */
    private suspend fun tentarRestaurarFormatoAntigo(): Boolean {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return false

        val referenciaAntiga = FirebaseDatabase.getInstance()
            .getReference("backups")
            .child(userId)
            .child("turmas")

        val snapshot: DataSnapshot = try {
            referenciaAntiga.get().await()
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao consultar dados antigos", e)
            return false
        }

        if (!snapshot.exists() || !snapshot.hasChildren()) {
            return false
        }

        Log.d(TAG, "Dados antigos encontrados (${snapshot.childrenCount} turma(s)). Trazendo de volta...")
        atualizarProgresso("Recuperando turmas que encontramos por aqui...")

        val turmasRaw = mutableListOf<Map<String, Any>>()
        for (turmaSnapshot in snapshot.children) {
            val turmaData = turmaSnapshot.child("turma").value as? Map<*, *> ?: continue

            @Suppress("UNCHECKED_CAST")
            val turmaMap = (turmaData as Map<String, Any?>).toMutableMap()

            @Suppress("UNCHECKED_CAST")
            val disciplinasRaw = turmaSnapshot.child("disciplinas").value as? List<Map<String, Any>>
                ?: emptyList()
            turmaMap["disciplinas"] = disciplinasRaw

            @Suppress("UNCHECKED_CAST")
            turmasRaw.add(turmaMap as Map<String, Any>)
        }

        if (turmasRaw.isEmpty()) {
            // O espaço existe mas não tinha nada útil; limpa mesmo assim
            // para não checarmos de novo da próxima vez.
            apagarDadosAntigos(referenciaAntiga)
            return false
        }

        atualizarProgresso("Recriando ${turmasRaw.size} turma(s)...")

        val resumo = try {
            restaurarTurmasLocalmente(turmasRaw)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao recriar turmas antigas", e)
            _estado.value = EstadoRestaurar.Erro("Algo deu errado", mensagemAmigavel(e))
            return true
        }

        // Só limpa o espaço antigo depois de confirmar que tudo foi
        // recriado sem erro — assim nada se perde se algo falhar.
        apagarDadosAntigos(referenciaAntiga)

        _estado.value = EstadoRestaurar.Concluido(
            totalTurmas = turmasRaw.size - resumo.turmasPuladas,
            totalDisciplinas = resumo.totalDisciplinas,
            totalAlunos = resumo.totalAlunos,
            totalNotas = resumo.totalNotas
        )
        return true
    }

    private suspend fun apagarDadosAntigos(referencia: DatabaseReference) {
        try {
            referencia.removeValue().await()
            Log.d(TAG, "Espaço antigo limpo após trazer os dados de volta.")
        } catch (e: Exception) {
            // Não interrompe o fluxo — os dados já foram recriados
            // localmente; a limpeza pode ser tentada de novo na
            // próxima vez.
            Log.e(TAG, "Falha ao limpar espaço antigo", e)
        }
    }

    /**
     * Recria localmente (Room/SQLite) a lista de turmas vinda da nuvem.
     *
     * Cada turma, disciplina e aluno recebe um ID NOVO gerado pelo
     * banco local — nunca reaproveita o ID que veio de fora. Isso
     * garante duas coisas ao mesmo tempo:
     *  - "índice bom": a numeração de cada turma/disciplina/aluno sai
     *    sequencial e correta, como se tivesse acabado de ser criada
     *    na hora, sem depender de nenhum número antigo;
     *  - "sem vazamento": não sobra nenhum aluno ou nota apontando
     *    para uma disciplina ou turma que não existe (porque o
     *    vínculo é sempre remontado a partir do ID novo, na mesma
     *    hierarquia turma -> disciplina -> aluno -> notas).
     *
     * ANTI-DUPLICAÇÃO: antes de recriar uma turma, verificamos se já
     * existe localmente uma turma com o mesmo `codigoUnico` vindo da
     * nuvem (getTurmaByCodigo). Se existir, pulamos essa turma inteira
     * — ela já está no dispositivo, não faz sentido criar outra cópia.
     * Sem essa checagem, restaurar duas vezes (ou restaurar uma turma
     * que nunca saiu do aparelho) duplicava tudo.
     */
    private suspend fun restaurarTurmasLocalmente(
        turmasRaw: List<Map<String, Any>>
    ): ResumoRestauracao {
        var totalDisciplinas = 0
        var totalAlunos = 0
        var totalNotas = 0
        var turmasPuladas = 0

        val notaRepository = NotaRepository(context)

        for (turmaMap in turmasRaw) {
            val codigoUnicoNuvem = turmaMap["codigoUnico"]?.toString()?.takeIf { it.isNotBlank() }
            val nomeNuvem = textoOuVazio(turmaMap["nome"])
            val classeNuvem = textoOuVazio(turmaMap["classe"])

            if (codigoUnicoNuvem != null) {
                val jaExisteLocalmente =
                    appDatabase.turmaDao().getTurmaByCodigo(codigoUnicoNuvem) != null
                if (jaExisteLocalmente) {
                    turmasPuladas++
                    Log.d(TAG, "Turma com código $codigoUnicoNuvem já existe localmente — pulando.")
                    continue
                }
            } else if (nomeNuvem.isNotBlank()) {
                // FALLBACK — cobre turmas enviadas ao backup antes de o
                // código único voltar a ser gravado na entidade local
                // (ver correção em BackupTurmaEnviador). Sem código para
                // comparar, a melhor aproximação é nome + classe: se já
                // existe localmente uma turma sem código com o mesmo
                // nome e classe, tratamos como a mesma turma e pulamos,
                // em vez de criar uma cópia.
                val possiveisDuplicatas = appDatabase.turmaDao()
                    .getTurmasSemCodigoPorNomeEClasse(nomeNuvem, classeNuvem)
                if (possiveisDuplicatas.isNotEmpty()) {
                    turmasPuladas++
                    Log.d(
                        TAG,
                        "Turma '$nomeNuvem' ($classeNuvem) sem código, mas já existe " +
                            "localmente com o mesmo nome/classe — pulando para evitar duplicata."
                    )
                    continue
                }
            }

            val novaTurma = Turma(
                nome = textoOuVazio(turmaMap["nome"]),
                descricao = textoOuVazio(turmaMap["descricao"]),
                classe = textoOuVazio(turmaMap["classe"]),
                diretor = textoOuVazio(turmaMap["diretor"]),
                cor = turmaMap["cor"]?.toString()?.takeIf { it.isNotBlank() } ?: "#2196F3",
                codigo_unico = turmaMap["codigoUnico"]?.toString()
            )
            // ID novo, gerado agora pelo Room — nunca o ID vindo da nuvem.
            val novaTurmaId = appDatabase.turmaDao().insertTurma(novaTurma)

            @Suppress("UNCHECKED_CAST")
            val disciplinasRaw = turmaMap["disciplinas"] as? List<Map<String, Any>> ?: emptyList()

            for (discMap in disciplinasRaw) {
                val codigoUnicoDiscNuvem = discMap["codigoUnico"]?.toString()?.takeIf { it.isNotBlank() }
                val nomeDiscNuvem = textoOuVazio(discMap["nome"])

                // Mesma lógica de duplicata usada em turma: código é a
                // chave preferida; sem ele, cai no fallback por nome
                // (aqui, nome dentro da turma recém-criada — como a
                // turma é sempre nova nesta restauração, não existe
                // ainda nenhuma disciplina local pra essa turma além
                // das que este mesmo loop está inserindo, então o
                // fallback aqui serve principalmente para não duplicar
                // entre disciplinas do próprio payload, caso a nuvem
                // devolva a mesma disciplina mais de uma vez).
                var disciplinaJaExistia = false
                if (codigoUnicoDiscNuvem != null) {
                    disciplinaJaExistia =
                        appDatabase.disciplinaDao().buscarPorCodigo(codigoUnicoDiscNuvem) != null
                } else if (nomeDiscNuvem.isNotBlank()) {
                    disciplinaJaExistia = appDatabase.disciplinaDao()
                        .buscarSemCodigoPorNomeNaTurma(novaTurmaId, nomeDiscNuvem)
                        .isNotEmpty()
                }
                if (disciplinaJaExistia) {
                    Log.d(TAG, "Disciplina '$nomeDiscNuvem' já existe — pulando para evitar duplicata.")
                    continue
                }

                val novaDisciplina = Disciplina(
                    nome = nomeDiscNuvem,
                    prof = textoOuVazio(discMap["professorNome"]),
                    nomecarga = textoOuVazio(discMap["nomecarga"]),
                    descricao = textoOuVazio(discMap["descricao"]),
                    turmaId = novaTurmaId, // vínculo remontado com o ID novo da turma
                    codigo_unico = codigoUnicoDiscNuvem
                )
                val novaDisciplinaId = appDatabase.disciplinaDao().inserir(novaDisciplina)
                totalDisciplinas++

                @Suppress("UNCHECKED_CAST")
                val alunosRaw = discMap["alunos"] as? List<Map<String, Any>> ?: emptyList()

                for (alunoMap in alunosRaw) {
                    val codigoUnicoAlunoNuvem = alunoMap["codigoUnico"]?.toString()?.takeIf { it.isNotBlank() }
                    val nomeAlunoNuvem = textoOuVazio(alunoMap["nome"])

                    // Checagem por turma (não por disciplina Room) — ver
                    // comentário abaixo sobre disciplinaId = novaTurmaId:
                    // é assim que o app trata aluno.disciplina_id em todo
                    // o resto do código, então a checagem de duplicata
                    // precisa usar a mesma chave para ser consistente.
                    var alunoJaExistia = false
                    if (codigoUnicoAlunoNuvem != null) {
                        alunoJaExistia =
                            alunoHelper.getAlunoByCodigoUnico(codigoUnicoAlunoNuvem) != null
                    } else if (nomeAlunoNuvem.isNotBlank()) {
                        alunoJaExistia =
                            alunoHelper.alunoSemCodigoExiste(nomeAlunoNuvem, novaTurmaId)
                    }
                    if (alunoJaExistia) {
                        Log.d(TAG, "Aluno '$nomeAlunoNuvem' já existe — pulando para evitar duplicata.")
                        continue
                    }

                    val novoAluno = Aluno(
                        id = 0L, // deixa o SQLite gerar um ID novo
                        nome = nomeAlunoNuvem,
                        genero = textoOuVazio(alunoMap["genero"]),
                        idade = numeroParaInt(alunoMap["idade"]),
                        // AlunoHelper (SQLite legado) usa disciplina_id como
                        // sinônimo de turmaId em todo o app — ver
                        // getAlunosByTurma() e deleteAlunosByTurma(), que
                        // filtram aluno.disciplina_id diretamente pelo id da
                        // turma, sem passar pela tabela `disciplinas` (Room).
                        // Por isso aqui também precisa ser novaTurmaId, e
                        // não novaDisciplinaId, ou o aluno restaurado fica
                        // invisível em AlunosScreen.
                        disciplinaId = novaTurmaId, // vínculo remontado
                        numero = numeroParaInt(alunoMap["numero"]),
                        temDeficiencia = alunoMap["temDeficiencia"] as? Boolean ?: false,
                        tipoDeficiencia = textoOuVazio(alunoMap["tipoDeficiencia"]),
                        ehOrfao = alunoMap["ehOrfao"] as? Boolean ?: false,
                        tipoOrfao = textoOuVazio(alunoMap["tipoOrfao"]),
                        codigoUnicoAluno = codigoUnicoAlunoNuvem,
                        statusSaida = "entrou",
                        motivoSaida = "",
                        entradaTardia = false
                    )
                    val novoAlunoId = alunoHelper.addAluno(novoAluno)
                    totalAlunos++

                    @Suppress("UNCHECKED_CAST")
                    val notasRaw = alunoMap["notas"] as? Map<String, Any?> ?: emptyMap()

                    for ((campoChave, valorBruto) in notasRaw) {
                        // campoChave vem como "campo_0", "campo_1", etc.
                        val campoIndice = campoChave.removePrefix("campo_").toIntOrNull() ?: continue
                        val valor = valorBruto?.toString() ?: continue
                        notaRepository.saveNota(
                            alunoId = novoAlunoId,
                            disciplinaId = novaDisciplinaId,
                            campoIndice = campoIndice,
                            valor = valor
                        )
                        totalNotas++
                    }
                }
            }
        }

        return ResumoRestauracao(totalDisciplinas, totalAlunos, totalNotas, turmasPuladas)
    }

    private fun textoOuVazio(valor: Any?): String = valor?.toString() ?: ""

    private fun numeroParaInt(valor: Any?): Int = when (valor) {
        is Long -> valor.toInt()
        is Int -> valor
        is Double -> valor.toInt()
        is String -> valor.toIntOrNull() ?: 0
        else -> 0
    }

    /** Traduz erros técnicos em mensagens que qualquer pessoa entende. */
    private fun mensagemAmigavel(e: Exception): String {
        if (e is FirebaseFunctionsException) {
            return when (e.code) {
                FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                    "Entre na sua conta para continuar."
                else ->
                    "Não conseguimos trazer suas turmas agora. Tente novamente em instantes."
            }
        }
        return "Não conseguimos trazer suas turmas agora. Tente novamente em instantes."
    }
}

private data class ResumoRestauracao(
    val totalDisciplinas: Int,
    val totalAlunos: Int,
    val totalNotas: Int,
    val turmasPuladas: Int = 0
)

/** Estado da tela de trazer turmas de volta, em linguagem simples. */
sealed class EstadoRestaurar {
    data object Ocioso : EstadoRestaurar()
    data object ConfirmarRestauracao : EstadoRestaurar()
    data class EmProgresso(val mensagem: String) : EstadoRestaurar()
    data class Concluido(
        val totalTurmas: Int,
        val totalDisciplinas: Int,
        val totalAlunos: Int,
        val totalNotas: Int
    ) : EstadoRestaurar()
    data class Erro(val titulo: String, val mensagem: String) : EstadoRestaurar()
}
