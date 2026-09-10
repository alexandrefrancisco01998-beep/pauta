package com.ap.pautaa.main.ui.disciplinas

import com.ap.pautaa.domain.model.DisciplinaModel

sealed interface DisciplinasUiState {
    data object Loading : DisciplinasUiState
    data class Success(val disciplinas: List<DisciplinaModel>) : DisciplinasUiState
    data class Error(val mensagem: String) : DisciplinasUiState
}