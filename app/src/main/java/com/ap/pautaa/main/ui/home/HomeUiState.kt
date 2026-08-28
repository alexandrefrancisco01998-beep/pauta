package com.ap.pautaa.main.ui.home

import com.ap.pautaa.entity.Turma as TurmaEntity
import com.ap.pautaa.sala.Sala
import com.ap.pautaa.sala.SalaRef

/**
 * Estado de carregamento das salas online (Firestore).
 * Substitui os antigos `carregandoSalas` + `salasCriador` + `salasMembro`
 * soltos, que permitiam estados inconsistentes (ex: listas com dados
 * antigos enquanto `carregando = true`).
 */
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

/**
 * Estado de uma operação de sala em progresso (criar/editar/deletar/entrar/sair).
 * Substitui `carregandoSala` + `processandoSala` booleanos soltos.
 */
sealed interface OperacaoSalaUiState {
    data object Ociosa : OperacaoSalaUiState
    data object EmProgresso : OperacaoSalaUiState
    data class SucessoCriar(val codigo: String) : OperacaoSalaUiState
    data class Falha(val mensagem: String) : OperacaoSalaUiState
}

/**
 * Todo diálogo/bottom-sheet que a HomeScreen pode mostrar é mutuamente
 * exclusivo — só um por vez. Uma única sealed class substitui as ~15
 * variáveis booleanas/nullable que existiam antes, eliminando a
 * possibilidade de dois diálogos "abertos" simultaneamente por engano.
 */
sealed interface DialogoHome {
    data object Nenhum : DialogoHome

    // Criação/entrada
    data object CriarTurmaLocal : DialogoHome
    data object CriarSalaOnline : DialogoHome
    data object EntrarSalaOnline : DialogoHome

    // Turma local (long-press no card)
    data class OpcoesTurma(val turma: TurmaEntity) : DialogoHome
    data class EditarTurma(val turma: TurmaEntity) : DialogoHome
    data class ApagarTurma(val turma: TurmaEntity) : DialogoHome
    data class GerirOnlineTurma(val turma: TurmaEntity) : DialogoHome

    // Sala online (long-press no card)
    data class OpcoesSala(val sala: SalaRef, val souCriador: Boolean) : DialogoHome
    data class EditarSala(val sala: SalaRef) : DialogoHome
    data class ApagarSala(val sala: SalaRef) : DialogoHome
    data class CodigoAcesso(val nome: String, val codigo: String) : DialogoHome
    data class InfoSala(val salaId: String, val nomeFallback: String) : DialogoHome
}
