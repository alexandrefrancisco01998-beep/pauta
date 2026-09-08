package com.ap.pautaa.main.ui.home

import com.ap.pautaa.entity.Turma as TurmaEntity
import com.ap.pautaa.sala.SalaRef

sealed interface SalasUiState {
    data object Carregando : SalasUiState
    data class Sucesso(
        val criador: List<SalaRef> = emptyList(),
        val membro: List<SalaRef> = emptyList()
    ) : SalasUiState
    data class Erro(val mensagem: String) : SalasUiState
}

fun SalasUiState.salasCriadorOuVazio(): List<SalaRef> =
    (this as? SalasUiState.Sucesso)?.criador ?: emptyList()

fun SalasUiState.salasMembroOuVazio(): List<SalaRef> =
    (this as? SalasUiState.Sucesso)?.membro ?: emptyList()

sealed interface OperacaoSalaUiState {
    data object Ociosa : OperacaoSalaUiState
    data object EmProgresso : OperacaoSalaUiState
    data class SucessoCriar(val codigo: String) : OperacaoSalaUiState
    data class Falha(val mensagem: String) : OperacaoSalaUiState
}

sealed interface DialogoHome {
    data object Nenhum : DialogoHome

    data object CriarTurmaLocal : DialogoHome
    data object CriarSalaOnline : DialogoHome
    data object EntrarSalaOnline : DialogoHome

    data class OpcoesTurma(val turma: TurmaEntity) : DialogoHome
    data class EditarTurma(val turma: TurmaEntity) : DialogoHome
    data class ApagarTurma(val turma: TurmaEntity) : DialogoHome
    data class GerirOnlineTurma(val turma: TurmaEntity) : DialogoHome

    data class OpcoesSala(val sala: SalaRef, val souCriador: Boolean) : DialogoHome
    data class EditarSala(val sala: SalaRef) : DialogoHome
    data class ApagarSala(val sala: SalaRef) : DialogoHome
    data class CodigoAcesso(val nome: String, val codigo: String) : DialogoHome
    data class InfoSala(val salaId: String, val nomeFallback: String) : DialogoHome
}