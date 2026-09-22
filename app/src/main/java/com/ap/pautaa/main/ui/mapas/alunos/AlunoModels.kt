package com.ap.pautaa.main.ui.alunos

data class AlunosTopBarActions(
    val ativo: Boolean = false,
    val titulo: String? = null,
    val total: Int = 0,
    val orfaos: Int = 0,
    val deficientes: Int = 0,
    val saidas: Int = 0,
    val searchQuery: String = "",
    val mostrarBuscaEPdf: Boolean = true,
    val buscaAtiva: Boolean = false,
    val onBuscaAtivaChange: (Boolean) -> Unit = {},
    val onSearchChange: (String) -> Unit = {},
    val historicoPesquisas: List<String> = emptyList(),
    val onSelecionarHistorico: (String) -> Unit = {},
    val onGuardarHistorico: (String) -> Unit = {},
    val exportando: Boolean = false,
    val onExportarPdf: (FiltroExportacao) -> Unit = {},
    val filtroLista: FiltroListaAlunos = FiltroListaAlunos.TODOS,
    val onFiltroListaChange: (FiltroListaAlunos) -> Unit = {},
    val onVoltarSubTela: (() -> Unit)? = null
)

enum class FiltroListaAlunos {
    TODOS,
    IDADE,
    DEFICIENCIA,
    ORFAOS,
    SAIDAS
}

enum class MotivoSaida(val label: String) {
    DESISTENTE("Desistente"),
    TRANSFERIDO("Transferido"),
    FALECIDO("Falecido")
}

enum class FiltroExportacao {
    TODOS,
    MASCULINO,
    FEMININO
}