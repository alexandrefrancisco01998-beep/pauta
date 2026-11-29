package com.ap.pautaa.main.ui.exames

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.DisciplinaHelper
import com.ap.pautaa.ExameHelper
import com.ap.pautaa.MTHelper
import com.ap.pautaa.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class DisciplinaSimples(
    val id: Long,
    val nome: String
)

data class AlunoExame(
    val alunoId: Long,
    val alunoNome: String,
    val mediaFinal: Float?,
    val notaExame1: String = "",
    val notaExame2: String = "",
    val erroExame1: String? = null,
    val erroExame2: String? = null,
    val podeRealizarExame2: Boolean = true
)

enum class StatusSalvamento { OCIOSO, SALVANDO, SALVO, ERRO }

data class ExamesUiState(
    val disciplinas: List<DisciplinaSimples> = emptyList(),
    val disciplinaSelecionada: DisciplinaSimples? = null,
    val alunos: List<AlunoExame> = emptyList(),
    val carregandoDisciplinas: Boolean = true,
    val carregandoAlunos: Boolean = false,
    val statusSalvamento: StatusSalvamento = StatusSalvamento.OCIOSO
)

class ExamesViewModel(
    application: Application,
    private val turmaId: Long
) : AndroidViewModel(application) {

    private val mtHelper = MTHelper(application)
    private val exameHelper = ExameHelper(application)
    private val alunoHelper = AlunoHelper(application)
    private val disciplinaHelper = DisciplinaHelper(application)
    private val disciplinaDao = AppDatabase.getDatabase(application).disciplinaDao()

    private val _uiState = MutableStateFlow(ExamesUiState())
    val uiState: StateFlow<ExamesUiState> = _uiState.asStateFlow()

    private val jobsDebounce = mutableMapOf<String, Job>()
    private val mutexEscrita = Mutex()

    init {
        carregarDisciplinas()
    }

    private fun isEducacaoFisica(disciplina: DisciplinaSimples?): Boolean {
        if (disciplina == null) return false
        val nomeNormalizado = disciplina.nome.trim()
            .replace(".", "", ignoreCase = true)
            .replace(" ", "", ignoreCase = true)
            .lowercase()
        return nomeNormalizado.contains("educacaofisica") ||
                nomeNormalizado.contains("edfisica") ||
                nomeNormalizado.contains("edf") ||
                nomeNormalizado.startsWith("edf")
    }

    fun isEducacaoFisica(): Boolean = isEducacaoFisica(_uiState.value.disciplinaSelecionada)

    private fun carregarDisciplinas() {
        viewModelScope.launch {
            _uiState.update { it.copy(carregandoDisciplinas = true) }

            val disciplinas = withContext(Dispatchers.IO) {
                val locais = disciplinaDao.buscarPorTurmaIdSync(turmaId)
                if (locais.isNotEmpty()) {
                    locais.map { DisciplinaSimples(it.id, it.nome) }
                } else {
                    disciplinaHelper.getDisciplinasByTurma(turmaId).map { DisciplinaSimples(it.id, it.nome) }
                }
            }

            _uiState.update {
                it.copy(
                    disciplinas = disciplinas,
                    disciplinaSelecionada = disciplinas.firstOrNull(),
                    carregandoDisciplinas = false
                )
            }

            disciplinas.firstOrNull()?.let { carregarAlunosDisciplina(it.id) }
        }
    }

    fun selecionarDisciplina(disciplina: DisciplinaSimples) {
        if (disciplina.id == _uiState.value.disciplinaSelecionada?.id) return
        _uiState.update { it.copy(disciplinaSelecionada = disciplina) }
        carregarAlunosDisciplina(disciplina.id)
    }

    private fun carregarAlunosDisciplina(disciplinaId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(carregandoAlunos = true) }

            val alunosCarregados = withContext(Dispatchers.IO) {
                val todosAlunos = alunoHelper.getAlunosByTurma(turmaId)

                todosAlunos.map { aluno ->
                    val mtRegistro = mtHelper.obterMTAluno(aluno.id, turmaId, disciplinaId)
                    val exame1 = exameHelper.obterExameAluno(aluno.id, disciplinaId, 1)
                    val exame2 = exameHelper.obterExameAluno(aluno.id, disciplinaId, 2)

                    val fezPrimeiraChamada = exame1?.nota != null

                    AlunoExame(
                        alunoId = aluno.id,
                        alunoNome = aluno.nome,
                        mediaFinal = mtRegistro?.mediaFinal,
                        notaExame1 = exame1?.nota?.toString() ?: "",
                        notaExame2 = exame2?.nota?.toString() ?: "",
                        podeRealizarExame2 = !fezPrimeiraChamada
                    )
                }.sortedBy { it.alunoNome }
            }

            _uiState.update { it.copy(alunos = alunosCarregados, carregandoAlunos = false) }
        }
    }

    fun onNotaDigitada(aluno: AlunoExame, chamada: Int, textoDigitado: String) {
        atualizarTextoEValidacaoLocal(aluno.alunoId, chamada, textoDigitado)

        val chave = "${aluno.alunoId}:$chamada"
        jobsDebounce[chave]?.cancel()

        jobsDebounce[chave] = viewModelScope.launch {
            delay(800)
            validarESalvarNota(aluno.alunoId, chamada, textoDigitado)
        }
    }

    fun onFocoPerdido(aluno: AlunoExame, chamada: Int, textoAtual: String) {
        val chave = "${aluno.alunoId}:$chamada"
        jobsDebounce[chave]?.cancel()

        viewModelScope.launch {
            validarESalvarNota(aluno.alunoId, chamada, textoAtual)
        }
    }

    private fun validarTexto(texto: String): String? {
        val t = texto.trim()
        if (t.isEmpty() || isEducacaoFisica()) return null
        val nota = t.toFloatOrNull() ?: return getApplication<Application>().getString(R.string.erro_numero_invalido)
        if (nota < 0 || nota > 20) return getApplication<Application>().getString(R.string.erro_nota_intervalo)
        return null
    }

    private fun atualizarTextoEValidacaoLocal(alunoId: Long, chamada: Int, texto: String) {
        val erro = validarTexto(texto)

        _uiState.update { estado ->
            val alunosNovos = estado.alunos.map { a ->
                if (a.alunoId == alunoId) {
                    if (chamada == 1) {
                        a.copy(notaExame1 = texto, erroExame1 = erro)
                    } else {
                        a.copy(notaExame2 = texto, erroExame2 = erro)
                    }
                } else a
            }
            estado.copy(alunos = alunosNovos)
        }
    }

    private suspend fun validarESalvarNota(alunoId: Long, chamada: Int, textoDigitado: String) {
        val texto = textoDigitado.trim()
        val edFisica = isEducacaoFisica()
        val erro = validarTexto(texto)

        if (erro != null) return

        val alunoAtual = _uiState.value.alunos.find { it.alunoId == alunoId } ?: return

        if (chamada == 2 && !alunoAtual.podeRealizarExame2) {
            val erroChamada = getApplication<Application>().getString(R.string.erro_primeira_chamada_realizada)
            _uiState.update { estado ->
                val alunosNovos = estado.alunos.map { a ->
                    if (a.alunoId == alunoId) a.copy(erroExame2 = erroChamada) else a
                }
                estado.copy(alunos = alunosNovos)
            }
            return
        }

        val notaValida: Any? = when {
            texto.isEmpty() -> null
            edFisica -> texto
            else -> texto.toFloatOrNull()
        }

        salvarNota(alunoId, chamada, notaValida)
    }

    private suspend fun salvarNota(alunoId: Long, chamada: Int, nota: Any?) {
        val disciplinaId = _uiState.value.disciplinaSelecionada?.id ?: return

        _uiState.update { it.copy(statusSalvamento = StatusSalvamento.SALVANDO) }

        val sucesso = mutexEscrita.withLock {
            withContext(Dispatchers.IO) {
                if (nota == null) {
                    exameHelper.removerExame(alunoId = alunoId, disciplinaId = disciplinaId, chamada = chamada)
                } else {
                    val notaFloat = when (nota) {
                        is Float -> nota
                        is String -> nota.toFloatOrNull() ?: 0f
                        else -> 0f
                    }
                    exameHelper.lancarExame(
                        alunoId = alunoId,
                        disciplinaId = disciplinaId,
                        nota = notaFloat,
                        chamada = chamada
                    )
                }
            }
        }

        _uiState.update { estado ->
            val alunosAtualizados = estado.alunos.map { a ->
                if (a.alunoId == alunoId && sucesso) {
                    if (chamada == 1) {
                        val temNota = nota != null
                        a.copy(podeRealizarExame2 = !temNota)
                    } else a
                } else a
            }
            estado.copy(
                alunos = alunosAtualizados,
                statusSalvamento = if (sucesso) StatusSalvamento.SALVO else StatusSalvamento.ERRO
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        jobsDebounce.values.forEach { it.cancel() }
    }

    class Factory(
        private val application: Application,
        private val turmaId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ExamesViewModel(application, turmaId) as T
        }
    }
}