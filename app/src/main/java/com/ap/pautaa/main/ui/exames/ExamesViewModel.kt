package com.ap.pautaa.main.ui.exames

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.ExameHelper
import com.ap.pautaa.MTHelper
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
    var notaExame: Any?,
    val podeRealizarExame: Boolean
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

/**
 * ViewModel responsável por toda a parte de negócio/transações de exames,
 * para a UI (Compose) ficar só observando estado e disparando eventos.
 *
 * Mantém exatamente a mesma lógica da LancamentoExamesActivity original:
 * - carregarDisciplinas / carregarAlunosDisciplina (disciplinaDao, alunoHelper, mtHelper, exameHelper)
 * - isEducacaoFisica (mesma normalização de nome)
 * - validação de nota (vazio remove, Ed. Física texto livre, senão 0-20)
 * - 2ª chamada é ignorada se o aluno já fez a 1ª chamada (exameHelper.alunoFezExame)
 *
 * O que muda: as escritas (lancarExame/removerExame) rodam serializadas por
 * aluno+chamada com debounce de 800ms, para digitação rápida não engasgar
 * o banco com uma escrita por tecla nem sobrepor duas escritas da mesma célula.
 */
class ExamesViewModel(
    application: Application,
    private val turmaId: Long
) : AndroidViewModel(application) {

    private val mtHelper = MTHelper(application)
    private val exameHelper = ExameHelper(application)
    private val alunoHelper = AlunoHelper(application)
    private val disciplinaDao = AppDatabase.getDatabase(application).disciplinaDao()

    private val _uiState = MutableStateFlow(ExamesUiState())
    val uiState: StateFlow<ExamesUiState> = _uiState.asStateFlow()

    // Um job de debounce por "alunoId:chamada", para não sobrepor
    // salvamentos da mesma célula e não travar a digitação.
    private val jobsDebounce = mutableMapOf<String, Job>()

    // Serializa as escritas reais no banco (evita duas transações
    // concorrentes na mesma tabela/registro).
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
                disciplinaDao.buscarPorTurmaIdSync(turmaId).map { DisciplinaSimples(it.id, it.nome) }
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

                    AlunoExame(
                        alunoId = aluno.id,
                        alunoNome = aluno.nome,
                        mediaFinal = mtRegistro?.mediaFinal,
                        notaExame = exame1?.nota,
                        podeRealizarExame = true
                    )
                }.sortedBy { it.alunoNome }
            }

            _uiState.update { it.copy(alunos = alunosCarregados, carregandoAlunos = false) }
        }
    }

    /**
     * Chamado a cada edição de texto no campo de nota. Faz apenas a
     * validação (síncrona, sem tocar no banco) e agenda o salvamento
     * com debounce de 800ms. Chamar de novo antes do prazo cancela o
     * agendamento anterior — é isso que evita o engasgo ao digitar rápido.
     */
    fun onNotaDigitada(aluno: AlunoExame, chamada: Int, textoDigitado: String) {
        val chave = "${aluno.alunoId}:$chamada"
        jobsDebounce[chave]?.cancel()

        jobsDebounce[chave] = viewModelScope.launch {
            delay(800)
            processarEValidarNota(aluno, chamada, textoDigitado)
        }
    }

    /**
     * Chamado no onFocusLost do campo: salva imediatamente, sem esperar
     * o debounce, igual ao comportamento original.
     */
    fun onFocoPerdido(aluno: AlunoExame, chamada: Int, textoAtual: String) {
        val chave = "${aluno.alunoId}:$chamada"
        jobsDebounce[chave]?.cancel()

        viewModelScope.launch {
            processarEValidarNota(aluno, chamada, textoAtual)
        }
    }

    private suspend fun processarEValidarNota(aluno: AlunoExame, chamada: Int, textoDigitado: String) {
        val texto = textoDigitado.trim()
        val edFisica = isEducacaoFisica()

        val notaValida: Any? = when {
            texto.isEmpty() -> null
            edFisica -> texto
            else -> {
                val nota = texto.toFloatOrNull() ?: return
                if (nota < 0 || nota > 20) return
                nota
            }
        }

        // Mesma regra original: 2ª chamada é ignorada se o aluno já tiver
        // a 1ª chamada lançada.
        if (chamada == 2) {
            val disciplinaId = _uiState.value.disciplinaSelecionada?.id ?: return
            val fezPrimeiraChamada = withContext(Dispatchers.IO) {
                exameHelper.alunoFezExame(aluno.alunoId, disciplinaId, 1)
            }
            if (fezPrimeiraChamada) return
        }

        salvarNota(aluno, chamada, notaValida)
    }

    private suspend fun salvarNota(aluno: AlunoExame, chamada: Int, nota: Any?) {
        val disciplinaId = _uiState.value.disciplinaSelecionada?.id ?: return

        _uiState.update { it.copy(statusSalvamento = StatusSalvamento.SALVANDO) }

        val sucesso = mutexEscrita.withLock {
            withContext(Dispatchers.IO) {
                if (nota == null) {
                    exameHelper.removerExame(alunoId = aluno.alunoId, disciplinaId = disciplinaId, chamada = chamada)
                } else {
                    val notaFloat = when (nota) {
                        is Float -> nota
                        is String -> nota.toFloatOrNull() ?: 0f
                        else -> 0f
                    }
                    exameHelper.lancarExame(
                        alunoId = aluno.alunoId,
                        disciplinaId = disciplinaId,
                        nota = notaFloat,
                        chamada = chamada
                    )
                }
            }
        }

        _uiState.update { estado ->
            val alunosAtualizados = if (sucesso && chamada == 1) {
                estado.alunos.map { if (it.alunoId == aluno.alunoId) it.copy(notaExame = nota) else it }
            } else {
                estado.alunos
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
 