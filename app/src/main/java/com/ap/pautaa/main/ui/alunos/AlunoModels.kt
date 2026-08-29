package com.ap.pautaa.main.ui.alunos

/* ════════════════════════════════════════════════════════════════════════
 *  MODELOS DE NAVEGAÇÃO INTERNA E ESTADO DA TOPBAR
 * ════════════════════════════════════════════════════════════════════════ */

data class AlunosTopBarActions(
    val ativo: Boolean = false,
    val titulo: String? = null,
    val searchQuery: String = "",
    val mostrarBuscaEPdf: Boolean = true,
    val onSearchChange: (String) -> Unit = {}
)
