package com.ap.pautaa.main.ui.alunos

/* ════════════════════════════════════════════════════════════════════════
 *  MODELOS DE NAVEGAÇÃO INTERNA E ESTADO DA TOPBAR
 * ════════════════════════════════════════════════════════════════════════ */

data class AlunosTopBarActions(
    val ativo: Boolean = false,
    val titulo: String? = null,
    val searchQuery: String = "",
    val mostrarBuscaEPdf: Boolean = true,
    val onSearchChange: (String) -> Unit = {},
    // Menu de exportação (PDF) — o ícone abre um DropdownMenu com as opções
    // Todos/Homens/Mulheres; cada escolha dispara onExportarPdf com o filtro.
    val exportando: Boolean = false,
    val onExportarPdf: (FiltroExportacao) -> Unit = {},
    // Mostrar/ocultar a sub-tela do Mapa da Turma (Estatísticas/Órfãos/
    // Deficientes) — acionado pelo ícone UnfoldMore/UnfoldLess na TopBar.
    val mapaTurmaVisivel: Boolean = false,
    val onToggleMapaTurma: () -> Unit = {},
    // Quando não nulo, a TopBar mostra seta de voltar que fecha a sub-tela
    // (Estatísticas/Órfãos/Deficiência) em vez de sair de Alunos.
    val onVoltarSubTela: (() -> Unit)? = null
)

/* ════════════════════════════════════════════════════════════════════════
 *  FILTRO DE EXPORTAÇÃO (usado em AlunosUtils.kt)
 * ════════════════════════════════════════════════════════════════════════ */

enum class FiltroExportacao {
    TODOS,
    MASCULINO,
    FEMININO
}
