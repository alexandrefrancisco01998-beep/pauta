package com.ap.pautaa.main.ui.disciplinas

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ap.pautaa.R
import com.ap.pautaa.data.repository.DisciplinaRepository
import com.ap.pautaa.domain.model.DisciplinaModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class DisciplinasViewModel(
    private val repository: DisciplinaRepository,
    private val parentId: String,
    private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow<DisciplinasUiState>(DisciplinasUiState.Loading)
    val uiState: StateFlow<DisciplinasUiState> = _uiState.asStateFlow()

    private val _mensagensErro = MutableSharedFlow<String>()
    val mensagensErro: SharedFlow<String> = _mensagensErro.asSharedFlow()

    init {
        carregarDisciplinas()
    }

    private fun carregarDisciplinas() {
        viewModelScope.launch {
            repository.getDisciplinas(parentId)
                .catch { throwable ->
                    _uiState.value = DisciplinasUiState.Error(
                        throwable.message ?: context.getString(R.string.disciplinas_erro_carregar)
                    )
                }
                .collect { lista ->
                    _uiState.value = DisciplinasUiState.Success(lista)
                }
        }
    }

    fun adicionarDisciplina(nome: String, professor: String, cargaHoraria: String, detalhes: String) {
        viewModelScope.launch {
            val nova = DisciplinaModel(
                nome = nome,
                professor = professor,
                cargaHoraria = cargaHoraria,
                detalhes = detalhes
            )
            repository.adicionarDisciplina(parentId, nova)
                .onFailure {
                    _mensagensErro.emit(context.getString(R.string.disciplinas_erro_adicionar))
                }
        }
    }

    fun atualizarDisciplina(id: String, nome: String, professor: String, cargaHoraria: String, detalhes: String) {
        viewModelScope.launch {
            val editada = DisciplinaModel(
                id = id,
                nome = nome,
                professor = professor,
                cargaHoraria = cargaHoraria,
                detalhes = detalhes
            )
            repository.atualizarDisciplina(parentId, editada)
                .onFailure {
                    _mensagensErro.emit(context.getString(R.string.disciplinas_erro_atualizar))
                }
        }
    }

    fun deletarDisciplina(disciplina: DisciplinaModel) {
        viewModelScope.launch {
            repository.deletarDisciplina(parentId, disciplina)
                .onFailure {
                    _mensagensErro.emit(context.getString(R.string.disciplinas_erro_deletar))
                }
        }
    }
}