package com.ap.pautaa.main.backup

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.entity.Turma
import com.ap.pautaa.repositorio.NotaRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.ktx.functions
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class RestaurarBackupViewModel(
    private val context: Context,
    private val appDatabase: AppDatabase,
    private val alunoHelper: AlunoHelper,
) : ViewModel() {

    companion object {
        private const val TAG = "RestaurarBackupVM"
    }

    private val functions = FirebaseFunctions.getInstance("us-central1")

    private val _estado = MutableStateFlow<EstadoRestaurar>(EstadoRestaurar.Ocioso)
    val estado: StateFlow<EstadoRestaurar> = _estado.asStateFlow()

    fun pedirConfirmacao() {
        val logado = FirebaseAuth.getInstance().currentUser != null
        if (!logado) {
            _estado.value = EstadoRestaurar.Erro(
                titulo = context.getString(R.string.backup_erro_titulo_nao_continuar),
                mensagem = context.getString(R.string.backup_erro_msg_entre_conta)
            )
            return
        }
        _estado.value = EstadoRestaurar.ConfirmarRestauracao
    }

    fun cancelar() {
        _estado.value = EstadoRestaurar.Ocioso
    }

    fun fechar() {
        _estado.value = EstadoRestaurar.Ocioso
    }

    fun confirmarRestauracao() {
        _estado.value = EstadoRestaurar.EmProgresso(context.getString(R.string.backup_progresso_vendo_aqui))

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val restauradoDoFormatoAntigo = tentarRestaurarFormatoAntigo()
                if (restauradoDoFormatoAntigo) return@launch

                atualizarProgresso(context.getString(R.string.backup_progresso_buscando_nuvem))

                val usuario = FirebaseAuth.getInstance().currentUser
                if (usuario == null) {
                    _estado.value = EstadoRestaurar.Erro(
                        context.getString(R.string.backup_erro_titulo_nao_continuar),
                        context.getString(R.string.backup_erro_msg_entre_conta)
                    )
                    return@launch
                }

                try {
                    usuario.getIdToken(true).await()
                } catch (e: Exception) {
                    Log.e(TAG, "Erro ao renovar sessão", e)
                    _estado.value = EstadoRestaurar.Erro(
                        context.getString(R.string.backup_erro_titulo_nao_continuar),
                        context.getString(R.string.backup_erro_msg_entre_conta)
                    )
                    return@launch
                }

                val resultado = functions
                    .getHttpsCallable("restaurarBackupTurmas")
                    .call()
                    .await()

                @Suppress("UNCHECKED_CAST")
                val resposta = resultado.getData() as? Map<String, Any>
                    ?: throw Exception(context.getString(R.string.backup_erro_resposta_inesperada))

                @Suppress("UNCHECKED_CAST")
                val turmasRaw = resposta["turmas"] as? List<Map<String, Any>> ?: emptyList()

                if (turmasRaw.isEmpty()) {
                    _estado.value = EstadoRestaurar.Erro(
                        context.getString(R.string.backup_erro_titulo_nada_trazer),
                        context.getString(R.string.backup_erro_msg_nada_encontrado)
                    )
                    return@launch
                }

                atualizarProgresso(context.getString(R.string.backup_progresso_recriando_turmas, turmasRaw.size))

                val resumo = restaurarTurmasLocalmente(turmasRaw)
                val totalRestauradas = turmasRaw.size - resumo.turmasPuladas

                _estado.value = if (totalRestauradas == 0) {
                    EstadoRestaurar.Erro(
                        context.getString(R.string.backup_erro_titulo_nada_novo),
                        context.getString(R.string.backup_erro_msg_ja_no_aparelho)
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
                    context.getString(R.string.backup_erro_titulo_algo_errado),
                    mensagemAmigavel(e)
                )
            }
        }
    }

    private fun atualizarProgresso(mensagem: String) {
        _estado.value = EstadoRestaurar.EmProgresso(mensagem)
    }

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
        atualizarProgresso(context.getString(R.string.backup_progresso_recuperando_encontradas))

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
            apagarDadosAntigos(referenciaAntiga)
            return false
        }

        atualizarProgresso(context.getString(R.string.backup_progresso_recriando_turmas, turmasRaw.size))

        val resumo = try {
            restaurarTurmasLocalmente(turmasRaw)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao recriar turmas antigas", e)
            _estado.value = EstadoRestaurar.Erro(
                context.getString(R.string.backup_erro_titulo_algo_errado),
                mensagemAmigavel(e)
            )
            return true
        }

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
            Log.e(TAG, "Falha ao limpar espaço antigo", e)
        }
    }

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
                val possiveisDuplicatas = appDatabase.turmaDao()
                    .getTurmasSemCodigoPorNomeEClasse(nomeNuvem, classeNuvem)
                if (possiveisDuplicatas.isNotEmpty()) {
                    turmasPuladas++
                    Log.d(
                        TAG,
                        "Turma '$nomeNuvem' ($classeNuvem) sem código, mas já existe localmente com o mesmo nome/classe — pulando para evitar duplicata."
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
            val novaTurmaId = appDatabase.turmaDao().insertTurma(novaTurma)

            @Suppress("UNCHECKED_CAST")
            val disciplinasRaw = turmaMap["disciplinas"] as? List<Map<String, Any>> ?: emptyList()

            for (discMap in disciplinasRaw) {
                val codigoUnicoDiscNuvem = discMap["codigoUnico"]?.toString()?.takeIf { it.isNotBlank() }
                val nomeDiscNuvem = textoOuVazio(discMap["nome"])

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
                    turmaId = novaTurmaId,
                    codigo_unico = codigoUnicoDiscNuvem
                )
                val novaDisciplinaId = appDatabase.disciplinaDao().inserir(novaDisciplina)
                totalDisciplinas++

                @Suppress("UNCHECKED_CAST")
                val alunosRaw = discMap["alunos"] as? List<Map<String, Any>> ?: emptyList()

                for (alunoMap in alunosRaw) {
                    val codigoUnicoAlunoNuvem = alunoMap["codigoUnico"]?.toString()?.takeIf { it.isNotBlank() }
                    val nomeAlunoNuvem = textoOuVazio(alunoMap["nome"])

                    // Procura só na turma que acabou de ser criada. O mesmo aluno aparece
                    // em várias disciplinas no backup; se já foi criado numa disciplina
                    // anterior, reutiliza o id para gravar também as notas desta.
                    var alunoId: Long? = when {
                        codigoUnicoAlunoNuvem != null ->
                            alunoHelper.getAlunoIdPorCodigoNaTurma(codigoUnicoAlunoNuvem, novaTurmaId)
                        nomeAlunoNuvem.isNotBlank() ->
                            alunoHelper.getAlunoIdSemCodigo(nomeAlunoNuvem, novaTurmaId)
                        else -> null
                    }

                    if (alunoId == null) {
                        val novoAluno = Aluno(
                            id = 0L,
                            nome = nomeAlunoNuvem,
                            genero = textoOuVazio(alunoMap["genero"]),
                            idade = numeroParaInt(alunoMap["idade"]),
                            disciplinaId = novaTurmaId,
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
                        alunoId = alunoHelper.addAluno(novoAluno)
                        totalAlunos++
                    }

                    // As notas são gravadas SEMPRE, para a disciplina atual
                    @Suppress("UNCHECKED_CAST")
                    val notasRaw = alunoMap["notas"] as? Map<String, Any?> ?: emptyMap()

                    for ((campoChave, valorBruto) in notasRaw) {
                        val campoIndice = campoChave.removePrefix("campo_").toIntOrNull() ?: continue
                        val valor = valorBruto?.toString() ?: continue
                        notaRepository.saveNota(
                            alunoId = alunoId,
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

    private fun mensagemAmigavel(e: Exception): String {
        if (e is FirebaseFunctionsException) {
            return when (e.code) {
                FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                    context.getString(R.string.backup_erro_funcao_unauthenticated)
                else ->
                    context.getString(R.string.backup_erro_restaurar_generico)
            }
        }
        return context.getString(R.string.backup_erro_restaurar_generico)
    }
}

private data class ResumoRestauracao(
    val totalDisciplinas: Int,
    val totalAlunos: Int,
    val totalNotas: Int,
    val turmasPuladas: Int = 0
)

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
