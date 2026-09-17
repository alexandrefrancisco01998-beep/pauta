package com.ap.pautaa.main.ui.onboarding

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.Aluno
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.dao.TurmaViewModel
import com.ap.pautaa.dao.AddTurmaResultado
import com.ap.pautaa.data.repository.LocalDisciplinaRepository
import com.ap.pautaa.entity.Turma as TurmaEntity
import com.ap.pautaa.main.ui.disciplinas.DisciplinasViewModel
import com.ap.pautaa.repositorio.TurmaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class OnboardingPasso {
    TURMA,
    DISCIPLINA,
    ALUNO,
    CONCLUIDO
}

data class OnboardingUiState(
    val passo: OnboardingPasso = OnboardingPasso.TURMA,
    val carregando: Boolean = false,
    val erro: String? = null,
    val turmaCriada: TurmaEntity? = null,
    val nomeDisciplinaCriada: String? = null,
    val nomeAlunoCriado: String? = null
)

/**
 * Orquestra os 3 passos do onboarding reaproveitando os componentes de
 * persistência já existentes no app (TurmaViewModel, DisciplinasViewModel,
 * AlunoHelper) — nenhuma lógica de gravação é duplicada aqui, apenas o
 * encadeamento entre os passos e o estado de qual tela mostrar.
 */
class OnboardingViewModel(
    application: Application,
    private val context: Context
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val turmaViewModel = TurmaViewModel(TurmaRepository(context))

    private val alunoHelper = AlunoHelper(context)

    // DisciplinasViewModel depende do turmaId da turma recém-criada, então
    // só é instanciado quando o passo TURMA termina (ver criarTurma).
    private var disciplinasViewModel: DisciplinasViewModel? = null

    fun criarTurma(nome: String, classe: String, descricao: String, diretor: String) {
        if (nome.isBlank() || classe.isBlank()) {
            _uiState.value = _uiState.value.copy(erro = "Preencha ao menos nome e classe da turma")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(carregando = true, erro = null)

            // Antes: ficava fazendo collect em turmaViewModel.uiState à espera
            // de uma emissão cuja turma batesse por nome+classe. Se addTurma
            // falhasse (ex.: turma duplicada, capturado como IllegalStateException
            // e só refletido em errorMessage) essa emissão nunca chegava e o
            // collect ficava bloqueado para sempre — carregando nunca voltava a
            // false, travando a tela em "processando". addTurmaEAguardar()
            // devolve o resultado diretamente, sem depender do Flow.
            when (val resultado = turmaViewModel.addTurmaEAguardar(nome, descricao, classe, diretor)) {
                is AddTurmaResultado.Sucesso -> {
                    disciplinasViewModel = DisciplinasViewModel(
                        repository = LocalDisciplinaRepository(AppDatabase.getDatabase(context).disciplinaDao()),
                        parentId = resultado.turma.id.toString()
                    )
                    _uiState.value = _uiState.value.copy(
                        carregando = false,
                        turmaCriada = resultado.turma,
                        passo = OnboardingPasso.DISCIPLINA
                    )
                }
                is AddTurmaResultado.Erro -> {
                    _uiState.value = _uiState.value.copy(
                        carregando = false,
                        erro = resultado.mensagem
                    )
                }
            }
        }
    }

    fun criarDisciplina(nome: String, professor: String, cargaHoraria: String, detalhes: String) {
        if (nome.isBlank()) {
            _uiState.value = _uiState.value.copy(erro = "Dê um nome à disciplina")
            return
        }
        val vm = disciplinasViewModel ?: return
        vm.adicionarDisciplina(nome, professor, cargaHoraria, detalhes)
        _uiState.value = _uiState.value.copy(
            erro = null,
            nomeDisciplinaCriada = nome,
            passo = OnboardingPasso.ALUNO
        )
    }

    fun criarAluno(nome: String, genero: String, idade: Int) {
        if (nome.isBlank()) {
            _uiState.value = _uiState.value.copy(erro = "Dê um nome ao aluno")
            return
        }
        val turmaId = _uiState.value.turmaCriada?.id ?: return
        alunoHelper.addAluno(
            Aluno(id = 0, nome = nome, genero = genero, idade = idade, disciplinaId = turmaId)
        )
        _uiState.value = _uiState.value.copy(
            erro = null,
            nomeAlunoCriado = nome,
            passo = OnboardingPasso.CONCLUIDO
        )
    }

    /** Avança para o próximo passo sem criar nada — usado pelo botão "Agora não". */
    fun pularPasso() {
        val proximo = when (_uiState.value.passo) {
            OnboardingPasso.TURMA -> OnboardingPasso.DISCIPLINA
            OnboardingPasso.DISCIPLINA -> OnboardingPasso.ALUNO
            OnboardingPasso.ALUNO -> OnboardingPasso.CONCLUIDO
            OnboardingPasso.CONCLUIDO -> OnboardingPasso.CONCLUIDO
        }
        // Pular o passo TURMA implica não haver turma nem parentId válido
        // para os passos seguintes — pulamos direto para CONCLUIDO nesse caso.
        _uiState.value = _uiState.value.copy(
            erro = null,
            passo = if (_uiState.value.turmaCriada == null && proximo != OnboardingPasso.TURMA) {
                OnboardingPasso.CONCLUIDO
            } else {
                proximo
            }
        )
    }

    fun marcarComoVisto() {
        OnboardingPrefs.marcarComoVisto(context)
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            return OnboardingViewModel(
                context.applicationContext as Application,
                context.applicationContext
            ) as T
        }
    }
}
