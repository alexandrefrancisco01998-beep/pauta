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

    fun cancelar() {
        _estado.value = EstadoRestaurar.Ocioso
    }

    fun fechar() {
        _estado.value = EstadoRestaurar.Ocioso
    }

    fun confirmarRestauracao() {
        _estado.value = EstadoRestaurar.EmProgresso("Vendo o que já está aqui...")

        viewModelScope.launch(Dispatchers.IO) {
            try {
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

                _estado.value = EstadoRestaurar.Concluido(
                    totalTurmas = turmasRaw.size,
                    totalDisciplinas = resumo.totalDisciplinas,
                    totalAlunos = resumo.totalAlunos,
                    totalNotas = resumo.totalNotas
                )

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

        apagarDadosAntigos(referenciaAntiga)

        _estado.value = EstadoRestaurar.Concluido(
            totalTurmas = turmasRaw.size,
            totalDisciplinas = resumo.totalDisciplinas,
            totalAlunos = resumo.totalAlunos,
            totalNotas = resumo.totalNotas
        )
        return true
    }

    private suspend fun apagarDadosAntigos(referencia: DatabaseReference) {
        try {
            referencia.removeValue().await()
        } catch (e: Exception) {
            Log.e(TAG, "Falha ao limpar espaço antigo", e)
        }
    }

    /**
     * Cada turma restaurada é recriada como se fosse gerada do zero localmente.
     * Se uma versão antiga existir localmente, ela é totalmente eliminada antes
     * de se inserir o novo registro com ID autoincrementado gerado pelo Room/SQLite.
     */
    private suspend fun restaurarTurmasLocalmente(
        turmasRaw: List<Map<String, Any>>
    ): ResumoRestauracao {
        var totalDisciplinas = 0
        var totalAlunos = 0
        var totalNotas = 0

        val notaRepository = NotaRepository(context)

        for (turmaMap in turmasRaw) {
            val codigoUnico = turmaMap["codigoUnico"]?.toString()
            val nome = textoOuVazio(turmaMap["nome"])
            val classe = textoOuVazio(turmaMap["classe"])

            // 1. Localiza eventual versão duplicada/antiga que já esteja no aparelho
            var turmaAntigaLocal = if (!codigoUnico.isNullOrBlank()) {
                appDatabase.turmaDao().getTurmaByCodigo(codigoUnico)
            } else null

            if (turmaAntigaLocal == null) {
                val todasLocais = appDatabase.turmaDao().getAllTurmas()
                turmaAntigaLocal = todasLocais.find {
                    it.nome.equals(nome, ignoreCase = true) && it.classe.equals(classe, ignoreCase = true)
                }
            }

            // 2. Se a turma já existir localmente, deleta totalmente o registro antigo e suas conexões
            if (turmaAntigaLocal != null) {
                val disciplinasAntigas = appDatabase.disciplinaDao().buscarPorTurmaIdSync(turmaAntigaLocal.id)
                for (d in disciplinasAntigas) {
                    val alunosAntigos = alunoHelper.getAlunosByDisciplina(d.id)
                    for (a in alunosAntigos) {
                        alunoHelper.deleteAluno(a.id)
                    }
                    appDatabase.disciplinaDao().deletar(d)
                }
                appDatabase.turmaDao().deleteTurma(turmaAntigaLocal.id)
            }

            // 3. Cria a nova turma do zero. Definir id = 0L instrui o Room a gerar um ID inédito no banco local
            val novaTurma = Turma(
                id = 0L,
                nome = nome,
                descricao = textoOuVazio(turmaMap["descricao"]),
                classe = classe,
                diretor = textoOuVazio(turmaMap["diretor"]),
                cor = turmaMap["cor"]?.toString()?.takeIf { it.isNotBlank() } ?: "#2196F3",
                codigo_unico = codigoUnico
            )
            val novaTurmaId = appDatabase.turmaDao().insertTurma(novaTurma)

            @Suppress("UNCHECKED_CAST")
            val disciplinasRaw = turmaMap["disciplinas"] as? List<Map<String, Any>> ?: emptyList()

            for (discMap in disciplinasRaw) {
                // Disciplina criada do zero ligada exclusivamente ao ID recém-gerado da nova turma
                val novaDisciplina = Disciplina(
                    nome = textoOuVazio(discMap["nome"]),
                    prof = textoOuVazio(discMap["professorNome"]),
                    nomecarga = textoOuVazio(discMap["nomecarga"]),
                    descricao = textoOuVazio(discMap["descricao"]),
                    turmaId = novaTurmaId
                )
                val novaDisciplinaId = appDatabase.disciplinaDao().inserir(novaDisciplina)
                totalDisciplinas++

                @Suppress("UNCHECKED_CAST")
                val alunosRaw = discMap["alunos"] as? List<Map<String, Any>> ?: emptyList()

                for (alunoMap in alunosRaw) {
                    // Aluno criado com id = 0L para receber ID único autoincrementado
                    val novoAluno = Aluno(
                        id = 0L,
                        nome = textoOuVazio(alunoMap["nome"]),
                        genero = textoOuVazio(alunoMap["genero"]),
                        idade = numeroParaInt(alunoMap["idade"]),
                        disciplinaId = novaDisciplinaId,
                        numero = numeroParaInt(alunoMap["numero"]),
                        temDeficiencia = alunoMap["temDeficiencia"] as? Boolean ?: false,
                        tipoDeficiencia = textoOuVazio(alunoMap["tipoDeficiencia"]),
                        ehOrfao = alunoMap["ehOrfao"] as? Boolean ?: false,
                        tipoOrfao = textoOuVazio(alunoMap["tipoOrfao"]),
                        statusSaida = "entrou",
                        motivoSaida = "",
                        entradaTardia = false
                    )
                    val novoAlunoId = alunoHelper.addAluno(novoAluno)
                    totalAlunos++

                    @Suppress("UNCHECKED_CAST")
                    val notasRaw = alunoMap["notas"] as? Map<String, Any?> ?: emptyMap()

                    for ((campoChave, valorBruto) in notasRaw) {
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

        return ResumoRestauracao(totalDisciplinas, totalAlunos, totalNotas)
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
    val totalNotas: Int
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