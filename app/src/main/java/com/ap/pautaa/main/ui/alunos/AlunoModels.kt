package com.ap.pautaa.main.ui.alunos

/* ════════════════════════════════════════════════════════════════════════
 *  MODELOS DE NAVEGAÇÃO INTERNA E ESTADO DA TOPBAR
 * ════════════════════════════════════════════════════════════════════════ */

enum class AlunoScreen { LISTA, ESTATISTICAS, ORFAOS, DEFICIENCIA }
enum class FiltroExportacao { TODOS, MASCULINO, FEMININO }

data class AlunosTopBarActions(
    val ativo: Boolean = false,
    val titulo: String? = null,
    val searchQuery: String = "",
    val modoExportacao: Boolean = false,
    val pilhasVisiveis: Boolean = false,
    val mostrarBuscaEPdf: Boolean = true,
    val onSearchChange: (String) -> Unit = {},
    val onToggleExportacao: () -> Unit = {},
    val onTogglePilulas: () -> Unit = {},
    val onVoltarSubTela: (() -> Unit)? = null
)
