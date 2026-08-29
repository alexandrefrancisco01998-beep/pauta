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
    // Modo de exportação (PDF) — controla o ícone Close/PictureAsPdf e a
    // rotação animada dele na TopBar.
    val modoExportacao: Boolean = false,
    val onToggleExportacao: () -> Unit = {},
    // Mostrar/ocultar a fileira de atalhos (pílulas) na lista de alunos.
    val pilhasVisiveis: Boolean = false,
    val onTogglePilulas: () -> Unit = {},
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
