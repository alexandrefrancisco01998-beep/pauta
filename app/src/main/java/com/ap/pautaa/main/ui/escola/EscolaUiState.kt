package com.ap.pautaa.escola

import com.ap.pautaa.escola.escola.Escola

data class EscolaUiState(
    val userId: String = "",
    val userName: String = "",
    val userPhotoUrl: String = "",
    val escolaAtual: Escola? = null,
    val professores: List<ProfessorStory> = emptyList(),
    val turmasCompleta: List<Sala> = emptyList(),
    val turmasFiltrada: List<Sala> = emptyList(),
    val classeAtualSelecionada: Int? = null,
    val classesDisponiveis: List<Int> = emptyList(),
    val isPedagogico: Boolean = false,
    val isCoordenador: Boolean = false,
    val isProfessor: Boolean = false,
    // true só enquanto ainda não sabemos se o usuário tem escola (nem cache nem rede responderam).
    // Some assim que a escola (do cache OU da rede) estiver disponível.
    val carregandoEscola: Boolean = true,
    // true enquanto turmas/professores/papéis ainda estão a caminho, mesmo já com a escola na tela.
    // Controla o shimmer das listas, não o esqueleto inteiro.
    val carregandoConteudo: Boolean = true,
    val temEscola: Boolean = false,
    val mensagemSucesso: String? = null,
    val mensagemErro: String? = null
)