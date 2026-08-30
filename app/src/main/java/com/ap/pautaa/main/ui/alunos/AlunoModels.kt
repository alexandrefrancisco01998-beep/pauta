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
    // Pílulas de filtro (Todos/Idade/Def./Órfãos), desenhadas na própria
    // TopBar logo abaixo da busca — ver AlunosFiltroPilulas.
    val filtroLista: FiltroListaAlunos = FiltroListaAlunos.TODOS,
    val onFiltroListaChange: (FiltroListaAlunos) -> Unit = {},
    // Quando não nulo, a TopBar mostra seta de voltar que fecha a sub-tela
    // (Mapa da Turma) em vez de sair de Alunos.
    val onVoltarSubTela: (() -> Unit)? = null
)

/* ════════════════════════════════════════════════════════════════════════
 *  PÍLULAS DE FILTRO DA LISTA (Todos / Idade / Def. / Órfãos)
 *  Ficam sempre visíveis logo abaixo da TopBar em AlunosScreen. "Idade"
 *  não filtra a lista — abre o Mapa da Turma (aba Estatísticas), já que a
 *  distribuição por idade é uma visão estatística, não um filtro de linha.
 * ════════════════════════════════════════════════════════════════════════ */

enum class FiltroListaAlunos {
    TODOS,
    IDADE,
    DEFICIENCIA,
    ORFAOS
}

/* ════════════════════════════════════════════════════════════════════════
 *  FILTRO DE EXPORTAÇÃO (usado em AlunosUtils.kt)
 * ════════════════════════════════════════════════════════════════════════ */

enum class FiltroExportacao {
    TODOS,
    MASCULINO,
    FEMININO
}
