package com.ap.pautaa.main.ui.alunos

/* ════════════════════════════════════════════════════════════════════════
 *  MODELOS DE NAVEGAÇÃO INTERNA E ESTADO DA TOPBAR
 * ════════════════════════════════════════════════════════════════════════ */

data class AlunosTopBarActions(
    val ativo: Boolean = false,
    val titulo: String? = null,
    // Contadores mostrados no título "Alunos 129 · Def. 7 · Órfãos 3"
    // (ver AlunosTituloComContadores em TopBar.kt), publicados pela
    // AlunosScreen a partir da lista carregada.
    val total: Int = 0,
    val orfaos: Int = 0,
    val deficientes: Int = 0,
    val saidas: Int = 0,
    val searchQuery: String = "",
    val mostrarBuscaEPdf: Boolean = true,
    // Estado do modo pesquisa em si: false = TopBar normal (título+
    // contadores + ícones 📊🔍📄), true = campo de busca ocupa a barra
    // inteira. Distinto de mostrarBuscaEPdf, que controla se a busca
    // aparece de todo nesta rota.
    val buscaAtiva: Boolean = false,
    val onBuscaAtivaChange: (Boolean) -> Unit = {},
    val onSearchChange: (String) -> Unit = {},
    // Histórico de pesquisas recentes (máx. 5, sem duplicados), mostrado
    // como faixa de sugestões logo abaixo da TopBar quando o campo de busca
    // está vazio. Gravado ao fechar a pesquisa com texto preenchido.
    val historicoPesquisas: List<String> = emptyList(),
    val onSelecionarHistorico: (String) -> Unit = {},
    // Chamado ao fechar a pesquisa com texto preenchido (✕ sem texto já
    // fecha; com texto, grava antes de fechar) — grava o termo no histórico.
    val onGuardarHistorico: (String) -> Unit = {},
    // Menu de exportação (PDF) — o ícone abre um DropdownMenu com as opções
    // Todos/Homens/Mulheres; cada escolha dispara onExportarPdf com o filtro.
    val exportando: Boolean = false,
    val onExportarPdf: (FiltroExportacao) -> Unit = {},
    // Pílulas de filtro (Def./Órfãos) embutidas no menu do título "Alunos
    // 129 · Def. 7 · Órfãos 3" — ver AlunosTituloComContadores em
    // TopBar.kt. IDADE não passa por aqui como pílula — tem o ícone 📊
    // dedicado nas actions da TopBar.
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
    ORFAOS,
    SAIDAS
}

/* ════════════════════════════════════════════════════════════════════════
 *  MOTIVOS DE SAÍDA — os 3 do Mapa de Aproveitamento Pedagógico
 * ════════════════════════════════════════════════════════════════════════ */

enum class MotivoSaida(val label: String) {
    DESISTENTE("Desistente"),
    TRANSFERIDO("Transferido"),
    FALECIDO("Falecido")
}

/* ════════════════════════════════════════════════════════════════════════
 *  FILTRO DE EXPORTAÇÃO (usado em AlunosUtils.kt)
 * ════════════════════════════════════════════════════════════════════════ */

enum class FiltroExportacao {
    TODOS,
    MASCULINO,
    FEMININO
}
