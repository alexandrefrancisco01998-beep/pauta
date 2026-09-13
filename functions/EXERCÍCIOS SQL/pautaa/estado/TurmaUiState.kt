package com.ap.pautaa.estado


import com.ap.pautaa.entity.Turma

data class TurmaUiState(
    val turmas: List<Turma> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val showSearchResults: Boolean = false
)

