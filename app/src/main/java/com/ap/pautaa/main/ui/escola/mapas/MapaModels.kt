package com.ap.pautaa.escola.mapas

/**
 * Modelos de resposta das Cloud Functions de mapas da escola.
 * Todo o cálculo/agregação acontece no backend — o app só exibe.
 */

// ==================== MAPA 1 — ESTATÍSTICA DE ALUNOS ====================

data class MapaEstatisticoResponse(
    val escolaNome: String = "",
    val geradoEm: Long = 0L,
    val totalAlunos: Int = 0,
    val totalHomens: Int = 0,
    val totalMulheres: Int = 0,
    val linhasPorTurma: List<LinhaEstatisticaTurma> = emptyList(),
    /** Base64 do PDF já gerado no backend (mesmo padrão visual do SalaTotaisFragment). */
    val pdfBase64: String? = null
)

data class LinhaEstatisticaTurma(
    val turmaId: String = "",
    val turmaNome: String = "",
    val classe: String = "",
    val totalHomens: Int = 0,
    val totalMulheres: Int = 0,
    val totalAlunos: Int = 0
)

// ==================== MAPA 2 — MAPA DE APROVEITAMENTO ====================

data class MapaAproveitamentoResponse(
    val escolaNome: String = "",
    val geradoEm: Long = 0L,
    val totalAlunos: Int = 0,
    val linhasPorTurma: List<LinhaAproveitamentoTurma> = emptyList(),
    /** Base64 do PDF já gerado no backend (mesmo padrão visual do SalaPdfGenerator). */
    val pdfBase64: String? = null
)

data class LinhaAproveitamentoTurma(
    val turmaId: String = "",
    val turmaNome: String = "",
    val classe: String = "",
    val totalAlunos: Int = 0,
    val aprovados: Int = 0,
    val naoAprovados: Int = 0,
    /** Média geral da turma (média das MG de todos os alunos). */
    val mediaGeral: Double? = null,
    /** Taxa de aproveitamento em percentagem (0–100). */
    val taxaAproveitamento: Double = 0.0
)

// ==================== ESTADO DE UI (comum aos dois ecrãs) ====================

sealed class MapaUiState<out T> {
    data object Carregando : MapaUiState<Nothing>()
    data class Sucesso<T>(val dados: T) : MapaUiState<T>()
    data class Erro(val mensagem: String) : MapaUiState<Nothing>()
}
