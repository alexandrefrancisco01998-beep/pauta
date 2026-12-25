package com.ap.pautaa.main.navigation

enum class NotasSyncStatus {
    OK,
    PENDENTE,
    ERRO,
    SINCRONIZANDO
}

/**
 * Ponte entre a NotasScreen (que sabe fazer as ações) e a TopBar (que só
 * sabe desenhar botões). O App.kt guarda uma instância disto em estado; a
 * NotasScreen atualiza-a sempre que algo relevante muda (ex.: `modoRapido`)
 * e a limpa (`NotasTopBarActions()`) ao sair da rota, para os ícones não
 * ficarem "pendurados" quando o utilizador navega para outro ecrã.
 */
data class NotasTopBarActions(
    val ativo: Boolean = false,
    val disciplinaNome: String = "",
    val modoRapido: Boolean = false,
    val syncStatus: NotasSyncStatus = NotasSyncStatus.OK,
    val onToggleModoRapido: () -> Unit = {},
    val onGuardarNotas: () -> Unit = {},
    val onExportarPdf: () -> Unit = {},
    val onExportarWord: () -> Unit = {},
    val onExportarExcel: () -> Unit = {}
)
