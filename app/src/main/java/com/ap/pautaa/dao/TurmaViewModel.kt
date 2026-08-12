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

class TurmaViewModel(private val repository: TurmaRepository) : ViewModel() {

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
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Erro ao adicionar turma: ${e.message}"
                )
            }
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

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(TurmaViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return TurmaViewModel(TurmaRepository(context)) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}