package com.ap.pautaa.dao

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.ap.pautaa.repositorio.TurmaRepository

import com.ap.pautaa.entity.Turma
import android.content.Context

import com.ap.pautaa.estado.TurmaUiState
import com.ap.pautaa.R

// Adicionados apenas para o novo método publicarOnline() — ver nota abaixo.
import com.ap.pautaa.AlunoHelper
import com.ap.pautaa.AppDatabase
import com.ap.pautaa.TurmaOnlineManager

sealed class AddTurmaResultado {
    data class Sucesso(val turma: Turma) : AddTurmaResultado()
    data class Erro(val mensagem: String) : AddTurmaResultado()
}

class TurmaViewModel(
    private val repository: TurmaRepository,
    // Injetado com default para não quebrar a Factory existente; construído
    // a partir do mesmo Context que o HomeScreen original usava para
    // instanciar TurmaOnlineManager diretamente na composição.
    private val turmaOnlineManager: TurmaOnlineManager? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(TurmaUiState())
    val uiState: StateFlow<TurmaUiState> = _uiState.asStateFlow()

    init {
        loadTurmas()
    }

    fun loadTurmas() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            try {
                val turmas = repository.getAllTurmas()
                _uiState.value = _uiState.value.copy(
                    turmas = turmas,
                    isLoading = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Erro ao carregar turmas: ${e.message}"
                )
            }
        }
    }

    fun addTurma(nome: String, descricao: String, classe: String, diretor: String) {
        viewModelScope.launch {
            try {
                repository.addTurma(nome, descricao, classe, diretor)
                loadTurmas() // Recarrega a lista
            } catch (e: IllegalStateException) {
                // Turma duplicada (mesmo nome + classe) — mensagem já vem
                // pronta do repository, sem prefixo técnico.
                _uiState.value = _uiState.value.copy(errorMessage = e.message)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Erro ao adicionar turma: ${e.message}"
                )
            }
        }
    }

    // Usado pelo Onboarding: devolve o resultado diretamente (sucesso com a
    // Turma criada, ou erro) em vez de exigir que quem chama fique
    // colecionando uiState.turmas à espera de uma emissão que bata por
    // nome+classe. addTurma() acima continua existindo para o fluxo normal
    // de UI (que já funciona reativo via uiState).
    suspend fun addTurmaEAguardar(
        nome: String, descricao: String, classe: String, diretor: String
    ): AddTurmaResultado {
        return try {
            val turmaCriada = repository.addTurma(nome, descricao, classe, diretor)
            loadTurmas()
            AddTurmaResultado.Sucesso(turmaCriada)
        } catch (e: IllegalStateException) {
            AddTurmaResultado.Erro(e.message ?: "Turma duplicada")
        } catch (e: Exception) {
            AddTurmaResultado.Erro("Erro ao adicionar turma: ${e.message}")
        }
    }

    fun updateTurma(turma: Turma) {
        viewModelScope.launch {
            try {
                repository.updateTurma(turma)
                loadTurmas() // Recarrega a lista
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Erro ao atualizar turma: ${e.message}"
                )
            }
        }
    }

    fun deleteTurma(turmaId: Long) {
        viewModelScope.launch {
            try {
                repository.deleteTurma(turmaId)
                loadTurmas() // Recarrega a lista
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Erro ao excluir turma: ${e.message}"
                )
            }
        }
    }

    fun searchTurmas(query: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                searchQuery = query,
                isLoading = true
            )
            try {
                val turmas = if (query.isBlank()) {
                    repository.getAllTurmas()
                } else {
                    repository.searchTurmas(query)
                }
                _uiState.value = _uiState.value.copy(
                    turmas = turmas,
                    isLoading = false,
                    showSearchResults = query.isNotBlank()
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Erro na busca: ${e.message}"
                )
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    /**
     * NOVO — antes vivia inteiramente dentro de HomeScreen.kt: o
     * Composable instanciava TurmaOnlineManager na própria composição e
     * mantinha `publicandoOnline` como `var...by remember` local. Movido
     * para cá para tirar lógica de rede/negócio de dentro da UI.
     *
     * `turmaOnlineManager` é nullable porque a Factory original só recebia
     * `Context` para construir o `TurmaRepository`; ver `Factory` abaixo
     * para como ele passa a ser construído também.
     */
    fun publicarOnline(
        turma: Turma,
        onSucesso: (codigoSala: String) -> Unit,
        onErro: (String) -> Unit
    ) {
        val manager = turmaOnlineManager ?: run {
            onErro("TurmaOnlineManager não disponível")
            return
        }
        manager.publicarTurma(
            turma = turma,
            onSucesso = onSucesso,
            onErro = onErro
        )
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(TurmaViewModel::class.java)) {
                val appContext = context.applicationContext
                val onlineManager = TurmaOnlineManager(
                    context = appContext,
                    appDatabase = AppDatabase.getDatabase(appContext),
                    alunoHelper = AlunoHelper(appContext)
                )
                @Suppress("UNCHECKED_CAST")
                return TurmaViewModel(TurmaRepository(appContext), onlineManager) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}