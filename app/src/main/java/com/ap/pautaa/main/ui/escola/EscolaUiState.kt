package com.ap.pautaa.escola

import com.ap.pautaa.escola.escola.Escola

/**
 * Estado completo da tela de Escola, espelhando 1:1 os campos que existiam
 * como propriedades soltas no EscolaFragment original.
 */
data class EscolaUiState(
    // Dados do usuário
    val userId: String = "",
    val userName: String = "",
    val userPhotoUrl: String = "",

    // Dados da escola
    val escolaAtual: Escola? = null,
    val professores: List<ProfessorStory> = emptyList(),
    val turmasCompleta: List<Sala> = emptyList(),
    val turmasFiltrada: List<Sala> = emptyList(),
    val classeAtualSelecionada: Int? = null,
    val classesDisponiveis: List<Int> = emptyList(),

    // Papéis
    val isPedagogico: Boolean = false,
    val isCoordenador: Boolean = false,
    val isProfessor: Boolean = false,

    // Estado de UI
    val carregando: Boolean = true,
    val temEscola: Boolean = false,

    // Mensagens pontuais (consumidas uma vez pela UI)
    val mensagemSucesso: String? = null,
    val mensagemErro: String? = null
)
