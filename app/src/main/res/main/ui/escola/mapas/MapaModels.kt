package com.ap.pautaa.escola.mapas

data class MapaEstatisticoResponse(
    val escolaNome: String = "",
    val geradoEm: Long = 0L,
    val totalAlunos: Int = 0,
    val totalHomens: Int = 0,
    val totalMulheres: Int = 0,
    val linhasPorTurma: List<LinhaEstatisticaTurma> = emptyList(),
    val pdfBase64: String? = null,
    val xlsxBase64: String? = null
)

data class LinhaEstatisticaTurma(
    val turmaId: String = "",
    val turmaNome: String = "",
    val classe: String = "",
    val totalHomens: Int = 0,
    val totalMulheres: Int = 0,
    val totalAlunos: Int = 0,
    val idadesGenero: Map<Int, ParIdadeGenero> = emptyMap()
)

data class ParIdadeGenero(
    val homens: Int = 0,
    val mulheres: Int = 0
)

data class MapaAproveitamentoResponse(
    val escolaNome: String = "",
    val geradoEm: Long = 0L,
    val totalAlunos: Int = 0,
    val linhasPorTurma: List<LinhaAproveitamentoTurma> = emptyList(),
    val pdfBase64: String? = null
)

data class LinhaAproveitamentoTurma(
    val turmaId: String = "",
    val turmaNome: String = "",
    val classe: String = "",
    val totalAlunos: Int = 0,
    val aprovados: Int = 0,
    val naoAprovados: Int = 0,
    val mediaGeral: Double? = null,
    val taxaAproveitamento: Double = 0.0
)

sealed class MapaUiState<out T> {
    data object Carregando : MapaUiState<Nothing>()
    data class Sucesso<T>(val dados: T) : MapaUiState<T>()
    data class Erro(val mensagem: String) : MapaUiState<Nothing>()
}