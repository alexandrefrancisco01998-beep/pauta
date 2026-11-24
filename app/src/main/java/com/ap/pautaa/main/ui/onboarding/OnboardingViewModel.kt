package com.ap.pautaa.main.ui.onboarding

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.Aluno
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.R
import com.ap.pautaa.dao.AddTurmaResultado
import com.ap.pautaa.entity.Disciplina
import com.ap.pautaa.entity.Turma as TurmaEntity
import com.ap.pautaa.repositorio.DisciplinaRepository
import com.ap.pautaa.repositorio.TurmaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

class OnboardingViewModel(
    application: Application,
    private val turmaRepository: TurmaRepository,
    private val disciplinaRepository: DisciplinaRepository,
    private val alunoHelper: AlunoHelper
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val appContext: Context get() = getApplication<Application>().applicationContext

    fun criarTurma(nome: String, classe: String, descricao: String, diretor: String) {
        if (nome.isBlank() || classe.isBlank()) {
            _uiState.value = _uiState.value.copy(
                erro = appContext.getString(R.string.onboarding_erro_turma_invalida)
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(carregando = true, erro = null)

            val resultado = withContext(Dispatchers.IO) {
                try {
                    val turmaCriada = turmaRepository.addTurma(
                        nome = nome,
                        descricao = descricao,
                        classe = classe,
                        diretor = diretor
                    )
                    AddTurmaResultado.Sucesso(turmaCriada)
                } catch (e: Exception) {
                    AddTurmaResultado.Erro(
                        e.message ?: appContext.getString(R.string.onboarding_erro_turma_invalida)
                    )
                }
            }

            when (resultado) {
                is AddTurmaResultado.Sucesso -> {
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
            _uiState.value = _uiState.value.copy(
                erro = appContext.getString(R.string.onboarding_erro_disciplina_sem_nome)
            )
            return
        }

        val turmaId = _uiState.value.turmaCriada?.id ?: run {
            _uiState.value = _uiState.value.copy(
                erro = appContext.getString(R.string.onboarding_erro_turma_invalida)
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(carregando = true, erro = null)

            withContext(Dispatchers.IO) {
                // Ajustado para usar saveDisciplina do DisciplinaRepository
                disciplinaRepository.saveDisciplina(
                    Disciplina(
                        nome = nome,
                        prof = professor,
                        nomecarga = cargaHoraria,
                        descricao = detalhes,
                        turmaId = turmaId
                    )
                )
            }

            _uiState.value = _uiState.value.copy(
                carregando = false,
                erro = null,
                nomeDisciplinaCriada = nome,
                passo = OnboardingPasso.ALUNO
            )
        }
    }

    fun criarAluno(nome: String, genero: String, idade: Int) {
        if (nome.isBlank()) {
            _uiState.value = _uiState.value.copy(
                erro = appContext.getString(R.string.onboarding_erro_aluno_sem_nome)
            )
            return
        }

        val turmaId = _uiState.value.turmaCriada?.id ?: run {
            _uiState.value = _uiState.value.copy(
                erro = appContext.getString(R.string.onboarding_erro_turma_invalida)
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(carregando = true, erro = null)

            withContext(Dispatchers.IO) {
                alunoHelper.addAluno(
                    Aluno(
                        id = 0,
                        nome = nome,
                        genero = genero,
                        idade = idade,
                        disciplinaId = turmaId
                    )
                )
            }

            _uiState.value = _uiState.value.copy(
                carregando = false,
                erro = null,
                nomeAlunoCriado = nome,
                passo = OnboardingPasso.CONCLUIDO
            )
        }
    }

    fun inserirAlunosExemplo() {
        val turmaId = _uiState.value.turmaCriada?.id ?: run {
            _uiState.value = _uiState.value.copy(
                erro = appContext.getString(R.string.onboarding_erro_turma_invalida)
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(carregando = true, erro = null)

            withContext(Dispatchers.IO) {
                AlunosExemplo.lista.forEach { exemplo ->
                    alunoHelper.addAluno(
                        Aluno(
                            id = 0,
                            nome = exemplo.nome,
                            genero = exemplo.genero,
                            idade = exemplo.idade,
                            disciplinaId = turmaId
                        )
                    )
                }
            }

            _uiState.value = _uiState.value.copy(
                carregando = false,
                erro = null,
                nomeAlunoCriado = "${AlunosExemplo.lista.size} alunos de exemplo",
                passo = OnboardingPasso.CONCLUIDO
            )
        }
    }

    fun pularPasso() {
        val proximo = when (_uiState.value.passo) {
            OnboardingPasso.TURMA -> OnboardingPasso.DISCIPLINA
            OnboardingPasso.DISCIPLINA -> OnboardingPasso.ALUNO
            OnboardingPasso.ALUNO -> OnboardingPasso.CONCLUIDO
            OnboardingPasso.CONCLUIDO -> OnboardingPasso.CONCLUIDO
        }

        val passoFinal = if (_uiState.value.turmaCriada == null && proximo != OnboardingPasso.TURMA) {
            OnboardingPasso.CONCLUIDO
        } else {
            proximo
        }

        _uiState.value = _uiState.value.copy(
            erro = null,
            passo = passoFinal
        )
    }

    fun marcarComoVisto() {
        viewModelScope.launch(Dispatchers.IO) {
            OnboardingPrefs.marcarComoVisto(appContext)
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val application = context.applicationContext as Application

            val turmaRepository = TurmaRepository(application)
            val disciplinaRepository = DisciplinaRepository(application)
            val alunoHelper = AlunoHelper(application)

            return OnboardingViewModel(
                application = application,
                turmaRepository = turmaRepository,
                disciplinaRepository = disciplinaRepository,
                alunoHelper = alunoHelper
            ) as T
        }
    }
}